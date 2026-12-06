package io.github.richasy.rodel.ui.mc.adapter;

import net.minecraft.client.input.PreeditEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Optional zero-dependency runtime bridge for {@code IMBlocker} (v7.x on Minecraft 26.x / SDL 3.4).
 *
 * <p>When {@code IMBlocker} is installed, its mixins cancel vanilla {@code TextInputManager} and
 * {@code Minecraft.onTextInputFocusChange} and manage Windows IMM32 / SDL IME state exclusively
 * through {@code FocusContainer.MINECRAFT}. This bridge exposes each {@code RodelScreenHost}'s
 * active {@code TextInput} as a dynamic {@code FocusableWidget} so IMBlocker unlocks the OS IME,
 * tracks caret/candidate coordinates, and clears focus cleanly on blur or screen removal.
 */
public final class IMBlockerCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-IMBlocker");
    private static final ReflectionBridge BRIDGE = ReflectionBridge.discover();

    private IMBlockerCompat() {}

    public static boolean isAvailable() {
        return BRIDGE != null;
    }

    public static HostHandle createHostHandle() {
        return BRIDGE != null ? new HostHandle(BRIDGE) : HostHandle.NOOP;
    }

    public static final class HostHandle {
        private static final HostHandle NOOP = new HostHandle(null);

        private final ReflectionBridge bridge;
        private final Object proxyWidget;
        private boolean hasBounds;
        private boolean loggedSyncError;
        private double guiX;
        private double guiY;
        private double guiW;
        private double guiH;

        private HostHandle(ReflectionBridge bridge) {
            this.bridge = bridge;
            this.proxyWidget = bridge != null ? createProxy(bridge) : null;
        }

        private Object createProxy(ReflectionBridge b) {
            return Proxy.newProxyInstance(
                b.focusableWidgetClass.getClassLoader(),
                new Class<?>[] { b.focusableWidgetClass },
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("equals".equals(name) && method.getParameterCount() == 1) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name) && method.getParameterCount() == 0) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(name) && method.getParameterCount() == 0) {
                        return "RodelUiIMBlockerWidget";
                    }
                    if ("getFocusContainer".equals(name) && method.getParameterCount() == 0) {
                        return b.minecraftContainer;
                    }
                    if ("getGuiScale".equals(name) && method.getParameterCount() == 0) {
                        return b.getGuiScaleMethod.invoke(b.minecraftContainer);
                    }
                    if ("getFontHeight".equals(name) && method.getParameterCount() == 0) {
                        return hasBounds ? Math.max(8, Math.min(18, (int) Math.round(guiH - 4.0))) : 10;
                    }
                    if ("getBoundsAbs".equals(name) && method.getParameterCount() == 0) {
                        if (!hasBounds) {
                            return b.rectEmpty;
                        }
                        double scale = ((Number) b.getGuiScaleMethod.invoke(b.minecraftContainer)).doubleValue();
                        return b.rectCtor.newInstance(scale, guiX, guiY, guiW, guiH);
                    }
                    if ("getCaretPos".equals(name) && method.getParameterCount() == 0) {
                        if (!hasBounds) {
                            return b.pointTopLeft;
                        }
                        double scale = ((Number) b.getGuiScaleMethod.invoke(b.minecraftContainer)).doubleValue();
                        return b.pointCtor.newInstance(scale, 0.0, 2.0);
                    }
                    if ("isRenderable".equals(name) && method.getParameterCount() == 0) {
                        return Boolean.TRUE;
                    }
                    if ("getPreferredState".equals(name) && method.getParameterCount() == 0) {
                        return Boolean.TRUE;
                    }
                    if ("getPreferredEnglishState".equals(name) && method.getParameterCount() == 0) {
                        return Boolean.FALSE;
                    }
                    if (method.isDefault()) {
                        return InvocationHandler.invokeDefault(proxy, method, args != null ? args : new Object[0]);
                    }
                    return null;
                }
            );
        }

        public void sync(boolean active, boolean hasBounds, double guiX, double guiY, double guiW, double guiH) {
            if (bridge == null || proxyWidget == null) {
                return;
            }
            if (active) {
                boolean hadBounds = this.hasBounds;
                this.hasBounds = hasBounds;
                if (hasBounds) {
                    this.guiX = guiX;
                    this.guiY = guiY;
                    this.guiW = guiW;
                    this.guiH = guiH;
                }
                try {
                    boolean acquiredFocus = !isFocusOwner();
                    if (acquiredFocus) {
                        bridge.requestFocusMethod.invoke(bridge.minecraftContainer, proxyWidget);
                    }
                    if (acquiredFocus || (!hadBounds && hasBounds)) {
                        bridge.updateCompositionFontSizeMethod.invoke(null);
                    }
                    bridge.updateCaretPositionMethod.invoke(null);
                } catch (Throwable t) {
                    if (!loggedSyncError) {
                        loggedSyncError = true;
                        LOGGER.warn("IMBlocker focus sync failed: {}", t.toString(), t);
                    }
                }
            } else {
                release();
            }
        }

        public void release() {
            this.hasBounds = false;
            if (bridge == null || proxyWidget == null) {
                return;
            }
            try {
                bridge.removeFocusMethod.invoke(bridge.minecraftContainer, proxyWidget);
            } catch (Throwable t) {
                LOGGER.debug("IMBlocker focus release skipped: {}", t.toString());
            }
        }

        public boolean isFocusOwner() {
            if (bridge == null || proxyWidget == null) {
                return false;
            }
            try {
                return bridge.getFocusOwnerMethod.invoke(null) == proxyWidget;
            } catch (Throwable t) {
                return false;
            }
        }

        public void clearComposition() {
            if (bridge == null || bridge.preeditOverlayInstance == null || bridge.preeditContentUpdatedMethod == null) {
                return;
            }
            try {
                bridge.preeditContentUpdatedMethod.invoke(bridge.preeditOverlayInstance, new Object[] { null });
            } catch (Throwable t) {
                LOGGER.debug("IMBlocker preedit clear skipped: {}", t.toString());
            }
        }

        public boolean isComposing() {
            if (bridge == null || bridge.preeditOverlayInstance == null || bridge.preEditTextField == null) {
                return false;
            }
            try {
                Object value = bridge.preEditTextField.get(bridge.preeditOverlayInstance);
                return value instanceof String s && !s.isEmpty();
            } catch (Throwable t) {
                return false;
            }
        }
    }

    private static final class ReflectionBridge {
        final Class<?> focusableWidgetClass;
        final Object minecraftContainer;
        final Method requestFocusMethod;
        final Method removeFocusMethod;
        final Method getGuiScaleMethod;
        final Method getFocusOwnerMethod;
        final Method updateCaretPositionMethod;
        final Method updateCompositionFontSizeMethod;
        final Constructor<?> rectCtor;
        final Object rectEmpty;
        final Constructor<?> pointCtor;
        final Object pointTopLeft;
        final Object preeditOverlayInstance;
        final Method preeditContentUpdatedMethod;
        final Field preEditTextField;

        private ReflectionBridge(
            Class<?> focusableWidgetClass,
            Object minecraftContainer,
            Method requestFocusMethod,
            Method removeFocusMethod,
            Method getGuiScaleMethod,
            Method getFocusOwnerMethod,
            Method updateCaretPositionMethod,
            Method updateCompositionFontSizeMethod,
            Constructor<?> rectCtor,
            Object rectEmpty,
            Constructor<?> pointCtor,
            Object pointTopLeft,
            Object preeditOverlayInstance,
            Method preeditContentUpdatedMethod,
            Field preEditTextField
        ) {
            this.focusableWidgetClass = focusableWidgetClass;
            this.minecraftContainer = minecraftContainer;
            this.requestFocusMethod = requestFocusMethod;
            this.removeFocusMethod = removeFocusMethod;
            this.getGuiScaleMethod = getGuiScaleMethod;
            this.getFocusOwnerMethod = getFocusOwnerMethod;
            this.updateCaretPositionMethod = updateCaretPositionMethod;
            this.updateCompositionFontSizeMethod = updateCompositionFontSizeMethod;
            this.rectCtor = rectCtor;
            this.rectEmpty = rectEmpty;
            this.pointCtor = pointCtor;
            this.pointTopLeft = pointTopLeft;
            this.preeditOverlayInstance = preeditOverlayInstance;
            this.preeditContentUpdatedMethod = preeditContentUpdatedMethod;
            this.preEditTextField = preEditTextField;
        }

        static ReflectionBridge discover() {
            try {
                Class<?> focusContainerClass = Class.forName("io.github.reserveword.imblocker.common.gui.FocusContainer");
                Class<?> focusableWidgetClass = Class.forName("io.github.reserveword.imblocker.common.gui.FocusableWidget");
                Class<?> focusManagerClass = Class.forName("io.github.reserveword.imblocker.common.gui.FocusManager");
                Class<?> imManagerClass = Class.forName("io.github.reserveword.imblocker.common.IMManager");
                Class<?> rectClass = Class.forName("io.github.reserveword.imblocker.common.gui.Rectangle");
                Class<?> pointClass = Class.forName("io.github.reserveword.imblocker.common.gui.Point");

                Object minecraftContainer = focusContainerClass.getField("MINECRAFT").get(null);
                Method requestFocus = focusContainerClass.getMethod("requestFocus", focusableWidgetClass);
                Method removeFocus = focusContainerClass.getMethod("removeFocus", focusableWidgetClass);
                Method getGuiScale = focusContainerClass.getMethod("getGuiScale");
                Method getFocusOwner = focusManagerClass.getMethod("getFocusOwner");
                Method updateCaretPosition = imManagerClass.getMethod("updateCaretPosition");
                Method updateCompositionFontSize = imManagerClass.getMethod("updateCompositionFontSize");
                Constructor<?> rectCtor = rectClass.getConstructor(double.class, double.class, double.class, double.class, double.class);
                Object rectEmpty = rectClass.getField("EMPTY").get(null);
                Constructor<?> pointCtor = pointClass.getConstructor(double.class, double.class, double.class);
                Object pointTopLeft = pointClass.getField("TOP_LEFT").get(null);

                Object preeditOverlayInstance = null;
                Method preeditContentUpdated = null;
                Field preEditTextField = null;
                try {
                    Class<?> preeditOverlayClass = Class.forName(
                        "io.github.reserveword.imblocker.common.gui.UniversalIMEPreeditOverlay"
                    );
                    Method getInstance = preeditOverlayClass.getMethod("getInstance");
                    preeditOverlayInstance = getInstance.invoke(null);
                    preeditContentUpdated = preeditOverlayClass.getMethod("preeditContentUpdated", PreeditEvent.class);
                    preEditTextField = preeditOverlayClass.getDeclaredField("preEditText");
                    preEditTextField.setAccessible(true);
                } catch (Throwable ignored) {
                    // Preedit overlay hook is optional; focus & caret bridge still functions without it.
                }

                LOGGER.info("Detected IMBlocker runtime; enabled FocusContainer.MINECRAFT IME compatibility bridge");
                return new ReflectionBridge(
                    focusableWidgetClass,
                    minecraftContainer,
                    requestFocus,
                    removeFocus,
                    getGuiScale,
                    getFocusOwner,
                    updateCaretPosition,
                    updateCompositionFontSize,
                    rectCtor,
                    rectEmpty,
                    pointCtor,
                    pointTopLeft,
                    preeditOverlayInstance,
                    preeditContentUpdated,
                    preEditTextField
                );
            } catch (ClassNotFoundException ignored) {
                return null;
            } catch (Throwable t) {
                LOGGER.warn("IMBlocker classes found but compatibility bridge failed to initialize: {}", t.toString());
                return null;
            }
        }
    }
}

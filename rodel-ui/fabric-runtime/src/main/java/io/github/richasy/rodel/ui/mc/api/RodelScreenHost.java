package io.github.richasy.rodel.ui.mc.api;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.IMBlockerCompat;
import io.github.richasy.rodel.ui.mc.adapter.InputMapper;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLKeyboard;

import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Reusable screen host encapsulating {@link UiRoot}, 0.5x design-scale normalization,
 * live theme &amp; hot-reload token synchronization, SDL 3.4 input/IME/cursor/clipboard
 * integration, and {@link RenderPearlCanvas} rendering.
 *
 * <p>Consumed directly by {@link RodelScreen} for external mods and via composition by
 * specialized vanilla-screen replacements such as {@code RodelTitleScreen}.
 */
public final class RodelScreenHost {
    public static final float DESIGN_SCALE = 0.5f;
    private static final float DEFAULT_THEME_TRANSITION_SECONDS = 0.22f;

    private final UiRoot uiRoot = new UiRoot(null);
    private final IMBlockerCompat.HostHandle imBlockerHandle = IMBlockerCompat.createHostHandle();
    private final GuiEventListener textInputListener = new GuiEventListener() {
        @Override
        public boolean preeditUpdated(PreeditEvent event) {
            if (inTextInputFocusSync) {
                return false;
            }
            return RodelScreenHost.this.preeditUpdated(event);
        }

        @Override
        public boolean capturesInput() {
            return capturesTextInput();
        }

        @Override
        public void setFocused(boolean focused) {
            if (!focused) {
                clearFocus();
            }
        }

        @Override
        public boolean isFocused() {
            return capturesTextInput();
        }
    };
    private Minecraft activeMinecraft;
    private boolean hostTextInputActive;
    private boolean inTextInputFocusSync;
    private float logicalWidth;
    private float logicalHeight;
    private long lastFrameNanos = System.nanoTime();
    private boolean resetFrameClock = true;
    private float elapsedSeconds;
    private float smoothParallaxX;
    private float smoothParallaxY;

    public RodelScreenHost() {
        uiRoot.setPlatformServices(new PlatformServices() {
            @Override
            public String getClipboard() {
                Minecraft mc = activeMinecraft;
                if (mc == null || mc.keyboardHandler == null) {
                    return "";
                }
                String value = mc.keyboardHandler.getClipboard();
                return value != null ? value : "";
            }

            @Override
            public void setClipboard(String text) {
                Minecraft mc = activeMinecraft;
                if (mc != null && mc.keyboardHandler != null) {
                    mc.keyboardHandler.setClipboard(text != null ? text : "");
                }
            }

            @Override
            public void setCursor(CursorShape shape) {
                Minecraft mc = activeMinecraft;
                if (mc != null && mc.getWindow() != null
                    && (mc.options == null || mc.options.allowCursorChanges().get())
                ) {
                    mc.getWindow().selectCursor(toMcCursor(shape));
                }
            }

            @Override
            public void updateTextInput(boolean active, @Nullable Rect logicalBounds) {
                Minecraft mc = activeMinecraft;
                if (mc == null || mc.textInputManager() == null) {
                    uiRoot.invalidateTextInputSync();
                    return;
                }
                boolean hasBounds = active && logicalBounds != null && !logicalBounds.isEmpty();
                double guiX = 0.0;
                double guiY = 0.0;
                double guiW = 2.0;
                double guiH = 14.0;
                if (hasBounds) {
                    guiX = Math.max(0.0, logicalBounds.x() * DESIGN_SCALE);
                    guiY = Math.max(0.0, logicalBounds.y() * DESIGN_SCALE);
                    guiW = Math.max(2.0, logicalBounds.width() * DESIGN_SCALE);
                    guiH = Math.max(10.0, logicalBounds.height() * DESIGN_SCALE);
                }
                if (IMBlockerCompat.isAvailable()) {
                    hostTextInputActive = active;
                    imBlockerHandle.sync(active, hasBounds, guiX, guiY, guiW, guiH);
                    return;
                }
                if (hasBounds) {
                    // TextInputManager.setTextInputArea(left, top, right, bottom) expects GUI-scaled coordinates
                    // and converts them internally using window.getGuiScale() / window.getPixelDensity().
                    int x0 = (int) Math.round(guiX);
                    int y0 = (int) Math.round(guiY);
                    int x1 = Math.max(x0 + 1, Math.round(logicalBounds.right() * DESIGN_SCALE));
                    int y1 = Math.max(y0 + 1, Math.round(logicalBounds.bottom() * DESIGN_SCALE));
                    mc.textInputManager().setTextInputArea(x0, y0, x1, y1);
                }
                long handle = mc.getWindow() != null ? mc.getWindow().handle() : 0L;
                boolean sdlInactiveWhileActive = active && handle != 0L && !SDLKeyboard.SDL_TextInputActive(handle);
                if (active != hostTextInputActive || sdlInactiveWhileActive) {
                    if (sdlInactiveWhileActive) {
                        // Reset TextInputManager's cached enabled flag so startTextInput actually invokes SDL_StartTextInput.
                        mc.textInputManager().stopTextInput();
                    }
                    hostTextInputActive = active;
                    inTextInputFocusSync = true;
                    try {
                        mc.onTextInputFocusChange(textInputListener, active);
                    } finally {
                        inTextInputFocusSync = false;
                    }
                }
            }

            @Override
            public void clearTextInputComposition() {
                Minecraft mc = activeMinecraft;
                if (mc != null && mc.getWindow() != null) {
                    long handle = mc.getWindow().handle();
                    if (handle != 0L && SDLKeyboard.SDL_TextInputActive(handle)) {
                        SDLKeyboard.SDL_ClearComposition(handle);
                    }
                }
                imBlockerHandle.clearComposition();
            }
        });
    }

    public UiRoot uiRoot() {
        return uiRoot;
    }

    public void bindMinecraft(Minecraft minecraft) {
        if (minecraft != null && this.activeMinecraft != minecraft) {
            this.activeMinecraft = minecraft;
            this.hostTextInputActive = false;
            uiRoot.invalidateTextInputSync();
        }
    }

    public float logicalWidth() {
        return logicalWidth;
    }

    public float logicalHeight() {
        return logicalHeight;
    }

    public float elapsedSeconds() {
        return elapsedSeconds;
    }

    public float smoothParallaxX() {
        return smoothParallaxX;
    }

    public float smoothParallaxY() {
        return smoothParallaxY;
    }

    public static boolean isHighContrast(Minecraft minecraft) {
        return minecraft != null && minecraft.options.highContrast().get();
    }

    private static CursorType toMcCursor(CursorShape shape) {
        if (shape == null) {
            return CursorTypes.ARROW;
        }
        return switch (shape) {
            case DEFAULT -> CursorTypes.ARROW;
            case IBEAM -> CursorTypes.IBEAM;
            case POINTER -> CursorTypes.POINTING_HAND;
            case RESIZE_EW -> CursorTypes.RESIZE_EW;
            case RESIZE_NS -> CursorTypes.RESIZE_NS;
            case NOT_ALLOWED -> CursorTypes.NOT_ALLOWED;
        };
    }

    public UiTheme resolveTheme(Minecraft minecraft, ThemeMode preferredMode) {
        if (isHighContrast(minecraft)) {
            return RodelThemes.HIGH_CONTRAST;
        }
        UiTheme base = RodelThemes.of(preferredMode != null ? preferredMode : RodelUiConfig.get().preferredThemeMode());
        TokenOverrides overrides = TokenHotReloader.poll();
        if (overrides.reducedMotion() != null) {
            uiRoot.motion().setReducedMotion(overrides.reducedMotion());
        }
        return overrides.applyTo(base);
    }

    public void attachTree(Box root, UiTheme initialTheme, float initialLogicalWidth, float initialLogicalHeight) {
        if (initialTheme != null) {
            uiRoot.setTheme(initialTheme);
        }
        this.logicalWidth = Math.max(1f, initialLogicalWidth);
        this.logicalHeight = Math.max(1f, initialLogicalHeight);
        this.resetFrameClock = true;
        uiRoot.setRoot(root);
    }

    public void setTree(Box root) {
        uiRoot.setRoot(root);
    }

    public void transitionTheme(UiTheme target) {
        if (target != null && !target.equals(uiRoot.targetTheme())) {
            uiRoot.transitionTheme(target, DEFAULT_THEME_TRANSITION_SECONDS);
        }
    }

    /**
     * Advances frame timing, smooth parallax, theme cross-fade, and renders the full declarative tree.
     */
    public float render(
        Minecraft minecraft,
        Font font,
        GuiGraphicsExtractor graphics,
        int guiWidth,
        int guiHeight,
        int mouseX,
        int mouseY,
        ThemeMode preferredMode,
        Supplier<String> inspectorTelemetrySupplier,
        BiFunction<Float, Float, Box> rebuildOnResizeIfNeeded
    ) {
        bindMinecraft(minecraft);
        float nextW = Math.max(1f, guiWidth / DESIGN_SCALE);
        float nextH = Math.max(1f, guiHeight / DESIGN_SCALE);
        boolean resized = Math.abs(nextW - logicalWidth) > 1f || Math.abs(nextH - logicalHeight) > 1f;
        logicalWidth = nextW;
        logicalHeight = nextH;
        if (resized && rebuildOnResizeIfNeeded != null) {
            Box rebuilt = rebuildOnResizeIfNeeded.apply(logicalWidth, logicalHeight);
            if (rebuilt != null) {
                uiRoot.setRoot(rebuilt);
            }
        }

        transitionTheme(resolveTheme(minecraft, preferredMode));

        if (uiRoot.inspector().isEnabled() && inspectorTelemetrySupplier != null) {
            uiRoot.inspector().setExtraTelemetry(inspectorTelemetrySupplier.get());
        }

        uiRoot.pointerMoved(mouseX / DESIGN_SCALE, mouseY / DESIGN_SCALE);

        long now = System.nanoTime();
        float dt;
        if (resetFrameClock) {
            resetFrameClock = false;
            lastFrameNanos = now;
            // Render frame 0 at the exact animation start state so heavy screen init never skips opening choreography.
            dt = 0.001f;
        } else {
            dt = Math.max(0.001f, Math.min(0.05f, (now - lastFrameNanos) / 1_000_000_000f));
            lastFrameNanos = now;
        }
        elapsedSeconds += dt;

        float targetPx = guiWidth > 0 ? Math.max(-1f, Math.min(1f, (mouseX / (float) guiWidth) * 2f - 1f)) : 0f;
        float targetPy = guiHeight > 0 ? Math.max(-1f, Math.min(1f, (mouseY / (float) guiHeight) * 2f - 1f)) : 0f;
        float lerpAlpha = Math.min(1f, dt * 4.5f);
        smoothParallaxX += (targetPx - smoothParallaxX) * lerpAlpha;
        smoothParallaxY += (targetPy - smoothParallaxY) * lerpAlpha;

        RenderPearlCanvas canvas = new RenderPearlCanvas(graphics, font, DESIGN_SCALE);
        canvas.begin();
        uiRoot.render(canvas, logicalWidth, logicalHeight, dt, canvas.measurer());
        canvas.end();

        if (uiRoot.capturesTextInput()) {
            long handle = (minecraft != null && minecraft.getWindow() != null) ? minecraft.getWindow().handle() : 0L;
            if (IMBlockerCompat.isAvailable()) {
                if (!imBlockerHandle.isFocusOwner()) {
                    uiRoot.invalidateTextInputSync();
                    uiRoot.syncTextInputState();
                }
                if (handle != 0L && !SDLKeyboard.SDL_TextInputActive(handle)) {
                    SDLKeyboard.SDL_StartTextInput(handle);
                }
            } else if (handle != 0L && !SDLKeyboard.SDL_TextInputActive(handle)) {
                uiRoot.invalidateTextInputSync();
                uiRoot.syncTextInputState();
            }
        }

        if (minecraft != null && (minecraft.options == null || minecraft.options.allowCursorChanges().get())) {
            graphics.requestCursor(toMcCursor(uiRoot.currentCursor()));
        }
        return dt;
    }

    public boolean mouseClicked(MouseButtonEvent event) {
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (coreBtn < 0) {
            return false;
        }
        if (uiRoot.capturesTextInput() && imBlockerHandle.isComposing()) {
            uiRoot.platform().clearTextInputComposition();
        }
        return uiRoot.pointerDown((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE), coreBtn);
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (coreBtn < 0) {
            return false;
        }
        return uiRoot.pointerUp((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE), coreBtn);
    }

    public boolean mouseDragged(MouseButtonEvent event) {
        uiRoot.pointerMoved((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE));
        return uiRoot.hasPressedNode();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return uiRoot.mouseScrolled((float) (mouseX / DESIGN_SCALE), (float) (mouseY / DESIGN_SCALE), scrollX, scrollY);
    }

    public boolean keyPressed(KeyEvent event) {
        if (uiRoot.capturesTextInput() && imBlockerHandle.isComposing()) {
            if (event.isEscape()) {
                uiRoot.platform().clearTextInputComposition();
            }
            return true;
        }
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        int coreMod = InputMapper.toCoreModifiers(event.modifiers());
        return coreKey >= 0 && uiRoot.keyDown(coreKey, coreMod);
    }

    public boolean keyReleased(KeyEvent event) {
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        int coreMod = InputMapper.toCoreModifiers(event.modifiers());
        return coreKey >= 0 && uiRoot.keyUp(coreKey, coreMod);
    }

    public boolean charTyped(CharacterEvent event) {
        return event != null && uiRoot.charTyped(event.codepoint());
    }

    public boolean preeditUpdated(PreeditEvent event) {
        PreeditState state = event == null
            ? PreeditState.EMPTY
            : new PreeditState(event.fullText(), event.caretPosition(), event.blocks(), event.focusedBlock());
        return uiRoot.preeditUpdated(state);
    }

    public boolean capturesTextInput() {
        return uiRoot.capturesTextInput();
    }

    public boolean isComposingText() {
        return uiRoot.isComposingText() || (uiRoot.capturesTextInput() && imBlockerHandle.isComposing());
    }

    public void clearFocus() {
        uiRoot.focus(null);
    }

    public void onRemoved(Minecraft minecraft) {
        Minecraft mc = minecraft != null ? minecraft : activeMinecraft;
        if (mc != null && activeMinecraft == null) {
            activeMinecraft = mc;
        }
        uiRoot.focus(null);
        if (mc != null) {
            if (IMBlockerCompat.isAvailable()) {
                imBlockerHandle.release();
            } else if (hostTextInputActive) {
                hostTextInputActive = false;
                inTextInputFocusSync = true;
                try {
                    mc.onTextInputFocusChange(textInputListener, false);
                } finally {
                    inTextInputFocusSync = false;
                }
            }
            if (!IMBlockerCompat.isAvailable() && mc.textInputManager() != null) {
                mc.textInputManager().stopTextInput(textInputListener);
            }
            if (mc.getWindow() != null) {
                mc.getWindow().selectCursor(CursorTypes.ARROW);
            }
        } else {
            imBlockerHandle.release();
        }
        hostTextInputActive = false;
        activeMinecraft = null;
        uiRoot.invalidateTextInputSync();
    }
}

package io.github.richasy.rodel.ui.mc.compat.jei;

import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.common.Internal;
import mezz.jei.common.config.IClientToggleState;
import mezz.jei.fabric.events.JeiScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;

/**
 * JEI-dependent runtime hooks loaded lazily only when {@link RodelJeiBridge#isJeiLoaded()} is true.
 */
public final class JeiRuntimeHooks {
    private static volatile @Nullable IJeiRuntime activeRuntime;

    private JeiRuntimeHooks() {}

    static void setRuntime(@Nullable IJeiRuntime runtime) {
        activeRuntime = runtime;
    }

    public static @Nullable IJeiRuntime runtime() {
        IJeiRuntime current = activeRuntime;
        if (current != null) {
            return current;
        }
        return Internal.getOptionalJeiRuntime().orElse(null);
    }

    static boolean isOverlayEnabled() {
        try {
            if (runtime() == null) {
                return false;
            }
            IClientToggleState toggleState = Internal.getClientToggleState();
            return toggleState != null && toggleState.isOverlayEnabled();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static float reservedRightDockLogicalPx(float viewportLogicalWidth) {
        if (RodelJeiBridge.isOverhaulActive()) {
            return RodelJeiDockOverlay.reservedRightDockLogicalPx(viewportLogicalWidth);
        }
        if (viewportLogicalWidth < 960f || !isOverlayEnabled()) {
            return 0f;
        }
        return Math.min(308f, Math.max(216f, Math.round(viewportLogicalWidth * 0.192f)));
    }

    static void invokeDrawForeground(
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY
    ) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.identity();
        try {
            graphics.nextStratum();
            if (RodelJeiBridge.isOverhaulActive()) {
                RodelJeiDockOverlay.get().render(screen, graphics, mouseX, mouseY);
            } else {
                JeiScreenEvents.DRAW_FOREGROUND.invoker().drawForeground(screen, graphics, mouseX, mouseY);
            }
            graphics.nextStratum();
        } finally {
            pose.popMatrix();
        }
    }

    static boolean isDockTextInputCaptured() {
        return RodelJeiDockOverlay.get().capturesTextInput();
    }

    static void clearDockFocus() {
        RodelJeiDockOverlay.get().clearFocus();
    }

    static boolean onDockPreedit(PreeditEvent event) {
        return RodelJeiDockOverlay.get().preeditUpdated(event);
    }

    static boolean onDockCharTyped(CharacterEvent event) {
        return RodelJeiDockOverlay.get().charTyped(event);
    }

    static boolean onDockKeyReleased(KeyEvent event) {
        return RodelJeiDockOverlay.get().keyReleased(event);
    }
}

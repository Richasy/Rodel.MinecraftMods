package io.github.richasy.rodel.ui.mc.compat.jei;

import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;

/**
 * Optional runtime bridge between {@code :fabric} and JEI with zero direct JEI type references so
 * {@code rodel_ui} remains 100% standalone when JEI is absent.
 */
public final class RodelJeiBridge {
    private static final boolean JEI_LOADED = FabricLoader.getInstance().isModLoaded("jei");

    private RodelJeiBridge() {}

    public static boolean isJeiLoaded() {
        return JEI_LOADED;
    }

    public static boolean isOverhaulActive() {
        return JEI_LOADED && RodelOverhaulConfig.get().jeiOverhaulEnabled();
    }

    /**
     * Opts JEI screens into Rodel's 0px architectural smoked-glass tooltip frame whenever JEI
     * overhaul is active.
     */
    public static void registerTooltips() {
        if (!JEI_LOADED) {
            return;
        }
        RodelUiExtensions.registerTooltipStylePredicate(
            "rodel_jei",
            screen -> isOverhaulActive()
                && screen != null
                && screen.getClass().getName().startsWith("mezz.jei.")
        );
    }

    /**
     * Returns the right-edge dock reserve in Rodel logical pixels (2.0x GUI pixels) to leave room
     * for Rodel's native JEI Companion Dock alongside Rodel containers, or {@code 0f} when JEI is
     * absent or hidden via {@code Ctrl+O}.
     */
    public static float reservedRightDockLogicalPx(float viewportLogicalWidth) {
        if (!JEI_LOADED) {
            return 0f;
        }
        return JeiRuntimeHooks.reservedRightDockLogicalPx(viewportLogicalWidth);
    }

    /**
     * Renders Rodel's native JEI Companion Dock (or fallback JEI overlay) cleanly at identity pose
     * right above container chrome and strictly beneath carried cursor items and tooltips.
     */
    public static void renderContainerOverlayForeground(
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY
    ) {
        if (!JEI_LOADED || screen == null || graphics == null) {
            return;
        }
        JeiRuntimeHooks.invokeDrawForeground(screen, graphics, mouseX, mouseY);
    }

    public static boolean isDockTextInputCaptured() {
        return isOverhaulActive() && JeiRuntimeHooks.isDockTextInputCaptured();
    }

    public static void clearDockFocus() {
        if (isOverhaulActive()) {
            JeiRuntimeHooks.clearDockFocus();
        }
    }

    public static boolean onDockPreedit(PreeditEvent event) {
        return isOverhaulActive() && JeiRuntimeHooks.onDockPreedit(event);
    }

    public static boolean onDockCharTyped(CharacterEvent event) {
        return isOverhaulActive() && JeiRuntimeHooks.onDockCharTyped(event);
    }

    public static boolean onDockKeyReleased(KeyEvent event) {
        return isOverhaulActive() && JeiRuntimeHooks.onDockKeyReleased(event);
    }
}

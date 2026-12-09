package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiThemeRenderer;
import mezz.jei.common.gui.JeiGuiColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically maps JEI's {@link JeiGuiColors.GuiColor} tokens to live Rodel {@code UiTheme}
 * palette tokens so recipe labels, costs, cooking times, search text, and overlays maintain full
 * WCAG contrast across Dark, Light, and High-Contrast modes.
 */
@Mixin(value = JeiGuiColors.class, remap = false)
public abstract class JeiGuiColorsMixin {
    @Inject(method = "getColor", at = @At("HEAD"), cancellable = true)
    private static void rodelUi$resolveThemeColor(
        JeiGuiColors.GuiColor color,
        CallbackInfoReturnable<Integer> cir
    ) {
        if (RodelJeiBridge.isOverhaulActive() && color != null) {
            cir.setReturnValue(RodelJeiThemeRenderer.resolveGuiColor(color));
        }
    }
}

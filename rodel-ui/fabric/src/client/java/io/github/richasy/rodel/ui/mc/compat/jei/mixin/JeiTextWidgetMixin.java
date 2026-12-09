package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiThemeRenderer;
import mezz.jei.common.gui.elements.TextWidget;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Upgrades JEI's {@link TextWidget} (used for cooking times, XP rewards, brewing steps, composting
 * chances, and third-party modded recipe annotations) to FreeType 2 MiSans with dynamic Dark /
 * Light / High-Contrast WCAG contrast adaptation.
 */
@Mixin(value = TextWidget.class, remap = false)
public abstract class JeiTextWidgetMixin {
    @Redirect(
        method = "drawWidget",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V"
        )
    )
    private static void rodelUi$drawContrastAdaptedFreeTypeText(
        GuiGraphicsExtractor graphics,
        Font font,
        FormattedCharSequence text,
        int x,
        int y,
        int color,
        boolean shadow
    ) {
        if (RodelJeiBridge.isOverhaulActive()) {
            RodelJeiThemeRenderer.drawTextWidgetSequence(graphics, font, text, x, y, color, shadow);
        } else {
            graphics.text(font, text, x, y, color, shadow);
        }
    }
}

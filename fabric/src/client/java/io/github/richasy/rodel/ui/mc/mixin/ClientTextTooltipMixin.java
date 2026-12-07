package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.container.RodelContainerTooltipRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes tooltip text measurement and rendering through Rodel's FreeType 2 MiSans font engine
 * while a Rodel container screen is open, preserving Minecraft item rarity colors, bold/underline/
 * strikethrough styling, and automatic fallback for custom resource-pack or obfuscated fonts.
 */
@Mixin(ClientTextTooltip.class)
public abstract class ClientTextTooltipMixin {
    @Shadow
    @Final
    private FormattedCharSequence text;

    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    private void rodelUi$measureWidth(Font font, CallbackInfoReturnable<Integer> cir) {
        int customWidth = RodelContainerTooltipRenderer.measureStyledTooltipWidth(this.text);
        if (customWidth >= 0) {
            cir.setReturnValue(customWidth);
        }
    }

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    private void rodelUi$measureHeight(Font font, CallbackInfoReturnable<Integer> cir) {
        int customHeight = RodelContainerTooltipRenderer.measureStyledTooltipHeight(this.text);
        if (customHeight > 0) {
            cir.setReturnValue(customHeight);
        }
    }

    @Inject(method = "extractText", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractText(
        GuiGraphicsExtractor graphics,
        Font font,
        int x,
        int y,
        CallbackInfo ci
    ) {
        if (RodelContainerTooltipRenderer.renderStyledTooltipText(graphics, this.text, x, y)) {
            ci.cancel();
        }
    }
}

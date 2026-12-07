package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.container.RodelContainerTooltipRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla's purple pixel-art tooltip background with Rodel's crisp 0px architectural
 * smoked-glass tooltip frame whenever a Rodel container screen is active and no custom datapack
 * {@code TOOLTIP_STYLE} is specified.
 */
@Mixin(TooltipRenderUtil.class)
public abstract class TooltipRenderUtilMixin {
    @Inject(method = "extractTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void rodelUi$renderArchitecturalTooltipBackground(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int width,
        int height,
        @Nullable Identifier style,
        CallbackInfo ci
    ) {
        if (RodelContainerTooltipRenderer.shouldStyleTooltip(style)) {
            RodelContainerTooltipRenderer.renderArchitecturalTooltipBackground(graphics, x, y, width, height);
            ci.cancel();
        }
    }

    @Inject(method = "extractTooltipBackground", at = @At("RETURN"))
    private static void rodelUi$advanceStratumAfterCustomTooltipBackground(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int width,
        int height,
        @Nullable Identifier style,
        CallbackInfo ci
    ) {
        if (style != null && RodelContainerTooltipRenderer.shouldStyleTooltipText()) {
            graphics.nextStratum();
        }
    }
}

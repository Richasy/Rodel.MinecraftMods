package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.render.RodelTooltipRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla's purple pixel-art tooltip background with Rodel's sharp 0px architectural
 * smoked-glass tooltip frame whenever an active screen opts in via
 * {@link io.github.richasy.rodel.ui.mc.api.RodelTooltipStyleMarker} or
 * {@link io.github.richasy.rodel.ui.mc.api.RodelUiExtensions} and no custom datapack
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
        if (RodelTooltipRenderer.shouldStyleTooltip(style)) {
            RodelTooltipRenderer.renderArchitecturalTooltipBackground(graphics, x, y, width, height);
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
        if (style != null && RodelTooltipRenderer.shouldStyleTooltipText()) {
            graphics.nextStratum();
        }
    }
}

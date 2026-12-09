package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.ingame.RodelBundleTooltipRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientBundleTooltip;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces vanilla's sprite-based {@link ClientBundleTooltip} grid and progress bar with Rodel's
 * 0px architectural socket grid and FreeType MiSans labels whenever a Rodel container screen is
 * open.
 */
@Mixin(ClientBundleTooltip.class)
public abstract class ClientBundleTooltipMixin {
    @Shadow
    @Final
    private BundleContents contents;

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    private void rodelUi$getArchitecturalHeight(Font font, CallbackInfoReturnable<Integer> cir) {
        if (RodelBundleTooltipRenderer.shouldStyle()) {
            cir.setReturnValue(RodelBundleTooltipRenderer.getHeight(this.contents, font));
        }
    }

    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    private void rodelUi$getArchitecturalWidth(Font font, CallbackInfoReturnable<Integer> cir) {
        if (RodelBundleTooltipRenderer.shouldStyle()) {
            cir.setReturnValue(RodelBundleTooltipRenderer.WIDTH_GUI);
        }
    }

    @Inject(method = "extractImage", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractArchitecturalBundle(
        Font font,
        int x,
        int y,
        int width,
        int height,
        GuiGraphicsExtractor graphics,
        CallbackInfo ci
    ) {
        if (RodelBundleTooltipRenderer.shouldStyle()) {
            RodelBundleTooltipRenderer.render(this.contents, font, x, y, width, height, graphics);
            ci.cancel();
        }
    }
}

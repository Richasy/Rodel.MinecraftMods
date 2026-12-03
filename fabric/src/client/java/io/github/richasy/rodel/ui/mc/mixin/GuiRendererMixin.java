package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.AcrylicBlurEngine;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitle3DRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs RenderPearl offscreen passes (Stylized Living Backdrop -> 4-Level Progressive Dual-Kawase
 * Side Blur -> 16x SSAA 3D Beveled Stone Poster Title) before 2D GUI draws and releases all GPU
 * resources cleanly on shutdown.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(
        method = "render",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepare()V")
    )
    private void rodelUi$prepareOffscreenPasses(CallbackInfo ci) {
        StylizedBackdropRenderer.renderToMainTargetIfRequested();
        AcrylicBlurEngine.captureAndBlurBackdrop();
        PosterTitle3DRenderer.get().renderOffscreenIfRequested();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void rodelUi$releaseGpuResources(CallbackInfo ci) {
        StylizedBackdropRenderer.close();
        AcrylicBlurEngine.releaseTargets();
        PosterTitle3DRenderer.get().close();
        RodelFontEngine.get().close();
    }
}

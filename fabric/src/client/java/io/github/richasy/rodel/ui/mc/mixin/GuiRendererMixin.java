package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.AcrylicBlurEngine;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitle3DRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs RenderPearl offscreen passes (Dual-Kawase Acrylic blur + 2x SSAA 3D Poster Title)
 * immediately after Panorama drawing and releases GPU resources cleanly on shutdown.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(
        method = "render",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepare()V")
    )
    private void rodelUi$prepareOffscreenPasses(CallbackInfo ci) {
        AcrylicBlurEngine.captureAndBlurBackdrop();
        PosterTitle3DRenderer.get().renderOffscreenIfRequested();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void rodelUi$releaseGpuResources(CallbackInfo ci) {
        AcrylicBlurEngine.releaseTargets();
        PosterTitle3DRenderer.get().close();
        RodelFontEngine.get().close();
    }
}

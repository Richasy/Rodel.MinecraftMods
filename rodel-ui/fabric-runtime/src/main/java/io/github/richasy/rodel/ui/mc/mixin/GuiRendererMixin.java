package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.render.GpuResourceRegistry;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Single minimal RenderPearl lifecycle hook delegating ordered offscreen pre-GUI passes and
 * deterministic shutdown resource release to {@link GpuResourceRegistry}.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(
        method = "render",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepare()V")
    )
    private void rodelUi$prepareOffscreenPasses(CallbackInfo ci) {
        GpuResourceRegistry.runPreGuiPasses();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void rodelUi$releaseGpuResources(CallbackInfo ci) {
        GpuResourceRegistry.closeAll();
    }
}

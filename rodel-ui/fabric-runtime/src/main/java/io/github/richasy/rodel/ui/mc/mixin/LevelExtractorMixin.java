package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Scopes world-space entity render-state extraction so Rodel's pure client-side character
 * interaction pose applies exclusively to the local player in the 3D world without affecting
 * 2D GUI paper dolls (such as Skin Customization or degraded Inventory previews).
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Inject(method = "extractEntity", at = @At("HEAD"))
    private void rodelRuntime$beginWorldEntityExtraction(
        Entity entity,
        float partialTick,
        CallbackInfoReturnable<EntityRenderState> cir
    ) {
        ImmersiveCameraController.get().beginWorldEntityExtraction(entity);
    }

    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void rodelRuntime$endWorldEntityExtraction(
        Entity entity,
        float partialTick,
        CallbackInfoReturnable<EntityRenderState> cir
    ) {
        ImmersiveCameraController.get().endWorldEntityExtraction();
    }
}

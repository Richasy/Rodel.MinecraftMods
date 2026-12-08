package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.immersive.ImmersiveAvatarRenderStateAccess;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps worn Elytra wings aligned smoothly with the torso during pure client-side half-crouching.
 */
@Mixin(ElytraModel.class)
public abstract class ElytraModelMixin {
    @Shadow
    private ModelPart leftWing;

    @Shadow
    private ModelPart rightWing;

    @Inject(
        method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
        at = @At("TAIL")
    )
    private void rodelRuntime$alignWingsToImmersiveCrouch(HumanoidRenderState state, CallbackInfo ci) {
        if (state.isCrouching || !(state instanceof ImmersiveAvatarRenderStateAccess access)) {
            return;
        }
        float crouchWeight = access.rodel$crouchWeight();
        if (crouchWeight <= 0.001f) {
            return;
        }
        float drop = 3.0f * crouchWeight;
        leftWing.y += drop;
        rightWing.y += drop;
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersivePoseSpec;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveAvatarRenderStateAccess;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraMath;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stamps pure client-side immersive interaction pose weights onto world-extracted local player
 * {@link AvatarRenderState}s and smoothly offsets vertical ground contact during half-crouching.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = @At("TAIL")
    )
    private void rodelRuntime$extractImmersivePose(
        Avatar entity,
        AvatarRenderState state,
        float partialTick,
        CallbackInfo ci
    ) {
        if (!(state instanceof ImmersiveAvatarRenderStateAccess access)) {
            return;
        }
        access.rodel$clearImmersivePose();
        ImmersiveCameraController ctrl = ImmersiveCameraController.get();
        if (!ctrl.isExtractingLocalPlayerInWorld(entity)) {
            return;
        }
        float blend = ctrl.poseBlend();
        ImmersivePoseSpec spec = ctrl.activePoseSpec();
        if (blend <= 0.001f || !spec.isActive()) {
            return;
        }
        boolean creativeAirborne = entity instanceof Player player
            && player.getAbilities().flying
            && !player.onGround();
        ImmersivePoseSpec effectiveSpec = creativeAirborne ? spec.withoutGroundCrouch() : spec;
        float smooth = ImmersiveCameraMath.easeInOutSmooth(blend);
        access.rodel$setImmersivePose(
            smooth,
            effectiveSpec,
            ctrl.activePoseElapsedSeconds(),
            ctrl.activeInteractionPulse(),
            ctrl.isReducedMotionActive()
        );
        // Gently square the torso toward the locked camera reference yaw purely in render state
        // so the crouched character always presents a natural three-quarter front or bench stance.
        float targetBodyYaw = ctrl.lockedReferenceYawDeg();
        float bodyDelta = ImmersiveCameraMath.shortestAngleDelta(state.bodyRot, targetBodyYaw);
        state.bodyRot = state.bodyRot + bodyDelta * smooth * 0.85f;
        state.yRot = state.yRot * (1f - smooth * 0.85f);
    }

    @Inject(
        method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/world/phys/Vec3;",
        at = @At("RETURN"),
        cancellable = true
    )
    private void rodelRuntime$applyContinuousCrouchOffset(
        AvatarRenderState state,
        CallbackInfoReturnable<Vec3> cir
    ) {
        if (state.isCrouching || !(state instanceof ImmersiveAvatarRenderStateAccess access)) {
            return;
        }
        float crouchWeight = access.rodel$crouchWeight();
        if (crouchWeight <= 0.001f) {
            return;
        }
        Vec3 base = cir.getReturnValue();
        double drop = (-2.0 * state.scale / 16.0) * crouchWeight;
        cir.setReturnValue(base.add(0.0, drop, 0.0));
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersivePoseSpec;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveAvatarRenderStateAccess;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pure client-side bone blending for {@link HumanoidModel} (driving {@code PlayerModel}, skin
 * outer layers, {@code HumanoidArmorLayer}, {@code PlayerCapeModel}, and {@code ItemInHandLayer}
 * in unison) without altering entity pose or sending sneak packets.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Shadow
    public ModelPart head;

    @Shadow
    public ModelPart body;

    @Shadow
    public ModelPart rightArm;

    @Shadow
    public ModelPart leftArm;

    @Shadow
    public ModelPart rightLeg;

    @Shadow
    public ModelPart leftLeg;

    @Inject(
        method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
        at = @At("TAIL")
    )
    private void rodelRuntime$blendImmersivePose(HumanoidRenderState state, CallbackInfo ci) {
        if (!(state instanceof ImmersiveAvatarRenderStateAccess access)) {
            return;
        }
        float blend = access.rodel$poseBlend();
        ImmersivePoseSpec spec = access.rodel$poseSpec();
        if (blend <= 0.001f || !spec.isActive()) {
            return;
        }
        if (state.isPassenger || state.isFallFlying || state.isVisuallySwimming || state.swimAmount > 0.001f) {
            return;
        }

        float t = access.rodel$poseElapsedSeconds();
        float motionMask = access.rodel$poseReducedMotion() ? 0f : 1f;
        float pulse = access.rodel$interactionPulse() * motionMask;

        float rummageR = (float) Math.sin(t * spec.rummageSpeedHz() * Math.PI * 2.0) * spec.rummageAmplitudeRad() * motionMask;
        float rummageL = (float) Math.cos(t * spec.rummageSpeedHz() * Math.PI * 1.45 + 0.7) * spec.rummageAmplitudeRad() * 0.85f * motionMask;
        float headYawWave = (float) Math.sin(t * 0.95) * spec.headYawDriftRad() * motionMask;

        if (!state.isCrouching) {
            body.xRot = lerp(body.xRot, spec.bodyPitchRad(), blend);
            body.y += spec.bodyDropY() * blend;
            head.y += spec.headDropY() * blend;
            rightArm.y += spec.armDropY() * blend;
            leftArm.y += spec.armDropY() * blend;
            rightLeg.z += spec.rightLegOffsetZ() * blend;
            leftLeg.z += spec.leftLegOffsetZ() * blend;
            rightLeg.xRot += spec.rightLegPitchRad() * blend;
            leftLeg.xRot += spec.leftLegPitchRad() * blend;
        }

        head.xRot = lerp(head.xRot, spec.headPitchRad() + pulse * 0.06f, blend);
        head.yRot = lerp(head.yRot, headYawWave, blend);

        rightArm.xRot = lerp(rightArm.xRot, spec.rightArmPitchRad() + rummageR - pulse * 0.14f, blend);
        rightArm.yRot = lerp(rightArm.yRot, spec.rightArmYawRad() - pulse * 0.08f, blend);
        rightArm.zRot = lerp(rightArm.zRot, spec.rightArmRollRad(), blend);

        leftArm.xRot = lerp(leftArm.xRot, spec.leftArmPitchRad() + rummageL + pulse * 0.05f, blend);
        leftArm.yRot = lerp(leftArm.yRot, spec.leftArmYawRad(), blend);
        leftArm.zRot = lerp(leftArm.zRot, spec.leftArmRollRad(), blend);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}

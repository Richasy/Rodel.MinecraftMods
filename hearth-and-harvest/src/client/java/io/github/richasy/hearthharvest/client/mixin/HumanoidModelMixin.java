package io.github.richasy.hearthharvest.client.mixin;

import io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.ConsumeAnimationMath;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drives expressive third-person arm raising, chewing pulses, and cup/bottle drinking tilt
 * in {@link HumanoidModel#setupAnim(HumanoidRenderState)}.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends HumanoidRenderState> {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void hearthharvest$animateThirdPersonConsumeArm(T state, CallbackInfo ci) {
        var visuals = HearthConfigLoader.current().visuals();
        if (!visuals.enableEatingAnimations() || visuals.eatingAnimationIntensity() <= 0.0F || !state.isUsingItem) {
            return;
        }
        HumanoidArm activeArm = state.useItemHand == InteractionHand.MAIN_HAND ? state.mainArm : state.mainArm.getOpposite();
        ItemStack stack = state.getUseItemStackForArm(activeArm);
        if (stack.isEmpty()) {
            return;
        }
        ItemUseAnimation anim = stack.getUseAnimation();
        if (anim != ItemUseAnimation.EAT && anim != ItemUseAnimation.DRINK) {
            return;
        }
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        int totalTicks = consumable != null ? Math.max(1, consumable.consumeTicks()) : 32;
        float elapsed = state.ticksUsingItem(activeArm);
        float remaining = Math.max(0.0F, totalTicks - elapsed);

        ConsumeMotionStyle style = CulinaryRegistry.resolve(stack)
            .map(meta -> meta.motionStyle())
            .orElse(anim == ItemUseAnimation.DRINK ? ConsumeMotionStyle.BOTTLE_DRINK : ConsumeMotionStyle.STANDARD_EAT);

        boolean right = activeArm == HumanoidArm.RIGHT;
        ConsumeAnimationMath.ConsumePose pose = ConsumeAnimationMath.computePose(
            remaining,
            totalTicks,
            0.0F,
            style,
            right,
            visuals.eatingAnimationIntensity()
        );

        ModelPart armPart = right ? rightArm : leftArm;
        armPart.xRot = pose.thirdPersonArmPitchRadians();
        armPart.yRot = pose.thirdPersonArmYawRadians();
    }
}

package io.github.richasy.hearthharvest.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.ConsumeAnimationMath;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enhances first-person eating and drinking motion in Minecraft 26.3 with declarative progressive
 * bite shrinkage, opening inspection lift, and beverage raise-and-pour tilts.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {
    @Inject(
        method = "submitArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;applyEatTransform(Lcom/mojang/blaze3d/vertex/PoseStack;FLnet/minecraft/world/entity/HumanoidArm;FI)V",
            shift = At.Shift.AFTER
        )
    )
    private void hearthharvest$enhanceFirstPersonConsumeMotion(
        PlayerRenderState playerState,
        FirstPersonHandsAndItemsRenderState handsState,
        float partialTick,
        float xRot,
        InteractionHand hand,
        float swingProgress,
        ItemStack stack,
        float equipProgress,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        int packedLight,
        CallbackInfo ci
    ) {
        var visuals = HearthConfigLoader.current().visuals();
        if (!visuals.enableEatingAnimations() || visuals.eatingAnimationIntensity() <= 0.0F || stack.isEmpty()) {
            return;
        }
        int useDuration = hand == InteractionHand.MAIN_HAND ? handsState.mainHandUseDuration : handsState.offHandUseDuration;
        if (useDuration <= 0) {
            return;
        }
        ConsumeMotionStyle style = CulinaryRegistry.resolve(stack)
            .map(meta -> meta.motionStyle())
            .orElse(stack.getUseAnimation() == ItemUseAnimation.DRINK
                ? ConsumeMotionStyle.BOTTLE_DRINK
                : ConsumeMotionStyle.STANDARD_EAT);

        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm mainArm = playerState.avatarRenderState != null ? playerState.avatarRenderState.mainArm : HumanoidArm.RIGHT;
        HumanoidArm arm = mainHand ? mainArm : mainArm.getOpposite();

        ConsumeAnimationMath.ConsumePose pose = ConsumeAnimationMath.computePose(
            handsState.useItemRemainingTicks,
            useDuration,
            partialTick,
            style,
            arm == HumanoidArm.RIGHT,
            visuals.eatingAnimationIntensity()
        );

        poseStack.translate(pose.offsetX(), pose.offsetY(), pose.offsetZ());
        poseStack.rotateDegrees(Axis.XP, pose.rotXDegrees());
        poseStack.rotateDegrees(Axis.YP, pose.rotYDegrees());
        poseStack.rotateDegrees(Axis.ZP, pose.rotZDegrees());
        if (pose.itemScale() < 0.999F) {
            poseStack.scale(pose.itemScale(), pose.itemScale(), pose.itemScale());
        }
    }
}

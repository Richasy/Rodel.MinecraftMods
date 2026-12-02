package io.github.richasy.hearthharvest.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.ConsumeAnimationMath;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirrors progressive bite shrinkage and beverage pouring tilt onto third-person held items.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState> {
    @Inject(
        method = "submitArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
        )
    )
    private void hearthharvest$transformThirdPersonConsumedItem(
        S renderState,
        ItemStackRenderState itemState,
        ItemStack stack,
        HumanoidArm arm,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        int packedLight,
        CallbackInfo ci
    ) {
        var visuals = HearthConfigLoader.current().visuals();
        if (!visuals.enableEatingAnimations() || visuals.eatingAnimationIntensity() <= 0.0F || stack.isEmpty()) {
            return;
        }
        float elapsed = renderState.ticksUsingItem(arm);
        if (elapsed <= 0.0F) {
            return;
        }
        ItemUseAnimation anim = stack.getUseAnimation();
        if (anim != ItemUseAnimation.EAT && anim != ItemUseAnimation.DRINK) {
            return;
        }
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        int totalTicks = consumable != null ? Math.max(1, consumable.consumeTicks()) : 32;
        float remaining = Math.max(0.0F, totalTicks - elapsed);
        ConsumeMotionStyle style = CulinaryRegistry.resolve(stack)
            .map(meta -> meta.motionStyle())
            .orElse(anim == ItemUseAnimation.DRINK ? ConsumeMotionStyle.BOTTLE_DRINK : ConsumeMotionStyle.STANDARD_EAT);

        ConsumeAnimationMath.ConsumePose pose = ConsumeAnimationMath.computePose(
            remaining,
            totalTicks,
            0.0F,
            style,
            arm == HumanoidArm.RIGHT,
            visuals.eatingAnimationIntensity()
        );

        if (style.isDrinking()) {
            poseStack.rotateDegrees(Axis.XP, pose.rotXDegrees() * 0.55F);
        } else if (pose.itemScale() < 0.999F) {
            poseStack.scale(pose.itemScale(), pose.itemScale(), pose.itemScale());
        }
    }
}

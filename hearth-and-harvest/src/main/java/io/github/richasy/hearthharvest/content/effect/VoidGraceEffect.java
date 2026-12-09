package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * End-realm culinary traversal buff: gently lifts auto-step height (+0.5 blocks) and cushions
 * falls via native 26.3 entity attributes for effortless homestead and End-island navigation.
 */
public final class VoidGraceEffect extends MobEffect {
    public VoidGraceEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xA66EE8);
        addAttributeModifier(
            Attributes.STEP_HEIGHT,
            HearthHarvestApi.id("effect.void_grace_step"),
            0.5,
            AttributeModifier.Operation.ADD_VALUE
        );
        addAttributeModifier(
            Attributes.SAFE_FALL_DISTANCE,
            HearthHarvestApi.id("effect.void_grace_safe_fall"),
            3.5,
            AttributeModifier.Operation.ADD_VALUE
        );
        addAttributeModifier(
            Attributes.FALL_DAMAGE_MULTIPLIER,
            HearthHarvestApi.id("effect.void_grace_fall_damage"),
            -0.25,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
    }
}

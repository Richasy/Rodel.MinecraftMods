package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Orchard and craftsperson focus buff: extends block reach (+1.5 blocks) and adds subtle digging
 * fluency so tending trellises, fruit canopies, and farmstead roofs feels effortless.
 */
public final class ArtisanReachEffect extends MobEffect {
    public ArtisanReachEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xD4934A);
        addAttributeModifier(
            Attributes.BLOCK_INTERACTION_RANGE,
            HearthHarvestApi.id("effect.artisan_reach_range"),
            1.5,
            AttributeModifier.Operation.ADD_VALUE
        );
        addAttributeModifier(
            Attributes.BLOCK_BREAK_SPEED,
            HearthHarvestApi.id("effect.artisan_reach_speed"),
            0.08,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
    }
}

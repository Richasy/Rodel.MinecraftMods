package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Angling focus buff granted by caviar, roe quiche, and coastal feasts: boosts Luck and hooks
 * directly into {@code FishingSessionManager} to widen the reeling sweet-spot gauge and slightly
 * favor rare fish variants.
 */
public final class AnglerInstinctEffect extends MobEffect {
    public AnglerInstinctEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xE8B948);
        addAttributeModifier(
            Attributes.LUCK,
            HearthHarvestApi.id("effect.angler_instinct_luck"),
            1.0,
            AttributeModifier.Operation.ADD_VALUE
        );
    }
}

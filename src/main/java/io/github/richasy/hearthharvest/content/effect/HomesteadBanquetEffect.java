package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.core.ScenarioEffectCalculator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Shared celebratory warmth granted when dining from a varied homestead table spread:
 * lightly buoys movement agility and restores vitality alongside Comfort and Nourishment.
 */
public final class HomesteadBanquetEffect extends MobEffect {
    public HomesteadBanquetEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xF2B84B);
        addAttributeModifier(
            Attributes.MOVEMENT_SPEED,
            HearthHarvestApi.id("effect.homestead_banquet_speed"),
            0.04,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (ScenarioEffectCalculator.banquetShouldGentleHeal(entity.tickCount, entity.getHealth(), entity.getMaxHealth())) {
            entity.heal(1.0F);
        }
        return true;
    }
}

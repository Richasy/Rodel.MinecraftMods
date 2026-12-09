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
 * Coastal and deep-sea culinary buff: improves underwater movement, submerged building/mining
 * fluency, and gently eases underwater breath drain while tending Ecology Ponds and Crab Traps.
 */
public final class SeaStrideEffect extends MobEffect {
    public SeaStrideEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x38B6C8);
        addAttributeModifier(
            Attributes.WATER_MOVEMENT_EFFICIENCY,
            HearthHarvestApi.id("effect.sea_stride_swim"),
            0.35,
            AttributeModifier.Operation.ADD_VALUE
        );
        addAttributeModifier(
            Attributes.SUBMERGED_MINING_SPEED,
            HearthHarvestApi.id("effect.sea_stride_mining"),
            0.45,
            AttributeModifier.Operation.ADD_VALUE
        );
        addAttributeModifier(
            Attributes.OXYGEN_BONUS,
            HearthHarvestApi.id("effect.sea_stride_oxygen"),
            1.5,
            AttributeModifier.Operation.ADD_VALUE
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        int nextAir = ScenarioEffectCalculator.seaStrideRestoredAir(
            entity.getAirSupply(),
            entity.getMaxAirSupply(),
            entity.isUnderWater(),
            amplifier
        );
        if (nextAir != entity.getAirSupply()) {
            entity.setAirSupply(nextAir);
        }
        return true;
    }
}

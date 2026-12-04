package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalSample;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.core.ScenarioEffectCalculator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Spicy & hearth-forged culinary buff wired into {@link ThermalRegistry}: dispels powder-snow
 * freezing, gently restores health when resting near WARM or SCORCHING heat sources, and swiftly
 * quenches brief accidental burns outside lava.
 */
public final class HearthWarmthEffect extends MobEffect {
    public HearthWarmthEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xE87A35);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (entity.getTicksFrozen() > 0) {
            entity.setTicksFrozen(0);
        }
        if (ScenarioEffectCalculator.hearthWarmthShouldQuenchFire(entity.isOnFire(), entity.isInLava())) {
            entity.clearFire();
        }
        ThermalSample sample = ThermalRegistry.sampleNeighborhood(level, entity.blockPosition());
        boolean nearWarm = sample.effectiveTier().level() >= ThermalTier.WARM.level();
        if (ScenarioEffectCalculator.hearthWarmthShouldHeal(entity.tickCount, nearWarm, entity.getHealth(), entity.getMaxHealth())) {
            entity.heal(1.0F);
        }
        return true;
    }
}

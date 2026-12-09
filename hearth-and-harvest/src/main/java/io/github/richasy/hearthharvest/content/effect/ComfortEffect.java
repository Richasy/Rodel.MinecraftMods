package io.github.richasy.hearthharvest.content.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Grants steady natural healing independent of hunger while suppressing slowness, hunger, and weakness. */
public final class ComfortEffect extends MobEffect {
    public ComfortEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xE2975E);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (entity.hasEffect(MobEffects.SLOWNESS)) {
            entity.removeEffect(MobEffects.SLOWNESS);
        }
        if (entity.hasEffect(MobEffects.HUNGER)) {
            entity.removeEffect(MobEffects.HUNGER);
        }
        if (entity.hasEffect(MobEffects.WEAKNESS)) {
            entity.removeEffect(MobEffects.WEAKNESS);
        }
        if (entity.hasEffect(MobEffects.REGENERATION)) {
            return true;
        }
        if (entity instanceof Player player
            && player.getFoodData().getSaturationLevel() > 0.0F
            && player.getFoodData().getFoodLevel() >= 20) {
            return true;
        }
        if (entity.tickCount % 80 == 0 && entity.getHealth() < entity.getMaxHealth()) {
            entity.heal(1.0F);
        }
        return true;
    }
}

package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Brisk focus buff granted by strong black tea and coffee: boosts digging and movement
 * agility slightly while shaking off Sluggishness and Mining Fatigue.
 */
public final class CaffeinatedEffect extends MobEffect {
    public CaffeinatedEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x7A4B2A);
        addAttributeModifier(
            Attributes.MOVEMENT_SPEED,
            HearthHarvestApi.id("effect.caffeinated_speed"),
            0.06,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
        addAttributeModifier(
            Attributes.BLOCK_BREAK_SPEED,
            HearthHarvestApi.id("effect.caffeinated_mining"),
            0.12,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (entity.hasEffect(MobEffects.MINING_FATIGUE)) {
            entity.removeEffect(MobEffects.MINING_FATIGUE);
        }
        if (amplifier >= 1 && entity.hasEffect(MobEffects.SLOWNESS)) {
            entity.removeEffect(MobEffects.SLOWNESS);
        }
        return true;
    }
}

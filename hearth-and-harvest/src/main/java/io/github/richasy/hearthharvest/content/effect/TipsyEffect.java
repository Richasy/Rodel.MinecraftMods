package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Progressive tavern intoxication effect gained from Keg brews:
 * mild warmth & courage at lower tiers, escalating into brief dizziness if overindulged.
 * Drinking tea or milk sobers the effect down cleanly.
 */
public final class TipsyEffect extends MobEffect {
    public TipsyEffect() {
        super(MobEffectCategory.NEUTRAL, 0xD98E32);
        addAttributeModifier(
            Attributes.ATTACK_DAMAGE,
            HearthHarvestApi.id("effect.tipsy_attack"),
            0.5,
            AttributeModifier.Operation.ADD_VALUE
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return amplifier >= 2 && duration % 100 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (amplifier >= 2 && !entity.hasEffect(MobEffects.NAUSEA)) {
            entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 90, 0, true, false));
        }
        return true;
    }
}

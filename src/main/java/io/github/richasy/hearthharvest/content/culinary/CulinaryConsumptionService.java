package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.FoodSpecialEffect;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.core.FermentationCalculator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Single unified server-side consumption pipeline invoked both by vanilla {@code Consumable.onConsume}
 * and direct table eating on {@link PlatedDishBlock}. Eliminates parallel consumption mixins.
 */
public final class CulinaryConsumptionService {
    private CulinaryConsumptionService() {}

    /**
     * Processes Hearth & Harvest post-consumption hooks: declarative bonus status effects
     * (such as vanilla soup Nourishment), Taste Journal discovery, and {@link CulinaryEvents#FOOD_CONSUMED}.
     */
    public static void handleFoodConsumed(Level level, LivingEntity entity, ItemStack consumedStack, boolean fromTable) {
        if (level.isClientSide() || consumedStack.isEmpty()) {
            return;
        }
        ItemStack effectiveStack = FilledCopperCupItem.resolveIdentityStack(consumedStack);
        Optional<CulinaryFoodMetadata> metaOpt = CulinaryRegistry.resolve(effectiveStack);
        if (metaOpt.isPresent()) {
            CulinaryFoodMetadata meta = metaOpt.get();
            if (HearthConfigLoader.current().culinary().enableVanillaSoupEffects() && meta.bonusEffect().isPresent()) {
                var bonus = meta.bonusEffect().get();
                if (bonus.effect() != null) {
                    entity.addEffect(new MobEffectInstance(bonus.effect(), bonus.durationTicks(), bonus.amplifier(), false, false));
                }
            }
            // Special actions for ConsumableFoodItem already run inside finishUsingItem during handheld use;
            // direct table eating runs them explicitly here.
            boolean cupSpecial = effectiveStack != consumedStack;
            if ((fromTable || cupSpecial) && meta.specialEffect() != FoodSpecialEffect.NONE) {
                applySpecialEffect(entity, meta.specialEffect());
            }
        }

        if (entity instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
            TasteJournalService.recordFoodTasted(serverPlayer, effectiveStack);
            CulinaryEvents.FOOD_CONSUMED.invoker().onFoodConsumed(serverLevel, serverPlayer, effectiveStack.copyWithCount(1), fromTable);
        }
    }

    /** Executes a declarative {@link FoodSpecialEffect} on {@code entity}. */
    public static void applySpecialEffect(LivingEntity entity, FoodSpecialEffect effect) {
        if (effect == null || effect == FoodSpecialEffect.NONE) {
            return;
        }
        switch (effect) {
            case HEAL_LIGHT -> entity.heal(2.0F);
            case EXTINGUISH_FIRE -> entity.clearFire();
            case CLEAR_ONE_EFFECT -> clearMatchingEffect(entity, false);
            case CLEAR_ONE_HARMFUL_EFFECT -> clearMatchingEffect(entity, true);
            case SOBER_TIPSY -> soberTipsy(entity, 1);
            case TIPSY_MILD -> applyTipsy(entity, 1, 2400);
            case TIPSY_STRONG -> applyTipsy(entity, 2, 3600);
            case NONE -> {}
        }
    }

    private static void applyTipsy(LivingEntity entity, int potency, int durationTicks) {
        if (!HearthConfigLoader.current().brewing().enableTipsyEffect() || HearthEffects.TIPSY == null) {
            return;
        }
        MobEffectInstance current = entity.getEffect(HearthEffects.TIPSY);
        int currentAmp = current != null ? current.getAmplifier() : -1;
        int nextAmp = FermentationCalculator.nextTipsyAmplifier(currentAmp, potency);
        int nextDuration = current != null ? Math.max(durationTicks, current.getDuration() + durationTicks / 2) : durationTicks;
        entity.addEffect(new MobEffectInstance(HearthEffects.TIPSY, Math.min(nextDuration, 12000), nextAmp));
    }

    private static void soberTipsy(LivingEntity entity, int reduction) {
        if (HearthEffects.TIPSY == null) {
            return;
        }
        MobEffectInstance current = entity.getEffect(HearthEffects.TIPSY);
        if (current == null) {
            return;
        }
        int nextAmp = FermentationCalculator.soberTipsyAmplifier(current.getAmplifier(), reduction);
        entity.removeEffect(HearthEffects.TIPSY);
        if (nextAmp >= 0) {
            entity.addEffect(new MobEffectInstance(HearthEffects.TIPSY, Math.max(200, current.getDuration() / 2), nextAmp));
        }
    }

    private static void clearMatchingEffect(LivingEntity entity, boolean harmfulOnly) {
        List<MobEffectInstance> candidates = entity.getActiveEffects().stream()
            .filter(inst -> !harmfulOnly || inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
            .toList();
        if (!candidates.isEmpty()) {
            MobEffectInstance chosen = candidates.get(entity.getRandom().nextInt(candidates.size()));
            entity.removeEffect(chosen.getEffect());
        }
    }
}

package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.FoodSpecialEffect;
import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.core.FermentationCalculator;
import io.github.richasy.hearthharvest.core.ScenarioEffectCalculator;
import io.github.richasy.hearthharvest.core.VintageAgingCalculator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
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
            if (meta.bonusEffect().isPresent()) {
                ScenarioEffectService.resolveBonusInstance(meta.bonusEffect().get())
                    .ifPresent(entity::addEffect);
            }
            // Special actions for ConsumableFoodItem already run inside finishUsingItem during handheld use;
            // direct table eating runs them explicitly here.
            boolean cupSpecial = effectiveStack != consumedStack;
            if ((fromTable || cupSpecial) && meta.specialEffect() != FoodSpecialEffect.NONE) {
                applySpecialEffect(entity, meta.specialEffect(), consumedStack);
            }
        }

        applyVintageEnhancements(entity, consumedStack);
        applySeasoningBonus(entity, consumedStack);

        if (entity instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
            TasteJournalService.recordFoodTasted(serverPlayer, effectiveStack);
            CulinaryEvents.FOOD_CONSUMED.invoker().onFoodConsumed(serverLevel, serverPlayer, effectiveStack.copyWithCount(1), fromTable);
        }
    }

    /** Executes a declarative {@link FoodSpecialEffect} on {@code entity}. */
    public static void applySpecialEffect(LivingEntity entity, FoodSpecialEffect effect) {
        applySpecialEffect(entity, effect, ItemStack.EMPTY);
    }

    /** Executes a declarative {@link FoodSpecialEffect} honoring optional {@link VintageTier} smoothing on {@code sourceStack}. */
    public static void applySpecialEffect(LivingEntity entity, FoodSpecialEffect effect, ItemStack sourceStack) {
        if (effect == null || effect == FoodSpecialEffect.NONE) {
            return;
        }
        VintageTier vintage = readVintageTier(sourceStack);
        switch (effect) {
            case HEAL_LIGHT -> entity.heal(2.0F);
            case EXTINGUISH_FIRE -> entity.clearFire();
            case CLEAR_ONE_EFFECT -> clearMatchingEffect(entity, false);
            case CLEAR_ONE_HARMFUL_EFFECT -> clearMatchingEffect(entity, true);
            case SOBER_TIPSY -> soberTipsy(entity, 1);
            case TIPSY_MILD -> applyTipsy(
                entity,
                VintageAgingCalculator.scaledTipsyPotency(1, vintage),
                VintageAgingCalculator.scaledTipsyDuration(2400, vintage)
            );
            case TIPSY_STRONG -> applyTipsy(
                entity,
                VintageAgingCalculator.scaledTipsyPotency(2, vintage),
                VintageAgingCalculator.scaledTipsyDuration(3600, vintage)
            );
            case NONE -> {}
        }
    }

    /** Reads cellar {@link VintageTier} from {@code stack} (defaults to {@link VintageTier#FRESH}). */
    public static VintageTier readVintageTier(ItemStack stack) {
        if (stack == null || stack.isEmpty() || HearthComponents.VINTAGE_TIER == null) {
            return VintageTier.FRESH;
        }
        return VintageTier.fromName(stack.get(HearthComponents.VINTAGE_TIER));
    }

    /** Reads {@link TabletopSeasoning} attached to {@code stack}, or null if unseasoned. */
    public static TabletopSeasoning readSeasoning(ItemStack stack) {
        if (stack == null || stack.isEmpty() || HearthComponents.SEASONING == null) {
            return null;
        }
        return TabletopSeasoning.fromName(stack.get(HearthComponents.SEASONING));
    }

    private static void applyVintageEnhancements(LivingEntity entity, ItemStack consumedStack) {
        VintageTier vintage = readVintageTier(consumedStack);
        if (!vintage.isAged()) {
            return;
        }
        Consumable consumable = consumedStack.get(DataComponents.CONSUMABLE);
        if (consumable != null) {
            for (var ce : consumable.onConsumeEffects()) {
                if (ce instanceof ApplyStatusEffectsConsumeEffect apply) {
                    for (MobEffectInstance inst : apply.effects()) {
                        if (inst.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) {
                            int boosted = VintageAgingCalculator.scaledPositiveDuration(inst.getDuration(), vintage);
                            if (boosted > inst.getDuration()) {
                                entity.addEffect(new MobEffectInstance(inst.getEffect(), boosted, inst.getAmplifier(), false, false));
                            }
                        }
                    }
                }
            }
        }
        if (vintage == VintageTier.RESERVE && HearthEffects.COMFORT != null) {
            entity.addEffect(new MobEffectInstance(HearthEffects.COMFORT, 1200, 0, false, false));
        }
    }

    private static void applySeasoningBonus(LivingEntity entity, ItemStack consumedStack) {
        TabletopSeasoning seasoning = readSeasoning(consumedStack);
        if (seasoning == null) {
            return;
        }
        if (entity instanceof Player player) {
            player.getFoodData().eat(seasoning.bonusNutrition(), seasoning.bonusSaturation());
        }
        var scfg = HearthConfigLoader.current().scenarioEffects();
        switch (seasoning) {
            case CHILI_OIL -> {
                if (HearthEffects.HEARTH_WARMTH != null
                    && ScenarioEffectCalculator.isEffectEnabled(scfg, ScenarioEffectCalculator.KEY_HEARTH_WARMTH)) {
                    entity.addEffect(new MobEffectInstance(
                        HearthEffects.HEARTH_WARMTH,
                        ScenarioEffectCalculator.scaleDurationTicks(400, scfg.durationMultiplier()),
                        0,
                        false,
                        false
                    ));
                }
            }
            case GARLIC_HERB_BUTTER -> {
                if (HearthEffects.COMFORT != null) {
                    entity.addEffect(new MobEffectInstance(HearthEffects.COMFORT, 500, 0, false, false));
                }
            }
            case HONEY_LEMON_GLAZE -> {
                soberTipsy(entity, 1);
                if (HearthEffects.CAFFEINATED != null) {
                    entity.addEffect(new MobEffectInstance(HearthEffects.CAFFEINATED, 400, 0, false, false));
                }
            }
            case AGED_FISH_SAUCE -> {
                if (HearthEffects.NOURISHMENT != null) {
                    entity.addEffect(new MobEffectInstance(HearthEffects.NOURISHMENT, 500, 0, false, false));
                }
                if (HearthEffects.ANGLER_INSTINCT != null
                    && ScenarioEffectCalculator.isEffectEnabled(scfg, ScenarioEffectCalculator.KEY_ANGLER_INSTINCT)) {
                    entity.addEffect(new MobEffectInstance(
                        HearthEffects.ANGLER_INSTINCT,
                        ScenarioEffectCalculator.scaleDurationTicks(400, scfg.durationMultiplier()),
                        0,
                        false,
                        false
                    ));
                }
            }
        }
    }

    private static void applyTipsy(LivingEntity entity, int potency, int durationTicks) {
        if (potency <= 0 || durationTicks <= 0 || !HearthConfigLoader.current().brewing().enableTipsyEffect() || HearthEffects.TIPSY == null) {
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

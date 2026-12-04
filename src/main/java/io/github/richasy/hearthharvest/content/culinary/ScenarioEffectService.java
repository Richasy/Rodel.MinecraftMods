package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.core.ScenarioEffectCalculator;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Resolves config-gated bonus status effects (distinguishing vanilla soup Nourishment from
 * v0.6 scenario culinary effects) so server consumption and client tooltips stay 100% consistent.
 */
public final class ScenarioEffectService {
    private ScenarioEffectService() {}

    /** Returns the canonical scenario effect key if {@code effect} is one of the v0.6 scenario effects. */
    public static @Nullable String scenarioKeyFor(@Nullable Holder<MobEffect> effect) {
        if (effect == null) {
            return null;
        }
        if (effect.equals(HearthEffects.SEA_STRIDE)) {
            return ScenarioEffectCalculator.KEY_SEA_STRIDE;
        }
        if (effect.equals(HearthEffects.ANGLER_INSTINCT)) {
            return ScenarioEffectCalculator.KEY_ANGLER_INSTINCT;
        }
        if (effect.equals(HearthEffects.HEARTH_WARMTH)) {
            return ScenarioEffectCalculator.KEY_HEARTH_WARMTH;
        }
        if (effect.equals(HearthEffects.VOID_GRACE)) {
            return ScenarioEffectCalculator.KEY_VOID_GRACE;
        }
        if (effect.equals(HearthEffects.ARTISAN_REACH)) {
            return ScenarioEffectCalculator.KEY_ARTISAN_REACH;
        }
        if (effect.equals(HearthEffects.HOMESTEAD_BANQUET)) {
            return ScenarioEffectCalculator.KEY_HOMESTEAD_BANQUET;
        }
        return null;
    }

    /**
     * Resolves an effective {@link MobEffectInstance} for a {@link CulinaryFoodMetadata.BonusStatusEffect}
     * honoring both {@code enableVanillaSoupEffects} and {@code scenarioEffects} configuration toggles.
     */
    public static Optional<MobEffectInstance> resolveBonusInstance(
        @Nullable CulinaryFoodMetadata.BonusStatusEffect bonus
    ) {
        if (bonus == null || bonus.effect() == null) {
            return Optional.empty();
        }
        HearthConfig cfg = HearthConfigLoader.current();
        String scenarioKey = scenarioKeyFor(bonus.effect());
        if (scenarioKey != null) {
            HearthConfig.ScenarioEffectsConfig scfg = cfg.scenarioEffects();
            if (!ScenarioEffectCalculator.isEffectEnabled(scfg, scenarioKey)) {
                return Optional.empty();
            }
            int scaledDuration = ScenarioEffectCalculator.scaleDurationTicks(
                bonus.durationTicks(),
                scfg.durationMultiplier()
            );
            if (scaledDuration <= 0) {
                return Optional.empty();
            }
            return Optional.of(new MobEffectInstance(bonus.effect(), scaledDuration, bonus.amplifier(), false, false));
        }

        if (!cfg.culinary().enableVanillaSoupEffects()) {
            return Optional.empty();
        }
        return Optional.of(new MobEffectInstance(bonus.effect(), bonus.durationTicks(), bonus.amplifier(), false, false));
    }
}

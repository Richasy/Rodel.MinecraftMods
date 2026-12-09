package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Pure math governing cellar vintage maturation inside a Fermentation Keg and the resulting
 * Tipsy-softening / beneficial-duration curve when enjoying Aged or Reserve brews.
 */
public final class VintageAgingCalculator {
    /** Effective cellar ticks required to mature from Fresh to Aged Vintage (5 min @ 1.0x, 3.3 min in CHILLY cellar). */
    public static final float TICKS_TO_AGED = 6000.0F;
    /** Effective cellar ticks required to mature to Cellar Reserve (15 min @ 1.0x, 10 min in CHILLY cellar). */
    public static final float TICKS_TO_RESERVE = 18000.0F;

    private VintageAgingCalculator() {}

    /**
     * Returns cellar maturation rate per server tick based on {@link ThermalTier}.
     * Cool cellars ({@link ThermalTier#CHILLY}) age fastest; heat pauses cellar maturation cleanly.
     */
    public static float cellarAgingRate(ThermalTier envTier) {
        ThermalTier tier = envTier == null ? ThermalTier.AMBIENT : envTier;
        return switch (tier) {
            case CHILLY -> 1.50F;
            case FRIGID -> 0.75F;
            case AMBIENT -> 0.40F;
            case WARM, SCORCHING -> 0.0F;
        };
    }

    /** Advances cellar aging progress by one tick, clamped cleanly at {@link #TICKS_TO_RESERVE}. */
    public static float advanceAgingProgress(float currentProgress, ThermalTier envTier, float speedMultiplier) {
        float base = Float.isFinite(currentProgress) ? Math.max(0.0F, currentProgress) : 0.0F;
        if (base >= TICKS_TO_RESERVE) {
            return TICKS_TO_RESERVE;
        }
        float speed = Float.isFinite(speedMultiplier) ? Math.max(0.1F, Math.min(10.0F, speedMultiplier)) : 1.0F;
        float delta = cellarAgingRate(envTier) * speed;
        return Math.min(TICKS_TO_RESERVE, base + delta);
    }

    /** Resolves the {@link VintageTier} corresponding to accumulated cellar aging ticks. */
    public static VintageTier tierForProgress(float progressTicks) {
        if (!Float.isFinite(progressTicks) || progressTicks < TICKS_TO_AGED) {
            return VintageTier.FRESH;
        }
        if (progressTicks < TICKS_TO_RESERVE) {
            return VintageTier.AGED;
        }
        return VintageTier.RESERVE;
    }

    /** Computes display percentage (0..100) toward the next vintage milestone (100 once Reserve). */
    public static int progressPercentToNextTier(float progressTicks) {
        if (!Float.isFinite(progressTicks) || progressTicks <= 0.0F) {
            return 0;
        }
        if (progressTicks >= TICKS_TO_RESERVE) {
            return 100;
        }
        if (progressTicks < TICKS_TO_AGED) {
            return Math.min(99, Math.max(0, Math.round((progressTicks / TICKS_TO_AGED) * 100.0F)));
        }
        float span = TICKS_TO_RESERVE - TICKS_TO_AGED;
        return Math.min(99, Math.max(0, Math.round(((progressTicks - TICKS_TO_AGED) / span) * 100.0F)));
    }

    /** Scales Tipsy duration downward with cellar age so vintage wines drink smoothly. */
    public static int scaledTipsyDuration(int baseDurationTicks, VintageTier tier) {
        if (baseDurationTicks <= 0) {
            return 0;
        }
        VintageTier safe = tier == null ? VintageTier.FRESH : tier;
        return Math.max(0, Math.round(baseDurationTicks * safe.tipsyDurationMultiplier()));
    }

    /** Reduces Tipsy potency by vintage tier (0 means velvety smooth with no Tipsy penalty). */
    public static int scaledTipsyPotency(int basePotency, VintageTier tier) {
        if (basePotency <= 0) {
            return 0;
        }
        VintageTier safe = tier == null ? VintageTier.FRESH : tier;
        return Math.max(0, basePotency - safe.tipsyPotencyReduction());
    }

    /** Scales beneficial drink buff durations upward with cellar age, capped cleanly at 12000 ticks. */
    public static int scaledPositiveDuration(int baseDurationTicks, VintageTier tier) {
        if (baseDurationTicks <= 0) {
            return 0;
        }
        VintageTier safe = tier == null ? VintageTier.FRESH : tier;
        return Math.min(12000, Math.round(baseDurationTicks * safe.positiveDurationMultiplier()));
    }
}

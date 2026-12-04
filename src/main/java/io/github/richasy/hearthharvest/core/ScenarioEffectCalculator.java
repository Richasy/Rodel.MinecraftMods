package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.config.HearthConfig;

/**
 * Pure, Minecraft-bootstrap-independent math and policy rules for Hearth & Harvest's
 * scenario-driven culinary status effects (Sea Stride, Angler's Instinct, Hearth Warmth,
 * Void Grace, Artisan's Reach, and Homestead Banquet).
 */
public final class ScenarioEffectCalculator {
    public static final String KEY_SEA_STRIDE = "sea_stride";
    public static final String KEY_ANGLER_INSTINCT = "angler_instinct";
    public static final String KEY_HEARTH_WARMTH = "hearth_warmth";
    public static final String KEY_VOID_GRACE = "void_grace";
    public static final String KEY_ARTISAN_REACH = "artisan_reach";
    public static final String KEY_HOMESTEAD_BANQUET = "homestead_banquet";

    private ScenarioEffectCalculator() {}

    /** Returns whether a scenario effect key is currently permitted by config. */
    public static boolean isEffectEnabled(HearthConfig.ScenarioEffectsConfig config, String effectKey) {
        HearthConfig.ScenarioEffectsConfig cfg = config == null ? HearthConfig.ScenarioEffectsConfig.DEFAULTS : config;
        if (!cfg.enabled() || effectKey == null || effectKey.isBlank()) {
            return false;
        }
        return switch (effectKey) {
            case KEY_SEA_STRIDE -> cfg.enableSeaStride();
            case KEY_ANGLER_INSTINCT -> cfg.enableAnglerInstinct();
            case KEY_HEARTH_WARMTH -> cfg.enableHearthWarmth();
            case KEY_VOID_GRACE -> cfg.enableVoidGrace();
            case KEY_ARTISAN_REACH -> cfg.enableArtisanReach();
            case KEY_HOMESTEAD_BANQUET -> true;
            default -> true;
        };
    }

    /** Scales a base status-effect duration using the configured multiplier, clamping to at least 20 ticks. */
    public static int scaleDurationTicks(int baseTicks, float durationMultiplier) {
        if (baseTicks <= 0) {
            return 0;
        }
        float safeMult = Float.isFinite(durationMultiplier)
            ? Math.max(0.25F, Math.min(3.0F, durationMultiplier))
            : 1.0F;
        return Math.max(20, Math.round(baseTicks * safeMult));
    }

    /** Computes extra normalized sweet-zone width granted by Angler's Instinct during reeling. */
    public static float anglerInstinctSweetZoneBonus(int amplifier) {
        int clamped = Math.max(0, Math.min(2, amplifier));
        return 0.045F + clamped * 0.02F;
    }

    /** Computes additive rare fish variant probability granted by Angler's Instinct. */
    public static float anglerInstinctRareVariantBonus(int amplifier) {
        int clamped = Math.max(0, Math.min(2, amplifier));
        return 0.035F + clamped * 0.02F;
    }

    /** Determines whether Hearth Warmth should gently heal 1.0 HP on this tick near a warm/scorching source. */
    public static boolean hearthWarmthShouldHeal(
        int entityTickCount,
        boolean nearWarmSource,
        float currentHealth,
        float maxHealth
    ) {
        if (!nearWarmSource || currentHealth <= 0.0F || currentHealth >= maxHealth) {
            return false;
        }
        return entityTickCount > 0 && entityTickCount % 100 == 0;
    }

    /** Determines whether Hearth Warmth should extinguish brief residual burning (never granting lava immunity). */
    public static boolean hearthWarmthShouldQuenchFire(boolean isOnFire, boolean isInLava) {
        return isOnFire && !isInLava;
    }

    /** Computes restored underwater air supply ticks for Sea Stride (gentle comfort, not infinite breath). */
    public static int seaStrideRestoredAir(int currentAir, int maxAir, boolean underWater, int amplifier) {
        if (!underWater || maxAir <= 0 || currentAir >= maxAir) {
            return currentAir;
        }
        int clampedAmp = Math.max(0, Math.min(2, amplifier));
        int restore = 3 + clampedAmp * 2;
        return Math.min(maxAir, currentAir + restore);
    }

    /** Determines whether Homestead Banquet should gently restore 1.0 HP on this tick. */
    public static boolean banquetShouldGentleHeal(int entityTickCount, float currentHealth, float maxHealth) {
        if (currentHealth <= 0.0F || currentHealth >= maxHealth) {
            return false;
        }
        return entityTickCount > 0 && entityTickCount % 100 == 0;
    }
}

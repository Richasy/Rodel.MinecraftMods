package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Pure, Minecraft-independent thermal composition and cook-time math shared across all workstations.
 */
public final class ThermalCalculator {
    private ThermalCalculator() {}

    /**
     * Resolves a direct-below block against an optional heat-conductor pass-through block.
     * Direct active sources take precedence; otherwise a conductor forwards the block beneath it.
     */
    public static ThermalTier combineDirectAndConducted(
        ThermalTier directBelow,
        boolean belowIsConductor,
        ThermalTier conductedBelow
    ) {
        if (directBelow != ThermalTier.AMBIENT) {
            return directBelow;
        }
        return belowIsConductor ? conductedBelow : ThermalTier.AMBIENT;
    }

    /**
     * Computes the balanced 5-tier environment from a direct/conducted base tier plus surrounding
     * 3x3 neighborhood counts of cold and hot blocks.
     */
    public static ThermalTier sampleNeighborhood(
        ThermalTier directOrConducted,
        int frigidNeighbors,
        int chillyNeighbors,
        int warmNeighbors,
        int scorchingNeighbors
    ) {
        int directWeight = switch (directOrConducted) {
            case FRIGID -> -4;
            case CHILLY -> -2;
            case AMBIENT -> 0;
            case WARM -> 2;
            case SCORCHING -> 4;
        };
        int net = directWeight
            - Math.max(0, frigidNeighbors) * 2
            - Math.max(0, chillyNeighbors)
            + Math.max(0, warmNeighbors)
            + Math.max(0, scorchingNeighbors) * 2;
        return ThermalTier.fromNetScore(net);
    }

    /**
     * Computes scaled cooking ticks given a recipe's base duration, active thermal tier,
     * global cooking speed multiplier, and optional interaction speed multiplier (e.g. Skillet flip).
     */
    public static int computeCookTicks(
        int baseTicks,
        ThermalTier tier,
        float configSpeedMultiplier,
        float bonusSpeedMultiplier
    ) {
        int safeBase = Math.max(1, baseTicks);
        float tierMult = Math.max(1.0F, tier.cookingSpeedMultiplier());
        float cfgMult = sanitizeMultiplier(configSpeedMultiplier, 0.1F, 10.0F, 1.0F);
        float bonusMult = sanitizeMultiplier(bonusSpeedMultiplier, 0.1F, 10.0F, 1.0F);
        float combined = Math.max(0.1F, cfgMult * tierMult * bonusMult);
        return Math.max(1, Math.round(safeBase / combined));
    }

    private static float sanitizeMultiplier(float value, float min, float max, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }
}

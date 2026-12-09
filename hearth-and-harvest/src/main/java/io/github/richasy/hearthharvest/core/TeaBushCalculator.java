package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Pure domain rules governing Tea Bush harvest maturity (Green -> Yellow -> Black leaves)
 * and Kettle brewing time calculation.
 */
public final class TeaBushCalculator {
    /** Leaf variety yielded when harvesting a Tea Bush at its current growth stage. */
    public enum TeaHarvestKind {
        NONE,
        GREEN,
        YELLOW,
        BLACK
    }

    public static final int MAX_BUSH_AGE = 4;
    public static final int POST_HARVEST_AGE = 1;
    public static final int MAX_KETTLE_WATER_LEVEL = 3;

    private TeaBushCalculator() {}

    /** Maps Tea Bush {@code age} ({@code 0..4}) to its harvestable leaf variety. */
    public static TeaHarvestKind harvestForAge(int age) {
        return switch (age) {
            case 2 -> TeaHarvestKind.GREEN;
            case 3 -> TeaHarvestKind.YELLOW;
            case 4 -> TeaHarvestKind.BLACK;
            default -> TeaHarvestKind.NONE;
        };
    }

    /** Returns the bush stage after harvesting leaves (regrows from stage 1). */
    public static int ageAfterHarvest(int age) {
        return harvestForAge(age) == TeaHarvestKind.NONE ? Math.max(0, Math.min(MAX_BUSH_AGE, age)) : POST_HARVEST_AGE;
    }

    /** Computes Kettle steeping ticks when placed above an active heat source; returns 0 when unheated. */
    public static int computeKettleTicks(int baseTicks, ThermalTier tier, float configSpeedMultiplier) {
        if (tier == null || !tier.isHeated()) {
            return 0;
        }
        return ThermalCalculator.computeCookTicks(baseTicks, tier, configSpeedMultiplier, 1.0F);
    }
}

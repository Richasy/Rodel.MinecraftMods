package io.github.richasy.hearthharvest.core;

/**
 * Pure domain calculation for organic compost maturation speed, decoupled from world I/O for direct unit testing.
 */
public final class CompostCalculator {
    public static final int MAX_STAGE = 7;
    public static final int MAX_COUNTED_ACTIVATORS = 9;

    private CompostCalculator() {}

    public static float computeAdvancementChance(float baseChance, int nearbyActivators, boolean hasWater, boolean sunlit) {
        float chance = Math.max(0.0F, baseChance);
        if (sunlit) {
            chance += 0.10F;
        }
        if (hasWater) {
            chance += 0.10F;
        }
        int effectiveActivators = Math.max(0, Math.min(nearbyActivators, MAX_COUNTED_ACTIVATORS));
        chance += effectiveActivators * 0.02F;
        return Math.min(chance, 0.50F);
    }

    public static int comparatorSignal(int stage) {
        int clamped = Math.max(0, Math.min(MAX_STAGE, stage));
        return MAX_STAGE + 1 - clamped;
    }
}

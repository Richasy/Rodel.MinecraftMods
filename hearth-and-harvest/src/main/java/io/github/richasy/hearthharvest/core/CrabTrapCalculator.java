package io.github.richasy.hearthharvest.core;

/**
 * Pure, Minecraft-independent eligibility, timing, and weighted catch math for the Crab Trap.
 */
public final class CrabTrapCalculator {
    /** Crustacean and coastal catch categories produced by a submerged Crab Trap. */
    public enum CatchKind {
        CRAB,
        SHRIMP,
        CLAM,
        COD,
        KELP
    }

    public static final int MIN_SURROUNDING_WATER = 3;

    private CrabTrapCalculator() {}

    /** Returns true when the trap is waterlogged and surrounded by enough adjacent water blocks. */
    public static boolean isSubmergedEligible(boolean waterlogged, int surroundingWaterCount) {
        return waterlogged && surroundingWaterCount >= MIN_SURROUNDING_WATER;
    }

    /**
     * Computes ticks until the next passive catch roll based on bait presence, coastal/ocean biome,
     * and open-water adjacency.
     */
    public static int computeCatchTicks(
        int baseTicks,
        boolean hasBait,
        boolean oceanOrBeachBiome,
        int surroundingWaterCount
    ) {
        int safeBase = Math.max(60, baseTicks);
        float factor = 1.0F;
        if (hasBait) {
            factor *= 0.55F;
        }
        if (oceanOrBeachBiome) {
            factor *= 0.78F;
        }
        if (surroundingWaterCount >= 6) {
            factor *= 0.88F;
        }
        return Math.max(40, Math.round(safeBase * factor));
    }

    /**
     * Deterministically maps a uniform {@code roll01} in {@code [0, 1)} into a {@link CatchKind}.
     * Bait and ocean/beach placement strongly increase Crab, Shrimp, and Clam yields over Kelp.
     */
    public static CatchKind rollCatch(float roll01, boolean hasBait, boolean oceanOrBeachBiome) {
        float r = Float.isFinite(roll01) ? Math.max(0.0F, Math.min(0.999999F, roll01)) : 0.0F;
        int crabWeight = (hasBait ? 34 : 18) + (oceanOrBeachBiome ? 10 : 0);
        int shrimpWeight = (hasBait ? 30 : 18) + (oceanOrBeachBiome ? 8 : 0);
        int clamWeight = (hasBait ? 24 : 20) + (oceanOrBeachBiome ? 6 : 0);
        int codWeight = hasBait ? 10 : 14;
        int kelpWeight = hasBait ? 2 : 30;
        int total = crabWeight + shrimpWeight + clamWeight + codWeight + kelpWeight;
        int cursor = (int) (r * total);
        if (cursor < crabWeight) {
            return CatchKind.CRAB;
        }
        cursor -= crabWeight;
        if (cursor < shrimpWeight) {
            return CatchKind.SHRIMP;
        }
        cursor -= shrimpWeight;
        if (cursor < clamWeight) {
            return CatchKind.CLAM;
        }
        cursor -= clamWeight;
        if (cursor < codWeight) {
            return CatchKind.COD;
        }
        return CatchKind.KELP;
    }
}

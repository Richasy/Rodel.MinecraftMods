package io.github.richasy.hearthharvest.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure domain math governing right-click crop harvesting, 3x3 Harvest Scythe area offsets,
 * durability cost scaling, and high-yield grass straw probability.
 */
public final class HarvestCalculator {
    public static final float SCYTHE_BASE_STRAW_CHANCE = 0.65F;

    /** Relative horizontal cell offset from a targeted crop or grass block. */
    public record GridOffset(int dx, int dz) {}

    private HarvestCalculator() {}

    /** Returns deterministic row-major horizontal offsets covering a {@code (2r+1) x (2r+1)} square. */
    public static List<GridOffset> squareOffsets(int radius) {
        int r = Math.max(0, Math.min(4, radius));
        List<GridOffset> offsets = new ArrayList<>((2 * r + 1) * (2 * r + 1));
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                offsets.add(new GridOffset(dx, dz));
            }
        }
        return List.copyOf(offsets);
    }

    /**
     * Computes durability consumed by a Harvest Scythe swing across {@code harvestedCells}:
     * zero when nothing was harvested, gently compressed ({@code ceil(n / 2)}) on wide 3x3 sweeps.
     */
    public static int scytheDurabilityCost(int harvestedCells) {
        if (harvestedCells <= 0) {
            return 0;
        }
        return (harvestedCells + 1) / 2;
    }

    /** Computes the straw yield probability when mowing grass with a Harvest Scythe. */
    public static float scytheStrawChance(int fortuneLevel) {
        return ChanceMath.effectiveChance(SCYTHE_BASE_STRAW_CHANCE, fortuneLevel);
    }

    /** Computes extra grass straw drops (1..2) rewarded by a Harvest Scythe sweep. */
    public static int scytheStrawBonusCount(int fortuneLevel, float roll) {
        float chance = scytheStrawChance(fortuneLevel);
        if (roll >= chance) {
            return 0;
        }
        return (fortuneLevel > 0 && roll < chance * 0.45F) ? 2 : 1;
    }

    /** Computes remaining seed drops after consuming one seed to auto-replant a harvested crop. */
    public static int remainingAfterReplant(int totalDroppedOfSeed) {
        return Math.max(0, totalDroppedOfSeed - 1);
    }
}

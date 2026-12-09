package io.github.richasy.hearthharvest.core;

/**
 * Pure domain rules for Hearth & Harvest fruit tree canopies (Leaf -> Flowering -> Fruiting)
 * and shear-assisted Fortune fruit harvesting.
 */
public final class FruitTreeCalculator {
    public static final int STAGE_LEAF = 0;
    public static final int STAGE_FLOWERING = 1;
    public static final int STAGE_FRUITING = 2;

    private FruitTreeCalculator() {}

    /** Advances a canopy block one stage forward, clamping at {@link #STAGE_FRUITING}. */
    public static int nextStage(int currentStage) {
        if (currentStage < STAGE_LEAF) {
            return STAGE_LEAF;
        }
        return Math.min(STAGE_FRUITING, currentStage + 1);
    }

    /** Returns true only when ripe fruit is hanging and ready for harvest. */
    public static boolean canHarvest(int stage) {
        return stage >= STAGE_FRUITING;
    }

    /** Resets fruiting leaves cleanly back to plain green canopy after picking. */
    public static int stageAfterHarvest() {
        return STAGE_LEAF;
    }

    /**
     * Computes fruit count yielded on right-click harvest:
     * bare hand yields 1..2 fruit; shears guarantee +1 bonus fruit plus Fortune scaling.
     */
    public static int harvestDropCount(boolean sheared, int fortuneLevel, int randomBit01, float fortuneRoll) {
        int base = 1 + (randomBit01 > 0 ? 1 : 0);
        if (!sheared) {
            return base;
        }
        int bonus = 1;
        int safeFortune = Math.max(0, fortuneLevel);
        for (int i = 0; i < safeFortune; i++) {
            float threshold = ChanceMath.effectiveChance(0.40F, i);
            if (fortuneRoll < threshold) {
                bonus++;
            }
        }
        return base + bonus;
    }
}

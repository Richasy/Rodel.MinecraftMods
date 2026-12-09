package io.github.richasy.hearthharvest.core;

/**
 * Pure progression math for the Taste Journal ({@code 味蕾手账}) variety milestone system.
 */
public final class TasteJournalCalculator {
    /** Snapshot of a player's Taste Journal milestone progress. */
    public record TasteSummary(
        int uniqueDishes,
        int bonusHearts,
        double bonusMaxHealth,
        int dishesUntilNextHeart,
        boolean atMaxBonus,
        int nextMilestoneDishes
    ) {}

    private TasteJournalCalculator() {}

    /** Computes current bonus hearts, HP bonus, and dishes remaining until the next milestone. */
    public static TasteSummary summarize(int uniqueDishes, int dishesPerHeart, int maxBonusHearts) {
        int safeDishes = Math.max(0, uniqueDishes);
        int safeStep = Math.max(1, dishesPerHeart);
        int safeMaxHearts = Math.max(0, maxBonusHearts);
        int earned = safeMaxHearts == 0 ? 0 : Math.min(safeMaxHearts, safeDishes / safeStep);
        boolean atMax = earned >= safeMaxHearts;
        int nextMilestone = atMax ? safeMaxHearts * safeStep : (earned + 1) * safeStep;
        int remaining = atMax ? 0 : Math.max(0, nextMilestone - safeDishes);
        return new TasteSummary(safeDishes, earned, earned * 2.0, remaining, atMax, nextMilestone);
    }

    /** Returns true when advancing from {@code beforeCount} to {@code afterCount} unlocked a new bonus heart. */
    public static boolean unlockedNewHeart(int beforeCount, int afterCount, int dishesPerHeart, int maxBonusHearts) {
        TasteSummary before = summarize(beforeCount, dishesPerHeart, maxBonusHearts);
        TasteSummary after = summarize(afterCount, dishesPerHeart, maxBonusHearts);
        return after.bonusHearts() > before.bonusHearts();
    }
}

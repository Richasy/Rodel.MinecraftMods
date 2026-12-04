package io.github.richasy.hearthharvest.core;

/**
 * Pure, Minecraft-independent evaluator for Homestead Table Banquet Synergy ("一桌成席").
 * Computes banquet tiers, buff durations, Comfort/Nourishment extensions, and companion share
 * durations from the distinct dishes and culinary categories laid out across a dining table.
 */
public final class TableBanquetCalculator {
    public enum BanquetTier {
        NONE("none", 0, 0, 0),
        COZY_MEAL("cozy_meal", 1800, 0, 300),
        HOMESTEAD_BANQUET("homestead_banquet", 3600, 0, 600),
        GRAND_FEAST("grand_feast", 4800, 1, 1200);

        private final String key;
        private final int baseDurationTicks;
        private final int amplifier;
        private final int comfortExtensionTicks;

        BanquetTier(String key, int baseDurationTicks, int amplifier, int comfortExtensionTicks) {
            this.key = key;
            this.baseDurationTicks = baseDurationTicks;
            this.amplifier = amplifier;
            this.comfortExtensionTicks = comfortExtensionTicks;
        }

        public String key() {
            return key;
        }

        public int baseDurationTicks() {
            return baseDurationTicks;
        }

        public int amplifier() {
            return amplifier;
        }

        public int comfortExtensionTicks() {
            return comfortExtensionTicks;
        }
    }

    /** Evaluated dining spread metrics around a table position. */
    public record SpreadSummary(
        int distinctDishes,
        int distinctCategories,
        boolean hasCenterpiece,
        BanquetTier tier,
        int banquetDurationTicks,
        int banquetAmplifier,
        int comfortExtensionTicks
    ) {
        public static final SpreadSummary EMPTY = new SpreadSummary(0, 0, false, BanquetTier.NONE, 0, 0, 0);

        public boolean triggersBanquet() {
            return tier != BanquetTier.NONE && banquetDurationTicks > 0;
        }
    }

    private TableBanquetCalculator() {}

    /**
     * Evaluates a table spread given distinct dish count, distinct {@code CulinaryCategory} count,
     * whether a centerpiece ({@code FeastBlock} or {@code PieBlock}) anchors the spread, and the
     * configured category threshold for full Homestead Banquet resonance.
     */
    public static SpreadSummary evaluateSpread(
        int distinctDishes,
        int distinctCategories,
        boolean hasCenterpiece,
        int minCategoriesForBanquet
    ) {
        int dishes = Math.max(0, distinctDishes);
        int categories = Math.max(0, distinctCategories);
        int minCats = Math.max(2, Math.min(5, minCategoriesForBanquet));
        if (dishes < 2 || categories < Math.max(2, minCats - 1)) {
            return new SpreadSummary(dishes, categories, hasCenterpiece, BanquetTier.NONE, 0, 0, 0);
        }

        BanquetTier tier;
        if (categories >= minCats + 1 || (categories >= minCats && hasCenterpiece)) {
            tier = BanquetTier.GRAND_FEAST;
        } else if (categories >= minCats) {
            tier = BanquetTier.HOMESTEAD_BANQUET;
        } else if (dishes >= 3) {
            tier = BanquetTier.COZY_MEAL;
        } else {
            tier = BanquetTier.NONE;
        }

        if (tier == BanquetTier.NONE) {
            return new SpreadSummary(dishes, categories, hasCenterpiece, BanquetTier.NONE, 0, 0, 0);
        }

        // Small per-extra-dish harmony bonus capped cleanly so large banquet halls feel rewarding without exploding durations
        int extraDishes = Math.max(0, Math.min(6, dishes - minCats));
        int duration = tier.baseDurationTicks() + extraDishes * 200;
        int comfortExt = tier.comfortExtensionTicks() + extraDishes * 60;
        return new SpreadSummary(dishes, categories, hasCenterpiece, tier, duration, tier.amplifier(), comfortExt);
    }

    /** Computes the duration shared with nearby dining companions (65% of diner duration, min 200 ticks). */
    public static int companionShareDuration(int dinerDurationTicks) {
        if (dinerDurationTicks <= 0) {
            return 0;
        }
        return Math.max(200, Math.round(dinerDurationTicks * 0.65F));
    }

    /** Caps extended Comfort / Nourishment durations so banquet synergy never produces infinite buffs. */
    public static int extendExistingBuffDuration(int currentDurationTicks, int extensionTicks) {
        if (currentDurationTicks <= 0 || extensionTicks <= 0) {
            return Math.max(0, currentDurationTicks);
        }
        return Math.min(12000, currentDurationTicks + extensionTicks);
    }
}

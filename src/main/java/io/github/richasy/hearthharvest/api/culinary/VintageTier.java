package io.github.richasy.hearthharvest.api.culinary;

import java.util.Locale;

/**
 * Cellar-aging maturity tier stored as a lightweight 26.3 DataComponent on fermented beverages
 * (absent for {@link #FRESH} so standard fresh brews stack cleanly with zero item-ID proliferation).
 */
public enum VintageTier {
    FRESH("fresh", 0, 1.0F, 1.0F, 0),
    AGED("aged", 1, 0.65F, 1.35F, 0),
    RESERVE("reserve", 2, 0.40F, 1.75F, 1);

    private final String serializedName;
    private final int level;
    private final float tipsyDurationMultiplier;
    private final float positiveDurationMultiplier;
    private final int tipsyPotencyReduction;

    VintageTier(
        String serializedName,
        int level,
        float tipsyDurationMultiplier,
        float positiveDurationMultiplier,
        int tipsyPotencyReduction
    ) {
        this.serializedName = serializedName;
        this.level = level;
        this.tipsyDurationMultiplier = tipsyDurationMultiplier;
        this.positiveDurationMultiplier = positiveDurationMultiplier;
        this.tipsyPotencyReduction = tipsyPotencyReduction;
    }

    public String serializedName() {
        return serializedName;
    }

    public int level() {
        return level;
    }

    public float tipsyDurationMultiplier() {
        return tipsyDurationMultiplier;
    }

    public float positiveDurationMultiplier() {
        return positiveDurationMultiplier;
    }

    public int tipsyPotencyReduction() {
        return tipsyPotencyReduction;
    }

    public boolean isAged() {
        return level > 0;
    }

    public String translationKey() {
        return "vintage.hearthharvest." + serializedName;
    }

    public static VintageTier fromName(String raw) {
        if (raw == null || raw.isBlank()) {
            return FRESH;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "aged" -> AGED;
            case "reserve" -> RESERVE;
            default -> FRESH;
        };
    }

    public static VintageTier fromLevel(int level) {
        return switch (level) {
            case 1 -> AGED;
            case 2 -> RESERVE;
            default -> FRESH;
        };
    }
}

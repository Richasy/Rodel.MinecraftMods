package io.github.richasy.hearthharvest.api.fishing;

import java.util.Locale;

/**
 * Three stackable size/quality grades for caught fish so culinary catches stay neatly stackable
 * while rewarding big hauls on the Cutting Board, Trophy Plaque, and Angler's Field Guide.
 */
public enum FishGrade {
    STANDARD("standard", 0, 1.0F, 5, "hearthharvest.fish_grade.standard"),
    PLUMP("plump", 1, 1.35F, 10, "hearthharvest.fish_grade.plump"),
    TROPHY("trophy", 2, 1.85F, 15, "hearthharvest.fish_grade.trophy");

    private final String serializedName;
    private final int tier;
    private final float sizeMultiplier;
    private final int comparatorSignal;
    private final String translationKey;

    FishGrade(String serializedName, int tier, float sizeMultiplier, int comparatorSignal, String translationKey) {
        this.serializedName = serializedName;
        this.tier = tier;
        this.sizeMultiplier = sizeMultiplier;
        this.comparatorSignal = comparatorSignal;
        this.translationKey = translationKey;
    }

    public String serializedName() {
        return serializedName;
    }

    public int tier() {
        return tier;
    }

    public float sizeMultiplier() {
        return sizeMultiplier;
    }

    public int comparatorSignal() {
        return comparatorSignal;
    }

    public String translationKey() {
        return translationKey;
    }

    public FishGrade upgraded() {
        return switch (this) {
            case STANDARD -> PLUMP;
            case PLUMP, TROPHY -> TROPHY;
        };
    }

    public static FishGrade fromName(String name) {
        if (name == null) {
            return STANDARD;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (FishGrade grade : values()) {
            if (grade.serializedName.equals(normalized)) {
                return grade;
            }
        }
        return STANDARD;
    }
}

package io.github.richasy.hearthharvest.api.culinary;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Curated tabletop condiment seasonings stored as a single 26.3 DataComponent on any plated
 * or crafted food item to customize flavor, visual garnish glint, and subtle culinary bonuses
 * without exploding recipe or item IDs.
 */
public enum TabletopSeasoning {
    CHILI_OIL("chili_oil", "hearthharvest:chili_oil", 0xD63622, 1, 0.10F),
    GARLIC_HERB_BUTTER("garlic_herb_butter", "hearthharvest:garlic_herb_butter", 0xEAD876, 1, 0.15F),
    HONEY_LEMON_GLAZE("honey_lemon_glaze", "hearthharvest:honey_lemon_glaze", 0xF2CA46, 1, 0.10F),
    AGED_FISH_SAUCE("aged_fish_sauce", "hearthharvest:aged_fish_sauce", 0xA65A2A, 1, 0.15F);

    private final String serializedName;
    private final String itemId;
    private final int accentRgb;
    private final int bonusNutrition;
    private final float bonusSaturation;

    TabletopSeasoning(String serializedName, String itemId, int accentRgb, int bonusNutrition, float bonusSaturation) {
        this.serializedName = serializedName;
        this.itemId = itemId;
        this.accentRgb = accentRgb;
        this.bonusNutrition = bonusNutrition;
        this.bonusSaturation = bonusSaturation;
    }

    public String serializedName() {
        return serializedName;
    }

    public String itemId() {
        return itemId;
    }

    public int accentRgb() {
        return accentRgb;
    }

    public int bonusNutrition() {
        return bonusNutrition;
    }

    public float bonusSaturation() {
        return bonusSaturation;
    }

    public String translationKey() {
        return "seasoning.hearthharvest." + serializedName;
    }

    public static @Nullable TabletopSeasoning fromName(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "chili_oil" -> CHILI_OIL;
            case "garlic_herb_butter" -> GARLIC_HERB_BUTTER;
            case "honey_lemon_glaze" -> HONEY_LEMON_GLAZE;
            case "aged_fish_sauce" -> AGED_FISH_SAUCE;
            default -> null;
        };
    }

    public static @Nullable TabletopSeasoning fromItemId(@Nullable String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return null;
        }
        for (TabletopSeasoning s : values()) {
            if (s.itemId.equals(itemId)) {
                return s;
            }
        }
        return null;
    }
}

package io.github.richasy.hearthharvest.api.fishing;

import java.util.Locale;

/** Visual & collectible morph variants adding blind-box thrill to every live catch and specimen. */
public enum FishVariant {
    NORMAL("normal", 0xFFFFFF, false, "hearthharvest.fish_variant.normal"),
    GOLDEN("golden", 0xF5C842, false, "hearthharvest.fish_variant.golden"),
    LUMINOUS("luminous", 0x62F0E8, true, "hearthharvest.fish_variant.luminous"),
    ABERRANT("aberrant", 0xC66BFF, true, "hearthharvest.fish_variant.aberrant");

    private final String serializedName;
    private final int tintRgb;
    private final boolean emitsGlow;
    private final String translationKey;

    FishVariant(String serializedName, int tintRgb, boolean emitsGlow, String translationKey) {
        this.serializedName = serializedName;
        this.tintRgb = tintRgb;
        this.emitsGlow = emitsGlow;
        this.translationKey = translationKey;
    }

    public String serializedName() {
        return serializedName;
    }

    public int tintRgb() {
        return tintRgb;
    }

    public boolean emitsGlow() {
        return emitsGlow;
    }

    public boolean isRare() {
        return this != NORMAL;
    }

    public String translationKey() {
        return translationKey;
    }

    public static FishVariant fromName(String name) {
        if (name == null) {
            return NORMAL;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (FishVariant variant : values()) {
            if (variant.serializedName.equals(normalized)) {
                return variant;
            }
        }
        return NORMAL;
    }
}

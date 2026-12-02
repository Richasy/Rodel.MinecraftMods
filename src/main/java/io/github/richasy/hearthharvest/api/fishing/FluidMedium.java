package io.github.richasy.hearthharvest.api.fishing;

import java.util.Locale;

/** Supported liquid/dimensional mediums for fishing, ecology ponds, and modular aquariums. */
public enum FluidMedium {
    WATER("water", "hearthharvest.fluid.water"),
    LAVA("lava", "hearthharvest.fluid.lava"),
    VOID("void", "hearthharvest.fluid.void");

    private final String serializedName;
    private final String translationKey;

    FluidMedium(String serializedName, String translationKey) {
        this.serializedName = serializedName;
        this.translationKey = translationKey;
    }

    public String serializedName() {
        return serializedName;
    }

    public String translationKey() {
        return translationKey;
    }

    public static FluidMedium fromName(String name) {
        if (name == null) {
            return WATER;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (FluidMedium medium : values()) {
            if (medium.serializedName.equals(normalized)) {
                return medium;
            }
        }
        return WATER;
    }
}

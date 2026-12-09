package io.github.richasy.hearthharvest.api.fishing;

import java.util.Locale;

/** Five distinct reeling movement personalities powering the interactive tension HUD. */
public enum FishBehavior {
    SMOOTH("smooth"),
    SINKER("sinker"),
    FLOATER("floater"),
    DART("dart"),
    ELUSIVE("elusive");

    private final String serializedName;

    FishBehavior(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    public static FishBehavior fromName(String name) {
        if (name == null) {
            return SMOOTH;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (FishBehavior behavior : values()) {
            if (behavior.serializedName.equals(normalized)) {
                return behavior;
            }
        }
        return SMOOTH;
    }
}

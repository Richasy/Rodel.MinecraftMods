package io.github.richasy.hearthharvest.api.aquaculture;

import java.util.Locale;

/** Ecological floor/decor substrate families recognized by Ecology Ponds and Aquariums. */
public enum PondSubstrateKind {
    VEGETATION("vegetation", "hearthharvest.substrate.vegetation"),
    CORAL("coral", "hearthharvest.substrate.coral"),
    ICE("ice", "hearthharvest.substrate.ice"),
    CRYSTAL("crystal", "hearthharvest.substrate.crystal"),
    VOLCANIC("volcanic", "hearthharvest.substrate.volcanic"),
    END("end", "hearthharvest.substrate.end");

    private final String serializedName;
    private final String translationKey;

    PondSubstrateKind(String serializedName, String translationKey) {
        this.serializedName = serializedName;
        this.translationKey = translationKey;
    }

    public String serializedName() {
        return serializedName;
    }

    public String translationKey() {
        return translationKey;
    }

    public static PondSubstrateKind fromName(String name) {
        if (name == null) {
            return VEGETATION;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (PondSubstrateKind kind : values()) {
            if (kind.serializedName.equals(normalized)) {
                return kind;
            }
        }
        return VEGETATION;
    }
}

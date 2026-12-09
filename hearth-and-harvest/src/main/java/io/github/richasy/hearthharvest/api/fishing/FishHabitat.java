package io.github.richasy.hearthharvest.api.fishing;

import java.util.Locale;

/**
 * Six ecological fishing habitats spanning Overworld waterways, frozen seas, subterranean lakes,
 * Nether lava oceans, and the End void. Intentionally Minecraft-bootstrap-independent.
 */
public enum FishHabitat {
    FRESHWATER("freshwater", FluidMedium.WATER, "hearthharvest.habitat.freshwater"),
    OCEAN("ocean", FluidMedium.WATER, "hearthharvest.habitat.ocean"),
    COLD_SEA("cold_sea", FluidMedium.WATER, "hearthharvest.habitat.cold_sea"),
    CAVE("cave", FluidMedium.WATER, "hearthharvest.habitat.cave"),
    NETHER_LAVA("nether_lava", FluidMedium.LAVA, "hearthharvest.habitat.nether_lava"),
    END_VOID("end_void", FluidMedium.VOID, "hearthharvest.habitat.end_void");

    private final String serializedName;
    private final FluidMedium fluidMedium;
    private final String translationKey;

    FishHabitat(String serializedName, FluidMedium fluidMedium, String translationKey) {
        this.serializedName = serializedName;
        this.fluidMedium = fluidMedium;
        this.translationKey = translationKey;
    }

    public String serializedName() {
        return serializedName;
    }

    public FluidMedium fluidMedium() {
        return fluidMedium;
    }

    public String translationKey() {
        return translationKey;
    }

    public static FishHabitat fromName(String name) {
        if (name == null) {
            return FRESHWATER;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (FishHabitat habitat : values()) {
            if (habitat.serializedName.equals(normalized)) {
                return habitat;
            }
        }
        return FRESHWATER;
    }
}

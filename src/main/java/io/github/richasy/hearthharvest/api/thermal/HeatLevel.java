package io.github.richasy.hearthharvest.api.thermal;

/**
 * Thermal intensity returned by {@link HeatSourceRegistry} to support normal stoves/campfires
 * as well as superheated heat sources from third-party add-ons.
 *
 * <p>Bridges cleanly onto the full 5-tier {@link ThermalTier} scale without duplicating thermal state.</p>
 */
public enum HeatLevel {
    COLD(0.0F),
    HEATED(1.0F),
    SUPERHEATED(2.0F);

    private final float speedMultiplier;

    HeatLevel(float speedMultiplier) {
        this.speedMultiplier = speedMultiplier;
    }

    /** Returns true when this heat level can actively cook meals. */
    public boolean isHeated() {
        return speedMultiplier > 0.0F;
    }

    /** Returns the cooking tick speed multiplier for this thermal level. */
    public float speedMultiplier() {
        return speedMultiplier;
    }

    /** Returns the hotter of two heat levels. */
    public static HeatLevel max(HeatLevel a, HeatLevel b) {
        return a.speedMultiplier >= b.speedMultiplier ? a : b;
    }

    /** Converts this legacy heat level into the unified 5-tier {@link ThermalTier}. */
    public ThermalTier toThermalTier() {
        return switch (this) {
            case COLD -> ThermalTier.AMBIENT;
            case HEATED -> ThermalTier.WARM;
            case SUPERHEATED -> ThermalTier.SCORCHING;
        };
    }

    /** Projects any {@link ThermalTier} onto the heated-vs-cold {@link HeatLevel} view. */
    public static HeatLevel fromThermalTier(ThermalTier tier) {
        return switch (tier) {
            case SCORCHING -> SUPERHEATED;
            case WARM -> HEATED;
            case AMBIENT, CHILLY, FRIGID -> COLD;
        };
    }
}

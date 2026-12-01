package io.github.richasy.hearthharvest.api.thermal;

/**
 * Thermal intensity returned by {@link HeatSourceRegistry} to support normal stoves/campfires
 * as well as future superheated heat sources from third-party add-ons.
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
}

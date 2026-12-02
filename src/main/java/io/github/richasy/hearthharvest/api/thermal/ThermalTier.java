package io.github.richasy.hearthharvest.api.thermal;

/**
 * Unified 5-tier bidirectional thermal scale shared by Cooking Pots, Skillets, Kettles,
 * Fermentation Kegs, and future Nether/Chilled stations.
 *
 * <p>Intentionally independent of Minecraft bootstrap types so pure domain calculators can test
 * thermal rules offline.</p>
 */
public enum ThermalTier {
    /** Extreme cold (e.g. packed ice, blue ice, powder snow). */
    FRIGID("frigid", -2, 0.0F, "hearthharvest.thermal.frigid"),
    /** Cool environment (e.g. regular ice, snow blocks, cool water cluster). */
    CHILLY("chilly", -1, 0.0F, "hearthharvest.thermal.chilly"),
    /** Neutral ambient room temperature. */
    AMBIENT("ambient", 0, 0.0F, "hearthharvest.thermal.ambient"),
    /** Standard active heat (e.g. lit stove, campfire, fire, magma block). */
    WARM("warm", 1, 1.0F, "hearthharvest.thermal.warm"),
    /** Intense heat (e.g. soul fire, soul campfire, lava, Nether stove, custom superheated burner). */
    SCORCHING("scorching", 2, 2.0F, "hearthharvest.thermal.scorching");

    private final String serializedName;
    private final int level;
    private final float cookingSpeedMultiplier;
    private final String translationKey;

    ThermalTier(String serializedName, int level, float cookingSpeedMultiplier, String translationKey) {
        this.serializedName = serializedName;
        this.level = level;
        this.cookingSpeedMultiplier = cookingSpeedMultiplier;
        this.translationKey = translationKey;
    }

    /** Stable lowercase identifier used in data-driven fermentation recipes and serialization. */
    public String serializedName() {
        return serializedName;
    }

    /** Signed thermal level in {@code [-2, +2]} ({@code -2 = FRIGID}, {@code 0 = AMBIENT}, {@code +2 = SCORCHING}). */
    public int level() {
        return level;
    }

    /** Cooking speed multiplier for heated stations ({@code 0.0F} when not heated). */
    public float cookingSpeedMultiplier() {
        return cookingSpeedMultiplier;
    }

    /** Returns true when this tier supplies active cooking heat ({@link #WARM} or {@link #SCORCHING}). */
    public boolean isHeated() {
        return level > 0;
    }

    /** Returns true when this tier supplies active chilling ({@link #CHILLY} or {@link #FRIGID}). */
    public boolean isChilled() {
        return level < 0;
    }

    /** Localization key describing this thermal tier in tooltips and workstation screens. */
    public String translationKey() {
        return translationKey;
    }

    /** Parses a lowercase serialized tier name, returning {@link #AMBIENT} if unrecognized. */
    public static ThermalTier fromName(String name) {
        if (name == null) {
            return AMBIENT;
        }
        String normalized = name.trim().toLowerCase(java.util.Locale.ROOT);
        for (ThermalTier tier : values()) {
            if (tier.serializedName.equals(normalized)) {
                return tier;
            }
        }
        return AMBIENT;
    }

    /** Maps an encoded integer level in {@code [-2, +2]} back into its {@link ThermalTier}. */
    public static ThermalTier fromLevel(int level) {
        if (level <= -2) {
            return FRIGID;
        }
        if (level == -1) {
            return CHILLY;
        }
        if (level == 1) {
            return WARM;
        }
        if (level >= 2) {
            return SCORCHING;
        }
        return AMBIENT;
    }

    /** Returns the more intense tier by absolute distance from {@link #AMBIENT}, favoring hotter on ties. */
    public static ThermalTier stronger(ThermalTier a, ThermalTier b) {
        int absA = Math.abs(a.level);
        int absB = Math.abs(b.level);
        if (absA != absB) {
            return absA > absB ? a : b;
        }
        return a.level >= b.level ? a : b;
    }

    /** Maps a signed net thermal score into the 5-tier scale. */
    public static ThermalTier fromNetScore(int netScore) {
        if (netScore <= -4) {
            return FRIGID;
        }
        if (netScore <= -2) {
            return CHILLY;
        }
        if (netScore >= 4) {
            return SCORCHING;
        }
        if (netScore >= 2) {
            return WARM;
        }
        return AMBIENT;
    }
}

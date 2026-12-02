package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Pure, Minecraft-independent domain math for Keg fermentation temperature matching,
 * static cheese wheel aging speed, and Tipsy potency stacking / sobering.
 */
public final class FermentationCalculator {
    public static final int MAX_TIPSY_AMPLIFIER = 3;

    private FermentationCalculator() {}

    /** Returns true when {@code actual} falls inside the inclusive {@code [minTier, maxTier]} window. */
    public static boolean isTemperatureCompatible(ThermalTier actual, ThermalTier minTier, ThermalTier maxTier) {
        if (actual == null || minTier == null || maxTier == null) {
            return false;
        }
        int low = Math.min(minTier.level(), maxTier.level());
        int high = Math.max(minTier.level(), maxTier.level());
        return actual.level() >= low && actual.level() <= high;
    }

    /**
     * Computes the thermal fermentation speed multiplier:
     * {@code 0.0F} when outside the recipe window, {@code 1.25F} at the ideal center tier,
     * and {@code 1.0F} elsewhere inside the valid range.
     */
    public static float temperatureSpeedMultiplier(ThermalTier actual, ThermalTier minTier, ThermalTier maxTier) {
        if (!isTemperatureCompatible(actual, minTier, maxTier)) {
            return 0.0F;
        }
        int low = Math.min(minTier.level(), maxTier.level());
        int high = Math.max(minTier.level(), maxTier.level());
        int center = Math.round((low + high) / 2.0F);
        return actual.level() == center ? 1.25F : 1.0F;
    }

    /**
     * Computes effective fermentation ticks for a Keg recipe. Returns {@code 0} when the
     * environment temperature is outside the recipe's valid thermal window.
     */
    public static int computeFermentTicks(
        int baseTicks,
        ThermalTier actual,
        ThermalTier minTier,
        ThermalTier maxTier,
        float configSpeedMultiplier
    ) {
        float thermalMult = temperatureSpeedMultiplier(actual, minTier, maxTier);
        if (thermalMult <= 0.0F) {
            return 0;
        }
        int safeBase = Math.max(20, baseTicks);
        float cfgMult = Float.isFinite(configSpeedMultiplier)
            ? Math.max(0.1F, Math.min(10.0F, configSpeedMultiplier))
            : 1.0F;
        return Math.max(10, Math.round(safeBase / (thermalMult * cfgMult)));
    }

    /**
     * Computes the static aging probability multiplier for a cheese wheel in {@code envTier}.
     * Flaxen cheese thrives in cool cellars ({@code CHILLY}), while Scarlet cheese ages best in warmth.
     */
    public static float cheeseAgingMultiplier(ThermalTier envTier, boolean scarlet) {
        if (envTier == null) {
            return 1.0F;
        }
        if (scarlet) {
            return switch (envTier) {
                case WARM -> 1.6F;
                case SCORCHING -> 1.25F;
                case AMBIENT -> 0.85F;
                case CHILLY, FRIGID -> 0.0F;
            };
        }
        return switch (envTier) {
            case CHILLY -> 1.6F;
            case AMBIENT -> 1.0F;
            case FRIGID -> 0.65F;
            case WARM, SCORCHING -> 0.0F;
        };
    }

    /**
     * Computes the next Tipsy status amplifier after drinking an alcoholic beverage.
     * Pass {@code currentAmplifier = -1} when the drinker is currently sober.
     */
    public static int nextTipsyAmplifier(int currentAmplifier, int addedPotency) {
        int potency = Math.max(1, addedPotency);
        if (currentAmplifier < 0) {
            return Math.min(MAX_TIPSY_AMPLIFIER, potency - 1);
        }
        return Math.min(MAX_TIPSY_AMPLIFIER, currentAmplifier + potency);
    }

    /**
     * Reduces Tipsy amplifier after drinking tea or milk; returns {@code -1} when fully sobered.
     */
    public static int soberTipsyAmplifier(int currentAmplifier, int reduction) {
        if (currentAmplifier < 0) {
            return -1;
        }
        int next = currentAmplifier - Math.max(1, reduction);
        return next < 0 ? -1 : next;
    }
}

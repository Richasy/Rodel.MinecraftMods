package io.github.richasy.hearthharvest.api.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Pure immutable telemetry snapshot of an Ecology Pond computed from bounded basin scanning
 * and {@link io.github.richasy.hearthharvest.api.thermal.ThermalRegistry} sampling.
 */
public record PondStatusSnapshot(
    boolean enclosedValid,
    boolean overflowedOpenWater,
    FluidMedium fluidMedium,
    int fluidVolume,
    int maxDepth,
    ThermalTier thermalTier,
    int matchedSubstrateCount,
    int lightingDecorCount,
    int ecologyLevel,
    int maxFishCapacity,
    boolean thermalMatched
) {
    public static final PondStatusSnapshot EMPTY = new PondStatusSnapshot(
        false, false, FluidMedium.WATER, 0, 0, ThermalTier.AMBIENT, 0, 0, 0, 0, false
    );
}

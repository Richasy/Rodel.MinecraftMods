package io.github.richasy.hearthharvest.api.fishing;

import io.github.richasy.hearthharvest.api.aquaculture.PondSubstrateKind;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Immutable ecological, reeling, culinary, and aquaculture definition for a single cataloged species.
 * Pure Java record with no Minecraft bootstrap dependency so core calculators unit-test offline.
 */
public record FishSpeciesDef(
    String id,
    String itemId,
    FishHabitat habitat,
    FluidMedium fluid,
    ThermalTier minThermal,
    ThermalTier maxThermal,
    FishBehavior behavior,
    int difficulty,
    int minLengthCm,
    int maxLengthCm,
    int baseCatchWeight,
    boolean prefersNight,
    boolean prefersRain,
    boolean luminousInTank,
    FishFilletKind filletKind,
    String roeItemId,
    String rareGiftItemId,
    PondSubstrateKind preferredSubstrate,
    int accentRgb,
    boolean ornamentalPrimary
) {
    public boolean acceptsThermal(ThermalTier tier) {
        return tier != null && tier.level() >= minThermal.level() && tier.level() <= maxThermal.level();
    }
}

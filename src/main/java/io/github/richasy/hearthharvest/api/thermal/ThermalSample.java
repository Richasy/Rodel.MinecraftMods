package io.github.richasy.hearthharvest.api.thermal;

/**
 * Immutable result of sampling direct, conducted, and 3x3 neighborhood thermal conditions
 * around a kitchen or fermentation workstation.
 */
public record ThermalSample(
    ThermalTier effectiveTier,
    ThermalTier directOrConductedTier,
    boolean conducted,
    int frigidNeighbors,
    int chillyNeighbors,
    int warmNeighbors,
    int scorchingNeighbors
) {
    public static final ThermalSample AMBIENT = new ThermalSample(
        ThermalTier.AMBIENT,
        ThermalTier.AMBIENT,
        false,
        0,
        0,
        0,
        0
    );

    /** Returns true when the effective thermal tier supplies active cooking heat. */
    public boolean isHeated() {
        return effectiveTier.isHeated();
    }

    /** Returns true when the effective thermal tier supplies active cooling. */
    public boolean isChilled() {
        return effectiveTier.isChilled();
    }
}

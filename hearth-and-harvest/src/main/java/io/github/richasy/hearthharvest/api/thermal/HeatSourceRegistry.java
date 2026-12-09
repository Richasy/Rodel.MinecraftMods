package io.github.richasy.hearthharvest.api.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Objects;

/**
 * Compatibility facade over {@link ThermalRegistry} for add-ons using the original {@link HeatLevel}
 * contract. All registered resolvers are forwarded directly into {@link ThermalRegistry}.
 */
public final class HeatSourceRegistry {
    private HeatSourceRegistry() {}

    /** Registers an additional heat source resolver into {@link ThermalRegistry}. */
    public static void register(HeatSourceResolver resolver) {
        Objects.requireNonNull(resolver, "resolver");
        ThermalRegistry.register((level, pos, state) -> {
            HeatLevel levelResult = resolver.evaluate(level, pos, state);
            return levelResult == null ? ThermalTier.AMBIENT : levelResult.toThermalTier();
        });
    }

    /** Resolves the effective heat level reaching {@code appliancePos} directly or through one heat conductor. */
    public static HeatLevel resolveForAppliance(Level level, BlockPos appliancePos) {
        return HeatLevel.fromThermalTier(ThermalRegistry.sampleForAppliance(level, appliancePos).effectiveTier());
    }

    /** Convenience check for whether a cooking station at {@code appliancePos} receives usable heat. */
    public static boolean isHeated(Level level, BlockPos appliancePos) {
        return ThermalRegistry.sampleForAppliance(level, appliancePos).isHeated();
    }
}

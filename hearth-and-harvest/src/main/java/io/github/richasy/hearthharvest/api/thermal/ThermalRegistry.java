package io.github.richasy.hearthharvest.api.thermal;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.core.ThermalCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central bidirectional thermal registry supporting direct/conducted evaluation beneath
 * cooking workstations and 3x3 neighborhood sampling for brewing/aging/ambient appliances.
 */
public final class ThermalRegistry {
    private static final List<ThermalSourceResolver> RESOLVERS = new CopyOnWriteArrayList<>();

    static {
        register((level, pos, state) -> {
            if (state.is(HearthTags.Blocks.FRIGID_SOURCES)) {
                return ThermalTier.FRIGID;
            }
            if (state.is(HearthTags.Blocks.COLD_SOURCES)) {
                return ThermalTier.CHILLY;
            }
            boolean litBlocked = state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT);
            if (!litBlocked && state.is(HearthTags.Blocks.SCORCHING_SOURCES)) {
                return ThermalTier.SCORCHING;
            }
            if (!litBlocked && state.is(HearthTags.Blocks.HEAT_SOURCES)) {
                return ThermalTier.WARM;
            }
            return ThermalTier.AMBIENT;
        });
    }

    private ThermalRegistry() {}

    /** Registers a custom 5-tier thermal block resolver. */
    public static void register(ThermalSourceResolver resolver) {
        RESOLVERS.add(Objects.requireNonNull(resolver, "resolver"));
    }

    /** Evaluates the thermal tier of a single block in the world across all registered resolvers. */
    public static ThermalTier evaluateBlock(Level level, BlockPos pos, BlockState state) {
        ThermalTier best = ThermalTier.AMBIENT;
        for (ThermalSourceResolver resolver : RESOLVERS) {
            ThermalTier candidate = resolver.evaluate(level, pos, state);
            if (candidate != null) {
                best = ThermalTier.stronger(best, candidate);
            }
        }
        return best;
    }

    /**
     * Resolves direct-below and single-block conductor thermal transfer for cooking appliances
     * such as Cooking Pots, Skillets, and Kettles.
     */
    public static ThermalSample sampleForAppliance(Level level, BlockPos appliancePos) {
        BlockPos belowPos = appliancePos.below();
        BlockState belowState = level.getBlockState(belowPos);
        ThermalTier direct = evaluateBlock(level, belowPos, belowState);
        boolean conductor = direct == ThermalTier.AMBIENT && belowState.is(HearthTags.Blocks.HEAT_CONDUCTORS);
        ThermalTier conducted = conductor
            ? evaluateBlock(level, appliancePos.below(2), level.getBlockState(appliancePos.below(2)))
            : ThermalTier.AMBIENT;
        ThermalTier effective = ThermalCalculator.combineDirectAndConducted(direct, conductor, conducted);
        return new ThermalSample(effective, effective, conductor && conducted != ThermalTier.AMBIENT, 0, 0, 0, 0);
    }

    /**
     * Resolves full 5-tier thermal balance combining direct/conducted transfer below with the
     * surrounding 3x3x3 neighborhood (excluding the station itself and direct-below block).
     */
    public static ThermalSample sampleNeighborhood(Level level, BlockPos stationPos) {
        ThermalSample base = sampleForAppliance(level, stationPos);
        BlockPos belowPos = stationPos.below();
        int frigid = 0;
        int chilly = 0;
        int warm = 0;
        int scorching = 0;
        for (BlockPos cursor : BlockPos.betweenClosed(stationPos.offset(-1, -1, -1), stationPos.offset(1, 1, 1))) {
            if (cursor.equals(stationPos) || cursor.equals(belowPos)) {
                continue;
            }
            ThermalTier neighbor = evaluateBlock(level, cursor, level.getBlockState(cursor));
            switch (neighbor) {
                case FRIGID -> frigid++;
                case CHILLY -> chilly++;
                case WARM -> warm++;
                case SCORCHING -> scorching++;
                case AMBIENT -> {}
            }
        }
        ThermalTier effective = ThermalCalculator.sampleNeighborhood(
            base.directOrConductedTier(),
            frigid,
            chilly,
            warm,
            scorching
        );
        return new ThermalSample(effective, base.directOrConductedTier(), base.conducted(), frigid, chilly, warm, scorching);
    }

    /**
     * Checks whether any active heat source ({@link ThermalTier#isHeated()}) exists within a 3x3x3
     * cube centered on {@code centerPos}, respecting {@code LIT} state and custom resolvers.
     */
    public static boolean hasNearbyHeat(Level level, BlockPos centerPos) {
        for (BlockPos cursor : BlockPos.betweenClosed(centerPos.offset(-1, -1, -1), centerPos.offset(1, 1, 1))) {
            if (evaluateBlock(level, cursor, level.getBlockState(cursor)).isHeated()) {
                return true;
            }
        }
        return false;
    }
}

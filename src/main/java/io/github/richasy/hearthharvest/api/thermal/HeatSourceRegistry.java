package io.github.richasy.hearthharvest.api.thermal;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central extensible registry resolving thermal sources and heat conductors beneath cooking stations.
 */
public final class HeatSourceRegistry {
    private static final List<HeatSourceResolver> RESOLVERS = new CopyOnWriteArrayList<>();

    static {
        register((level, pos, state) -> {
            if (!state.is(HearthTags.Blocks.HEAT_SOURCES)) {
                return HeatLevel.COLD;
            }
            if (state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT)) {
                return HeatLevel.COLD;
            }
            return HeatLevel.HEATED;
        });
    }

    private HeatSourceRegistry() {}

    /** Registers an additional heat source resolver for add-on interoperability. */
    public static void register(HeatSourceResolver resolver) {
        RESOLVERS.add(Objects.requireNonNull(resolver, "resolver"));
    }

    /** Resolves the effective heat level reaching {@code appliancePos} directly or through one heat conductor. */
    public static HeatLevel resolveForAppliance(Level level, BlockPos appliancePos) {
        BlockPos belowPos = appliancePos.below();
        BlockState belowState = level.getBlockState(belowPos);
        HeatLevel direct = evaluateBlock(level, belowPos, belowState);
        if (direct.isHeated()) {
            return direct;
        }
        if (belowState.is(HearthTags.Blocks.HEAT_CONDUCTORS)) {
            BlockPos conductedPos = appliancePos.below(2);
            return evaluateBlock(level, conductedPos, level.getBlockState(conductedPos));
        }
        return HeatLevel.COLD;
    }

    /** Convenience check for whether a cooking station at {@code appliancePos} receives usable heat. */
    public static boolean isHeated(Level level, BlockPos appliancePos) {
        return resolveForAppliance(level, appliancePos).isHeated();
    }

    private static HeatLevel evaluateBlock(Level level, BlockPos pos, BlockState state) {
        HeatLevel best = HeatLevel.COLD;
        for (HeatSourceResolver resolver : RESOLVERS) {
            best = HeatLevel.max(best, resolver.evaluate(level, pos, state));
        }
        return best;
    }
}

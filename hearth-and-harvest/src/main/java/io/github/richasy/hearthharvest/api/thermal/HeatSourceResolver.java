package io.github.richasy.hearthharvest.api.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Extension strategy enabling add-ons to provide custom heat sources or superheated burners
 * for Cooking Pots and Skillets.
 */
@FunctionalInterface
public interface HeatSourceResolver {
    /**
     * Evaluates the thermal intensity supplied by the block directly below a cooking appliance.
     *
     * @param level current world
     * @param sourcePos position of the candidate heat source block
     * @param sourceState block state at {@code sourcePos}
     * @return resolved heat level, or {@link HeatLevel#COLD} if unrecognized
     */
    HeatLevel evaluate(Level level, BlockPos sourcePos, BlockState sourceState);
}

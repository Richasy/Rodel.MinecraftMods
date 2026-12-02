package io.github.richasy.hearthharvest.api.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Extension strategy enabling add-ons to classify any world block into the 5-tier
 * {@link ThermalTier} scale for cooking, boiling, and fermentation workstations.
 */
@FunctionalInterface
public interface ThermalSourceResolver {
    /**
     * Evaluates the thermal tier contributed by the block at {@code sourcePos}.
     *
     * @param level current world
     * @param sourcePos block position being sampled
     * @param sourceState block state at {@code sourcePos}
     * @return resolved thermal tier, or {@link ThermalTier#AMBIENT} if neutral/unrecognized
     */
    ThermalTier evaluate(Level level, BlockPos sourcePos, BlockState sourceState);
}

package io.github.richasy.hearthharvest.content.agriculture;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Two-block-tall wild golden corn generating across Overworld plains and savannas. */
public final class WildCornBlock extends DoublePlantBlock {
    public WildCornBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(BlockTags.DIRT) || super.mayPlaceOn(floor, level, pos);
    }
}

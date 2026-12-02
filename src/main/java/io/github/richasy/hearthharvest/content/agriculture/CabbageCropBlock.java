package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Eight-stage cabbage crop growable on vanilla farmland and Rich Soil Farmland. */
public final class CabbageCropBlock extends CropBlock {
    private static final VoxelShape[] SHAPES = new VoxelShape[] {
        Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 5.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 7.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 9.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 9.0, 16.0),
        Block.box(0.0, 0.0, 0.0, 16.0, 10.0, 16.0)
    };

    public CabbageCropBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(Blocks.FARMLAND) || floor.is(HearthBlocks.RICH_SOIL_FARMLAND) || floor.is(HearthBlocks.PLANTER_BOX);
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return HearthItems.CABBAGE_SEEDS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[getAge(state)];
    }
}

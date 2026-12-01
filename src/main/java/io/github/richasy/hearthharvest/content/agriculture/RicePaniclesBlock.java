package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Upper rice panicles growing atop a mature submerged RiceCropBlock. */
public final class RicePaniclesBlock extends CropBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty RICE_AGE = BlockStateProperties.AGE_3;

    private static final VoxelShape[] SHAPES = new VoxelShape[] {
        Block.box(3.0, 0.0, 3.0, 13.0, 6.0, 13.0),
        Block.box(3.0, 0.0, 3.0, 13.0, 10.0, 13.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0),
        Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0)
    };

    public RicePaniclesBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RICE_AGE);
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return RICE_AGE;
    }

    @Override
    public int getMaxAge() {
        return MAX_AGE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(HearthBlocks.RICE_CROP);
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return HearthItems.RICE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[getAge(state)];
    }
}

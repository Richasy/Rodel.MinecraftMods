package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Spicy 4-stage Nether/Overworld Chili Pepper crop thriving on Farmland, Rich Soil, and Soul Soil. */
public final class ChiliCropBlock extends CropBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty CHILI_AGE = BlockStateProperties.AGE_3;

    private static final VoxelShape[] SHAPES = new VoxelShape[] {
        Block.box(3.0, 0.0, 3.0, 13.0, 4.0, 13.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0)
    };

    public ChiliCropBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return CHILI_AGE;
    }

    @Override
    public int getMaxAge() {
        return MAX_AGE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHILI_AGE);
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(Blocks.FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL_FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL)
            || floor.is(HearthBlocks.PLANTER_BOX)
            || floor.is(Blocks.SOUL_SOIL)
            || floor.is(Blocks.CRIMSON_NYLIUM);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = getAge(state);
        if (age < getMaxAge() && random.nextInt(4) == 0) {
            level.setBlock(pos, getStateForAge(age + 1), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return HearthItems.CHILI_SEEDS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[getAge(state)];
    }
}

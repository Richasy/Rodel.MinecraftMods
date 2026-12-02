package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/** Reusable four-stage overworld crop growing on Farmland, Rich Soil Farmland, and Planter Boxes. */
public final class SimpleHearthCropBlock extends CropBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty CROP_AGE = BlockStateProperties.AGE_3;

    private static final VoxelShape[] DEFAULT_SHAPES = new VoxelShape[] {
        Block.box(2.0, 0.0, 2.0, 14.0, 4.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0),
        Block.box(1.5, 0.0, 1.5, 14.5, 11.0, 14.5),
        Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0)
    };

    private final Supplier<ItemLike> seedSupplier;

    public SimpleHearthCropBlock(Supplier<ItemLike> seedSupplier, Properties properties) {
        super(properties);
        this.seedSupplier = seedSupplier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CROP_AGE);
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return CROP_AGE;
    }

    @Override
    public int getMaxAge() {
        return MAX_AGE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(HearthTags.Blocks.FERTILE_FARMLAND)
            || floor.is(Blocks.FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL_FARMLAND)
            || floor.is(HearthBlocks.PLANTER_BOX);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos, 0) >= 9) {
            int age = getAge(state);
            if (age < getMaxAge() && random.nextInt(4) == 0) {
                level.setBlock(pos, getStateForAge(age + 1), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return seedSupplier.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return DEFAULT_SHAPES[getAge(state)];
    }
}

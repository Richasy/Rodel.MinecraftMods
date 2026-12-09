package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Two-block-tall golden Corn crop. Lower stalks mature to stage 3 and sprout an upper stalk with
 * golden cobs and tassels; right-click or scythe harvesting resets cleanly back to a young sprout.
 */
public final class CornCropBlock extends VegetationBlock implements BonemealableBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final VoxelShape[] LOWER_SHAPES = new VoxelShape[] {
        Block.box(3.0, 0.0, 3.0, 13.0, 6.0, 13.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 11.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0)
    };
    private static final VoxelShape[] UPPER_SHAPES = new VoxelShape[] {
        Block.box(3.0, 0.0, 3.0, 13.0, 6.0, 13.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0)
    };

    public CornCropBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AGE, 0).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int age = state.getValue(AGE);
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? UPPER_SHAPES[age] : LOWER_SHAPES[age];
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(HearthTags.Blocks.FERTILE_FARMLAND)
            || floor.is(Blocks.FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL_FARMLAND)
            || floor.is(HearthBlocks.PLANTER_BOX);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER && below.getValue(AGE) >= 2;
        }
        return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below());
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        LevelReader level,
        ScheduledTickAccess ticks,
        BlockPos pos,
        Direction direction,
        BlockPos neighborPos,
        BlockState neighborState,
        RandomSource random
    ) {
        if (!state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(HearthItems.CORN_KERNELS);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos, 0) < 9 || random.nextInt(4) != 0) {
            return;
        }
        growStep(level, pos, state);
    }

    private void growStep(ServerLevel level, BlockPos pos, BlockState state) {
        DoubleBlockHalf half = state.getValue(HALF);
        int age = state.getValue(AGE);
        if (half == DoubleBlockHalf.LOWER) {
            if (age < MAX_AGE) {
                int nextAge = age + 1;
                level.setBlock(pos, state.setValue(AGE, nextAge), Block.UPDATE_ALL);
                if (nextAge >= 2 && level.getBlockState(pos.above()).isAir()) {
                    level.setBlock(pos.above(), defaultBlockState().setValue(HALF, DoubleBlockHalf.UPPER).setValue(AGE, 0), Block.UPDATE_ALL);
                }
            } else {
                BlockPos abovePos = pos.above();
                BlockState above = level.getBlockState(abovePos);
                if (above.isAir()) {
                    level.setBlock(abovePos, defaultBlockState().setValue(HALF, DoubleBlockHalf.UPPER).setValue(AGE, 0), Block.UPDATE_ALL);
                } else if (above.is(this) && above.getValue(HALF) == DoubleBlockHalf.UPPER && above.getValue(AGE) < MAX_AGE) {
                    level.setBlock(abovePos, above.setValue(AGE, above.getValue(AGE) + 1), Block.UPDATE_ALL);
                }
            }
        } else if (age < MAX_AGE) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_ALL);
        }
    }

    /** Returns true if this corn stalk (checking its upper half when targeted at lower) is fully mature. */
    public boolean isMature(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos upperPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos : pos.above();
        BlockState upper = level.getBlockState(upperPos);
        return upper.is(this) && upper.getValue(HALF) == DoubleBlockHalf.UPPER && upper.getValue(AGE) >= MAX_AGE;
    }

    /** Harvests a mature 2-block Corn plant and resets the lower stalk to stage 0. */
    public boolean tryHarvest(Level level, BlockPos pos, BlockState state, @Nullable Player player, ItemStack tool) {
        BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        BlockPos upperPos = lowerPos.above();
        BlockState upper = level.getBlockState(upperPos);
        if (!upper.is(this) || upper.getValue(HALF) != DoubleBlockHalf.UPPER || upper.getValue(AGE) < MAX_AGE) {
            return false;
        }
        if (level instanceof ServerLevel serverLevel) {
            RandomSource random = serverLevel.getRandom();
            int fortune = fortuneLevel(serverLevel, tool);
            int cornCount = 2 + random.nextInt(2) + (fortune > 0 ? random.nextInt(fortune + 1) : 0);
            int extraKernels = random.nextInt(2 + fortune);
            Block.popResource(serverLevel, upperPos, new ItemStack(HearthItems.CORN, cornCount));
            if (extraKernels > 0) {
                Block.popResource(serverLevel, lowerPos, new ItemStack(HearthItems.CORN_KERNELS, extraKernels));
            }
            serverLevel.setBlock(upperPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            serverLevel.setBlock(lowerPos, defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER).setValue(AGE, 0), Block.UPDATE_ALL);
            serverLevel.playSound(null, lowerPos, SoundEvents.CROP.breakSound().orElseThrow(), SoundSource.BLOCKS, 0.9F, 1.0F + random.nextFloat() * 0.15F);
        }
        return true;
    }

    private static int fortuneLevel(ServerLevel level, ItemStack tool) {
        var lookup = level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookup.isEmpty()) {
            return 0;
        }
        Holder<Enchantment> fortune = lookup.get().get(Enchantments.FORTUNE).orElse(null);
        return fortune == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(fortune, tool);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return !isMature(level, pos, state);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        growStep(level, pos, state);
        BlockState refreshed = level.getBlockState(pos);
        if (refreshed.is(this) && !isMature(level, pos, refreshed)) {
            growStep(level, pos, refreshed);
        }
    }
}

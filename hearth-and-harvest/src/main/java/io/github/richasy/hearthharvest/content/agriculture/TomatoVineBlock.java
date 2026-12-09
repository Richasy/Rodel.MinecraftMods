package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Mature tomato vine supporting repeated right-click harvesting and upward climbing onto Rope blocks. */
public final class TomatoVineBlock extends VegetationBlock implements BonemealableBlock {
    public static final int MAX_AGE = 3;
    public static final int MAX_ROPE_HEIGHT = 3;
    public static final IntegerProperty VINE_AGE = BlockStateProperties.AGE_3;
    public static final BooleanProperty ROPELOGGED = BooleanProperty.create("ropelogged");

    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);

    public TomatoVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(VINE_AGE, 0).setValue(ROPELOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VINE_AGE, ROPELOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(HearthTags.Blocks.FERTILE_FARMLAND)
            || floor.is(Blocks.FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL_FARMLAND)
            || floor.is(HearthBlocks.PLANTER_BOX)
            || floor.is(HearthBlocks.TOMATO_CROP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (state.getValue(ROPELOGGED)) {
            return below.is(HearthBlocks.TOMATO_CROP) || below.is(HearthBlocks.BUDDING_TOMATO_CROP);
        }
        return mayPlaceOn(below, level, pos.below());
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos, 0) < 9) {
            return;
        }
        int age = state.getValue(VINE_AGE);
        if (age < MAX_AGE && random.nextInt(5) == 0) {
            level.setBlock(pos, state.setValue(VINE_AGE, age + 1), Block.UPDATE_CLIENTS);
        } else if (age == MAX_AGE && random.nextInt(4) == 0) {
            attemptRopeClimb(level, pos);
        }
    }

    public boolean attemptRopeClimb(ServerLevel level, BlockPos pos) {
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (aboveState.is(HearthBlocks.WOODEN_TRELLIS) && aboveState.getValue(WoodenTrellisBlock.VINE) == WoodenTrellisBlock.TrellisVine.NONE) {
            level.setBlock(
                abovePos,
                aboveState.setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.TOMATO)
                    .setValue(WoodenTrellisBlock.AGE, 0)
                    .setValue(WoodenTrellisBlock.TRIMMED, false),
                Block.UPDATE_ALL
            );
            return true;
        }
        if (!aboveState.is(HearthTags.Blocks.ROPE_BLOCKS)) {
            return false;
        }
        int height = 1;
        BlockPos cursor = pos.below();
        while (level.getBlockState(cursor).is(HearthBlocks.TOMATO_CROP)) {
            height++;
            cursor = cursor.below();
        }
        if (height >= MAX_ROPE_HEIGHT) {
            return false;
        }
        level.setBlock(abovePos, defaultBlockState().setValue(VINE_AGE, 0).setValue(ROPELOGGED, true), Block.UPDATE_ALL);
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (tryHarvest(level, pos, state)) {
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    public boolean tryHarvest(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(VINE_AGE) != MAX_AGE) {
            return false;
        }
        if (!level.isClientSide()) {
            int count = 1 + level.getRandom().nextInt(2);
            Block.popResource(level, pos, new ItemStack(HearthItems.TOMATO, count));
            if (level.getRandom().nextFloat() < 0.05F) {
                Block.popResource(level, pos, new ItemStack(HearthItems.ROTTEN_TOMATO));
            }
            level.playSound(null, pos, HearthSounds.BLOCK_TOMATO_PICK_FROM_BUSH, SoundSource.BLOCKS, 1.0F, 0.8F + level.getRandom().nextFloat() * 0.4F);
            level.setBlock(pos, state.setValue(VINE_AGE, 0), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        BlockState above = level.getBlockState(pos.above());
        return state.getValue(VINE_AGE) < MAX_AGE
            || above.is(HearthTags.Blocks.ROPE_BLOCKS)
            || (above.is(HearthBlocks.WOODEN_TRELLIS) && above.getValue(WoodenTrellisBlock.VINE) == WoodenTrellisBlock.TrellisVine.NONE);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        int age = state.getValue(VINE_AGE);
        if (age < MAX_AGE) {
            level.setBlock(pos, state.setValue(VINE_AGE, Math.min(MAX_AGE, age + 1 + random.nextInt(2))), Block.UPDATE_CLIENTS);
        } else {
            attemptRopeClimb(level, pos);
        }
    }
}

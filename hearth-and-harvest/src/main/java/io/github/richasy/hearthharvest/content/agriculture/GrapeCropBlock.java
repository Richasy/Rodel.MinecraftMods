package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ground-planted Grape vine crop supporting repeated right-click berry picking and automatic
 * upward climbing onto any {@link WoodenTrellisBlock} placed overhead.
 */
public final class GrapeCropBlock extends VegetationBlock implements BonemealableBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;

    private static final VoxelShape[] SHAPES = new VoxelShape[] {
        Block.box(3.0, 0.0, 3.0, 13.0, 6.0, 13.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0),
        Block.box(1.5, 0.0, 1.5, 14.5, 15.0, 14.5)
    };

    public GrapeCropBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.is(HearthTags.Blocks.FERTILE_FARMLAND)
            || floor.is(Blocks.FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL_FARMLAND)
            || floor.is(HearthBlocks.PLANTER_BOX);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(HearthItems.GRAPES);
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
        int age = state.getValue(AGE);
        if (age < MAX_AGE && random.nextInt(4) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        } else if (age == MAX_AGE && random.nextInt(4) == 0) {
            attemptTrellisClimb(level, pos);
        }
    }

    public boolean attemptTrellisClimb(ServerLevel level, BlockPos pos) {
        BlockPos abovePos = pos.above();
        BlockState above = level.getBlockState(abovePos);
        if (above.is(HearthBlocks.WOODEN_TRELLIS) && above.getValue(WoodenTrellisBlock.VINE) == WoodenTrellisBlock.TrellisVine.NONE) {
            level.setBlock(
                abovePos,
                above.setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.GRAPES)
                    .setValue(WoodenTrellisBlock.AGE, 0)
                    .setValue(WoodenTrellisBlock.TRIMMED, false),
                Block.UPDATE_ALL
            );
            return true;
        }
        return false;
    }

    @Override
    protected InteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hit
    ) {
        if (stack.is(Items.BONE_MEAL) && state.getValue(AGE) < MAX_AGE) {
            return InteractionResult.PASS;
        }
        if (tryHarvest(level, pos, state)) {
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (tryHarvest(level, pos, state)) {
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    public boolean tryHarvest(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(AGE) < MAX_AGE) {
            return false;
        }
        if (!level.isClientSide()) {
            RandomSource random = level.getRandom();
            Block.popResource(level, pos, new ItemStack(HearthItems.GRAPES, 2 + random.nextInt(2)));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.9F, 1.0F + random.nextFloat() * 0.2F);
            level.setBlock(pos, state.setValue(AGE, 1), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        BlockState above = level.getBlockState(pos.above());
        return state.getValue(AGE) < MAX_AGE
            || (above.is(HearthBlocks.WOODEN_TRELLIS) && above.getValue(WoodenTrellisBlock.VINE) == WoodenTrellisBlock.TrellisVine.NONE);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE) {
            level.setBlock(pos, state.setValue(AGE, Math.min(MAX_AGE, age + 1 + random.nextInt(2))), Block.UPDATE_CLIENTS);
        } else {
            attemptTrellisClimb(level, pos);
        }
    }
}

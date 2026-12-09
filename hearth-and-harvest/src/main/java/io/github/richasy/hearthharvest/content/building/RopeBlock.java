package io.github.richasy.hearthharvest.content.building;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Climbable rope block supporting downward extension, horizontal ties, and bell ties. */
public final class RopeBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty TIED_TO_BELL = BooleanProperty.create("tied_to_bell");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape POST_SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);

    public RopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
            .setValue(NORTH, false)
            .setValue(EAST, false)
            .setValue(SOUTH, false)
            .setValue(WEST, false)
            .setValue(TIED_TO_BELL, false)
            .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, TIED_TO_BELL, WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POST_SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return computeState(level, pos, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    public BlockState computeState(LevelReader level, BlockPos pos, boolean waterlogged) {
        return defaultBlockState()
            .setValue(NORTH, connectsTo(level, pos.north(), Direction.SOUTH))
            .setValue(EAST, connectsTo(level, pos.east(), Direction.WEST))
            .setValue(SOUTH, connectsTo(level, pos.south(), Direction.NORTH))
            .setValue(WEST, connectsTo(level, pos.west(), Direction.EAST))
            .setValue(TIED_TO_BELL, level.getBlockState(pos.above()).getBlock() instanceof BellBlock)
            .setValue(WATERLOGGED, waterlogged);
    }

    private static boolean connectsTo(LevelReader level, BlockPos neighborPos, Direction faceTowardRope) {
        BlockState state = level.getBlockState(neighborPos);
        return state.is(HearthBlocks.ROPE) || state.isFaceSturdy(level, neighborPos, faceTowardRope);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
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
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return computeState(level, pos, state.getValue(WATERLOGGED));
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
        if (stack.is(HearthItems.ROPE) && extendDownward(level, pos, player, stack)) {
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            BlockPos bottom = findBottomRope(level, pos);
            if (!level.isClientSide()) {
                BlockState bottomState = level.getBlockState(bottom);
                BlockState replacement = bottomState.getValue(WATERLOGGED)
                    ? Fluids.WATER.defaultFluidState().createLegacyBlock()
                    : Blocks.AIR.defaultBlockState();
                level.setBlock(bottom, replacement, Block.UPDATE_ALL);
                if (!player.getAbilities().instabuild) {
                    ItemDelivery.giveOrDrop(player, new ItemStack(HearthItems.ROPE));
                }
                level.playSound(null, pos, SoundEvents.WOOL.breakSound().orElseThrow(), SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (tryRingBellAbove(level, pos)) {
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    private static boolean tryRingBellAbove(Level level, BlockPos startPos) {
        BlockPos.MutableBlockPos cursor = startPos.mutable();
        for (int i = 0; i < 24; i++) {
            cursor.move(Direction.UP);
            BlockState state = level.getBlockState(cursor);
            if (state.is(HearthBlocks.ROPE)) {
                continue;
            }
            if (state.getBlock() instanceof BellBlock bell) {
                if (!level.isClientSide()) {
                    bell.attemptToRing(level, cursor, state.getValue(BellBlock.FACING).getClockWise());
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static boolean extendDownward(Level level, BlockPos startPos, @Nullable Player player, ItemStack stack) {
        BlockPos.MutableBlockPos cursor = startPos.mutable();
        for (int i = 0; i < 64; i++) {
            cursor.move(Direction.DOWN);
            if (cursor.getY() < level.getMinY()) {
                return false;
            }
            BlockState target = level.getBlockState(cursor);
            if (target.is(HearthBlocks.ROPE)) {
                continue;
            }
            if (target.canBeReplaced()) {
                if (!level.isClientSide()) {
                    boolean waterlogged = level.getFluidState(cursor).getType() == Fluids.WATER;
                    BlockState placed = ((RopeBlock) HearthBlocks.ROPE).computeState(level, cursor, waterlogged);
                    level.setBlock(cursor, placed, Block.UPDATE_ALL);
                    level.playSound(null, cursor, SoundEvents.WOOL.placeSound().orElseThrow(), SoundSource.BLOCKS, 0.8F, 1.0F);
                    if (player == null || !player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return true;
            }
            return false;
        }
        return false;
    }

    private static BlockPos findBottomRope(Level level, BlockPos startPos) {
        BlockPos cursor = startPos;
        while (level.getBlockState(cursor.below()).is(HearthBlocks.ROPE)) {
            cursor = cursor.below();
        }
        return cursor;
    }
}

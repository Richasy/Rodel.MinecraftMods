package io.github.richasy.hearthharvest.content.building;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rustic rope-and-post fence supporting lead tethering and seamless connection to Rope Fence Gates. */
public final class RopeFenceBlock extends CrossCollisionBlock {
    private static final VoxelShape POST = Block.box(7.0, 0.0, 7.0, 9.0, 16.0, 9.0);

    public RopeFenceBlock(Properties properties) {
        super(1.0F, 1.0F, 16.0F, 16.0F, 24.0F, properties);
        registerDefaultState(defaultBlockState()
            .setValue(NORTH, false)
            .setValue(EAST, false)
            .setValue(SOUTH, false)
            .setValue(WEST, false)
            .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, WEST, SOUTH, WATERLOGGED);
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
        if (stack.is(Items.LEAD)) {
            return level.isClientSide() ? InteractionResult.SUCCESS : LeadItem.bindPlayerMobs(player, level, pos);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return !level.isClientSide() ? LeadItem.bindPlayerMobs(player, level, pos) : InteractionResult.PASS;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POST;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return POST;
    }

    public boolean connectsTo(BlockState state, boolean sideSolid, Direction direction) {
        boolean gate = state.is(HearthBlocks.ROPE_FENCE_GATE) && FenceGateBlock.connectsToDirection(state, direction);
        return (!isExceptionForConnection(state) && sideSolid) || state.is(this) || gate;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        FluidState fluid = context.getLevel().getFluidState(pos);
        BlockState n = level.getBlockState(pos.north());
        BlockState e = level.getBlockState(pos.east());
        BlockState s = level.getBlockState(pos.south());
        BlockState w = level.getBlockState(pos.west());
        return defaultBlockState()
            .setValue(NORTH, connectsTo(n, n.isFaceSturdy(level, pos.north(), Direction.SOUTH), Direction.SOUTH))
            .setValue(EAST, connectsTo(e, e.isFaceSturdy(level, pos.east(), Direction.WEST), Direction.WEST))
            .setValue(SOUTH, connectsTo(s, s.isFaceSturdy(level, pos.south(), Direction.NORTH), Direction.NORTH))
            .setValue(WEST, connectsTo(w, w.isFaceSturdy(level, pos.west(), Direction.EAST), Direction.EAST))
            .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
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
        if (direction.getAxis().getPlane() == Direction.Plane.HORIZONTAL) {
            return state.setValue(
                PROPERTY_BY_DIRECTION.get(direction),
                connectsTo(neighborState, neighborState.isFaceSturdy(level, neighborPos, direction.getOpposite()), direction.getOpposite())
            );
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }
}

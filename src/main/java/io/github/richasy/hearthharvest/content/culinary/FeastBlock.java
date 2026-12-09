package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/** Placeable multi-serving banquet dish scooped into bowls and emitting {@link CulinaryEvents#FEAST_SERVED}. */
public class FeastBlock extends Block {
    public static final int DEFAULT_MAX_SERVINGS = 4;
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty SERVINGS = IntegerProperty.create("servings", 0, DEFAULT_MAX_SERVINGS);

    private static final VoxelShape PLATE_SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 2.0, 15.0);
    private static final VoxelShape DISH_SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 8.0, 15.0);

    private final Supplier<Item> servingItem;
    private final boolean hasLeftovers;

    public FeastBlock(Supplier<Item> servingItem, boolean hasLeftovers, Properties properties) {
        super(properties);
        this.servingItem = servingItem;
        this.hasLeftovers = hasLeftovers;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(getServingsProperty(), getMaxServings()));
    }

    public IntegerProperty getServingsProperty() {
        return SERVINGS;
    }

    public int getMaxServings() {
        return DEFAULT_MAX_SERVINGS;
    }

    public ItemStack getServingItem(BlockState state) {
        return new ItemStack(servingItem.get());
    }

    public boolean requiresBowl() {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, getServingsProperty());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(getServingsProperty()) == 0 ? PLATE_SHAPE : DISH_SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isSolid();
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
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
            ? Blocks.AIR.defaultBlockState()
            : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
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
        return takeServing(level, pos, state, player, stack);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return takeServing(level, pos, state, player, ItemStack.EMPTY);
    }

    private InteractionResult takeServing(Level level, BlockPos pos, BlockState state, Player player, ItemStack heldStack) {
        int servings = state.getValue(getServingsProperty());
        if (servings == 0) {
            if (!level.isClientSide()) {
                level.playSound(null, pos, SoundEvents.WOOD.breakSound().orElseThrow(), SoundSource.PLAYERS, 0.8F, 0.8F);
                if (hasLeftovers) {
                    Block.popResource(level, pos, new ItemStack(Items.BOWL));
                }
                level.destroyBlock(pos, false);
            }
            return InteractionResult.SUCCESS;
        }

        if (requiresBowl() && !heldStack.is(Items.BOWL)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("block.hearthharvest.feast.use_container", Items.BOWL.getName(new ItemStack(Items.BOWL))));
            }
            return InteractionResult.SUCCESS;
        }

        if (!level.isClientSide()) {
            ItemStack portion = getServingItem(state);
            if (requiresBowl() && !player.getAbilities().instabuild) {
                heldStack.shrink(1);
            }
            ItemDelivery.giveOrDrop(player, portion.copy());
            int remaining = servings - 1;
            if (remaining == 0 && !hasLeftovers) {
                level.removeBlock(pos, false);
            } else {
                level.setBlock(pos, state.setValue(getServingsProperty(), remaining), Block.UPDATE_ALL);
            }
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
            if (level instanceof ServerLevel serverLevel) {
                CulinaryEvents.FEAST_SERVED.invoker().onFeastServed(serverLevel, pos, player, portion, remaining);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return state.getValue(getServingsProperty());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}

package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Modular connected-glass Aquarium Tank block supporting multi-block merging (up to 45 cells),
 * live fish display, luminous tank glow, substrate decoration, and zero-GUI tactile interaction.
 */
public final class AquariumTankBlock extends BaseEntityBlock {
    public static final BooleanProperty CONN_NORTH = BooleanProperty.create("conn_north");
    public static final BooleanProperty CONN_SOUTH = BooleanProperty.create("conn_south");
    public static final BooleanProperty CONN_EAST = BooleanProperty.create("conn_east");
    public static final BooleanProperty CONN_WEST = BooleanProperty.create("conn_west");
    public static final BooleanProperty CONN_UP = BooleanProperty.create("conn_up");
    public static final BooleanProperty CONN_DOWN = BooleanProperty.create("conn_down");
    public static final BooleanProperty GLOWING = BooleanProperty.create("glowing");

    public AquariumTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(
            defaultBlockState()
                .setValue(CONN_NORTH, false)
                .setValue(CONN_SOUTH, false)
                .setValue(CONN_EAST, false)
                .setValue(CONN_WEST, false)
                .setValue(CONN_UP, false)
                .setValue(CONN_DOWN, false)
                .setValue(GLOWING, false)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONN_NORTH, CONN_SOUTH, CONN_EAST, CONN_WEST, CONN_UP, CONN_DOWN, GLOWING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return syncConnections(context.getLevel(), context.getClickedPos(), defaultBlockState().setValue(GLOWING, false));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) && !level.isClientSide()) {
            BlockState synced = syncConnections(level, pos, state);
            if (!synced.equals(state)) {
                level.setBlock(pos, synced, Block.UPDATE_ALL);
            }
        }
    }

    public BlockState syncConnections(LevelReader level, BlockPos pos, BlockState state) {
        return state
            .setValue(CONN_NORTH, isTank(level, pos.north()))
            .setValue(CONN_SOUTH, isTank(level, pos.south()))
            .setValue(CONN_EAST, isTank(level, pos.east()))
            .setValue(CONN_WEST, isTank(level, pos.west()))
            .setValue(CONN_UP, isTank(level, pos.above()))
            .setValue(CONN_DOWN, isTank(level, pos.below()));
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
        boolean connected = neighborState.getBlock() instanceof AquariumTankBlock;
        return switch (direction) {
            case NORTH -> state.setValue(CONN_NORTH, connected);
            case SOUTH -> state.setValue(CONN_SOUTH, connected);
            case EAST -> state.setValue(CONN_EAST, connected);
            case WEST -> state.setValue(CONN_WEST, connected);
            case UP -> state.setValue(CONN_UP, connected);
            case DOWN -> state.setValue(CONN_DOWN, connected);
        };
    }

    private static boolean isTank(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof AquariumTankBlock;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AquariumTankBlockEntity(pos, state);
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
        if (!(level.getBlockEntity(pos) instanceof AquariumTankBlockEntity cell)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        // 1. Scoop fish out with empty bucket
        if (stack.is(Items.BUCKET)) {
            if (level instanceof ServerLevel serverLevel) {
                AquariumTankBlockEntity controller = cell.resolveController(serverLevel);
                Optional<FishRecord> scooped = controller.removeLastFish(serverLevel);
                if (scooped.isPresent()) {
                    ItemStack filled = FishingItemHelper.createLiveFishBucket(scooped.get());
                    if (!filled.isEmpty()) {
                        if (!player.getAbilities().instabuild) {
                            stack.shrink(1);
                        }
                        if (stack.isEmpty()) {
                            player.setItemInHand(hand, filled);
                        } else if (!player.getInventory().add(filled)) {
                            Containers.dropItemStack(serverLevel, player.getX(), player.getY() + 0.5, player.getZ(), filled);
                        }
                        serverLevel.playSound(null, pos, SoundEvents.BUCKET_FILL_FISH, SoundSource.BLOCKS, 0.9F, 1.0F);
                    }
                    return InteractionResult.SUCCESS;
                }
            } else {
                return InteractionResult.SUCCESS;
            }
        }

        // 2. Add live fish from Live Fish Bucket, Woven Keepnet, or cataloged fish item
        long day = level.getGameTime() / 24000L;
        String heldId = FishingItemHelper.itemId(stack);
        Optional<FishRecord> incoming = FishingItemHelper.extractFishRecord(stack, day, player.getName().getString());
        if (incoming.isPresent()) {
            if (level instanceof ServerLevel serverLevel) {
                AquariumTankBlockEntity controller = cell.resolveController(serverLevel);
                if (controller.tryAddFish(serverLevel, incoming.get())) {
                    if (!player.getAbilities().instabuild) {
                        if (FishingItemHelper.LIVE_FISH_BUCKET_ID.equals(heldId)) {
                            player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                        } else if (FishingItemHelper.WOVEN_KEEPNET_ID.equals(heldId)) {
                            FishingItemHelper.popFromKeepnet(stack);
                        } else {
                            stack.shrink(1);
                        }
                    }
                    serverLevel.playSound(null, pos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.BLOCKS, 0.9F, 1.05F);
                    return InteractionResult.SUCCESS;
                }
            } else {
                return InteractionResult.SUCCESS;
            }
        }

        // 3. Apply decorative substrate to this tank cell
        if (AquariumTankBlockEntity.isDecorSubstrate(heldId)) {
            if (level instanceof ServerLevel serverLevel) {
                cell.setSubstrateItemId(heldId);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                serverLevel.playSound(null, pos, SoundEvents.SAND.placeSound().orElseThrow(), SoundSource.BLOCKS, 0.7F, 1.1F);
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel
            && level.getBlockEntity(pos) instanceof AquariumTankBlockEntity cell
            && player instanceof ServerPlayer serverPlayer) {
            AquariumTankBlockEntity controller = cell.resolveController(serverLevel);
            List<FishRecord> fish = controller.getHousedFish();
            int cap = controller.getBounds().maxFishCapacity();
            MutableComponent msg = Component.literal("Aquarium (" + fish.size() + "/" + cap + "): ")
                .withStyle(ChatFormatting.AQUA);
            if (fish.isEmpty()) {
                msg.append(Component.literal("Empty").withStyle(ChatFormatting.GRAY));
            } else {
                int shown = Math.min(4, fish.size());
                for (int i = 0; i < shown; i++) {
                    FishRecord rec = fish.get(i);
                    if (i > 0) {
                        msg.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
                    }
                    msg.append(AnglerJournalService.speciesDisplayName(rec.speciesId()).copy().withStyle(ChatFormatting.WHITE));
                    msg.append(Component.literal(" " + rec.lengthCm() + "cm").withStyle(ChatFormatting.GRAY));
                    if (rec.variant().isRare()) {
                        msg.append(Component.literal(" ★").withStyle(ChatFormatting.GOLD));
                    }
                }
                if (fish.size() > shown) {
                    msg.append(Component.literal(" +" + (fish.size() - shown)).withStyle(ChatFormatting.GRAY));
                }
            }
            serverPlayer.sendOverlayMessage(msg);
        }
        return InteractionResult.SUCCESS;
    }
}

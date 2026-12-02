package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.FishPondCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Heart block of a player-built Ecology Pond: supports tactile fish stocking, bucket scooping,
 * direct feeding, morning gift sparkles, and full telemetry/harvest menu access.
 */
public final class PondCoreBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final IntegerProperty ECOLOGY_LEVEL = IntegerProperty.create("ecology_level", 0, 3);
    public static final BooleanProperty HAS_GIFT = BooleanProperty.create("has_gift");

    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0);

    public PondCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(
            defaultBlockState()
                .setValue(WATERLOGGED, false)
                .setValue(ECOLOGY_LEVEL, 0)
                .setValue(HAS_GIFT, false)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED, ECOLOGY_LEVEL, HAS_GIFT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
            .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER)
            .setValue(ECOLOGY_LEVEL, 0)
            .setValue(HAS_GIFT, false);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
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
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PondCoreBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, AquacultureRegistries.POND_CORE, PondCoreBlockEntity::serverTick);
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
        if (!(level.getBlockEntity(pos) instanceof PondCoreBlockEntity pond)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        // 1. Scoop a live fish out with an empty bucket
        if (stack.is(Items.BUCKET)) {
            if (level instanceof ServerLevel serverLevel) {
                Optional<FishRecord> scooped = pond.scoopOneFish(serverLevel);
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

        // 2. Stock fish from Live Fish Bucket, Woven Keepnet, or cataloged fish item
        long day = level.getGameTime() / 24000L;
        String heldId = FishingItemHelper.itemId(stack);
        Optional<FishRecord> incoming = FishingItemHelper.extractFishRecord(stack, day, player.getName().getString());
        if (incoming.isPresent()) {
            if (level instanceof ServerLevel serverLevel) {
                if (pond.tryStockFish(serverLevel, incoming.get(), player.getUUID())) {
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
                    serverLevel.sendParticles(
                        ParticleTypes.SPLASH,
                        pos.getX() + 0.5,
                        pos.getY() + 0.95,
                        pos.getZ() + 0.5,
                        10,
                        0.3,
                        0.15,
                        0.3,
                        0.06
                    );
                    return InteractionResult.SUCCESS;
                }
            } else {
                return InteractionResult.SUCCESS;
            }
        }

        // 3. Deposit fish feed directly
        if (FishPondCalculator.FeedTier.fromItemId(heldId) != FishPondCalculator.FeedTier.NONE) {
            if (level instanceof ServerLevel serverLevel) {
                if (pond.tryDepositFeed(stack, !player.getAbilities().instabuild)) {
                    serverLevel.playSound(null, pos, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.55F, 1.2F);
                    serverLevel.sendParticles(
                        ParticleTypes.HAPPY_VILLAGER,
                        pos.getX() + 0.5,
                        pos.getY() + 1.0,
                        pos.getZ() + 0.5,
                        5,
                        0.25,
                        0.1,
                        0.25,
                        0.02
                    );
                    return InteractionResult.SUCCESS;
                }
            } else {
                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof PondCoreBlockEntity pond) {
            if (!level.isClientSide()) {
                player.openMenu(pond);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(HAS_GIFT) && random.nextFloat() < 0.35F) {
            level.addParticle(
                ParticleTypes.END_ROD,
                pos.getX() + 0.25 + random.nextDouble() * 0.5,
                pos.getY() + 0.95,
                pos.getZ() + 0.25 + random.nextDouble() * 0.5,
                0.0,
                0.04,
                0.0
            );
        }
        if (state.getValue(WATERLOGGED) && random.nextFloat() < 0.2F) {
            level.addParticle(
                ParticleTypes.BUBBLE,
                pos.getX() + 0.2 + random.nextDouble() * 0.6,
                pos.getY() + 0.8,
                pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                0.0,
                0.03,
                0.0
            );
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof PondCoreBlockEntity pond) {
            int filled = 0;
            for (int i = PondCoreBlockEntity.OUTPUT_START; i < PondCoreBlockEntity.INVENTORY_SIZE; i++) {
                if (!pond.getItem(i).isEmpty()) {
                    filled++;
                }
            }
            return Math.min(15, filled * 2 + (state.getValue(HAS_GIFT) ? 3 : 0));
        }
        return 0;
    }
}

package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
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
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Wall-mounted or desk-stand Fish Trophy Plaque with zero-GUI mounting, engraved inscription
 * reading, automatic gilded frame for Trophy/Rare specimens, and grade-based comparator output.
 */
public final class FishTrophyPlaqueBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WALL = BooleanProperty.create("wall");
    public static final BooleanProperty GILDED = BooleanProperty.create("gilded");

    private static final VoxelShape FLOOR_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);
    private static final VoxelShape NORTH_WALL = Block.box(1.0, 3.0, 13.0, 15.0, 13.0, 16.0);
    private static final VoxelShape SOUTH_WALL = Block.box(1.0, 3.0, 0.0, 15.0, 13.0, 3.0);
    private static final VoxelShape EAST_WALL = Block.box(0.0, 3.0, 1.0, 3.0, 13.0, 15.0);
    private static final VoxelShape WEST_WALL = Block.box(13.0, 3.0, 1.0, 16.0, 13.0, 15.0);

    public FishTrophyPlaqueBlock(Properties properties) {
        super(properties);
        registerDefaultState(
            defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(WALL, false)
                .setValue(GILDED, false)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WALL, GILDED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(WALL)) {
            return FLOOR_SHAPE;
        }
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH_WALL;
            case EAST -> EAST_WALL;
            case WEST -> WEST_WALL;
            default -> NORTH_WALL;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clickedFace = context.getClickedFace();
        boolean wall = clickedFace.getAxis().isHorizontal();
        Direction facing = wall ? clickedFace : context.getHorizontalDirection().getOpposite();
        return defaultBlockState()
            .setValue(FACING, facing)
            .setValue(WALL, wall)
            .setValue(GILDED, false);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FishTrophyPlaqueBlockEntity(pos, state);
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
        if (!(level.getBlockEntity(pos) instanceof FishTrophyPlaqueBlockEntity plaque) || plaque.hasFish()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        long day = level.getGameTime() / 24000L;
        String heldId = FishingItemHelper.itemId(stack);
        Optional<FishRecord> incoming = FishingItemHelper.extractFishRecord(stack, day, player.getName().getString());
        if (incoming.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel serverLevel) {
            FishRecord rec = incoming.get();
            plaque.mountFish(rec);
            boolean gilded = rec.grade() == FishGrade.TROPHY || rec.variant().isRare();
            if (state.getValue(GILDED) != gilded) {
                serverLevel.setBlock(pos, state.setValue(GILDED, gilded), Block.UPDATE_ALL);
            }
            if (!player.getAbilities().instabuild) {
                if (FishingItemHelper.LIVE_FISH_BUCKET_ID.equals(heldId)) {
                    player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                } else if (FishingItemHelper.WOVEN_KEEPNET_ID.equals(heldId)) {
                    FishingItemHelper.popFromKeepnet(stack);
                } else {
                    stack.shrink(1);
                }
            }
            serverLevel.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.9F, gilded ? 1.25F : 1.0F);
            if (player instanceof ServerPlayer sp) {
                FishingEvents.TROPHY_MOUNTED.invoker().onTrophyMounted(serverLevel, pos, sp, rec);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FishTrophyPlaqueBlockEntity plaque) || !plaque.hasFish()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            FishRecord rec = plaque.getMountedFish();
            if (player.isShiftKeyDown()) {
                ItemStack retrieved = plaque.takeMountedFish();
                if (!retrieved.isEmpty() && !player.getInventory().add(retrieved)) {
                    Containers.dropItemStack(serverLevel, player.getX(), player.getY() + 0.5, player.getZ(), retrieved);
                }
                if (state.getValue(GILDED)) {
                    serverLevel.setBlock(pos, state.setValue(GILDED, false), Block.UPDATE_ALL);
                }
                serverLevel.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.9F, 1.0F);
            } else if (rec != null && player instanceof ServerPlayer sp) {
                MutableComponent text = Component.literal("★ ").withStyle(ChatFormatting.GOLD)
                    .append(AnglerJournalService.speciesDisplayName(rec.speciesId()).copy().withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" · " + rec.lengthCm() + " cm · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable(rec.grade().translationKey()).withStyle(ChatFormatting.AQUA));
                if (rec.variant().isRare()) {
                    text.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable(rec.variant().translationKey()).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                text.append(Component.literal(" ★").withStyle(ChatFormatting.GOLD));
                sp.sendOverlayMessage(text);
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
        if (level.getBlockEntity(pos) instanceof FishTrophyPlaqueBlockEntity plaque && plaque.hasFish()) {
            return plaque.getMountedFish().grade().comparatorSignal();
        }
        return 0;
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

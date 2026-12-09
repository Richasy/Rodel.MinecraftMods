package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.recipe.FoodSeasoningRecipe;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Universal data-driven 3D table plating block supporting bowls, plates, handheld dishes, bottles,
 * and cups through one unified block class + replaceable per-form vessel models.
 *
 * <ul>
 *   <li>Empty-hand right-click: pick up one plated portion back into inventory.</li>
 *   <li>Sneak + empty-hand right-click: enjoy the plated food or drink directly off the table.</li>
 *   <li>Sneak + matching food right-click: stack up to {@link PlatingForm#maxDisplayCount()} portions.</li>
 * </ul>
 */
public final class PlatedDishBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<PlatingForm> FORM = EnumProperty.create(
        "form",
        PlatingForm.class,
        PlatingForm.BOWL,
        PlatingForm.PLATE,
        PlatingForm.HANDHELD,
        PlatingForm.BOTTLE,
        PlatingForm.CUP
    );
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape BOWL_SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 5.0, 13.0);
    private static final VoxelShape PLATE_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 3.0, 14.0);
    private static final VoxelShape HANDHELD_SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 4.0, 13.0);
    private static final VoxelShape BOTTLE_SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 10.0, 12.0);
    private static final VoxelShape CUP_SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 7.0, 12.0);

    public PlatedDishBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
            .setValue(FACING, Direction.NORTH)
            .setValue(FORM, PlatingForm.PLATE)
            .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORM, WATERLOGGED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FORM)) {
            case BOWL -> BOWL_SHAPE;
            case HANDHELD -> HANDHELD_SHAPE;
            case BOTTLE -> BOTTLE_SHAPE;
            case CUP -> CUP_SHAPE;
            default -> PLATE_SHAPE;
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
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
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
            ? Blocks.AIR.defaultBlockState()
            : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlatedDishBlockEntity(pos, state);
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
        if (!(level.getBlockEntity(pos) instanceof PlatedDishBlockEntity dish)) {
            return InteractionResult.PASS;
        }
        TabletopSeasoning seasoning = FoodSeasoningRecipe.resolveSeasoning(stack);
        if (seasoning != null && dish.tryApplySeasoning(seasoning)) {
            if (!level.isClientSide()) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    ItemDelivery.giveOrDrop(player, new ItemStack(Items.GLASS_BOTTLE));
                }
                level.playSound(null, pos, SoundEvents.HONEY_DRINK.value(), SoundSource.BLOCKS, 0.75F, 1.25F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                        new DustParticleOptions(seasoning.accentRgb(), 0.85F),
                        pos.getX() + 0.5,
                        pos.getY() + 0.25,
                        pos.getZ() + 0.5,
                        10,
                        0.18,
                        0.08,
                        0.18,
                        0.02
                    );
                }
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendOverlayMessage(Component.translatable(
                        "hearthharvest.seasoning.applied",
                        Component.translatable(seasoning.translationKey())
                    ).withStyle(ChatFormatting.GOLD));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && !stack.isEmpty() && dish.tryAddMatchingPortion(stack, !player.getAbilities().instabuild)) {
            if (!level.isClientSide()) {
                level.playSound(null, pos, SoundEvents.WOOD.placeSound().orElseThrow(), SoundSource.BLOCKS, 0.75F, 1.1F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < 0.14F && level.getBlockEntity(pos) instanceof PlatedDishBlockEntity dish && !dish.isEmpty()) {
            TabletopSeasoning seasoning = CulinaryConsumptionService.readSeasoning(dish.getStoredFood());
            if (seasoning != null) {
                double x = pos.getX() + 0.35 + random.nextDouble() * 0.30;
                double y = pos.getY() + 0.22;
                double z = pos.getZ() + 0.35 + random.nextDouble() * 0.30;
                level.addParticle(new DustParticleOptions(seasoning.accentRgb(), 0.55F), x, y, z, 0.0, 0.015, 0.0);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PlatedDishBlockEntity dish) || dish.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown() && HearthConfigLoader.current().culinary().enableDirectEatFromTable()) {
            return tryEatDirectly(level, pos, state, dish, player);
        }
        // Plain empty-hand right-click safely retrieves one plated portion
        if (!level.isClientSide()) {
            ItemStack taken = dish.takeOnePortion();
            if (!taken.isEmpty() && !player.getAbilities().instabuild) {
                ItemDelivery.giveOrDrop(player, taken);
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.65F, 1.1F);
            if (dish.isEmpty()) {
                removeOrKeepWater(level, pos, state);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Consumes one plated portion directly from the table, running all food/consumable/journal effects. */
    public static InteractionResult tryEatDirectly(
        Level level,
        BlockPos pos,
        BlockState state,
        PlatedDishBlockEntity dish,
        Player player
    ) {
        ItemStack food = dish.getStoredFood();
        if (food.isEmpty()) {
            return InteractionResult.PASS;
        }
        Consumable consumable = food.get(DataComponents.CONSUMABLE);
        FoodProperties foodProps = food.get(DataComponents.FOOD);
        if (consumable == null && foodProps == null) {
            return InteractionResult.PASS;
        }
        boolean canConsume = consumable != null
            ? consumable.canConsume(player, food)
            : (foodProps.canAlwaysEat() || player.canEat(false) || TasteJournalService.canTasteUntastedWhileFull(player, food));
        if (!canConsume) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack single = dish.takeOnePortion();
            if (single.isEmpty()) {
                return InteractionResult.PASS;
            }
            if (foodProps != null) {
                player.getFoodData().eat(foodProps);
            }
            if (consumable != null) {
                for (var effect : consumable.onConsumeEffects()) {
                    effect.apply(level, single, player);
                }
            }
            CulinaryConsumptionService.handleFoodConsumed(level, player, single, true);
            if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
                TableBanquetService.triggerBanquetOnTableEat(serverLevel, pos, serverPlayer, single);
            }

            if (!player.getAbilities().instabuild) {
                ServingContainerRegistry.emptyContainerFor(single).ifPresent(empty -> ItemDelivery.giveOrDrop(player, empty));
            }

            boolean drink = consumable != null && consumable.animation() == ItemUseAnimation.DRINK;
            level.playSound(
                null,
                pos,
                drink ? SoundEvents.GENERIC_DRINK.value() : SoundEvents.GENERIC_EAT.value(),
                SoundSource.PLAYERS,
                0.85F,
                0.95F + level.getRandom().nextFloat() * 0.1F
            );
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(single)),
                    pos.getX() + 0.5,
                    pos.getY() + 0.25,
                    pos.getZ() + 0.5,
                    8,
                    0.15,
                    0.12,
                    0.15,
                    0.06
                );
            }
            if (dish.isEmpty()) {
                removeOrKeepWater(level, pos, state);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void removeOrKeepWater(Level level, BlockPos pos, BlockState state) {
        BlockState replacement = state.getValue(WATERLOGGED)
            ? Blocks.WATER.defaultBlockState()
            : Blocks.AIR.defaultBlockState();
        level.setBlock(pos, replacement, Block.UPDATE_ALL);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof PlatedDishBlockEntity dish) {
            return Math.min(15, dish.getPortionCount() * 5);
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

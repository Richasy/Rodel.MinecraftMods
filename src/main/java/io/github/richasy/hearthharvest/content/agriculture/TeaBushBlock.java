package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.core.TeaBushCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Five-stage perennial Tea Bush evolving from young shoots (0..1) into Green (2) -> Yellow (3) ->
 * Black (4) tea leaves. Right-clicking (or shearing for a bonus leaf) harvests the matching leaf
 * variety and prunes the bush back to stage 1.
 */
public final class TeaBushBlock extends VegetationBlock implements BonemealableBlock {
    public static final int MAX_AGE = TeaBushCalculator.MAX_BUSH_AGE;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);

    private static final VoxelShape[] SHAPES = new VoxelShape[] {
        Block.box(4.0, 0.0, 4.0, 12.0, 6.0, 12.0),
        Block.box(3.0, 0.0, 3.0, 13.0, 10.0, 13.0),
        Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0),
        Block.box(1.5, 0.0, 1.5, 14.5, 14.5, 14.5),
        Block.box(1.0, 0.0, 1.0, 15.0, 15.5, 15.0)
    };

    public TeaBushBlock(Properties properties) {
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
        return floor.is(BlockTags.DIRT)
            || floor.is(Blocks.FARMLAND)
            || floor.is(HearthBlocks.RICH_SOIL)
            || floor.is(HearthBlocks.RICH_SOIL_FARMLAND)
            || floor.is(HearthBlocks.PLANTER_BOX);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(HearthItems.TEA_SEEDS);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < MAX_AGE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE && level.getRawBrightness(pos, 0) >= 9 && random.nextInt(5) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        }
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
        if (tryHarvest(level, pos, state, stack.is(Items.SHEARS))) {
            if (!level.isClientSide() && stack.is(Items.SHEARS)) {
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (tryHarvest(level, pos, state, false)) {
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    /** Harvests tea leaves matching the current maturity stage; returns false if still young (stage 0..1). */
    public boolean tryHarvest(Level level, BlockPos pos, BlockState state, boolean sheared) {
        int age = state.getValue(AGE);
        TeaBushCalculator.TeaHarvestKind kind = TeaBushCalculator.harvestForAge(age);
        if (kind == TeaBushCalculator.TeaHarvestKind.NONE) {
            return false;
        }
        if (!level.isClientSide()) {
            Item leaf = switch (kind) {
                case GREEN -> HearthItems.GREEN_TEA_LEAVES;
                case YELLOW -> HearthItems.YELLOW_TEA_LEAVES;
                case BLACK -> HearthItems.BLACK_TEA_LEAVES;
                default -> HearthItems.GREEN_TEA_LEAVES;
            };
            int count = (sheared ? 2 : 1) + level.getRandom().nextInt(2);
            Block.popResource(level, pos, new ItemStack(leaf, count));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.85F, 1.05F + level.getRandom().nextFloat() * 0.2F);
            level.setBlock(pos, state.setValue(AGE, TeaBushCalculator.ageAfterHarvest(age)), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return state.getValue(AGE) < MAX_AGE;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        }
    }
}

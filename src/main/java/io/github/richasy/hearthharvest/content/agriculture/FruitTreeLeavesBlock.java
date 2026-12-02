package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.core.FruitTreeCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Supplier;

/**
 * Orchard tree canopy leaves cycling through green foliage (0) -> flowering blossoms (1) ->
 * ripe fruit (2). Right-click picks fruit cleanly; shears apply bonus yield and Fortune scaling.
 */
public final class FruitTreeLeavesBlock extends LeavesBlock implements BonemealableBlock {
    public static final IntegerProperty STAGE = IntegerProperty.create(
        "stage",
        FruitTreeCalculator.STAGE_LEAF,
        FruitTreeCalculator.STAGE_FRUITING
    );

    private final Supplier<Item> fruitSupplier;

    public FruitTreeLeavesBlock(Supplier<Item> fruitSupplier, Properties properties) {
        super(AmbientLeavesBlockSoundPlayer.noAmbientSound(), properties);
        this.fruitSupplier = fruitSupplier;
        registerDefaultState(defaultBlockState().setValue(STAGE, FruitTreeCalculator.STAGE_LEAF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STAGE);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return super.isRandomlyTicking(state) || state.getValue(STAGE) < FruitTreeCalculator.STAGE_FRUITING;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (decaying(state)) {
            super.randomTick(state, level, pos, random);
            return;
        }
        int stage = state.getValue(STAGE);
        if (stage < FruitTreeCalculator.STAGE_FRUITING && level.getRawBrightness(pos.above(), 0) >= 9 && random.nextInt(7) == 0) {
            level.setBlock(pos, state.setValue(STAGE, FruitTreeCalculator.nextStage(stage)), Block.UPDATE_CLIENTS);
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
        if (stack.is(Items.BONE_MEAL) && state.getValue(STAGE) < FruitTreeCalculator.STAGE_FRUITING) {
            return InteractionResult.PASS;
        }
        if (tryHarvest(level, pos, state, stack)) {
            if (!level.isClientSide() && stack.is(Items.SHEARS) && !player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (tryHarvest(level, pos, state, ItemStack.EMPTY)) {
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    public boolean tryHarvest(Level level, BlockPos pos, BlockState state, ItemStack tool) {
        if (!FruitTreeCalculator.canHarvest(state.getValue(STAGE))) {
            return false;
        }
        if (level instanceof ServerLevel serverLevel) {
            boolean sheared = tool.is(Items.SHEARS);
            int fortune = sheared ? fortuneLevel(serverLevel, tool) : 0;
            RandomSource random = serverLevel.getRandom();
            int count = FruitTreeCalculator.harvestDropCount(sheared, fortune, random.nextInt(2), random.nextFloat());
            Block.popResource(serverLevel, pos, new ItemStack(fruitSupplier.get(), count));
            serverLevel.playSound(
                null,
                pos,
                sheared ? SoundEvents.SHEEP_SHEAR : SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES,
                SoundSource.BLOCKS,
                0.9F,
                1.05F + random.nextFloat() * 0.2F
            );
            serverLevel.setBlock(pos, state.setValue(STAGE, FruitTreeCalculator.stageAfterHarvest()), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static int fortuneLevel(ServerLevel level, ItemStack tool) {
        var lookup = level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookup.isEmpty()) {
            return 0;
        }
        Holder<Enchantment> fortune = lookup.get().get(Enchantments.FORTUNE).orElse(null);
        return fortune == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(fortune, tool);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return state.getValue(STAGE) < FruitTreeCalculator.STAGE_FRUITING;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        int stage = state.getValue(STAGE);
        if (stage < FruitTreeCalculator.STAGE_FRUITING) {
            level.setBlock(pos, state.setValue(STAGE, FruitTreeCalculator.nextStage(stage)), Block.UPDATE_CLIENTS);
        }
    }
}

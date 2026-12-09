package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.tool.HarvestScytheItem;
import io.github.richasy.hearthharvest.core.HarvestCalculator;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Universal right-click harvest-and-replant handler for vanilla and Hearth &amp; Harvest crops,
 * plus 3x3 sweep entry point invoked by {@link HarvestScytheItem}.
 */
public final class RightClickHarvestHandler {
    private RightClickHarvestHandler() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (player.isSpectator() || player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            if (!HearthConfigLoader.current().farming().enableRightClickHarvest()) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof HarvestScytheItem || held.is(Items.BONE_MEAL)) {
                return InteractionResult.PASS;
            }
            BlockPos pos = hitResult.getBlockPos();
            if (!isDirectlyRightClickHarvestable(level.getBlockState(pos))) {
                return InteractionResult.PASS;
            }
            int harvested = harvestSingle(level, pos, player, held);
            return harvested > 0 ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
    }

    /** Harvests mature crops/bushes/trellises/fruit leaves within a {@code (2r+1)x(2r+1)} horizontal area. */
    public static int harvestArea(
        Level level,
        BlockPos center,
        @Nullable Player player,
        InteractionHand hand,
        ItemStack tool,
        int radius
    ) {
        int count = 0;
        for (HarvestCalculator.GridOffset offset : HarvestCalculator.squareOffsets(radius)) {
            BlockPos target = center.offset(offset.dx(), 0, offset.dz());
            int harvested = harvestSingle(level, target, player, tool);
            if (harvested == 0) {
                harvested = harvestSingle(level, target.above(), player, tool);
            }
            count += harvested;
        }
        return count;
    }

    /** Attempts to harvest and replant/regrow a single mature crop or perennial plant at {@code pos}. */
    public static int harvestSingle(Level level, BlockPos pos, @Nullable Player player, ItemStack tool) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        if (block instanceof CornCropBlock corn) {
            return corn.tryHarvest(level, pos, state, player, tool) ? 1 : 0;
        }
        if (block instanceof TomatoVineBlock tomato) {
            return tomato.tryHarvest(level, pos, state) ? 1 : 0;
        }
        if (block instanceof TeaBushBlock tea) {
            return tea.tryHarvest(level, pos, state, tool.is(Items.SHEARS)) ? 1 : 0;
        }
        if (block instanceof PerennialBushCropBlock bush) {
            return bush.tryHarvest(level, pos, state, tool.is(Items.SHEARS)) ? 1 : 0;
        }
        if (block instanceof GrapeCropBlock grape) {
            return grape.tryHarvest(level, pos, state) ? 1 : 0;
        }
        if (block instanceof WoodenTrellisBlock trellis) {
            return trellis.tryHarvest(level, pos, state) ? 1 : 0;
        }
        if (block instanceof FruitTreeLeavesBlock fruitLeaves) {
            return fruitLeaves.tryHarvest(level, pos, state, tool) ? 1 : 0;
        }

        if (block instanceof CropBlock crop && crop.isMaxAge(state)) {
            if (level instanceof ServerLevel serverLevel) {
                harvestAndReplantBlock(serverLevel, pos, state, crop.getStateForAge(0), seedForCrop(crop, state, level, pos), player, tool);
            }
            return 1;
        }

        if (block instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE) {
            if (level instanceof ServerLevel serverLevel) {
                harvestAndReplantBlock(serverLevel, pos, state, state.setValue(NetherWartBlock.AGE, 0), Items.NETHER_WART, player, tool);
            }
            return 1;
        }

        return 0;
    }

    private static boolean isDirectlyRightClickHarvestable(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CornCropBlock corn) {
            return true;
        }
        if (block instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (block instanceof NetherWartBlock) {
            return state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        }
        return false;
    }

    private static void harvestAndReplantBlock(
        ServerLevel level,
        BlockPos pos,
        BlockState matureState,
        BlockState replantedState,
        @Nullable Item seedItem,
        @Nullable Player player,
        ItemStack tool
    ) {
        List<ItemStack> drops = Block.getDrops(matureState, level, pos, null, player, tool);
        boolean consumedSeed = false;
        for (ItemStack drop : drops) {
            if (!consumedSeed && seedItem != null && drop.is(seedItem) && drop.getCount() > 0) {
                drop.shrink(1);
                consumedSeed = true;
            }
            if (!drop.isEmpty()) {
                Block.popResource(level, pos, drop);
            }
        }
        level.setBlock(pos, replantedState, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CROP.breakSound().orElseThrow(), SoundSource.BLOCKS, 0.85F, 1.0F + level.getRandom().nextFloat() * 0.15F);
    }

    private static @Nullable Item seedForCrop(CropBlock crop, BlockState state, Level level, BlockPos pos) {
        if (crop == HearthBlocks.RICE_CROP_PANICLES) {
            return HearthItems.RICE;
        }
        ItemStack clone = state.getCloneItemStack(level, pos, false);
        return clone.isEmpty() ? null : clone.getItem();
    }
}

package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.soil.SoilGrowthHook;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Nutrient-dense soil that tills into trample-proof farmland, sprouts mushroom colonies, and boosts plant growth. */
public final class RichSoilBlock extends Block {
    public RichSoilBlock(Properties properties) {
        super(properties);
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
        if (stack.is(ItemTags.HOES) && level.getBlockState(pos.above()).isAir()) {
            if (!level.isClientSide()) {
                level.playSound(null, pos, SoundEvents.HOE_TILL.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
                level.setBlock(pos, HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (aboveState.is(HearthTags.Blocks.UNAFFECTED_BY_RICH_SOIL)) {
            return;
        }
        if (aboveState.is(Blocks.BROWN_MUSHROOM)) {
            level.setBlockAndUpdate(abovePos, HearthBlocks.BROWN_MUSHROOM_COLONY.defaultBlockState());
            return;
        }
        if (aboveState.is(Blocks.RED_MUSHROOM)) {
            level.setBlockAndUpdate(abovePos, HearthBlocks.RED_MUSHROOM_COLONY.defaultBlockState());
            return;
        }
        if (aboveState.getBlock() instanceof BonemealableBlock growable) {
            float chance = SoilGrowthHook.effectiveChance(level, abovePos, aboveState, HearthConfigLoader.current().farming().richSoilBonusGrowthChance());
            if (chance > 0.0F && random.nextFloat() <= chance && growable.isValidBonemealTarget(level, abovePos, aboveState, BonemealSource.INTERACTION)) {
                growable.performBonemeal(level, random, abovePos, aboveState, BonemealSource.INTERACTION);
                level.levelEvent(1505, abovePos, 0);
            }
        }
    }
}

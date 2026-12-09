package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.agriculture.RightClickHarvestHandler;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.core.HarvestCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Dedicated farming scythe performing 3x3 right-click crop harvest with automatic replanting
 * and 3x3 left-click grass mowing with boosted straw yield.
 */
public final class HarvestScytheItem extends Item {
    public static final int HARVEST_RADIUS = 1;

    public HarvestScytheItem(ToolMaterial material, float attackDamage, float attackSpeed, Properties properties) {
        super(material.applyToolProperties(properties, HearthTags.Blocks.MINEABLE_WITH_SCYTHE, attackDamage, attackSpeed, 0.0F));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            return super.useOn(context);
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        InteractionHand hand = context.getHand();
        ItemStack stack = context.getItemInHand();
        int harvested = RightClickHarvestHandler.harvestArea(level, pos, player, hand, stack, HARVEST_RADIUS);
        if (harvested > 0) {
            if (!level.isClientSide() && player != null && !player.getAbilities().instabuild) {
                int cost = HarvestCalculator.scytheDurabilityCost(harvested);
                if (cost > 0) {
                    stack.hurtAndBreak(cost, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        boolean result = super.mineBlock(stack, level, state, pos, entity);
        if (!(level instanceof ServerLevel serverLevel) || !isMowableFoliage(state) || !(entity instanceof Player player)) {
            return result;
        }
        int fortune = fortuneLevel(serverLevel, stack);
        int bonusStraw = HarvestCalculator.scytheStrawBonusCount(fortune, serverLevel.getRandom().nextFloat());
        if (bonusStraw > 0) {
            Block.popResource(serverLevel, pos, new ItemStack(HearthItems.STRAW, bonusStraw));
        }
        if (player.isShiftKeyDown()) {
            return result;
        }
        int extraMowed = 0;
        for (HarvestCalculator.GridOffset offset : HarvestCalculator.squareOffsets(HARVEST_RADIUS)) {
            if (offset.dx() == 0 && offset.dz() == 0) {
                continue;
            }
            BlockPos neighborPos = pos.offset(offset.dx(), 0, offset.dz());
            BlockState neighborState = serverLevel.getBlockState(neighborPos);
            if (!isMowableFoliage(neighborState)) {
                continue;
            }
            if (serverLevel.destroyBlock(neighborPos, !player.getAbilities().instabuild, player)) {
                extraMowed++;
                int extra = HarvestCalculator.scytheStrawBonusCount(fortune, serverLevel.getRandom().nextFloat());
                if (extra > 0 && !player.getAbilities().instabuild) {
                    Block.popResource(serverLevel, neighborPos, new ItemStack(HearthItems.STRAW, extra));
                }
            }
        }
        if (extraMowed > 0 && !player.getAbilities().instabuild) {
            int cost = HarvestCalculator.scytheDurabilityCost(extraMowed);
            if (cost > 0) {
                stack.hurtAndBreak(cost, player, EquipmentSlot.MAINHAND);
            }
        }
        return result;
    }

    private static boolean isMowableFoliage(BlockState state) {
        return state.is(Blocks.SHORT_GRASS)
            || state.is(Blocks.TALL_GRASS)
            || state.is(Blocks.FERN)
            || state.is(Blocks.LARGE_FERN)
            || state.is(Blocks.BUSH);
    }

    private static int fortuneLevel(ServerLevel level, ItemStack stack) {
        var lookup = level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookup.isEmpty()) {
            return 0;
        }
        Holder<Enchantment> fortune = lookup.get().get(Enchantments.FORTUNE).orElse(null);
        return fortune == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(fortune, stack);
    }
}

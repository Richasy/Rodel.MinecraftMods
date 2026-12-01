package io.github.richasy.hearthharvest.content.workstation;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Cooking Pot block item displaying a fullness bar when carrying a preserved cooked meal. */
public final class CookingPotItem extends BlockItem {
    private static final int BAR_COLOR = 0x6666FF;

    public CookingPotItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !CookingPotBlockEntity.getMealFromItem(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        ItemStack meal = CookingPotBlockEntity.getMealFromItem(stack);
        return Math.min(1 + 12 * meal.getCount() / Math.max(1, meal.getMaxStackSize()), 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }
}

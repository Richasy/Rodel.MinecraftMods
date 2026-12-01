package io.github.richasy.hearthharvest.content.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** Input pair holding the item placed on the Cutting Board and the tool used to carve it. */
public record CuttingBoardRecipeInput(ItemStack boardItem, ItemStack tool) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        return switch (index) {
            case 0 -> boardItem;
            case 1 -> tool;
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    public int size() {
        return 2;
    }

    @Override
    public boolean isEmpty() {
        return boardItem.isEmpty();
    }
}

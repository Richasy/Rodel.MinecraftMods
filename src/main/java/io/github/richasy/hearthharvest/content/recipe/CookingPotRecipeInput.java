package io.github.richasy.hearthharvest.content.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

/** Six-slot shapeless ingredient snapshot for Cooking Pot recipe lookup. */
public record CookingPotRecipeInput(List<ItemStack> ingredients, ItemStack container) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        return index >= 0 && index < ingredients.size() ? ingredients.get(index) : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return ingredients.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : ingredients) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }
}

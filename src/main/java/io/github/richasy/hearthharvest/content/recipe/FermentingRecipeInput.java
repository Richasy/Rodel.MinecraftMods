package io.github.richasy.hearthharvest.content.recipe;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

/** Recipe input wrapping the 4 Keg ingredient slots, optional base fluid item, and active thermal tier. */
public record FermentingRecipeInput(
    List<ItemStack> ingredients,
    ItemStack fluidBase,
    ThermalTier thermalTier
) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        if (index >= 0 && index < ingredients.size()) {
            return ingredients.get(index);
        }
        if (index == ingredients.size()) {
            return fluidBase;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return ingredients.size() + 1;
    }

    @Override
    public boolean isEmpty() {
        if (!fluidBase.isEmpty()) {
            return false;
        }
        for (ItemStack stack : ingredients) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }
}

package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.MapCodec;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Special crafting recipe allowing a filled Cooking Pot item and a matching serving container
 * (such as a Bowl or Glass Bottle) to be combined in any crafting grid to scoop out one serving.
 */
public final class FoodServingRecipe extends CustomRecipe {
    public static final FoodServingRecipe INSTANCE = new FoodServingRecipe();
    public static final MapCodec<FoodServingRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, FoodServingRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private FoodServingRecipe() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack potStack = ItemStack.EMPTY;
        ItemStack containerStack = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.isEmpty()) {
                continue;
            }
            if (slot.is(HearthItems.COOKING_POT)) {
                if (!potStack.isEmpty()) {
                    return false;
                }
                potStack = slot;
            } else {
                if (!containerStack.isEmpty()) {
                    return false;
                }
                containerStack = slot;
            }
        }
        if (potStack.isEmpty() || containerStack.isEmpty()) {
            return false;
        }
        ItemStack meal = CookingPotBlockEntity.getMealFromItem(potStack);
        ItemStack expected = CookingPotBlockEntity.getContainerFromItem(potStack);
        return !meal.isEmpty() && !expected.isEmpty() && ServingContainerRegistry.matchesRequired(containerStack, expected);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack potStack = ItemStack.EMPTY;
        ItemStack containerStack = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.is(HearthItems.COOKING_POT)) {
                potStack = slot;
            } else if (!slot.isEmpty()) {
                containerStack = slot;
            }
        }
        if (potStack.isEmpty() || containerStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack meal = CookingPotBlockEntity.getMealFromItem(potStack);
        ItemStack expected = CookingPotBlockEntity.getContainerFromItem(potStack);
        return ServingContainerRegistry.resolveServedOutput(meal, containerStack, expected);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.is(HearthItems.COOKING_POT)) {
                remainders.set(i, CookingPotBlockEntity.decrementMealInItem(slot));
            }
        }
        return remainders;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return HearthRecipes.FOOD_SERVING_SERIALIZER;
    }
}

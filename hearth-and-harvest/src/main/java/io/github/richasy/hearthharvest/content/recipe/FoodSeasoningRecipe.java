package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.MapCodec;
import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Custom shapeless crafting recipe combining any edible dish (non-beverage, not yet seasoned)
 * with one of the 4 tabletop seasonings to attach {@link HearthComponents#SEASONING} while
 * returning the empty glass bottle cleanly.
 */
public final class FoodSeasoningRecipe extends CustomRecipe {
    public static final FoodSeasoningRecipe INSTANCE = new FoodSeasoningRecipe();
    public static final MapCodec<FoodSeasoningRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, FoodSeasoningRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private FoodSeasoningRecipe() {}

    /** Returns true if {@code food} is eligible to receive a tabletop seasoning component. */
    public static boolean canSeasonFood(ItemStack food) {
        if (food == null || food.isEmpty() || HearthComponents.SEASONING == null) {
            return false;
        }
        if (food.has(HearthComponents.SEASONING)) {
            return false;
        }
        if (TabletopSeasoning.fromItemId(BuiltInRegistries.ITEM.getKey(food.getItem()).toString()) != null) {
            return false;
        }
        Optional<CulinaryFoodMetadata> meta = CulinaryRegistry.resolve(food);
        if (meta.isEmpty()) {
            return false;
        }
        PlatingForm form = meta.get().platingForm();
        return form == PlatingForm.BOWL || form == PlatingForm.PLATE || form == PlatingForm.HANDHELD;
    }

    /** Resolves the {@link TabletopSeasoning} represented by {@code stack}, or null if not a seasoning. */
    public static TabletopSeasoning resolveSeasoning(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return TabletopSeasoning.fromItemId(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack food = ItemStack.EMPTY;
        TabletopSeasoning seasoning = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.isEmpty()) {
                continue;
            }
            TabletopSeasoning candidate = resolveSeasoning(slot);
            if (candidate != null) {
                if (seasoning != null) {
                    return false;
                }
                seasoning = candidate;
            } else {
                if (!food.isEmpty() || !canSeasonFood(slot)) {
                    return false;
                }
                food = slot;
            }
        }
        return !food.isEmpty() && seasoning != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack food = ItemStack.EMPTY;
        TabletopSeasoning seasoning = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.isEmpty()) {
                continue;
            }
            TabletopSeasoning candidate = resolveSeasoning(slot);
            if (candidate != null) {
                seasoning = candidate;
            } else if (canSeasonFood(slot)) {
                food = slot;
            }
        }
        if (food.isEmpty() || seasoning == null || HearthComponents.SEASONING == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = food.copyWithCount(1);
        result.set(HearthComponents.SEASONING, seasoning.serializedName());
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (resolveSeasoning(slot) != null) {
                remainders.set(i, new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        return remainders;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return HearthRecipes.FOOD_SEASONING_SERIALIZER;
    }
}

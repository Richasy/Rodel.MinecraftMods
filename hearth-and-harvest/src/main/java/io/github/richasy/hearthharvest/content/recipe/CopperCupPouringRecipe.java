package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.MapCodec;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.culinary.FilledCopperCupItem;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Bidirectional crafting recipe pouring any bowl soup into an empty Miner's Copper Cup
 * (returning the empty Bowl) or pouring a filled Copper Cup back into an empty Bowl
 * (returning the empty Copper Cup).
 */
public final class CopperCupPouringRecipe extends CustomRecipe {
    public static final CopperCupPouringRecipe INSTANCE = new CopperCupPouringRecipe();
    public static final MapCodec<CopperCupPouringRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, CopperCupPouringRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private CopperCupPouringRecipe() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (!HearthConfigLoader.current().brewing().enableCopperCupPouring()) {
            return false;
        }
        ItemStack first = ItemStack.EMPTY;
        ItemStack second = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.isEmpty()) {
                continue;
            }
            if (first.isEmpty()) {
                first = slot;
            } else if (second.isEmpty()) {
                second = slot;
            } else {
                return false;
            }
        }
        if (first.isEmpty() || second.isEmpty()) {
            return false;
        }
        return isPourIntoCup(first, second) || isPourIntoCup(second, first)
            || isPourIntoBowl(first, second) || isPourIntoBowl(second, first);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack first = ItemStack.EMPTY;
        ItemStack second = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (!slot.isEmpty()) {
                if (first.isEmpty()) {
                    first = slot;
                } else {
                    second = slot;
                }
            }
        }
        if (isPourIntoCup(first, second)) {
            return FilledCopperCupItem.createFilledCup(second);
        }
        if (isPourIntoCup(second, first)) {
            return FilledCopperCupItem.createFilledCup(first);
        }
        if (isPourIntoBowl(first, second)) {
            return FilledCopperCupItem.extractUnderlyingSoup(first);
        }
        if (isPourIntoBowl(second, first)) {
            return FilledCopperCupItem.extractUnderlyingSoup(second);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack slot = input.getItem(i);
            if (FilledCopperCupItem.isPourableSoup(slot)) {
                remainders.set(i, new ItemStack(Items.BOWL));
            } else if (HearthItems.FILLED_COPPER_CUP != null && slot.is(HearthItems.FILLED_COPPER_CUP)) {
                remainders.set(i, new ItemStack(HearthItems.COPPER_CUP));
            }
        }
        return remainders;
    }

    private static boolean isPourIntoCup(ItemStack cupCandidate, ItemStack soupCandidate) {
        return HearthItems.COPPER_CUP != null
            && cupCandidate.is(HearthItems.COPPER_CUP)
            && FilledCopperCupItem.isPourableSoup(soupCandidate);
    }

    private static boolean isPourIntoBowl(ItemStack filledCupCandidate, ItemStack bowlCandidate) {
        return HearthItems.FILLED_COPPER_CUP != null
            && filledCupCandidate.is(HearthItems.FILLED_COPPER_CUP)
            && !FilledCopperCupItem.extractUnderlyingSoup(filledCupCandidate).isEmpty()
            && bowlCandidate.is(Items.BOWL);
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return HearthRecipes.COPPER_CUP_POURING_SERIALIZER;
    }
}

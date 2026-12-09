package io.github.richasy.hearthharvest.api.workstation;

import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Extensible contract governing how serving containers (bowls, glass bottles, future copper mugs,
 * tankards, teacups) match workstation meal recipes, resolve served output items, and map back
 * to their empty container upon consumption or transfer.
 */
public interface ServingContainerContract {
    /** Returns true when {@code candidate} can serve a meal requiring {@code requiredContainer}. */
    boolean matchesRequired(ItemStack candidate, ItemStack requiredContainer);

    /**
     * Produces the single served item when {@code candidateContainer} scoops one serving of {@code meal}.
     * Default behavior returns a single copy of {@code meal}.
     */
    default ItemStack resolveServedOutput(ItemStack meal, ItemStack candidateContainer, ItemStack requiredContainer) {
        return meal.copyWithCount(1);
    }

    /** Returns true when {@code stack} is recognized as an empty serving vessel for hopper/GUI routing. */
    default boolean isServingVessel(ItemStack stack) {
        return false;
    }

    /** Optional reverse lookup returning the empty container left behind by consuming {@code foodStack}. */
    default Optional<ItemStack> emptyContainerFor(ItemStack foodStack) {
        return Optional.empty();
    }
}

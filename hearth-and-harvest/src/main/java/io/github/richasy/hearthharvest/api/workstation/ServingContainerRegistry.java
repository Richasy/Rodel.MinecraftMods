package io.github.richasy.hearthharvest.api.workstation;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseRemainder;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central registry of {@link ServingContainerContract} adapters used by Cooking Pots, Kettles,
 * Kegs, and plated dishes to eliminate duplicated container-matching logic.
 */
public final class ServingContainerRegistry {
    private static final List<ServingContainerContract> ADAPTERS = new CopyOnWriteArrayList<>();

    static {
        // Built-in default contract: exact item/component match + #hearthharvest:serving_containers + UseRemainder
        register(new ServingContainerContract() {
            @Override
            public boolean matchesRequired(ItemStack candidate, ItemStack requiredContainer) {
                return !candidate.isEmpty()
                    && !requiredContainer.isEmpty()
                    && ItemStack.isSameItemSameComponents(candidate, requiredContainer);
            }

            @Override
            public boolean isServingVessel(ItemStack stack) {
                return !stack.isEmpty()
                    && (stack.is(HearthTags.Items.SERVING_CONTAINERS)
                        || stack.is(Items.BOWL)
                        || stack.is(Items.GLASS_BOTTLE));
            }

            @Override
            public Optional<ItemStack> emptyContainerFor(ItemStack foodStack) {
                UseRemainder remainder = foodStack.get(DataComponents.USE_REMAINDER);
                if (remainder != null) {
                    ItemStack convert = remainder.convertInto().create();
                    if (!convert.isEmpty()) {
                        return Optional.of(convert);
                    }
                }
                return Optional.empty();
            }
        });
    }

    private ServingContainerRegistry() {}

    /** Registers a custom serving container adapter (checked in registration order after custom overrides). */
    public static void register(ServingContainerContract adapter) {
        ADAPTERS.add(0, Objects.requireNonNull(adapter, "adapter"));
    }

    /** Returns true if any registered adapter allows {@code candidate} to serve {@code requiredContainer}. */
    public static boolean matchesRequired(ItemStack candidate, ItemStack requiredContainer) {
        if (candidate.isEmpty() || requiredContainer.isEmpty()) {
            return false;
        }
        for (ServingContainerContract adapter : ADAPTERS) {
            if (adapter.matchesRequired(candidate, requiredContainer)) {
                return true;
            }
        }
        return false;
    }

    /** Resolves the served single-portion stack using the first matching adapter. */
    public static ItemStack resolveServedOutput(ItemStack meal, ItemStack candidateContainer, ItemStack requiredContainer) {
        if (meal.isEmpty()) {
            return ItemStack.EMPTY;
        }
        for (ServingContainerContract adapter : ADAPTERS) {
            if (adapter.matchesRequired(candidateContainer, requiredContainer)) {
                return adapter.resolveServedOutput(meal, candidateContainer, requiredContainer);
            }
        }
        return ItemStack.EMPTY;
    }

    /** Returns true when {@code stack} is recognized as any empty serving vessel. */
    public static boolean isServingVessel(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (ServingContainerContract adapter : ADAPTERS) {
            if (adapter.isServingVessel(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Resolves the empty vessel left behind when {@code foodStack} is consumed. */
    public static Optional<ItemStack> emptyContainerFor(ItemStack foodStack) {
        if (foodStack.isEmpty()) {
            return Optional.empty();
        }
        for (ServingContainerContract adapter : ADAPTERS) {
            Optional<ItemStack> result = adapter.emptyContainerFor(foodStack);
            if (result.isPresent()) {
                return result;
            }
        }
        return Optional.empty();
    }
}

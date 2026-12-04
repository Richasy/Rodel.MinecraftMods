package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerContract;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.UseRemainder;

import java.util.Optional;

/**
 * Universal data-component-backed portable Miner's Copper Cup carrying any bowl soup or stew:
 * stacks up to 32, drinks briskly via {@code CUP_SIP}, returns the empty Copper Cup, and
 * delegates Taste Journal identity &amp; bonus effects to the stored soup without duplicating items.
 */
public final class FilledCopperCupItem extends Item {
    private static boolean adapterRegistered;

    public FilledCopperCupItem(Properties properties) {
        super(properties);
    }

    /** Registers the Copper Cup container contract so Cooking Pots and crafting serving support cups natively. */
    public static void registerServingAdapter() {
        if (adapterRegistered) {
            return;
        }
        adapterRegistered = true;
        ServingContainerRegistry.register(new ServingContainerContract() {
            @Override
            public boolean matchesRequired(ItemStack candidate, ItemStack requiredContainer) {
                if (!HearthConfigLoader.current().brewing().enableCopperCupPouring()) {
                    return false;
                }
                return HearthItems.COPPER_CUP != null
                    && candidate.is(HearthItems.COPPER_CUP)
                    && requiredContainer.is(Items.BOWL);
            }

            @Override
            public ItemStack resolveServedOutput(ItemStack meal, ItemStack candidateContainer, ItemStack requiredContainer) {
                if (isPourableSoup(meal)) {
                    return createFilledCup(meal);
                }
                return meal.copyWithCount(1);
            }

            @Override
            public boolean isServingVessel(ItemStack stack) {
                return (HearthItems.COPPER_CUP != null && stack.is(HearthItems.COPPER_CUP))
                    || (HearthItems.TANKARD != null && stack.is(HearthItems.TANKARD));
            }

            @Override
            public Optional<ItemStack> emptyContainerFor(ItemStack foodStack) {
                if (HearthItems.FILLED_COPPER_CUP != null && foodStack.is(HearthItems.FILLED_COPPER_CUP) && HearthItems.COPPER_CUP != null) {
                    return Optional.of(new ItemStack(HearthItems.COPPER_CUP));
                }
                return Optional.empty();
            }
        });
    }

    /** Returns true when {@code stack} is a bowl-based soup/stew eligible to be poured into a Copper Cup. */
    public static boolean isPourableSoup(ItemStack stack) {
        if (stack.isEmpty() || (HearthItems.FILLED_COPPER_CUP != null && stack.is(HearthItems.FILLED_COPPER_CUP))) {
            return false;
        }
        if (stack.is(HearthTags.Items.CUP_COMPATIBLE_SOUPS)) {
            return true;
        }
        UseRemainder remainder = stack.get(DataComponents.USE_REMAINDER);
        return stack.has(DataComponents.FOOD)
            && remainder != null
            && remainder.convertInto().create().is(Items.BOWL);
    }

    /** Creates a single filled Copper Cup carrying {@code soupStack}'s nutrition, effects, and identity. */
    public static ItemStack createFilledCup(ItemStack soupStack) {
        if (soupStack.isEmpty() || HearthItems.FILLED_COPPER_CUP == null || HearthItems.COPPER_CUP == null) {
            return ItemStack.EMPTY;
        }
        ItemStack cup = new ItemStack(HearthItems.FILLED_COPPER_CUP);
        Identifier soupId = BuiltInRegistries.ITEM.getKey(soupStack.getItem());
        if (HearthComponents.CUP_SOUP != null) {
            cup.set(HearthComponents.CUP_SOUP, soupId);
        }
        if (HearthComponents.SEASONING != null && soupStack.has(HearthComponents.SEASONING)) {
            cup.set(HearthComponents.SEASONING, soupStack.get(HearthComponents.SEASONING));
        }
        FoodProperties food = soupStack.get(DataComponents.FOOD);
        if (food != null) {
            cup.set(DataComponents.FOOD, food);
        }
        Consumable sourceConsumable = soupStack.get(DataComponents.CONSUMABLE);
        Consumable.Builder builder = Consumable.builder()
            .consumeSeconds(1.0F)
            .animation(ItemUseAnimation.DRINK)
            .sound(SoundEvents.GENERIC_DRINK)
            .hasConsumeParticles(false);
        if (sourceConsumable != null) {
            for (var effect : sourceConsumable.onConsumeEffects()) {
                builder.onConsume(effect);
            }
        }
        cup.set(DataComponents.CONSUMABLE, builder.build());
        cup.set(DataComponents.USE_REMAINDER, new UseRemainder(ItemStackTemplate.fromNonEmptyStack(new ItemStack(HearthItems.COPPER_CUP))));
        return cup;
    }

    /** Resolves the underlying bowl soup stack stored inside a filled Copper Cup, or {@link ItemStack#EMPTY}. */
    public static ItemStack extractUnderlyingSoup(ItemStack cupStack) {
        if (cupStack.isEmpty() || HearthComponents.CUP_SOUP == null) {
            return ItemStack.EMPTY;
        }
        Identifier soupId = cupStack.get(HearthComponents.CUP_SOUP);
        if (soupId == null) {
            return ItemStack.EMPTY;
        }
        return BuiltInRegistries.ITEM.getOptional(soupId).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /**
     * Returns the underlying soup stack when {@code stack} is a filled Copper Cup with a valid soup ID;
     * otherwise returns {@code stack} unchanged.
     */
    public static ItemStack resolveIdentityStack(ItemStack stack) {
        ItemStack inner = extractUnderlyingSoup(stack);
        return inner.isEmpty() ? stack : inner;
    }

    @Override
    public Component getName(ItemStack stack) {
        ItemStack inner = extractUnderlyingSoup(stack);
        if (!inner.isEmpty()) {
            return Component.translatable("item.hearthharvest.filled_copper_cup.named", inner.getHoverName());
        }
        return super.getName(stack);
    }
}

package io.github.richasy.hearthharvest.api.culinary;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.UseRemainder;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single declarative culinary metadata registry driving 3D table plating, first/third-person
 * consumption animations, native food tooltips, special actions, and Taste Journal tracking.
 *
 * <p>Registered entries take precedence; any third-party or vanilla consumable without an explicit
 * entry is inferred cleanly from its 26.3 {@code FOOD}, {@code CONSUMABLE}, and {@code USE_REMAINDER}
 * item components so add-on foods work seamlessly without glue code.</p>
 */
public final class CulinaryRegistry {
    private static final Map<Identifier, CulinaryFoodMetadata> ENTRIES = new ConcurrentHashMap<>();

    private CulinaryRegistry() {}

    /** Registers explicit culinary metadata for {@code item}. */
    public static void register(Item item, CulinaryFoodMetadata metadata) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(metadata, "metadata");
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        ENTRIES.put(id, metadata);
    }

    /** Registers explicit culinary metadata by item {@link Identifier}. */
    public static void register(Identifier itemId, CulinaryFoodMetadata metadata) {
        ENTRIES.put(Objects.requireNonNull(itemId, "itemId"), Objects.requireNonNull(metadata, "metadata"));
    }

    /** Returns an unmodifiable view of explicitly registered culinary metadata entries. */
    public static Map<Identifier, CulinaryFoodMetadata> registeredEntries() {
        return Collections.unmodifiableMap(ENTRIES);
    }

    /** Looks up explicit metadata for {@code itemId}, if registered. */
    public static Optional<CulinaryFoodMetadata> getExplicit(Identifier itemId) {
        return Optional.ofNullable(ENTRIES.get(itemId));
    }

    /**
     * Resolves declarative metadata for any food or drink {@link ItemStack}.
     * Returns {@link Optional#empty()} for non-consumable items (or non-edible potions/buckets).
     */
    public static Optional<CulinaryFoodMetadata> resolve(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        CulinaryFoodMetadata explicit = ENTRIES.get(id);
        if (explicit != null) {
            return Optional.of(explicit);
        }
        return inferFromComponents(stack);
    }

    /**
     * Returns true when {@code stack} qualifies as a tasteable culinary item for the Taste Journal.
     */
    public static boolean isTasteJournalCandidate(ItemStack stack) {
        return resolve(stack).map(CulinaryFoodMetadata::countsForTasteJournal).orElse(false);
    }

    private static Optional<CulinaryFoodMetadata> inferFromComponents(ItemStack stack) {
        boolean hasFood = stack.has(DataComponents.FOOD);
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (!hasFood && consumable == null) {
            return Optional.empty();
        }
        // Exclude combat potions / ominous bottles / milk bucket from dining table & journal unless explicitly registered
        if (stack.is(Items.POTION) || stack.is(Items.OMINOUS_BOTTLE) || stack.is(Items.MILK_BUCKET)) {
            return Optional.empty();
        }
        // Skip dedicated placeable BlockItems (pies, cakes, feasts, crops) from generic table plating unless registered
        boolean isBlockFood = stack.getItem() instanceof BlockItem;
        boolean isDrink = consumable != null && consumable.animation() == ItemUseAnimation.DRINK;
        UseRemainder remainder = stack.get(DataComponents.USE_REMAINDER);
        ItemStack remainderStack = remainder != null ? remainder.convertInto().create() : ItemStack.EMPTY;

        PlatingForm form;
        ConsumeMotionStyle motion;
        CulinaryCategory category;
        if (isDrink || remainderStack.is(Items.GLASS_BOTTLE)) {
            form = isBlockFood ? PlatingForm.NONE : PlatingForm.BOTTLE;
            motion = ConsumeMotionStyle.BOTTLE_DRINK;
            category = CulinaryCategory.DRINK;
        } else if (remainderStack.is(Items.BOWL)) {
            form = isBlockFood ? PlatingForm.NONE : PlatingForm.BOWL;
            motion = ConsumeMotionStyle.HEARTY_BOWL;
            category = CulinaryCategory.SOUP_AND_STEW;
        } else if (hasFood) {
            form = isBlockFood ? PlatingForm.NONE : PlatingForm.HANDHELD;
            boolean fast = consumable != null && consumable.consumeSeconds() <= 1.0F;
            motion = fast ? ConsumeMotionStyle.CRISP_BITE : ConsumeMotionStyle.STANDARD_EAT;
            category = fast ? CulinaryCategory.SNACK : CulinaryCategory.OTHER;
        } else {
            return Optional.empty();
        }

        return Optional.of(CulinaryFoodMetadata.builder(form, motion, category)
            .countsForTasteJournal(hasFood)
            .build());
    }
}

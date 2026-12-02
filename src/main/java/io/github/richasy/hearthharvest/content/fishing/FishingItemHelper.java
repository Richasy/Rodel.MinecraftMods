package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Registry-safe helpers bridging pure {@code api/fishing} records with Minecraft 26.3 {@link ItemStack}
 * components so fishing, aquaculture, cutting boards, and UI share one exact serialization contract.
 */
public final class FishingItemHelper {
    public static final int MAX_KEEPNET_CAPACITY = 8;
    public static final String LIVE_FISH_BUCKET_ID = "hearthharvest:live_fish_bucket";
    public static final String WOVEN_KEEPNET_ID = "hearthharvest:woven_keepnet";

    private FishingItemHelper() {}

    /** Resolves an item ID into a stack, returning {@link ItemStack#EMPTY} if unregistered. */
    public static ItemStack itemStack(String itemId, int count) {
        if (itemId == null || itemId.isBlank() || count <= 0) {
            return ItemStack.EMPTY;
        }
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
        return item.map(value -> new ItemStack(value, count)).orElse(ItemStack.EMPTY);
    }

    /** Returns the canonical {@code namespace:path} identifier string for {@code stack}. */
    public static String itemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** Reads the {@link FishGrade} from a fish stack (defaulting to {@link FishGrade#STANDARD}). */
    public static FishGrade getFishGrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FishGrade.STANDARD;
        }
        FishRecord record = stack.get(HearthComponents.FISH_RECORD);
        if (record != null) {
            return record.grade();
        }
        String raw = stack.get(HearthComponents.FISH_GRADE);
        return raw == null ? FishGrade.STANDARD : FishGrade.fromName(raw);
    }

    /** Applies {@code grade} while keeping {@link FishGrade#STANDARD} component-free for clean stacking. */
    public static ItemStack withFishGrade(ItemStack stack, FishGrade grade) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (grade == null || grade == FishGrade.STANDARD) {
            stack.remove(HearthComponents.FISH_GRADE);
        } else {
            stack.set(HearthComponents.FISH_GRADE, grade.serializedName());
        }
        return stack;
    }

    /** Creates a culinary catch stack; Trophy or Rare Variant catches also preserve full {@link FishRecord}. */
    public static ItemStack createCulinaryFish(FishRecord record) {
        FishSpeciesDef def = FishSpeciesCatalog.byId(record.speciesId()).orElse(null);
        String targetId = def != null ? def.itemId() : "minecraft:cod";
        ItemStack stack = itemStack(targetId, 1);
        if (stack.isEmpty()) {
            stack = new ItemStack(Items.COD);
        }
        withFishGrade(stack, record.grade());
        if (record.grade() == FishGrade.TROPHY || record.variant().isRare()) {
            stack.set(HearthComponents.FISH_RECORD, record);
        }
        return stack;
    }

    /** Creates a universal {@code hearthharvest:live_fish_bucket} carrying {@code record}. */
    public static ItemStack createLiveFishBucket(FishRecord record) {
        ItemStack bucket = itemStack(LIVE_FISH_BUCKET_ID, 1);
        if (bucket.isEmpty()) {
            return ItemStack.EMPTY;
        }
        bucket.set(HearthComponents.FISH_RECORD, record);
        return bucket;
    }

    /** Extracts or synthesizes a {@link FishRecord} from a Live Fish Bucket, fish item, or Keepnet top fish. */
    public static Optional<FishRecord> extractFishRecord(ItemStack stack, long gameDay, String fallbackCatcher) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        FishRecord direct = stack.get(HearthComponents.FISH_RECORD);
        if (direct != null) {
            return Optional.of(direct);
        }
        List<FishRecord> keepnet = stack.get(HearthComponents.KEEPNET_FISH);
        if (keepnet != null && !keepnet.isEmpty()) {
            return Optional.of(keepnet.getLast());
        }
        String id = itemId(stack);
        Optional<FishSpeciesDef> species = FishSpeciesCatalog.byItemId(id);
        if (species.isPresent()) {
            return Optional.of(FishRecord.createDefault(species.get().id(), getFishGrade(stack), FishVariant.NORMAL, gameDay, fallbackCatcher));
        }
        return Optional.empty();
    }

    /** Reads rod tackle customization, returning {@link RodTackleSpec#EMPTY} when absent. */
    public static RodTackleSpec getRodTackle(ItemStack rod) {
        if (rod == null || rod.isEmpty()) {
            return RodTackleSpec.EMPTY;
        }
        RodTackleSpec spec = rod.get(HearthComponents.ROD_TACKLE);
        return spec == null ? RodTackleSpec.EMPTY : spec;
    }

    /** Writes rod tackle customization, removing the component when completely empty. */
    public static void setRodTackle(ItemStack rod, RodTackleSpec spec) {
        if (rod == null || rod.isEmpty()) {
            return;
        }
        if (spec == null || spec.isEmpty()) {
            rod.remove(HearthComponents.ROD_TACKLE);
        } else {
            rod.set(HearthComponents.ROD_TACKLE, spec);
        }
    }

    /** Reads all live fish stored inside a Woven Keepnet (immutable copy). */
    public static List<FishRecord> getKeepnetFish(ItemStack keepnet) {
        if (keepnet == null || keepnet.isEmpty()) {
            return List.of();
        }
        List<FishRecord> list = keepnet.get(HearthComponents.KEEPNET_FISH);
        return list == null ? List.of() : List.copyOf(list);
    }

    /** Appends {@code record} into a Woven Keepnet if under capacity; returns true when stored. */
    public static boolean tryAddToKeepnet(ItemStack keepnet, FishRecord record) {
        if (keepnet == null || keepnet.isEmpty() || record == null || !WOVEN_KEEPNET_ID.equals(itemId(keepnet))) {
            return false;
        }
        List<FishRecord> existing = getKeepnetFish(keepnet);
        if (existing.size() >= MAX_KEEPNET_CAPACITY) {
            return false;
        }
        List<FishRecord> next = new ArrayList<>(existing.size() + 1);
        next.addAll(existing);
        next.add(record);
        keepnet.set(HearthComponents.KEEPNET_FISH, List.copyOf(next));
        return true;
    }

    /** Pops the most recently added live fish out of a Woven Keepnet. */
    public static Optional<FishRecord> popFromKeepnet(ItemStack keepnet) {
        if (keepnet == null || keepnet.isEmpty() || !WOVEN_KEEPNET_ID.equals(itemId(keepnet))) {
            return Optional.empty();
        }
        List<FishRecord> existing = getKeepnetFish(keepnet);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        FishRecord popped = existing.getLast();
        if (existing.size() == 1) {
            keepnet.remove(HearthComponents.KEEPNET_FISH);
        } else {
            keepnet.set(HearthComponents.KEEPNET_FISH, List.copyOf(existing.subList(0, existing.size() - 1)));
        }
        return Optional.of(popped);
    }

    /** Returns true when {@code itemId} is one of the 10 tracked collectible coastal curios/pearls. */
    public static boolean isTrackedCurio(String itemId) {
        return switch (itemId == null ? "" : itemId) {
            case "hearthharvest:white_pearl",
                 "hearthharvest:black_pearl",
                 "hearthharvest:neptune_pearl",
                 "hearthharvest:conch_shell",
                 "hearthharvest:scallop_shell",
                 "hearthharvest:nautilus_shard",
                 "hearthharvest:brass_compass_relic",
                 "hearthharvest:rusty_anchor_charm",
                 "hearthharvest:shipwreck_pottery",
                 "hearthharvest:glass_fishing_float" -> true;
            default -> false;
        };
    }
}

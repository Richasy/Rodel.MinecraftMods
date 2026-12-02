package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

/**
 * Portable Tackle Box auto-bait replenishment helper: when casting a rod whose bait slot is empty,
 * scans the player's inventory for a {@code hearthharvest:tackle_box} carrying {@link DataComponents#CONTAINER}
 * and pulls 1 matching bait item into the rod's {@code ROD_TACKLE} component.
 */
public final class TackleAutoBaitHelper {
    public static final String TACKLE_BOX_ID = "hearthharvest:tackle_box";

    private TackleAutoBaitHelper() {}

    /**
     * Attempts to replenish an empty bait slot on {@code rod} from any Tackle Box in {@code player}'s inventory.
     *
     * @return true if a bait item was pulled from a Tackle Box and attached to the rod.
     */
    public static boolean tryReplenishBaitFromInventory(Player player, ItemStack rod) {
        if (player == null || rod == null || rod.isEmpty()) {
            return false;
        }
        RodTackleSpec current = FishingItemHelper.getRodTackle(rod);
        if (current.hasBait()) {
            return false;
        }
        Inventory inv = player.getInventory();
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack candidate = inv.getItem(slot);
            if (candidate.isEmpty() || !TACKLE_BOX_ID.equals(FishingItemHelper.itemId(candidate))) {
                continue;
            }
            ItemContainerContents contents = candidate.get(DataComponents.CONTAINER);
            if (contents == null || contents == ItemContainerContents.EMPTY) {
                continue;
            }
            List<ItemStack> copies = new ArrayList<>();
            contents.itemCopies().forEach(copies::add);
            for (int i = 0; i < copies.size(); i++) {
                ItemStack entry = copies.get(i);
                if (entry.isEmpty()) {
                    continue;
                }
                if (isBaitItem(entry)) {
                    String baitId = FishingItemHelper.itemId(entry);
                    entry.shrink(1);
                    if (entry.isEmpty()) {
                        copies.set(i, ItemStack.EMPTY);
                    }
                    candidate.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(copies));
                    FishingItemHelper.setRodTackle(rod, current.withBait(baitId));
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isBaitItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof TackleAccessoryItem accessory) {
            return accessory.kind() == TackleAccessoryItem.AccessoryKind.BAIT;
        }
        String id = FishingItemHelper.itemId(stack);
        return RodTackleSpec.BAIT_WORM.equals(id)
            || RodTackleSpec.BAIT_GRAIN.equals(id)
            || RodTackleSpec.BAIT_SHRIMP.equals(id)
            || RodTackleSpec.BAIT_LAVA.equals(id)
            || RodTackleSpec.BAIT_VOID.equals(id);
    }
}

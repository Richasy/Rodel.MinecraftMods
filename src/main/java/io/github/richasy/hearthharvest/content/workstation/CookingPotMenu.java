package io.github.richasy.hearthharvest.content.workstation;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Container menu layout matching the 176x166 Cooking Pot GUI texture. */
public final class CookingPotMenu extends AbstractContainerMenu {
    private static final int POT_SLOT_COUNT = CookingPotBlockEntity.INVENTORY_SIZE;

    private final Container container;
    private final ContainerData data;

    public CookingPotMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(POT_SLOT_COUNT), new SimpleContainerData(CookingPotBlockEntity.DATA_COUNT));
    }

    public CookingPotMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(HearthMenus.COOKING_POT, syncId);
        checkContainerSize(container, POT_SLOT_COUNT);
        checkContainerDataCount(data, CookingPotBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        // 2x3 ingredient grid (slots 0..5)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new Slot(container, row * 3 + col, 30 + col * 18, 17 + row * 18));
            }
        }

        // Meal display slot (slot 6) — read-only preview of simmering meal
        addSlot(new Slot(container, CookingPotBlockEntity.MEAL_SLOT, 124, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });

        // Container input slot (slot 7) — bowls, glass bottles, etc.
        addSlot(new Slot(container, CookingPotBlockEntity.CONTAINER_SLOT, 92, 55));

        // Plated output slot (slot 8) — awards stored cooking XP on pickup
        addSlot(new Slot(container, CookingPotBlockEntity.OUTPUT_SLOT, 124, 55) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                if (container instanceof CookingPotBlockEntity pot) {
                    pot.awardStoredExperience(player);
                }
                super.onTake(player, stack);
            }
        });

        addStandardInventorySlots(playerInventory, 8, 84);
        addDataSlots(data);
    }

    public boolean isHeated() {
        return data.get(CookingPotBlockEntity.DATA_HEATED) > 0;
    }

    public int getCookProgressionScaled() {
        int time = data.get(CookingPotBlockEntity.DATA_COOK_TIME);
        int total = data.get(CookingPotBlockEntity.DATA_COOK_TIME_TOTAL);
        return total > 0 && time > 0 ? Math.min(24, (time * 24) / total) : 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == CookingPotBlockEntity.OUTPUT_SLOT) {
            if (!moveItemStackTo(stack, POT_SLOT_COUNT, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        } else if (index < POT_SLOT_COUNT) {
            if (!moveItemStackTo(stack, POT_SLOT_COUNT, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, 0, CookingPotBlockEntity.INPUT_SLOTS, false)
                && !moveItemStackTo(stack, CookingPotBlockEntity.CONTAINER_SLOT, CookingPotBlockEntity.CONTAINER_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}

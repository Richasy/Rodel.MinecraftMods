package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Container menu layout matching the 176x166 Cooking Pot GUI texture with integrated slot locking. */
public final class CookingPotMenu extends AbstractContainerMenu {
    private static final int POT_SLOT_COUNT = CookingPotBlockEntity.INVENTORY_SIZE;
    public static final int BUTTON_TOGGLE_LOCK_BASE = 0;
    public static final int BUTTON_UNLOCK_ALL = CookingPotBlockEntity.INPUT_SLOTS;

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
                final int inputIndex = row * 3 + col;
                addSlot(new Slot(container, inputIndex, 30 + col * 18, 17 + row * 18, Slot.Section.CONTAINER) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return isInputSlotAccepting(inputIndex, stack);
                    }
                });
            }
        }

        // Meal display slot (slot 6) — read-only preview of simmering meal
        addSlot(new Slot(container, CookingPotBlockEntity.MEAL_SLOT, 124, 26, Slot.Section.CONTAINER) {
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
        addSlot(new Slot(container, CookingPotBlockEntity.CONTAINER_SLOT, 92, 55, Slot.Section.CONTAINER));

        // Plated output slot (slot 8) — awards stored cooking XP on pickup
        addSlot(new Slot(container, CookingPotBlockEntity.OUTPUT_SLOT, 124, 55, Slot.Section.CONTAINER) {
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
        return getThermalTier().isHeated();
    }

    public ThermalTier getThermalTier() {
        return CookingPotBlockEntity.decodeThermalTier(data.get(CookingPotBlockEntity.DATA_THERMAL_TIER));
    }

    public boolean isSlotLocked(int inputSlot) {
        if (inputSlot < 0 || inputSlot >= CookingPotBlockEntity.INPUT_SLOTS) {
            return false;
        }
        return (data.get(CookingPotBlockEntity.DATA_LOCK_MASK) & (1 << inputSlot)) != 0;
    }

    public boolean hasAnyLockedSlot() {
        return data.get(CookingPotBlockEntity.DATA_LOCK_MASK) != 0;
    }

    public ItemStack getSlotFilterStack(int inputSlot) {
        if (!isSlotLocked(inputSlot)) {
            return ItemStack.EMPTY;
        }
        int rawId = data.get(CookingPotBlockEntity.DATA_FILTER_START + inputSlot);
        return AbstractProcessingWorkstationBlockEntity.stackFromFilterRawId(rawId);
    }

    public boolean isInputSlotAccepting(int inputSlot, ItemStack stack) {
        if (stack.isEmpty() || inputSlot < 0 || inputSlot >= CookingPotBlockEntity.INPUT_SLOTS) {
            return false;
        }
        if (container instanceof CookingPotBlockEntity pot) {
            return pot.acceptsInInputSlot(inputSlot, stack);
        }
        if (!isSlotLocked(inputSlot)) {
            return true;
        }
        ItemStack filter = getSlotFilterStack(inputSlot);
        return !filter.isEmpty() && filter.is(stack.getItem());
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (!(container instanceof CookingPotBlockEntity pot)) {
            return false;
        }
        if (buttonId >= BUTTON_TOGGLE_LOCK_BASE && buttonId < BUTTON_TOGGLE_LOCK_BASE + CookingPotBlockEntity.INPUT_SLOTS) {
            pot.toggleInputSlotLock(buttonId - BUTTON_TOGGLE_LOCK_BASE);
            broadcastChanges();
            return true;
        }
        if (buttonId == BUTTON_UNLOCK_ALL) {
            pot.unlockAllInputSlots();
            broadcastChanges();
            return true;
        }
        return super.clickMenuButton(player, buttonId);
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
            if (ServingContainerRegistry.isServingVessel(stack)) {
                if (!moveItemStackTo(stack, CookingPotBlockEntity.CONTAINER_SLOT, CookingPotBlockEntity.CONTAINER_SLOT + 1, false)
                    && !moveToMatchingInputSlots(stack)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!moveToMatchingInputSlots(stack)
                    && !moveItemStackTo(stack, CookingPotBlockEntity.CONTAINER_SLOT, CookingPotBlockEntity.CONTAINER_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    private boolean moveToMatchingInputSlots(ItemStack stack) {
        boolean moved = false;
        for (int i = 0; i < CookingPotBlockEntity.INPUT_SLOTS && !stack.isEmpty(); i++) {
            if (isSlotLocked(i) && isInputSlotAccepting(i, stack)) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        for (int i = 0; i < CookingPotBlockEntity.INPUT_SLOTS && !stack.isEmpty(); i++) {
            if (!isSlotLocked(i) && isInputSlotAccepting(i, stack)) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        return moved;
    }
}

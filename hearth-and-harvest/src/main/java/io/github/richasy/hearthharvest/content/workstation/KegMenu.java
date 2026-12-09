package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.culinary.VintageTier;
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

/** Container menu for the Fermentation Keg with 2x2 lockable inputs, base fluid slot, and 5-tier thermal sync. */
public final class KegMenu extends AbstractContainerMenu {
    private static final int KEG_SLOT_COUNT = KegBlockEntity.INVENTORY_SIZE;
    public static final int BUTTON_TOGGLE_LOCK_BASE = 0;
    public static final int BUTTON_UNLOCK_ALL = KegBlockEntity.INPUT_SLOTS;

    private final Container container;
    private final ContainerData data;

    public KegMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(KEG_SLOT_COUNT), new SimpleContainerData(KegBlockEntity.DATA_COUNT));
    }

    public KegMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(HearthMenus.KEG, syncId);
        checkContainerSize(container, KEG_SLOT_COUNT);
        checkContainerDataCount(data, KegBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        // 2x2 lockable fermentation input grid (slots 0..3)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                final int inputIndex = row * 2 + col;
                addSlot(new Slot(container, inputIndex, 34 + col * 18, 17 + row * 18, Slot.Section.CONTAINER) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return isInputSlotAccepting(inputIndex, stack);
                    }
                });
            }
        }

        // Base fluid / starter liquid slot (slot 4)
        addSlot(new Slot(container, KegBlockEntity.FLUID_SLOT, 74, 26, Slot.Section.CONTAINER));

        // Fermented brew display slot (slot 5) — read-only preview
        addSlot(new Slot(container, KegBlockEntity.BREW_SLOT, 128, 22, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });

        // Serving vessel input slot (slot 6)
        addSlot(new Slot(container, KegBlockEntity.CONTAINER_SLOT, 96, 55, Slot.Section.CONTAINER));

        // Served output slot (slot 7)
        addSlot(new Slot(container, KegBlockEntity.OUTPUT_SLOT, 128, 55, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                if (container instanceof KegBlockEntity keg) {
                    keg.awardStoredExperience(player);
                }
                super.onTake(player, stack);
            }
        });

        addStandardInventorySlots(playerInventory, 8, 84);
        addDataSlots(data);
    }

    public ThermalTier getThermalTier() {
        return ThermalTier.fromLevel(data.get(KegBlockEntity.DATA_THERMAL_TIER) - 2);
    }

    public int getStatusFlag() {
        return data.get(KegBlockEntity.DATA_STATUS);
    }

    public int getEncodedTempRange() {
        return data.get(KegBlockEntity.DATA_TEMP_RANGE);
    }

    public VintageTier getBrewVintageTier() {
        return VintageTier.fromLevel(data.get(KegBlockEntity.DATA_VINTAGE_TIER));
    }

    public int getCellarAgingPercent() {
        return Math.max(0, Math.min(100, data.get(KegBlockEntity.DATA_AGING_PERCENT)));
    }

    public boolean isSlotLocked(int inputSlot) {
        if (inputSlot < 0 || inputSlot >= KegBlockEntity.INPUT_SLOTS) {
            return false;
        }
        return (data.get(KegBlockEntity.DATA_LOCK_MASK) & (1 << inputSlot)) != 0;
    }

    public boolean hasAnyLockedSlot() {
        return data.get(KegBlockEntity.DATA_LOCK_MASK) != 0;
    }

    public ItemStack getSlotFilterStack(int inputSlot) {
        if (!isSlotLocked(inputSlot)) {
            return ItemStack.EMPTY;
        }
        return AbstractProcessingWorkstationBlockEntity.stackFromFilterRawId(data.get(KegBlockEntity.DATA_FILTER_START + inputSlot));
    }

    public boolean isInputSlotAccepting(int inputSlot, ItemStack stack) {
        if (stack.isEmpty() || inputSlot < 0 || inputSlot >= KegBlockEntity.INPUT_SLOTS) {
            return false;
        }
        if (container instanceof KegBlockEntity keg) {
            return keg.acceptsInInputSlot(inputSlot, stack);
        }
        if (!isSlotLocked(inputSlot)) {
            return true;
        }
        ItemStack filter = getSlotFilterStack(inputSlot);
        return !filter.isEmpty() && filter.is(stack.getItem());
    }

    public int getProgressScaled() {
        int time = data.get(KegBlockEntity.DATA_FERMENT_TIME);
        int total = data.get(KegBlockEntity.DATA_FERMENT_TOTAL);
        return total > 0 && time > 0 ? Math.min(24, (time * 24) / total) : 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (!(container instanceof KegBlockEntity keg)) {
            return false;
        }
        if (buttonId >= BUTTON_TOGGLE_LOCK_BASE && buttonId < BUTTON_TOGGLE_LOCK_BASE + KegBlockEntity.INPUT_SLOTS) {
            keg.toggleInputSlotLock(buttonId - BUTTON_TOGGLE_LOCK_BASE);
            broadcastChanges();
            return true;
        }
        if (buttonId == BUTTON_UNLOCK_ALL) {
            keg.unlockAllInputSlots();
            broadcastChanges();
            return true;
        }
        return super.clickMenuButton(player, buttonId);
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
        if (index == KegBlockEntity.OUTPUT_SLOT) {
            if (!moveItemStackTo(stack, KEG_SLOT_COUNT, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        } else if (index < KEG_SLOT_COUNT) {
            if (!moveItemStackTo(stack, KEG_SLOT_COUNT, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (ServingContainerRegistry.isServingVessel(stack)) {
                if (!moveItemStackTo(stack, KegBlockEntity.CONTAINER_SLOT, KegBlockEntity.CONTAINER_SLOT + 1, false)
                    && !moveToInputs(stack)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveToInputs(stack)
                && !moveItemStackTo(stack, KegBlockEntity.FLUID_SLOT, KegBlockEntity.FLUID_SLOT + 1, false)) {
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

    private boolean moveToInputs(ItemStack stack) {
        boolean moved = false;
        for (int i = 0; i < KegBlockEntity.INPUT_SLOTS && !stack.isEmpty(); i++) {
            if (isSlotLocked(i) && isInputSlotAccepting(i, stack)) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        for (int i = 0; i < KegBlockEntity.INPUT_SLOTS && !stack.isEmpty(); i++) {
            if (!isSlotLocked(i) && isInputSlotAccepting(i, stack)) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        return moved;
    }
}

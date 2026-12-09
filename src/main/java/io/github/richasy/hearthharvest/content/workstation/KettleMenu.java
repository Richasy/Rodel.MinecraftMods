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

/** Container menu for the Tea &amp; Coffee Kettle with 2 lockable input slots, water meter, and heat status. */
public final class KettleMenu extends AbstractContainerMenu {
    private static final int KETTLE_SLOT_COUNT = KettleBlockEntity.INVENTORY_SIZE;
    public static final int BUTTON_TOGGLE_LOCK_BASE = 0;
    public static final int BUTTON_UNLOCK_ALL = KettleBlockEntity.INPUT_SLOTS;

    private final Container container;
    private final ContainerData data;

    public KettleMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(KETTLE_SLOT_COUNT), new SimpleContainerData(KettleBlockEntity.DATA_COUNT));
    }

    public KettleMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(HearthMenus.KETTLE, syncId);
        checkContainerSize(container, KETTLE_SLOT_COUNT);
        checkContainerDataCount(data, KettleBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        // 2 lockable steeping ingredient slots (0..1)
        for (int i = 0; i < KettleBlockEntity.INPUT_SLOTS; i++) {
            final int inputIndex = i;
            addSlot(new Slot(container, inputIndex, 42 + i * 18, 22, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return isInputSlotAccepting(inputIndex, stack);
                }
            });
        }

        // Brew preview slot (2)
        addSlot(new Slot(container, KettleBlockEntity.BREW_SLOT, 124, 22, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });

        // Vessel slot (3)
        addSlot(new Slot(container, KettleBlockEntity.CONTAINER_SLOT, 92, 55, Slot.Section.CONTAINER));

        // Output slot (4)
        addSlot(new Slot(container, KettleBlockEntity.OUTPUT_SLOT, 124, 55, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                if (container instanceof KettleBlockEntity kettle) {
                    kettle.awardStoredExperience(player);
                }
                super.onTake(player, stack);
            }
        });

        addStandardInventorySlots(playerInventory, 8, 84);
        addDataSlots(data);
    }

    public ThermalTier getThermalTier() {
        return ThermalTier.fromLevel(data.get(KettleBlockEntity.DATA_THERMAL_TIER) - 2);
    }

    public boolean isHeated() {
        return getThermalTier().isHeated();
    }

    public int getWaterLevel() {
        return data.get(KettleBlockEntity.DATA_WATER_LEVEL);
    }

    public boolean isSlotLocked(int inputSlot) {
        if (inputSlot < 0 || inputSlot >= KettleBlockEntity.INPUT_SLOTS) {
            return false;
        }
        return (data.get(KettleBlockEntity.DATA_LOCK_MASK) & (1 << inputSlot)) != 0;
    }

    public boolean hasAnyLockedSlot() {
        return data.get(KettleBlockEntity.DATA_LOCK_MASK) != 0;
    }

    public ItemStack getSlotFilterStack(int inputSlot) {
        if (!isSlotLocked(inputSlot)) {
            return ItemStack.EMPTY;
        }
        return AbstractProcessingWorkstationBlockEntity.stackFromFilterRawId(data.get(KettleBlockEntity.DATA_FILTER_START + inputSlot));
    }

    public boolean isInputSlotAccepting(int inputSlot, ItemStack stack) {
        if (stack.isEmpty() || inputSlot < 0 || inputSlot >= KettleBlockEntity.INPUT_SLOTS) {
            return false;
        }
        if (container instanceof KettleBlockEntity kettle) {
            return kettle.acceptsInInputSlot(inputSlot, stack);
        }
        if (!isSlotLocked(inputSlot)) {
            return true;
        }
        ItemStack filter = getSlotFilterStack(inputSlot);
        return !filter.isEmpty() && filter.is(stack.getItem());
    }

    public int getProgressScaled() {
        int time = data.get(KettleBlockEntity.DATA_BREW_TIME);
        int total = data.get(KettleBlockEntity.DATA_BREW_TOTAL);
        return total > 0 && time > 0 ? Math.min(24, (time * 24) / total) : 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (!(container instanceof KettleBlockEntity kettle)) {
            return false;
        }
        if (buttonId >= BUTTON_TOGGLE_LOCK_BASE && buttonId < BUTTON_TOGGLE_LOCK_BASE + KettleBlockEntity.INPUT_SLOTS) {
            kettle.toggleInputSlotLock(buttonId - BUTTON_TOGGLE_LOCK_BASE);
            broadcastChanges();
            return true;
        }
        if (buttonId == BUTTON_UNLOCK_ALL) {
            kettle.unlockAllInputSlots();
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
        if (index == KettleBlockEntity.OUTPUT_SLOT) {
            if (!moveItemStackTo(stack, KETTLE_SLOT_COUNT, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        } else if (index < KETTLE_SLOT_COUNT) {
            if (!moveItemStackTo(stack, KETTLE_SLOT_COUNT, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (ServingContainerRegistry.isServingVessel(stack)) {
                if (!moveItemStackTo(stack, KettleBlockEntity.CONTAINER_SLOT, KettleBlockEntity.CONTAINER_SLOT + 1, false)
                    && !moveToInputs(stack)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveToInputs(stack)) {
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
        for (int i = 0; i < KettleBlockEntity.INPUT_SLOTS && !stack.isEmpty(); i++) {
            if (isSlotLocked(i) && isInputSlotAccepting(i, stack)) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        for (int i = 0; i < KettleBlockEntity.INPUT_SLOTS && !stack.isEmpty(); i++) {
            if (!isSlotLocked(i) && isInputSlotAccepting(i, stack)) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        return moved;
    }
}

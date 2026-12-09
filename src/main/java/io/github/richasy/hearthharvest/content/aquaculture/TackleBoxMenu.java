package io.github.richasy.hearthharvest.content.aquaculture;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the 13-slot Tackle Box matching {@code textures/gui/tackle_box.png}:
 * Slot 0 Rod (26,35), Slot 1 Hook (62,17), Slot 2 Bobber (62,35), Slot 3 Bait (62,53),
 * and Slots 4..12 3x3 storage (98 + col*18, 17 + row*18).
 */
public final class TackleBoxMenu extends AbstractContainerMenu {
    private static final int BOX_SLOTS = TackleBoxBlockEntity.INVENTORY_SIZE;
    private final Container container;

    public TackleBoxMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(BOX_SLOTS));
    }

    public TackleBoxMenu(int syncId, Inventory playerInventory, Container container) {
        super(AquacultureRegistries.TACKLE_BOX_MENU, syncId);
        checkContainerSize(container, BOX_SLOTS);
        this.container = container;
        container.startOpen(playerInventory.player);

        addSlot(new Slot(container, TackleBoxBlockEntity.ROD_SLOT, 26, 35, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return TackleBoxBlockEntity.isRod(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addSlot(new Slot(container, TackleBoxBlockEntity.HOOK_SLOT, 62, 17, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return TackleBoxBlockEntity.isHook(stack);
            }
        });
        addSlot(new Slot(container, TackleBoxBlockEntity.BOBBER_SLOT, 62, 35, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return TackleBoxBlockEntity.isBobber(stack);
            }
        });
        addSlot(new Slot(container, TackleBoxBlockEntity.BAIT_SLOT, 62, 53, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return TackleBoxBlockEntity.isBait(stack);
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slotIdx = TackleBoxBlockEntity.STORAGE_START + row * 3 + col;
                addSlot(new Slot(container, slotIdx, 98 + col * 18, 17 + row * 18, Slot.Section.CONTAINER));
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18, Slot.Section.INVENTORY));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142, Slot.Section.HOTBAR));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < BOX_SLOTS) {
            if (!moveItemStackTo(stack, BOX_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (TackleBoxBlockEntity.isRod(stack)) {
                if (!moveItemStackTo(stack, TackleBoxBlockEntity.ROD_SLOT, TackleBoxBlockEntity.ROD_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (TackleBoxBlockEntity.isHook(stack)) {
                if (!moveItemStackTo(stack, TackleBoxBlockEntity.HOOK_SLOT, TackleBoxBlockEntity.HOOK_SLOT + 1, false)
                    && !moveItemStackTo(stack, TackleBoxBlockEntity.STORAGE_START, BOX_SLOTS, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (TackleBoxBlockEntity.isBobber(stack)) {
                if (!moveItemStackTo(stack, TackleBoxBlockEntity.BOBBER_SLOT, TackleBoxBlockEntity.BOBBER_SLOT + 1, false)
                    && !moveItemStackTo(stack, TackleBoxBlockEntity.STORAGE_START, BOX_SLOTS, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (TackleBoxBlockEntity.isBait(stack)) {
                if (!moveItemStackTo(stack, TackleBoxBlockEntity.BAIT_SLOT, TackleBoxBlockEntity.BAIT_SLOT + 1, false)
                    && !moveItemStackTo(stack, TackleBoxBlockEntity.STORAGE_START, BOX_SLOTS, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, TackleBoxBlockEntity.STORAGE_START, BOX_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }
}

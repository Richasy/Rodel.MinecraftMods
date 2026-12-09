package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Container menu for the coastal Crab Trap (1 bait slot + 3 catch slots). */
public final class CrabTrapMenu extends AbstractContainerMenu {
    private static final int TRAP_SLOTS = CrabTrapBlockEntity.INVENTORY_SIZE;
    private final Container container;
    private final ContainerData data;

    public CrabTrapMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(TRAP_SLOTS), new SimpleContainerData(CrabTrapBlockEntity.DATA_COUNT));
    }

    public CrabTrapMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(HearthMenus.CRAB_TRAP, syncId);
        checkContainerSize(container, TRAP_SLOTS);
        checkContainerDataCount(data, CrabTrapBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        // Bait slot (0)
        addSlot(new Slot(container, CrabTrapBlockEntity.BAIT_SLOT, 38, 35, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(HearthTags.Items.CRAB_TRAP_BAIT);
            }
        });

        // 3 catch output slots (1..3)
        for (int i = 0; i < CrabTrapBlockEntity.OUTPUT_SLOTS; i++) {
            addSlot(new Slot(container, CrabTrapBlockEntity.OUTPUT_START + i, 96 + i * 18, 35, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }

        addStandardInventorySlots(playerInventory, 8, 84);
        addDataSlots(data);
    }

    public boolean isSubmergedEligible() {
        return data.get(CrabTrapBlockEntity.DATA_ELIGIBLE) != 0;
    }

    public boolean hasOceanBonus() {
        return data.get(CrabTrapBlockEntity.DATA_OCEAN_BONUS) != 0;
    }

    public int getProgressScaled() {
        int progress = data.get(CrabTrapBlockEntity.DATA_PROGRESS);
        int total = data.get(CrabTrapBlockEntity.DATA_TOTAL);
        return total > 0 && progress > 0 ? Math.min(24, (progress * 24) / total) : 0;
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
        if (index < TRAP_SLOTS) {
            if (!moveItemStackTo(stack, TRAP_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(HearthTags.Items.CRAB_TRAP_BAIT)) {
            if (!moveItemStackTo(stack, CrabTrapBlockEntity.BAIT_SLOT, CrabTrapBlockEntity.BAIT_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}

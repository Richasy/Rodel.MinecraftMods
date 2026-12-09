package io.github.richasy.hearthharvest.content.aquaculture;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the 5-slot Aquaculture Cage matching {@code textures/gui/aquaculture_cage.png}:
 * Slot 0 Broodstock (26,26), Slot 1 Feed (26,48), Slots 2..4 Output (112, 130, 148, y=35).
 */
public final class AquacultureCageMenu extends AbstractContainerMenu {
    private static final int CAGE_SLOTS = AquacultureCageBlockEntity.INVENTORY_SIZE;
    private final Container container;
    private final ContainerData data;

    public AquacultureCageMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(CAGE_SLOTS), new SimpleContainerData(AquacultureCageBlockEntity.DATA_COUNT));
    }

    public AquacultureCageMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(AquacultureRegistries.AQUACULTURE_CAGE_MENU, syncId);
        checkContainerSize(container, CAGE_SLOTS);
        checkContainerDataCount(data, AquacultureCageBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        container.startOpen(playerInventory.player);

        // Slot 0: Broodstock
        addSlot(new Slot(container, AquacultureCageBlockEntity.BROODSTOCK_SLOT, 26, 26, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AquacultureCageBlockEntity.isBroodstock(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        // Slot 1: Feed
        addSlot(new Slot(container, AquacultureCageBlockEntity.FEED_SLOT, 26, 48, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AquacultureCageBlockEntity.isFeedOrBait(stack);
            }
        });
        // Slots 2..4: Output
        for (int i = 0; i < AquacultureCageBlockEntity.OUTPUT_SLOTS; i++) {
            addSlot(new Slot(container, AquacultureCageBlockEntity.OUTPUT_START + i, 112 + i * 18, 35, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }

        // Player inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18, Slot.Section.INVENTORY));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142, Slot.Section.HOTBAR));
        }

        addDataSlots(data);
    }

    public int getProgress() {
        return data.get(AquacultureCageBlockEntity.DATA_PROGRESS);
    }

    public int getTotal() {
        return Math.max(1, data.get(AquacultureCageBlockEntity.DATA_TOTAL));
    }

    public int getProgressScaled(int width) {
        return Math.min(width, (getProgress() * width) / getTotal());
    }

    public boolean isEligible() {
        return data.get(AquacultureCageBlockEntity.DATA_ELIGIBLE) != 0;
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

        if (index < CAGE_SLOTS) {
            if (!moveItemStackTo(stack, CAGE_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (AquacultureCageBlockEntity.isBroodstock(stack)) {
                if (!moveItemStackTo(stack, AquacultureCageBlockEntity.BROODSTOCK_SLOT, AquacultureCageBlockEntity.BROODSTOCK_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (AquacultureCageBlockEntity.isFeedOrBait(stack)) {
                if (!moveItemStackTo(stack, AquacultureCageBlockEntity.FEED_SLOT, AquacultureCageBlockEntity.FEED_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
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

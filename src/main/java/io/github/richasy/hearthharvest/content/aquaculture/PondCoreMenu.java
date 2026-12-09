package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.FishPondCalculator;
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
 * Container menu for the Ecology Pond Core matching {@code textures/gui/pond_core.png}:
 * Slot 0 Feed (26,35), Slots 1..6 Output grid (116 + col*18, 26 + row*18),
 * plus 10-int synced pond telemetry.
 */
public final class PondCoreMenu extends AbstractContainerMenu {
    private static final int POND_SLOTS = PondCoreBlockEntity.INVENTORY_SIZE;
    private final Container container;
    private final ContainerData data;

    public PondCoreMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(POND_SLOTS), new SimpleContainerData(PondCoreBlockEntity.DATA_COUNT));
    }

    public PondCoreMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(AquacultureRegistries.POND_CORE_MENU, syncId);
        checkContainerSize(container, POND_SLOTS);
        checkContainerDataCount(data, PondCoreBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        container.startOpen(playerInventory.player);

        // Slot 0: Feed
        addSlot(new Slot(container, PondCoreBlockEntity.FEED_SLOT, 26, 35, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(stack)) != FishPondCalculator.FeedTier.NONE;
            }
        });

        // Slots 1..6: Output 3x2 grid
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                int slotIdx = PondCoreBlockEntity.OUTPUT_START + row * 3 + col;
                addSlot(new Slot(container, slotIdx, 116 + col * 18, 26 + row * 18, Slot.Section.CONTAINER) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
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
        return data.get(PondCoreBlockEntity.DATA_PROGRESS);
    }

    public int getTotal() {
        return Math.max(1, data.get(PondCoreBlockEntity.DATA_TOTAL));
    }

    public int getProgressScaled(int width) {
        return Math.min(width, (getProgress() * width) / getTotal());
    }

    public int getEcologyLevel() {
        return data.get(PondCoreBlockEntity.DATA_ECOLOGY_LEVEL);
    }

    public int getPopulation() {
        return data.get(PondCoreBlockEntity.DATA_POPULATION);
    }

    public int getCapacity() {
        return data.get(PondCoreBlockEntity.DATA_CAPACITY);
    }

    public int getThermalLevel() {
        return data.get(PondCoreBlockEntity.DATA_THERMAL_LEVEL);
    }

    public FluidMedium getFluidMedium() {
        int ord = data.get(PondCoreBlockEntity.DATA_FLUID_ORDINAL);
        FluidMedium[] values = FluidMedium.values();
        return ord >= 0 && ord < values.length ? values[ord] : FluidMedium.WATER;
    }

    public int getVolume() {
        return data.get(PondCoreBlockEntity.DATA_VOLUME);
    }

    public int getMatchedSubstrate() {
        return data.get(PondCoreBlockEntity.DATA_MATCHED_SUBSTRATE);
    }

    public boolean hasGift() {
        return data.get(PondCoreBlockEntity.DATA_HAS_GIFT) != 0;
    }

    public String getSpeciesId() {
        return container instanceof PondCoreBlockEntity pond ? pond.getSpeciesId() : "";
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

        if (index < POND_SLOTS) {
            if (!moveItemStackTo(stack, POND_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(stack)) != FishPondCalculator.FeedTier.NONE) {
                if (!moveItemStackTo(stack, PondCoreBlockEntity.FEED_SLOT, PondCoreBlockEntity.FEED_SLOT + 1, false)) {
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

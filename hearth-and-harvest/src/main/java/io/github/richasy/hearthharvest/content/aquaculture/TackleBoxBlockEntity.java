package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 13-slot Tackle Box block entity with zero-duplication live rod-tackle docking:
 * docking a rod unpacks its {@code ROD_TACKLE} into Slots 1..3 and clears the component while docked;
 * removing the rod writes Slots 1..3 back into {@code ROD_TACKLE} and consumes 1 from each non-empty slot.
 */
public final class TackleBoxBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int ROD_SLOT = 0;
    public static final int HOOK_SLOT = 1;
    public static final int BOBBER_SLOT = 2;
    public static final int BAIT_SLOT = 3;
    public static final int STORAGE_START = 4;
    public static final int STORAGE_SLOTS = 9;
    public static final int INVENTORY_SIZE = 13;

    private final NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
    private boolean syncingRod;

    public TackleBoxBlockEntity(BlockPos pos, BlockState state) {
        super(AquacultureRegistries.TACKLE_BOX, pos, state);
    }

    public static boolean isRod(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof FishingRodItem || stack.is(HearthTags.Items.FISHING_RODS));
    }

    public static boolean isHook(ItemStack stack) {
        return !stack.isEmpty() && stack.is(HearthTags.Items.FISHING_HOOKS);
    }

    public static boolean isBobber(ItemStack stack) {
        return !stack.isEmpty() && stack.is(HearthTags.Items.FISHING_BOBBERS);
    }

    public static boolean isBait(ItemStack stack) {
        return !stack.isEmpty() && stack.is(HearthTags.Items.FISHING_BAITS);
    }

    private void unpackRodIntoTackleSlots(ItemStack rod) {
        RodTackleSpec spec = FishingItemHelper.getRodTackle(rod);
        if (spec.isEmpty()) {
            return;
        }
        String remainingHook = spec.hookId();
        String remainingBobber = spec.bobberId();
        String remainingBait = spec.baitId();

        if (!remainingHook.isEmpty() && items.get(HOOK_SLOT).isEmpty()) {
            ItemStack hookStack = FishingItemHelper.itemStack(remainingHook, 1);
            if (!hookStack.isEmpty()) {
                items.set(HOOK_SLOT, hookStack);
                remainingHook = "";
            }
        }
        if (!remainingBobber.isEmpty() && items.get(BOBBER_SLOT).isEmpty()) {
            ItemStack bobberStack = FishingItemHelper.itemStack(remainingBobber, 1);
            if (!bobberStack.isEmpty()) {
                items.set(BOBBER_SLOT, bobberStack);
                remainingBobber = "";
            }
        }
        if (!remainingBait.isEmpty() && items.get(BAIT_SLOT).isEmpty()) {
            ItemStack baitStack = FishingItemHelper.itemStack(remainingBait, 1);
            if (!baitStack.isEmpty()) {
                items.set(BAIT_SLOT, baitStack);
                remainingBait = "";
            }
        }
        FishingItemHelper.setRodTackle(rod, new RodTackleSpec(remainingHook, remainingBobber, remainingBait));
    }

    private void packTackleSlotsOntoRod(ItemStack rod) {
        if (rod.isEmpty()) {
            return;
        }
        RodTackleSpec existing = FishingItemHelper.getRodTackle(rod);
        String hookId = existing.hookId();
        String bobberId = existing.bobberId();
        String baitId = existing.baitId();

        if (hookId.isEmpty() && !items.get(HOOK_SLOT).isEmpty()) {
            hookId = FishingItemHelper.itemId(items.get(HOOK_SLOT));
            items.get(HOOK_SLOT).shrink(1);
        }
        if (bobberId.isEmpty() && !items.get(BOBBER_SLOT).isEmpty()) {
            bobberId = FishingItemHelper.itemId(items.get(BOBBER_SLOT));
            items.get(BOBBER_SLOT).shrink(1);
        }
        if (baitId.isEmpty() && !items.get(BAIT_SLOT).isEmpty()) {
            baitId = FishingItemHelper.itemId(items.get(BAIT_SLOT));
            items.get(BAIT_SLOT).shrink(1);
        }
        FishingItemHelper.setRodTackle(rod, new RodTackleSpec(hookId, bobberId, baitId));
    }

    @Override
    public int getContainerSize() {
        return INVENTORY_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot == ROD_SLOT && !syncingRod && !items.get(ROD_SLOT).isEmpty() && amount > 0) {
            syncingRod = true;
            try {
                ItemStack taken = ContainerHelper.removeItem(items, slot, amount);
                if (!taken.isEmpty()) {
                    packTackleSlotsOntoRod(taken);
                    syncChanged();
                }
                return taken;
            } finally {
                syncingRod = false;
            }
        }
        ItemStack taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty()) {
            syncChanged();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot == ROD_SLOT && !syncingRod && !items.get(ROD_SLOT).isEmpty()) {
            syncingRod = true;
            try {
                ItemStack taken = ContainerHelper.takeItem(items, slot);
                if (!taken.isEmpty()) {
                    packTackleSlotsOntoRod(taken);
                }
                return taken;
            } finally {
                syncingRod = false;
            }
        }
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == ROD_SLOT && !syncingRod) {
            syncingRod = true;
            try {
                ItemStack previous = items.get(ROD_SLOT);
                if (!previous.isEmpty() && stack.isEmpty()) {
                    packTackleSlotsOntoRod(previous);
                }
                items.set(ROD_SLOT, stack);
                if (!stack.isEmpty()) {
                    if (stack.getCount() > getMaxStackSize()) {
                        stack.setCount(getMaxStackSize());
                    }
                    unpackRodIntoTackleSlots(stack);
                }
                syncChanged();
                return;
            } finally {
                syncingRod = false;
            }
        }
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        syncChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case ROD_SLOT -> isRod(stack);
            case HOOK_SLOT -> isHook(stack);
            case BOBBER_SLOT -> isBobber(stack);
            case BAIT_SLOT -> isBait(stack);
            default -> true;
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null
            && level.getBlockEntity(worldPosition) == this
            && player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        syncChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.hearthharvest.tackle_box");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new TackleBoxMenu(syncId, playerInventory, this);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        List<ItemStack> storage = new ArrayList<>(STORAGE_SLOTS);
        boolean any = false;
        for (int i = STORAGE_START; i < INVENTORY_SIZE; i++) {
            ItemStack s = items.get(i);
            storage.add(s.copy());
            if (!s.isEmpty()) {
                any = true;
            }
        }
        if (any) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(storage));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        ItemContainerContents contents = components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> temp = NonNullList.withSize(STORAGE_SLOTS, ItemStack.EMPTY);
        contents.copyInto(temp);
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            items.set(STORAGE_START + i, temp.get(i));
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            NonNullList<ItemStack> docked = NonNullList.withSize(STORAGE_START, ItemStack.EMPTY);
            for (int i = 0; i < STORAGE_START; i++) {
                docked.set(i, items.get(i));
            }
            Containers.dropContents(level, pos, docked);
        }
        super.preRemoveSideEffects(pos, state);
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

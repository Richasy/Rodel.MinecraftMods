package io.github.richasy.hearthharvest.content.workstation;

import com.mojang.serialization.Codec;
import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalSample;
import io.github.richasy.hearthharvest.api.workstation.WorkstationMotionState;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.SlotLockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Reusable base BlockEntity for multi-input culinary workstations (Cooking Pot today; Kettle and
 * Fermentation Keg in Phase 2). Unifies slot locking, ghost filter persistence, bidirectional thermal
 * sampling, XP payout, crafting remainders, and frame-rate-independent motion sync.
 */
public abstract class AbstractProcessingWorkstationBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    protected final NonNullList<ItemStack> items;
    protected final int inputSlotCount;
    protected final SlotLockState slotLocks;
    protected final WorkstationMotionState motionState = new WorkstationMotionState();

    protected int processTime;
    protected int processTimeTotal;
    protected float storedExperience;

    protected AbstractProcessingWorkstationBlockEntity(
        BlockEntityType<?> type,
        BlockPos pos,
        BlockState state,
        int inventorySize,
        int inputSlotCount,
        int defaultProcessTime
    ) {
        super(type, pos, state);
        this.items = NonNullList.withSize(inventorySize, ItemStack.EMPTY);
        this.inputSlotCount = inputSlotCount;
        this.slotLocks = new SlotLockState(inputSlotCount);
        this.processTimeTotal = Math.max(1, defaultProcessTime);
    }

    /** Returns the slot-locking state machine for this workstation's input grid. */
    public final SlotLockState slotLocks() {
        return slotLocks;
    }

    /** Returns the synced in-world interaction motion snapshot for client renderers. */
    public final WorkstationMotionState motionState() {
        return motionState;
    }

    /** Samples the workstation's active thermal environment (subclasses may override for 3x3 sampling). */
    public ThermalSample sampleThermal() {
        if (level == null) {
            return ThermalSample.AMBIENT;
        }
        return ThermalRegistry.sampleForAppliance(level, worldPosition);
    }

    /** Returns true when input {@code slot} is locked. */
    public final boolean isInputSlotLocked(int slot) {
        return slotLocks.isLocked(slot);
    }

    /** Returns the remembered filter item for a locked input slot, or {@link ItemStack#EMPTY}. */
    public final ItemStack getInputSlotFilterStack(int slot) {
        String key = slotLocks.filterKey(slot);
        if (key.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Identifier id = Identifier.tryParse(key);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** Returns the compact raw item registry ID for {@code slot}'s locked filter, or {@code -1} if none. */
    public final int getInputSlotFilterRawId(int slot) {
        ItemStack filter = getInputSlotFilterStack(slot);
        return filter.isEmpty() ? -1 : BuiltInRegistries.ITEM.getId(filter.getItem());
    }

    /** Resolves a synced raw item ID back to an {@link ItemStack} for client ghost rendering. */
    public static ItemStack stackFromFilterRawId(int rawId) {
        if (rawId < 0) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.byId(rawId);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Toggles lock status on input {@code slot}; captures its current item as filter if populated. */
    public final boolean toggleInputSlotLock(int slot) {
        if (!HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()
            || slot < 0
            || slot >= inputSlotCount) {
            return false;
        }
        ItemStack current = items.get(slot);
        String key = current.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(current.getItem()).toString();
        boolean lockedNow = slotLocks.toggle(slot, key);
        syncChanged();
        return lockedNow;
    }

    /** Clears all input slot locks and remembered filters. */
    public final void unlockAllInputSlots() {
        if (slotLocks.hasAnyLock()) {
            slotLocks.unlockAll();
            syncChanged();
        }
    }

    /** Checks whether {@code candidate} is permitted in input {@code slot} under active slot locks. */
    public final boolean acceptsInInputSlot(int slot, ItemStack candidate) {
        if (candidate.isEmpty() || slot < 0 || slot >= inputSlotCount) {
            return false;
        }
        if (!HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()) {
            return true;
        }
        String key = BuiltInRegistries.ITEM.getKey(candidate.getItem()).toString();
        return slotLocks.accepts(slot, key);
    }

    /** Returns true if at least one input slot contains an item. */
    protected final boolean hasAnyInput() {
        for (int i = 0; i < inputSlotCount; i++) {
            if (!items.get(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Consumes one item from each occupied input slot and handles crafting remainders cleanly. */
    protected final void consumeOneFromEachInput(ServerLevel serverLevel) {
        for (int i = 0; i < inputSlotCount; i++) {
            ItemStack slot = items.get(i);
            if (!slot.isEmpty()) {
                ItemStackTemplate remainder = slot.getItem().getCraftingRemainder();
                slot.shrink(1);
                if (remainder != null) {
                    ItemStack remStack = remainder.create();
                    if (!remStack.isEmpty()) {
                        if (slot.isEmpty() && !slotLocks.isLocked(i)) {
                            items.set(i, remStack);
                        } else {
                            Containers.dropItemStack(
                                serverLevel,
                                worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.8,
                                worldPosition.getZ() + 0.5,
                                remStack
                            );
                        }
                    }
                }
            }
        }
    }

    /** Awards accumulated recipe experience orbs to the world at this workstation. */
    public final void awardStoredExperience(Player player) {
        if (storedExperience <= 0.0F || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int orbs = (int) Math.floor(storedExperience);
        if (serverLevel.getRandom().nextFloat() < (storedExperience - orbs)) {
            orbs++;
        }
        storedExperience = 0.0F;
        if (orbs > 0) {
            ExperienceOrb.award(serverLevel, Vec3.atCenterOf(worldPosition), orbs);
        }
        setChanged();
    }

    /** Marks dirty and pushes a client BlockEntity update packet for 3D rendering sync. */
    protected final void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public int getContainerSize() {
        return items.size();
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
        ItemStack taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty()) {
            syncChanged();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        syncChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < inputSlotCount) {
            return acceptsInInputSlot(slot, stack);
        }
        return true;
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

    protected final void loadWorkstationBase(ValueInput input, int defaultProcessTime) {
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        processTime = input.getIntOr("CookTime", 0);
        processTimeTotal = Math.max(1, input.getIntOr("CookTimeTotal", defaultProcessTime));
        storedExperience = input.getFloatOr("StoredXp", 0.0F);
        int lockMask = input.getIntOr("LockedSlots", 0);
        List<String> filters = input.read("SlotFilters", Codec.STRING.listOf()).orElse(List.of());
        slotLocks.load(lockMask, filters);
        motionState.load(input);
    }

    protected final void saveWorkstationBase(ValueOutput output) {
        ContainerHelper.saveAllItems(output, items, true);
        output.putInt("CookTime", processTime);
        output.putInt("CookTimeTotal", processTimeTotal);
        output.putFloat("StoredXp", storedExperience);
        if (slotLocks.hasAnyLock()) {
            output.putInt("LockedSlots", slotLocks.lockMask());
            output.store("SlotFilters", Codec.STRING.listOf(), slotLocks.copyFilterKeys());
        }
        motionState.save(output);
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

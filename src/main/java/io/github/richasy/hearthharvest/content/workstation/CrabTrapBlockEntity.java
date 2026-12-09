package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.core.CrabTrapCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Block entity powering the submerged Crab Trap: 1 optional bait slot + 3 hopper-extractable catch slots.
 */
public final class CrabTrapBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int BAIT_SLOT = 0;
    public static final int OUTPUT_START = 1;
    public static final int OUTPUT_SLOTS = 3;
    public static final int INVENTORY_SIZE = 4;

    public static final int DATA_PROGRESS = 0;
    public static final int DATA_TOTAL = 1;
    public static final int DATA_ELIGIBLE = 2;
    public static final int DATA_OCEAN_BONUS = 3;
    public static final int DATA_COUNT = 4;

    private static final int[] SLOTS_IN = new int[] { BAIT_SLOT };
    private static final int[] SLOTS_OUT = new int[] { 1, 2, 3 };

    private final NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
    private int catchProgress;
    private int catchTotal = 600;
    private boolean eligibleCache;
    private boolean oceanBonusCache;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> catchProgress;
                case DATA_TOTAL -> catchTotal;
                case DATA_ELIGIBLE -> eligibleCache ? 1 : 0;
                case DATA_OCEAN_BONUS -> oceanBonusCache ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == DATA_PROGRESS) {
                catchProgress = value;
            } else if (index == DATA_TOTAL) {
                catchTotal = Math.max(1, value);
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public CrabTrapBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.CRAB_TRAP, pos, state);
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CrabTrapBlockEntity trap) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int surroundingWater = countSurroundingWater(serverLevel, pos);
        boolean waterlogged = state.hasProperty(CrabTrapBlock.WATERLOGGED) && state.getValue(CrabTrapBlock.WATERLOGGED);
        trap.eligibleCache = CrabTrapCalculator.isSubmergedEligible(waterlogged, surroundingWater);
        Holder<Biome> biome = serverLevel.getBiome(pos);
        trap.oceanBonusCache = biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER);

        if (!trap.eligibleCache || !trap.hasOutputSpace()) {
            if (trap.catchProgress > 0) {
                trap.catchProgress = Math.max(0, trap.catchProgress - 2);
            }
            return;
        }

        boolean hasBait = !trap.items.get(BAIT_SLOT).isEmpty();
        int base = HearthConfigLoader.current().world().crabTrapBaseCatchTicks();
        trap.catchTotal = CrabTrapCalculator.computeCatchTicks(base, hasBait, trap.oceanBonusCache, surroundingWater);
        trap.catchProgress++;
        if (trap.catchProgress >= trap.catchTotal) {
            trap.catchProgress = 0;
            trap.performCatch(serverLevel, hasBait);
        }
    }

    /** Executes one catch roll immediately (used on timer completion and deterministic GameTests). */
    public ItemStack performCatch(ServerLevel serverLevel, boolean hasBait) {
        float specialRoll = serverLevel.getRandom().nextFloat();
        ItemStack caught;
        if (hasBait && oceanBonusCache && specialRoll < 0.10F) {
            caught = new ItemStack(HearthItems.PEARL_OYSTER);
        } else if (oceanBonusCache && serverLevel.getBiome(worldPosition).is(BiomeTags.HAS_OCEAN_RUIN_COLD) && specialRoll < 0.24F) {
            caught = new ItemStack(HearthItems.SEA_URCHIN);
        } else {
            CrabTrapCalculator.CatchKind kind = CrabTrapCalculator.rollCatch(
                serverLevel.getRandom().nextFloat(),
                hasBait,
                oceanBonusCache
            );
            caught = switch (kind) {
                case CRAB -> new ItemStack(HearthItems.CRAB);
                case SHRIMP -> new ItemStack(HearthItems.SHRIMP);
                case CLAM -> new ItemStack(HearthItems.CLAM);
                case COD -> new ItemStack(Items.COD);
                case KELP -> new ItemStack(Items.KELP);
            };
        }
        if (insertIntoOutput(caught)) {
            if (hasBait && !items.get(BAIT_SLOT).isEmpty()) {
                items.get(BAIT_SLOT).shrink(1);
            }
            serverLevel.playSound(null, worldPosition, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.55F, 1.15F);
            serverLevel.sendParticles(
                ParticleTypes.SPLASH,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.85,
                worldPosition.getZ() + 0.5,
                6,
                0.25,
                0.1,
                0.25,
                0.04
            );
            syncChanged();
            return caught;
        }
        return ItemStack.EMPTY;
    }

    private static int countSurroundingWater(Level level, BlockPos center) {
        int count = 0;
        for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
            if (cursor.equals(center)) {
                continue;
            }
            if (level.getFluidState(cursor).is(FluidTags.WATER)) {
                count++;
            }
        }
        return count;
    }

    private boolean hasOutputSpace() {
        for (int i = OUTPUT_START; i < INVENTORY_SIZE; i++) {
            ItemStack slot = items.get(i);
            if (slot.isEmpty() || slot.getCount() < slot.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private boolean insertIntoOutput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (int i = OUTPUT_START; i < INVENTORY_SIZE; i++) {
            ItemStack slot = items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, stack) && slot.getCount() < slot.getMaxStackSize()) {
                slot.grow(1);
                return true;
            }
        }
        for (int i = OUTPUT_START; i < INVENTORY_SIZE; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, stack.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? SLOTS_OUT : SLOTS_IN;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return index == BAIT_SLOT && stack.is(HearthTags.Items.CRAB_TRAP_BAIT);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index >= OUTPUT_START;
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
        return Component.translatable("block.hearthharvest.crab_trap");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new CrabTrapMenu(syncId, playerInventory, this, dataAccess);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, items);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        catchProgress = input.getIntOr("CatchProgress", 0);
        catchTotal = Math.max(1, input.getIntOr("CatchTotal", 600));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
        output.putInt("CatchProgress", catchProgress);
        output.putInt("CatchTotal", catchTotal);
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

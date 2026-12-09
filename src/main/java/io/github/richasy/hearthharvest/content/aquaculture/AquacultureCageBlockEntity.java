package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.FishPondCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * 5-slot open-water Aquaculture Cage: Slot 0 Broodstock, Slot 1 Feed, Slots 2..4 hopper-extractable outputs.
 */
public final class AquacultureCageBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int BROODSTOCK_SLOT = 0;
    public static final int FEED_SLOT = 1;
    public static final int OUTPUT_START = 2;
    public static final int OUTPUT_SLOTS = 3;
    public static final int INVENTORY_SIZE = 5;

    public static final int DATA_PROGRESS = 0;
    public static final int DATA_TOTAL = 1;
    public static final int DATA_ELIGIBLE = 2;
    public static final int DATA_COUNT = 3;

    private static final int[] SLOTS_IN = new int[] { FEED_SLOT };
    private static final int[] SLOTS_OUT = new int[] { 2, 3, 4 };

    private final NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
    private int progress;
    private int total = 900;
    private boolean eligibleCache;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> progress;
                case DATA_TOTAL -> total;
                case DATA_ELIGIBLE -> eligibleCache ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == DATA_PROGRESS) {
                progress = value;
            } else if (index == DATA_TOTAL) {
                total = Math.max(1, value);
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public AquacultureCageBlockEntity(BlockPos pos, BlockState state) {
        super(AquacultureRegistries.AQUACULTURE_CAGE, pos, state);
    }

    public static boolean isBroodstock(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String id = FishingItemHelper.itemId(stack);
        if (FishingItemHelper.LIVE_FISH_BUCKET_ID.equals(id)) {
            return true;
        }
        return FishSpeciesCatalog.byItemId(id).isPresent();
    }

    public static boolean isFeedOrBait(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(HearthTags.Items.FISH_FEEDS)
            || stack.is(HearthTags.Items.FISHING_BAITS)
            || FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(stack)) != FishPondCalculator.FeedTier.NONE;
    }

    /** Returns the cataloged species ID of the currently stocked broodstock, or empty string if absent. */
    public String getBroodstockSpeciesId() {
        ItemStack brood = items.get(BROODSTOCK_SLOT);
        if (brood.isEmpty()) {
            return "";
        }
        Optional<FishRecord> rec = FishingItemHelper.extractFishRecord(brood, 0L, "");
        return rec.map(FishRecord::speciesId).orElse("");
    }

    /** Returns normalized [0, 1] progress for BER visual feedback. */
    public float getProgressScaled() {
        return Math.min(1.0F, (float) progress / (float) Math.max(1, total));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AquacultureCageBlockEntity cage) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int surrounding = countSurroundingFluid(serverLevel, pos);
        boolean waterlogged = state.hasProperty(AquacultureCageBlock.WATERLOGGED) && state.getValue(AquacultureCageBlock.WATERLOGGED);
        cage.eligibleCache = (waterlogged && surrounding >= 5) || surrounding >= 5;

        String speciesId = cage.getBroodstockSpeciesId();
        if (!cage.eligibleCache || speciesId.isEmpty() || !cage.hasOutputSpace()) {
            if (cage.progress > 0) {
                cage.progress = Math.max(0, cage.progress - 2);
            }
            return;
        }

        FishPondCalculator.FeedTier feedTier = cage.activeFeedTier();
        int base = Math.max(200, HearthConfigLoader.current().fishing().pondCycleTicks());
        cage.total = Math.max(60, Math.round(base * feedTier.cycleMultiplier()));
        cage.progress++;
        if (cage.progress >= cage.total) {
            cage.progress = 0;
            cage.produceHarvest(serverLevel, speciesId, feedTier);
        }
    }

    /** Executes one cage harvest cycle immediately for deterministic GameTests. */
    public ItemStack forceCycleForTest(ServerLevel serverLevel) {
        String speciesId = getBroodstockSpeciesId();
        if (speciesId.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return produceHarvest(serverLevel, speciesId, activeFeedTier());
    }

    private ItemStack produceHarvest(ServerLevel serverLevel, String speciesId, FishPondCalculator.FeedTier feedTier) {
        FishSpeciesDef def = FishSpeciesCatalog.byId(speciesId).orElse(null);
        if (def == null) {
            return ItemStack.EMPTY;
        }
        ItemStack fish = FishingItemHelper.itemStack(def.itemId(), 1);
        if (fish.isEmpty()) {
            return ItemStack.EMPTY;
        }
        FishGrade grade = FishGrade.STANDARD;
        if (feedTier == FishPondCalculator.FeedTier.MYSTIC && serverLevel.getRandom().nextFloat() < 0.25F) {
            grade = FishGrade.TROPHY;
        } else if (feedTier == FishPondCalculator.FeedTier.SHRIMP || feedTier == FishPondCalculator.FeedTier.MYSTIC) {
            grade = FishGrade.PLUMP;
        }
        FishingItemHelper.withFishGrade(fish, grade);

        boolean inserted = insertIntoOutput(fish);
        if (inserted) {
            if (feedTier != FishPondCalculator.FeedTier.NONE && !items.get(FEED_SLOT).isEmpty()) {
                items.get(FEED_SLOT).shrink(1);
            }
            if (def.roeItemId() != null && !def.roeItemId().isBlank() && serverLevel.getRandom().nextFloat() < 0.45F) {
                insertIntoOutput(FishingItemHelper.itemStack(def.roeItemId(), 1));
            }
            serverLevel.playSound(null, worldPosition, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.5F, 1.1F);
            serverLevel.sendParticles(
                ParticleTypes.SPLASH,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.9,
                worldPosition.getZ() + 0.5,
                6,
                0.25,
                0.1,
                0.25,
                0.04
            );
            syncChanged();
            return fish;
        }
        return ItemStack.EMPTY;
    }

    private FishPondCalculator.FeedTier activeFeedTier() {
        ItemStack feed = items.get(FEED_SLOT);
        return feed.isEmpty() ? FishPondCalculator.FeedTier.NONE : FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(feed));
    }

    private static int countSurroundingFluid(Level level, BlockPos center) {
        int count = 0;
        for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
            if (cursor.equals(center)) {
                continue;
            }
            var fluid = level.getFluidState(cursor);
            if (fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA)) {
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
        return index == FEED_SLOT && isFeedOrBait(stack);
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
        return Component.translatable("block.hearthharvest.aquaculture_cage");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new AquacultureCageMenu(syncId, playerInventory, this, dataAccess);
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
        progress = input.getIntOr("Progress", 0);
        total = Math.max(1, input.getIntOr("Total", 900));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
        output.putInt("Progress", progress);
        output.putInt("Total", total);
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

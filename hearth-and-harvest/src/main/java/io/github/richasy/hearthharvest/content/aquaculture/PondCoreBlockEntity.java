package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.aquaculture.PondStatusSnapshot;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ecology Pond controller: scans surrounding fluid basin, pulls tossed fish feed, breeds stocked
 * species, produces roe/surplus fish/morning blind-box gifts, and exposes telemetry for GUI & BER.
 */
public final class PondCoreBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int FEED_SLOT = 0;
    public static final int OUTPUT_START = 1;
    public static final int OUTPUT_SLOTS = 6;
    public static final int INVENTORY_SIZE = 7;

    public static final int DATA_PROGRESS = 0;
    public static final int DATA_TOTAL = 1;
    public static final int DATA_ECOLOGY_LEVEL = 2;
    public static final int DATA_POPULATION = 3;
    public static final int DATA_CAPACITY = 4;
    public static final int DATA_THERMAL_LEVEL = 5;
    public static final int DATA_FLUID_ORDINAL = 6;
    public static final int DATA_VOLUME = 7;
    public static final int DATA_MATCHED_SUBSTRATE = 8;
    public static final int DATA_HAS_GIFT = 9;
    public static final int DATA_COUNT = 10;

    private static final int[] SLOTS_IN = new int[] { FEED_SLOT };
    private static final int[] SLOTS_OUT = new int[] { 1, 2, 3, 4, 5, 6 };

    private final NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
    private final List<FishRecord> stockedFish = new ArrayList<>();
    private List<BlockPos> swimAnchorOffsets = List.of();
    private PondStatusSnapshot statusSnapshot = PondStatusSnapshot.EMPTY;
    private String speciesId = "";
    private @Nullable UUID ownerUuid;
    private int cycleProgress;
    private int cycleTotal = 1200;
    private int scanCooldown;
    private int feedPullCooldown;
    private boolean hasPendingGift;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> cycleProgress;
                case DATA_TOTAL -> cycleTotal;
                case DATA_ECOLOGY_LEVEL -> statusSnapshot.ecologyLevel();
                case DATA_POPULATION -> stockedFish.size();
                case DATA_CAPACITY -> statusSnapshot.maxFishCapacity();
                case DATA_THERMAL_LEVEL -> statusSnapshot.thermalTier().level();
                case DATA_FLUID_ORDINAL -> statusSnapshot.fluidMedium().ordinal();
                case DATA_VOLUME -> statusSnapshot.fluidVolume();
                case DATA_MATCHED_SUBSTRATE -> statusSnapshot.matchedSubstrateCount();
                case DATA_HAS_GIFT -> hasPendingGift ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == DATA_PROGRESS) {
                cycleProgress = value;
            } else if (index == DATA_TOTAL) {
                cycleTotal = Math.max(1, value);
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public PondCoreBlockEntity(BlockPos pos, BlockState state) {
        super(AquacultureRegistries.POND_CORE, pos, state);
    }

    public String getSpeciesId() {
        return speciesId;
    }

    public List<FishRecord> getStockedFish() {
        return List.copyOf(stockedFish);
    }

    public PondStatusSnapshot getStatusSnapshot() {
        return statusSnapshot;
    }

    public int getCycleProgress() {
        return cycleProgress;
    }

    public int getCycleTotal() {
        return cycleTotal;
    }

    public List<BlockPos> getSwimAnchorOffsets() {
        return swimAnchorOffsets;
    }

    public boolean hasPendingGift() {
        return hasPendingGift;
    }

    /** Attempts to stock one fish specimen into the pond, updating species and rescanning immediately. */
    public boolean tryStockFish(ServerLevel serverLevel, FishRecord record, @Nullable UUID actorUuid) {
        if (record == null) {
            return false;
        }
        if (!speciesId.isEmpty() && !speciesId.equals(record.speciesId())) {
            return false;
        }
        FishSpeciesDef def = FishSpeciesCatalog.byId(record.speciesId()).orElse(null);
        if (def == null) {
            return false;
        }
        rescan(serverLevel, def);
        int cap = Math.max(1, statusSnapshot.maxFishCapacity());
        if (stockedFish.size() >= cap) {
            return false;
        }
        speciesId = def.id();
        stockedFish.add(record);
        if (actorUuid != null) {
            ownerUuid = actorUuid;
        }
        updateBlockState(serverLevel);
        syncChanged();
        return true;
    }

    /** Scoops out the most recently stocked live fish specimen. */
    public Optional<FishRecord> scoopOneFish(ServerLevel serverLevel) {
        if (stockedFish.isEmpty()) {
            return Optional.empty();
        }
        FishRecord removed = stockedFish.removeLast();
        if (stockedFish.isEmpty()) {
            speciesId = "";
            cycleProgress = 0;
        }
        rescan(serverLevel, currentSpeciesDef());
        updateBlockState(serverLevel);
        syncChanged();
        return Optional.of(removed);
    }

    /** Deposits fish feed into the feed slot; consumes from {@code incoming} if {@code consume} is true. */
    public boolean tryDepositFeed(ItemStack incoming, boolean consume) {
        if (incoming.isEmpty() || FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(incoming)) == FishPondCalculator.FeedTier.NONE) {
            return false;
        }
        ItemStack slot = items.get(FEED_SLOT);
        if (slot.isEmpty()) {
            items.set(FEED_SLOT, incoming.copyWithCount(1));
            if (consume) {
                incoming.shrink(1);
            }
            syncChanged();
            return true;
        }
        if (ItemStack.isSameItemSameComponents(slot, incoming) && slot.getCount() < slot.getMaxStackSize()) {
            slot.grow(1);
            if (consume) {
                incoming.shrink(1);
            }
            syncChanged();
            return true;
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PondCoreBlockEntity pond) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (pond.scanCooldown <= 0) {
            pond.scanCooldown = 40;
            pond.rescan(serverLevel, pond.currentSpeciesDef());
            pond.updateBlockState(serverLevel);
        } else {
            pond.scanCooldown--;
        }

        if (pond.feedPullCooldown <= 0) {
            pond.feedPullCooldown = 20;
            pond.pullFloatingFeed(serverLevel);
        } else {
            pond.feedPullCooldown--;
        }

        if (pond.stockedFish.isEmpty() || pond.statusSnapshot.ecologyLevel() <= 0) {
            if (pond.cycleProgress > 0) {
                pond.cycleProgress = Math.max(0, pond.cycleProgress - 2);
            }
            return;
        }

        FishPondCalculator.FeedTier feedTier = pond.activeFeedTier();
        int baseTicks = HearthConfigLoader.current().fishing().pondCycleTicks();
        pond.cycleTotal = FishPondCalculator.computeCycleTicks(baseTicks, pond.statusSnapshot.ecologyLevel(), feedTier);
        pond.cycleProgress++;
        if (pond.cycleProgress >= pond.cycleTotal) {
            pond.cycleProgress = 0;
            pond.executeCycle(serverLevel, feedTier);
        }
    }

    /** Executes one production cycle immediately (used by timer completion and deterministic GameTests). */
    public FishPondCalculator.PondCycleResult forceCycleForTest(ServerLevel serverLevel) {
        rescan(serverLevel, currentSpeciesDef());
        updateBlockState(serverLevel);
        return executeCycle(serverLevel, activeFeedTier());
    }

    private FishPondCalculator.PondCycleResult executeCycle(ServerLevel serverLevel, FishPondCalculator.FeedTier feedTier) {
        FishSpeciesDef def = currentSpeciesDef();
        if (def == null || stockedFish.isEmpty() || statusSnapshot.ecologyLevel() <= 0) {
            return FishPondCalculator.PondCycleResult.EMPTY;
        }
        var rng = serverLevel.getRandom();
        FishPondCalculator.PondCycleResult result = FishPondCalculator.rollCycle(
            statusSnapshot,
            def,
            stockedFish.size(),
            feedTier,
            rng.nextFloat(),
            rng.nextFloat(),
            rng.nextFloat()
        );

        if (feedTier != FishPondCalculator.FeedTier.NONE && !items.get(FEED_SLOT).isEmpty()) {
            items.get(FEED_SLOT).shrink(1);
        }

        if (result.bredNewFish() && stockedFish.size() < statusSnapshot.maxFishCapacity()) {
            FishRecord offspring = FishRecord.createDefault(
                def.id(),
                FishGrade.STANDARD,
                FishVariant.NORMAL,
                serverLevel.getGameTime() / 24000L,
                ""
            );
            stockedFish.add(offspring);
            ServerPlayer owner = resolveOwnerOrNearest(serverLevel);
            if (owner != null) {
                AnglerJournalService.recordHomeBred(owner, def.id());
            }
            FishingEvents.POND_BRED.invoker().onPondBred(serverLevel, worldPosition, def.id(), stockedFish.size(), owner);
        }

        if (result.roeCount() > 0 && def.roeItemId() != null && !def.roeItemId().isBlank()) {
            ItemStack roe = FishingItemHelper.itemStack(def.roeItemId(), result.roeCount());
            insertIntoOutput(roe);
        }

        if (result.producedSurplusFish()) {
            ItemStack surplus = FishingItemHelper.itemStack(def.itemId(), 1);
            FishingItemHelper.withFishGrade(surplus, result.surplusGrade());
            insertIntoOutput(surplus);
        }

        if (result.spawnedRareGift() && def.rareGiftItemId() != null && !def.rareGiftItemId().isBlank()) {
            ItemStack gift = FishingItemHelper.itemStack(def.rareGiftItemId(), 1);
            if (insertIntoOutput(gift)) {
                hasPendingGift = true;
            }
        }

        serverLevel.sendParticles(
            ParticleTypes.BUBBLE_POP,
            worldPosition.getX() + 0.5,
            worldPosition.getY() + 0.9,
            worldPosition.getZ() + 0.5,
            8,
            0.35,
            0.15,
            0.35,
            0.03
        );
        updateBlockState(serverLevel);
        syncChanged();
        return result;
    }

    private void pullFloatingFeed(ServerLevel serverLevel) {
        AABB box = new AABB(worldPosition).inflate(2.5, 2.0, 2.5);
        List<ItemEntity> entities = serverLevel.getEntitiesOfClass(ItemEntity.class, box, e -> !e.isRemoved() && !e.getItem().isEmpty());
        for (ItemEntity entity : entities) {
            ItemStack stack = entity.getItem();
            if (FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(stack)) == FishPondCalculator.FeedTier.NONE) {
                continue;
            }
            if (tryDepositFeed(stack, true)) {
                if (stack.isEmpty()) {
                    entity.discard();
                }
                serverLevel.playSound(null, worldPosition, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.45F, 1.25F);
                serverLevel.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER,
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 1.0,
                    worldPosition.getZ() + 0.5,
                    4,
                    0.25,
                    0.1,
                    0.25,
                    0.02
                );
                break;
            }
        }
    }

    private void rescan(Level level, @Nullable FishSpeciesDef def) {
        FishPondScanner.ScanResult result = FishPondScanner.scan(level, worldPosition, def);
        this.statusSnapshot = result.status();
        this.swimAnchorOffsets = result.swimAnchorOffsets();
    }

    private void updateBlockState(ServerLevel serverLevel) {
        BlockState current = getBlockState();
        if (!current.hasProperty(PondCoreBlock.ECOLOGY_LEVEL) || !current.hasProperty(PondCoreBlock.HAS_GIFT)) {
            return;
        }
        int lvl = Math.max(0, Math.min(3, statusSnapshot.ecologyLevel()));
        boolean gift = hasPendingGift && hasAnyOutput();
        if (!gift) {
            hasPendingGift = false;
        }
        if (current.getValue(PondCoreBlock.ECOLOGY_LEVEL) != lvl || current.getValue(PondCoreBlock.HAS_GIFT) != gift) {
            serverLevel.setBlock(
                worldPosition,
                current.setValue(PondCoreBlock.ECOLOGY_LEVEL, lvl).setValue(PondCoreBlock.HAS_GIFT, gift),
                Block.UPDATE_ALL
            );
        }
    }

    private boolean hasAnyOutput() {
        for (int i = OUTPUT_START; i < INVENTORY_SIZE; i++) {
            if (!items.get(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private @Nullable FishSpeciesDef currentSpeciesDef() {
        return speciesId.isEmpty() ? null : FishSpeciesCatalog.byId(speciesId).orElse(null);
    }

    private FishPondCalculator.FeedTier activeFeedTier() {
        ItemStack feed = items.get(FEED_SLOT);
        return feed.isEmpty() ? FishPondCalculator.FeedTier.NONE : FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(feed));
    }

    private @Nullable ServerPlayer resolveOwnerOrNearest(ServerLevel serverLevel) {
        if (ownerUuid != null) {
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
            if (owner != null) {
                return owner;
            }
        }
        Player nearest = serverLevel.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, 24.0, false);
        return nearest instanceof ServerPlayer sp ? sp : null;
    }

    private boolean insertIntoOutput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        int remaining = stack.getCount();
        for (int i = OUTPUT_START; i < INVENTORY_SIZE && remaining > 0; i++) {
            ItemStack slot = items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, stack)) {
                int add = Math.min(remaining, slot.getMaxStackSize() - slot.getCount());
                if (add > 0) {
                    slot.grow(add);
                    remaining -= add;
                }
            }
        }
        for (int i = OUTPUT_START; i < INVENTORY_SIZE && remaining > 0; i++) {
            if (items.get(i).isEmpty()) {
                int add = Math.min(remaining, stack.getMaxStackSize());
                items.set(i, stack.copyWithCount(add));
                remaining -= add;
            }
        }
        return remaining < stack.getCount();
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
        return index == FEED_SLOT && FishPondCalculator.FeedTier.fromItemId(FishingItemHelper.itemId(stack)) != FishPondCalculator.FeedTier.NONE;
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
            if (slot >= OUTPUT_START && !hasAnyOutput()) {
                hasPendingGift = false;
                if (level instanceof ServerLevel sl) {
                    updateBlockState(sl);
                }
            }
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
        hasPendingGift = false;
        syncChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.hearthharvest.pond_core");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new PondCoreMenu(syncId, playerInventory, this, dataAccess);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, items);
            for (FishRecord rec : stockedFish) {
                ItemStack drop = FishingItemHelper.createCulinaryFish(rec);
                if (!drop.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                }
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        speciesId = input.getStringOr("SpeciesId", "");
        cycleProgress = input.getIntOr("CycleProgress", 0);
        cycleTotal = Math.max(1, input.getIntOr("CycleTotal", 1200));
        hasPendingGift = input.getBooleanOr("HasPendingGift", false);
        String rawOwner = input.getStringOr("OwnerUuid", "");
        if (!rawOwner.isBlank()) {
            try {
                ownerUuid = UUID.fromString(rawOwner);
            } catch (IllegalArgumentException ignored) {
                ownerUuid = null;
            }
        } else {
            ownerUuid = null;
        }
        stockedFish.clear();
        int count = input.getIntOr("StockedCount", 0);
        for (int i = 0; i < count; i++) {
            String sp = input.getStringOr("FishSpecies_" + i, speciesId);
            int len = input.getIntOr("FishLen_" + i, 30);
            FishGrade gr = FishGrade.fromName(input.getStringOr("FishGrade_" + i, "standard"));
            FishVariant va = FishVariant.fromName(input.getStringOr("FishVar_" + i, "normal"));
            String dim = input.getStringOr("FishDim_" + i, "minecraft:overworld");
            long day = input.getLongOr("FishDay_" + i, 0L);
            String catcher = input.getStringOr("FishCatcher_" + i, "");
            stockedFish.add(new FishRecord(sp, len, gr, va, dim, day, catcher));
        }
        int anchorCount = Math.min(8, Math.max(0, input.getIntOr("AnchorCount", 0)));
        List<BlockPos> anchors = new ArrayList<>(anchorCount);
        for (int i = 0; i < anchorCount; i++) {
            anchors.add(new BlockPos(
                input.getIntOr("AnchorX_" + i, 0),
                input.getIntOr("AnchorY_" + i, 0),
                input.getIntOr("AnchorZ_" + i, 0)
            ));
        }
        swimAnchorOffsets = List.copyOf(anchors);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
        output.putString("SpeciesId", speciesId);
        output.putInt("CycleProgress", cycleProgress);
        output.putInt("CycleTotal", cycleTotal);
        output.putBoolean("HasPendingGift", hasPendingGift);
        if (ownerUuid != null) {
            output.putString("OwnerUuid", ownerUuid.toString());
        }
        output.putInt("StockedCount", stockedFish.size());
        for (int i = 0; i < stockedFish.size(); i++) {
            FishRecord rec = stockedFish.get(i);
            output.putString("FishSpecies_" + i, rec.speciesId());
            output.putInt("FishLen_" + i, rec.lengthCm());
            output.putString("FishGrade_" + i, rec.grade().serializedName());
            output.putString("FishVar_" + i, rec.variant().serializedName());
            output.putString("FishDim_" + i, rec.dimensionId());
            output.putLong("FishDay_" + i, rec.caughtDay());
            output.putString("FishCatcher_" + i, rec.catcherName());
        }
        int anchorLimit = Math.min(8, swimAnchorOffsets.size());
        output.putInt("AnchorCount", anchorLimit);
        for (int i = 0; i < anchorLimit; i++) {
            BlockPos offset = swimAnchorOffsets.get(i);
            output.putInt("AnchorX_" + i, offset.getX());
            output.putInt("AnchorY_" + i, offset.getY());
            output.putInt("AnchorZ_" + i, offset.getZ());
        }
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

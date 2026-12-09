package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.AquariumTopology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * Multi-block Aquarium Tank block entity using {@link AquariumTopology} bounded BFS (up to 45 cells)
 * to elect a deterministic master controller, house live fish, and propagate luminous glow.
 */
public final class AquariumTankBlockEntity extends BlockEntity {
    public static final int MAX_CLUSTER_CELLS = 45;

    private final List<FishRecord> housedFish = new ArrayList<>();
    private String substrateItemId = "";
    private AquariumTopology.TankBounds bounds = new AquariumTopology.TankBounds(0, 0, 0, 0, 0, 0, 1, new AquariumTopology.Cell(0, 0, 0), 2);
    private boolean controller = true;

    public AquariumTankBlockEntity(BlockPos pos, BlockState state) {
        super(AquacultureRegistries.AQUARIUM_TANK, pos, state);
    }

    public boolean isController() {
        return controller;
    }

    public List<FishRecord> getHousedFish() {
        return List.copyOf(housedFish);
    }

    public AquariumTopology.TankBounds getBounds() {
        return bounds;
    }

    public String getSubstrateItemId() {
        return substrateItemId;
    }

    public void setSubstrateItemId(String itemId) {
        this.substrateItemId = itemId == null ? "" : itemId;
        syncChanged();
    }

    /** Returns true when {@code itemId} is a recognized decorative aquarium floor substrate. */
    public static boolean isDecorSubstrate(String itemId) {
        return switch (itemId == null ? "" : itemId) {
            case "minecraft:sand",
                 "minecraft:red_sand",
                 "minecraft:gravel",
                 "minecraft:seagrass",
                 "minecraft:kelp",
                 "minecraft:tube_coral_fan",
                 "minecraft:brain_coral_fan",
                 "minecraft:bubble_coral_fan",
                 "minecraft:fire_coral_fan",
                 "minecraft:horn_coral_fan",
                 "minecraft:amethyst_shard",
                 "minecraft:amethyst_cluster",
                 "minecraft:basalt",
                 "minecraft:end_stone" -> true;
            default -> false;
        };
    }

    /** Re-evaluates the connected tank cluster via bounded BFS and returns the master controller. */
    public AquariumTankBlockEntity resolveController(ServerLevel serverLevel) {
        Set<BlockPos> cluster = scanCluster(serverLevel, worldPosition);
        Set<AquariumTopology.Cell> cells = new HashSet<>(cluster.size());
        for (BlockPos p : cluster) {
            cells.add(new AquariumTopology.Cell(p.getX(), p.getY(), p.getZ()));
        }
        int visualCap = Math.max(2, HearthConfigLoader.current().fishing().aquariumMaxVisualFish());
        AquariumTopology.TankBounds nextBounds = AquariumTopology.analyzeConnectedCluster(cells, visualCap);
        BlockPos controllerPos = new BlockPos(
            nextBounds.controllerCell().x(),
            nextBounds.controllerCell().y(),
            nextBounds.controllerCell().z()
        );
        AquariumTankBlockEntity master = serverLevel.getBlockEntity(controllerPos) instanceof AquariumTankBlockEntity be
            ? be
            : this;

        for (BlockPos p : cluster) {
            if (serverLevel.getBlockEntity(p) instanceof AquariumTankBlockEntity member) {
                member.bounds = nextBounds;
                member.controller = p.equals(controllerPos);
                if (member != master && !member.housedFish.isEmpty()) {
                    master.housedFish.addAll(member.housedFish);
                    member.housedFish.clear();
                    member.syncChanged();
                }
            }
        }
        master.refreshClusterGlow(serverLevel, cluster);
        master.syncChanged();
        return master;
    }

    public boolean tryAddFish(ServerLevel serverLevel, FishRecord record) {
        if (record == null) {
            return false;
        }
        if (housedFish.size() >= bounds.maxFishCapacity()) {
            return false;
        }
        housedFish.add(record);
        refreshClusterGlow(serverLevel, scanCluster(serverLevel, worldPosition));
        syncChanged();
        return true;
    }

    public Optional<FishRecord> removeLastFish(ServerLevel serverLevel) {
        if (housedFish.isEmpty()) {
            return Optional.empty();
        }
        FishRecord removed = housedFish.removeLast();
        refreshClusterGlow(serverLevel, scanCluster(serverLevel, worldPosition));
        syncChanged();
        return Optional.of(removed);
    }

    private void refreshClusterGlow(ServerLevel serverLevel, Set<BlockPos> cluster) {
        boolean hasLuminousSpecies = false;
        boolean hasLuminousVariant = false;
        for (FishRecord rec : housedFish) {
            if (rec.variant().emitsGlow()) {
                hasLuminousVariant = true;
            }
            FishSpeciesDef def = FishSpeciesCatalog.byId(rec.speciesId()).orElse(null);
            if (def != null && def.luminousInTank()) {
                hasLuminousSpecies = true;
            }
        }
        boolean glowing = AquariumTopology.computeLightLevel(hasLuminousSpecies, hasLuminousVariant) > 0;
        for (BlockPos p : cluster) {
            BlockState s = serverLevel.getBlockState(p);
            if (s.hasProperty(AquariumTankBlock.GLOWING) && s.getValue(AquariumTankBlock.GLOWING) != glowing) {
                serverLevel.setBlock(p, s.setValue(AquariumTankBlock.GLOWING, glowing), Block.UPDATE_ALL);
            }
        }
    }

    private static Set<BlockPos> scanCluster(Level level, BlockPos start) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        visited.add(start.immutable());
        queue.add(start.immutable());
        while (!queue.isEmpty() && visited.size() < MAX_CLUSTER_CELLS) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (visited.size() >= MAX_CLUSTER_CELLS) {
                    break;
                }
                if (level.getBlockState(next).getBlock() instanceof AquariumTankBlock && visited.add(next.immutable())) {
                    queue.add(next.immutable());
                }
            }
        }
        return visited;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !housedFish.isEmpty()) {
            for (FishRecord rec : housedFish) {
                ItemStack drop = FishingItemHelper.createCulinaryFish(rec);
                if (!drop.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                }
            }
            housedFish.clear();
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
        substrateItemId = input.getStringOr("SubstrateItemId", "");
        controller = input.getBooleanOr("IsController", true);
        int minX = input.getIntOr("BoundMinX", worldPosition.getX());
        int minY = input.getIntOr("BoundMinY", worldPosition.getY());
        int minZ = input.getIntOr("BoundMinZ", worldPosition.getZ());
        int maxX = input.getIntOr("BoundMaxX", worldPosition.getX());
        int maxY = input.getIntOr("BoundMaxY", worldPosition.getY());
        int maxZ = input.getIntOr("BoundMaxZ", worldPosition.getZ());
        int cellCount = Math.max(1, input.getIntOr("BoundCells", 1));
        int maxCap = Math.max(2, input.getIntOr("BoundCap", 2));
        bounds = new AquariumTopology.TankBounds(minX, minY, minZ, maxX, maxY, maxZ, cellCount, new AquariumTopology.Cell(minX, minY, minZ), maxCap);
        housedFish.clear();
        int count = input.getIntOr("FishCount", 0);
        for (int i = 0; i < count; i++) {
            String sp = input.getStringOr("FishSpecies_" + i, "minecraft:cod");
            int len = input.getIntOr("FishLen_" + i, 30);
            FishGrade gr = FishGrade.fromName(input.getStringOr("FishGrade_" + i, "standard"));
            FishVariant va = FishVariant.fromName(input.getStringOr("FishVar_" + i, "normal"));
            String dim = input.getStringOr("FishDim_" + i, "minecraft:overworld");
            long day = input.getLongOr("FishDay_" + i, 0L);
            String catcher = input.getStringOr("FishCatcher_" + i, "");
            housedFish.add(new FishRecord(sp, len, gr, va, dim, day, catcher));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("SubstrateItemId", substrateItemId);
        output.putBoolean("IsController", controller);
        output.putInt("BoundMinX", bounds.minX());
        output.putInt("BoundMinY", bounds.minY());
        output.putInt("BoundMinZ", bounds.minZ());
        output.putInt("BoundMaxX", bounds.maxX());
        output.putInt("BoundMaxY", bounds.maxY());
        output.putInt("BoundMaxZ", bounds.maxZ());
        output.putInt("BoundCells", bounds.cellCount());
        output.putInt("BoundCap", bounds.maxFishCapacity());
        output.putInt("FishCount", housedFish.size());
        for (int i = 0; i < housedFish.size(); i++) {
            FishRecord rec = housedFish.get(i);
            output.putString("FishSpecies_" + i, rec.speciesId());
            output.putInt("FishLen_" + i, rec.lengthCm());
            output.putString("FishGrade_" + i, rec.grade().serializedName());
            output.putString("FishVar_" + i, rec.variant().serializedName());
            output.putString("FishDim_" + i, rec.dimensionId());
            output.putLong("FishDay_" + i, rec.caughtDay());
            output.putString("FishCatcher_" + i, rec.catcherName());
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

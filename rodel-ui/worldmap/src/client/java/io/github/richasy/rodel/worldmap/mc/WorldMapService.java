package io.github.richasy.rodel.worldmap.mc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.github.richasy.rodel.worldmap.ui.WorldMapElevationMath;
import io.github.richasy.rodel.worldmap.ui.WorldMapState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Client-side live world-map service owning explored 3D miniature chunk snapshots, budgeted
 * incremental chunk sampling, cutaway slice sampling, waypoints, and async disk persistence.
 */
public final class WorldMapService {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-WorldMap");
    private static final int FILE_MAGIC = 0x52574D31; // "RWM1"
    private static final short FILE_VERSION = 1;
    private static final int MAX_PERSISTED_CHUNKS = 2048;
    private static final int MAX_CHUNKS_PER_TICK = 4;
    private static final int[] WAYPOINT_PALETTE = {
        0xE85D4A, 0xE6B84C, 0x52B788, 0x4EA8DE, 0xB07AD8, 0xF0873E, 0x5AD2C8, 0xE66A9E
    };
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type WAYPOINT_LIST_TYPE = new TypeToken<List<StoredWaypoint>>() {}.getType();

    private record StoredWaypoint(String id, String name, int x, int y, int z, int colorRgb, boolean visible) {}

    /**
     * Aggregated terrain elevation snapshot around the player's horizontal position for vertical
     * medallion framing and airborne player-tether placement.
     */
    public record MedallionElevationSample(
        double targetAnchorY,
        double playerGroundTopY,
        double playerVisualTopY,
        boolean hasPlayerGround,
        int sampledColumns
    ) {}

    /**
     * Local terrain elevation beneath a world-space column.
     */
    public record ColumnElevation(double surfaceTopY, double visualTopY, boolean valid) {
        public static final ColumnElevation MISSING = new ColumnElevation(0.0, 0.0, false);
    }

    private static volatile WorldMapService instance;

    private final ConcurrentHashMap<Long, WorldMapChunkSnapshot> surfaceChunks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, WorldMapChunkSnapshot> cutawayChunks = new ConcurrentHashMap<>();
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RodelUI-WorldMap-IO");
        t.setDaemon(true);
        return t;
    });

    private final List<WorldMapState.WaypointEntry> waypoints = new ArrayList<>();
    private volatile String activeContextKey = "";
    private volatile byte activeDimensionKind = WorldMapMaterials.DIM_OVERWORLD;
    private volatile String activeDimensionName = "Overworld";
    private volatile String activeBiomeName = "";
    private volatile boolean undergroundDetected;
    private volatile boolean minimapHudEnabled = true;
    private volatile boolean surfaceDirtyForSave;
    private volatile long surfaceRevision;

    private volatile int activeCutawaySliceY = Integer.MIN_VALUE;
    private volatile long cutawayRevision;

    private int tickCounter;
    private int nearRingCursor;
    private int sweepRing = 2;
    private int sweepIndex;
    private int lastSweepCenterCx = Integer.MIN_VALUE;
    private int lastSweepCenterCz = Integer.MIN_VALUE;
    private long[] seeMoreCandidates = new long[0];
    private int seeMoreCursor;
    private int lastSeeMoreDiscoveryTick = -999;
    private volatile boolean seeMoreBridgeActive;

    private WorldMapService() {}

    public static WorldMapService get() {
        if (instance == null) {
            synchronized (WorldMapService.class) {
                if (instance == null) {
                    instance = new WorldMapService();
                }
            }
        }
        return instance;
    }

    public boolean isMinimapHudEnabled() {
        return minimapHudEnabled;
    }

    public boolean isSeeMoreActive() {
        return seeMoreBridgeActive;
    }

    public void setMinimapHudEnabled(boolean enabled) {
        this.minimapHudEnabled = enabled;
    }

    public void toggleMinimapHud() {
        this.minimapHudEnabled = !this.minimapHudEnabled;
    }

    public byte dimensionKind() {
        return activeDimensionKind;
    }

    public WorldMapState.DimensionKind stateDimensionKind() {
        return switch (activeDimensionKind) {
            case WorldMapMaterials.DIM_NETHER -> WorldMapState.DimensionKind.NETHER;
            case WorldMapMaterials.DIM_END -> WorldMapState.DimensionKind.END;
            default -> WorldMapState.DimensionKind.OVERWORLD;
        };
    }

    public String dimensionName() {
        return activeDimensionName;
    }

    public String biomeName() {
        return activeBiomeName;
    }

    public boolean isUndergroundDetected() {
        return undergroundDetected;
    }

    public int exploredChunkCount() {
        return surfaceChunks.size();
    }

    public boolean hasNeighborhood(int centerCx, int centerCz, int radius) {
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (!surfaceChunks.containsKey(WorldMapChunkSnapshot.chunkKey(centerCx + dx, centerCz + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    public long surfaceRevision() {
        return surfaceRevision;
    }

    public long cutawayRevision() {
        return cutawayRevision;
    }

    public Collection<WorldMapChunkSnapshot> surfaceSnapshots() {
        return surfaceChunks.values();
    }

    public @Nullable WorldMapChunkSnapshot surfaceChunk(int cx, int cz) {
        return surfaceChunks.get(WorldMapChunkSnapshot.chunkKey(cx, cz));
    }

    public @Nullable WorldMapChunkSnapshot cutawayChunk(int cx, int cz) {
        return cutawayChunks.get(WorldMapChunkSnapshot.chunkKey(cx, cz));
    }

    public Collection<WorldMapChunkSnapshot> cutawaySnapshots() {
        return cutawayChunks.values();
    }

    public synchronized List<WorldMapState.WaypointEntry> waypoints() {
        return List.copyOf(waypoints);
    }

    public synchronized WorldMapState.WaypointEntry addWaypoint(String rawName, int x, int y, int z) {
        String name = (rawName == null || rawName.isBlank())
            ? ("Pin " + (waypoints.size() + 1))
            : rawName.trim();
        int color = WAYPOINT_PALETTE[Math.abs((waypoints.size() * 3 + x * 7 + z * 13)) % WAYPOINT_PALETTE.length];
        WorldMapState.WaypointEntry entry = new WorldMapState.WaypointEntry(
            UUID.randomUUID().toString(),
            name,
            x,
            y,
            z,
            color,
            true
        );
        waypoints.add(entry);
        saveWaypointsAsync(activeContextKey, List.copyOf(waypoints));
        return entry;
    }

    public synchronized void deleteWaypoint(String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        if (waypoints.removeIf(w -> w.id().equals(id))) {
            saveWaypointsAsync(activeContextKey, List.copyOf(waypoints));
        }
    }

    public synchronized void toggleWaypointVisibility(String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        for (int i = 0; i < waypoints.size(); i++) {
            WorldMapState.WaypointEntry w = waypoints.get(i);
            if (w.id().equals(id)) {
                waypoints.set(i, new WorldMapState.WaypointEntry(
                    w.id(), w.name(), w.x(), w.y(), w.z(), w.colorRgb(), !w.visible()
                ));
                saveWaypointsAsync(activeContextKey, List.copyOf(waypoints));
                return;
            }
        }
    }

    /**
     * Looks up the best known visual terrain elevation at world {@code (wx, wz)} so 3D waypoint
     * beacons and focus targets perch neatly on top of explored terrain.
     */
    public int estimateTerrainHeight(int wx, int wz, int fallbackY) {
        WorldMapChunkSnapshot snap = surfaceChunks.get(WorldMapChunkSnapshot.chunkKey(wx >> 4, wz >> 4));
        if (snap == null) {
            return fallbackY;
        }
        int h = snap.highestVisualY(wx & 15, wz & 15);
        return h != WorldMapChunkSnapshot.NO_HEIGHT ? h + 1 : fallbackY;
    }

    /**
     * Samples terrain surface elevations across the circular minimap medallion footprint around
     * {@code (centerX, centerZ)} so the 3D miniature island stays anchored to actual ground
     * regardless of how high the player flies in Creative mode.
     */
    public MedallionElevationSample sampleMedallionElevation(
        double centerX,
        double centerZ,
        double radiusBlocks,
        boolean cutaway,
        int sliceY,
        double playerY
    ) {
        int cx = (int) Math.floor(centerX);
        int cz = (int) Math.floor(centerZ);
        int r = Math.max(4, (int) Math.ceil(radiusBlocks));
        int rSq = r * r;
        int step = 2;

        int[] openFloorYs = new int[256];
        int openCount = 0;
        int[] allYs = new int[256];
        int allCount = 0;

        for (int dz = -r; dz <= r; dz += step) {
            for (int dx = -r; dx <= r; dx += step) {
                if (dx * dx + dz * dz > rSq) {
                    continue;
                }
                int wx = cx + dx;
                int wz = cz + dz;
                WorldMapChunkSnapshot snap = lookupSnapshot(wx >> 4, wz >> 4, cutaway);
                if (snap == null) {
                    continue;
                }
                int lx = wx & 15;
                int lz = wz & 15;
                int surfaceTop = columnSurfaceTopY(snap, lx, lz);
                if (surfaceTop == WorldMapChunkSnapshot.NO_HEIGHT) {
                    continue;
                }
                if (allCount < allYs.length) {
                    allYs[allCount++] = surfaceTop;
                }
                if (!cutaway || snap.groundMat(lx, lz) != WorldMapChunkSnapshot.MAT_CUTAWAY_CAP) {
                    if (openCount < openFloorYs.length) {
                        openFloorYs[openCount++] = surfaceTop;
                    }
                }
            }
        }

        ColumnElevation playerCol = sampleColumnElevation(centerX, centerZ, cutaway);
        int[] chosen = openCount > 0 ? openFloorYs : allYs;
        int chosenCount = openCount > 0 ? openCount : allCount;
        double targetAnchorY = WorldMapElevationMath.computeMedallionAnchorY(
            chosen,
            chosenCount,
            playerCol.surfaceTopY(),
            playerCol.valid(),
            cutaway,
            sliceY,
            playerY
        );
        return new MedallionElevationSample(
            targetAnchorY,
            playerCol.surfaceTopY(),
            playerCol.visualTopY(),
            playerCol.valid(),
            chosenCount
        );
    }

    /**
     * Samples terrain elevation around the fullscreen 3D map horizontal focus point so flying high
     * or panning between oceans and mountain peaks keeps the terrain centered in the camera view.
     */
    public double estimateFocusTerrainY(
        double focusX,
        double focusZ,
        boolean cutaway,
        int sliceY,
        double fallbackY
    ) {
        int cx = (int) Math.floor(focusX);
        int cz = (int) Math.floor(focusZ);
        int[] openFloorYs = new int[121];
        int openCount = 0;
        int[] allYs = new int[121];
        int allCount = 0;

        for (int dz = -10; dz <= 10; dz += 2) {
            for (int dx = -10; dx <= 10; dx += 2) {
                int wx = cx + dx;
                int wz = cz + dz;
                WorldMapChunkSnapshot snap = lookupSnapshot(wx >> 4, wz >> 4, cutaway);
                if (snap == null) {
                    continue;
                }
                int lx = wx & 15;
                int lz = wz & 15;
                int surfaceTop = columnSurfaceTopY(snap, lx, lz);
                if (surfaceTop == WorldMapChunkSnapshot.NO_HEIGHT) {
                    continue;
                }
                if (allCount < allYs.length) {
                    allYs[allCount++] = surfaceTop;
                }
                if (!cutaway || snap.groundMat(lx, lz) != WorldMapChunkSnapshot.MAT_CUTAWAY_CAP) {
                    if (openCount < openFloorYs.length) {
                        openFloorYs[openCount++] = surfaceTop;
                    }
                }
            }
        }

        ColumnElevation center = sampleColumnElevation(focusX, focusZ, cutaway);
        int[] chosen = openCount > 0 ? openFloorYs : allYs;
        int chosenCount = openCount > 0 ? openCount : allCount;
        return WorldMapElevationMath.computeFullscreenFocusY(
            chosen,
            chosenCount,
            center.surfaceTopY(),
            center.valid(),
            cutaway,
            sliceY,
            fallbackY
        );
    }

    /**
     * Samples the terrain surface and visual canopy top directly beneath {@code (worldX, worldZ)},
     * probing the immediate 3x3 column ring if the exact block column is empty or a cutaway cap.
     */
    public ColumnElevation sampleColumnElevation(double worldX, double worldZ, boolean cutaway) {
        int bx = (int) Math.floor(worldX);
        int bz = (int) Math.floor(worldZ);
        ColumnElevation exact = readColumn(bx, bz, cutaway, true);
        if (exact.valid()) {
            return exact;
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                ColumnElevation near = readColumn(bx + dx, bz + dz, cutaway, true);
                if (near.valid()) {
                    return near;
                }
            }
        }
        return cutaway ? readColumn(bx, bz, true, false) : ColumnElevation.MISSING;
    }

    private ColumnElevation readColumn(int wx, int wz, boolean cutaway, boolean skipCutawayCap) {
        WorldMapChunkSnapshot snap = lookupSnapshot(wx >> 4, wz >> 4, cutaway);
        if (snap == null) {
            return ColumnElevation.MISSING;
        }
        int lx = wx & 15;
        int lz = wz & 15;
        if (cutaway && skipCutawayCap && snap.groundMat(lx, lz) == WorldMapChunkSnapshot.MAT_CUTAWAY_CAP) {
            return ColumnElevation.MISSING;
        }
        int surfaceTop = columnSurfaceTopY(snap, lx, lz);
        if (surfaceTop == WorldMapChunkSnapshot.NO_HEIGHT) {
            return ColumnElevation.MISSING;
        }
        int visual = snap.highestVisualY(lx, lz);
        int visualTop = visual != WorldMapChunkSnapshot.NO_HEIGHT ? (visual + 1) : surfaceTop;
        return new ColumnElevation(surfaceTop, Math.max(surfaceTop, visualTop), true);
    }

    private @Nullable WorldMapChunkSnapshot lookupSnapshot(int cx, int cz, boolean cutaway) {
        long key = WorldMapChunkSnapshot.chunkKey(cx, cz);
        if (cutaway) {
            WorldMapChunkSnapshot cut = cutawayChunks.get(key);
            if (cut != null) {
                return cut;
            }
        }
        return surfaceChunks.get(key);
    }

    private static int columnSurfaceTopY(WorldMapChunkSnapshot snap, int lx, int lz) {
        int gy = snap.groundY(lx, lz);
        int wy = snap.waterY(lx, lz);
        int best = gy;
        if (wy != WorldMapChunkSnapshot.NO_HEIGHT && (best == WorldMapChunkSnapshot.NO_HEIGHT || wy > best)) {
            best = wy;
        }
        return best != WorldMapChunkSnapshot.NO_HEIGHT ? (best + 1) : WorldMapChunkSnapshot.NO_HEIGHT;
    }

    /**
     * Called every client tick to maintain live real-time chunk snapshots around the player with a
     * strict per-tick CPU budget.
     */
    public void tick(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        String contextKey = resolveContextKey(mc, level);
        if (!contextKey.equals(activeContextKey)) {
            switchContext(contextKey, level);
        }

        tickCounter++;
        int playerX = player.getBlockX();
        int playerY = player.getBlockY();
        int playerZ = player.getBlockZ();
        int centerCx = playerX >> 4;
        int centerCz = playerZ >> 4;

        // Refresh biome & underground status every 5 ticks (~4 Hz).
        if (tickCounter % 5 == 0 || activeBiomeName.isEmpty()) {
            activeBiomeName = resolveBiomeDisplayName(level, player.blockPosition());
            undergroundDetected = WorldMapChunkSampler.detectUnderground(level, playerX, playerY, playerZ);
        }

        int sampled = 0;

        // 0. Prioritize any unmapped chunk in the player's immediate 3x3 neighborhood first so the
        // live corner 3D medallion fills completely as soon as chunks stream in from the server.
        for (int dz = -1; dz <= 1 && sampled < MAX_CHUNKS_PER_TICK; dz++) {
            for (int dx = -1; dx <= 1 && sampled < MAX_CHUNKS_PER_TICK; dx++) {
                int cx = centerCx + dx;
                int cz = centerCz + dz;
                if (!surfaceChunks.containsKey(WorldMapChunkSnapshot.chunkKey(cx, cz))) {
                    if (sampleSurfaceChunkNow(level, cx, cz, playerY)) {
                        sampled++;
                    }
                }
            }
        }

        // 1. Always keep the player's own 3x3 chunk neighborhood fresh in real time (1..2 chunks/tick).
        int nearChecks = 2;
        for (int i = 0; i < nearChecks && sampled < MAX_CHUNKS_PER_TICK; i++) {
            int slot = (nearRingCursor++) % 9;
            int dx = (slot % 3) - 1;
            int dz = (slot / 3) - 1;
            if (sampleSurfaceChunkNow(level, centerCx + dx, centerCz + dz, playerY)) {
                sampled++;
            }
        }

        // 2. Ring-sweep outward across loaded chunks up to effective render distance.
        if (centerCx != lastSweepCenterCx || centerCz != lastSweepCenterCz) {
            lastSweepCenterCx = centerCx;
            lastSweepCenterCz = centerCz;
            sweepRing = 2;
            sweepIndex = 0;
        }
        int maxRing = Math.max(3, Math.min(14, mc.options.getEffectiveRenderDistance()));
        int attempts = 0;
        while (sampled < MAX_CHUNKS_PER_TICK && attempts < 16) {
            attempts++;
            int perimeter = sweepRing * 8;
            int idx = sweepIndex++;
            if (sweepIndex >= perimeter) {
                sweepIndex = 0;
                sweepRing++;
                if (sweepRing > maxRing) {
                    sweepRing = 2;
                }
            }
            int[] off = ringOffset(sweepRing, idx);
            int cx = centerCx + off[0];
            int cz = centerCz + off[1];
            long key = WorldMapChunkSnapshot.chunkKey(cx, cz);
            // Prioritize unexplored chunks; revisit already-mapped far chunks periodically.
            if (!surfaceChunks.containsKey(key) || (tickCounter % 8 == 0)) {
                if (sampleSurfaceChunkNow(level, cx, cz, playerY)) {
                    sampled++;
                }
            }
        }

        // 3. Soft-dependency SeeMore pure-Vulkan LOD bridge: progressively expand explored and
        // Anvil-imported terrain far beyond vanilla render distance (up to +/-48 chunks).
        boolean smConnected = SeeMoreWorldMapBridge.isConnected();
        seeMoreBridgeActive = smConnected;
        if (smConnected) {
            if (seeMoreCandidates.length == 0
                || seeMoreCursor >= seeMoreCandidates.length
                || (tickCounter - lastSeeMoreDiscoveryTick) >= 120) {
                seeMoreCandidates = SeeMoreWorldMapBridge.discoverCandidateChunks(centerCx, centerCz, 48, 2048);
                seeMoreCursor = 0;
                lastSeeMoreDiscoveryTick = tickCounter;
            }
            int smBudget = 2;
            int smChecked = 0;
            while (seeMoreCursor < seeMoreCandidates.length && smBudget > 0 && smChecked < 16) {
                long chunkKey = seeMoreCandidates[seeMoreCursor++];
                smChecked++;
                if (surfaceChunks.containsKey(chunkKey)) {
                    continue;
                }
                int scx = (int) (chunkKey >> 32);
                int scz = (int) chunkKey;
                WorldMapChunkSnapshot smSnap = SeeMoreWorldMapBridge.sampleSurfaceChunk(
                    scx, scz, activeDimensionKind, level.getMinY(), level.getMaxY()
                );
                if (smSnap != null && !smSnap.isEmpty()) {
                    surfaceChunks.put(chunkKey, smSnap);
                    surfaceRevision++;
                    smBudget--;
                }
            }
        }

        // Periodic background checkpoint save every ~60 seconds when new chunks arrived.
        if (surfaceDirtyForSave && tickCounter % 1200 == 0) {
            saveSurfaceAsync();
        }
    }

    /**
     * Immediately warms the nearby 5x5 chunks synchronously (used when opening the fullscreen map
     * or inside automated tests so the first rendered frame is already populated).
     */
    public void warmAroundPlayer(Minecraft mc, int radiusChunks) {
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        String contextKey = resolveContextKey(mc, level);
        if (!contextKey.equals(activeContextKey)) {
            switchContext(contextKey, level);
        }
        activeBiomeName = resolveBiomeDisplayName(level, player.blockPosition());
        undergroundDetected = WorldMapChunkSampler.detectUnderground(level, player.getBlockX(), player.getBlockY(), player.getBlockZ());
        int cx0 = player.getBlockX() >> 4;
        int cz0 = player.getBlockZ() >> 4;
        int py = player.getBlockY();
        int r = Math.max(1, Math.min(8, radiusChunks));
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                sampleSurfaceChunkNow(level, cx0 + dx, cz0 + dz, py);
            }
        }
    }

    /**
     * Incrementally populates cutaway chunk snapshots around {@code (focusCx, focusCz)} at
     * {@code sliceY}. Rebuilds cleanly whenever {@code sliceY} changes.
     */
    public void updateCutawayWindow(Minecraft mc, int focusCx, int focusCz, int sliceY, int radiusChunks, int budget) {
        if (mc == null || mc.level == null) {
            return;
        }
        if (sliceY != activeCutawaySliceY) {
            activeCutawaySliceY = sliceY;
            cutawayChunks.clear();
            cutawayRevision++;
        }
        ClientLevel level = mc.level;
        int r = Math.max(1, Math.min(7, radiusChunks));
        int sampled = 0;
        for (int ring = 0; ring <= r && sampled < budget; ring++) {
            int count = ring == 0 ? 1 : ring * 8;
            for (int i = 0; i < count && sampled < budget; i++) {
                int[] off = ring == 0 ? new int[]{0, 0} : ringOffset(ring, i);
                int cx = focusCx + off[0];
                int cz = focusCz + off[1];
                long key = WorldMapChunkSnapshot.chunkKey(cx, cz);
                if (cutawayChunks.containsKey(key)) {
                    continue;
                }
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                WorldMapChunkSnapshot snap;
                if (chunk != null && !chunk.isEmpty()) {
                    snap = WorldMapChunkSampler.sampleCutaway(level, chunk, sliceY);
                } else if (seeMoreBridgeActive) {
                    snap = SeeMoreWorldMapBridge.sampleCutawayChunk(cx, cz, activeDimensionKind, sliceY, level.getMinY());
                    if (snap == null) {
                        continue;
                    }
                } else {
                    continue;
                }
                cutawayChunks.put(key, snap);
                cutawayRevision++;
                sampled++;
            }
        }
    }

    public void onDisconnect() {
        if (surfaceDirtyForSave && !activeContextKey.isEmpty()) {
            saveSurfaceAsync();
        }
        activeContextKey = "";
        surfaceChunks.clear();
        cutawayChunks.clear();
        activeCutawaySliceY = Integer.MIN_VALUE;
        seeMoreCandidates = new long[0];
        seeMoreCursor = 0;
        seeMoreBridgeActive = false;
        synchronized (this) {
            waypoints.clear();
        }
        WorldMapRenderer.get().invalidateAllChunks();
    }

    public void onClientStopping() {
        if (surfaceDirtyForSave && !activeContextKey.isEmpty()) {
            saveSurfaceSync(activeContextKey, List.copyOf(surfaceChunks.values()));
            surfaceDirtyForSave = false;
        }
        ioExecutor.shutdownNow();
    }

    private boolean sampleSurfaceChunkNow(ClientLevel level, int cx, int cz, int playerY) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (chunk == null || chunk.isEmpty()) {
            if (seeMoreBridgeActive && !surfaceChunks.containsKey(WorldMapChunkSnapshot.chunkKey(cx, cz))) {
                WorldMapChunkSnapshot smSnap = SeeMoreWorldMapBridge.sampleSurfaceChunk(
                    cx, cz, activeDimensionKind, level.getMinY(), level.getMaxY()
                );
                if (smSnap != null && !smSnap.isEmpty()) {
                    surfaceChunks.put(WorldMapChunkSnapshot.chunkKey(cx, cz), smSnap);
                    surfaceRevision++;
                    return true;
                }
            }
            return false;
        }
        WorldMapChunkSnapshot next = WorldMapChunkSampler.sampleSurface(level, chunk, playerY);
        if (next.isEmpty()) {
            return false;
        }
        long key = WorldMapChunkSnapshot.chunkKey(cx, cz);
        WorldMapChunkSnapshot prev = surfaceChunks.get(key);
        if (prev != null && prev.contentHash() == next.contentHash()) {
            return true;
        }
        surfaceChunks.put(key, next);
        surfaceRevision++;
        surfaceDirtyForSave = true;
        return true;
    }

    private void switchContext(String nextKey, ClientLevel level) {
        if (surfaceDirtyForSave && !activeContextKey.isEmpty()) {
            saveSurfaceAsync();
        }
        activeContextKey = nextKey;
        activeDimensionKind = WorldMapChunkSampler.resolveDimensionKind(level);
        activeDimensionName = resolveDimensionDisplayName(activeDimensionKind, level);
        activeBiomeName = "";
        surfaceChunks.clear();
        cutawayChunks.clear();
        activeCutawaySliceY = Integer.MIN_VALUE;
        synchronized (this) {
            waypoints.clear();
        }
        surfaceDirtyForSave = false;
        surfaceRevision++;
        cutawayRevision++;
        sweepRing = 2;
        sweepIndex = 0;
        lastSweepCenterCx = Integer.MIN_VALUE;
        lastSweepCenterCz = Integer.MIN_VALUE;
        seeMoreCandidates = new long[0];
        seeMoreCursor = 0;
        lastSeeMoreDiscoveryTick = -999;
        WorldMapRenderer.get().invalidateAllChunks();
        loadContextAsync(nextKey);
    }

    private void loadContextAsync(String contextKey) {
        if (contextKey.isEmpty()) {
            return;
        }
        ioExecutor.execute(() -> {
            Path dir = contextDirectory(contextKey);
            Path chunksFile = dir.resolve("chunks.rwm");
            if (Files.isRegularFile(chunksFile)) {
                try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(chunksFile))))) {
                    if (in.readInt() == FILE_MAGIC && in.readShort() == FILE_VERSION) {
                        int count = Math.min(MAX_PERSISTED_CHUNKS, Math.max(0, in.readInt()));
                        List<WorldMapChunkSnapshot> loaded = new ArrayList<>(count);
                        for (int i = 0; i < count; i++) {
                            loaded.add(WorldMapChunkSnapshot.readFrom(in));
                        }
                        if (contextKey.equals(activeContextKey)) {
                            for (WorldMapChunkSnapshot snap : loaded) {
                                surfaceChunks.putIfAbsent(WorldMapChunkSnapshot.chunkKey(snap.chunkX(), snap.chunkZ()), snap);
                            }
                            surfaceRevision++;
                        }
                    }
                } catch (IOException e) {
                    LOGGER.debug("Skipping world-map cache load for {}: {}", contextKey, e.getMessage());
                }
            }

            Path wpFile = dir.resolve("waypoints.json");
            if (Files.isRegularFile(wpFile)) {
                try {
                    String json = Files.readString(wpFile, StandardCharsets.UTF_8);
                    List<StoredWaypoint> stored = GSON.fromJson(json, WAYPOINT_LIST_TYPE);
                    if (stored != null && contextKey.equals(activeContextKey)) {
                        synchronized (this) {
                            if (waypoints.isEmpty()) {
                                for (StoredWaypoint sw : stored) {
                                    if (sw != null) {
                                        waypoints.add(new WorldMapState.WaypointEntry(
                                            sw.id(), sw.name(), sw.x(), sw.y(), sw.z(), sw.colorRgb(), sw.visible()
                                        ));
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.debug("Skipping world-map waypoint load for {}: {}", contextKey, e.getMessage());
                }
            }
        });
    }

    private void saveSurfaceAsync() {
        String key = activeContextKey;
        if (key.isEmpty()) {
            return;
        }
        surfaceDirtyForSave = false;
        List<WorldMapChunkSnapshot> snapshot = new ArrayList<>(surfaceChunks.values());
        ioExecutor.execute(() -> saveSurfaceSync(key, snapshot));
    }

    private void saveSurfaceSync(String contextKey, List<WorldMapChunkSnapshot> chunks) {
        if (contextKey.isEmpty() || chunks.isEmpty()) {
            return;
        }
        Path dir = contextDirectory(contextKey);
        Path target = dir.resolve("chunks.rwm");
        Path tmp = dir.resolve("chunks.rwm.tmp");
        try {
            Files.createDirectories(dir);
            int count = Math.min(MAX_PERSISTED_CHUNKS, chunks.size());
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                out.writeInt(FILE_MAGIC);
                out.writeShort(FILE_VERSION);
                out.writeInt(count);
                for (int i = 0; i < count; i++) {
                    chunks.get(i).writeTo(out);
                }
            }
            atomicMove(tmp, target);
        } catch (IOException e) {
            LOGGER.debug("Failed saving world-map chunks for {}: {}", contextKey, e.getMessage());
        }
    }

    private void saveWaypointsAsync(String contextKey, List<WorldMapState.WaypointEntry> list) {
        if (contextKey.isEmpty()) {
            return;
        }
        ioExecutor.execute(() -> {
            Path dir = contextDirectory(contextKey);
            Path target = dir.resolve("waypoints.json");
            Path tmp = dir.resolve("waypoints.json.tmp");
            try {
                Files.createDirectories(dir);
                List<StoredWaypoint> out = new ArrayList<>(list.size());
                for (WorldMapState.WaypointEntry wp : list) {
                    out.add(new StoredWaypoint(wp.id(), wp.name(), wp.x(), wp.y(), wp.z(), wp.colorRgb(), wp.visible()));
                }
                Files.writeString(tmp, GSON.toJson(out), StandardCharsets.UTF_8);
                atomicMove(tmp, target);
            } catch (IOException e) {
                LOGGER.debug("Failed saving world-map waypoints for {}: {}", contextKey, e.getMessage());
            }
        });
    }

    private static void atomicMove(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Path contextDirectory(String contextKey) {
        Path root = FabricLoader.getInstance().getConfigDir().resolve("rodel-worldmap");
        return root.resolve(sha256Short(contextKey));
    }

    private static String resolveContextKey(Minecraft mc, ClientLevel level) {
        String worldId;
        if (mc.hasSingleplayerServer()) {
            IntegratedServer srv = mc.getSingleplayerServer();
            if (srv != null) {
                Path p = srv.getWorldPath(LevelResource.ROOT).normalize();
                String dirName = p.getFileName() != null ? p.getFileName().toString() : p.toString();
                // Include world seed fingerprint so in-place rerolls (e.g. WorldReroll) with the
                // same folder/level name never mix stale cached chunks or waypoints.
                long seed = srv.overworld() != null ? srv.overworld().getSeed() : 0L;
                String seedTag = Long.toUnsignedString(seed ^ (seed >>> 32), 16);
                worldId = "sp:" + dirName + "_" + seedTag;
            } else {
                worldId = "sp:unknown";
            }
        } else {
            ServerData sd = mc.getCurrentServer();
            worldId = sd != null ? ("mp:" + sd.ip) : "mp:unknown";
        }
        return worldId + "|" + level.dimension().identifier();
    }

    private static String resolveDimensionDisplayName(byte dimKind, ClientLevel level) {
        return switch (dimKind) {
            case WorldMapMaterials.DIM_NETHER -> Component.translatable("rodel_worldmap.dim.nether").getString();
            case WorldMapMaterials.DIM_END -> Component.translatable("rodel_worldmap.dim.end").getString();
            default -> {
                String path = level.dimension().identifier().getPath();
                if ("overworld".equals(path)) {
                    yield Component.translatable("rodel_worldmap.dim.overworld").getString();
                }
                yield path;
            }
        };
    }

    private static String resolveBiomeDisplayName(ClientLevel level, BlockPos pos) {
        return level.getBiome(pos)
            .unwrapKey()
            .map(key -> {
                String transKey = "biome." + key.identifier().getNamespace() + "." + key.identifier().getPath();
                Component c = Component.translatable(transKey);
                String s = c.getString();
                return s.equals(transKey) ? key.identifier().getPath().replace('_', ' ') : s;
            })
            .orElse("");
    }

    private static int[] ringOffset(int ring, int index) {
        int side = ring * 2;
        int edge = index / side;
        int step = index % side;
        return switch (edge) {
            case 0 -> new int[]{-ring + step, -ring};
            case 1 -> new int[]{ring, -ring + step};
            case 2 -> new int[]{ring - step, ring};
            default -> new int[]{-ring, ring - step};
        };
    }

    private static String sha256Short(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 10);
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}

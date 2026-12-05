package io.github.richasy.seemore.fabric.ingest;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.pipeline.LodPipelineScheduler;
import io.github.richasy.seemore.core.storage.CompressionCodec;
import io.github.richasy.seemore.core.storage.RegionStorageEngine;
import io.github.richasy.seemore.core.voxel.LodWorld;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.core.voxel.VoxelData;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import io.github.richasy.seemore.fabric.config.SeeMoreConfig;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Coordinates world-scoped chunk ingestion, async MIP/greedy meshing, and crash-safe {@code .smr}
 * disk persistence between Minecraft 26.3's {@link ClientLevel} and SeeMore's pure-Vulkan renderer.
 */
public final class ChunkIngestionService implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-Ingest");
    private static final int FLUSH_INTERVAL_TICKS = 100;
    private static final int BLOCK_EDIT_DEBOUNCE_TICKS = 10;
    private static final int LIGHT_SETTLE_DELAY_TICKS = 3;
    private static final int MAX_SNAPSHOTS_PER_TICK = 16;

    private final SeeMoreConfig config;
    private volatile WorldSession activeSession;
    private final Long2IntOpenHashMap pendingChunkLoads = new Long2IntOpenHashMap();
    private final LongOpenHashSet dirtyChunksForEdit = new LongOpenHashSet();
    private int tickCounter;

    public ChunkIngestionService(SeeMoreConfig config) {
        this.config = config;
    }

    public MaterialPalette activePalette() {
        WorldSession s = activeSession;
        return s != null ? s.palette : null;
    }

    public int residentSectionCount() {
        WorldSession s = activeSession;
        return s != null ? s.lodWorld.residentSectionCount() : 0;
    }

    public long offHeapAllocatedBytes() {
        WorldSession s = activeSession;
        return s != null ? s.lodWorld.offHeapAllocatedBytes() : 0L;
    }

    public int pendingIngestJobs() {
        WorldSession s = activeSession;
        int deferred;
        synchronized (pendingChunkLoads) {
            deferred = pendingChunkLoads.size();
        }
        return deferred + (s != null ? s.pendingIngestJobs.get() : 0);
    }

    public int pendingMeshJobs() {
        WorldSession s = activeSession;
        return s != null ? s.scheduler.pendingMeshJobs() + s.scheduler.pendingMipJobs() : 0;
    }

    public int ingestedChunkCount() {
        WorldSession s = activeSession;
        return s != null ? s.ingestedChunks.get() : 0;
    }

    public int hydratedSectionCount() {
        WorldSession s = activeSession;
        return s != null ? s.hydratedSections.get() : 0;
    }

    public boolean isHydrationComplete() {
        WorldSession s = activeSession;
        return s == null || s.hydrationComplete.get();
    }

    public boolean isImportingAnvil() {
        WorldSession s = activeSession;
        return s != null && s.importingAnvil.get();
    }

    public Path activeCacheDir() {
        WorldSession s = activeSession;
        return s != null ? s.storage.rootDir() : null;
    }

    public void ensureSessionForLevel(Minecraft mc, ClientLevel level) {
        if (!SeeMoreVulkanBridge.isActive() || level == null) {
            return;
        }
        String key = computeSessionKey(mc, level);
        WorldSession existing = activeSession;
        if (existing != null && existing.sessionKey.equals(key)) {
            return;
        }
        closeActiveSession();

        Path cacheRoot = resolveCacheDir(mc, level);
        boolean hasSkyLight = level.dimensionType().hasSkyLight();
        WorldSession session = new WorldSession(key, cacheRoot, config, config.diskPersistenceEnabled(), hasSkyLight);
        activeSession = session;
        LOGGER.info("Started SeeMore LOD session '{}' (cache={})", key, cacheRoot);

        if (config.diskPersistenceEnabled()) {
            session.storageExecutor.execute(() -> hydrateFromDisk(session));
        } else {
            session.hydrationComplete.set(true);
        }
        sweepLoadedChunks(level, session);
        if (config.autoImportAnvilOnJoin() && mc.getSingleplayerServer() != null) {
            importActiveWorldAnvilAsync(mc, level, config.lodRenderDistanceChunks());
        }
    }

    /**
     * Triggers an asynchronous read-only Anvil ({@code region/r.*.mca}) import for the active
     * singleplayer world and dimension within {@code maxRadiusChunks} of the player.
     */
    public CompletableFuture<AnvilWorldImporter.ImportResult> importActiveWorldAnvilAsync(
            Minecraft mc, ClientLevel level, int maxRadiusChunks) {
        WorldSession session = activeSession;
        IntegratedServer server = mc != null ? mc.getSingleplayerServer() : null;
        if (session == null || session.closed || server == null || level == null) {
            return CompletableFuture.completedFuture(new AnvilWorldImporter.ImportResult(0, 0, 0, 0, 0L, true));
        }
        if (!session.importingAnvil.compareAndSet(false, true)) {
            return CompletableFuture.completedFuture(new AnvilWorldImporter.ImportResult(0, 0, 0, 0, 0L, true));
        }
        Path worldRoot = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path dimRoot = DimensionType.getStorageFolder(level.dimension(), worldRoot);
        Path regionDir = dimRoot.resolve("region");
        // Center Anvil imports on the active camera (supports detached Freecam cameras cleanly)
        int centerCx;
        int centerCz;
        if (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
            var camPos = mc.gameRenderer.mainCamera().position();
            centerCx = ((int) Math.floor(camPos.x)) >> 4;
            centerCz = ((int) Math.floor(camPos.z)) >> 4;
        } else if (mc.player != null) {
            centerCx = mc.player.chunkPosition().x();
            centerCz = mc.player.chunkPosition().z();
        } else {
            centerCx = 0;
            centerCz = 0;
        }
        boolean hasSkyLight = level.dimensionType().hasSkyLight();
        Registry<Biome> biomeRegistry = level.registryAccess().lookupOrThrow(Registries.BIOME);
        int workers = Math.max(1, Math.min(4, config.meshWorkerThreads()));

        CompletableFuture<AnvilWorldImporter.ImportResult> future = new CompletableFuture<>();
        Thread t = new Thread(
                () -> {
                    try {
                        AnvilWorldImporter.ImportResult res = AnvilWorldImporter.importRegionDirectory(
                                regionDir,
                                centerCx,
                                centerCz,
                                maxRadiusChunks,
                                hasSkyLight,
                                biomeRegistry,
                                session.extractor,
                                session.lodWorld,
                                session.scheduler,
                                session.dirtyDiskKeys,
                                session.cancelImport,
                                workers);
                        session.ingestedChunks.addAndGet(res.chunksImported());
                        future.complete(res);
                    } catch (Throwable ex) {
                        LOGGER.error("Anvil import failed for {}", regionDir, ex);
                        future.completeExceptionally(ex);
                    } finally {
                        session.importingAnvil.set(false);
                    }
                },
                "SeeMore-AnvilCoord");
        t.setDaemon(true);
        t.start();
        return future;
    }

    public void onChunkLoaded(ClientLevel level, LevelChunk chunk) {
        if (!SeeMoreVulkanBridge.isActive() || !config.enabled() || level == null || chunk == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ensureSessionForLevel(mc, level);
        WorldSession session = activeSession;
        if (session == null || session.closed) {
            return;
        }
        // Defer snapshot capture by a few client ticks so ClientPacketListener.applyLightData
        // and ClientLevel.pollLightUpdates finish populating the chunk's sky/block DataLayers.
        long packed = chunk.getPos().pack();
        synchronized (pendingChunkLoads) {
            pendingChunkLoads.put(packed, tickCounter + LIGHT_SETTLE_DELAY_TICKS);
        }
    }

    private void dispatchChunkSnapshot(ClientLevel level, WorldSession session, LevelChunk chunk) {
        ChunkSnapshot snapshot = captureSnapshot(level, chunk);
        if (snapshot == null) {
            return;
        }
        session.pendingIngestJobs.incrementAndGet();
        session.ingestExecutor.execute(() -> {
            try {
                if (!session.closed) {
                    ingestSnapshot(session, snapshot);
                }
            } catch (Throwable t) {
                LOGGER.error("Failed ingesting chunk ({}, {})", snapshot.chunkX, snapshot.chunkZ, t);
            } finally {
                session.pendingIngestJobs.decrementAndGet();
            }
        });
    }

    public void onBlockChanged(BlockPos pos) {
        if (activeSession == null || !config.enabled()) {
            return;
        }
        long packed = ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
        synchronized (dirtyChunksForEdit) {
            dirtyChunksForEdit.add(packed);
        }
    }

    public void onClientTick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            if (activeSession != null) {
                closeActiveSession();
            }
            return;
        }
        if (!SeeMoreVulkanBridge.isActive() || !config.enabled()) {
            return;
        }
        ensureSessionForLevel(mc, level);
        tickCounter++;

        WorldSession active = activeSession;
        if (active != null && !active.closed) {
            long[] readyChunks = null;
            synchronized (pendingChunkLoads) {
                if (!pendingChunkLoads.isEmpty()) {
                    LongOpenHashSet ready = new LongOpenHashSet();
                    var it = pendingChunkLoads.long2IntEntrySet().fastIterator();
                    while (it.hasNext()) {
                        var entry = it.next();
                        if (tickCounter >= entry.getIntValue() && ready.size() < MAX_SNAPSHOTS_PER_TICK) {
                            ready.add(entry.getLongKey());
                            it.remove();
                        }
                    }
                    if (!ready.isEmpty()) {
                        readyChunks = ready.toLongArray();
                    }
                }
            }
            if (readyChunks != null) {
                ClientChunkCache source = level.getChunkSource();
                for (long packed : readyChunks) {
                    int cx = ChunkPos.getX(packed);
                    int cz = ChunkPos.getZ(packed);
                    LevelChunk chunk = source.getChunk(cx, cz, ChunkStatus.FULL, false);
                    if (chunk != null && !chunk.isEmpty()) {
                        dispatchChunkSnapshot(level, active, chunk);
                    }
                }
            }
        }

        if (tickCounter % BLOCK_EDIT_DEBOUNCE_TICKS == 0) {
            long[] toReingest = null;
            synchronized (dirtyChunksForEdit) {
                if (!dirtyChunksForEdit.isEmpty()) {
                    toReingest = dirtyChunksForEdit.toLongArray();
                    dirtyChunksForEdit.clear();
                }
            }
            if (toReingest != null) {
                ClientChunkCache source = level.getChunkSource();
                for (long packed : toReingest) {
                    int cx = ChunkPos.getX(packed);
                    int cz = ChunkPos.getZ(packed);
                    LevelChunk chunk = source.getChunk(cx, cz, ChunkStatus.FULL, false);
                    if (chunk != null) {
                        onChunkLoaded(level, chunk);
                    }
                }
            }
        }

        if (config.diskPersistenceEnabled() && tickCounter % FLUSH_INTERVAL_TICKS == 0) {
            WorldSession s = activeSession;
            if (s != null && !s.closed && !s.dirtyDiskKeys.isEmpty()) {
                s.storageExecutor.execute(() -> flushDirtySections(s, 32));
            }
        }
    }

    public void onDisconnect() {
        synchronized (pendingChunkLoads) {
            pendingChunkLoads.clear();
        }
        synchronized (dirtyChunksForEdit) {
            dirtyChunksForEdit.clear();
        }
        closeActiveSession();
    }

    public void flushActiveSessionNow() {
        WorldSession s = activeSession;
        if (s != null && !s.closed && config.diskPersistenceEnabled()) {
            flushDirtySections(s, Integer.MAX_VALUE);
        }
    }

    public void closeActiveSession() {
        WorldSession old = activeSession;
        activeSession = null;
        if (old != null) {
            old.close(config.diskPersistenceEnabled());
        }
        SeeMoreVulkanBridge.clearRendererSections();
    }

    /**
     * Drops all in-memory and GPU sections for the current level and starts a clean session without
     * loading or overwriting the persisted {@code .smr} cache (useful for clean Anvil re-imports).
     */
    public void resetSessionFresh(Minecraft mc, ClientLevel level, boolean hydrateDisk) {
        synchronized (pendingChunkLoads) {
            pendingChunkLoads.clear();
        }
        synchronized (dirtyChunksForEdit) {
            dirtyChunksForEdit.clear();
        }
        WorldSession old = activeSession;
        activeSession = null;
        if (old != null) {
            old.close(false);
        }
        SeeMoreVulkanBridge.clearRendererSections();
        if (!SeeMoreVulkanBridge.isActive() || level == null) {
            return;
        }
        String key = computeSessionKey(mc, level);
        Path cacheRoot = resolveCacheDir(mc, level);
        boolean hasSkyLight = level.dimensionType().hasSkyLight();
        WorldSession session = new WorldSession(key, cacheRoot, config, hydrateDisk, hasSkyLight);
        activeSession = session;
        if (hydrateDisk && config.diskPersistenceEnabled()) {
            session.storageExecutor.execute(() -> hydrateFromDisk(session));
        } else {
            session.hydrationComplete.set(true);
        }
    }

    @Override
    public void close() {
        closeActiveSession();
    }

    private void sweepLoadedChunks(ClientLevel level, WorldSession session) {
        ClientChunkCache cache = level.getChunkSource();
        if (cache == null || cache.storage == null) {
            return;
        }
        AtomicReferenceArray<LevelChunk> array = cache.storage.chunks;
        int len = array.length();
        int swept = 0;
        for (int i = 0; i < len; i++) {
            LevelChunk chunk = array.get(i);
            if (chunk != null && !chunk.isEmpty()) {
                onChunkLoaded(level, chunk);
                swept++;
            }
        }
        if (swept > 0) {
            LOGGER.info("Swept {} already-loaded chunks into SeeMore LOD session '{}'", swept, session.sessionKey);
        }
    }

    private static ChunkSnapshot captureSnapshot(ClientLevel level, LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        int minSectionY = chunk.getMinSectionY();
        int count = sections.length;
        LevelChunkSection[] copies = new LevelChunkSection[count];
        DataLayer[] skyCopies = new DataLayer[count];
        DataLayer[] blockCopies = new DataLayer[count];

        LevelLightEngine lightEngine = level.getLightEngine();
        LayerLightEventListener skyListener = lightEngine.getLayerListener(LightLayer.SKY);
        LayerLightEventListener blockListener = lightEngine.getLayerListener(LightLayer.BLOCK);
        ChunkPos pos = chunk.getPos();
        boolean hasSkyLight = level.dimensionType().hasSkyLight();

        DataLayer[] liveSky = new DataLayer[count];
        boolean[] skyZero = new boolean[count];
        boolean hasAnyNonZeroSky = false;
        for (int i = 0; i < count; i++) {
            SectionPos sp = SectionPos.of(pos.x(), minSectionY + i, pos.z());
            DataLayer sky = skyListener.getDataLayerData(sp);
            liveSky[i] = sky;
            boolean isZero = sky == null || sky.isDefinitelyFilledWith(0);
            skyZero[i] = isZero;
            if (!isZero) {
                hasAnyNonZeroSky = true;
            }
        }

        boolean anyNonEmpty = false;
        for (int i = 0; i < count; i++) {
            int cy = minSectionY + i;
            boolean skipSealedSubZero = hasSkyLight
                    && hasAnyNonZeroSky
                    && cy < 0
                    && skyZero[i]
                    && (i + 1 >= count || skyZero[i + 1]);
            if (liveSky[i] != null && !skyZero[i]) {
                skyCopies[i] = liveSky[i].copy();
            }
            if (skipSealedSubZero) {
                continue;
            }
            LevelChunkSection sec = sections[i];
            SectionPos sp = SectionPos.of(pos.x(), minSectionY + i, pos.z());
            DataLayer blk = blockListener.getDataLayerData(sp);
            if (blk != null) {
                blockCopies[i] = blk.copy();
            }
            if (sec == null || sec.hasOnlyAir()) {
                continue;
            }
            anyNonEmpty = true;
            copies[i] = sec.copy();
        }
        if (!anyNonEmpty) {
            return null;
        }
        Registry<Biome> biomeRegistry = level.registryAccess().lookupOrThrow(Registries.BIOME);
        return new ChunkSnapshot(
                pos.x(), pos.z(), minSectionY, hasSkyLight, copies, skyCopies, blockCopies, biomeRegistry);
    }

    private void ingestSnapshot(WorldSession session, ChunkSnapshot snap) {
        int sx = snap.chunkX >> 1;
        int sz = snap.chunkZ >> 1;
        int ox = (snap.chunkX & 1) << 4;
        int oz = (snap.chunkZ & 1) << 4;

        LongOpenHashSet touchedL0Keys = new LongOpenHashSet();
        int[] biomeGrid = new int[64];
        boolean hasAnyNonZeroSkyLayer = hasAnyNonZeroLight(snap.skyLights);
        int[] fallbackSkyHeight =
                (!hasAnyNonZeroSkyLayer && snap.hasSkyLight) ? computeSurfaceSkyColumnTop(snap.sections) : null;

        for (int i = 0; i < snap.sections.length; i++) {
            int cy = snap.minSectionY + i;
            int sy = cy >> 1;
            int oy = (cy & 1) << 4;
            long l0Key = LodSectionKey.pack(0, sx, sy, sz);

            DataLayer skyLayer = snap.skyLights[i];
            DataLayer skyLayerAbove = (i + 1 < snap.sections.length) ? snap.skyLights[i + 1] : null;
            if (snap.hasSkyLight
                    && hasAnyNonZeroSkyLayer
                    && cy < 0
                    && (skyLayer == null || skyLayer.isDefinitelyFilledWith(0))
                    && (skyLayerAbove == null || skyLayerAbove.isDefinitelyFilledWith(0))) {
                continue;
            }

            LevelChunkSection secCopy = snap.sections[i];
            if (secCopy == null) {
                if (session.lodWorld.containsSection(l0Key)) {
                    boolean changed = session.lodWorld.withSectionWrite(l0Key, dst -> {
                        boolean any = false;
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                for (int x = 0; x < 16; x++) {
                                    any |= dst.set(ox + x, oy + y, oz + z, VoxelData.AIR);
                                }
                            }
                        }
                        return any;
                    });
                    if (changed) {
                        touchedL0Keys.add(l0Key);
                    }
                }
                continue;
            }
            DataLayer blockLayer = snap.blockLights[i];

            for (int qy = 0; qy < 4; qy++) {
                for (int qz = 0; qz < 4; qz++) {
                    for (int qx = 0; qx < 4; qx++) {
                        int biomeId = session.extractor.extractBiomeId(
                                secCopy.getNoiseBiome(qx, qy, qz), snap.biomeRegistry);
                        biomeGrid[(qy << 4) | (qz << 2) | qx] = biomeId;
                    }
                }
            }

            DataLayer blockLayerAbove = (i + 1 < snap.sections.length) ? snap.blockLights[i + 1] : null;
            DataLayer skyLayerBelow = (i > 0) ? snap.skyLights[i - 1] : null;
            DataLayer blockLayerBelow = (i > 0) ? snap.blockLights[i - 1] : null;
            boolean aboveIsOpenSky = (i + 1 >= snap.sections.length) || snap.sections[i + 1] == null;
            int sectionBaseY = i << 4;

            boolean changed = session.lodWorld.withSectionWrite(l0Key, dst -> {
                boolean any = false;
                for (int y = 0; y < 16; y++) {
                    int bqY = (y >> 2) << 4;
                    int dstY = oy + y;
                    for (int z = 0; z < 16; z++) {
                        int bqYZ = bqY | ((z >> 2) << 2);
                        int dstZ = oz + z;
                        for (int x = 0; x < 16; x++) {
                            BlockState bs = secCopy.getBlockState(x, y, z);
                            MaterialExtractor.ExtractedState es = session.extractor.extractState(bs);
                            long voxel;
                            if (es.isAir()) {
                                voxel = VoxelData.AIR;
                            } else {
                                int sky;
                                if (fallbackSkyHeight != null) {
                                    int localGlobalY = sectionBaseY + y;
                                    int topY = fallbackSkyHeight[(z << 4) | x];
                                    if (localGlobalY >= topY) {
                                        sky = 15;
                                    } else {
                                        int depthBelow = topY - localGlobalY;
                                        sky = Math.max(0, 14 - depthBelow * 2);
                                    }
                                } else {
                                    sky = sampleExposedLight(
                                            skyLayer, skyLayerAbove, skyLayerBelow, x, y, z, aboveIsOpenSky ? 15 : 0);
                                }
                                int blk = sampleExposedLight(
                                        blockLayer, blockLayerAbove, blockLayerBelow, x, y, z, 0);
                                if (es.lightEmission() > blk) {
                                    blk = es.lightEmission();
                                }
                                int biomeId = biomeGrid[bqYZ | (x >> 2)];
                                voxel = VoxelData.pack(
                                        es.stateId(),
                                        biomeId,
                                        sky,
                                        blk,
                                        es.voxelFlags(),
                                        es.occupancy(),
                                        0);
                            }
                            any |= dst.set(ox + x, dstY, dstZ, voxel);
                        }
                    }
                }
                return any;
            });

            if (changed) {
                touchedL0Keys.add(l0Key);
            }
        }

        if (!touchedL0Keys.isEmpty()) {
            long[] keys = touchedL0Keys.toLongArray();
            for (long key : keys) {
                session.dirtyDiskKeys.add(key);
                session.scheduler.markSectionDirty(key);
                rescheduleExistingNeighbors(session, key);
            }
        }
        session.ingestedChunks.incrementAndGet();
    }

    /**
     * Samples the brightest light value across a voxel and its 6 immediate face-adjacent neighbors.
     *
     * <p>In Minecraft, opaque solid blocks store {@code 0} light inside their own cell while sky and
     * block light reside in the adjacent air/fluid cells; sampling the 6-neighbor maximum preserves
     * crisp sunlight, natural tree-canopy shadows, dark caves, and emissive torch illumination.
     */
    static int sampleExposedLight(
            DataLayer self,
            DataLayer above,
            DataLayer below,
            int x,
            int y,
            int z,
            int openSkyFallback) {
        int max = self != null ? self.get(x, y, z) : 0;
        if (y < 15) {
            if (self != null) {
                int v = self.get(x, y + 1, z);
                if (v > max) max = v;
            }
        } else {
            int v = above != null ? above.get(x, 0, z) : openSkyFallback;
            if (v > max) max = v;
        }
        if (y > 0) {
            if (self != null) {
                int v = self.get(x, y - 1, z);
                if (v > max) max = v;
            }
        } else if (below != null) {
            int v = below.get(x, 15, z);
            if (v > max) max = v;
        }
        if (self != null) {
            if (x > 0) {
                int v = self.get(x - 1, y, z);
                if (v > max) max = v;
            }
            if (x < 15) {
                int v = self.get(x + 1, y, z);
                if (v > max) max = v;
            }
            if (z > 0) {
                int v = self.get(x, y, z - 1);
                if (v > max) max = v;
            }
            if (z < 15) {
                int v = self.get(x, y, z + 1);
                if (v > max) max = v;
            }
        }
        return max;
    }

    private static boolean hasAnyNonZeroLight(DataLayer[] layers) {
        for (DataLayer layer : layers) {
            if (layer != null && !layer.isDefinitelyFilledWith(0)) {
                return true;
            }
        }
        return false;
    }

    private static int[] computeSurfaceSkyColumnTop(LevelChunkSection[] sections) {
        int[] top = new int[256];
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int found = -1;
                outer:
                for (int s = sections.length - 1; s >= 0; s--) {
                    LevelChunkSection sec = sections[s];
                    if (sec == null) {
                        continue;
                    }
                    for (int y = 15; y >= 0; y--) {
                        BlockState bs = sec.getBlockState(x, y, z);
                        if (!bs.isAir() && bs.isSolidRender()) {
                            found = (s << 4) + y;
                            break outer;
                        }
                    }
                }
                top[(z << 4) | x] = found;
            }
        }
        return top;
    }

    private static void rescheduleExistingNeighbors(WorldSession session, long key) {
        rescheduleExistingNeighbors(session.lodWorld, session.scheduler, key);
    }

    static void rescheduleExistingNeighbors(LodWorld lodWorld, LodPipelineScheduler scheduler, long key) {
        int lod = LodSectionKey.lodLevel(key);
        int sx = LodSectionKey.sectionX(key);
        int sy = LodSectionKey.sectionY(key);
        int sz = LodSectionKey.sectionZ(key);
        long[] neighbors = {
            LodSectionKey.pack(lod, sx + 1, sy, sz),
            LodSectionKey.pack(lod, sx - 1, sy, sz),
            LodSectionKey.pack(lod, sx, sy + 1, sz),
            LodSectionKey.pack(lod, sx, sy - 1, sz),
            LodSectionKey.pack(lod, sx, sy, sz + 1),
            LodSectionKey.pack(lod, sx, sy, sz - 1)
        };
        for (long nk : neighbors) {
            if (lodWorld.containsSection(nk)) {
                scheduler.scheduleMesh(nk);
            }
        }
    }

    private void hydrateFromDisk(WorldSession session) {
        try {
            if (session.closed) {
                return;
            }
            // Load all persisted sections into LodWorld before scheduling meshing so every section
            // sees all 6 real neighbors on the very first mesh pass (zero stale boundary walls).
            LongArrayList loadedKeys = new LongArrayList(4096);
            int loaded = session.storage.loadAllIntoWorld(
                    session.lodWorld, config.maxLodLevel(), config.meshWorkerThreads(), loadedKeys::add);
            session.hydratedSections.set(loaded);
            if (!session.closed && !loadedKeys.isEmpty()) {
                for (int i = 0; i < loadedKeys.size(); i++) {
                    session.scheduler.scheduleMesh(loadedKeys.getLong(i));
                }
                LOGGER.info("Hydrated {} persisted LOD sections from {}", loaded, session.storage.rootDir());
            }
        } finally {
            session.hydrationComplete.set(true);
        }
    }

    private void flushDirtySections(WorldSession session, int maxBatch) {
        if (session.dirtyDiskKeys.isEmpty()) {
            return;
        }
        List<VoxelSection> batch = new ArrayList<>();
        int taken = 0;
        for (Long key : session.dirtyDiskKeys) {
            if (taken >= maxBatch) {
                break;
            }
            if (session.dirtyDiskKeys.remove(key)) {
                VoxelSection sec = session.lodWorld.getSection(key);
                if (sec != null && !sec.isReleased()) {
                    batch.add(sec);
                    taken++;
                }
            }
        }
        if (batch.isEmpty()) {
            return;
        }
        try {
            session.storage.savePalette(session.palette);
            session.storage.saveSections(batch);
            session.lodWorld.trimAllWriteCaches();
        } catch (IOException e) {
            LOGGER.warn("Failed flushing {} LOD sections to disk: {}", batch.size(), e.getMessage());
        }
    }

    private static String computeSessionKey(Minecraft mc, ClientLevel level) {
        String worldId;
        IntegratedServer server = mc.getSingleplayerServer();
        if (server != null) {
            Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            String folder = root.getFileName() != null ? root.getFileName().toString() : "singleplayer";
            worldId = "sp_" + sanitize(folder) + "_" + Integer.toHexString(root.toString().hashCode());
        } else {
            ServerData data = mc.getCurrentServer();
            String addr = data != null && data.ip != null ? data.ip : "multiplayer";
            worldId = "mp_" + sanitize(addr) + "_" + Integer.toHexString(addr.hashCode());
        }
        String dim = sanitize(level.dimension().identifier().toString());
        return worldId + "/" + dim;
    }

    private static Path resolveCacheDir(Minecraft mc, ClientLevel level) {
        String key = computeSessionKey(mc, level);
        String[] parts = key.split("/", 2);
        return mc.gameDirectory.toPath().resolve("seemore_cache").resolve(parts[0]).resolve(parts[1]);
    }

    private static String sanitize(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.length() > 48 ? sb.substring(0, 48) : sb.toString();
    }

    private record ChunkSnapshot(
            int chunkX,
            int chunkZ,
            int minSectionY,
            boolean hasSkyLight,
            LevelChunkSection[] sections,
            DataLayer[] skyLights,
            DataLayer[] blockLights,
            Registry<Biome> biomeRegistry) {
    }

    private static final class WorldSession {
        final String sessionKey;
        final RegionStorageEngine storage;
        final MaterialPalette palette;
        final MaterialExtractor extractor;
        final LodWorld lodWorld;
        final LodPipelineScheduler scheduler;
        final ExecutorService ingestExecutor;
        final ExecutorService storageExecutor;
        final Set<Long> dirtyDiskKeys = ConcurrentHashMap.newKeySet();
        final AtomicInteger pendingIngestJobs = new AtomicInteger();
        final AtomicInteger ingestedChunks = new AtomicInteger();
        final AtomicInteger hydratedSections = new AtomicInteger();
        final AtomicBoolean hydrationComplete = new AtomicBoolean();
        final AtomicBoolean importingAnvil = new AtomicBoolean();
        final AtomicBoolean cancelImport = new AtomicBoolean();
        volatile boolean closed;

        WorldSession(
                String sessionKey,
                Path cacheRoot,
                SeeMoreConfig config,
                boolean loadSavedPalette,
                boolean cullSealedDarkCaves) {
            this.sessionKey = sessionKey;
            this.storage = new RegionStorageEngine(cacheRoot, CompressionCodec.ZSTD);

            MaterialPalette loadedPalette = null;
            if (loadSavedPalette) {
                try {
                    loadedPalette = storage.loadPaletteIfPresent();
                } catch (IOException e) {
                    LOGGER.warn(
                            "Failed loading persisted palette in {}, creating fresh palette: {}",
                            cacheRoot,
                            e.getMessage());
                }
            }
            this.palette = loadedPalette != null ? loadedPalette : new MaterialPalette();
            this.extractor = new MaterialExtractor(this.palette);
            this.lodWorld = new LodWorld(this.palette);
            this.scheduler = new LodPipelineScheduler(
                    this.lodWorld,
                    config.maxLodLevel(),
                    config.meshWorkerThreads(),
                    cullSealedDarkCaves,
                    SeeMoreVulkanBridge::enqueueSectionMesh,
                    this.dirtyDiskKeys::add);
            this.ingestExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "SeeMore-Ingest");
                t.setDaemon(true);
                return t;
            });
            this.storageExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "SeeMore-Storage");
                t.setDaemon(true);
                return t;
            });
        }

        void close(boolean flushToDisk) {
            if (closed) {
                return;
            }
            closed = true;
            cancelImport.set(true);
            ingestExecutor.shutdown();
            try {
                ingestExecutor.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            scheduler.close();

            if (flushToDisk && !dirtyDiskKeys.isEmpty()) {
                List<VoxelSection> allDirty = new ArrayList<>();
                for (Long key : dirtyDiskKeys) {
                    VoxelSection sec = lodWorld.getSection(key);
                    if (sec != null && !sec.isReleased()) {
                        allDirty.add(sec);
                    }
                }
                dirtyDiskKeys.clear();
                if (!allDirty.isEmpty()) {
                    try {
                        storage.savePalette(palette);
                        storage.saveSections(allDirty);
                    } catch (IOException e) {
                        LOGGER.warn("Failed final LOD flush on world close: {}", e.getMessage());
                    }
                }
            }

            storageExecutor.shutdownNow();
            try {
                storageExecutor.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            lodWorld.close();
        }
    }
}

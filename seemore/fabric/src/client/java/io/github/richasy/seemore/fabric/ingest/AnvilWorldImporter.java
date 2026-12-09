package io.github.richasy.seemore.fabric.ingest;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.pipeline.LodPipelineScheduler;
import io.github.richasy.seemore.core.voxel.LodWorld;
import io.github.richasy.seemore.core.voxel.VoxelData;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * High-throughput, strictly read-only offline Anvil ({@code r.<rx>.<rz>.mca}) importer.
 *
 * <p>Opens Minecraft region files with {@link StandardOpenOption#READ} only so it never interferes
 * with an active integrated server, decodes MC 1.18–26.3 paletted {@code sections[]} directly into
 * SeeMore's off-heap L0 voxel sections, and feeds {@link LodPipelineScheduler} to generate L1..L5
 * MIPs, Vulkan meshes, and compressed {@code .smr} persistence caches.
 */
public final class AnvilWorldImporter {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-AnvilImport");
    private static final Pattern REGION_FILE_PATTERN = Pattern.compile("^r\\.(-?\\d+)\\.(-?\\d+)\\.mca$");
    private static final int SECTOR_BYTES = 4096;
    private static final int CHUNKS_PER_REGION_AXIS = 32;
    private static final int CHUNKS_PER_REGION = CHUNKS_PER_REGION_AXIS * CHUNKS_PER_REGION_AXIS;

    private AnvilWorldImporter() {
    }

    public static ImportResult importRegionDirectory(
            Path regionDir,
            int centerChunkX,
            int centerChunkZ,
            int maxRadiusChunks,
            boolean hasSkyLight,
            Registry<Biome> biomeRegistry,
            MaterialExtractor extractor,
            LodWorld lodWorld,
            LodPipelineScheduler scheduler,
            Set<Long> dirtyDiskKeys,
            AtomicBoolean cancelled,
            int workerThreads) {
        long startNs = System.nanoTime();
        if (!Files.isDirectory(regionDir)) {
            return new ImportResult(0, 0, 0, 0, 0L, false);
        }

        List<RegionEntry> regions = discoverRegions(regionDir, centerChunkX, centerChunkZ, maxRadiusChunks);
        if (regions.isEmpty()) {
            return new ImportResult(0, 0, 0, 0, elapsedMillis(startNs), false);
        }

        AtomicInteger regionsScanned = new AtomicInteger();
        AtomicInteger chunksImported = new AtomicInteger();
        AtomicInteger sectionsModified = new AtomicInteger();

        int threads = Math.max(1, Math.min(workerThreads, regions.size()));
        if (threads == 1) {
            for (RegionEntry entry : regions) {
                if (cancelled.get()) {
                    break;
                }
                importSingleRegion(
                        entry,
                        centerChunkX,
                        centerChunkZ,
                        maxRadiusChunks,
                        hasSkyLight,
                        biomeRegistry,
                        extractor,
                        lodWorld,
                        scheduler,
                        dirtyDiskKeys,
                        cancelled,
                        chunksImported,
                        sectionsModified);
                regionsScanned.incrementAndGet();
            }
        } else {
            AtomicInteger threadCounter = new AtomicInteger();
            ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
                Thread t = new Thread(r, "SeeMore-Anvil-" + threadCounter.incrementAndGet());
                t.setDaemon(true);
                return t;
            });
            try {
                List<Future<?>> futures = new ArrayList<>(regions.size());
                for (RegionEntry entry : regions) {
                    futures.add(pool.submit(() -> {
                        if (cancelled.get()) {
                            return;
                        }
                        importSingleRegion(
                                entry,
                                centerChunkX,
                                centerChunkZ,
                                maxRadiusChunks,
                                hasSkyLight,
                                biomeRegistry,
                                extractor,
                                lodWorld,
                                scheduler,
                                dirtyDiskKeys,
                                cancelled,
                                chunksImported,
                                sectionsModified);
                        regionsScanned.incrementAndGet();
                    }));
                }
                for (Future<?> f : futures) {
                    try {
                        f.get();
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    } catch (Throwable t) {
                        LOGGER.warn("Anvil region import worker error: {}", t.getMessage());
                    }
                }
            } finally {
                pool.shutdownNow();
            }
        }

        lodWorld.trimAllWriteCaches();
        long elapsed = elapsedMillis(startNs);
        ImportResult result = new ImportResult(
                regionsScanned.get(),
                regions.size(),
                chunksImported.get(),
                sectionsModified.get(),
                elapsed,
                cancelled.get());
        LOGGER.info(
                "Anvil import finished: dir={} regions={}/{} chunks={} l0Sections={} time={}ms cancelled={}",
                regionDir,
                result.regionsScanned(),
                result.totalRegions(),
                result.chunksImported(),
                result.sectionsModified(),
                result.elapsedMillis(),
                result.cancelled());
        return result;
    }

    private static List<RegionEntry> discoverRegions(
            Path regionDir, int centerChunkX, int centerChunkZ, int maxRadiusChunks) {
        List<RegionEntry> out = new ArrayList<>();
        try (Stream<Path> stream = Files.list(regionDir)) {
            for (Path p : stream.toList()) {
                Matcher m = REGION_FILE_PATTERN.matcher(p.getFileName().toString());
                if (!m.matches()) {
                    continue;
                }
                int rx = Integer.parseInt(m.group(1));
                int rz = Integer.parseInt(m.group(2));
                int minCx = rx * CHUNKS_PER_REGION_AXIS;
                int maxCx = minCx + CHUNKS_PER_REGION_AXIS - 1;
                int minCz = rz * CHUNKS_PER_REGION_AXIS;
                int maxCz = minCz + CHUNKS_PER_REGION_AXIS - 1;

                int dx = centerChunkX < minCx ? minCx - centerChunkX : (centerChunkX > maxCx ? centerChunkX - maxCx : 0);
                int dz = centerChunkZ < minCz ? minCz - centerChunkZ : (centerChunkZ > maxCz ? centerChunkZ - maxCz : 0);
                if (maxRadiusChunks > 0 && Math.max(dx, dz) > maxRadiusChunks) {
                    continue;
                }
                long distSq = (long) dx * dx + (long) dz * dz;
                out.add(new RegionEntry(p, rx, rz, distSq));
            }
        } catch (IOException e) {
            LOGGER.warn("Failed listing Anvil region directory {}: {}", regionDir, e.getMessage());
        }
        out.sort(Comparator.comparingLong(RegionEntry::distSq));
        return out;
    }

    private static void importSingleRegion(
            RegionEntry entry,
            int centerChunkX,
            int centerChunkZ,
            int maxRadiusChunks,
            boolean hasSkyLight,
            Registry<Biome> biomeRegistry,
            MaterialExtractor extractor,
            LodWorld lodWorld,
            LodPipelineScheduler scheduler,
            Set<Long> dirtyDiskKeys,
            AtomicBoolean cancelled,
            AtomicInteger chunksImported,
            AtomicInteger sectionsModified) {
        try (FileChannel ch = FileChannel.open(entry.path(), StandardOpenOption.READ)) {
            long fileSize = ch.size();
            if (fileSize < SECTOR_BYTES * 2L) {
                return;
            }
            ByteBuffer locBuf = ByteBuffer.allocate(SECTOR_BYTES).order(ByteOrder.BIG_ENDIAN);
            if (!readFully(ch, 0L, locBuf)) {
                return;
            }
            ByteBuffer chunkHdr = ByteBuffer.allocate(5).order(ByteOrder.BIG_ENDIAN);
            int[] biomeGrid = new int[64];

            for (int localIdx = 0; localIdx < CHUNKS_PER_REGION; localIdx++) {
                if (cancelled.get()) {
                    return;
                }
                int loc = locBuf.getInt(localIdx * 4);
                int sectorOffset = loc >>> 8;
                int sectorCount = loc & 0xFF;
                if (sectorOffset < 2 || sectorCount == 0) {
                    continue;
                }

                int localX = localIdx & 31;
                int localZ = localIdx >>> 5;
                int expectedCx = entry.regionX() * CHUNKS_PER_REGION_AXIS + localX;
                int expectedCz = entry.regionZ() * CHUNKS_PER_REGION_AXIS + localZ;
                if (maxRadiusChunks > 0
                        && Math.max(Math.abs(expectedCx - centerChunkX), Math.abs(expectedCz - centerChunkZ))
                                > maxRadiusChunks) {
                    continue;
                }

                long byteOffset = (long) sectorOffset * SECTOR_BYTES;
                if (byteOffset + 5L > fileSize) {
                    continue;
                }
                chunkHdr.clear();
                if (!readFully(ch, byteOffset, chunkHdr)) {
                    continue;
                }
                int payloadLen = chunkHdr.getInt(0);
                int compressionId = chunkHdr.get(4) & 0xFF;
                if (payloadLen <= 1 || (compressionId & 0x80) != 0) {
                    continue;
                }
                int dataLen = payloadLen - 1;
                if (byteOffset + 5L + dataLen > fileSize) {
                    continue;
                }
                RegionFileVersion version = RegionFileVersion.fromId(compressionId);
                if (version == null) {
                    continue;
                }

                byte[] compressed = new byte[dataLen];
                if (!readFully(ch, byteOffset + 5L, ByteBuffer.wrap(compressed))) {
                    continue;
                }

                CompoundTag chunkTag;
                try (InputStream wrapped = version.wrap(new ByteArrayInputStream(compressed));
                        DataInputStream din = new DataInputStream(wrapped)) {
                    chunkTag = NbtIo.read(din, NbtAccounter.unlimitedHeap());
                } catch (IOException ignored) {
                    continue;
                }

                int modified = ingestAnvilChunkTag(
                        chunkTag,
                        expectedCx,
                        expectedCz,
                        hasSkyLight,
                        biomeRegistry,
                        extractor,
                        lodWorld,
                        scheduler,
                        dirtyDiskKeys,
                        biomeGrid);
                if (modified >= 0) {
                    chunksImported.incrementAndGet();
                    sectionsModified.addAndGet(modified);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Skipping unreadable Anvil region {}: {}", entry.path(), e.getMessage());
        }
    }

    private static int ingestAnvilChunkTag(
            CompoundTag root,
            int expectedCx,
            int expectedCz,
            boolean hasSkyLight,
            Registry<Biome> biomeRegistry,
            MaterialExtractor extractor,
            LodWorld lodWorld,
            LodPipelineScheduler scheduler,
            Set<Long> dirtyDiskKeys,
            int[] biomeGrid) {
        String status = root.getStringOr("Status", "");
        if (!status.isEmpty() && !isTerrainReadyStatus(status)) {
            return -1;
        }
        ListTag sectionsTag = root.getListOrEmpty("sections");
        if (sectionsTag.isEmpty()) {
            return -1;
        }

        int chunkX = root.getIntOr("xPos", expectedCx);
        int chunkZ = root.getIntOr("zPos", expectedCz);
        boolean isLightOn = root.getBooleanOr("isLightOn", false);

        Int2ObjectOpenHashMap<CompoundTag> sectionByY = new Int2ObjectOpenHashMap<>(sectionsTag.size());
        Int2ObjectOpenHashMap<DataLayer> skyByY = new Int2ObjectOpenHashMap<>(sectionsTag.size());
        Int2ObjectOpenHashMap<DataLayer> blockByY = new Int2ObjectOpenHashMap<>(sectionsTag.size());
        IntOpenHashSet skyNonZeroY = new IntOpenHashSet(sectionsTag.size());
        int minSecY = Integer.MAX_VALUE;
        int maxSecY = Integer.MIN_VALUE;
        boolean hasAnyNonZeroSky = false;

        for (int i = 0; i < sectionsTag.size(); i++) {
            CompoundTag sec = sectionsTag.getCompoundOrEmpty(i);
            if (sec.isEmpty()) {
                continue;
            }
            int secY = sec.getByteOr("Y", (byte) 0);
            sectionByY.put(secY, sec);
            if (secY < minSecY) minSecY = secY;
            if (secY > maxSecY) maxSecY = secY;

            byte[] skyBytes = sec.getByteArray("SkyLight").orElse(null);
            if (skyBytes != null && skyBytes.length == DataLayer.SIZE) {
                DataLayer layer = new DataLayer(skyBytes);
                skyByY.put(secY, layer);
                if (hasNonZeroByte(skyBytes)) {
                    skyNonZeroY.add(secY);
                    hasAnyNonZeroSky = true;
                }
            }
            byte[] blkBytes = sec.getByteArray("BlockLight").orElse(null);
            if (blkBytes != null && blkBytes.length == DataLayer.SIZE) {
                blockByY.put(secY, new DataLayer(blkBytes));
            }
        }
        if (minSecY > maxSecY) {
            return -1;
        }
        boolean chunkSkyReliable = isLightOn && hasAnyNonZeroSky;

        int sx = chunkX >> 1;
        int sz = chunkZ >> 1;
        int ox = (chunkX & 1) << 4;
        int oz = (chunkZ & 1) << 4;
        LongOpenHashSet touchedL0Keys = new LongOpenHashSet();

        int secCount = maxSecY - minSecY + 1;
        DecodedSection[] decoded = new DecodedSection[secCount];
        boolean anySolidSection = false;
        for (int idx = 0; idx < secCount; idx++) {
            int secY = minSecY + idx;
            CompoundTag secTag = sectionByY.get(secY);
            if (secTag == null) {
                continue;
            }
            // Skip completely sealed subterranean sections below Y=0 in skylit Overworld
            // dimensions (saves >50% off-heap RAM, disk cache, and import time on deep worlds
            // like TerraVista Y=-256..+528 while preserving every open ravine or crater exposed
            // to skylight; subterranean glow lichen/lava below Y=0 is invisible outside vanilla RD).
            if (hasSkyLight
                    && chunkSkyReliable
                    && secY < 0
                    && !skyNonZeroY.contains(secY)
                    && !skyNonZeroY.contains(secY + 1)) {
                continue;
            }
            DecodedSection ds = decodeSection(secTag, biomeRegistry, extractor);
            if (ds != null) {
                decoded[idx] = ds;
                anySolidSection = true;
            }
        }
        if (!anySolidSection) {
            return 0;
        }

        int[] fallbackSkyTop = hasSkyLight ? computeFallbackSurfaceTop(decoded) : null;

        for (int idx = 0; idx < secCount; idx++) {
            DecodedSection ds = decoded[idx];
            if (ds == null) {
                continue;
            }
            int secY = minSecY + idx;
            int sy = secY >> 1;
            int oy = (secY & 1) << 4;
            long l0Key = LodSectionKey.pack(0, sx, sy, sz);

            fillBiomeGrid(ds, biomeGrid);

            DataLayer skyLayer = skyByY.get(secY);
            DataLayer skyAbove = skyByY.get(secY + 1);
            DataLayer skyBelow = skyByY.get(secY - 1);
            DataLayer blkLayer = blockByY.get(secY);
            DataLayer blkAbove = blockByY.get(secY + 1);
            DataLayer blkBelow = blockByY.get(secY - 1);
            boolean aboveIsOpenSky = (idx + 1 >= secCount) || decoded[idx + 1] == null;
            boolean useFallbackSky = fallbackSkyTop != null && (!chunkSkyReliable || skyLayer == null);
            int sectionBaseY = idx << 4;

            boolean changed = lodWorld.withSectionWrite(l0Key, dst -> {
                boolean any = false;
                for (int y = 0; y < 16; y++) {
                    int bqY = (y >> 2) << 4;
                    int dstY = oy + y;
                    for (int z = 0; z < 16; z++) {
                        int bqYZ = bqY | ((z >> 2) << 2);
                        int dstZ = oz + z;
                        for (int x = 0; x < 16; x++) {
                            MaterialExtractor.ExtractedState es = ds.stateAt(x, y, z);
                            long voxel;
                            if (es.isAir()) {
                                voxel = VoxelData.AIR;
                            } else {
                                int sky;
                                if (useFallbackSky) {
                                    int localGlobalY = sectionBaseY + y;
                                    int topY = fallbackSkyTop[(z << 4) | x];
                                    if (localGlobalY >= topY) {
                                        sky = 15;
                                    } else {
                                        sky = Math.max(0, 14 - (topY - localGlobalY) * 2);
                                    }
                                } else {
                                    sky = ChunkIngestionService.sampleExposedLight(
                                            skyLayer, skyAbove, skyBelow, x, y, z, aboveIsOpenSky ? 15 : 0);
                                }
                                int blk = ChunkIngestionService.sampleExposedLight(
                                        blkLayer, blkAbove, blkBelow, x, y, z, 0);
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
                dirtyDiskKeys.add(key);
                scheduler.markSectionDirty(key);
                ChunkIngestionService.rescheduleExistingNeighbors(lodWorld, scheduler, key);
            }
        }
        return touchedL0Keys.size();
    }

    private static DecodedSection decodeSection(
            CompoundTag secTag, Registry<Biome> biomeRegistry, MaterialExtractor extractor) {
        CompoundTag blockStates = secTag.getCompoundOrEmpty("block_states");
        if (blockStates.isEmpty()) {
            return null;
        }
        ListTag paletteTag = blockStates.getListOrEmpty("palette");
        if (paletteTag.isEmpty()) {
            return null;
        }

        int paletteSize = paletteTag.size();
        MaterialExtractor.ExtractedState[] states = new MaterialExtractor.ExtractedState[paletteSize];
        boolean anyNonAir = false;
        for (int i = 0; i < paletteSize; i++) {
            BlockState bs = decodePaletteBlockState(paletteTag.get(i));
            MaterialExtractor.ExtractedState es = extractor.extractState(bs);
            states[i] = es;
            if (!es.isAir()) {
                anyNonAir = true;
            }
        }
        if (!anyNonAir) {
            return null;
        }

        long[] blockData = null;
        int blockBits = 0;
        if (paletteSize > 1) {
            blockData = blockStates.getLongArray("data").orElse(null);
            blockBits = Math.max(4, bitsForPaletteSize(paletteSize));
            if (blockData == null) {
                return null;
            }
            int entriesPerLong = 64 / blockBits;
            int requiredLongs = (4096 + entriesPerLong - 1) / entriesPerLong;
            if (blockData.length < requiredLongs) {
                return null;
            }
        }

        CompoundTag biomesTag = secTag.getCompoundOrEmpty("biomes");
        ListTag biomePaletteTag = biomesTag.getListOrEmpty("palette");
        int[] biomeIds;
        if (biomePaletteTag.isEmpty()) {
            biomeIds = new int[]{0};
        } else {
            biomeIds = new int[biomePaletteTag.size()];
            for (int i = 0; i < biomeIds.length; i++) {
                String name = biomePaletteTag.getStringOr(i, "minecraft:plains");
                Identifier id = Identifier.tryParse(name);
                int mapped = 0;
                if (id != null) {
                    Holder.Reference<Biome> holder = biomeRegistry.get(id).orElse(null);
                    if (holder != null) {
                        mapped = extractor.extractBiomeId(holder, biomeRegistry);
                    }
                }
                biomeIds[i] = mapped;
            }
        }
        long[] biomeData = null;
        int biomeBits = 0;
        if (biomeIds.length > 1) {
            biomeData = biomesTag.getLongArray("data").orElse(null);
            biomeBits = Math.max(1, bitsForPaletteSize(biomeIds.length));
            if (biomeData != null) {
                int entriesPerLong = 64 / biomeBits;
                int requiredLongs = (64 + entriesPerLong - 1) / entriesPerLong;
                if (biomeData.length < requiredLongs) {
                    biomeData = null;
                }
            }
        }

        return new DecodedSection(states, blockData, blockBits, biomeIds, biomeData, biomeBits);
    }

    private static void fillBiomeGrid(DecodedSection ds, int[] biomeGrid) {
        if (ds.biomeData == null || ds.biomePalette.length <= 1) {
            int single = ds.biomePalette[0];
            for (int i = 0; i < 64; i++) {
                biomeGrid[i] = single;
            }
            return;
        }
        int entriesPerLong = 64 / ds.biomeBits;
        long mask = (1L << ds.biomeBits) - 1L;
        for (int i = 0; i < 64; i++) {
            int idx = unpackPaddedIndex(ds.biomeData, i, ds.biomeBits, entriesPerLong, mask);
            biomeGrid[i] = idx < ds.biomePalette.length ? ds.biomePalette[idx] : ds.biomePalette[0];
        }
    }

    private static int[] computeFallbackSurfaceTop(DecodedSection[] sections) {
        int[] top = new int[256];
        for (int i = 0; i < 256; i++) {
            top[i] = -1;
        }
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int highest = -1;
                outer:
                for (int s = sections.length - 1; s >= 0; s--) {
                    DecodedSection ds = sections[s];
                    if (ds == null) {
                        continue;
                    }
                    int baseY = s << 4;
                    for (int y = 15; y >= 0; y--) {
                        if (!ds.stateAt(x, y, z).isAir()) {
                            highest = baseY + y;
                            break outer;
                        }
                    }
                }
                top[(z << 4) | x] = highest;
            }
        }
        return top;
    }

    public static int bitsForPaletteSize(int paletteSize) {
        if (paletteSize <= 1) {
            return 0;
        }
        return 32 - Integer.numberOfLeadingZeros(paletteSize - 1);
    }

    public static int unpackPaddedIndex(long[] data, int entryIndex, int bitsPerEntry, int entriesPerLong, long mask) {
        int longIdx = entryIndex / entriesPerLong;
        int bitOffset = (entryIndex - longIdx * entriesPerLong) * bitsPerEntry;
        return (int) ((data[longIdx] >>> bitOffset) & mask);
    }

    private static boolean isTerrainReadyStatus(String status) {
        return status.endsWith("full")
                || status.endsWith("light")
                || status.endsWith("spawn")
                || status.endsWith("features")
                || status.endsWith("carvers")
                || status.endsWith("surface");
    }

    /**
     * Decodes a block-state palette entry across both Minecraft 26.3's compact {@code Either<Block, BlockState>}
     * representation (plain {@link StringTag} for default states, {@code {id, properties}} {@link CompoundTag}
     * for non-default states) and legacy pre-26.3 Anvil {@code {Name, Properties}} entries.
     */
    private static BlockState decodePaletteBlockState(Tag entryTag) {
        if (entryTag instanceof StringTag st) {
            Identifier id = Identifier.tryParse(st.value());
            if (id != null) {
                Block block = BuiltInRegistries.BLOCK.getValue(id);
                if (block != null) {
                    return block.defaultBlockState();
                }
            }
            return Blocks.AIR.defaultBlockState();
        }
        if (entryTag instanceof CompoundTag ct) {
            if (ct.contains("id")) {
                return NbtUtils.readBlockState(BuiltInRegistries.BLOCK, ct);
            }
            String legacyName = ct.getStringOr("Name", "");
            if (!legacyName.isEmpty()) {
                Identifier id = Identifier.tryParse(legacyName);
                if (id != null) {
                    Block block = BuiltInRegistries.BLOCK.getValue(id);
                    if (block != null) {
                        return block.defaultBlockState();
                    }
                }
            }
        }
        return Blocks.AIR.defaultBlockState();
    }

    private static boolean hasNonZeroByte(byte[] bytes) {
        for (byte b : bytes) {
            if (b != 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean readFully(FileChannel ch, long position, ByteBuffer dst) throws IOException {
        long pos = position;
        while (dst.hasRemaining()) {
            int n = ch.read(dst, pos);
            if (n < 0) {
                return false;
            }
            pos += n;
        }
        return true;
    }

    private static long elapsedMillis(long startNs) {
        return (System.nanoTime() - startNs) / 1_000_000L;
    }

    private record RegionEntry(Path path, int regionX, int regionZ, long distSq) {
    }

    private static final class DecodedSection {
        final MaterialExtractor.ExtractedState[] blockPalette;
        final long[] blockData;
        final int blockBits;
        final int blockEntriesPerLong;
        final long blockMask;
        final int[] biomePalette;
        final long[] biomeData;
        final int biomeBits;

        DecodedSection(
                MaterialExtractor.ExtractedState[] blockPalette,
                long[] blockData,
                int blockBits,
                int[] biomePalette,
                long[] biomeData,
                int biomeBits) {
            this.blockPalette = blockPalette;
            this.blockData = blockData;
            this.blockBits = blockBits;
            this.blockEntriesPerLong = blockBits > 0 ? 64 / blockBits : 1;
            this.blockMask = blockBits > 0 ? (1L << blockBits) - 1L : 0L;
            this.biomePalette = biomePalette;
            this.biomeData = biomeData;
            this.biomeBits = biomeBits;
        }

        MaterialExtractor.ExtractedState stateAt(int x, int y, int z) {
            if (blockData == null || blockPalette.length <= 1) {
                return blockPalette[0];
            }
            int idx = (y << 8) | (z << 4) | x;
            int pIdx = unpackPaddedIndex(blockData, idx, blockBits, blockEntriesPerLong, blockMask);
            return pIdx < blockPalette.length ? blockPalette[pIdx] : blockPalette[0];
        }
    }

    public record ImportResult(
            int regionsScanned,
            int totalRegions,
            int chunksImported,
            int sectionsModified,
            long elapsedMillis,
            boolean cancelled) {
    }
}

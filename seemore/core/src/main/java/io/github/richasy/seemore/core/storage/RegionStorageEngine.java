package io.github.richasy.seemore.core.storage;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.voxel.LodWorld;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.LongConsumer;
import java.util.stream.Stream;

/**
 * Crash-safe sharded binary region store ({@code lod<N>/r.<rx>.<rz>.smr}, 16x16 horizontal sections
 * per region) with Zstd/LZ4 compression, per-entry {@code CRC32C}, and atomic tmp+fsync+rename saves.
 */
public final class RegionStorageEngine {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-Storage");
    private static final int REGION_MAGIC = 0x534D_5231; // "SMR1"
    private static final int REGION_VERSION = 1;
    private static final int REGION_SHIFT = 4; // 16x16 horizontal sections per region file
    private static final int HEADER_BYTES = 12;
    private static final int ENTRY_HEADER_BYTES = 28; // key(8) + offset(4) + compLen(4) + rawLen(4) + crc(4) + codec(1) + pad(3)

    private final Path rootDir;
    private final CompressionCodec defaultCodec;
    private final ConcurrentHashMap<Path, ReentrantReadWriteLock> regionLocks = new ConcurrentHashMap<>();

    public RegionStorageEngine(Path rootDir, CompressionCodec defaultCodec) {
        this.rootDir = rootDir;
        this.defaultCodec = defaultCodec;
    }

    public Path rootDir() {
        return rootDir;
    }

    public Path palettePath() {
        return rootDir.resolve("palette.smp");
    }

    public void savePalette(MaterialPalette palette) throws IOException {
        palette.saveAtomically(palettePath());
    }

    public @Nullable MaterialPalette loadPaletteIfPresent() throws IOException {
        Path p = palettePath();
        if (!Files.exists(p)) {
            return null;
        }
        return MaterialPalette.load(p);
    }

    public Path regionPathForSection(long sectionKey) {
        int lod = LodSectionKey.lodLevel(sectionKey);
        int rx = LodSectionKey.sectionX(sectionKey) >> REGION_SHIFT;
        int rz = LodSectionKey.sectionZ(sectionKey) >> REGION_SHIFT;
        return rootDir.resolve("lod" + lod).resolve("r." + rx + "." + rz + ".smr");
    }

    /**
     * Merges and atomically persists a batch of sections belonging to the same or different regions.
     */
    public void saveSections(Collection<VoxelSection> sections) throws IOException {
        Map<Path, Long2ObjectOpenHashMap<SectionCodec.EncodedSection>> byRegion = new java.util.HashMap<>();
        for (VoxelSection section : sections) {
            Path regionPath = regionPathForSection(section.key());
            SectionCodec.EncodedSection encoded = SectionCodec.encode(section, defaultCodec);
            byRegion.computeIfAbsent(regionPath, ignored -> new Long2ObjectOpenHashMap<>())
                    .put(section.key(), encoded);
        }
        for (Map.Entry<Path, Long2ObjectOpenHashMap<SectionCodec.EncodedSection>> e : byRegion.entrySet()) {
            writeRegionMerged(e.getKey(), e.getValue());
        }
    }

    /**
     * Loads one section from disk directly into {@code target}, returning {@code false} if absent
     * or corrupted (CRC32C failure is logged and skipped safely).
     */
    public boolean loadSection(long sectionKey, VoxelSection target) throws IOException {
        Path regionPath = regionPathForSection(sectionKey);
        ReentrantReadWriteLock lock = regionLocks.computeIfAbsent(regionPath, ignored -> new ReentrantReadWriteLock());
        lock.readLock().lock();
        try {
            if (!Files.exists(regionPath)) {
                return false;
            }
            Long2ObjectOpenHashMap<SectionCodec.EncodedSection> map = readRegionInternal(regionPath);
            SectionCodec.EncodedSection encoded = map.get(sectionKey);
            if (encoded == null) {
                return false;
            }
            try {
                SectionCodec.decodeInto(encoded, target);
                return true;
            } catch (IOException corrupted) {
                LOGGER.warn("Skipping corrupted section {} in {}: {}", LodSectionKey.format(sectionKey), regionPath, corrupted.getMessage());
                return false;
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Loads all valid persisted sections across {@code lod0..maxLod} into {@code world}, invoking
     * {@code onLoadedKey} for each decoded section key. Corrupted entries are logged and skipped.
     */
    public int loadAllIntoWorld(LodWorld world, int maxLod, LongConsumer onLoadedKey) {
        return loadAllIntoWorld(world, maxLod, 1, onLoadedKey);
    }

    /**
     * Loads all valid persisted sections across {@code lod0..maxLod} into {@code world} using up to
     * {@code workerThreads} parallel decoders, then invokes {@code onLoadedKey} for each decoded
     * section key. Corrupted entries are logged and skipped safely.
     */
    public int loadAllIntoWorld(LodWorld world, int maxLod, int workerThreads, LongConsumer onLoadedKey) {
        int cappedMax = Math.min(maxLod, LodSectionKey.MAX_LOD);
        List<Path> regionFiles = new ArrayList<>();
        for (int lod = LodSectionKey.MIN_LOD; lod <= cappedMax; lod++) {
            Path lodDir = rootDir.resolve("lod" + lod);
            if (!Files.isDirectory(lodDir)) {
                continue;
            }
            try (Stream<Path> files = Files.list(lodDir)) {
                for (Path regionPath : files.toList()) {
                    if (regionPath.getFileName().toString().endsWith(".smr")) {
                        regionFiles.add(regionPath);
                    }
                }
            } catch (IOException e) {
                LOGGER.warn("Failed scanning persisted LOD directory {}: {}", lodDir, e.getMessage());
            }
        }
        if (regionFiles.isEmpty()) {
            return 0;
        }

        int threads = Math.max(1, Math.min(workerThreads, regionFiles.size()));
        int loaded = 0;
        if (threads == 1) {
            for (Path regionPath : regionFiles) {
                LongArrayList keys = decodeRegionIntoWorld(world, regionPath);
                for (int i = 0; i < keys.size(); i++) {
                    onLoadedKey.accept(keys.getLong(i));
                }
                loaded += keys.size();
            }
            return loaded;
        }

        AtomicInteger counter = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "SeeMore-Hydrate-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
        try {
            List<Future<LongArrayList>> futures = new ArrayList<>(regionFiles.size());
            for (Path regionPath : regionFiles) {
                futures.add(pool.submit(() -> decodeRegionIntoWorld(world, regionPath)));
            }
            for (Future<LongArrayList> f : futures) {
                try {
                    LongArrayList keys = f.get();
                    for (int i = 0; i < keys.size(); i++) {
                        onLoadedKey.accept(keys.getLong(i));
                    }
                    loaded += keys.size();
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Throwable t) {
                    LOGGER.warn("Parallel region hydration worker failed: {}", t.getMessage());
                }
            }
        } finally {
            pool.shutdownNow();
        }
        return loaded;
    }

    private LongArrayList decodeRegionIntoWorld(LodWorld world, Path regionPath) {
        LongArrayList keys = new LongArrayList(256);
        ReentrantReadWriteLock lock = regionLocks.computeIfAbsent(regionPath, ignored -> new ReentrantReadWriteLock());
        lock.readLock().lock();
        try {
            byte[] bytes = Files.readAllBytes(regionPath);
            if (bytes.length < HEADER_BYTES) {
                LOGGER.warn("Ignoring truncated region header: {}", regionPath);
                return keys;
            }
            ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            int magic = buf.getInt();
            int version = buf.getInt();
            int count = buf.getInt();
            if (magic != REGION_MAGIC || version != REGION_VERSION || count < 0) {
                LOGGER.warn(
                        "Ignoring unrecognized region file {}: magic={} version={} count={}",
                        regionPath,
                        magic,
                        version,
                        count);
                return keys;
            }
            int indexEnd = HEADER_BYTES + count * ENTRY_HEADER_BYTES;
            if (indexEnd > bytes.length) {
                LOGGER.warn("Ignoring truncated region index table in {}", regionPath);
                return keys;
            }
            for (int i = 0; i < count; i++) {
                long key = buf.getLong();
                int offset = buf.getInt();
                int compLen = buf.getInt();
                int rawLen = buf.getInt();
                int crc = buf.getInt();
                byte codecId = buf.get();
                buf.get();
                buf.getShort();
                if (offset < indexEnd || compLen < 0 || offset + compLen > bytes.length) {
                    LOGGER.warn("Skipping out-of-bounds entry {} in {}", LodSectionKey.format(key), regionPath);
                    continue;
                }
                CompressionCodec codec = CompressionCodec.fromId(codecId);
                boolean ok = world.withSectionWrite(key, target -> {
                    try {
                        SectionCodec.decodeInto(key, codec, rawLen, crc, bytes, offset, compLen, target);
                        return true;
                    } catch (IOException corrupted) {
                        LOGGER.warn(
                                "Skipping corrupted persisted section {} in {}: {}",
                                LodSectionKey.format(key),
                                regionPath,
                                corrupted.getMessage());
                        return false;
                    }
                });
                if (ok) {
                    keys.add(key);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Failed reading persisted region {}: {}", regionPath, e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
        return keys;
    }

    private void writeRegionMerged(Path regionPath, Long2ObjectOpenHashMap<SectionCodec.EncodedSection> updates)
            throws IOException {
        ReentrantReadWriteLock lock = regionLocks.computeIfAbsent(regionPath, ignored -> new ReentrantReadWriteLock());
        lock.writeLock().lock();
        try {
            Long2ObjectOpenHashMap<SectionCodec.EncodedSection> merged =
                    Files.exists(regionPath) ? readRegionInternal(regionPath) : new Long2ObjectOpenHashMap<>();
            merged.putAll(updates);

            Path parent = regionPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            int count = merged.size();
            int dataOffset = HEADER_BYTES + count * ENTRY_HEADER_BYTES;
            int totalBytes = dataOffset;
            for (SectionCodec.EncodedSection s : merged.values()) {
                totalBytes += s.payload().length;
            }

            ByteBuffer out = ByteBuffer.allocate(totalBytes).order(ByteOrder.LITTLE_ENDIAN);
            out.putInt(REGION_MAGIC);
            out.putInt(REGION_VERSION);
            out.putInt(count);

            int cursor = dataOffset;
            SectionCodec.EncodedSection[] ordered = merged.values().toArray(new SectionCodec.EncodedSection[0]);
            for (SectionCodec.EncodedSection s : ordered) {
                out.putLong(s.sectionKey());
                out.putInt(cursor);
                out.putInt(s.payload().length);
                out.putInt(s.uncompressedLength());
                out.putInt(s.crc32c());
                out.put(s.codec().id());
                out.put((byte) 0);
                out.putShort((short) 0);
                cursor += s.payload().length;
            }
            for (SectionCodec.EncodedSection s : ordered) {
                out.put(s.payload());
            }
            out.flip();

            Path tmp = regionPath.resolveSibling(regionPath.getFileName() + ".tmp");
            try (FileChannel ch = FileChannel.open(
                    tmp,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                while (out.hasRemaining()) {
                    ch.write(out);
                }
                ch.force(true);
            }
            Files.move(tmp, regionPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            lock.writeLock().unlock();
        }
    }

    private Long2ObjectOpenHashMap<SectionCodec.EncodedSection> readRegionInternal(Path regionPath) throws IOException {
        byte[] bytes = Files.readAllBytes(regionPath);
        Long2ObjectOpenHashMap<SectionCodec.EncodedSection> result = new Long2ObjectOpenHashMap<>();
        if (bytes.length < HEADER_BYTES) {
            LOGGER.warn("Ignoring truncated region header: {}", regionPath);
            return result;
        }
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int magic = buf.getInt();
        int version = buf.getInt();
        int count = buf.getInt();
        if (magic != REGION_MAGIC || version != REGION_VERSION || count < 0) {
            LOGGER.warn("Ignoring unrecognized region file {}: magic={} version={} count={}", regionPath, magic, version, count);
            return result;
        }
        int indexEnd = HEADER_BYTES + count * ENTRY_HEADER_BYTES;
        if (indexEnd > bytes.length) {
            LOGGER.warn("Ignoring truncated region index table in {}", regionPath);
            return result;
        }
        for (int i = 0; i < count; i++) {
            long key = buf.getLong();
            int offset = buf.getInt();
            int compLen = buf.getInt();
            int rawLen = buf.getInt();
            int crc = buf.getInt();
            byte codecId = buf.get();
            buf.get();
            buf.getShort();
            if (offset < indexEnd || compLen < 0 || offset + compLen > bytes.length) {
                LOGGER.warn("Skipping out-of-bounds entry {} in {}", LodSectionKey.format(key), regionPath);
                continue;
            }
            byte[] payload = new byte[compLen];
            System.arraycopy(bytes, offset, payload, 0, compLen);
            result.put(
                    key,
                    new SectionCodec.EncodedSection(key, CompressionCodec.fromId(codecId), rawLen, payload, crc));
        }
        return result;
    }
}

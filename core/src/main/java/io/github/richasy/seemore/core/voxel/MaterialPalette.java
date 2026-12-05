package io.github.richasy.seemore.core.voxel;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.zip.CRC32C;

/**
 * Thread-safe monotonic registry mapping block states, biomes, and resolved GPU face materials.
 *
 * <p>Each resolved GPU material occupies 16 bytes ({@code uvec4}: topRGBA, sideRGBA, bottomRGBA,
 * flags) in the GPU {@code MaterialPaletteSSBO}. Untinted blocks share a single entry across all
 * biomes, while grass/foliage/water blocks resolve lazily per {@code (stateId, biomeId)} pair.
 */
public final class MaterialPalette {
    public static final int GPU_MATERIAL_STRIDE_BYTES = 16;
    public static final int FLAG_EMISSIVE = 1 << 4;
    public static final int FLAG_TINTED_TOP_ONLY = 1 << 5;
    public static final int DH_MATERIAL_SHIFT = 8;
    public static final int DH_MATERIAL_MASK = 0xF << DH_MATERIAL_SHIFT;

    public static final int DH_BLOCK_UNKNOWN = 0;
    public static final int DH_BLOCK_LEAVES = 1;
    public static final int DH_BLOCK_STONE = 2;
    public static final int DH_BLOCK_WOOD = 3;
    public static final int DH_BLOCK_METAL = 4;
    public static final int DH_BLOCK_DIRT = 5;
    public static final int DH_BLOCK_LAVA = 6;
    public static final int DH_BLOCK_DEEPSLATE = 7;
    public static final int DH_BLOCK_SNOW = 8;
    public static final int DH_BLOCK_SAND = 9;
    public static final int DH_BLOCK_TERRACOTTA = 10;
    public static final int DH_BLOCK_NETHER_STONE = 11;
    public static final int DH_BLOCK_WATER = 12;
    public static final int DH_BLOCK_GRASS = 13;
    public static final int DH_BLOCK_AIR = 14;
    public static final int DH_BLOCK_ILLUMINATED = 15;

    private static final int PALETTE_MAGIC = 0x534D_5031; // "SMP1"
    private static final int PALETTE_VERSION = 1;

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Object2IntOpenHashMap<String> stateKeyToId = new Object2IntOpenHashMap<>();
    private final List<BlockMaterialSpec> states = new ArrayList<>();

    private final Object2IntOpenHashMap<String> biomeKeyToId = new Object2IntOpenHashMap<>();
    private final List<BiomeTintSpec> biomes = new ArrayList<>();

    private final Long2IntOpenHashMap pairToMaterialId = new Long2IntOpenHashMap();
    private final List<GpuMaterialEntry> gpuMaterials = new ArrayList<>();
    private int gpuMaterialRevision;

    public MaterialPalette() {
        stateKeyToId.defaultReturnValue(-1);
        biomeKeyToId.defaultReturnValue(-1);
        pairToMaterialId.defaultReturnValue(-1);

        // ID 0 is always AIR / empty sentinel.
        states.add(new BlockMaterialSpec("minecraft:air", 0, 0, 0, 0, TintMode.NONE));
        stateKeyToId.put("minecraft:air", 0);

        biomes.add(new BiomeTintSpec("minecraft:plains", 0x91BD59, 0x77AB2F, 0x3F76E4));
        biomeKeyToId.put("minecraft:plains", 0);

        gpuMaterials.add(new GpuMaterialEntry(0, 0, 0, 0));
        gpuMaterialRevision = 1;
    }

    public int registerState(
            String stateKey,
            int topRgba,
            int sideRgba,
            int bottomRgba,
            int flags,
            TintMode tintMode) {
        lock.readLock().lock();
        try {
            int existing = stateKeyToId.getInt(stateKey);
            if (existing >= 0) {
                return existing;
            }
        } finally {
            lock.readLock().unlock();
        }

        lock.writeLock().lock();
        try {
            int existing = stateKeyToId.getInt(stateKey);
            if (existing >= 0) {
                return existing;
            }
            int id = states.size();
            states.add(new BlockMaterialSpec(stateKey, topRgba, sideRgba, bottomRgba, flags, tintMode));
            stateKeyToId.put(stateKey, id);
            return id;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public int registerBiome(String biomeKey, int grassRgb, int foliageRgb, int waterRgb) {
        lock.readLock().lock();
        try {
            int existing = biomeKeyToId.getInt(biomeKey);
            if (existing >= 0) {
                return existing;
            }
        } finally {
            lock.readLock().unlock();
        }

        lock.writeLock().lock();
        try {
            int existing = biomeKeyToId.getInt(biomeKey);
            if (existing >= 0) {
                return existing;
            }
            int id = biomes.size();
            biomes.add(new BiomeTintSpec(biomeKey, grassRgb & 0xFFFFFF, foliageRgb & 0xFFFFFF, waterRgb & 0xFFFFFF));
            biomeKeyToId.put(biomeKey, id);
            return id;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Resolves a {@code (stateId, biomeId)} pair into its compact 20-bit GPU {@code materialId}.
     */
    public int resolveGpuMaterialId(int stateId, int biomeId) {
        if (stateId <= 0) {
            return 0;
        }
        lock.readLock().lock();
        try {
            BlockMaterialSpec spec = states.get(stateId);
            int effectiveBiome = spec.tintMode() == TintMode.NONE ? 0 : biomeId;
            long pairKey = (((long) stateId) << 16) | (effectiveBiome & 0xFFFFL);
            int existing = pairToMaterialId.get(pairKey);
            if (existing >= 0) {
                return existing;
            }
        } finally {
            lock.readLock().unlock();
        }

        lock.writeLock().lock();
        try {
            BlockMaterialSpec spec = states.get(stateId);
            int effectiveBiome = spec.tintMode() == TintMode.NONE ? 0 : Math.min(biomeId, biomes.size() - 1);
            long pairKey = (((long) stateId) << 16) | (effectiveBiome & 0xFFFFL);
            int existing = pairToMaterialId.get(pairKey);
            if (existing >= 0) {
                return existing;
            }
            BiomeTintSpec biome = biomes.get(effectiveBiome);
            int top = spec.topRgba();
            int side = spec.sideRgba();
            int bottom = spec.bottomRgba();
            if (spec.tintMode() != TintMode.NONE) {
                int tintRgb = switch (spec.tintMode()) {
                    case GRASS -> biome.grassRgb();
                    case FOLIAGE -> biome.foliageRgb();
                    case WATER -> biome.waterRgb();
                    case NONE -> 0xFFFFFF;
                };
                top = multiplyRgbKeepAlpha(top, tintRgb);
                if ((spec.flags() & FLAG_TINTED_TOP_ONLY) == 0) {
                    side = multiplyRgbKeepAlpha(side, tintRgb);
                    bottom = multiplyRgbKeepAlpha(bottom, tintRgb);
                }
            }
            int matId = gpuMaterials.size();
            int dhMatId = inferDhMaterialId(spec.stateKey(), spec.flags());
            int gpuFlags = (spec.flags() & ~DH_MATERIAL_MASK) | ((dhMatId & 0xF) << DH_MATERIAL_SHIFT);
            gpuMaterials.add(new GpuMaterialEntry(top, side, bottom, gpuFlags));
            pairToMaterialId.put(pairKey, matId);
            gpuMaterialRevision++;
            return matId;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Classifies a Minecraft block state key and SeeMore flags into standard Iris/DH material IDs
     * ({@code DH_BLOCK_*}) so shaderpacks apply native water waves, foliage SSS, and emission masks.
     */
    public static int inferDhMaterialId(String stateKey, int flags) {
        if (stateKey == null || stateKey.isEmpty() || "minecraft:air".equals(stateKey)) {
            return DH_BLOCK_AIR;
        }
        if ("minecraft:water".equals(stateKey)
                || ((flags & VoxelData.FLAG_FLUID) != 0 && (flags & VoxelData.FLAG_TRANSLUCENT) != 0)) {
            return DH_BLOCK_WATER;
        }
        if ("minecraft:lava".equals(stateKey) || stateKey.contains("lava")) {
            return DH_BLOCK_LAVA;
        }
        if ((flags & FLAG_EMISSIVE) != 0) {
            return DH_BLOCK_ILLUMINATED;
        }
        if (stateKey.endsWith("_leaves") || stateKey.contains("leaves")) {
            return DH_BLOCK_LEAVES;
        }
        if (stateKey.contains("grass") || stateKey.contains("moss")) {
            return DH_BLOCK_GRASS;
        }
        if (stateKey.contains("snow")) {
            return DH_BLOCK_SNOW;
        }
        if (stateKey.contains("deepslate")) {
            return DH_BLOCK_DEEPSLATE;
        }
        if (stateKey.contains("terracotta")) {
            return DH_BLOCK_TERRACOTTA;
        }
        if (stateKey.contains("sand") && !stateKey.contains("sandstone")) {
            return DH_BLOCK_SAND;
        }
        if (stateKey.contains("dirt")
                || stateKey.contains("podzol")
                || stateKey.contains("mycelium")
                || stateKey.contains("mud")
                || stateKey.contains("farmland")
                || stateKey.contains("clay")) {
            return DH_BLOCK_DIRT;
        }
        if (stateKey.contains("netherrack")
                || stateKey.contains("blackstone")
                || stateKey.contains("basalt")
                || stateKey.contains("nylium")) {
            return DH_BLOCK_NETHER_STONE;
        }
        if (stateKey.contains("log")
                || stateKey.contains("wood")
                || stateKey.contains("planks")
                || stateKey.contains("stem")
                || stateKey.contains("hyphae")
                || stateKey.contains("bamboo")) {
            return DH_BLOCK_WOOD;
        }
        if (stateKey.contains("iron")
                || stateKey.contains("gold")
                || stateKey.contains("copper")
                || stateKey.contains("diamond")
                || stateKey.contains("emerald")
                || stateKey.contains("netherite")
                || stateKey.contains("anvil")) {
            return DH_BLOCK_METAL;
        }
        if (stateKey.contains("stone")
                || stateKey.contains("granite")
                || stateKey.contains("diorite")
                || stateKey.contains("andesite")
                || stateKey.contains("tuff")
                || stateKey.contains("calcite")
                || stateKey.contains("gravel")
                || stateKey.contains("ore")
                || stateKey.contains("prismarine")
                || stateKey.contains("brick")
                || stateKey.contains("bedrock")) {
            return DH_BLOCK_STONE;
        }
        return DH_BLOCK_UNKNOWN;
    }

    public int stateFlags(int stateId) {
        if (stateId <= 0) {
            return 0;
        }
        lock.readLock().lock();
        try {
            return stateId < states.size() ? states.get(stateId).flags() : 0;
        } finally {
            lock.readLock().unlock();
        }
    }

    public int gpuMaterialCount() {
        lock.readLock().lock();
        try {
            return gpuMaterials.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    public int gpuMaterialRevision() {
        lock.readLock().lock();
        try {
            return gpuMaterialRevision;
        } finally {
            lock.readLock().unlock();
        }
    }

    public GpuMaterialEntry gpuMaterial(int materialId) {
        lock.readLock().lock();
        try {
            return gpuMaterials.get(materialId);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Writes all GPU materials starting at {@code startIndex} into a little-endian destination buffer.
     *
     * @return number of materials written.
     */
    public int writeGpuMaterials(int startIndex, ByteBuffer dst) {
        lock.readLock().lock();
        try {
            int total = gpuMaterials.size();
            if (startIndex >= total) {
                return 0;
            }
            dst.order(ByteOrder.LITTLE_ENDIAN);
            int written = 0;
            for (int i = startIndex; i < total && dst.remaining() >= GPU_MATERIAL_STRIDE_BYTES; i++) {
                GpuMaterialEntry entry = gpuMaterials.get(i);
                dst.putInt(entry.topRgba());
                dst.putInt(entry.sideRgba());
                dst.putInt(entry.bottomRgba());
                dst.putInt(entry.flags());
                written++;
            }
            return written;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Persists this palette atomically with a CRC32C trailer.
     */
    public void saveAtomically(Path path) throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream(8192);
        lock.readLock().lock();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeInt(PALETTE_MAGIC);
            out.writeInt(PALETTE_VERSION);
            out.writeInt(states.size());
            for (BlockMaterialSpec spec : states) {
                out.writeUTF(spec.stateKey());
                out.writeInt(spec.topRgba());
                out.writeInt(spec.sideRgba());
                out.writeInt(spec.bottomRgba());
                out.writeInt(spec.flags());
                out.writeByte(spec.tintMode().id());
            }
            out.writeInt(biomes.size());
            for (BiomeTintSpec biome : biomes) {
                out.writeUTF(biome.biomeKey());
                out.writeInt(biome.grassRgb());
                out.writeInt(biome.foliageRgb());
                out.writeInt(biome.waterRgb());
            }
        } finally {
            lock.readLock().unlock();
        }

        byte[] payload = baos.toByteArray();
        CRC32C crc = new CRC32C();
        crc.update(payload);
        int checksum = (int) crc.getValue();

        ByteBuffer buf = ByteBuffer.allocate(payload.length + 4);
        buf.put(payload);
        buf.putInt(checksum);
        buf.flip();
        try (FileChannel ch = FileChannel.open(
                tmp,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            while (buf.hasRemaining()) {
                ch.write(buf);
            }
            ch.force(true);
        }
        Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Loads and CRC32C-verifies a persisted palette file.
     */
    public static MaterialPalette load(Path path) throws IOException {
        byte[] all = Files.readAllBytes(path);
        if (all.length < 16) {
            throw new IOException("Corrupted palette file (too short): " + path);
        }
        int payloadLen = all.length - 4;
        int storedCrc = ByteBuffer.wrap(all, payloadLen, 4).getInt();
        CRC32C crc = new CRC32C();
        crc.update(all, 0, payloadLen);
        if ((int) crc.getValue() != storedCrc) {
            throw new IOException("CRC32C mismatch loading palette: " + path);
        }

        MaterialPalette palette = new MaterialPalette();
        palette.lock.writeLock().lock();
        try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(all, 0, payloadLen))) {
            int magic = in.readInt();
            int version = in.readInt();
            if (magic != PALETTE_MAGIC || version != PALETTE_VERSION) {
                throw new IOException("Unsupported palette header: magic=" + magic + " version=" + version);
            }
            palette.states.clear();
            palette.stateKeyToId.clear();
            palette.biomes.clear();
            palette.biomeKeyToId.clear();
            palette.pairToMaterialId.clear();
            palette.gpuMaterials.clear();
            palette.gpuMaterials.add(new GpuMaterialEntry(0, 0, 0, 0));

            int stateCount = in.readInt();
            for (int i = 0; i < stateCount; i++) {
                String key = in.readUTF();
                int top = in.readInt();
                int side = in.readInt();
                int bottom = in.readInt();
                int flags = in.readInt();
                TintMode mode = TintMode.fromId(in.readUnsignedByte());
                palette.states.add(new BlockMaterialSpec(key, top, side, bottom, flags, mode));
                palette.stateKeyToId.put(key, i);
            }
            int biomeCount = in.readInt();
            for (int i = 0; i < biomeCount; i++) {
                String key = in.readUTF();
                int grass = in.readInt();
                int foliage = in.readInt();
                int water = in.readInt();
                palette.biomes.add(new BiomeTintSpec(key, grass, foliage, water));
                palette.biomeKeyToId.put(key, i);
            }
            palette.gpuMaterialRevision = 1;
        } finally {
            palette.lock.writeLock().unlock();
        }
        return palette;
    }

    /**
     * Packs RGBA channels (0..255) into little-endian GPU {@code uint} ({@code R | G<<8 | B<<16 | A<<24}).
     */
    public static int packRgba(int r, int g, int b, int a) {
        return (r & 0xFF) | ((g & 0xFF) << 8) | ((b & 0xFF) << 16) | ((a & 0xFF) << 24);
    }

    public static int multiplyRgbKeepAlpha(int baseRgba, int tintRgb) {
        int r = ((baseRgba & 0xFF) * ((tintRgb >>> 16) & 0xFF)) / 255;
        int g = (((baseRgba >>> 8) & 0xFF) * ((tintRgb >>> 8) & 0xFF)) / 255;
        int b = (((baseRgba >>> 16) & 0xFF) * (tintRgb & 0xFF)) / 255;
        int a = (baseRgba >>> 24) & 0xFF;
        return packRgba(r, g, b, a);
    }

    public record BlockMaterialSpec(
            String stateKey,
            int topRgba,
            int sideRgba,
            int bottomRgba,
            int flags,
            TintMode tintMode) {
    }

    public record BiomeTintSpec(String biomeKey, int grassRgb, int foliageRgb, int waterRgb) {
    }

    public record GpuMaterialEntry(int topRgba, int sideRgba, int bottomRgba, int flags) {
    }
}

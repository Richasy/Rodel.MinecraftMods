package io.github.richasy.rodel.ui.mc.render.diorama;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/**
 * Strictly read-only Minecraft 26.3 offline save extractor that reads the player's last location
 * and dimension from {@code level.dat} / {@code players/data/<uuid>.dat}, pulls only the 1–4
 * overlapping chunks from {@code dimensions/<ns>/<dim>/region/*.mca} (with legacy fallback),
 * applies smart ground anchoring & cave/interior cutaway, and caches a tiny ~5.5 KB
 * {@code rodel_diorama.bin} without ever mutating {@code level.dat} or region files.
 */
public final class WorldDioramaExtractor {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Diorama");

    private record AnchorLocation(double x, double y, double z, float yawDeg, String dimensionId, boolean hasPlayer) {}

    private record SectionSlice(DioramaBlockPalette.VoxelSpec[] palette, long[] packedData, int bitsPerEntry, int entriesPerLong) {
        DioramaBlockPalette.VoxelSpec sample(int lx, int ly, int lz) {
            if (palette == null || palette.length == 0) {
                return DioramaBlockPalette.VoxelSpec.AIR;
            }
            if (palette.length == 1 || packedData == null || packedData.length == 0) {
                return palette[0];
            }
            int idx = ((ly & 15) << 8) | ((lz & 15) << 4) | (lx & 15);
            int longIdx = idx / entriesPerLong;
            if (longIdx < 0 || longIdx >= packedData.length) {
                return DioramaBlockPalette.VoxelSpec.AIR;
            }
            int bitOffset = (idx % entriesPerLong) * bitsPerEntry;
            int mask = (1 << bitsPerEntry) - 1;
            int palIdx = (int) ((packedData[longIdx] >>> bitOffset) & mask);
            return (palIdx >= 0 && palIdx < palette.length) ? palette[palIdx] : DioramaBlockPalette.VoxelSpec.AIR;
        }
    }

    private record ParsedChunk(Map<Integer, SectionSlice> sections) {
        DioramaBlockPalette.VoxelSpec sample(int wx, int wy, int wz) {
            SectionSlice sec = sections.get(wy >> 4);
            if (sec == null) {
                return DioramaBlockPalette.VoxelSpec.AIR;
            }
            return sec.sample(wx & 15, wy & 15, wz & 15);
        }
    }

    private WorldDioramaExtractor() {}

    public static WorldDioramaData extractOrFallback(
        Path worldDir,
        long lastPlayedEpochMs,
        String gameModeId,
        boolean hardcore,
        UUID clientUuid
    ) {
        if (worldDir == null || !Files.isDirectory(worldDir)) {
            return WorldDioramaData.fallbackForMode(gameModeId, hardcore);
        }

        long newestSourceMs = Math.max(lastPlayedEpochMs, safeLastModifiedMs(worldDir.resolve("level.dat")));
        WorldDioramaData cached = WorldDioramaData.tryReadCache(worldDir, newestSourceMs);
        if (cached != null && cached.nonAirCount() >= 6) {
            return cached;
        }

        try {
            WorldDioramaData extracted = extractFromSave(worldDir, newestSourceMs, clientUuid);
            if (extracted != null && extracted.nonAirCount() >= 8) {
                extracted.writeCache(worldDir);
                return extracted;
            }
        } catch (Exception e) {
            LOGGER.debug("Offline diorama extraction fell back to sculpted emblem for {}: {}", worldDir.getFileName(), e.getMessage());
        }
        return WorldDioramaData.fallbackForMode(gameModeId, hardcore);
    }

    private static WorldDioramaData extractFromSave(Path worldDir, long sourceTimestampMs, UUID clientUuid) throws IOException {
        Path levelDat = worldDir.resolve("level.dat");
        if (!Files.isRegularFile(levelDat)) {
            return null;
        }
        CompoundTag root = NbtIo.readCompressed(levelDat, NbtAccounter.unlimitedHeap());
        CompoundTag data = root.getCompoundOrEmpty("Data");
        AnchorLocation anchor = resolveAnchorLocation(worldDir, data, clientUuid);
        if (anchor == null) {
            return null;
        }

        Path regionDir = resolveRegionDirectory(worldDir, anchor.dimensionId());
        if (regionDir == null || !Files.isDirectory(regionDir)) {
            return null;
        }

        int centerX = (int) Math.floor(anchor.x());
        int centerZ = (int) Math.floor(anchor.z());
        int playerBlockY = (int) Math.floor(anchor.y());
        int halfX = WorldDioramaData.SIZE_X / 2; // 5
        int halfZ = WorldDioramaData.SIZE_Z / 2; // 5

        int minChunkX = (centerX - halfX) >> 4;
        int maxChunkX = (centerX + halfX) >> 4;
        int minChunkZ = (centerZ - halfZ) >> 4;
        int maxChunkZ = (centerZ + halfZ) >> 4;

        // Parse only the 1..4 overlapping chunks (keeping vertical search sections available for ground anchoring).
        int minSecY = (playerBlockY - 30) >> 4;
        int maxSecY = (playerBlockY + 12) >> 4;
        Map<Long, ParsedChunk> chunks = new HashMap<>(4);
        for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
            for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                ParsedChunk parsed = readChunkSectionsReadOnly(regionDir, cx, cz, minSecY, maxSecY);
                if (parsed != null) {
                    chunks.put(chunkKey(cx, cz), parsed);
                }
            }
        }
        if (chunks.isEmpty()) {
            return null;
        }

        // Smart vertical ground anchoring: if player was flying in Creative above terrain, drop slice to ground!
        int groundY = playerBlockY;
        if (sampleWorld(chunks, centerX, playerBlockY - 1, centerZ).shape() == WorldDioramaData.SHAPE_AIR) {
            for (int dy = 1; dy <= 24; dy++) {
                int probeY = playerBlockY - dy;
                byte sh = sampleWorld(chunks, centerX, probeY, centerZ).shape();
                if (sh != WorldDioramaData.SHAPE_AIR && sh != WorldDioramaData.SHAPE_PLANT) {
                    groundY = probeY + 1;
                    break;
                }
            }
        }
        int originY = groundY - 3;
        int originX = centerX - halfX;
        int originZ = centerZ - halfZ;

        WorldDioramaData diorama = new WorldDioramaData();
        diorama.setDimensionKind(dimensionKindFromId(anchor.dimensionId()));
        diorama.setFromRealWorld(true);
        diorama.setSourceTimestampMs(sourceTimestampMs > 0L ? sourceTimestampMs : System.currentTimeMillis());

        for (int ly = 0; ly < WorldDioramaData.SIZE_Y; ly++) {
            int wy = originY + ly;
            for (int lz = 0; lz < WorldDioramaData.SIZE_Z; lz++) {
                int wz = originZ + lz;
                for (int lx = 0; lx < WorldDioramaData.SIZE_X; lx++) {
                    int wx = originX + lx;
                    DioramaBlockPalette.VoxelSpec spec = sampleWorld(chunks, wx, wy, wz);
                    if (spec.shape() != WorldDioramaData.SHAPE_AIR) {
                        diorama.setVoxel(lx, ly, lz, spec.rgb(), spec.shape(), spec.material());
                    }
                }
            }
        }

        float px = clamp((float) (anchor.x() - originX), 1.0f, WorldDioramaData.SIZE_X - 1.0f);
        float pz = clamp((float) (anchor.z() - originZ), 1.0f, WorldDioramaData.SIZE_Z - 1.0f);
        float py = clamp((float) (anchor.y() - originY), 0.5f, WorldDioramaData.SIZE_Y - 2.2f);
        // If player was flying way above the anchored ground slice, perch them neatly on the ground anchor.
        if (anchor.y() - originY > WorldDioramaData.SIZE_Y - 2.0) {
            py = 3.0f;
        }
        diorama.setPlayer(px, py, pz, anchor.yawDeg(), anchor.hasPlayer());
        diorama.applySmartCutawayIfEnclosed();
        diorama.sculptLegoSilhouette();
        return diorama;
    }

    private static DioramaBlockPalette.VoxelSpec sampleWorld(Map<Long, ParsedChunk> chunks, int wx, int wy, int wz) {
        ParsedChunk chunk = chunks.get(chunkKey(wx >> 4, wz >> 4));
        return chunk != null ? chunk.sample(wx, wy, wz) : DioramaBlockPalette.VoxelSpec.AIR;
    }

    private static AnchorLocation resolveAnchorLocation(Path worldDir, CompoundTag data, UUID clientUuid) {
        // 1. MC 26.3 singleplayer_uuid -> players/data/<uuid>.dat (or legacy playerdata/)
        Optional<int[]> spUuidArr = data.getIntArray("singleplayer_uuid");
        if (spUuidArr.isPresent() && spUuidArr.get().length == 4) {
            UUID spUuid = UUIDUtil.uuidFromIntArray(spUuidArr.get());
            AnchorLocation loc = tryReadPlayerFile(worldDir, spUuid);
            if (loc != null) {
                return loc;
            }
        }

        // 2. Currently logged-in client UUID
        if (clientUuid != null) {
            AnchorLocation loc = tryReadPlayerFile(worldDir, clientUuid);
            if (loc != null) {
                return loc;
            }
        }

        // 3. Newest *.dat in players/data/ or playerdata/
        AnchorLocation newest = tryReadNewestPlayerFile(worldDir.resolve("players").resolve("data"));
        if (newest != null) {
            return newest;
        }
        newest = tryReadNewestPlayerFile(worldDir.resolve("playerdata"));
        if (newest != null) {
            return newest;
        }

        // 4. Legacy singleplayer Data.Player embedded in level.dat
        Optional<CompoundTag> embeddedPlayer = data.getCompound("Player");
        if (embeddedPlayer.isPresent()) {
            AnchorLocation loc = parsePlayerCompound(embeddedPlayer.get());
            if (loc != null) {
                return loc;
            }
        }

        // 5. Fallback: MC 26.3 Data.spawn { pos: int[3], dimension: string, yaw: float }
        Optional<CompoundTag> spawnTag = data.getCompound("spawn");
        if (spawnTag.isPresent()) {
            CompoundTag sp = spawnTag.get();
            Optional<int[]> pos = sp.getIntArray("pos");
            if (pos.isPresent() && pos.get().length == 3) {
                int[] p = pos.get();
                String dim = sp.getStringOr("dimension", "minecraft:overworld");
                float yaw = sp.getFloatOr("yaw", 0f);
                return new AnchorLocation(p[0] + 0.5, p[1], p[2] + 0.5, yaw, dim, false);
            }
        }

        // 6. Legacy SpawnX/SpawnY/SpawnZ
        if (data.contains("SpawnX") && data.contains("SpawnY") && data.contains("SpawnZ")) {
            return new AnchorLocation(
                data.getIntOr("SpawnX", 0) + 0.5,
                data.getIntOr("SpawnY", 64),
                data.getIntOr("SpawnZ", 0) + 0.5,
                data.getFloatOr("SpawnAngle", 0f),
                "minecraft:overworld",
                false
            );
        }
        return null;
    }

    private static AnchorLocation tryReadPlayerFile(Path worldDir, UUID uuid) {
        String name = uuid.toString() + ".dat";
        Path p26 = worldDir.resolve("players").resolve("data").resolve(name);
        if (Files.isRegularFile(p26)) {
            AnchorLocation loc = readPlayerDat(p26);
            if (loc != null) {
                return loc;
            }
        }
        Path legacy = worldDir.resolve("playerdata").resolve(name);
        if (Files.isRegularFile(legacy)) {
            return readPlayerDat(legacy);
        }
        return null;
    }

    private static AnchorLocation tryReadNewestPlayerFile(Path dir) {
        if (!Files.isDirectory(dir)) {
            return null;
        }
        try (Stream<Path> files = Files.list(dir)) {
            Optional<Path> latest = files
                .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".dat"))
                .max(Comparator.comparingLong(WorldDioramaExtractor::safeLastModifiedMs));
            if (latest.isPresent()) {
                return readPlayerDat(latest.get());
            }
        } catch (IOException ignored) {
            // Fallback cleanly.
        }
        return null;
    }

    private static AnchorLocation readPlayerDat(Path playerDat) {
        try {
            CompoundTag tag = NbtIo.readCompressed(playerDat, NbtAccounter.unlimitedHeap());
            return parsePlayerCompound(tag);
        } catch (IOException ignored) {
            return null;
        }
    }

    private static AnchorLocation parsePlayerCompound(CompoundTag tag) {
        ListTag pos = tag.getListOrEmpty("Pos");
        if (pos.size() < 3) {
            return null;
        }
        double x = pos.getDoubleOr(0, 0.0);
        double y = pos.getDoubleOr(1, 64.0);
        double z = pos.getDoubleOr(2, 0.0);
        ListTag rot = tag.getListOrEmpty("Rotation");
        float yaw = rot.size() >= 1 ? rot.getFloatOr(0, 0f) : 0f;
        String dim = tag.getStringOr("Dimension", "minecraft:overworld");
        return new AnchorLocation(x, y, z, yaw, dim, true);
    }

    private static Path resolveRegionDirectory(Path worldDir, String dimensionId) {
        Identifier id = Identifier.tryParse(dimensionId != null ? dimensionId : "minecraft:overworld");
        if (id == null) {
            id = Identifier.withDefaultNamespace("overworld");
        }
        // MC 26.3 unified dimension storage layout: dimensions/<namespace>/<path>/region
        Path modern = worldDir.resolve("dimensions").resolve(id.getNamespace()).resolve(id.getPath()).resolve("region");
        if (Files.isDirectory(modern)) {
            return modern;
        }
        // Legacy layout fallback
        String str = id.toString();
        if ("minecraft:overworld".equals(str)) {
            Path legacy = worldDir.resolve("region");
            if (Files.isDirectory(legacy)) {
                return legacy;
            }
        } else if ("minecraft:the_nether".equals(str)) {
            Path legacy = worldDir.resolve("DIM-1").resolve("region");
            if (Files.isDirectory(legacy)) {
                return legacy;
            }
        } else if ("minecraft:the_end".equals(str)) {
            Path legacy = worldDir.resolve("DIM1").resolve("region");
            if (Files.isDirectory(legacy)) {
                return legacy;
            }
        }
        return null;
    }

    private static ParsedChunk readChunkSectionsReadOnly(Path regionDir, int cx, int cz, int minSecY, int maxSecY) {
        int rx = cx >> 5;
        int rz = cz >> 5;
        Path mca = regionDir.resolve("r." + rx + "." + rz + ".mca");
        if (!Files.isRegularFile(mca)) {
            return null;
        }
        try (FileChannel channel = FileChannel.open(mca, StandardOpenOption.READ)) {
            long fileSize = channel.size();
            if (fileSize < 8192L) {
                return null;
            }
            int localIdx = (cx & 31) + ((cz & 31) << 5);
            ByteBuffer locBuf = ByteBuffer.allocate(4);
            readFully(channel, locBuf, localIdx * 4L);
            int loc = locBuf.getInt(0);
            int sectorOffset = loc >>> 8;
            int sectorCount = loc & 0xFF;
            if (sectorOffset < 2 || sectorCount == 0) {
                return null;
            }
            long byteOffset = (long) sectorOffset * 4096L;
            if (byteOffset + 5L > fileSize) {
                return null;
            }

            ByteBuffer hdrBuf = ByteBuffer.allocate(5);
            readFully(channel, hdrBuf, byteOffset);
            int payloadLen = hdrBuf.getInt(0) - 1;
            int compressionType = hdrBuf.get(4) & 0xFF;
            if (payloadLen <= 0 || payloadLen > 16 * 1024 * 1024 || byteOffset + 5L + payloadLen > fileSize) {
                return null;
            }
            if ((compressionType & 0x80) != 0) {
                // External oversized chunk (.mcc) — skip cleanly.
                return null;
            }

            ByteBuffer compBuf = ByteBuffer.allocate(payloadLen);
            readFully(channel, compBuf, byteOffset + 5L);
            InputStream raw = new ByteArrayInputStream(compBuf.array());
            InputStream decoded = switch (compressionType) {
                case 1 -> new GZIPInputStream(raw);
                case 2 -> new InflaterInputStream(raw);
                case 3 -> raw;
                default -> null;
            };
            if (decoded == null) {
                return null;
            }

            CompoundTag chunkTag;
            try (DataInputStream dis = new DataInputStream(new BufferedInputStream(decoded))) {
                chunkTag = NbtIo.read(dis, NbtAccounter.unlimitedHeap());
            }
            return parseChunkTag(chunkTag, minSecY, maxSecY);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static ParsedChunk parseChunkTag(CompoundTag chunkTag, int minSecY, int maxSecY) {
        ListTag sectionsList = chunkTag.getListOrEmpty("sections");
        if (sectionsList.isEmpty()) {
            return null;
        }
        Map<Integer, SectionSlice> map = new HashMap<>(sectionsList.size());
        for (int i = 0; i < sectionsList.size(); i++) {
            CompoundTag sec = sectionsList.getCompoundOrEmpty(i);
            int secY = sec.getByte("Y").map(Byte::intValue).orElseGet(() -> sec.getIntOr("Y", 0));
            if (secY < minSecY || secY > maxSecY) {
                continue;
            }

            String primaryBiome = "minecraft:plains";
            CompoundTag biomes = sec.getCompoundOrEmpty("biomes");
            ListTag biomePal = biomes.getListOrEmpty("palette");
            if (!biomePal.isEmpty()) {
                primaryBiome = extractStringEntry(biomePal.get(0), "minecraft:plains");
            }

            CompoundTag blockStates = sec.getCompoundOrEmpty("block_states");
            ListTag palList = blockStates.getListOrEmpty("palette");
            if (palList.isEmpty()) {
                continue;
            }

            int palSize = palList.size();
            DioramaBlockPalette.VoxelSpec[] palette = new DioramaBlockPalette.VoxelSpec[palSize];
            for (int p = 0; p < palSize; p++) {
                palette[p] = parsePaletteEntry(palList.get(p), primaryBiome);
            }

            long[] data = blockStates.getLongArray("data").orElse(null);
            int bits = palSize <= 1 ? 0 : Math.max(4, 32 - Integer.numberOfLeadingZeros(palSize - 1));
            int perLong = bits > 0 ? (64 / bits) : 1;
            map.put(secY, new SectionSlice(palette, data, bits, perLong));
        }
        return map.isEmpty() ? null : new ParsedChunk(map);
    }

    private static DioramaBlockPalette.VoxelSpec parsePaletteEntry(Tag entry, String biomeId) {
        if (entry == null) {
            return DioramaBlockPalette.VoxelSpec.AIR;
        }
        // MC 26.3 stores default-state blocks directly as unwrapped StringTag entries in palette!
        Optional<String> directStr = entry.asString();
        if (directStr.isPresent()) {
            return DioramaBlockPalette.resolve(directStr.get(), "", biomeId);
        }
        Optional<CompoundTag> compOpt = entry.asCompound();
        if (compOpt.isEmpty()) {
            return DioramaBlockPalette.VoxelSpec.AIR;
        }
        CompoundTag comp = compOpt.get();
        // Support MC 26.3 lowercase "id"/"properties" AND pre-26.3 "Name"/"Properties" AND wrapper "".
        String blockId = comp.getString("id")
            .or(() -> comp.getString("Name"))
            .or(() -> comp.getString(""))
            .orElse("");
        if (blockId.isEmpty()) {
            return DioramaBlockPalette.VoxelSpec.AIR;
        }
        CompoundTag props = comp.getCompound("properties")
            .or(() -> comp.getCompound("Properties"))
            .orElse(null);
        String halfOrType = "";
        if (props != null) {
            halfOrType = props.getString("type")
                .or(() -> props.getString("half"))
                .orElse("");
        }
        return DioramaBlockPalette.resolve(blockId, halfOrType, biomeId);
    }

    private static String extractStringEntry(Tag tag, String fallback) {
        if (tag == null) {
            return fallback;
        }
        Optional<String> s = tag.asString();
        if (s.isPresent()) {
            return s.get();
        }
        Optional<CompoundTag> c = tag.asCompound();
        if (c.isPresent()) {
            return c.get().getString("").or(() -> c.get().getString("id")).orElse(fallback);
        }
        return fallback;
    }

    private static void readFully(FileChannel channel, ByteBuffer dst, long position) throws IOException {
        long pos = position;
        while (dst.hasRemaining()) {
            int read = channel.read(dst, pos);
            if (read < 0) {
                throw new IOException("Unexpected EOF reading region file");
            }
            pos += read;
        }
    }

    private static byte dimensionKindFromId(String dimId) {
        String d = dimId != null ? dimId.toLowerCase(Locale.ROOT) : "";
        if (d.contains("nether")) {
            return WorldDioramaData.DIM_NETHER;
        }
        if (d.contains("the_end") || d.endsWith(":end")) {
            return WorldDioramaData.DIM_END;
        }
        return WorldDioramaData.DIM_OVERWORLD;
    }

    private static long safeLastModifiedMs(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.getLastModifiedTime(file).toMillis() : 0L;
        } catch (IOException ignored) {
            return 0L;
        }
    }

    private static long chunkKey(int cx, int cz) {
        return (((long) cx) << 32) | (cz & 0xFFFFFFFFL);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}

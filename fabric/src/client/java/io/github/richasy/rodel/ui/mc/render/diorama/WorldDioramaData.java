package io.github.richasy.rodel.ui.mc.render.diorama;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Compact 11x9x11 voxel snapshot around a player's saved world location used to sculpt a 3D
 * tabletop figurine on the Singleplayer World Hub. Supports fast vanilla-safe caching in
 * {@code saves/<levelId>/rodel_diorama.bin} without ever modifying {@code level.dat}.
 */
public final class WorldDioramaData {
    public static final int SIZE_X = 11;
    public static final int SIZE_Y = 9;
    public static final int SIZE_Z = 11;
    public static final int VOLUME = SIZE_X * SIZE_Y * SIZE_Z;

    public static final String CACHE_FILE_NAME = "rodel_diorama.bin";
    private static final int MAGIC = 0x5244494F; // "RDIO"
    private static final short FORMAT_VERSION = 3;

    // Voxel shapes
    public static final byte SHAPE_AIR = 0;
    public static final byte SHAPE_FULL = 1;
    public static final byte SHAPE_SLAB_BOTTOM = 2;
    public static final byte SHAPE_SLAB_TOP = 3;
    public static final byte SHAPE_FOLIAGE = 4;
    public static final byte SHAPE_WATER = 5;
    public static final byte SHAPE_PLANT = 6;
    public static final byte SHAPE_POST = 7;
    public static final byte SHAPE_TORCH = 8;
    public static final byte SHAPE_CARPET = 9;
    public static final byte SHAPE_GLASS = 10;
    public static final byte SHAPE_EMISSIVE_FULL = 11;
    public static final byte SHAPE_STALK = 12;

    // Shader material classes (must match rodel_diorama3d.fsh)
    public static final byte MAT_STONE = 0;
    public static final byte MAT_GRASS_EARTH = 1;
    public static final byte MAT_WOOD = 2;
    public static final byte MAT_FOLIAGE = 3;
    public static final byte MAT_WATER = 4;
    public static final byte MAT_EMISSIVE = 5;
    public static final byte MAT_METAL = 6;
    public static final byte MAT_PLINTH = 7;
    public static final byte MAT_PLAYER = 8;
    public static final byte MAT_SHADOW = 9;
    public static final byte MAT_GLASS = 10;

    // Dimension atmospheres
    public static final byte DIM_OVERWORLD = 0;
    public static final byte DIM_NETHER = 1;
    public static final byte DIM_END = 2;

    private final int[] rgb = new int[VOLUME];
    private final byte[] shape = new byte[VOLUME];
    private final byte[] material = new byte[VOLUME];

    private byte dimensionKind = DIM_OVERWORLD;
    private float playerLocalX = SIZE_X * 0.5f;
    private float playerLocalY = 3.0f;
    private float playerLocalZ = SIZE_Z * 0.5f;
    private float playerYawDeg;
    private boolean showPlayer;
    private boolean fromRealWorld;
    private long sourceTimestampMs;

    public static int index(int x, int y, int z) {
        return (y * SIZE_Z + z) * SIZE_X + x;
    }

    public static boolean inBounds(int x, int y, int z) {
        return x >= 0 && x < SIZE_X && y >= 0 && y < SIZE_Y && z >= 0 && z < SIZE_Z;
    }

    public void setVoxel(int x, int y, int z, int rgb24, byte voxelShape, byte matClass) {
        if (!inBounds(x, y, z)) {
            return;
        }
        int idx = index(x, y, z);
        this.rgb[idx] = rgb24 & 0xFFFFFF;
        this.shape[idx] = voxelShape;
        this.material[idx] = matClass;
    }

    public int rgb(int x, int y, int z) {
        return inBounds(x, y, z) ? rgb[index(x, y, z)] : 0;
    }

    public byte shape(int x, int y, int z) {
        return inBounds(x, y, z) ? shape[index(x, y, z)] : SHAPE_AIR;
    }

    public byte material(int x, int y, int z) {
        return inBounds(x, y, z) ? material[index(x, y, z)] : MAT_STONE;
    }

    public boolean isOpaqueFull(int x, int y, int z) {
        byte s = shape(x, y, z);
        return s == SHAPE_FULL || s == SHAPE_EMISSIVE_FULL || s == SHAPE_FOLIAGE;
    }

    public boolean isSolidOccluder(int x, int y, int z) {
        byte s = shape(x, y, z);
        return s == SHAPE_FULL || s == SHAPE_EMISSIVE_FULL;
    }

    public boolean isEmissive(int x, int y, int z) {
        byte s = shape(x, y, z);
        return s == SHAPE_TORCH || s == SHAPE_EMISSIVE_FULL || material(x, y, z) == MAT_EMISSIVE;
    }

    public byte dimensionKind() {
        return dimensionKind;
    }

    public void setDimensionKind(byte dimensionKind) {
        this.dimensionKind = dimensionKind;
    }

    public float playerLocalX() {
        return playerLocalX;
    }

    public float playerLocalY() {
        return playerLocalY;
    }

    public float playerLocalZ() {
        return playerLocalZ;
    }

    public float playerYawDeg() {
        return playerYawDeg;
    }

    public boolean showPlayer() {
        return showPlayer;
    }

    public void setPlayer(float localX, float localY, float localZ, float yawDeg, boolean show) {
        this.playerLocalX = localX;
        this.playerLocalY = localY;
        this.playerLocalZ = localZ;
        this.playerYawDeg = yawDeg;
        this.showPlayer = show;
    }

    public boolean isFromRealWorld() {
        return fromRealWorld;
    }

    public void setFromRealWorld(boolean fromRealWorld) {
        this.fromRealWorld = fromRealWorld;
    }

    public long sourceTimestampMs() {
        return sourceTimestampMs;
    }

    public void setSourceTimestampMs(long sourceTimestampMs) {
        this.sourceTimestampMs = sourceTimestampMs;
    }

    public int nonAirCount() {
        int count = 0;
        for (byte s : shape) {
            if (s != SHAPE_AIR) {
                count++;
            }
        }
        return count;
    }

    /**
     * Applies an architectural open-top + front-corner isometric cutaway when the player stood
     * under a roof or underground so caves, mines, and interiors remain readable instead of looking
     * like a sealed solid block cube.
     */
    public void applySmartCutawayIfEnclosed() {
        int topSolid = 0;
        int topTotal = 0;
        for (int z = 2; z <= SIZE_Z - 3; z++) {
            for (int x = 2; x <= SIZE_X - 3; x++) {
                topTotal++;
                if (isOpaqueFull(x, SIZE_Y - 1, z) || isOpaqueFull(x, SIZE_Y - 2, z)) {
                    topSolid++;
                }
            }
        }
        if (topTotal == 0 || (float) topSolid / (float) topTotal < 0.45f) {
            return;
        }

        int cutTopY = Math.min(SIZE_Y - 1, Math.max(5, Math.round(playerLocalY) + 3));
        for (int y = cutTopY; y < SIZE_Y; y++) {
            for (int z = 0; z < SIZE_Z; z++) {
                for (int x = 0; x < SIZE_X; x++) {
                    setVoxel(x, y, z, 0, SHAPE_AIR, MAT_STONE);
                }
            }
        }

        // Gently step down camera-facing (+X / +Z) perimeter walls so the player interior is clearly visible.
        int waistY = Math.max(2, Math.round(playerLocalY) + 1);
        for (int y = waistY; y < cutTopY; y++) {
            for (int z = 0; z < SIZE_Z; z++) {
                for (int x = 0; x < SIZE_X; x++) {
                    boolean frontEdge = (x >= SIZE_X - 2) || (z >= SIZE_Z - 2);
                    if (frontEdge && isOpaqueFull(x, y, z) && !isEmissive(x, y, z)) {
                        if (y > waistY || x == SIZE_X - 1 || z == SIZE_Z - 1) {
                            setVoxel(x, y, z, 0, SHAPE_AIR, MAT_STONE);
                        }
                    }
                }
            }
        }
    }

    /**
     * Shapes the sampled terrain into a complete, cohesive LEGO collector's diorama vignette with
     * zero harsh flat knife-cut perimeter walls, zero floating chopped edge leaves, solid base
     * foundations, and organically finished tree & bamboo crowns.
     */
    public void sculptLegoSilhouette() {
        // 1. Fill hollow air gaps beneath exposed terrain columns so hills never float off the baseplate.
        int defaultFoundation = dimensionKind == DIM_NETHER ? 0x6E383C
            : (dimensionKind == DIM_END ? 0xDDD8A8 : 0x8F98A3);
        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                int lowestSolid = -1;
                for (int y = 0; y < SIZE_Y; y++) {
                    if (shape(x, y, z) != SHAPE_AIR) {
                        lowestSolid = y;
                        break;
                    }
                }
                if (lowestSolid > 0) {
                    int fillRgb = rgb(x, lowestSolid, z);
                    byte lowestMat = material(x, lowestSolid, z);
                    int baseRgb = (lowestMat == MAT_GRASS_EARTH) ? 0x9B6A42
                        : (lowestMat == MAT_WATER ? 0xC8B488 : (fillRgb != 0 ? fillRgb : defaultFoundation));
                    for (int y = 0; y < lowestSolid; y++) {
                        setVoxel(x, y, z, baseRgb, SHAPE_FULL, MAT_STONE);
                    }
                }
            }
        }

        // 2. Compute anchor terrain height near the center for natural perimeter stepping.
        int sumH = 0;
        int cntH = 0;
        for (int z = 3; z <= SIZE_Z - 4; z++) {
            for (int x = 3; x <= SIZE_X - 4; x++) {
                for (int y = SIZE_Y - 1; y >= 0; y--) {
                    if (isSolidOccluder(x, y, z)) {
                        sumH += y;
                        cntH++;
                        break;
                    }
                }
            }
        }
        int centerGroundY = cntH > 0 ? Math.max(1, Math.min(4, Math.round((float) sumH / cntH))) : 2;

        // 3. Softly terrace towering knife-cut outer terrain edges into natural LEGO stepped slopes.
        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                int edgeDist = Math.min(Math.min(x, SIZE_X - 1 - x), Math.min(z, SIZE_Z - 1 - z));
                boolean corner = (x <= 1 || x >= SIZE_X - 2) && (z <= 1 || z >= SIZE_Z - 2);
                int maxSolidY;
                if (edgeDist == 0) {
                    maxSolidY = corner ? Math.max(1, centerGroundY - 1) : Math.max(2, centerGroundY);
                } else if (edgeDist == 1) {
                    maxSolidY = corner ? Math.max(2, centerGroundY + 1) : Math.max(3, centerGroundY + 2);
                } else {
                    continue;
                }

                int topSolidY = -1;
                for (int y = SIZE_Y - 1; y >= 0; y--) {
                    byte sh = shape(x, y, z);
                    if (sh == SHAPE_FULL || sh == SHAPE_SLAB_BOTTOM || sh == SHAPE_SLAB_TOP) {
                        topSolidY = y;
                        break;
                    }
                }
                if (topSolidY > maxSolidY) {
                    int topRgb = rgb(x, topSolidY, z);
                    byte topMat = material(x, topSolidY, z);
                    for (int y = maxSolidY + 1; y < SIZE_Y; y++) {
                        byte sh = shape(x, y, z);
                        if (sh != SHAPE_AIR && sh != SHAPE_TORCH && sh != SHAPE_EMISSIVE_FULL) {
                            setVoxel(x, y, z, 0, SHAPE_AIR, MAT_STONE);
                        }
                    }
                    // Preserve natural biome grass/snow/sand cap on the newly exposed stepped terrace!
                    if (shape(x, maxSolidY, z) == SHAPE_FULL && topMat == MAT_GRASS_EARTH) {
                        setVoxel(x, maxSolidY, z, topRgb, SHAPE_FULL, MAT_GRASS_EARTH);
                    }
                }
            }
        }

        // 4. Cap outer bamboo/stalks at staggered organic heights so nothing gets sheared flat at the ceiling!
        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                int edgeDist = Math.min(Math.min(x, SIZE_X - 1 - x), Math.min(z, SIZE_Z - 1 - z));
                int hash = Math.abs((x * 37 + z * 91) % 3);
                int maxStalkY = (edgeDist == 0) ? (4 + (hash % 2))
                    : (edgeDist == 1 ? (5 + (hash % 2)) : (SIZE_Y - 2 - (hash == 0 ? 1 : 0)));
                for (int y = maxStalkY + 1; y < SIZE_Y; y++) {
                    if (shape(x, y, z) == SHAPE_STALK) {
                        setVoxel(x, y, z, 0, SHAPE_AIR, MAT_STONE);
                    }
                }
            }
        }

        // 5. Gently dome tree foliage canopies that touch the top ceiling so trees never look flat-chopped.
        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                if (shape(x, SIZE_Y - 1, z) == SHAPE_FOLIAGE) {
                    int neighbors = 0;
                    if (shape(x + 1, SIZE_Y - 1, z) == SHAPE_FOLIAGE) neighbors++;
                    if (shape(x - 1, SIZE_Y - 1, z) == SHAPE_FOLIAGE) neighbors++;
                    if (shape(x, SIZE_Y - 1, z + 1) == SHAPE_FOLIAGE) neighbors++;
                    if (shape(x, SIZE_Y - 1, z - 1) == SHAPE_FOLIAGE) neighbors++;
                    boolean onPerimeter = x == 0 || x == SIZE_X - 1 || z == 0 || z == SIZE_Z - 1;
                    if (neighbors <= 2 || onPerimeter) {
                        setVoxel(x, SIZE_Y - 1, z, 0, SHAPE_AIR, MAT_STONE);
                    }
                }
            }
        }

        // 6. Prune orphaned floating edge fragments disconnected from the ground baseplate (e.g. chopped outside tree leaves).
        boolean[] visited = new boolean[VOLUME];
        int[] queue = new int[VOLUME];
        int qHead = 0;
        int qTail = 0;
        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                int idx = index(x, 0, z);
                if (shape[idx] != SHAPE_AIR) {
                    visited[idx] = true;
                    queue[qTail++] = idx;
                }
            }
        }
        while (qHead < qTail) {
            int cur = queue[qHead++];
            int cx = cur % SIZE_X;
            int cz = (cur / SIZE_X) % SIZE_Z;
            int cy = cur / (SIZE_X * SIZE_Z);
            boolean curLeaf = shape[cur] == SHAPE_FOLIAGE;
            for (int dy = -1; dy <= 1; dy++) {
                int ny = cy + dy;
                if (ny < 0 || ny >= SIZE_Y) continue;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = cz + dz;
                    if (nz < 0 || nz >= SIZE_Z) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = cx + dx;
                        if (nx < 0 || nx >= SIZE_X) continue;
                        int manhattan = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (manhattan == 0) continue;
                        int nIdx = index(nx, ny, nz);
                        if (visited[nIdx] || shape[nIdx] == SHAPE_AIR) continue;
                        // 6-connected for normal blocks; allow 2-axis diagonal bridges for organic tree canopies.
                        if (manhattan == 1 || (manhattan == 2 && (curLeaf || shape[nIdx] == SHAPE_FOLIAGE))) {
                            visited[nIdx] = true;
                            queue[qTail++] = nIdx;
                        }
                    }
                }
            }
        }
        for (int i = 0; i < VOLUME; i++) {
            if (!visited[i] && shape[i] != SHAPE_AIR) {
                rgb[i] = 0;
                shape[i] = SHAPE_AIR;
                material[i] = MAT_STONE;
            }
        }
    }

    /**
     * Writes this diorama snapshot atomically to {@code worldDir/rodel_diorama.bin}.
     */
    public void writeCache(Path worldDir) {
        if (worldDir == null || !Files.isDirectory(worldDir)) {
            return;
        }
        Path target = worldDir.resolve(CACHE_FILE_NAME);
        Path tmp = worldDir.resolve(CACHE_FILE_NAME + ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                out.writeInt(MAGIC);
                out.writeShort(FORMAT_VERSION);
                out.writeLong(sourceTimestampMs);
                out.writeByte(dimensionKind);
                byte flags = (byte) ((showPlayer ? 1 : 0) | (fromRealWorld ? 2 : 0));
                out.writeByte(flags);
                out.writeFloat(playerLocalX);
                out.writeFloat(playerLocalY);
                out.writeFloat(playerLocalZ);
                out.writeFloat(playerYawDeg);
                for (int i = 0; i < VOLUME; i++) {
                    int c = rgb[i];
                    out.writeByte((c >>> 16) & 0xFF);
                    out.writeByte((c >>> 8) & 0xFF);
                    out.writeByte(c & 0xFF);
                    out.writeByte(shape[i]);
                    out.writeByte(material[i]);
                }
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored2) {
                    // Best-effort cache write; read-only or locked saves remain unaffected.
                }
            }
        }
    }

    /**
     * Reads a cached diorama from {@code worldDir/rodel_diorama.bin} if present, valid, and not
     * older than {@code minTimestampMs}.
     */
    public static WorldDioramaData tryReadCache(Path worldDir, long minTimestampMs) {
        if (worldDir == null) {
            return null;
        }
        Path file = worldDir.resolve(CACHE_FILE_NAME);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != MAGIC) {
                return null;
            }
            if (in.readShort() != FORMAT_VERSION) {
                return null;
            }
            long ts = in.readLong();
            if (minTimestampMs > 0L && ts + 2_000L < minTimestampMs) {
                return null;
            }
            WorldDioramaData data = new WorldDioramaData();
            data.sourceTimestampMs = ts;
            data.dimensionKind = in.readByte();
            byte flags = in.readByte();
            data.showPlayer = (flags & 1) != 0;
            data.fromRealWorld = (flags & 2) != 0;
            data.playerLocalX = in.readFloat();
            data.playerLocalY = in.readFloat();
            data.playerLocalZ = in.readFloat();
            data.playerYawDeg = in.readFloat();
            for (int i = 0; i < VOLUME; i++) {
                int r = in.readUnsignedByte();
                int g = in.readUnsignedByte();
                int b = in.readUnsignedByte();
                data.rgb[i] = (r << 16) | (g << 8) | b;
                data.shape[i] = in.readByte();
                data.material[i] = in.readByte();
            }
            return data;
        } catch (IOException ignored) {
            return null;
        }
    }

    /**
     * Generates a tasteful sculpted fallback miniature island matching the world's game mode when a
     * save is brand-new, empty, or locked/unreadable.
     */
    public static WorldDioramaData fallbackForMode(String gameModeId, boolean hardcore) {
        if (hardcore || "hardcore".equalsIgnoreCase(gameModeId)) {
            return buildHardcoreFallback();
        }
        if ("creative".equalsIgnoreCase(gameModeId)) {
            return buildCreativeFallback();
        }
        return buildSurvivalFallback();
    }

    private static WorldDioramaData buildSurvivalFallback() {
        WorldDioramaData d = new WorldDioramaData();
        d.setDimensionKind(DIM_OVERWORLD);
        d.setFromRealWorld(false);
        int stone = 0x848B92;
        int dirt = 0x8B6443;
        int grass = 0x6AA34E;
        int water = 0x3E8AC8;
        int sand = 0xDAC99B;
        int log = 0x6F5033;
        int leaves = 0x4E8740;

        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                boolean cove = (x >= 6 && z >= 6) || (x >= 7 && z >= 5) || (x >= 5 && z >= 7);
                boolean hill = (x <= 4 && z <= 4);
                d.setVoxel(x, 0, z, stone, SHAPE_FULL, MAT_STONE);
                if (cove) {
                    d.setVoxel(x, 1, z, sand, SHAPE_FULL, MAT_STONE);
                    d.setVoxel(x, 2, z, water, SHAPE_WATER, MAT_WATER);
                } else {
                    d.setVoxel(x, 1, z, dirt, SHAPE_FULL, MAT_STONE);
                    d.setVoxel(x, 2, z, grass, SHAPE_FULL, MAT_GRASS_EARTH);
                    if (hill) {
                        d.setVoxel(x, 2, z, dirt, SHAPE_FULL, MAT_STONE);
                        d.setVoxel(x, 3, z, grass, SHAPE_FULL, MAT_GRASS_EARTH);
                    }
                }
            }
        }
        // Small sculpted oak tree on the terrace.
        d.setVoxel(2, 4, 2, log, SHAPE_FULL, MAT_WOOD);
        d.setVoxel(2, 5, 2, log, SHAPE_FULL, MAT_WOOD);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                d.setVoxel(2 + dx, 6, 2 + dz, leaves, SHAPE_FOLIAGE, MAT_FOLIAGE);
            }
        }
        d.setVoxel(2, 7, 2, leaves, SHAPE_FOLIAGE, MAT_FOLIAGE);
        d.setVoxel(1, 7, 2, leaves, SHAPE_FOLIAGE, MAT_FOLIAGE);
        d.setVoxel(2, 7, 1, leaves, SHAPE_FOLIAGE, MAT_FOLIAGE);
        // Warm camp lantern + flowers.
        d.setVoxel(5, 3, 4, 0xFFCC5C, SHAPE_TORCH, MAT_EMISSIVE);
        d.setVoxel(4, 3, 6, 0xE6B83C, SHAPE_PLANT, MAT_FOLIAGE);
        d.setVoxel(7, 3, 2, 0xD95965, SHAPE_PLANT, MAT_FOLIAGE);
        d.setPlayer(4.5f, 3.0f, 5.5f, -38f, true);
        return d;
    }

    private static WorldDioramaData buildCreativeFallback() {
        WorldDioramaData d = new WorldDioramaData();
        d.setDimensionKind(DIM_OVERWORLD);
        d.setFromRealWorld(false);
        int quartz = 0xE6E0D4;
        int limestone = 0xC6BEB0;
        int slate = 0x5B6470;
        int timber = 0xA67D52;
        int glass = 0xA8D4EB;
        int gold = 0xE2B648;

        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                d.setVoxel(x, 0, z, slate, SHAPE_FULL, MAT_STONE);
                boolean checker = ((x + z) & 1) == 0;
                d.setVoxel(x, 1, z, checker ? quartz : limestone, SHAPE_FULL, MAT_STONE);
            }
        }
        // Architectural drafting pavilion corner.
        for (int y = 2; y <= 5; y++) {
            d.setVoxel(2, y, 2, quartz, SHAPE_FULL, MAT_STONE);
            d.setVoxel(6, y, 2, quartz, SHAPE_FULL, MAT_STONE);
            d.setVoxel(2, y, 6, quartz, SHAPE_FULL, MAT_STONE);
        }
        for (int x = 2; x <= 6; x++) {
            d.setVoxel(x, 6, 2, timber, SHAPE_SLAB_BOTTOM, MAT_WOOD);
            d.setVoxel(x, 6, 3, timber, SHAPE_SLAB_BOTTOM, MAT_WOOD);
        }
        for (int z = 3; z <= 6; z++) {
            d.setVoxel(2, 6, z, timber, SHAPE_SLAB_BOTTOM, MAT_WOOD);
            d.setVoxel(3, 6, z, timber, SHAPE_SLAB_BOTTOM, MAT_WOOD);
        }
        d.setVoxel(4, 3, 2, glass, SHAPE_GLASS, MAT_GLASS);
        d.setVoxel(4, 4, 2, glass, SHAPE_GLASS, MAT_GLASS);
        d.setVoxel(8, 2, 7, gold, SHAPE_FULL, MAT_METAL);
        d.setVoxel(8, 3, 7, 0xFFE28A, SHAPE_TORCH, MAT_EMISSIVE);
        d.setPlayer(5.5f, 2.0f, 5.5f, -45f, true);
        return d;
    }

    private static WorldDioramaData buildHardcoreFallback() {
        WorldDioramaData d = new WorldDioramaData();
        d.setDimensionKind(DIM_NETHER);
        d.setFromRealWorld(false);
        int basalt = 0x3C3E46;
        int blackstone = 0x2B2B33;
        int netherrack = 0x6F3335;
        int magma = 0xF26D27;
        int crimson = 0x992D3E;

        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                boolean fissure = Math.abs(x - z) <= 1 && x >= 3 && x <= 8;
                d.setVoxel(x, 0, z, blackstone, SHAPE_FULL, MAT_STONE);
                if (fissure) {
                    d.setVoxel(x, 1, z, magma, SHAPE_EMISSIVE_FULL, MAT_EMISSIVE);
                } else {
                    d.setVoxel(x, 1, z, ((x + z) % 3 == 0) ? netherrack : basalt, SHAPE_FULL, MAT_STONE);
                    if (x <= 3 && z <= 4) {
                        d.setVoxel(x, 2, z, blackstone, SHAPE_FULL, MAT_STONE);
                    }
                }
            }
        }
        d.setVoxel(2, 3, 2, blackstone, SHAPE_FULL, MAT_STONE);
        d.setVoxel(2, 4, 2, basalt, SHAPE_FULL, MAT_STONE);
        d.setVoxel(2, 5, 2, crimson, SHAPE_FULL, MAT_STONE);
        d.setVoxel(2, 6, 2, 0xFF9E3D, SHAPE_TORCH, MAT_EMISSIVE);
        d.setPlayer(6.5f, 2.0f, 4.5f, -35f, true);
        return d;
    }
}

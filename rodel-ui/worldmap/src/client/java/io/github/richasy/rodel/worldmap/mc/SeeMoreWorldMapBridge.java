package io.github.richasy.rodel.worldmap.mc;

import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/**
 * Optional runtime soft-dependency bridge into {@code SeeMore} (pure-Vulkan MC 26.3 distant voxel
 * LOD engine). Compiles with zero dependency on SeeMore and activates automatically when the
 * {@code seemore} mod is present in the client instance.
 *
 * <p>When active, lets {@link WorldMapService} read far-range explored and Anvil-imported terrain
 * beyond vanilla render distance directly from SeeMore's lock-free {@code LodWorld} (L0 32x32x32
 * with L1 64x64x64 fallback) and slice unloaded subterranean caverns directly from 3D voxels.
 */
public final class SeeMoreWorldMapBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-WorldMap-SeeMore");

    // Mirrors io.github.richasy.seemore.core.voxel.VoxelData & MaterialPalette bit constants.
    private static final long VOXEL_STATE_MASK = 0xFF_FFFFL;
    private static final long VOXEL_BIOME_MASK = 0xFFFFL;
    private static final int VOXEL_BIOME_SHIFT = 24;
    private static final int VOXEL_FLAGS_SHIFT = 48;
    private static final int FLAG_OPAQUE = 1;
    private static final int FLAG_TRANSLUCENT = 1 << 1;
    private static final int FLAG_FLUID = 1 << 3;
    private static final int FLAG_EMISSIVE = 1 << 4;
    private static final int DH_MAT_SHIFT = 8;
    private static final int DH_MAT_MASK = 0xF;
    private static final int DH_LEAVES = 1;
    private static final int DH_WOOD = 3;
    private static final int DH_METAL = 4;
    private static final int DH_LAVA = 6;
    private static final int DH_WATER = 12;
    private static final int DH_GRASS = 13;
    private static final int DH_ILLUMINATED = 15;

    // Mirrors io.github.richasy.seemore.core.coord.LodSectionKey bit layout.
    private static final int KEY_X_BITS = 24;
    private static final int KEY_Z_BITS = 24;
    private static final int KEY_Y_BITS = 12;
    private static final long KEY_X_MASK = (1L << KEY_X_BITS) - 1L;
    private static final long KEY_Z_MASK = (1L << KEY_Z_BITS) - 1L;
    private static final long KEY_Y_MASK = (1L << KEY_Y_BITS) - 1L;
    private static final long KEY_LOD_MASK = 0xFL;
    private static final int KEY_Z_SHIFT = KEY_X_BITS;
    private static final int KEY_Y_SHIFT = KEY_X_BITS + KEY_Z_BITS;
    private static final int KEY_LOD_SHIFT = KEY_X_BITS + KEY_Z_BITS + KEY_Y_BITS;

    private static final int OVERWORLD_CUTAWAY_CAP_RGB = 0x343B47;
    private static final int NETHER_CUTAWAY_CAP_RGB = 0x4C2A30;
    private static final int END_CUTAWAY_CAP_RGB = 0x39334B;

    private static volatile boolean initAttempted;
    private static volatile boolean bound;

    private static @Nullable Method mIngestion;
    private static @Nullable Field fActiveSession;
    private static @Nullable Field fSessionLodWorld;
    private static @Nullable Field fSessionPalette;
    private static @Nullable Field fSessionClosed;
    private static @Nullable Method mGetSection;
    private static @Nullable Method mSnapshotAllKeys;
    private static @Nullable Method mResidentSectionCount;
    private static @Nullable Method mSectionGet;
    private static @Nullable Method mResolveGpuMaterialId;
    private static @Nullable Method mGpuMaterial;
    private static @Nullable Method mGpuMatTopRgba;
    private static @Nullable Method mGpuMatFlags;
    private static @Nullable Method mLongListSize;
    private static @Nullable Method mLongListGetLong;

    private record ActiveHandles(Object lodWorld, Object palette) {}

    private SeeMoreWorldMapBridge() {}

    private static void ensureBound() {
        if (initAttempted) {
            return;
        }
        synchronized (SeeMoreWorldMapBridge.class) {
            if (initAttempted) {
                return;
            }
            initAttempted = true;
            try {
                if (!FabricLoader.getInstance().isModLoaded("seemore")) {
                    return;
                }
                Class<?> clientCls = Class.forName("io.github.richasy.seemore.fabric.SeeMoreClient");
                Class<?> ingestCls = Class.forName("io.github.richasy.seemore.fabric.ingest.ChunkIngestionService");
                Class<?> sessionCls = Class.forName("io.github.richasy.seemore.fabric.ingest.ChunkIngestionService$WorldSession");
                Class<?> lodWorldCls = Class.forName("io.github.richasy.seemore.core.voxel.LodWorld");
                Class<?> sectionCls = Class.forName("io.github.richasy.seemore.core.voxel.VoxelSection");
                Class<?> paletteCls = Class.forName("io.github.richasy.seemore.core.voxel.MaterialPalette");
                Class<?> gpuMatCls = Class.forName("io.github.richasy.seemore.core.voxel.MaterialPalette$GpuMaterialEntry");
                Class<?> longListCls = Class.forName("it.unimi.dsi.fastutil.longs.LongArrayList");

                mIngestion = clientCls.getMethod("ingestion");
                fActiveSession = ingestCls.getDeclaredField("activeSession");
                fActiveSession.setAccessible(true);
                fSessionLodWorld = sessionCls.getDeclaredField("lodWorld");
                fSessionLodWorld.setAccessible(true);
                fSessionPalette = sessionCls.getDeclaredField("palette");
                fSessionPalette.setAccessible(true);
                fSessionClosed = sessionCls.getDeclaredField("closed");
                fSessionClosed.setAccessible(true);

                mGetSection = lodWorldCls.getMethod("getSection", long.class);
                mSnapshotAllKeys = lodWorldCls.getMethod("snapshotAllKeys");
                mResidentSectionCount = lodWorldCls.getMethod("residentSectionCount");
                mSectionGet = sectionCls.getMethod("get", int.class, int.class, int.class);
                mResolveGpuMaterialId = paletteCls.getMethod("resolveGpuMaterialId", int.class, int.class);
                mGpuMaterial = paletteCls.getMethod("gpuMaterial", int.class);
                mGpuMatTopRgba = gpuMatCls.getMethod("topRgba");
                mGpuMatFlags = gpuMatCls.getMethod("flags");
                mLongListSize = longListCls.getMethod("size");
                mLongListGetLong = longListCls.getMethod("getLong", int.class);

                bound = true;
                LOGGER.info("Detected SeeMore pure-Vulkan LOD engine; enabled live 3D voxel WorldMap bridge");
            } catch (Throwable t) {
                LOGGER.debug("SeeMore WorldMap bridge inactive: {}", t.getMessage());
                bound = false;
            }
        }
    }

    public static boolean isConnected() {
        return activeHandles() != null;
    }

    public static int residentSectionCount() {
        ActiveHandles h = activeHandles();
        if (h == null || mResidentSectionCount == null) {
            return 0;
        }
        try {
            return (Integer) mResidentSectionCount.invoke(h.lodWorld);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static long[] discoverCandidateChunks(int centerCx, int centerCz, int maxRadiusChunks, int maxResults) {
        ActiveHandles h = activeHandles();
        if (h == null || mSnapshotAllKeys == null || mLongListSize == null || mLongListGetLong == null) {
            return new long[0];
        }
        try {
            Object list = mSnapshotAllKeys.invoke(h.lodWorld);
            int count = (Integer) mLongListSize.invoke(list);
            if (count <= 0) {
                return new long[0];
            }
            Set<Long> seenChunks = new HashSet<>(Math.min(4096, count * 2));
            for (int i = 0; i < count; i++) {
                long secKey = (Long) mLongListGetLong.invoke(list, i);
                int lod = (int) ((secKey >>> KEY_LOD_SHIFT) & KEY_LOD_MASK);
                if (lod > 1) {
                    continue;
                }
                int sx = signExtend(secKey & KEY_X_MASK, KEY_X_BITS);
                int sz = signExtend((secKey >>> KEY_Z_SHIFT) & KEY_Z_MASK, KEY_Z_BITS);
                int chunksPerAxis = 2 << lod;
                int baseCx = sx * chunksPerAxis;
                int baseCz = sz * chunksPerAxis;
                for (int dz = 0; dz < chunksPerAxis; dz++) {
                    int cz = baseCz + dz;
                    if (Math.abs(cz - centerCz) > maxRadiusChunks) {
                        continue;
                    }
                    for (int dx = 0; dx < chunksPerAxis; dx++) {
                        int cx = baseCx + dx;
                        if (Math.abs(cx - centerCx) > maxRadiusChunks) {
                            continue;
                        }
                        seenChunks.add(WorldMapChunkSnapshot.chunkKey(cx, cz));
                    }
                }
            }
            if (seenChunks.isEmpty()) {
                return new long[0];
            }
            Long[] boxed = seenChunks.toArray(new Long[0]);
            Arrays.sort(boxed, Comparator.comparingInt(k -> {
                int cx = (int) (k >> 32);
                int cz = (int) (long) k;
                int ddx = cx - centerCx;
                int ddz = cz - centerCz;
                return ddx * ddx + ddz * ddz;
            }));
            int outLen = Math.min(maxResults, boxed.length);
            long[] out = new long[outLen];
            for (int i = 0; i < outLen; i++) {
                out[i] = boxed[i];
            }
            return out;
        } catch (Throwable ignored) {
            return new long[0];
        }
    }

    public static @Nullable WorldMapChunkSnapshot sampleSurfaceChunk(
        int cx,
        int cz,
        byte dimKind,
        int minWorldY,
        int maxWorldY
    ) {
        ActiveHandles h = activeHandles();
        if (h == null) {
            return null;
        }
        WorldMapChunkSnapshot l0 = sampleSurfaceAtLod(h, cx, cz, dimKind, minWorldY, maxWorldY, 0);
        if (l0 != null && !l0.isEmpty()) {
            return l0;
        }
        return sampleSurfaceAtLod(h, cx, cz, dimKind, minWorldY, maxWorldY, 1);
    }

    public static @Nullable WorldMapChunkSnapshot sampleCutawayChunk(
        int cx,
        int cz,
        byte dimKind,
        int sliceY,
        int minWorldY
    ) {
        ActiveHandles h = activeHandles();
        if (h == null) {
            return null;
        }
        int baseX = cx << 4;
        int baseZ = cz << 4;
        int sx = Math.floorDiv(baseX, 32);
        int sz = Math.floorDiv(baseZ, 32);
        int offX = Math.floorMod(baseX, 32);
        int offZ = Math.floorMod(baseZ, 32);
        int minSy = Math.floorDiv(Math.max(minWorldY, sliceY - 128), 32);
        int maxSy = Math.floorDiv(sliceY, 32);
        Object[] sections = fetchVerticalSections(h.lodWorld, 0, sx, sz, minSy, maxSy);
        if (sections == null) {
            return null;
        }

        short[] groundY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] groundRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] waterY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] waterRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        short[] canopyY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] canopyRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyThickness = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] accentY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] accentRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentMat = new byte[WorldMapChunkSnapshot.COLUMNS];

        Arrays.fill(groundY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(waterY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(canopyY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(accentY, WorldMapChunkSnapshot.NO_HEIGHT);

        int capRgb = dimKind == WorldMapMaterials.DIM_NETHER
            ? NETHER_CUTAWAY_CAP_RGB
            : (dimKind == WorldMapMaterials.DIM_END ? END_CUTAWAY_CAP_RGB : OVERWORLD_CUTAWAY_CAP_RGB);

        int scanMinY = Math.max(minWorldY, sliceY - 128);
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int idx = WorldMapChunkSnapshot.colIndex(lx, lz);
                long atSlice = readVoxelFromStack(sections, minSy, offX + lx, sliceY, offZ + lz);
                if (isOpaqueSolidVoxel(atSlice)) {
                    boolean openBelow = false;
                    int openY = sliceY - 1;
                    int probeBot = Math.max(minWorldY, sliceY - 3);
                    for (int y = sliceY - 1; y >= probeBot; y--) {
                        if (!isOpaqueSolidVoxel(readVoxelFromStack(sections, minSy, offX + lx, y, offZ + lz))) {
                            openBelow = true;
                            openY = y;
                            break;
                        }
                    }
                    if (!openBelow) {
                        int rawRgb = resolveVoxelRgb(h.palette, atSlice);
                        groundY[idx] = (short) sliceY;
                        groundRgb[idx] = blendRgb(rawRgb, capRgb);
                        groundShape[idx] = WorldMapMaterials.SHAPE_FULL;
                        groundMat[idx] = WorldMapChunkSnapshot.MAT_CUTAWAY_CAP;
                        continue;
                    }
                    scanVoxelColumnDown(
                        h.palette, sections, minSy, offX + lx, offZ + lz, openY, scanMinY, idx,
                        groundY, groundRgb, groundShape, groundMat,
                        waterY, waterRgb,
                        canopyY, canopyRgb, canopyMat, canopyThickness
                    );
                } else {
                    scanVoxelColumnDown(
                        h.palette, sections, minSy, offX + lx, offZ + lz, sliceY, scanMinY, idx,
                        groundY, groundRgb, groundShape, groundMat,
                        waterY, waterRgb,
                        canopyY, canopyRgb, canopyMat, canopyThickness
                    );
                }
            }
        }

        WorldMapChunkSnapshot snap = new WorldMapChunkSnapshot(
            cx, cz, dimKind, true, sliceY,
            groundY, groundRgb, groundShape, groundMat,
            waterY, waterRgb,
            canopyY, canopyRgb, canopyMat, canopyThickness,
            accentY, accentRgb, accentShape, accentMat
        );
        return snap.isEmpty() ? null : snap;
    }

    private static @Nullable WorldMapChunkSnapshot sampleSurfaceAtLod(
        ActiveHandles h,
        int cx,
        int cz,
        byte dimKind,
        int minWorldY,
        int maxWorldY,
        int lod
    ) {
        int voxelStep = 1 << lod;
        int secBlocks = 32 << lod;
        int baseX = cx << 4;
        int baseZ = cz << 4;
        int sx = Math.floorDiv(baseX, secBlocks);
        int sz = Math.floorDiv(baseZ, secBlocks);
        int offX = Math.floorMod(baseX, secBlocks) >> lod;
        int offZ = Math.floorMod(baseZ, secBlocks) >> lod;
        int effMaxY = dimKind == WorldMapMaterials.DIM_NETHER ? Math.min(maxWorldY, 118) : maxWorldY;
        int minSy = Math.floorDiv(minWorldY, secBlocks);
        int maxSy = Math.floorDiv(effMaxY, secBlocks);
        Object[] sections = fetchVerticalSections(h.lodWorld, lod, sx, sz, minSy, maxSy);
        if (sections == null) {
            return null;
        }

        short[] groundY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] groundRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] waterY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] waterRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        short[] canopyY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] canopyRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyThickness = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] accentY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] accentRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentMat = new byte[WorldMapChunkSnapshot.COLUMNS];

        Arrays.fill(groundY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(waterY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(canopyY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(accentY, WorldMapChunkSnapshot.NO_HEIGHT);

        int highestSy = maxSy;
        while (highestSy >= minSy && sections[highestSy - minSy] == null) {
            highestSy--;
        }
        if (highestSy < minSy) {
            return null;
        }
        int topWorldY = Math.min(effMaxY, (highestSy + 1) * secBlocks - 1);

        for (int lz = 0; lz < 16; lz += voxelStep) {
            for (int lx = 0; lx < 16; lx += voxelStep) {
                int vx = offX + (lx >> lod);
                int vz = offZ + (lz >> lod);
                int firstIdx = WorldMapChunkSnapshot.colIndex(lx, lz);
                if (lod == 0) {
                    scanVoxelColumnDown(
                        h.palette, sections, minSy, vx, vz, topWorldY, minWorldY, firstIdx,
                        groundY, groundRgb, groundShape, groundMat,
                        waterY, waterRgb,
                        canopyY, canopyRgb, canopyMat, canopyThickness
                    );
                } else {
                    scanCoarseVoxelColumnDown(
                        h.palette, sections, minSy, lod, vx, vz, topWorldY, minWorldY, firstIdx,
                        groundY, groundRgb, groundShape, groundMat,
                        waterY, waterRgb
                    );
                    for (int dz = 0; dz < voxelStep; dz++) {
                        for (int dx = 0; dx < voxelStep; dx++) {
                            if (dx == 0 && dz == 0) {
                                continue;
                            }
                            int ci = WorldMapChunkSnapshot.colIndex(lx + dx, lz + dz);
                            groundY[ci] = groundY[firstIdx];
                            groundRgb[ci] = groundRgb[firstIdx];
                            groundShape[ci] = groundShape[firstIdx];
                            groundMat[ci] = groundMat[firstIdx];
                            waterY[ci] = waterY[firstIdx];
                            waterRgb[ci] = waterRgb[firstIdx];
                        }
                    }
                }
            }
        }

        return new WorldMapChunkSnapshot(
            cx, cz, dimKind, false, 0,
            groundY, groundRgb, groundShape, groundMat,
            waterY, waterRgb,
            canopyY, canopyRgb, canopyMat, canopyThickness,
            accentY, accentRgb, accentShape, accentMat
        );
    }

    private static void scanVoxelColumnDown(
        Object palette,
        Object[] sections,
        int minSy,
        int vx,
        int vz,
        int topY,
        int minY,
        int idx,
        short[] groundY,
        int[] groundRgb,
        byte[] groundShape,
        byte[] groundMat,
        short[] waterY,
        int[] waterRgb,
        short[] canopyY,
        int[] canopyRgb,
        byte[] canopyMat,
        byte[] canopyThickness
    ) {
        boolean trackingCanopy = false;
        int canopyTop = Integer.MIN_VALUE;
        int canopyBottom = Integer.MIN_VALUE;
        int canopyColor = 0;

        for (int y = topY; y >= minY; y--) {
            long voxel = readVoxelFromStack(sections, minSy, vx, y, vz);
            if ((voxel & VOXEL_STATE_MASK) == 0L) {
                if (trackingCanopy) {
                    canopyY[idx] = (short) canopyBottom;
                    canopyRgb[idx] = canopyColor;
                    canopyMat[idx] = WorldMapMaterials.MAT_FOLIAGE;
                    canopyThickness[idx] = (byte) Math.max(1, Math.min(8, canopyTop - canopyBottom + 1));
                    trackingCanopy = false;
                }
                continue;
            }
            int vFlags = (int) ((voxel >>> VOXEL_FLAGS_SHIFT) & 0xFL);
            ResolvedMat rm = resolveMaterial(palette, voxel);
            if (rm == null) {
                continue;
            }
            boolean isWater = (rm.dhMat == DH_WATER) || ((vFlags & FLAG_FLUID) != 0 && rm.dhMat != DH_LAVA);
            if (isWater) {
                if (waterY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
                    waterY[idx] = (short) y;
                    waterRgb[idx] = rm.rgb;
                }
                continue;
            }
            if (rm.dhMat == DH_LEAVES && canopyY[idx] == WorldMapChunkSnapshot.NO_HEIGHT && waterY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
                if (!trackingCanopy) {
                    trackingCanopy = true;
                    canopyTop = y;
                    canopyBottom = y;
                    canopyColor = rm.rgb;
                } else {
                    canopyBottom = y;
                }
                continue;
            }
            if (trackingCanopy) {
                canopyY[idx] = (short) canopyBottom;
                canopyRgb[idx] = canopyColor;
                canopyMat[idx] = WorldMapMaterials.MAT_FOLIAGE;
                canopyThickness[idx] = (byte) Math.max(1, Math.min(8, canopyTop - canopyBottom + 1));
                trackingCanopy = false;
            }
            groundY[idx] = (short) y;
            groundRgb[idx] = rm.rgb;
            groundShape[idx] = rm.emissive ? WorldMapMaterials.SHAPE_EMISSIVE_FULL : WorldMapMaterials.SHAPE_FULL;
            groundMat[idx] = rm.dioramaMat;
            return;
        }
        if (trackingCanopy && groundY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
            groundY[idx] = (short) canopyTop;
            groundRgb[idx] = canopyColor;
            groundShape[idx] = WorldMapMaterials.SHAPE_FOLIAGE;
            groundMat[idx] = WorldMapMaterials.MAT_FOLIAGE;
        }
    }

    private static void scanCoarseVoxelColumnDown(
        Object palette,
        Object[] sections,
        int minSy,
        int lod,
        int vx,
        int vz,
        int topWorldY,
        int minWorldY,
        int idx,
        short[] groundY,
        int[] groundRgb,
        byte[] groundShape,
        byte[] groundMat,
        short[] waterY,
        int[] waterRgb
    ) {
        int step = 1 << lod;
        int secBlocks = 32 << lod;
        for (int y = topWorldY; y >= minWorldY; y -= step) {
            int sy = Math.floorDiv(y, secBlocks);
            int sIdx = sy - minSy;
            if (sIdx < 0 || sIdx >= sections.length || sections[sIdx] == null) {
                continue;
            }
            int vy = Math.floorMod(y, secBlocks) >> lod;
            long voxel = readVoxelSafe(sections[sIdx], vx, vy, vz);
            if ((voxel & VOXEL_STATE_MASK) == 0L) {
                continue;
            }
            int vFlags = (int) ((voxel >>> VOXEL_FLAGS_SHIFT) & 0xFL);
            ResolvedMat rm = resolveMaterial(palette, voxel);
            if (rm == null) {
                continue;
            }
            if (rm.dhMat == DH_WATER || ((vFlags & FLAG_FLUID) != 0 && rm.dhMat != DH_LAVA)) {
                if (waterY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
                    waterY[idx] = (short) y;
                    waterRgb[idx] = rm.rgb;
                }
                continue;
            }
            groundY[idx] = (short) y;
            groundRgb[idx] = rm.rgb;
            groundShape[idx] = rm.emissive ? WorldMapMaterials.SHAPE_EMISSIVE_FULL : WorldMapMaterials.SHAPE_FULL;
            groundMat[idx] = rm.dioramaMat;
            return;
        }
    }

    private record ResolvedMat(int rgb, byte dioramaMat, int dhMat, boolean emissive) {}

    private static @Nullable ResolvedMat resolveMaterial(Object palette, long voxel) {
        if (mResolveGpuMaterialId == null || mGpuMaterial == null || mGpuMatTopRgba == null || mGpuMatFlags == null) {
            return null;
        }
        int stateId = (int) (voxel & VOXEL_STATE_MASK);
        if (stateId <= 0) {
            return null;
        }
        int biomeId = (int) ((voxel >>> VOXEL_BIOME_SHIFT) & VOXEL_BIOME_MASK);
        try {
            int matId = (Integer) mResolveGpuMaterialId.invoke(palette, stateId, biomeId);
            if (matId <= 0) {
                return null;
            }
            Object entry = mGpuMaterial.invoke(palette, matId);
            int topRgba = (Integer) mGpuMatTopRgba.invoke(entry);
            int flags = (Integer) mGpuMatFlags.invoke(entry);
            int r = topRgba & 0xFF;
            int g = (topRgba >>> 8) & 0xFF;
            int b = (topRgba >>> 16) & 0xFF;
            int rgb = (r << 16) | (g << 8) | b;
            int dhMat = (flags >>> DH_MAT_SHIFT) & DH_MAT_MASK;
            boolean emissive = (flags & FLAG_EMISSIVE) != 0 || dhMat == DH_LAVA || dhMat == DH_ILLUMINATED;
            byte dMat;
            if (emissive) {
                dMat = WorldMapMaterials.MAT_EMISSIVE;
            } else if (dhMat == DH_GRASS) {
                dMat = WorldMapMaterials.MAT_GRASS_EARTH;
            } else if (dhMat == DH_LEAVES) {
                dMat = WorldMapMaterials.MAT_FOLIAGE;
            } else if (dhMat == DH_WOOD) {
                dMat = WorldMapMaterials.MAT_WOOD;
            } else if (dhMat == DH_METAL) {
                dMat = WorldMapMaterials.MAT_METAL;
            } else if (dhMat == DH_WATER) {
                dMat = WorldMapMaterials.MAT_WATER;
            } else {
                dMat = WorldMapMaterials.MAT_STONE;
            }
            return new ResolvedMat(rgb, dMat, dhMat, emissive);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int resolveVoxelRgb(Object palette, long voxel) {
        ResolvedMat rm = resolveMaterial(palette, voxel);
        return rm != null ? rm.rgb : 0x7E848E;
    }

    private static boolean isOpaqueSolidVoxel(long voxel) {
        if ((voxel & VOXEL_STATE_MASK) == 0L) {
            return false;
        }
        int flags = (int) ((voxel >>> VOXEL_FLAGS_SHIFT) & 0xFL);
        return (flags & FLAG_OPAQUE) != 0 && (flags & FLAG_TRANSLUCENT) == 0 && (flags & FLAG_FLUID) == 0;
    }

    private static @Nullable Object[] fetchVerticalSections(Object lodWorld, int lod, int sx, int sz, int minSy, int maxSy) {
        if (mGetSection == null || maxSy < minSy) {
            return null;
        }
        int count = maxSy - minSy + 1;
        Object[] out = new Object[count];
        boolean any = false;
        try {
            for (int sy = minSy; sy <= maxSy; sy++) {
                long key = packSectionKey(lod, sx, sy, sz);
                Object sec = mGetSection.invoke(lodWorld, key);
                if (sec != null) {
                    out[sy - minSy] = sec;
                    any = true;
                }
            }
        } catch (Throwable ignored) {
            return null;
        }
        return any ? out : null;
    }

    private static long readVoxelFromStack(Object[] sections, int minSy, int vx, int worldY, int vz) {
        int sy = Math.floorDiv(worldY, 32);
        int sIdx = sy - minSy;
        if (sIdx < 0 || sIdx >= sections.length) {
            return 0L;
        }
        Object sec = sections[sIdx];
        if (sec == null) {
            return 0L;
        }
        return readVoxelSafe(sec, vx, Math.floorMod(worldY, 32), vz);
    }

    private static long readVoxelSafe(Object section, int x, int y, int z) {
        if (mSectionGet == null) {
            return 0L;
        }
        try {
            return (Long) mSectionGet.invoke(section, x, y, z);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static @Nullable ActiveHandles activeHandles() {
        ensureBound();
        if (!bound || mIngestion == null || fActiveSession == null
            || fSessionLodWorld == null || fSessionPalette == null || fSessionClosed == null) {
            return null;
        }
        try {
            Object ingest = mIngestion.invoke(null);
            if (ingest == null) {
                return null;
            }
            Object session = fActiveSession.get(ingest);
            if (session == null || Boolean.TRUE.equals(fSessionClosed.get(session))) {
                return null;
            }
            Object lodWorld = fSessionLodWorld.get(session);
            Object palette = fSessionPalette.get(session);
            if (lodWorld == null || palette == null) {
                return null;
            }
            return new ActiveHandles(lodWorld, palette);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static long packSectionKey(int lod, int sx, int sy, int sz) {
        return ((lod & KEY_LOD_MASK) << KEY_LOD_SHIFT)
            | ((sy & KEY_Y_MASK) << KEY_Y_SHIFT)
            | ((sz & KEY_Z_MASK) << KEY_Z_SHIFT)
            | (sx & KEY_X_MASK);
    }

    private static int signExtend(long value, int bits) {
        int shift = 64 - bits;
        return (int) ((value << shift) >> shift);
    }

    private static int blendRgb(int blockRgb, int capRgb) {
        int br = (blockRgb >>> 16) & 0xFF;
        int bg = (blockRgb >>> 8) & 0xFF;
        int bb = blockRgb & 0xFF;
        int cr = (capRgb >>> 16) & 0xFF;
        int cg = (capRgb >>> 8) & 0xFF;
        int cb = capRgb & 0xFF;
        return (((cr * 3 + br) >>> 2) << 16) | (((cg * 3 + bg) >>> 2) << 8) | ((cb * 3 + bb) >>> 2);
    }
}

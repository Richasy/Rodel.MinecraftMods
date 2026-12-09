package io.github.richasy.seemore.core.mesh;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.core.voxel.VoxelData;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Bit-parallel, zero-GC-scratch 6-direction greedy mesher producing 8-byte {@link PackedQuad}s.
 *
 * <p>Each worker thread reuses a single {@link Scratch} instance across thousands of sections.
 * Exposed faces are grouped into 6 directional opaque buckets ({@code +Y,-Y,+Z,-Z,+X,-X}) for
 * GPU-side backface bucket culling plus 1 translucent bucket (water/ice/stained glass).
 *
 * <p>Canonical quad axis mapping (matching {@code seemore_lod.vert} and clockwise Vulkan winding):
 * <ul>
 *   <li>{@code +Y / -Y}: {@code u = +X (width)}, {@code v = +Z (height)}</li>
 *   <li>{@code +Z / -Z}: {@code u = +X (width)}, {@code v = +Y (height)}</li>
 *   <li>{@code +X / -X}: {@code u = +Z (width)}, {@code v = +Y (height)}</li>
 * </ul>
 */
public final class GreedyMesher {
    private static final int SIZE = VoxelSection.SIZE;
    private static final int SLICE_AREA = SIZE * SIZE;
    private static final long EMPTY_CELL = 0L;
    private static final int DARK_CAVE_MAX_WORLD_Y = 48;
    private static final int OPEN_SKY_FALLBACK_LIGHT = 15;

    private GreedyMesher() {
    }

    /**
     * Meshes a single 32x32x32 section using optional 6-direction neighbor sections for boundary
     * face culling.
     */
    public static SectionMeshData mesh(
            VoxelSection section,
            MaterialPalette palette,
            @Nullable VoxelSection posYNeighbor,
            @Nullable VoxelSection negYNeighbor,
            @Nullable VoxelSection posZNeighbor,
            @Nullable VoxelSection negZNeighbor,
            @Nullable VoxelSection posXNeighbor,
            @Nullable VoxelSection negXNeighbor,
            Scratch scratch) {
        return mesh(
                section,
                palette,
                posYNeighbor,
                negYNeighbor,
                posZNeighbor,
                negZNeighbor,
                posXNeighbor,
                negXNeighbor,
                scratch,
                false);
    }

    /**
     * Meshes a single 32x32x32 section using optional 6-direction neighbor sections for boundary
     * face culling. When {@code cullSealedDarkCaves} is {@code true} (Overworld / skylit dimensions),
     * completely unlit subterranean cave faces below sea level and bottom-of-world void caps are
     * pruned while exterior world-edge cliffs receive natural daylight fallback.
     */
    public static SectionMeshData mesh(
            VoxelSection section,
            MaterialPalette palette,
            @Nullable VoxelSection posYNeighbor,
            @Nullable VoxelSection negYNeighbor,
            @Nullable VoxelSection posZNeighbor,
            @Nullable VoxelSection negZNeighbor,
            @Nullable VoxelSection posXNeighbor,
            @Nullable VoxelSection negXNeighbor,
            Scratch scratch,
            boolean cullSealedDarkCaves) {
        if (section.isEmpty()) {
            return SectionMeshData.empty(section.key(), section.revision());
        }
        scratch.reset();
        long key = section.key();
        int lod = LodSectionKey.lodLevel(key);
        int secOriginY = LodSectionKey.sectionToBlockOrigin(lod, LodSectionKey.sectionY(key));

        // Sweep 1: +Y (0) and -Y (1) — u = X, v = Z
        meshAxisY(section, palette, posYNeighbor, posYNeighbor, PackedQuad.FACE_POS_Y, +1, lod, secOriginY, cullSealedDarkCaves, scratch);
        meshAxisY(section, palette, negYNeighbor, posYNeighbor, PackedQuad.FACE_NEG_Y, -1, lod, secOriginY, cullSealedDarkCaves, scratch);

        // Sweep 2: +Z (2) and -Z (3) — u = X, v = Y
        meshAxisZ(section, palette, posZNeighbor, posYNeighbor, PackedQuad.FACE_POS_Z, +1, lod, secOriginY, cullSealedDarkCaves, scratch);
        meshAxisZ(section, palette, negZNeighbor, posYNeighbor, PackedQuad.FACE_NEG_Z, -1, lod, secOriginY, cullSealedDarkCaves, scratch);

        // Sweep 3: +X (4) and -X (5) — u = Z, v = Y
        meshAxisX(section, palette, posXNeighbor, posYNeighbor, PackedQuad.FACE_POS_X, +1, lod, secOriginY, cullSealedDarkCaves, scratch);
        meshAxisX(section, palette, negXNeighbor, posYNeighbor, PackedQuad.FACE_NEG_X, -1, lod, secOriginY, cullSealedDarkCaves, scratch);

        return scratch.buildResult(section.key(), section.revision());
    }

    private static void meshAxisY(
            VoxelSection section,
            MaterialPalette palette,
            @Nullable VoxelSection neighbor,
            @Nullable VoxelSection posYNeighbor,
            int faceDir,
            int dy,
            int lod,
            int secOriginY,
            boolean cullSealedDarkCaves,
            Scratch scratch) {
        for (int y = 0; y < SIZE; y++) {
            boolean anyOpaque = false;
            boolean anyTrans = false;
            Arrays.fill(scratch.opaqueSlice, EMPTY_CELL);
            Arrays.fill(scratch.transSlice, EMPTY_CELL);
            int ny = y + dy;
            boolean outOfBounds = ny < 0 || ny >= SIZE;
            boolean unloadedEdge = outOfBounds && neighbor == null;
            if (cullSealedDarkCaves && unloadedEdge && faceDir == PackedQuad.FACE_NEG_Y && secOriginY <= 0) {
                continue;
            }
            int worldY = secOriginY + (y << lod);
            int neighborY = dy > 0 ? 0 : SIZE - 1;

            for (int z = 0; z < SIZE; z++) {
                int rowOffset = z << 5;
                for (int x = 0; x < SIZE; x++) {
                    long voxel = section.get(x, y, z);
                    if (VoxelData.isAir(voxel)) {
                        continue;
                    }
                    long adj = outOfBounds
                            ? (neighbor != null ? neighbor.get(x, neighborY, z) : VoxelData.AIR)
                            : section.get(x, ny, z);
                    if (isFaceVisible(voxel, adj)) {
                        VoxelSection adjSec = outOfBounds ? neighbor : section;
                        int adjY = outOfBounds ? neighborY : ny;
                        boolean skyExposed = isOpenSkyFallback(
                                cullSealedDarkCaves, unloadedEdge, faceDir, worldY, voxel, adj, section, adjSec, posYNeighbor, x, adjY, z);
                        if (shouldCullSealedCaveFace(cullSealedDarkCaves, skyExposed, worldY, voxel, adj)) {
                            continue;
                        }
                        long key = encodeFaceKey(voxel, adj, palette, skyExposed);
                        if (isTranslucentVoxel(voxel)) {
                            scratch.transSlice[rowOffset + x] = key;
                            anyTrans = true;
                        } else {
                            scratch.opaqueSlice[rowOffset + x] = key;
                            anyOpaque = true;
                        }
                    }
                }
            }

            if (anyOpaque) {
                emitGreedySlice(scratch.opaqueSlice, faceDir, faceDir, y, 0, scratch);
            }
            if (anyTrans) {
                emitGreedySlice(scratch.transSlice, faceDir, SectionMeshData.BUCKET_TRANSLUCENT, y, 0, scratch);
            }
        }
    }

    private static void meshAxisZ(
            VoxelSection section,
            MaterialPalette palette,
            @Nullable VoxelSection neighbor,
            @Nullable VoxelSection posYNeighbor,
            int faceDir,
            int dz,
            int lod,
            int secOriginY,
            boolean cullSealedDarkCaves,
            Scratch scratch) {
        for (int z = 0; z < SIZE; z++) {
            boolean anyOpaque = false;
            boolean anyTrans = false;
            Arrays.fill(scratch.opaqueSlice, EMPTY_CELL);
            Arrays.fill(scratch.transSlice, EMPTY_CELL);
            int nz = z + dz;
            boolean outOfBounds = nz < 0 || nz >= SIZE;
            boolean unloadedEdge = outOfBounds && neighbor == null;
            int neighborZ = dz > 0 ? 0 : SIZE - 1;

            for (int y = 0; y < SIZE; y++) {
                int rowOffset = y << 5;
                int worldY = secOriginY + (y << lod);
                for (int x = 0; x < SIZE; x++) {
                    long voxel = section.get(x, y, z);
                    if (VoxelData.isAir(voxel)) {
                        continue;
                    }
                    long adj = outOfBounds
                            ? (neighbor != null ? neighbor.get(x, y, neighborZ) : VoxelData.AIR)
                            : section.get(x, y, nz);
                    boolean visible = isFaceVisible(voxel, adj);
                    boolean boundarySkirt = false;
                    long lightAdj = adj;
                    if (!visible && lod > 0 && outOfBounds && neighbor != null && !isTranslucentVoxel(voxel)) {
                        long above = (y + 1 < SIZE)
                                ? section.get(x, y + 1, z)
                                : (posYNeighbor != null ? posYNeighbor.get(x, 0, z) : VoxelData.AIR);
                        if (VoxelData.isAir(above) || (VoxelData.flags(above) & VoxelData.FLAG_OPAQUE) == 0) {
                            visible = true;
                            boundarySkirt = true;
                            lightAdj = above;
                        }
                    }
                    if (visible) {
                        VoxelSection adjSec = outOfBounds ? neighbor : section;
                        int adjZ = outOfBounds ? neighborZ : nz;
                        boolean skyExposed = boundarySkirt
                                ? (cullSealedDarkCaves && worldY >= DARK_CAVE_MAX_WORLD_Y)
                                : isOpenSkyFallback(
                                        cullSealedDarkCaves, unloadedEdge, faceDir, worldY, voxel, adj, section, adjSec, posYNeighbor, x, y, adjZ);
                        if (!boundarySkirt && shouldCullSealedCaveFace(cullSealedDarkCaves, skyExposed, worldY, voxel, adj)) {
                            continue;
                        }
                        long key = encodeFaceKey(voxel, lightAdj, palette, skyExposed);
                        if (isTranslucentVoxel(voxel)) {
                            scratch.transSlice[rowOffset + x] = key;
                            anyTrans = true;
                        } else {
                            scratch.opaqueSlice[rowOffset + x] = key;
                            anyOpaque = true;
                        }
                    }
                }
            }

            if (anyOpaque) {
                emitGreedySlice(scratch.opaqueSlice, faceDir, faceDir, z, 1, scratch);
            }
            if (anyTrans) {
                emitGreedySlice(scratch.transSlice, faceDir, SectionMeshData.BUCKET_TRANSLUCENT, z, 1, scratch);
            }
        }
    }

    private static void meshAxisX(
            VoxelSection section,
            MaterialPalette palette,
            @Nullable VoxelSection neighbor,
            @Nullable VoxelSection posYNeighbor,
            int faceDir,
            int dx,
            int lod,
            int secOriginY,
            boolean cullSealedDarkCaves,
            Scratch scratch) {
        for (int x = 0; x < SIZE; x++) {
            boolean anyOpaque = false;
            boolean anyTrans = false;
            Arrays.fill(scratch.opaqueSlice, EMPTY_CELL);
            Arrays.fill(scratch.transSlice, EMPTY_CELL);
            int nx = x + dx;
            boolean outOfBounds = nx < 0 || nx >= SIZE;
            boolean unloadedEdge = outOfBounds && neighbor == null;
            int neighborX = dx > 0 ? 0 : SIZE - 1;

            for (int y = 0; y < SIZE; y++) {
                int rowOffset = y << 5;
                int worldY = secOriginY + (y << lod);
                for (int z = 0; z < SIZE; z++) {
                    long voxel = section.get(x, y, z);
                    if (VoxelData.isAir(voxel)) {
                        continue;
                    }
                    long adj = outOfBounds
                            ? (neighbor != null ? neighbor.get(neighborX, y, z) : VoxelData.AIR)
                            : section.get(nx, y, z);
                    boolean visible = isFaceVisible(voxel, adj);
                    boolean boundarySkirt = false;
                    long lightAdj = adj;
                    if (!visible && lod > 0 && outOfBounds && neighbor != null && !isTranslucentVoxel(voxel)) {
                        long above = (y + 1 < SIZE)
                                ? section.get(x, y + 1, z)
                                : (posYNeighbor != null ? posYNeighbor.get(x, 0, z) : VoxelData.AIR);
                        if (VoxelData.isAir(above) || (VoxelData.flags(above) & VoxelData.FLAG_OPAQUE) == 0) {
                            visible = true;
                            boundarySkirt = true;
                            lightAdj = above;
                        }
                    }
                    if (visible) {
                        VoxelSection adjSec = outOfBounds ? neighbor : section;
                        int adjX = outOfBounds ? neighborX : nx;
                        boolean skyExposed = boundarySkirt
                                ? (cullSealedDarkCaves && worldY >= DARK_CAVE_MAX_WORLD_Y)
                                : isOpenSkyFallback(
                                        cullSealedDarkCaves, unloadedEdge, faceDir, worldY, voxel, adj, section, adjSec, posYNeighbor, adjX, y, z);
                        if (!boundarySkirt && shouldCullSealedCaveFace(cullSealedDarkCaves, skyExposed, worldY, voxel, adj)) {
                            continue;
                        }
                        long key = encodeFaceKey(voxel, lightAdj, palette, skyExposed);
                        if (isTranslucentVoxel(voxel)) {
                            scratch.transSlice[rowOffset + z] = key;
                            anyTrans = true;
                        } else {
                            scratch.opaqueSlice[rowOffset + z] = key;
                            anyOpaque = true;
                        }
                    }
                }
            }

            if (anyOpaque) {
                emitGreedySlice(scratch.opaqueSlice, faceDir, faceDir, x, 2, scratch);
            }
            if (anyTrans) {
                emitGreedySlice(scratch.transSlice, faceDir, SectionMeshData.BUCKET_TRANSLUCENT, x, 2, scratch);
            }
        }
    }

    /**
     * Performs 2D greedy rectangle merging on a 32x32 slice indexed as {@code (v << 5) | u}.
     *
     * @param axisMode 0 = Y-slice (u=X, v=Z, fixed=Y), 1 = Z-slice (u=X, v=Y, fixed=Z), 2 = X-slice (u=Z, v=Y, fixed=X)
     */
    private static void emitGreedySlice(
            long[] slice,
            int faceDir,
            int bucket,
            int fixedCoord,
            int axisMode,
            Scratch scratch) {
        for (int v = 0; v < SIZE; v++) {
            int rowOffset = v << 5;
            int u = 0;
            while (u < SIZE) {
                long key = slice[rowOffset + u];
                if (key == EMPTY_CELL) {
                    u++;
                    continue;
                }
                int w = 1;
                while (u + w < SIZE && slice[rowOffset + u + w] == key) {
                    w++;
                }
                int h = 1;
                outer:
                while (v + h < SIZE) {
                    int nextRow = (v + h) << 5;
                    for (int k = 0; k < w; k++) {
                        if (slice[nextRow + u + k] != key) {
                            break outer;
                        }
                    }
                    h++;
                }
                // Clear merged rectangle so future rows skip it.
                for (int dv = 0; dv < h; dv++) {
                    int clearRow = (v + dv) << 5;
                    for (int du = 0; du < w; du++) {
                        slice[clearRow + u + du] = EMPTY_CELL;
                    }
                }

                int qx;
                int qy;
                int qz;
                int maxX;
                int maxY;
                int maxZ;
                if (axisMode == 0) {
                    qx = u;
                    qy = fixedCoord;
                    qz = v;
                    maxX = qx + w;
                    maxY = qy + 1;
                    maxZ = qz + h;
                } else if (axisMode == 1) {
                    qx = u;
                    qy = v;
                    qz = fixedCoord;
                    maxX = qx + w;
                    maxY = qy + h;
                    maxZ = qz + 1;
                } else {
                    qx = fixedCoord;
                    qy = v;
                    qz = u;
                    maxX = qx + 1;
                    maxY = qy + h;
                    maxZ = qz + w;
                }

                int materialId = (int) (key & 0xF_FFFFL);
                int skyLight = (int) ((key >>> 20) & 0xFL);
                int blockLight = (int) ((key >>> 24) & 0xFL);
                int shadingFlags = (int) ((key >>> 28) & 0xFFL);
                long packed = PackedQuad.pack(qx, qy, qz, w, h, faceDir, skyLight, blockLight, materialId, shadingFlags);
                scratch.addQuad(bucket, packed, qx, qy, qz, maxX, maxY, maxZ);
                u += w;
            }
        }
    }

    private static boolean isTranslucentVoxel(long voxel) {
        int flags = VoxelData.flags(voxel);
        return (flags & (VoxelData.FLAG_TRANSLUCENT | VoxelData.FLAG_FLUID)) != 0
                && (flags & VoxelData.FLAG_OPAQUE) == 0;
    }

    private static boolean isFaceVisible(long voxel, long adj) {
        if (VoxelData.isAir(adj)) {
            return true;
        }
        boolean voxelTrans = isTranslucentVoxel(voxel);
        boolean adjTrans = isTranslucentVoxel(adj);
        if (!voxelTrans) {
            // Opaque/cutout face is visible against translucent or cutout neighbors.
            return adjTrans || (VoxelData.flags(adj) & VoxelData.FLAG_CUTOUT) != 0;
        }
        // Translucent face is hidden against same translucent material or opaque solid block.
        if (!adjTrans) {
            return false;
        }
        return VoxelData.stateId(voxel) != VoxelData.stateId(adj);
    }

    /**
     * Detects chunk-boundary vertical slopes and ungenerated world-edge cliffs whose exposed solid
     * voxel carries {@code skyLight == 0} (because per-chunk light sampling cannot cross chunk
     * borders and air voxels are not light-encoded in {@link VoxelSection}) despite bordering
     * unobstructed open sky. Roofed caves return {@code false}.
     */
    private static boolean isOpenSkyFallback(
            boolean cullSealedDarkCaves,
            boolean unloadedEdge,
            int faceDir,
            int worldY,
            long voxel,
            long adj,
            VoxelSection self,
            @Nullable VoxelSection adjSec,
            @Nullable VoxelSection posYNeighbor,
            int ax,
            int ay,
            int az) {
        if (!cullSealedDarkCaves
                || faceDir == PackedQuad.FACE_NEG_Y
                || !VoxelData.isAir(adj)
                || VoxelData.skyLight(voxel) != 0) {
            return false;
        }
        if (unloadedEdge || adjSec == null) {
            return true;
        }
        // Check for any opaque roof directly above the exposed air cell inside adjSec
        for (int y = ay + 1; y < SIZE; y++) {
            long above = adjSec.get(ax, y, az);
            if (!VoxelData.isAir(above) && (VoxelData.flags(above) & VoxelData.FLAG_OPAQUE) != 0) {
                return false;
            }
        }
        // If the air cell lies in self, also verify posYNeighbor directly overhead has no opaque roof
        if (adjSec == self && posYNeighbor != null) {
            for (int y = 0; y < SIZE; y++) {
                long above = posYNeighbor.get(ax, y, az);
                if (!VoxelData.isAir(above) && (VoxelData.flags(above) & VoxelData.FLAG_OPAQUE) != 0) {
                    return false;
                }
            }
        }
        // Below sea level, require an empty air column below ay too (world-edge void cut, not a cave)
        if (worldY < DARK_CAVE_MAX_WORLD_Y) {
            for (int y = 0; y < ay; y++) {
                if (!VoxelData.isAir(adjSec.get(ax, y, az))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean shouldCullSealedCaveFace(
            boolean cullSealedDarkCaves, boolean skyExposed, int worldY, long voxel, long adj) {
        if (!cullSealedDarkCaves || skyExposed || worldY >= DARK_CAVE_MAX_WORLD_Y || !VoxelData.isAir(adj)) {
            return false;
        }
        return VoxelData.skyLight(voxel) == 0 && VoxelData.blockLight(voxel) == 0;
    }

    private static long encodeFaceKey(long voxel, long adj, MaterialPalette palette, boolean skyExposedFallback) {
        int matId = palette.resolveGpuMaterialId(VoxelData.stateId(voxel), VoxelData.biomeId(voxel));
        // Prefer light from the exposed neighbor air/fluid cell when available; fall back to self light.
        int sky = Math.max(VoxelData.skyLight(voxel), VoxelData.skyLight(adj));
        if (skyExposedFallback && sky == 0) {
            sky = OPEN_SKY_FALLBACK_LIGHT;
        }
        int blk = Math.max(VoxelData.blockLight(voxel), VoxelData.blockLight(adj));
        int flags = VoxelData.flags(voxel) | ((VoxelData.metadata(voxel) & 0xF) << 4);
        return (matId & 0xF_FFFFL)
                | ((sky & 0xFL) << 20)
                | ((blk & 0xFL) << 24)
                | ((flags & 0xFFL) << 28)
                | (1L << 63); // Non-zero sentinel so matId=0 never collides with EMPTY_CELL
    }

    /**
     * Reusable per-worker scratch buffers eliminating transient heap allocations during meshing.
     */
    public static final class Scratch {
        final long[] opaqueSlice = new long[SLICE_AREA];
        final long[] transSlice = new long[SLICE_AREA];
        private final long[][] buckets = new long[SectionMeshData.BUCKET_COUNT][];
        private final int[] counts = new int[SectionMeshData.BUCKET_COUNT];
        private int minX;
        private int minY;
        private int minZ;
        private int maxX;
        private int maxY;
        private int maxZ;

        public Scratch() {
            for (int i = 0; i < SectionMeshData.BUCKET_COUNT; i++) {
                buckets[i] = new long[256];
            }
        }

        void reset() {
            Arrays.fill(counts, 0);
            minX = SIZE;
            minY = SIZE;
            minZ = SIZE;
            maxX = 0;
            maxY = 0;
            maxZ = 0;
        }

        void addQuad(int bucket, long packed, int qx, int qy, int qz, int qMaxX, int qMaxY, int qMaxZ) {
            int idx = counts[bucket];
            long[] arr = buckets[bucket];
            if (idx == arr.length) {
                arr = Arrays.copyOf(arr, arr.length << 1);
                buckets[bucket] = arr;
            }
            arr[idx] = packed;
            counts[bucket] = idx + 1;

            if (qx < minX) minX = qx;
            if (qy < minY) minY = qy;
            if (qz < minZ) minZ = qz;
            if (qMaxX > maxX) maxX = qMaxX;
            if (qMaxY > maxY) maxY = qMaxY;
            if (qMaxZ > maxZ) maxZ = qMaxZ;
        }

        SectionMeshData buildResult(long key, int revision) {
            int total = 0;
            for (int c : counts) {
                total += c;
            }
            if (total == 0) {
                return SectionMeshData.empty(key, revision);
            }
            long[] merged = new long[total];
            int[] outCounts = Arrays.copyOf(counts, SectionMeshData.BUCKET_COUNT);
            int cursor = 0;
            for (int b = 0; b < SectionMeshData.BUCKET_COUNT; b++) {
                int c = counts[b];
                if (c > 0) {
                    System.arraycopy(buckets[b], 0, merged, cursor, c);
                    cursor += c;
                }
            }
            return new SectionMeshData(key, revision, minX, minY, minZ, maxX, maxY, maxZ, outCounts, merged);
        }
    }
}

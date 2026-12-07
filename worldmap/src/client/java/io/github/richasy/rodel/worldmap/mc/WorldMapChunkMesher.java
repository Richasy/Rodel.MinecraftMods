package io.github.richasy.rodel.worldmap.mc;


import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Asynchronous pure-Java 3D miniature chunk mesher generating sculpted LEGO-style chunk-local
 * vertex buffers across three Levels of Detail (LOD0 = 1x1 block, LOD1 = 2x2, LOD2 = 4x4).
 *
 * <p>Vertices are emitted in chunk-local {@code [0..16]} XZ coordinates with real world Y so chunk
 * VBOs stay valid permanently without floating-point jitter anywhere in a +/-30M Minecraft world.
 */
public final class WorldMapChunkMesher {
    private static final int BYTES_PER_VERTEX = WorldMapPipelines.BYTES_PER_VERTEX;
    private static final int DIRT_SIDE_RGB = 0x9A6A42;
    private static final int NETHER_SIDE_RGB = 0x7A393D;
    private static final int CAVE_STONE_WALL_RGB = 0x8C949E;
    private static final int CAVE_DEEPSLATE_WALL_RGB = 0x585E6B;
    private static final int END_WALL_RGB = 0xC9C396;
    private static final float PART_BRICK = 0f;
    private static final float PART_SMOOTH = 1f;
    private static final float PART_BASE_TRIM = 2f;
    private static final float PART_SUBMERGED_BRICK = 3f;

    public record BuiltChunkMesh(
        int chunkX,
        int chunkZ,
        int lod,
        boolean cutaway,
        int sliceY,
        long contentHash,
        ByteBuffer opaqueData,
        int opaqueVertexCount,
        ByteBuffer translucentData,
        int translucentVertexCount
    ) {}

    static final class VertexWriter {
        private byte[] buf;
        private int pos;
        private int vertexCount;

        VertexWriter(int initialVertices) {
            this.buf = new byte[Math.max(256, initialVertices) * BYTES_PER_VERTEX];
        }

        int vertexCount() {
            return vertexCount;
        }

        private void ensureCapacity(int additionalVertices) {
            int needed = pos + additionalVertices * BYTES_PER_VERTEX;
            if (needed <= buf.length) {
                return;
            }
            int nextLen = buf.length;
            while (nextLen < needed) {
                nextLen <<= 1;
            }
            byte[] grown = new byte[nextLen];
            System.arraycopy(buf, 0, grown, 0, pos);
            buf = grown;
        }

        private void putFloat(float v) {
            int bits = Float.floatToRawIntBits(v);
            buf[pos++] = (byte) (bits & 0xFF);
            buf[pos++] = (byte) ((bits >>> 8) & 0xFF);
            buf[pos++] = (byte) ((bits >>> 16) & 0xFF);
            buf[pos++] = (byte) ((bits >>> 24) & 0xFF);
        }

        void vertex(
            float x, float y, float z,
            float nx, float ny, float nz,
            int rgb24, float alphaOrAo,
            float matClass, float sunVis,
            float localGlow, float brickPart
        ) {
            ensureCapacity(1);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putFloat(nx);
            putFloat(ny);
            putFloat(nz);
            buf[pos++] = (byte) ((rgb24 >>> 16) & 0xFF);
            buf[pos++] = (byte) ((rgb24 >>> 8) & 0xFF);
            buf[pos++] = (byte) (rgb24 & 0xFF);
            buf[pos++] = (byte) Math.max(0, Math.min(255, Math.round(alphaOrAo * 255f)));
            putFloat(matClass);
            putFloat(sunVis);
            putFloat(localGlow);
            putFloat(brickPart);
            vertexCount++;
        }

        void quad(
            float x0, float y0, float z0, float a0,
            float x1, float y1, float z1, float a1,
            float x2, float y2, float z2, float a2,
            float x3, float y3, float z3, float a3,
            float nx, float ny, float nz,
            int rgb24, float matClass, float sunVis, float glow, float brickPart
        ) {
            ensureCapacity(6);
            vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, sunVis, glow, brickPart);
            vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, sunVis, glow, brickPart);
            vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, sunVis, glow, brickPart);
            vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, sunVis, glow, brickPart);
            vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, sunVis, glow, brickPart);
            vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, sunVis, glow, brickPart);
        }

        void box(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int rgb24, float alphaOrAo, float sunVis,
            float matClass, float glow, float brickPart
        ) {
            quad(x0, y1, z1, alphaOrAo, x1, y1, z1, alphaOrAo, x1, y1, z0, alphaOrAo, x0, y1, z0, alphaOrAo, 0f, 1f, 0f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x0, y0, z0, alphaOrAo * 0.8f, x1, y0, z0, alphaOrAo * 0.8f, x1, y0, z1, alphaOrAo * 0.8f, x0, y0, z1, alphaOrAo * 0.8f, 0f, -1f, 0f, rgb24, matClass, sunVis * 0.35f, glow, brickPart);
            quad(x1, y0, z1, alphaOrAo * 0.9f, x1, y0, z0, alphaOrAo * 0.9f, x1, y1, z0, alphaOrAo, x1, y1, z1, alphaOrAo, 1f, 0f, 0f, rgb24, matClass, sunVis * 0.82f, glow, brickPart);
            quad(x0, y0, z0, alphaOrAo * 0.9f, x0, y0, z1, alphaOrAo * 0.9f, x0, y1, z1, alphaOrAo, x0, y1, z0, alphaOrAo, -1f, 0f, 0f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x0, y0, z1, alphaOrAo * 0.92f, x1, y0, z1, alphaOrAo * 0.92f, x1, y1, z1, alphaOrAo, x0, y1, z1, alphaOrAo, 0f, 0f, 1f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x1, y0, z0, alphaOrAo * 0.88f, x0, y0, z0, alphaOrAo * 0.88f, x0, y1, z0, alphaOrAo, x1, y1, z0, alphaOrAo, 0f, 0f, -1f, rgb24, matClass, sunVis * 0.80f, glow, brickPart);
        }

        ByteBuffer toDirectByteBuffer() {
            if (pos == 0) {
                return ByteBuffer.allocateDirect(BYTES_PER_VERTEX).order(ByteOrder.nativeOrder()).limit(0);
            }
            ByteBuffer out = ByteBuffer.allocateDirect(pos).order(ByteOrder.nativeOrder());
            out.put(buf, 0, pos);
            out.flip();
            return out;
        }
    }

    private WorldMapChunkMesher() {}

    public static BuiltChunkMesh build(WorldMapChunkSnapshot snap, int lod) {
        int step = switch (lod) {
            case 2 -> 4;
            case 1 -> 2;
            default -> 1;
        };
        int grid = 16 / step;
        int estVerts = grid * grid * (step == 1 ? 26 : 18);
        VertexWriter opaque = new VertexWriter(estVerts);
        VertexWriter translucent = new VertexWriter(Math.max(128, grid * grid * 6));

        int[] cellGroundY = new int[grid * grid];
        int[] cellGroundRgb = new int[grid * grid];
        byte[] cellGroundShape = new byte[grid * grid];
        byte[] cellGroundMat = new byte[grid * grid];
        int[] cellWaterY = new int[grid * grid];
        int[] cellWaterRgb = new int[grid * grid];
        int[] cellCanopyY = new int[grid * grid];
        int[] cellCanopyRgb = new int[grid * grid];
        byte[] cellCanopyMat = new byte[grid * grid];
        int[] cellCanopyThick = new int[grid * grid];
        int[] cellAccentY = new int[grid * grid];
        int[] cellAccentRgb = new int[grid * grid];
        byte[] cellAccentShape = new byte[grid * grid];
        byte[] cellAccentMat = new byte[grid * grid];
        // Opaque shadow-caster height (ground + raised canopy, excluding translucent water so water
        // never casts solid chunk-bounded shadows onto submerged riverbeds).
        int[] cellOpaqueShadowY = new int[grid * grid];

        // 1. Downsample / gather cells for requested LOD.
        for (int gz = 0; gz < grid; gz++) {
            for (int gx = 0; gx < grid; gx++) {
                int ci = gz * grid + gx;
                int sx = gx * step;
                int sz = gz * step;
                if (step == 1) {
                    short gy = snap.groundY(sx, sz);
                    cellGroundY[ci] = gy;
                    cellGroundRgb[ci] = snap.groundRgb(sx, sz);
                    cellGroundShape[ci] = snap.groundShape(sx, sz);
                    cellGroundMat[ci] = snap.groundMat(sx, sz);
                    cellWaterY[ci] = snap.waterY(sx, sz);
                    cellWaterRgb[ci] = snap.waterRgb(sx, sz);
                    cellCanopyY[ci] = snap.canopyY(sx, sz);
                    cellCanopyRgb[ci] = snap.canopyRgb(sx, sz);
                    cellCanopyMat[ci] = snap.canopyMat(sx, sz);
                    cellCanopyThick[ci] = snap.canopyThickness(sx, sz);
                    cellAccentY[ci] = snap.accentY(sx, sz);
                    cellAccentRgb[ci] = snap.accentRgb(sx, sz);
                    cellAccentShape[ci] = snap.accentShape(sx, sz);
                    cellAccentMat[ci] = snap.accentMat(sx, sz);
                    int opaqueTop = gy;
                    int cyVal = cellCanopyY[ci];
                    if (cyVal != WorldMapChunkSnapshot.NO_HEIGHT) {
                        opaqueTop = Math.max(opaqueTop, cyVal + Math.max(1, cellCanopyThick[ci]) - 1);
                    }
                    cellOpaqueShadowY[ci] = opaqueTop;
                } else {
                    downsampleCell(
                        snap, sx, sz, step, ci,
                        cellGroundY, cellGroundRgb, cellGroundShape, cellGroundMat,
                        cellWaterY, cellWaterRgb,
                        cellCanopyY, cellCanopyRgb, cellCanopyMat, cellCanopyThick,
                        cellAccentY, cellAccentRgb, cellAccentShape, cellAccentMat,
                        cellOpaqueShadowY
                    );
                }
            }
        }

        int sideDirtRgb = snap.dimensionKind() == WorldMapMaterials.DIM_NETHER ? NETHER_SIDE_RGB : DIRT_SIDE_RGB;
        float stepF = step;

        // 2. Emit culled sculpted miniature columns with watertight skirts, directional sun-shadows, and AO.
        for (int gz = 0; gz < grid; gz++) {
            for (int gx = 0; gx < grid; gx++) {
                int ci = gz * grid + gx;
                int gy = cellGroundY[ci];
                if (gy == WorldMapChunkSnapshot.NO_HEIGHT) {
                    continue;
                }
                float x0 = gx * stepF;
                float z0 = gz * stepF;
                float x1 = x0 + stepF;
                float z1 = z0 + stepF;
                float topY = gy + 1.0f;
                byte gShape = cellGroundShape[ci];
                if (gShape == WorldMapMaterials.SHAPE_SLAB_BOTTOM) {
                    topY = gy + 0.55f;
                }

                int rgb = cellGroundRgb[ci];
                byte mat = cellGroundMat[ci];
                boolean grassSplit = (mat == WorldMapMaterials.MAT_GRASS_EARTH);
                boolean isCutCap = (mat == WorldMapChunkSnapshot.MAT_CUTAWAY_CAP);
                float part = isCutCap ? PART_BASE_TRIM : PART_BRICK;
                float glow = (mat == WorldMapMaterials.MAT_EMISSIVE) ? 0.65f : 0f;

                // Fast height-differential sun visibility (sun comes from -X, +Y, +Z).
                float sunVis = estimateSunVisibility(cellOpaqueShadowY, grid, gx, gz, gy + 1, step);
                if (cellCanopyY[ci] != WorldMapChunkSnapshot.NO_HEIGHT) {
                    sunVis *= 0.48f;
                }

                // Smooth 4-corner terrain AO from neighboring elevation steps.
                float a0 = columnCornerAo(cellGroundY, grid, gx, gz, -1, 1, gy);
                float a1 = columnCornerAo(cellGroundY, grid, gx, gz, 1, 1, gy);
                float a2 = columnCornerAo(cellGroundY, grid, gx, gz, 1, -1, gy);
                float a3 = columnCornerAo(cellGroundY, grid, gx, gz, -1, -1, gy);

                // Underwater riverbed shading
                int wy = cellWaterY[ci];
                boolean submerged = (wy != WorldMapChunkSnapshot.NO_HEIGHT && wy >= gy);
                if (submerged) {
                    int depth = Math.max(1, Math.min(12, wy - gy + 1));
                    rgb = darkenRgb(rgb, Math.max(0.55f, 1.0f - depth * 0.035f));
                    if (!isCutCap) {
                        part = PART_SUBMERGED_BRICK;
                    }
                }

                // Top face
                opaque.quad(
                    x0, topY, z1, a0,
                    x1, topY, z1, a1,
                    x1, topY, z0, a2,
                    x0, topY, z0, a3,
                    0f, 1f, 0f, rgb, mat, sunVis, glow, part
                );

                // Exposed cliff/step side skirts against all 4 neighbors (watertight boundary skirt = 5 blocks).
                int strataWallRgb = snap.dimensionKind() == WorldMapMaterials.DIM_NETHER
                    ? NETHER_SIDE_RGB
                    : (snap.dimensionKind() == WorldMapMaterials.DIM_END
                        ? END_WALL_RGB
                        : (gy < 4 ? CAVE_DEEPSLATE_WALL_RGB : CAVE_STONE_WALL_RGB));
                int skirtLowerRgb = isCutCap ? strataWallRgb : sideDirtRgb;
                boolean splitSkirt = grassSplit || isCutCap;
                emitSideSkirtIfExposed(opaque, cellGroundY, grid, gx, gz, 1, 0, gy, x1, z1, x1, z0, topY, 1f, 0f, 0f, rgb, skirtLowerRgb, splitSkirt, isCutCap, mat, sunVis * 0.84f, glow, part);
                emitSideSkirtIfExposed(opaque, cellGroundY, grid, gx, gz, -1, 0, gy, x0, z0, x0, z1, topY, -1f, 0f, 0f, rgb, skirtLowerRgb, splitSkirt, isCutCap, mat, sunVis, glow, part);
                emitSideSkirtIfExposed(opaque, cellGroundY, grid, gx, gz, 0, 1, gy, x0, z1, x1, z1, topY, 0f, 0f, 1f, rgb, skirtLowerRgb, splitSkirt, isCutCap, mat, sunVis, glow, part);
                emitSideSkirtIfExposed(opaque, cellGroundY, grid, gx, gz, 0, -1, gy, x1, z0, x0, z0, topY, 0f, 0f, -1f, rgb, skirtLowerRgb, splitSkirt, isCutCap, mat, sunVis * 0.80f, glow, part);

                // Translucent water surface + exposed shoreline edges
                if (wy != WorldMapChunkSnapshot.NO_HEIGHT && wy >= gy) {
                    float wTop = wy + 0.88f;
                    int depth = Math.max(1, Math.min(14, wy - gy + 1));
                    int wCol = tintWaterByDepth(cellWaterRgb[ci], depth);
                    float wAlpha = Math.min(0.84f, 0.54f + depth * 0.025f);
                    float wSun = estimateSunVisibility(cellOpaqueShadowY, grid, gx, gz, wy + 1, step);
                    translucent.quad(
                        x0, wTop, z1, wAlpha,
                        x1, wTop, z1, wAlpha,
                        x1, wTop, z0, wAlpha,
                        x0, wTop, z0, wAlpha,
                        0f, 1f, 0f, wCol, WorldMapMaterials.MAT_WATER, wSun, 0f, PART_BRICK
                    );
                    emitWaterSideIfExposed(translucent, cellWaterY, cellGroundY, grid, gx, gz, 1, 0, wy, gy, x1, z1, x1, z0, wTop, 1f, 0f, 0f, wCol, wAlpha, wSun);
                    emitWaterSideIfExposed(translucent, cellWaterY, cellGroundY, grid, gx, gz, -1, 0, wy, gy, x0, z0, x0, z1, wTop, -1f, 0f, 0f, wCol, wAlpha, wSun);
                    emitWaterSideIfExposed(translucent, cellWaterY, cellGroundY, grid, gx, gz, 0, 1, wy, gy, x0, z1, x1, z1, wTop, 0f, 0f, 1f, wCol, wAlpha, wSun);
                    emitWaterSideIfExposed(translucent, cellWaterY, cellGroundY, grid, gx, gz, 0, -1, wy, gy, x1, z0, x0, z0, wTop, 0f, 0f, -1f, wCol, wAlpha, wSun);
                }

                // Raised 3D tree canopy / roof overhang
                int cy = cellCanopyY[ci];
                if (cy != WorldMapChunkSnapshot.NO_HEIGHT) {
                    int cThick = Math.max(1, cellCanopyThick[ci]);
                    float cSun = estimateSunVisibility(cellOpaqueShadowY, grid, gx, gz, cy + cThick, step);
                    opaque.box(
                        x0, cy, z0,
                        x1, cy + cThick, z1,
                        cellCanopyRgb[ci], 0.94f, cSun,
                        cellCanopyMat[ci], 0f, PART_BRICK
                    );
                }

                // Fine accents (torches, lanterns, flowers, snow carpets, fences, bamboo) on LOD0 & LOD1
                int ay = cellAccentY[ci];
                if (ay != WorldMapChunkSnapshot.NO_HEIGHT && step <= 2) {
                    emitAccent(opaque, x0, z0, stepF, ay, cellAccentRgb[ci], cellAccentShape[ci], cellAccentMat[ci], sunVis);
                }
            }
        }

        return new BuiltChunkMesh(
            snap.chunkX(),
            snap.chunkZ(),
            lod,
            snap.cutaway(),
            snap.sliceY(),
            snap.contentHash(),
            opaque.toDirectByteBuffer(),
            opaque.vertexCount(),
            translucent.toDirectByteBuffer(),
            translucent.vertexCount()
        );
    }

    private static void downsampleCell(
        WorldMapChunkSnapshot snap,
        int sx,
        int sz,
        int step,
        int ci,
        int[] cellGroundY,
        int[] cellGroundRgb,
        byte[] cellGroundShape,
        byte[] cellGroundMat,
        int[] cellWaterY,
        int[] cellWaterRgb,
        int[] cellCanopyY,
        int[] cellCanopyRgb,
        byte[] cellCanopyMat,
        int[] cellCanopyThick,
        int[] cellAccentY,
        int[] cellAccentRgb,
        byte[] cellAccentShape,
        byte[] cellAccentMat,
        int[] cellOpaqueShadowY
    ) {
        int bestGy = WorldMapChunkSnapshot.NO_HEIGHT;
        int bestIdxX = sx;
        int bestIdxZ = sz;
        long sumGy = 0;
        int countGy = 0;
        int sumR = 0;
        int sumG = 0;
        int sumB = 0;
        int snowCoverCount = 0;

        int bestWy = WorldMapChunkSnapshot.NO_HEIGHT;
        int bestWrgb = 0;
        int bestCy = WorldMapChunkSnapshot.NO_HEIGHT;
        int bestCrgb = 0;
        byte bestCmat = WorldMapMaterials.MAT_FOLIAGE;
        int bestCthick = 0;
        int bestAy = WorldMapChunkSnapshot.NO_HEIGHT;
        int bestArgb = 0;
        byte bestAsh = WorldMapMaterials.SHAPE_AIR;
        byte bestAmat = WorldMapMaterials.MAT_STONE;
        int maxOpaqueY = WorldMapChunkSnapshot.NO_HEIGHT;

        for (int dz = 0; dz < step; dz++) {
            for (int dx = 0; dx < step; dx++) {
                int lx = sx + dx;
                int lz = sz + dz;
                short gy = snap.groundY(lx, lz);
                if (gy != WorldMapChunkSnapshot.NO_HEIGHT) {
                    sumGy += gy;
                    countGy++;
                    int c = snap.groundRgb(lx, lz);
                    byte ashCheck = snap.accentShape(lx, lz);
                    if (snap.accentY(lx, lz) != WorldMapChunkSnapshot.NO_HEIGHT
                        && ashCheck == WorldMapMaterials.SHAPE_CARPET) {
                        c = snap.accentRgb(lx, lz);
                        snowCoverCount++;
                    }
                    sumR += (c >>> 16) & 0xFF;
                    sumG += (c >>> 8) & 0xFF;
                    sumB += c & 0xFF;
                    if (gy > bestGy) {
                        bestGy = gy;
                        bestIdxX = lx;
                        bestIdxZ = lz;
                    }
                }
                short wy = snap.waterY(lx, lz);
                if (wy != WorldMapChunkSnapshot.NO_HEIGHT && wy > bestWy) {
                    bestWy = wy;
                    bestWrgb = snap.waterRgb(lx, lz);
                }
                short cy = snap.canopyY(lx, lz);
                if (cy != WorldMapChunkSnapshot.NO_HEIGHT && cy > bestCy) {
                    bestCy = cy;
                    bestCrgb = snap.canopyRgb(lx, lz);
                    bestCmat = snap.canopyMat(lx, lz);
                    bestCthick = snap.canopyThickness(lx, lz);
                }
                short ay = snap.accentY(lx, lz);
                if (ay != WorldMapChunkSnapshot.NO_HEIGHT && snap.accentMat(lx, lz) == WorldMapMaterials.MAT_EMISSIVE) {
                    bestAy = ay;
                    bestArgb = snap.accentRgb(lx, lz);
                    bestAsh = snap.accentShape(lx, lz);
                    bestAmat = snap.accentMat(lx, lz);
                }
                int opaqueY = gy;
                if (cy != WorldMapChunkSnapshot.NO_HEIGHT) {
                    opaqueY = Math.max(opaqueY, cy + Math.max(1, snap.canopyThickness(lx, lz)) - 1);
                }
                if (opaqueY > maxOpaqueY) {
                    maxOpaqueY = opaqueY;
                }
            }
        }

        if (countGy == 0) {
            cellGroundY[ci] = WorldMapChunkSnapshot.NO_HEIGHT;
            cellWaterY[ci] = WorldMapChunkSnapshot.NO_HEIGHT;
            cellCanopyY[ci] = WorldMapChunkSnapshot.NO_HEIGHT;
            cellAccentY[ci] = WorldMapChunkSnapshot.NO_HEIGHT;
            cellOpaqueShadowY[ci] = WorldMapChunkSnapshot.NO_HEIGHT;
            return;
        }

        int avgGy = (int) Math.round((double) sumGy / countGy);
        int avgRgb = ((sumR / countGy) << 16) | ((sumG / countGy) << 8) | (sumB / countGy);
        cellGroundY[ci] = avgGy;
        cellGroundRgb[ci] = avgRgb;
        cellGroundShape[ci] = snap.groundShape(bestIdxX, bestIdxZ);
        cellGroundMat[ci] = (snowCoverCount * 2 >= countGy)
            ? WorldMapMaterials.MAT_STONE
            : snap.groundMat(bestIdxX, bestIdxZ);
        cellWaterY[ci] = bestWy;
        cellWaterRgb[ci] = bestWrgb;
        cellCanopyY[ci] = bestCy;
        cellCanopyRgb[ci] = bestCrgb;
        cellCanopyMat[ci] = bestCmat;
        cellCanopyThick[ci] = bestCthick;
        cellAccentY[ci] = bestAy;
        cellAccentRgb[ci] = bestArgb;
        cellAccentShape[ci] = bestAsh;
        cellAccentMat[ci] = bestAmat;
        cellOpaqueShadowY[ci] = maxOpaqueY;
    }

    private static void emitSideSkirtIfExposed(
        VertexWriter w,
        int[] heights,
        int grid,
        int gx,
        int gz,
        int dx,
        int dz,
        int curY,
        float ax,
        float az,
        float bx,
        float bz,
        float topY,
        float nx,
        float ny,
        float nz,
        int topRgb,
        int sideDirtRgb,
        boolean grassSplit,
        boolean isCutCap,
        byte mat,
        float sunVis,
        float glow,
        float part
    ) {
        int nxIdx = gx + dx;
        int nzIdx = gz + dz;
        int neighborY;
        if (nxIdx < 0 || nxIdx >= grid || nzIdx < 0 || nzIdx >= grid) {
            // Emit a clean 6-block edge skirt along chunk borders so height steps across adjacent chunks never crack!
            neighborY = curY - 6;
        } else {
            neighborY = heights[nzIdx * grid + nxIdx];
            if (neighborY == WorldMapChunkSnapshot.NO_HEIGHT) {
                neighborY = curY - 6;
            }
        }
        if (neighborY >= curY) {
            return;
        }
        float bottomY = Math.max(neighborY + 1.0f, curY - 24.0f);
        if (grassSplit && topY - bottomY > 0.35f) {
            float splitY = topY - 0.34f;
            float lowerPart = isCutCap ? PART_BRICK : part;
            w.quad(
                ax, bottomY, az, 0.82f,
                bx, bottomY, bz, 0.82f,
                bx, splitY, bz, 0.94f,
                ax, splitY, az, 0.94f,
                nx, ny, nz, sideDirtRgb, WorldMapMaterials.MAT_STONE, sunVis, glow, lowerPart
            );
            w.quad(
                ax, splitY, az, 0.96f,
                bx, splitY, bz, 0.96f,
                bx, topY, bz, 1.0f,
                ax, topY, az, 1.0f,
                nx, ny, nz, topRgb, mat, sunVis, glow, part
            );
        } else {
            w.quad(
                ax, bottomY, az, 0.84f,
                bx, bottomY, bz, 0.84f,
                bx, topY, bz, 0.98f,
                ax, topY, az, 0.98f,
                nx, ny, nz, topRgb, mat, sunVis, glow, part
            );
        }
    }

    private static void emitWaterSideIfExposed(
        VertexWriter w,
        int[] waterHeights,
        int[] groundHeights,
        int grid,
        int gx,
        int gz,
        int dx,
        int dz,
        int wy,
        int gy,
        float ax,
        float az,
        float bx,
        float bz,
        float wTop,
        float nx,
        float ny,
        float nz,
        int wCol,
        float wAlpha,
        float wSun
    ) {
        int nxIdx = gx + dx;
        int nzIdx = gz + dz;
        if (nxIdx < 0 || nxIdx >= grid || nzIdx < 0 || nzIdx >= grid) {
            return;
        }
        int nIdx = nzIdx * grid + nxIdx;
        if (waterHeights[nIdx] >= wy || groundHeights[nIdx] >= wy) {
            return;
        }
        float wBot = Math.max(gy + 0.5f, wy - 4.0f);
        if (wTop <= wBot) {
            return;
        }
        w.quad(
            ax, wBot, az, wAlpha * 0.92f,
            bx, wBot, bz, wAlpha * 0.92f,
            bx, wTop, bz, wAlpha,
            ax, wTop, az, wAlpha,
            nx, ny, nz, wCol, WorldMapMaterials.MAT_WATER, wSun, 0f, PART_BRICK
        );
    }

    private static void emitAccent(
        VertexWriter w,
        float x0,
        float z0,
        float stepF,
        int ay,
        int rgb,
        byte shape,
        byte mat,
        float sunVis
    ) {
        float cx = x0 + stepF * 0.5f;
        float cz = z0 + stepF * 0.5f;
        switch (shape) {
            case WorldMapMaterials.SHAPE_TORCH -> {
                float r = 0.16f * stepF;
                w.box(cx - r, ay, cz - r, cx + r, ay + 0.55f, cz + r, 0x7A5738, 0.95f, 1.0f, WorldMapMaterials.MAT_WOOD, 0.5f, PART_SMOOTH);
                w.box(cx - r * 1.25f, ay + 0.52f, cz - r * 1.25f, cx + r * 1.25f, ay + 0.88f, cz + r * 1.25f, rgb, 1.0f, 1.0f, WorldMapMaterials.MAT_EMISSIVE, 1.0f, PART_SMOOTH);
            }
            case WorldMapMaterials.SHAPE_CARPET ->
                w.box(x0 + 0.02f, ay, z0 + 0.02f, x0 + stepF - 0.02f, ay + 0.16f, z0 + stepF - 0.02f, rgb, 0.96f, sunVis, mat, 0f, PART_BRICK);
            case WorldMapMaterials.SHAPE_POST, WorldMapMaterials.SHAPE_STALK -> {
                float r = 0.20f * stepF;
                w.box(cx - r, ay, cz - r, cx + r, ay + 0.95f, cz + r, rgb, 0.92f, sunVis, mat, 0f, PART_SMOOTH);
            }
            case WorldMapMaterials.SHAPE_PLANT -> {
                float r = 0.24f * stepF;
                w.box(cx - r, ay, cz - r, cx + r, ay + 0.42f, cz + r, rgb, 0.94f, sunVis, WorldMapMaterials.MAT_FOLIAGE, 0f, PART_SMOOTH);
            }
            default -> {}
        }
    }

    private static float estimateSunVisibility(int[] topVis, int grid, int gx, int gz, int y, int step) {
        // Studio sun vector (-0.38, +0.84, +0.40) -> check stepped height occlusion in (-X, +Z) direction.
        float vis = 1.0f;
        for (int k = 1; k <= 3; k++) {
            int sx = gx - k;
            int sz = gz + k;
            if (sx < 0 || sz >= grid) {
                break;
            }
            int h = topVis[sz * grid + sx];
            if (h != WorldMapChunkSnapshot.NO_HEIGHT) {
                float required = y + k * step * 1.55f;
                if (h > required) {
                    vis = Math.min(vis, 0.28f);
                    break;
                } else if (h > required - step * 1.1f) {
                    vis = Math.min(vis, 0.62f);
                }
            }
        }
        return vis;
    }

    private static float columnCornerAo(int[] heights, int grid, int gx, int gz, int dx, int dz, int curY) {
        int occluders = 0;
        if (isHigher(heights, grid, gx + dx, gz, curY)) occluders++;
        if (isHigher(heights, grid, gx, gz + dz, curY)) occluders++;
        if (occluders == 2 || isHigher(heights, grid, gx + dx, gz + dz, curY)) occluders++;
        return switch (occluders) {
            case 0 -> 1.0f;
            case 1 -> 0.87f;
            case 2 -> 0.74f;
            default -> 0.62f;
        };
    }

    private static boolean isHigher(int[] heights, int grid, int x, int z, int curY) {
        if (x < 0 || x >= grid || z < 0 || z >= grid) {
            return false;
        }
        int h = heights[z * grid + x];
        return h != WorldMapChunkSnapshot.NO_HEIGHT && h > curY;
    }

    private static int tintWaterByDepth(int baseRgb, int depth) {
        float factor = Math.max(0.62f, 1.04f - depth * 0.032f);
        int r = Math.max(0, Math.min(255, Math.round(((baseRgb >>> 16) & 0xFF) * factor * 0.90f)));
        int g = Math.max(0, Math.min(255, Math.round(((baseRgb >>> 8) & 0xFF) * factor * 0.96f)));
        int b = Math.max(0, Math.min(255, Math.round((baseRgb & 0xFF) * Math.min(1.06f, factor * 1.05f))));
        return (r << 16) | (g << 8) | b;
    }

    private static int darkenRgb(int rgb, float factor) {
        int r = Math.max(0, Math.min(255, Math.round(((rgb >>> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((rgb >>> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((rgb & 0xFF) * factor)));
        return (r << 16) | (g << 8) | b;
    }
}

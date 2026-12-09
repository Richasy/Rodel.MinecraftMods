package io.github.richasy.rodel.ui.mc.render.diorama;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Builds glossy, injection-molded LEGO collector's diorama geometry from a {@link WorldDioramaData}
 * voxel slice:
 * <ul>
 *   <li>Sculpted 3D raised octagonal LEGO studs on exposed brick top faces</li>
 *   <li>CPU-raytraced 3D voxel sun shadows along studio key light {@code L = normalize(-0.38, 0.84, 0.40)}</li>
 *   <li>Smooth 4-corner voxel ambient occlusion and warm local lantern/torch bounce lighting</li>
 *   <li>Framed LEGO Architecture Collector's Display Tray cradling the terrain cleanly (zero raw sliced edges)</li>
 *   <li>Miniature LEGO minifigure-style player standing at the player's saved location and yaw</li>
 * </ul>
 *
 * <p>Uses {@link DioramaPipelines#DIORAMA_3D_VERTEX_FORMAT} (44 bytes/vertex):
 * {@code Position(3f) + Normal(3f) + Color(RGBA8: rgb, ao/alpha) + UV0(2f: mat, sunVis) + UV1(2f: glow, brickPart)}.
 */
public final class DioramaMeshBuilder {
    public static final int BYTES_PER_VERTEX = 44;
    private static final float HALF_X = WorldDioramaData.SIZE_X * 0.5f;
    private static final float HALF_Z = WorldDioramaData.SIZE_Z * 0.5f;
    private static final int DIRT_SIDE_RGB = 0x9A6A42;
    private static final int NETHER_SIDE_RGB = 0x7A393D;

    // Normalized studio key light direction (upper-left-front, matching WorldDioramaRenderer & Title Screen).
    private static final float SUN_LEN = (float) Math.sqrt(0.38 * 0.38 + 0.84 * 0.84 + 0.40 * 0.40);
    private static final float SUN_X = -0.38f / SUN_LEN;
    private static final float SUN_Y = 0.84f / SUN_LEN;
    private static final float SUN_Z = 0.40f / SUN_LEN;

    private static final float PART_BRICK = 0f;
    private static final float PART_SMOOTH = 1f;
    private static final float PART_BASE_TRIM = 2f;

    public record BuiltMesh(
        ByteBuffer opaqueData,
        int opaqueVertexCount,
        ByteBuffer translucentData,
        int translucentVertexCount,
        byte dimensionKind
    ) {}

    private static final class VertexWriter {
        private byte[] buf;
        private int pos;
        private int vertexCount;

        private VertexWriter(int initialVertices) {
            this.buf = new byte[Math.max(512, initialVertices) * BYTES_PER_VERTEX];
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

        private void vertex(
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

        private void quad(
            float x0, float y0, float z0, float a0, float s0,
            float x1, float y1, float z1, float a1, float s1,
            float x2, float y2, float z2, float a2, float s2,
            float x3, float y3, float z3, float a3, float s3,
            float nx, float ny, float nz,
            int rgb24, float matClass, float glow, float brickPart
        ) {
            ensureCapacity(6);
            if (a0 + a2 < a1 + a3) {
                vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, s1, glow, brickPart);
                vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, s2, glow, brickPart);
                vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, s3, glow, brickPart);
                vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, s1, glow, brickPart);
                vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, s3, glow, brickPart);
                vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, s0, glow, brickPart);
            } else {
                vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, s0, glow, brickPart);
                vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, s1, glow, brickPart);
                vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, s2, glow, brickPart);
                vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, s0, glow, brickPart);
                vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, s2, glow, brickPart);
                vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, s3, glow, brickPart);
            }
        }

        private void box(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int rgb24, float alphaOrAo, float sunVis,
            float matClass, float glow, float brickPart
        ) {
            quad(x0, y1, z1, alphaOrAo, sunVis, x1, y1, z1, alphaOrAo, sunVis, x1, y1, z0, alphaOrAo, sunVis, x0, y1, z0, alphaOrAo, sunVis, 0f, 1f, 0f, rgb24, matClass, glow, brickPart);
            quad(x0, y0, z0, alphaOrAo, sunVis, x1, y0, z0, alphaOrAo, sunVis, x1, y0, z1, alphaOrAo, sunVis, x0, y0, z1, alphaOrAo, sunVis, 0f, -1f, 0f, rgb24, matClass, glow, brickPart);
            quad(x1, y0, z1, alphaOrAo, sunVis, x1, y0, z0, alphaOrAo, sunVis, x1, y1, z0, alphaOrAo, sunVis, x1, y1, z1, alphaOrAo, sunVis, 1f, 0f, 0f, rgb24, matClass, glow, brickPart);
            quad(x0, y0, z0, alphaOrAo, sunVis, x0, y0, z1, alphaOrAo, sunVis, x0, y1, z1, alphaOrAo, sunVis, x0, y1, z0, alphaOrAo, sunVis, -1f, 0f, 0f, rgb24, matClass, glow, brickPart);
            quad(x0, y0, z1, alphaOrAo, sunVis, x1, y0, z1, alphaOrAo, sunVis, x1, y1, z1, alphaOrAo, sunVis, x0, y1, z1, alphaOrAo, sunVis, 0f, 0f, 1f, rgb24, matClass, glow, brickPart);
            quad(x1, y0, z0, alphaOrAo, sunVis, x0, y0, z0, alphaOrAo, sunVis, x0, y1, z0, alphaOrAo, sunVis, x1, y1, z0, alphaOrAo, sunVis, 0f, 0f, -1f, rgb24, matClass, glow, brickPart);
        }

        private void rotatedBox(
            float cx, float cy, float cz,
            float cosYaw, float sinYaw,
            float lx0, float ly0, float lz0,
            float lx1, float ly1, float lz1,
            int rgb24, float ao, float sunVis, float matClass, float glow
        ) {
            float[][] p = new float[8][3];
            float[] xs = {lx0, lx1};
            float[] ys = {ly0, ly1};
            float[] zs = {lz0, lz1};
            int k = 0;
            for (int iy = 0; iy < 2; iy++) {
                for (int iz = 0; iz < 2; iz++) {
                    for (int ix = 0; ix < 2; ix++) {
                        float rx = xs[ix] * cosYaw + zs[iz] * sinYaw;
                        float rz = -xs[ix] * sinYaw + zs[iz] * cosYaw;
                        p[k][0] = cx + rx;
                        p[k][1] = cy + ys[iy];
                        p[k][2] = cz + rz;
                        k++;
                    }
                }
            }
            emitRotFace(p[6], p[7], p[5], p[4], 0f, 1f, 0f, rgb24, ao, sunVis, matClass, glow);
            emitRotFace(p[0], p[1], p[3], p[2], 0f, -1f, 0f, rgb24, ao, sunVis, matClass, glow);
            emitRotFace(p[3], p[1], p[5], p[7], cosYaw, 0f, -sinYaw, rgb24, ao, sunVis, matClass, glow);
            emitRotFace(p[0], p[2], p[6], p[4], -cosYaw, 0f, sinYaw, rgb24, ao, sunVis, matClass, glow);
            emitRotFace(p[2], p[3], p[7], p[6], sinYaw, 0f, cosYaw, rgb24, ao, sunVis, matClass, glow);
            emitRotFace(p[1], p[0], p[4], p[5], -sinYaw, 0f, -cosYaw, rgb24, ao, sunVis, matClass, glow);
        }

        private void emitRotFace(
            float[] a, float[] b, float[] c, float[] d,
            float nx, float ny, float nz,
            int rgb24, float ao, float sunVis, float matClass, float glow
        ) {
            quad(
                a[0], a[1], a[2], ao, sunVis,
                b[0], b[1], b[2], ao, sunVis,
                c[0], c[1], c[2], ao, sunVis,
                d[0], d[1], d[2], ao, sunVis,
                nx, ny, nz, rgb24, matClass, glow, PART_BRICK
            );
        }

        private ByteBuffer toDirectByteBuffer() {
            ByteBuffer out = ByteBuffer.allocateDirect(Math.max(BYTES_PER_VERTEX, pos)).order(ByteOrder.nativeOrder());
            out.put(buf, 0, pos);
            out.flip();
            return out;
        }
    }

    private DioramaMeshBuilder() {}

    public static BuiltMesh build(WorldDioramaData data) {
        VertexWriter opaque = new VertexWriter(6500);
        VertexWriter translucent = new VertexWriter(1200);

        float[] glowField = computeEmissiveField(data);

        // 1. Sleek LEGO Architecture Collector's Display Tray Base (cradles terrain & water cleanly!).
        emitLegoDisplayTray(opaque, data);

        // 2. Smooth glossy molded bricks (stud-free), bamboo crowns, water tiles, and glass.
        for (int y = 0; y < WorldDioramaData.SIZE_Y; y++) {
            for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
                for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                    byte sh = data.shape(x, y, z);
                    if (sh == WorldDioramaData.SHAPE_AIR) {
                        continue;
                    }
                    int rgb = data.rgb(x, y, z);
                    byte mat = data.material(x, y, z);
                    float glow = glowField[WorldDioramaData.index(x, y, z)];
                    float wx = x - HALF_X;
                    float wy = y;
                    float wz = z - HALF_Z;

                    switch (sh) {
                        case WorldDioramaData.SHAPE_FULL, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.SHAPE_FOLIAGE ->
                            emitFullLegoBrick(opaque, data, x, y, z, wx, wy, wz, rgb, mat, glow);
                        case WorldDioramaData.SHAPE_SLAB_BOTTOM -> {
                            float sun = computeSunVisibility(data, wx + 0.5f, wy + 0.6f, wz + 0.5f, 0f, 1f, 0f);
                            opaque.box(wx, wy, wz, wx + 1f, wy + 0.52f, wz + 1f, rgb, 0.94f, sun, mat, glow, PART_BRICK);
                        }
                        case WorldDioramaData.SHAPE_SLAB_TOP -> {
                            float sun = computeSunVisibility(data, wx + 0.5f, wy + 1.1f, wz + 0.5f, 0f, 1f, 0f);
                            opaque.box(wx, wy + 0.48f, wz, wx + 1f, wy + 1f, wz + 1f, rgb, 0.96f, sun, mat, glow, PART_BRICK);
                        }
                        case WorldDioramaData.SHAPE_CARPET -> {
                            float sun = computeSunVisibility(data, wx + 0.5f, wy + 0.28f, wz + 0.5f, 0f, 1f, 0f);
                            opaque.box(wx + 0.02f, wy, wz + 0.02f, wx + 0.98f, wy + 0.18f, wz + 0.98f, rgb, 0.96f, sun, mat, glow, PART_BRICK);
                        }
                        case WorldDioramaData.SHAPE_POST ->
                            emitPost(opaque, data, x, y, z, wx, wy, wz, rgb, mat, glow);
                        case WorldDioramaData.SHAPE_STALK ->
                            emitBambooStalk(opaque, data, x, y, z, wx, wy, wz, rgb, glow);
                        case WorldDioramaData.SHAPE_PLANT ->
                            emitPlantTuft(opaque, data, wx, wy, wz, rgb, glow);
                        case WorldDioramaData.SHAPE_TORCH ->
                            emitTorchLantern(opaque, wx, wy, wz, rgb);
                        case WorldDioramaData.SHAPE_WATER ->
                            emitWaterBlock(translucent, data, x, y, z, wx, wy, wz, rgb);
                        case WorldDioramaData.SHAPE_GLASS ->
                            emitGlassBlock(translucent, data, x, y, z, wx, wy, wz, rgb);
                        default ->
                            emitFullLegoBrick(opaque, data, x, y, z, wx, wy, wz, rgb, mat, glow);
                    }
                }
            }
        }

        // 3. Cute glossy LEGO Minifigure player standing at saved location and facing saved yaw!
        if (data.showPlayer()) {
            emitLegoMinifigure(opaque, data);
        }

        return new BuiltMesh(
            opaque.toDirectByteBuffer(),
            opaque.vertexCount,
            translucent.toDirectByteBuffer(),
            translucent.vertexCount,
            data.dimensionKind()
        );
    }

    private static void emitLegoDisplayTray(VertexWriter w, WorldDioramaData d) {
        int trayMain = d.dimensionKind() == WorldDioramaData.DIM_NETHER ? 0x35252C : 0x262B34;
        int trayRim = d.dimensionKind() == WorldDioramaData.DIM_NETHER ? 0x46313A : 0x343B46;
        int trayFoot = d.dimensionKind() == WorldDioramaData.DIM_NETHER ? 0x22171C : 0x1A1E25;

        float outer = HALF_X + 0.44f;
        float inner = HALF_X;
        float rimTopY = 0.44f;

        w.box(-outer, -0.58f, -outer, outer, 0.02f, outer, trayMain, 0.98f, 1.0f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(-inner - 0.08f, -1.08f, -inner - 0.08f, inner + 0.08f, -0.58f, inner + 0.08f, trayFoot, 0.90f, 0.85f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);

        w.box(-outer, 0.02f, inner, outer, rimTopY, outer, trayRim, 0.98f, 1.0f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(-outer, 0.02f, -outer, outer, rimTopY, -inner, trayRim, 0.96f, 0.92f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(inner, 0.02f, -inner, outer, rimTopY, inner, trayRim, 0.96f, 0.85f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(-outer, 0.02f, -inner, -inner, rimTopY, inner, trayRim, 0.98f, 1.0f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);

        // Iconic burnished metallic-gold collector's nameplate tile on the front (+Z) tray face (echoes Title Screen!).
        w.box(-1.35f, -0.34f, outer - 0.02f, 1.35f, 0.08f, outer + 0.14f, 0xEBC152, 1.0f, 1.0f, WorldDioramaData.MAT_METAL, 0.08f, PART_BASE_TRIM);
    }

    private static void emitFullLegoBrick(
        VertexWriter w, WorldDioramaData d,
        int x, int y, int z,
        float wx, float wy, float wz,
        int rgb, byte mat, float glow
    ) {
        boolean grassSplit = (mat == WorldDioramaData.MAT_GRASS_EARTH);
        int sideDirtRgb = (d.dimensionKind() == WorldDioramaData.DIM_NETHER) ? NETHER_SIDE_RGB : DIRT_SIDE_RGB;
        float matF = mat;

        if (!d.isSolidOccluder(x, y + 1, z)) {
            float a0 = vertexAo(d, x, y + 1, z, -1, 0, 0, 0, 0, 1);
            float a1 = vertexAo(d, x, y + 1, z, 1, 0, 0, 0, 0, 1);
            float a2 = vertexAo(d, x, y + 1, z, 1, 0, 0, 0, 0, -1);
            float a3 = vertexAo(d, x, y + 1, z, -1, 0, 0, 0, 0, -1);
            float s0 = computeSunVisibility(d, wx + 0.15f, wy + 1.05f, wz + 0.85f, 0f, 1f, 0f);
            float s1 = computeSunVisibility(d, wx + 0.85f, wy + 1.05f, wz + 0.85f, 0f, 1f, 0f);
            float s2 = computeSunVisibility(d, wx + 0.85f, wy + 1.05f, wz + 0.15f, 0f, 1f, 0f);
            float s3 = computeSunVisibility(d, wx + 0.15f, wy + 1.05f, wz + 0.15f, 0f, 1f, 0f);
            w.quad(
                wx, wy + 1f, wz + 1f, a0, s0,
                wx + 1f, wy + 1f, wz + 1f, a1, s1,
                wx + 1f, wy + 1f, wz, a2, s2,
                wx, wy + 1f, wz, a3, s3,
                0f, 1f, 0f, rgb, matF, glow, PART_BRICK
            );
        }
        if (y > 0 && !d.isSolidOccluder(x, y - 1, z)) {
            int botRgb = grassSplit ? sideDirtRgb : rgb;
            w.quad(
                wx, wy, wz, 0.72f, 0.25f,
                wx + 1f, wy, wz, 0.72f, 0.25f,
                wx + 1f, wy, wz + 1f, 0.72f, 0.25f,
                wx, wy, wz + 1f, 0.72f, 0.25f,
                0f, -1f, 0f, botRgb, grassSplit ? WorldDioramaData.MAT_STONE : matF, glow, PART_BRICK
            );
        }
        if (!d.isSolidOccluder(x + 1, y, z)) {
            float a0 = vertexAo(d, x + 1, y, z, 0, -1, 0, 0, 0, 1);
            float a1 = vertexAo(d, x + 1, y, z, 0, -1, 0, 0, 0, -1);
            float a2 = vertexAo(d, x + 1, y, z, 0, 1, 0, 0, 0, -1);
            float a3 = vertexAo(d, x + 1, y, z, 0, 1, 0, 0, 0, 1);
            float s = computeSunVisibility(d, wx + 1.06f, wy + 0.55f, wz + 0.5f, 1f, 0f, 0f);
            emitSideFace(w, wx + 1f, wy, wz + 1f, wx + 1f, wy, wz, wx + 1f, wy + 1f, wz, wx + 1f, wy + 1f, wz + 1f,
                a0, a1, a2, a3, s, 1f, 0f, 0f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
        if (!d.isSolidOccluder(x - 1, y, z)) {
            float a0 = vertexAo(d, x - 1, y, z, 0, -1, 0, 0, 0, -1);
            float a1 = vertexAo(d, x - 1, y, z, 0, -1, 0, 0, 0, 1);
            float a2 = vertexAo(d, x - 1, y, z, 0, 1, 0, 0, 0, 1);
            float a3 = vertexAo(d, x - 1, y, z, 0, 1, 0, 0, 0, -1);
            float s = computeSunVisibility(d, wx - 0.06f, wy + 0.55f, wz + 0.5f, -1f, 0f, 0f);
            emitSideFace(w, wx, wy, wz, wx, wy, wz + 1f, wx, wy + 1f, wz + 1f, wx, wy + 1f, wz,
                a0, a1, a2, a3, s, -1f, 0f, 0f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
        if (!d.isSolidOccluder(x, y, z + 1)) {
            float a0 = vertexAo(d, x, y, z + 1, -1, 0, 0, 0, -1, 0);
            float a1 = vertexAo(d, x, y, z + 1, 1, 0, 0, 0, -1, 0);
            float a2 = vertexAo(d, x, y, z + 1, 1, 0, 0, 0, 1, 0);
            float a3 = vertexAo(d, x, y, z + 1, -1, 0, 0, 0, 1, 0);
            float s = computeSunVisibility(d, wx + 0.5f, wy + 0.55f, wz + 1.06f, 0f, 0f, 1f);
            emitSideFace(w, wx, wy, wz + 1f, wx + 1f, wy, wz + 1f, wx + 1f, wy + 1f, wz + 1f, wx, wy + 1f, wz + 1f,
                a0, a1, a2, a3, s, 0f, 0f, 1f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
        if (!d.isSolidOccluder(x, y, z - 1)) {
            float a0 = vertexAo(d, x, y, z - 1, 1, 0, 0, 0, -1, 0);
            float a1 = vertexAo(d, x, y, z - 1, -1, 0, 0, 0, -1, 0);
            float a2 = vertexAo(d, x, y, z - 1, -1, 0, 0, 0, 1, 0);
            float a3 = vertexAo(d, x, y, z - 1, 1, 0, 0, 0, 1, 0);
            float s = computeSunVisibility(d, wx + 0.5f, wy + 0.55f, wz - 0.06f, 0f, 0f, -1f);
            emitSideFace(w, wx + 1f, wy, wz, wx, wy, wz, wx, wy + 1f, wz, wx + 1f, wy + 1f, wz,
                a0, a1, a2, a3, s, 0f, 0f, -1f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
    }

    private static void emitSideFace(
        VertexWriter w,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float a0, float a1, float a2, float a3,
        float sunVis,
        float nx, float ny, float nz,
        int topRgb, int dirtRgb, boolean grassSplit, float matF, float glow
    ) {
        if (!grassSplit) {
            w.quad(x0, y0, z0, a0, sunVis, x1, y1, z1, a1, sunVis, x2, y2, z2, a2, sunVis, x3, y3, z3, a3, sunVis, nx, ny, nz, topRgb, matF, glow, PART_BRICK);
            return;
        }
        float splitY = y0 + (y2 - y0) * 0.72f;
        float midA0 = a0 * 0.28f + a3 * 0.72f;
        float midA1 = a1 * 0.28f + a2 * 0.72f;
        w.quad(x0, y0, z0, a0, sunVis, x1, y1, z1, a1, sunVis, x1, splitY, z1, midA1, sunVis, x0, splitY, z0, midA0, sunVis, nx, ny, nz, dirtRgb, WorldDioramaData.MAT_STONE, glow, PART_BRICK);
        w.quad(x0, splitY, z0, midA0, sunVis, x1, splitY, z1, midA1, sunVis, x2, y2, z2, a2, sunVis, x3, y3, z3, a3, sunVis, nx, ny, nz, topRgb, matF, glow, PART_BRICK);
    }

    private static void emitPost(
        VertexWriter w, WorldDioramaData d,
        int x, int y, int z,
        float wx, float wy, float wz,
        int rgb, byte mat, float glow
    ) {
        float sun = computeSunVisibility(d, wx + 0.5f, wy + 0.65f, wz + 0.5f, 0f, 1f, 0f);
        w.box(wx + 0.34f, wy, wz + 0.34f, wx + 0.66f, wy + 1.0f, wz + 0.66f, rgb, 0.94f, sun, mat, glow, PART_BRICK);
        if (connectsToPost(d, x + 1, y, z)) {
            w.box(wx + 0.64f, wy + 0.32f, wz + 0.42f, wx + 1.0f, wy + 0.76f, wz + 0.58f, rgb, 0.92f, sun, mat, glow, PART_BRICK);
        }
        if (connectsToPost(d, x - 1, y, z)) {
            w.box(wx, wy + 0.32f, wz + 0.42f, wx + 0.36f, wy + 0.76f, wz + 0.58f, rgb, 0.92f, sun, mat, glow, PART_BRICK);
        }
        if (connectsToPost(d, x, y, z + 1)) {
            w.box(wx + 0.42f, wy + 0.32f, wz + 0.64f, wx + 0.58f, wy + 0.76f, wz + 1.0f, rgb, 0.92f, sun, mat, glow, PART_BRICK);
        }
        if (connectsToPost(d, x, y, z - 1)) {
            w.box(wx + 0.42f, wy + 0.32f, wz, wx + 0.58f, wy + 0.76f, wz + 0.36f, rgb, 0.92f, sun, mat, glow, PART_BRICK);
        }
    }

    private static boolean connectsToPost(WorldDioramaData d, int x, int y, int z) {
        byte s = d.shape(x, y, z);
        return s == WorldDioramaData.SHAPE_POST || s == WorldDioramaData.SHAPE_FULL || s == WorldDioramaData.SHAPE_GLASS;
    }

    private static void emitBambooStalk(
        VertexWriter w, WorldDioramaData d,
        int x, int y, int z,
        float wx, float wy, float wz,
        int rgb, float glow
    ) {
        float sun = computeSunVisibility(d, wx + 0.5f, wy + 0.65f, wz + 0.5f, 0f, 1f, 0f);
        w.box(wx + 0.37f, wy, wz + 0.37f, wx + 0.63f, wy + 1.0f, wz + 0.63f, rgb, 0.96f, sun, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
        w.box(wx + 0.33f, wy + 0.44f, wz + 0.33f, wx + 0.67f, wy + 0.55f, wz + 0.67f, 0x89C957, 0.98f, sun, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
        if (d.shape(x, y + 1, z) != WorldDioramaData.SHAPE_STALK) {
            int leafRgb = 0x56B53A;
            w.box(wx + 0.14f, wy + 0.80f, wz + 0.32f, wx + 0.86f, wy + 1.06f, wz + 0.68f, leafRgb, 0.98f, 1.0f, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
            w.box(wx + 0.32f, wy + 0.86f, wz + 0.14f, wx + 0.68f, wy + 1.14f, wz + 0.86f, 0x71CE4E, 1.0f, 1.0f, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
        }
    }

    private static void emitPlantTuft(VertexWriter w, WorldDioramaData d, float wx, float wy, float wz, int rgb, float glow) {
        float sun = computeSunVisibility(d, wx + 0.5f, wy + 0.5f, wz + 0.5f, 0f, 1f, 0f);
        w.box(wx + 0.40f, wy, wz + 0.40f, wx + 0.60f, wy + 0.36f, wz + 0.60f, 0x4E9E3C, 0.94f, sun, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
        w.box(wx + 0.28f, wy + 0.34f, wz + 0.28f, wx + 0.72f, wy + 0.64f, wz + 0.72f, rgb, 1.0f, sun, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
    }

    private static void emitTorchLantern(VertexWriter w, float wx, float wy, float wz, int glowRgb) {
        w.box(wx + 0.39f, wy, wz + 0.39f, wx + 0.61f, wy + 0.50f, wz + 0.61f, 0x624A34, 0.94f, 1.0f, WorldDioramaData.MAT_WOOD, 0.55f, PART_SMOOTH);
        w.box(wx + 0.32f, wy + 0.48f, wz + 0.32f, wx + 0.68f, wy + 0.86f, wz + 0.68f, glowRgb, 1.0f, 1.0f, WorldDioramaData.MAT_EMISSIVE, 1.0f, PART_SMOOTH);
    }

    private static void emitWaterBlock(
        VertexWriter w, WorldDioramaData d,
        int x, int y, int z,
        float wx, float wy, float wz,
        int rgb
    ) {
        float topY = (d.shape(x, y + 1, z) == WorldDioramaData.SHAPE_WATER) ? wy + 1.0f : wy + 0.86f;
        float a = 0.76f;
        float sun = computeSunVisibility(d, wx + 0.5f, topY + 0.1f, wz + 0.5f, 0f, 1f, 0f);
        if (d.shape(x, y + 1, z) != WorldDioramaData.SHAPE_WATER && !d.isSolidOccluder(x, y + 1, z)) {
            w.quad(wx, topY, wz + 1f, a, sun, wx + 1f, topY, wz + 1f, a, sun, wx + 1f, topY, wz, a, sun, wx, topY, wz, a, sun, 0f, 1f, 0f, rgb, WorldDioramaData.MAT_WATER, 0f, PART_BRICK);
        }
        if (d.shape(x + 1, y, z) != WorldDioramaData.SHAPE_WATER && !d.isSolidOccluder(x + 1, y, z)) {
            w.quad(wx + 1f, wy, wz + 1f, a, sun, wx + 1f, wy, wz, a, sun, wx + 1f, topY, wz, a, sun, wx + 1f, topY, wz + 1f, a, sun, 1f, 0f, 0f, rgb, WorldDioramaData.MAT_WATER, 0f, PART_BRICK);
        }
        if (d.shape(x - 1, y, z) != WorldDioramaData.SHAPE_WATER && !d.isSolidOccluder(x - 1, y, z)) {
            w.quad(wx, wy, wz, a, sun, wx, wy, wz + 1f, a, sun, wx, topY, wz + 1f, a, sun, wx, topY, wz, a, sun, -1f, 0f, 0f, rgb, WorldDioramaData.MAT_WATER, 0f, PART_BRICK);
        }
        if (d.shape(x, y, z + 1) != WorldDioramaData.SHAPE_WATER && !d.isSolidOccluder(x, y, z + 1)) {
            w.quad(wx, wy, wz + 1f, a, sun, wx + 1f, wy, wz + 1f, a, sun, wx + 1f, topY, wz + 1f, a, sun, wx, topY, wz + 1f, a, sun, 0f, 0f, 1f, rgb, WorldDioramaData.MAT_WATER, 0f, PART_BRICK);
        }
        if (d.shape(x, y, z - 1) != WorldDioramaData.SHAPE_WATER && !d.isSolidOccluder(x, y, z - 1)) {
            w.quad(wx + 1f, wy, wz, a, sun, wx, wy, wz, a, sun, wx, topY, wz, a, sun, wx + 1f, topY, wz, a, sun, 0f, 0f, -1f, rgb, WorldDioramaData.MAT_WATER, 0f, PART_BRICK);
        }
    }

    private static void emitGlassBlock(
        VertexWriter w, WorldDioramaData d,
        int x, int y, int z,
        float wx, float wy, float wz,
        int rgb
    ) {
        float a = 0.48f;
        float sun = computeSunVisibility(d, wx + 0.5f, wy + 1.05f, wz + 0.5f, 0f, 1f, 0f);
        if (d.shape(x, y + 1, z) != WorldDioramaData.SHAPE_GLASS && !d.isSolidOccluder(x, y + 1, z)) {
            w.quad(wx, wy + 1f, wz + 1f, a, sun, wx + 1f, wy + 1f, wz + 1f, a, sun, wx + 1f, wy + 1f, wz, a, sun, wx, wy + 1f, wz, a, sun, 0f, 1f, 0f, rgb, WorldDioramaData.MAT_GLASS, 0f, PART_BRICK);
        }
        if (d.shape(x + 1, y, z) != WorldDioramaData.SHAPE_GLASS && !d.isSolidOccluder(x + 1, y, z)) {
            w.quad(wx + 1f, wy, wz + 1f, a, sun, wx + 1f, wy, wz, a, sun, wx + 1f, wy + 1f, wz, a, sun, wx + 1f, wy + 1f, wz + 1f, a, sun, 1f, 0f, 0f, rgb, WorldDioramaData.MAT_GLASS, 0f, PART_BRICK);
        }
        if (d.shape(x - 1, y, z) != WorldDioramaData.SHAPE_GLASS && !d.isSolidOccluder(x - 1, y, z)) {
            w.quad(wx, wy, wz, a, sun, wx, wy, wz + 1f, a, sun, wx, wy + 1f, wz + 1f, a, sun, wx, wy + 1f, wz, a, sun, -1f, 0f, 0f, rgb, WorldDioramaData.MAT_GLASS, 0f, PART_BRICK);
        }
        if (d.shape(x, y, z + 1) != WorldDioramaData.SHAPE_GLASS && !d.isSolidOccluder(x, y, z + 1)) {
            w.quad(wx, wy, wz + 1f, a, sun, wx + 1f, wy, wz + 1f, a, sun, wx + 1f, wy + 1f, wz + 1f, a, sun, wx, wy + 1f, wz + 1f, a, sun, 0f, 0f, 1f, rgb, WorldDioramaData.MAT_GLASS, 0f, PART_BRICK);
        }
        if (d.shape(x, y, z - 1) != WorldDioramaData.SHAPE_GLASS && !d.isSolidOccluder(x, y, z - 1)) {
            w.quad(wx + 1f, wy, wz, a, sun, wx, wy, wz, a, sun, wx, wy + 1f, wz, a, sun, wx + 1f, wy + 1f, wz, a, sun, 0f, 0f, -1f, rgb, WorldDioramaData.MAT_GLASS, 0f, PART_BRICK);
        }
    }

    private static void emitLegoMinifigure(VertexWriter w, WorldDioramaData d) {
        float px = d.playerLocalX() - HALF_X;
        float pz = d.playerLocalZ() - HALF_Z;
        float py = d.playerLocalY();

        int gx = Math.max(0, Math.min(WorldDioramaData.SIZE_X - 1, (int) Math.floor(d.playerLocalX())));
        int gz = Math.max(0, Math.min(WorldDioramaData.SIZE_Z - 1, (int) Math.floor(d.playerLocalZ())));
        int gy = Math.max(0, Math.min(WorldDioramaData.SIZE_Y - 1, (int) Math.floor(py)));
        while (gy < WorldDioramaData.SIZE_Y - 2 && d.isOpaqueFull(gx, gy, gz)) {
            gy++;
            py = Math.max(py, (float) gy);
        }
        if (d.shape(gx, gy, gz) == WorldDioramaData.SHAPE_SLAB_BOTTOM) {
            py = Math.max(py, gy + 0.52f);
        } else if (d.shape(gx, gy, gz) == WorldDioramaData.SHAPE_CARPET) {
            py = Math.max(py, gy + 0.18f);
        }

        double rad = Math.toRadians(-d.playerYawDeg());
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float mat = WorldDioramaData.MAT_PLAYER;
        float sun = Math.max(0.75f, computeSunVisibility(d, px, py + 1.5f, pz, 0f, 1f, 0f));

        int legsRgb = 0x3A4798;
        int torsoRgb = 0x24A8C4;
        int sleeveRgb = 0x2EC0DE;
        int skinRgb = 0xF5C99B;
        int hairRgb = 0x4E3426;

        w.rotatedBox(px, py, pz, cos, sin, -0.25f, 0.00f, -0.14f, -0.02f, 0.70f, 0.14f, legsRgb, 0.95f, sun, mat, 0.08f);
        w.rotatedBox(px, py, pz, cos, sin, 0.02f, 0.00f, -0.14f, 0.25f, 0.70f, 0.14f, legsRgb, 0.95f, sun, mat, 0.08f);
        w.rotatedBox(px, py, pz, cos, sin, -0.28f, 0.70f, -0.16f, 0.28f, 1.42f, 0.16f, torsoRgb, 1.0f, sun, mat, 0.10f);
        w.rotatedBox(px, py, pz, cos, sin, -0.48f, 0.74f, -0.13f, -0.28f, 1.40f, 0.13f, sleeveRgb, 0.98f, sun, mat, 0.10f);
        w.rotatedBox(px, py, pz, cos, sin, 0.28f, 0.74f, -0.13f, 0.48f, 1.40f, 0.13f, sleeveRgb, 0.98f, sun, mat, 0.10f);
        w.rotatedBox(px, py, pz, cos, sin, -0.28f, 1.42f, -0.28f, 0.28f, 1.98f, 0.28f, skinRgb, 1.0f, sun, mat, 0.12f);
        w.rotatedBox(px, py, pz, cos, sin, -0.30f, 1.82f, -0.30f, 0.30f, 2.02f, 0.30f, hairRgb, 0.98f, sun, mat, 0.08f);
        w.rotatedBox(px, py, pz, cos, sin, -0.30f, 1.54f, -0.30f, 0.30f, 1.84f, -0.05f, hairRgb, 0.96f, sun, mat, 0.06f);
    }

    private static float computeSunVisibility(
        WorldDioramaData d,
        float worldX, float worldY, float worldZ,
        float nx, float ny, float nz
    ) {
        float ndl = nx * SUN_X + ny * SUN_Y + nz * SUN_Z;
        if (ndl <= -0.05f) {
            return 0.25f;
        }
        float gx = worldX + HALF_X + nx * 0.08f;
        float gy = worldY + ny * 0.08f;
        float gz = worldZ + HALF_Z + nz * 0.08f;
        float vis = 1.0f;
        for (int step = 1; step <= 14; step++) {
            float t = step * 0.42f;
            int vx = (int) Math.floor(gx + SUN_X * t);
            int vy = (int) Math.floor(gy + SUN_Y * t);
            int vz = (int) Math.floor(gz + SUN_Z * t);
            if (vy >= WorldDioramaData.SIZE_Y || vx < 0 || vx >= WorldDioramaData.SIZE_X || vz < 0 || vz >= WorldDioramaData.SIZE_Z) {
                break;
            }
            if (vy < 0) {
                continue;
            }
            byte sh = d.shape(vx, vy, vz);
            if (sh == WorldDioramaData.SHAPE_FULL || sh == WorldDioramaData.SHAPE_SLAB_BOTTOM || sh == WorldDioramaData.SHAPE_SLAB_TOP) {
                return 0.18f;
            }
            if (sh == WorldDioramaData.SHAPE_FOLIAGE) {
                vis *= 0.48f;
                if (vis <= 0.24f) {
                    return 0.22f;
                }
            } else if (sh == WorldDioramaData.SHAPE_STALK || sh == WorldDioramaData.SHAPE_POST) {
                vis *= 0.72f;
            }
        }
        return Math.max(0.20f, vis);
    }

    private static float vertexAo(
        WorldDioramaData d,
        int ox, int oy, int oz,
        int sx1, int sy1, int sz1,
        int sx2, int sy2, int sz2
    ) {
        boolean s1 = d.isOpaqueFull(ox + sx1, oy + sy1, oz + sz1);
        boolean s2 = d.isOpaqueFull(ox + sx2, oy + sy2, oz + sz2);
        boolean c = d.isOpaqueFull(ox + sx1 + sx2, oy + sy1 + sy2, oz + sz1 + sz2);
        int occ = (s1 && s2) ? 3 : ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0));
        return switch (occ) {
            case 0 -> 1.00f;
            case 1 -> 0.82f;
            case 2 -> 0.65f;
            default -> 0.48f;
        };
    }

    private static float[] computeEmissiveField(WorldDioramaData d) {
        float[] field = new float[WorldDioramaData.VOLUME];
        for (int y = 0; y < WorldDioramaData.SIZE_Y; y++) {
            for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
                for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                    if (!d.isEmissive(x, y, z)) {
                        continue;
                    }
                    int r = 3;
                    for (int dy = -r; dy <= r; dy++) {
                        int ny = y + dy;
                        if (ny < 0 || ny >= WorldDioramaData.SIZE_Y) continue;
                        for (int dz = -r; dz <= r; dz++) {
                            int nz = z + dz;
                            if (nz < 0 || nz >= WorldDioramaData.SIZE_Z) continue;
                            for (int dx = -r; dx <= r; dx++) {
                                int nx = x + dx;
                                if (nx < 0 || nx >= WorldDioramaData.SIZE_X) continue;
                                float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                                if (dist < 3.4f) {
                                    float t = 1.0f - (dist / 3.4f);
                                    float contrib = t * t * 0.92f;
                                    int idx = WorldDioramaData.index(nx, ny, nz);
                                    if (contrib > field[idx]) {
                                        field[idx] = contrib;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return field;
    }
}

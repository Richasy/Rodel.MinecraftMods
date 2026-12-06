package io.github.richasy.rodel.ui.mc.hud.vitals;

import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaMeshBuilder;
import io.github.richasy.rodel.ui.screens.hud.HudVitalSprite;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Sculpts high-precision smooth 3D micro-relief miniature charms for every {@link HudVitalSprite},
 * sharing {@link io.github.richasy.rodel.ui.mc.render.diorama.DioramaPipelines}'s 44-byte vertex
 * format with analytical smooth per-vertex normals, rounded beveled domes, recessed sockets, and
 * physically motivated glossy ABS / brushed metal / translucent crystal materials.
 */
public final class HudVitalsVoxelSculptor {
    private static final int BYTES_PER_VERTEX = DioramaMeshBuilder.BYTES_PER_VERTEX;

    // Material classes matching rodel_diorama3d.fsh:
    private static final float MAT_ABS = 0f;
    private static final float MAT_WATER = 4f;
    private static final float MAT_EMISSIVE = 5f;
    private static final float MAT_METAL = 6f;
    private static final float MAT_PLINTH = 7f;
    // brickPart = 1.0 disables blocky LEGO brick grid seams so analytical smooth normals shine cleanly.
    private static final float PART_SMOOTH = 1f;

    public record BuiltVitalMesh(
        ByteBuffer opaqueData,
        int opaqueVertexCount,
        ByteBuffer translucentData,
        int translucentVertexCount
    ) {}

    private record Contour2D(float[] x, float[] y, float cx, float cy) {
        int count() {
            return x.length;
        }
    }

    private static final class VertexWriter {
        private byte[] buf;
        private int pos;
        private int vertexCount;

        private VertexWriter(int initialVertices) {
            this.buf = new byte[Math.max(512, initialVertices) * BYTES_PER_VERTEX];
        }

        private void ensureCapacity(int additional) {
            int needed = pos + additional * BYTES_PER_VERTEX;
            if (needed <= buf.length) {
                return;
            }
            int next = buf.length;
            while (next < needed) {
                next <<= 1;
            }
            byte[] grown = new byte[next];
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
            float localGlow
        ) {
            ensureCapacity(1);
            float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nLen > 1e-5f) {
                nx /= nLen;
                ny /= nLen;
                nz /= nLen;
            } else {
                nx = 0f;
                ny = 0f;
                nz = 1f;
            }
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
            putFloat(PART_SMOOTH);
            vertexCount++;
        }

        private void quad(
            float x0, float y0, float z0, float nx0, float ny0, float nz0, int c0, float a0, float s0,
            float x1, float y1, float z1, float nx1, float ny1, float nz1, int c1, float a1, float s1,
            float x2, float y2, float z2, float nx2, float ny2, float nz2, int c2, float a2, float s2,
            float x3, float y3, float z3, float nx3, float ny3, float nz3, int c3, float a3, float s3,
            float matClass, float glow
        ) {
            ensureCapacity(6);
            vertex(x0, y0, z0, nx0, ny0, nz0, c0, a0, matClass, s0, glow);
            vertex(x1, y1, z1, nx1, ny1, nz1, c1, a1, matClass, s1, glow);
            vertex(x2, y2, z2, nx2, ny2, nz2, c2, a2, matClass, s2, glow);
            vertex(x0, y0, z0, nx0, ny0, nz0, c0, a0, matClass, s0, glow);
            vertex(x2, y2, z2, nx2, ny2, nz2, c2, a2, matClass, s2, glow);
            vertex(x3, y3, z3, nx3, ny3, nz3, c3, a3, matClass, s3, glow);
        }

        private ByteBuffer toDirectBuffer() {
            ByteBuffer direct = ByteBuffer.allocateDirect(Math.max(4, pos)).order(ByteOrder.nativeOrder());
            if (pos > 0) {
                direct.put(buf, 0, pos);
            }
            direct.flip();
            return direct;
        }
    }

    private HudVitalsVoxelSculptor() {}

    public static BuiltVitalMesh build(HudVitalSprite sprite, ThemeMode themeMode) {
        HudPalette hud = RodelThemes.of(themeMode != null ? themeMode : ThemeMode.DARK).hud();
        boolean light = themeMode == ThemeMode.LIGHT;
        boolean hc = themeMode == ThemeMode.HIGH_CONTRAST;

        VertexWriter opaque = new VertexWriter(2400);
        VertexWriter trans = new VertexWriter(1200);

        int socketRim = hc ? 0xFFFFFF : (light ? 0x7D8C9E : 0x354354);
        int socketBowl = hc ? 0x101010 : (light ? 0x4A586A : 0x111822);

        switch (sprite) {
            case HEART_EMPTY -> sculptHeartSocket(opaque, socketRim, socketBowl, false);
            case HEART_BLINKING_EMPTY -> sculptHeartSocket(opaque, 0xF5EFE2, socketBowl, true);
            case HEART_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalHeart()), MAT_ABS, false, false, false, false, false, false, socketRim, socketBowl);
            case HEART_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalHeart()), MAT_ABS, true, false, false, false, false, false, socketRim, socketBowl);
            case HEART_FULL_FLASH -> sculptHeart(opaque, trans, brighten(rgb24(hud.vitalHeart()), 1.32f), MAT_EMISSIVE, false, false, true, false, false, false, socketRim, socketBowl);
            case HEART_HALF_FLASH -> sculptHeart(opaque, trans, brighten(rgb24(hud.vitalHeart()), 1.32f), MAT_EMISSIVE, true, false, true, false, false, false, socketRim, socketBowl);
            case HEART_HARDCORE_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalHeart()), MAT_ABS, false, true, false, false, false, false, socketRim, socketBowl);
            case HEART_HARDCORE_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalHeart()), MAT_ABS, true, true, false, false, false, false, socketRim, socketBowl);
            case HEART_ABSORPTION_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalAbsorption()), MAT_METAL, false, false, false, false, false, false, socketRim, socketBowl);
            case HEART_ABSORPTION_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalAbsorption()), MAT_METAL, true, false, false, false, false, false, socketRim, socketBowl);
            case HEART_POISON_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalPoison()), MAT_ABS, false, false, false, false, false, false, socketRim, socketBowl);
            case HEART_POISON_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalPoison()), MAT_ABS, true, false, false, false, false, false, socketRim, socketBowl);
            case HEART_WITHER_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalWither()), MAT_PLINTH, false, false, false, true, false, false, socketRim, socketBowl);
            case HEART_WITHER_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalWither()), MAT_PLINTH, true, false, false, true, false, false, socketRim, socketBowl);
            case HEART_FROZEN_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalFrozen()), MAT_ABS, false, false, false, false, true, false, socketRim, socketBowl);
            case HEART_FROZEN_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalFrozen()), MAT_ABS, true, false, false, false, true, false, socketRim, socketBowl);
            case HEART_MOUNT_FULL -> sculptHeart(opaque, trans, rgb24(hud.vitalMount()), MAT_ABS, false, false, false, false, false, true, socketRim, socketBowl);
            case HEART_MOUNT_HALF -> sculptHeart(opaque, trans, rgb24(hud.vitalMount()), MAT_ABS, true, false, false, false, false, true, socketRim, socketBowl);

            case ARMOR_EMPTY -> sculptArmorSocket(opaque, socketRim, socketBowl);
            case ARMOR_FULL -> sculptArmor(opaque, rgb24(hud.vitalArmor()), false, socketRim, socketBowl);
            case ARMOR_HALF -> sculptArmor(opaque, rgb24(hud.vitalArmor()), true, socketRim, socketBowl);

            case FOOD_EMPTY -> sculptFoodEmpty(opaque, socketRim, socketBowl);
            case FOOD_FULL -> sculptFood(opaque, rgb24(hud.vitalFood()), false, socketRim, socketBowl);
            case FOOD_HALF -> sculptFood(opaque, rgb24(hud.vitalFood()), true, socketRim, socketBowl);
            case FOOD_HUNGER_FULL -> sculptFood(opaque, rgb24(hud.vitalHunger()), false, socketRim, socketBowl);
            case FOOD_HUNGER_HALF -> sculptFood(opaque, rgb24(hud.vitalHunger()), true, socketRim, socketBowl);

            case AIR_FULL -> sculptAirBubble(opaque, trans, rgb24(hud.vitalAir()));
            case AIR_POPPING -> sculptAirPopping(opaque, trans, rgb24(hud.vitalAir()));

            case TELEMETRY_COMPASS -> sculptCompassEmblem(opaque, light, hc);
            case TELEMETRY_SUN -> sculptSunEmblem(opaque, light, hc);
            case TELEMETRY_RAIN -> sculptRainEmblem(opaque, trans, rgb24(hud.vitalAir()), light, hc);
            case TELEMETRY_STORM -> sculptStormEmblem(opaque, rgb24(hud.vitalAbsorption()), light, hc);
        }

        return new BuiltVitalMesh(
            opaque.toDirectBuffer(),
            opaque.vertexCount,
            trans.toDirectBuffer(),
            trans.vertexCount
        );
    }

    private static Contour2D makeHeartContour(int n) {
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            double t = -2.0 * Math.PI * i / n;
            double s = Math.sin(t);
            double hx = 16.0 * s * s * s;
            double hy = 13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t);
            xs[i] = (float) (hx * 0.258);
            ys[i] = (float) ((hy + 1.8) * 0.268);
        }
        return new Contour2D(xs, ys, 0f, -0.35f);
    }

    private static Contour2D makeHalfHeartContour(boolean leftSide) {
        int halfArc = 32;
        int seamPts = 6;
        int total = halfArc + seamPts;
        float[] xs = new float[total];
        float[] ys = new float[total];
        if (leftSide) {
            for (int i = 0; i < halfArc; i++) {
                double t = -Math.PI * i / (halfArc - 1);
                double s = Math.sin(t);
                double hx = 16.0 * s * s * s;
                double hy = 13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t);
                xs[i] = Math.min(0f, (float) (hx * 0.258));
                ys[i] = (float) ((hy + 1.8) * 0.268);
            }
            float yBot = ys[halfArc - 1];
            float yTop = ys[0];
            for (int j = 0; j < seamPts; j++) {
                float f = (j + 1f) / (seamPts + 1f);
                xs[halfArc + j] = 0f;
                ys[halfArc + j] = yBot + (yTop - yBot) * f;
            }
            return new Contour2D(xs, ys, -1.65f, -0.15f);
        } else {
            for (int i = 0; i < halfArc; i++) {
                double t = -Math.PI - Math.PI * i / (halfArc - 1);
                double s = Math.sin(t);
                double hx = 16.0 * s * s * s;
                double hy = 13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t);
                xs[i] = Math.max(0f, (float) (hx * 0.258));
                ys[i] = (float) ((hy + 1.8) * 0.268);
            }
            float yTop = ys[halfArc - 1];
            float yBot = ys[0];
            for (int j = 0; j < seamPts; j++) {
                float f = (j + 1f) / (seamPts + 1f);
                xs[halfArc + j] = 0f;
                ys[halfArc + j] = yTop + (yBot - yTop) * f;
            }
            return new Contour2D(xs, ys, 1.65f, -0.15f);
        }
    }

    private static final float[][] ARMOR_RIGHT_CTRL = {
        {0.00f,  2.15f},
        {0.75f,  2.42f},
        {1.32f,  3.15f},
        {1.75f,  3.92f},
        {2.95f,  3.95f},
        {3.82f,  3.45f},
        {4.02f,  2.45f},
        {3.70f,  1.20f},
        {3.12f,  0.42f},
        {3.18f, -1.25f},
        {2.80f, -2.52f},
        {1.65f, -3.45f},
        {0.00f, -4.05f}
    };

    private static Contour2D makeArmorContour() {
        float[][] smoothRight = subdividePolyline(ARMOR_RIGHT_CTRL, 2);
        int m = smoothRight.length;
        int total = (m - 1) * 2;
        float[] xs = new float[total];
        float[] ys = new float[total];
        int idx = 0;
        for (int i = 0; i < m - 1; i++) {
            xs[idx] = -smoothRight[i][0];
            ys[idx] = smoothRight[i][1];
            idx++;
        }
        for (int i = m - 1; i >= 1; i--) {
            xs[idx] = smoothRight[i][0];
            ys[idx] = smoothRight[i][1];
            idx++;
        }
        return new Contour2D(xs, ys, 0f, -0.25f);
    }

    private static Contour2D makeHalfArmorContour(boolean leftSide) {
        float[][] smoothRight = subdividePolyline(ARMOR_RIGHT_CTRL, 2);
        int m = smoothRight.length;
        int seamPts = 6;
        int total = m + seamPts;
        float[] xs = new float[total];
        float[] ys = new float[total];
        float yTop = smoothRight[0][1];
        float yBot = smoothRight[m - 1][1];
        if (leftSide) {
            for (int i = 0; i < m; i++) {
                xs[i] = -smoothRight[i][0];
                ys[i] = smoothRight[i][1];
            }
            for (int j = 0; j < seamPts; j++) {
                float f = (j + 1f) / (seamPts + 1f);
                xs[m + j] = 0f;
                ys[m + j] = yBot + (yTop - yBot) * f;
            }
            return new Contour2D(xs, ys, -1.65f, -0.15f);
        } else {
            for (int i = 0; i < m; i++) {
                xs[i] = smoothRight[m - 1 - i][0];
                ys[i] = smoothRight[m - 1 - i][1];
            }
            for (int j = 0; j < seamPts; j++) {
                float f = (j + 1f) / (seamPts + 1f);
                xs[m + j] = 0f;
                ys[m + j] = yTop + (yBot - yTop) * f;
            }
            return new Contour2D(xs, ys, 1.65f, -0.15f);
        }
    }

    private static Contour2D makeDrumstickMeatContour(int n) {
        float[] xs = new float[n];
        float[] ys = new float[n];
        double angle = Math.toRadians(-42.0);
        double ca = Math.cos(angle);
        double sa = Math.sin(angle);
        for (int i = 0; i < n; i++) {
            double t = 2.0 * Math.PI * i / n;
            double u = Math.cos(t);
            double v = Math.sin(t);
            double rx = 3.15;
            double ry = 2.48 * (1.0 - 0.24 * u);
            double lx = u * rx;
            double ly = v * ry;
            xs[i] = (float) (lx * ca - ly * sa - 0.72);
            ys[i] = (float) (lx * sa + ly * ca + 0.85);
        }
        return new Contour2D(xs, ys, -0.82f, 0.92f);
    }

    /** Splits the smooth drumstick haunch cleanly down its perpendicular mid-axis (lower-right meat vs upper-left bite socket). */
    private static Contour2D makeHalfDrumstickMeatContour(boolean lowerRightFilled) {
        int arcPts = 26;
        int seamPts = 6;
        int total = arcPts + seamPts;
        float[] xs = new float[total];
        float[] ys = new float[total];
        double angle = Math.toRadians(-42.0);
        double ca = Math.cos(angle);
        double sa = Math.sin(angle);
        double tStart = lowerRightFilled ? -Math.PI * 0.5 : Math.PI * 0.5;
        double tEnd = lowerRightFilled ? Math.PI * 0.5 : Math.PI * 1.5;
        for (int i = 0; i < arcPts; i++) {
            double t = tStart + (tEnd - tStart) * i / (arcPts - 1);
            double u = Math.cos(t);
            double v = Math.sin(t);
            double rx = 3.15;
            double ry = 2.48 * (1.0 - 0.24 * u);
            double lx = u * rx;
            double ly = v * ry;
            xs[i] = (float) (lx * ca - ly * sa - 0.72);
            ys[i] = (float) (lx * sa + ly * ca + 0.85);
        }
        float endX = xs[arcPts - 1], endY = ys[arcPts - 1];
        float startX = xs[0], startY = ys[0];
        for (int j = 0; j < seamPts; j++) {
            float f = (j + 1f) / (seamPts + 1f);
            xs[arcPts + j] = endX + (startX - endX) * f;
            ys[arcPts + j] = endY + (startY - endY) * f;
        }
        double localCx = lowerRightFilled ? 1.20 : -1.35;
        float cx = (float) (localCx * ca - 0.72);
        float cy = (float) (localCx * sa + 0.85);
        return new Contour2D(xs, ys, cx, cy);
    }

    private static Contour2D makeCircleContour(float cx, float cy, float rx, float ry, int n) {
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            double a = 2.0 * Math.PI * i / n;
            xs[i] = cx + (float) (Math.cos(a) * rx);
            ys[i] = cy + (float) (Math.sin(a) * ry);
        }
        return new Contour2D(xs, ys, cx, cy);
    }

    private static float[][] subdividePolyline(float[][] pts, int iterations) {
        float[][] cur = pts;
        for (int iter = 0; iter < iterations; iter++) {
            int n = cur.length;
            float[][] next = new float[2 * n - 2][2];
            next[0] = cur[0];
            int idx = 1;
            for (int i = 0; i < n - 1; i++) {
                float x0 = cur[i][0], y0 = cur[i][1];
                float x1 = cur[i + 1][0], y1 = cur[i + 1][1];
                if (i > 0) {
                    next[idx++] = new float[] {0.75f * x0 + 0.25f * x1, 0.75f * y0 + 0.25f * y1};
                }
                if (i < n - 2) {
                    next[idx++] = new float[] {0.25f * x0 + 0.75f * x1, 0.25f * y0 + 0.75f * y1};
                }
            }
            next[idx] = cur[n - 1];
            float[][] trimmed = new float[idx + 1][2];
            System.arraycopy(next, 0, trimmed, 0, idx + 1);
            cur = trimmed;
        }
        return cur;
    }

    private static void emitPillowedRelief(
        VertexWriter writer,
        Contour2D c,
        float zBack,
        float zWallTop,
        float zCrown,
        int sideRgb,
        int rimRgb,
        int faceRgb,
        int crownRgb,
        float matClass,
        float alphaOrAo,
        float glow,
        boolean translucent
    ) {
        int n = c.count();
        float[] nx2 = new float[n];
        float[] ny2 = new float[n];
        computeOutwardNormals2D(c, nx2, ny2);

        float[] scales = {1.00f, 1.00f, 0.96f, 0.86f, 0.66f, 0.36f};
        float wallMid = zBack + (zWallTop - zBack) * 0.92f;
        float domeH = zCrown - zWallTop;
        float[] zs = {
            zBack,
            wallMid,
            zWallTop + domeH * 0.22f,
            zWallTop + domeH * 0.56f,
            zWallTop + domeH * 0.84f,
            zWallTop + domeH * 0.96f
        };
        float[] nZWeight = {0.00f, 0.12f, 0.52f, 0.80f, 0.93f, 0.985f};
        int[] colors = {
            darken(sideRgb, 0.86f),
            sideRgb,
            rimRgb,
            faceRgb,
            lerpRgb(faceRgb, crownRgb, 0.55f),
            crownRgb
        };
        float[] aos = translucent
            ? new float[] {alphaOrAo, alphaOrAo, alphaOrAo, alphaOrAo * 0.94f, alphaOrAo * 0.86f, alphaOrAo * 0.82f}
            : new float[] {0.74f, 0.90f, 0.96f, 1.00f, 1.00f, 1.00f};

        for (int r = 0; r < scales.length - 1; r++) {
            float s0 = scales[r];
            float s1 = scales[r + 1];
            float z0 = zs[r];
            float z1 = zs[r + 1];
            float nz0 = nZWeight[r];
            float nz1 = nZWeight[r + 1];
            float nr0 = (float) Math.sqrt(Math.max(0f, 1f - nz0 * nz0));
            float nr1 = (float) Math.sqrt(Math.max(0f, 1f - nz1 * nz1));
            int col0 = colors[r];
            int col1 = colors[r + 1];
            float ao0 = aos[r];
            float ao1 = aos[r + 1];

            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float ax0 = c.cx + (c.x[i] - c.cx) * s0;
                float ay0 = c.cy + (c.y[i] - c.cy) * s0;
                float ax1 = c.cx + (c.x[j] - c.cx) * s0;
                float ay1 = c.cy + (c.y[j] - c.cy) * s0;

                float bx0 = c.cx + (c.x[i] - c.cx) * s1;
                float by0 = c.cy + (c.y[i] - c.cy) * s1;
                float bx1 = c.cx + (c.x[j] - c.cx) * s1;
                float by1 = c.cy + (c.y[j] - c.cy) * s1;

                int vc0 = shadeHighlightTint(col0, ax0, ay0, crownRgb, r >= 2);
                int vc1 = shadeHighlightTint(col0, ax1, ay1, crownRgb, r >= 2);
                int vc2 = shadeHighlightTint(col1, bx1, by1, crownRgb, r >= 1);
                int vc3 = shadeHighlightTint(col1, bx0, by0, crownRgb, r >= 1);

                writer.quad(
                    ax0, ay0, z0, nx2[i] * nr0, ny2[i] * nr0, nz0, vc0, ao0, 1.0f,
                    ax1, ay1, z0, nx2[j] * nr0, ny2[j] * nr0, nz0, vc1, ao0, 1.0f,
                    bx1, by1, z1, nx2[j] * nr1, ny2[j] * nr1, nz1, vc2, ao1, 1.0f,
                    bx0, by0, z1, nx2[i] * nr1, ny2[i] * nr1, nz1, vc3, ao1, 1.0f,
                    matClass,
                    glow
                );
            }
        }

        int last = scales.length - 1;
        float sLast = scales[last];
        float zLast = zs[last];
        float nzLast = nZWeight[last];
        float nrLast = (float) Math.sqrt(Math.max(0f, 1f - nzLast * nzLast));
        float aoLast = aos[last];
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ax0 = c.cx + (c.x[i] - c.cx) * sLast;
            float ay0 = c.cy + (c.y[i] - c.cy) * sLast;
            float ax1 = c.cx + (c.x[j] - c.cx) * sLast;
            float ay1 = c.cy + (c.y[j] - c.cy) * sLast;
            writer.quad(
                ax0, ay0, zLast, nx2[i] * nrLast, ny2[i] * nrLast, nzLast, crownRgb, aoLast, 1.0f,
                ax1, ay1, zLast, nx2[j] * nrLast, ny2[j] * nrLast, nzLast, crownRgb, aoLast, 1.0f,
                c.cx, c.cy, zCrown, 0f, 0f, 1f, crownRgb, aoLast, 1.0f,
                c.cx, c.cy, zCrown, 0f, 0f, 1f, crownRgb, aoLast, 1.0f,
                matClass,
                glow
            );
        }
    }

    private static void emitRecessedSocket(
        VertexWriter writer,
        Contour2D c,
        int rimRgb,
        int bowlRgb,
        boolean brightRim
    ) {
        int n = c.count();
        float[] nx2 = new float[n];
        float[] ny2 = new float[n];
        computeOutwardNormals2D(c, nx2, ny2);

        float[] scales = {1.00f, 1.00f, 0.88f, 0.74f, 0.45f};
        float[] zs = {-1.15f, 0.42f, 0.54f, -0.22f, -0.34f};
        float[] nRad = {1.00f, 0.55f, 0.00f, -0.55f, -0.05f};
        float[] nZ = {0.00f, 0.84f, 1.00f, 0.84f, 0.998f};
        int[] cols = {
            darken(rimRgb, 0.58f),
            darken(rimRgb, 0.86f),
            rimRgb,
            bowlRgb,
            darken(bowlRgb, 0.85f)
        };
        float[] aos = {0.72f, 0.92f, 1.00f, 0.74f, 0.68f};
        float mat = brightRim ? MAT_EMISSIVE : MAT_PLINTH;
        float glow = brightRim ? 0.24f : 0f;

        for (int r = 0; r < scales.length - 1; r++) {
            float s0 = scales[r], s1 = scales[r + 1];
            float z0 = zs[r], z1 = zs[r + 1];
            float nr0 = nRad[r], nr1 = nRad[r + 1];
            float nz0 = nZ[r], nz1 = nZ[r + 1];
            float ringMat = r <= 1 ? mat : MAT_PLINTH;
            float ringGlow = r <= 1 ? glow : 0f;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float ax0 = c.cx + (c.x[i] - c.cx) * s0;
                float ay0 = c.cy + (c.y[i] - c.cy) * s0;
                float ax1 = c.cx + (c.x[j] - c.cx) * s0;
                float ay1 = c.cy + (c.y[j] - c.cy) * s0;
                float bx0 = c.cx + (c.x[i] - c.cx) * s1;
                float by0 = c.cy + (c.y[i] - c.cy) * s1;
                float bx1 = c.cx + (c.x[j] - c.cx) * s1;
                float by1 = c.cy + (c.y[j] - c.cy) * s1;
                writer.quad(
                    ax0, ay0, z0, nx2[i] * nr0, ny2[i] * nr0, nz0, cols[r], aos[r], 0.95f,
                    ax1, ay1, z0, nx2[j] * nr0, ny2[j] * nr0, nz0, cols[r], aos[r], 0.95f,
                    bx1, by1, z1, nx2[j] * nr1, ny2[j] * nr1, nz1, cols[r + 1], aos[r + 1], 0.85f,
                    bx0, by0, z1, nx2[i] * nr1, ny2[i] * nr1, nz1, cols[r + 1], aos[r + 1], 0.85f,
                    ringMat,
                    ringGlow
                );
            }
        }
        int last = scales.length - 1;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ax0 = c.cx + (c.x[i] - c.cx) * scales[last];
            float ay0 = c.cy + (c.y[i] - c.cy) * scales[last];
            float ax1 = c.cx + (c.x[j] - c.cx) * scales[last];
            float ay1 = c.cy + (c.y[j] - c.cy) * scales[last];
            writer.quad(
                ax0, ay0, zs[last], 0f, 0f, 1f, cols[last], 0.68f, 0.78f,
                ax1, ay1, zs[last], 0f, 0f, 1f, cols[last], 0.68f, 0.78f,
                c.cx, c.cy, zs[last], 0f, 0f, 1f, cols[last], 0.65f, 0.75f,
                c.cx, c.cy, zs[last], 0f, 0f, 1f, cols[last], 0.65f, 0.75f,
                MAT_PLINTH,
                0f
            );
        }
    }

    private static void emitEllipsoid(
        VertexWriter writer,
        float cx, float cy, float cz,
        float rx, float ry, float rz,
        int stacks, int slices,
        int rgbBase, int rgbHighlight,
        float matClass, float alphaOrAo, float glow
    ) {
        for (int st = 0; st < stacks; st++) {
            double phi0 = -Math.PI * 0.5 + Math.PI * st / stacks;
            double phi1 = -Math.PI * 0.5 + Math.PI * (st + 1) / stacks;
            float cp0 = (float) Math.cos(phi0), sp0 = (float) Math.sin(phi0);
            float cp1 = (float) Math.cos(phi1), sp1 = (float) Math.sin(phi1);

            for (int sl = 0; sl < slices; sl++) {
                double th0 = 2.0 * Math.PI * sl / slices;
                double th1 = 2.0 * Math.PI * (sl + 1) / slices;
                float ct0 = (float) Math.cos(th0), st0 = (float) Math.sin(th0);
                float ct1 = (float) Math.cos(th1), st1 = (float) Math.sin(th1);

                float nx00 = cp0 * ct0, ny00 = sp0, nz00 = cp0 * st0;
                float nx10 = cp0 * ct1, ny10 = sp0, nz10 = cp0 * st1;
                float nx11 = cp1 * ct1, ny11 = sp1, nz11 = cp1 * st1;
                float nx01 = cp1 * ct0, ny01 = sp1, nz01 = cp1 * st0;

                int c00 = lerpRgb(darken(rgbBase, 0.78f), rgbHighlight, clamp01(ny00 * 0.45f - nx00 * 0.35f + 0.55f));
                int c10 = lerpRgb(darken(rgbBase, 0.78f), rgbHighlight, clamp01(ny10 * 0.45f - nx10 * 0.35f + 0.55f));
                int c11 = lerpRgb(darken(rgbBase, 0.78f), rgbHighlight, clamp01(ny11 * 0.45f - nx11 * 0.35f + 0.55f));
                int c01 = lerpRgb(darken(rgbBase, 0.78f), rgbHighlight, clamp01(ny01 * 0.45f - nx01 * 0.35f + 0.55f));

                writer.quad(
                    cx + nx00 * rx, cy + ny00 * ry, cz + nz00 * rz, nx00 / rx, ny00 / ry, nz00 / rz, c00, alphaOrAo, 1.0f,
                    cx + nx01 * rx, cy + ny01 * ry, cz + nz01 * rz, nx01 / rx, ny01 / ry, nz01 / rz, c01, alphaOrAo, 1.0f,
                    cx + nx11 * rx, cy + ny11 * ry, cz + nz11 * rz, nx11 / rx, ny11 / ry, nz11 / rz, c11, alphaOrAo, 1.0f,
                    cx + nx10 * rx, cy + ny10 * ry, cz + nz10 * rz, nx10 / rx, ny10 / ry, nz10 / rz, c10, alphaOrAo, 1.0f,
                    matClass,
                    glow
                );
            }
        }
    }

    private static void emitCapsule(
        VertexWriter writer,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float radius,
        int rgbBase, int rgbHighlight,
        float matClass, float glow
    ) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) {
            return;
        }
        float ax = dx / len, ay = dy / len, az = dz / len;
        float upX = Math.abs(az) < 0.85f ? 0f : 1f;
        float upY = 0f;
        float upZ = Math.abs(az) < 0.85f ? 1f : 0f;
        float ux = ay * upZ - az * upY;
        float uy = az * upX - ax * upZ;
        float uz = ax * upY - ay * upX;
        float uLen = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= uLen; uy /= uLen; uz /= uLen;
        float vx = ay * uz - az * uy;
        float vy = az * ux - ax * uz;
        float vz = ax * uy - ay * ux;

        int segs = 16;
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float nx0 = ux * c0 + vx * s0, ny0 = uy * c0 + vy * s0, nz0 = uz * c0 + vz * s0;
            float nx1 = ux * c1 + vx * s1, ny1 = uy * c1 + vy * s1, nz1 = uz * c1 + vz * s1;

            int col0 = lerpRgb(darken(rgbBase, 0.82f), rgbHighlight, clamp01(ny0 * 0.5f - nx0 * 0.35f + 0.55f));
            int col1 = lerpRgb(darken(rgbBase, 0.82f), rgbHighlight, clamp01(ny1 * 0.5f - nx1 * 0.35f + 0.55f));

            writer.quad(
                x0 + nx0 * radius, y0 + ny0 * radius, z0 + nz0 * radius, nx0, ny0, nz0, col0, 1.0f, 1.0f,
                x0 + nx1 * radius, y0 + ny1 * radius, z0 + nz1 * radius, nx1, ny1, nz1, col1, 1.0f, 1.0f,
                x1 + nx1 * radius, y1 + ny1 * radius, z1 + nz1 * radius, nx1, ny1, nz1, col1, 1.0f, 1.0f,
                x1 + nx0 * radius, y1 + ny0 * radius, z1 + nz0 * radius, nx0, ny0, nz0, col0, 1.0f, 1.0f,
                matClass,
                glow
            );
        }
        emitEllipsoid(writer, x0, y0, z0, radius, radius, radius, 8, 12, rgbBase, rgbHighlight, matClass, 1.0f, glow);
        emitEllipsoid(writer, x1, y1, z1, radius, radius, radius, 8, 12, rgbBase, rgbHighlight, matClass, 1.0f, glow);
    }

    private static void sculptHeartSocket(VertexWriter opaque, int rimRgb, int bowlRgb, boolean brightRim) {
        emitRecessedSocket(opaque, makeHeartContour(64), rimRgb, bowlRgb, brightRim);
    }

    private static void sculptHeart(
        VertexWriter opaque,
        VertexWriter trans,
        int baseRgb,
        float matClass,
        boolean half,
        boolean hardcore,
        boolean flashRim,
        boolean wither,
        boolean frozen,
        boolean mount,
        int socketRim,
        int socketBowl
    ) {
        int sideRgb = darken(baseRgb, 0.62f);
        int rimRgb = flashRim ? 0xFFFBF0 : darken(baseRgb, 0.88f);
        int crownRgb = brighten(baseRgb, 1.24f);
        float glow = flashRim ? 0.24f : (matClass == MAT_METAL ? 0.08f : 0.04f);

        if (half) {
            Contour2D left = makeHalfHeartContour(true);
            Contour2D right = makeHalfHeartContour(false);
            emitPillowedRelief(opaque, left, -1.25f, 0.35f, 1.65f, sideRgb, rimRgb, baseRgb, crownRgb, matClass, 1.0f, glow, false);
            emitRecessedSocket(opaque, right, flashRim ? 0xF5EFE2 : socketRim, socketBowl, flashRim);
            if (frozen) {
                emitPillowedRelief(trans, left, -0.95f, 0.55f, 1.85f, brighten(baseRgb, 1.15f), 0xD8F8FF, 0xC6F2FF, 0xF0FDFF, MAT_WATER, 0.76f, 0.12f, true);
            }
        } else {
            Contour2D full = makeHeartContour(64);
            emitPillowedRelief(opaque, full, -1.25f, 0.35f, 1.72f, sideRgb, rimRgb, baseRgb, crownRgb, matClass, 1.0f, glow, false);
            if (frozen) {
                emitPillowedRelief(trans, full, -0.95f, 0.55f, 1.92f, brighten(baseRgb, 1.15f), 0xD8F8FF, 0xC6F2FF, 0xF0FDFF, MAT_WATER, 0.76f, 0.12f, true);
            }
        }

        if (!wither) {
            int gleam = frozen ? 0xF0FDFF : lerpRgb(crownRgb, 0xFFFFFF, 0.68f);
            emitEllipsoid(opaque, -1.85f, 1.68f, 1.26f, 0.64f, 0.42f, 0.36f, 8, 14, gleam, 0xFFFFFF, MAT_EMISSIVE, 1.0f, 0.18f);
        }

        if (hardcore) {
            int brow = 0x1B141D;
            emitCapsule(opaque, -2.55f, 1.75f, 1.50f, -0.65f, 0.85f, 1.68f, 0.34f, brow, 0x3D3242, MAT_PLINTH, 0f);
            if (!half) {
                emitCapsule(opaque, 2.55f, 1.75f, 1.50f, 0.65f, 0.85f, 1.68f, 0.34f, brow, 0x3D3242, MAT_PLINTH, 0f);
            }
        }
        if (wither) {
            int ash = 0xB8AAB4;
            emitCapsule(opaque, -2.0f, 1.5f, 1.48f, -0.7f, -0.4f, 1.65f, 0.24f, ash, 0xDFD5DC, MAT_ABS, 0.08f);
            if (!half) {
                emitCapsule(opaque, 1.8f, 1.1f, 1.52f, 0.4f, -0.9f, 1.62f, 0.22f, ash, 0xDFD5DC, MAT_ABS, 0.08f);
            }
        }
        if (mount) {
            emitEllipsoid(opaque, 0f, -0.15f, 1.68f, 0.72f, 0.72f, 0.42f, 10, 16, 0xE6C36E, 0xFFF4C8, MAT_METAL, 1.0f, 0.12f);
        }
    }

    private static void sculptArmorSocket(VertexWriter opaque, int rimRgb, int bowlRgb) {
        emitRecessedSocket(opaque, makeArmorContour(), rimRgb, bowlRgb, false);
    }

    private static void sculptArmor(
        VertexWriter opaque,
        int baseRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        int sideRgb = darken(baseRgb, 0.56f);
        int rimRgb = darken(baseRgb, 0.84f);
        int crownRgb = brighten(baseRgb, 1.26f);

        if (half) {
            emitPillowedRelief(opaque, makeHalfArmorContour(true), -1.25f, 0.38f, 1.58f, sideRgb, rimRgb, baseRgb, crownRgb, MAT_METAL, 1.0f, 0.06f, false);
            emitRecessedSocket(opaque, makeHalfArmorContour(false), socketRim, socketBowl, false);
            emitCapsule(opaque, -0.22f, 1.55f, 1.48f, -0.22f, -2.75f, 1.38f, 0.28f, crownRgb, 0xFFFFFF, MAT_METAL, 0.12f);
        } else {
            emitPillowedRelief(opaque, makeArmorContour(), -1.25f, 0.38f, 1.66f, sideRgb, rimRgb, baseRgb, crownRgb, MAT_METAL, 1.0f, 0.06f, false);
            emitCapsule(opaque, 0f, 1.65f, 1.56f, 0f, -2.85f, 1.44f, 0.30f, crownRgb, 0xFFFFFF, MAT_METAL, 0.14f);
            emitCapsule(opaque, -2.85f, 3.25f, 1.20f, -1.95f, 3.35f, 1.32f, 0.26f, crownRgb, 0xFFFFFF, MAT_METAL, 0.10f);
        }
    }

    private static void sculptFoodEmpty(VertexWriter opaque, int socketRim, int socketBowl) {
        emitRecessedSocket(opaque, makeDrumstickMeatContour(48), socketRim, socketBowl, false);
        emitCapsule(opaque, 0.75f, -0.65f, -0.20f, 2.75f, -2.55f, -0.20f, 0.62f, darken(socketRim, 0.85f), socketRim, MAT_PLINTH, 0f);
        emitEllipsoid(opaque, 3.25f, -2.25f, -0.15f, 0.72f, 0.72f, 0.62f, 10, 14, darken(socketRim, 0.85f), socketRim, MAT_PLINTH, 1.0f, 0f);
        emitEllipsoid(opaque, 2.45f, -3.15f, -0.15f, 0.72f, 0.72f, 0.62f, 10, 14, darken(socketRim, 0.85f), socketRim, MAT_PLINTH, 1.0f, 0f);
    }

    private static void sculptFood(
        VertexWriter opaque,
        int meatRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        int sideRgb = darken(meatRgb, 0.56f);
        int rimRgb = darken(meatRgb, 0.84f);
        int crownRgb = brighten(meatRgb, 1.28f);
        int boneRgb = 0xEFE7D8;
        int boneHi = 0xFFFBF2;

        emitCapsule(opaque, 0.75f, -0.65f, 0.05f, 2.72f, -2.52f, 0.05f, 0.66f, boneRgb, boneHi, MAT_ABS, 0.03f);
        emitEllipsoid(opaque, 3.22f, -2.22f, 0.12f, 0.76f, 0.76f, 0.68f, 10, 16, boneRgb, boneHi, MAT_ABS, 1.0f, 0.04f);
        emitEllipsoid(opaque, 2.42f, -3.12f, 0.12f, 0.76f, 0.76f, 0.68f, 10, 16, boneRgb, boneHi, MAT_ABS, 1.0f, 0.04f);

        if (half) {
            emitPillowedRelief(opaque, makeHalfDrumstickMeatContour(true), -1.20f, 0.35f, 1.66f, sideRgb, rimRgb, meatRgb, crownRgb, MAT_ABS, 1.0f, 0.06f, false);
            emitRecessedSocket(opaque, makeHalfDrumstickMeatContour(false), socketRim, socketBowl, false);
            emitEllipsoid(opaque, 0.05f, 0.28f, 1.28f, 0.58f, 0.38f, 0.30f, 8, 12, brighten(meatRgb, 1.32f), 0xFFF8E4, MAT_ABS, 1.0f, 0.12f);
        } else {
            emitPillowedRelief(opaque, makeDrumstickMeatContour(48), -1.20f, 0.35f, 1.72f, sideRgb, rimRgb, meatRgb, crownRgb, MAT_ABS, 1.0f, 0.05f, false);
            emitEllipsoid(opaque, -1.75f, 1.82f, 1.38f, 0.82f, 0.48f, 0.34f, 8, 14, brighten(meatRgb, 1.38f), 0xFFF8E4, MAT_ABS, 1.0f, 0.12f);
        }
    }

    private static void sculptAirBubble(VertexWriter opaque, VertexWriter trans, int airRgb) {
        int rimCyan = brighten(airRgb, 1.18f);
        int deepCyan = darken(airRgb, 0.82f);
        emitEllipsoid(trans, 0f, 0f, 0.15f, 3.85f, 3.85f, 2.85f, 14, 28, deepCyan, rimCyan, MAT_WATER, 0.84f, 0.10f);
        emitEllipsoid(opaque, -1.45f, 1.48f, 2.35f, 0.82f, 0.56f, 0.42f, 10, 16, 0xE6FAFF, 0xFFFFFF, MAT_EMISSIVE, 1.0f, 0.30f);
        emitEllipsoid(opaque, -2.18f, 0.45f, 2.15f, 0.32f, 0.32f, 0.28f, 8, 12, 0xD8F8FF, 0xFFFFFF, MAT_EMISSIVE, 1.0f, 0.22f);
    }

    private static void sculptAirPopping(VertexWriter opaque, VertexWriter trans, int airRgb) {
        int dropRgb = brighten(airRgb, 1.24f);
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(i * 60.0 + 25.0);
            float dx = (float) (Math.cos(ang) * 3.15);
            float dy = (float) (Math.sin(ang) * 3.15);
            emitEllipsoid(trans, dx, dy, 0.2f, 0.82f, 0.82f, 0.68f, 10, 16, airRgb, dropRgb, MAT_WATER, 0.88f, 0.12f);
        }
        emitEllipsoid(opaque, 0f, 0f, 0.65f, 0.72f, 0.72f, 0.55f, 10, 16, 0xE8FAFF, 0xFFFFFF, MAT_EMISSIVE, 1.0f, 0.30f);
    }

    private static void sculptCompassEmblem(VertexWriter opaque, boolean light, boolean hc) {
        int bezel = hc ? 0xFFFFFF : (light ? 0xB88B38 : 0xD8AE52);
        int dial = hc ? 0x101010 : (light ? 0x263445 : 0x182230);
        int needleNorth = hc ? 0xFF4444 : 0xF04444;
        int needleSouth = hc ? 0xFFFFFF : 0xDCE6F2;

        emitRecessedSocket(opaque, makeCircleContour(0f, 0f, 4.05f, 4.05f, 56), bezel, dial, hc);

        float[][] pips = {{0f, 2.75f}, {0f, -2.75f}, {2.75f, 0f}, {-2.75f, 0f}};
        for (float[] p : pips) {
            emitEllipsoid(opaque, p[0], p[1], 0.45f, 0.34f, 0.34f, 0.28f, 8, 12, bezel, 0xFFF3C4, MAT_METAL, 1.0f, 0.08f);
        }

        emitCapsule(opaque, 0f, 0f, 0.78f, 1.95f, 1.95f, 0.96f, 0.44f, needleNorth, 0xFF8888, MAT_EMISSIVE, 0.16f);
        emitCapsule(opaque, 0f, 0f, 0.78f, -1.95f, -1.95f, 0.96f, 0.44f, needleSouth, 0xFFFFFF, MAT_METAL, 0.06f);
        emitEllipsoid(opaque, 0f, 0f, 1.25f, 0.68f, 0.68f, 0.46f, 10, 16, bezel, 0xFFF6CC, MAT_METAL, 1.0f, 0.18f);
    }

    private static void sculptSunEmblem(VertexWriter opaque, boolean light, boolean hc) {
        int rayRgb = hc ? 0xFFFF00 : (light ? 0xE69C1A : 0xF5BC32);
        int coreRgb = hc ? 0xFFFF66 : 0xFFDC5E;
        emitPillowedRelief(
            opaque,
            makeCircleContour(0f, 0f, 2.55f, 2.55f, 48),
            -1.0f, 0.30f, 1.65f,
            darken(rayRgb, 0.72f), rayRgb, coreRgb, 0xFFF7C8,
            MAT_EMISSIVE, 1.0f, 0.24f, false
        );
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI / 4.0);
            float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            emitCapsule(
                opaque,
                ca * 2.95f, sa * 2.95f, 0.15f,
                ca * 4.00f, sa * 4.00f, 0.15f,
                0.42f, rayRgb, 0xFFF6C2, MAT_EMISSIVE, 0.20f
            );
        }
    }

    private static void sculptRainEmblem(VertexWriter opaque, VertexWriter trans, int airRgb, boolean light, boolean hc) {
        int cloudTop = hc ? 0xFFFFFF : (light ? 0xE0E9F4 : 0xECF3FC);
        int cloudBase = hc ? 0x9A9A9A : (light ? 0x9FB1C7 : 0xA8B9CE);
        sculptCloudPuffs(opaque, cloudTop, cloudBase);

        int drop = hc ? 0x00FFFF : brighten(airRgb, 1.18f);
        float[][] drops = {{-1.85f, -2.55f}, {0.0f, -3.10f}, {1.85f, -2.55f}};
        for (float[] d : drops) {
            emitCapsule(trans, d[0] + 0.18f, d[1] + 0.55f, 0.35f, d[0] - 0.18f, d[1] - 0.55f, 0.35f, 0.44f, airRgb, drop, MAT_WATER, 0.12f);
        }
    }

    private static void sculptStormEmblem(VertexWriter opaque, int boltGoldRgb, boolean light, boolean hc) {
        int cloudTop = hc ? 0xCCCCCC : (light ? 0x5D6C80 : 0x6D7D94);
        int cloudBase = hc ? 0x555555 : 0x354254;
        sculptCloudPuffs(opaque, cloudTop, cloudBase);

        int bolt = hc ? 0xFFFF00 : brighten(boltGoldRgb, 1.16f);
        emitCapsule(opaque, 0.45f, -0.35f, 1.15f, -0.55f, -1.75f, 1.30f, 0.42f, bolt, 0xFFF7B8, MAT_EMISSIVE, 0.32f);
        emitCapsule(opaque, -0.55f, -1.75f, 1.30f, 0.55f, -1.85f, 1.32f, 0.36f, bolt, 0xFFF7B8, MAT_EMISSIVE, 0.32f);
        emitCapsule(opaque, 0.55f, -1.85f, 1.32f, -0.65f, -3.65f, 1.25f, 0.38f, bolt, 0xFFF7B8, MAT_EMISSIVE, 0.34f);
    }

    private static void sculptCloudPuffs(VertexWriter opaque, int topRgb, int baseRgb) {
        emitEllipsoid(opaque, -1.95f, 0.65f, 0.15f, 1.95f, 1.65f, 1.45f, 12, 22, baseRgb, topRgb, MAT_ABS, 1.0f, 0.04f);
        emitEllipsoid(opaque, 0.10f, 1.75f, 0.35f, 2.25f, 2.05f, 1.65f, 12, 24, baseRgb, topRgb, MAT_ABS, 1.0f, 0.05f);
        emitEllipsoid(opaque, 2.05f, 0.55f, 0.15f, 1.85f, 1.55f, 1.40f, 12, 22, baseRgb, topRgb, MAT_ABS, 1.0f, 0.04f);
        emitCapsule(opaque, -2.15f, 0.05f, 0.20f, 2.15f, 0.05f, 0.20f, 1.15f, baseRgb, topRgb, MAT_ABS, 0.03f);
    }

    private static void computeOutwardNormals2D(Contour2D c, float[] nx, float[] ny) {
        int n = c.count();
        for (int i = 0; i < n; i++) {
            int prev = (i - 1 + n) % n;
            int next = (i + 1) % n;
            float dx0 = c.x[i] - c.x[prev], dy0 = c.y[i] - c.y[prev];
            float l0 = (float) Math.sqrt(dx0 * dx0 + dy0 * dy0);
            float enx0 = l0 > 1e-5f ? dy0 / l0 : 0f;
            float eny0 = l0 > 1e-5f ? -dx0 / l0 : 0f;

            float dx1 = c.x[next] - c.x[i], dy1 = c.y[next] - c.y[i];
            float l1 = (float) Math.sqrt(dx1 * dx1 + dy1 * dy1);
            float enx1 = l1 > 1e-5f ? dy1 / l1 : 0f;
            float eny1 = l1 > 1e-5f ? -dx1 / l1 : 0f;

            float sx = enx0 + enx1;
            float sy = eny0 + eny1;
            float sl = (float) Math.sqrt(sx * sx + sy * sy);
            if (sl > 1e-5f) {
                nx[i] = sx / sl;
                ny[i] = sy / sl;
            } else {
                float rx = c.x[i] - c.cx;
                float ry = c.y[i] - c.cy;
                float rl = (float) Math.sqrt(rx * rx + ry * ry);
                nx[i] = rl > 1e-5f ? rx / rl : 1f;
                ny[i] = rl > 1e-5f ? ry / rl : 0f;
            }
        }
    }

    private static int shadeHighlightTint(int baseRgb, float x, float y, int hiRgb, boolean allow) {
        if (!allow) {
            return baseRgb;
        }
        float dir = clamp01((-x * 0.14f + y * 0.16f + 0.15f) * 0.45f);
        return lerpRgb(baseRgb, hiRgb, dir * 0.35f);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static int rgb24(int argb) {
        return argb & 0x00FFFFFF;
    }

    private static int lerpRgb(int a, int b, float t) {
        float c = clamp01(t);
        int ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * c);
        int g = Math.round(ag + (bg - ag) * c);
        int bl = Math.round(ab + (bb - ab) * c);
        return (r << 16) | (g << 8) | bl;
    }

    private static int brighten(int rgb24, float factor) {
        int r = Math.min(255, Math.round(((rgb24 >>> 16) & 0xFF) * factor));
        int g = Math.min(255, Math.round(((rgb24 >>> 8) & 0xFF) * factor));
        int b = Math.min(255, Math.round((rgb24 & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }

    private static int darken(int rgb24, float factor) {
        int r = Math.max(0, Math.round(((rgb24 >>> 16) & 0xFF) * factor));
        int g = Math.max(0, Math.round(((rgb24 >>> 8) & 0xFF) * factor));
        int b = Math.max(0, Math.round((rgb24 & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }
}

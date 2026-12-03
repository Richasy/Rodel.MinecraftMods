package io.github.richasy.rodel.ui.mc.render.title3d;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * High-resolution procedural 3D sculpted stone promotional poster title generator
 * featuring thick poster letterforms, unified pitch-dark obsidian {@code autoBorder} contour,
 * deep monumental 3D underside extrusion, pixel-art chiseled stone cracks, bright top rim bevel,
 * carved Creeper-face 'A', and bold outlined {@code JAVA EDITION} subtitle.
 */
public final class PosterTitleMesh {
    public static final int FLOATS_PER_VERTEX = 9;
    public static final int BYTES_PER_VERTEX = 36;

    private static final float MAT_STONE_FRONT = 0f;
    private static final float MAT_TOP_RIM = 1f;
    private static final float MAT_DEEP_EXTRUDE = 2f;
    private static final float MAT_OUTLINE = 3f;
    private static final float MAT_SUBTITLE = 4f;
    private static final float MAT_ACCENT = 5f;

    private static final String[][] LETTERS = {
        // M (11x12)
        {
            "####   ####",
            "##### #####",
            "###########",
            "###########",
            "#### # ####",
            "####   ####",
            "####   ####",
            "####   ####",
            "####   ####",
            "####   ####",
            "####   ####",
            "####   ####"
        },
        // I (6x12)
        {
            "######",
            "######",
            " #### ",
            " #### ",
            " #### ",
            " #### ",
            " #### ",
            " #### ",
            " #### ",
            " #### ",
            "######",
            "######"
        },
        // N (10x12)
        {
            "####  ####",
            "##### ####",
            "###### ###",
            "##########",
            "##########",
            "##########",
            "### ######",
            "###  #####",
            "###   ####",
            "###   ####",
            "###   ####",
            "###   ####"
        },
        // E (8x12)
        {
            "########",
            "########",
            "####    ",
            "####    ",
            "####### ",
            "####### ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "########",
            "########"
        },
        // C (8x12)
        {
            " #######",
            "########",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "########",
            " #######"
        },
        // R (9x12)
        {
            "######## ",
            "#########",
            "####  ###",
            "####  ###",
            "#########",
            "######## ",
            "##### ###",
            "####  ###",
            "####  ###",
            "####  ###",
            "####  ###",
            "####  ###"
        },
        // A (10x12) — iconic carved Creeper face!
        {
            " ######## ",
            "##########",
            "##  ##  ##",
            "##  ##  ##",
            "####  ####",
            "###    ###",
            "###    ###",
            "### ## ###",
            "####  ####",
            "####  ####",
            "####  ####",
            "####  ####"
        },
        // F (8x12)
        {
            "########",
            "########",
            "####    ",
            "####    ",
            "####### ",
            "####### ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "####    ",
            "####    "
        },
        // T (10x12)
        {
            "##########",
            "##########",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   ",
            "   ####   "
        }
    };

    private static final String[] SUBTITLE = {
        "   ###  ###  #   #  ###       ##### ####  ### ##### ###  ###  #   #",
        "    ## ## ## #   # ## ##      ##    ## ##  #    #    #  ## ## ##  #",
        "    ## ##### ## ## #####      ####  ## ##  #    #    #  ## ## ### #",
        "##  ## ## ##  ###  ## ##      ##    ## ##  #    #    #  ## ## ## ##",
        "#####  ## ##  ###  ## ##      ##### ####  ###   #   ###  ###  #  ##",
        " ###   #   #   #   #   #      ##### ###   ###   #   ###  ###  #   #"
    };

    private PosterTitleMesh() {}

    public record BuiltMesh(ByteBuffer vertexData, int vertexCount) {}

    public static BuiltMesh build() {
        List<Float> v = new ArrayList<>(120_000);

        int rows = LETTERS[0].length;
        int letterGap = 1;
        int pad = 2;
        int wordCols = 0;
        for (int i = 0; i < LETTERS.length; i++) {
            wordCols += LETTERS[i][0].length();
            if (i + 1 < LETTERS.length) {
                wordCols += letterGap;
            }
        }
        int gridW = wordCols + pad * 2;
        int gridH = rows + pad * 2;

        byte[][] map = new byte[gridH][gridW];
        int[][] letterIndexMap = new int[gridH][gridW];

        int colCursor = pad;
        for (int li = 0; li < LETTERS.length; li++) {
            String[] g = LETTERS[li];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < g[r].length(); c++) {
                    if (g[r].charAt(c) != ' ') {
                        map[r + pad][colCursor + c] = 2;
                        letterIndexMap[r + pad][colCursor + c] = li + 1;
                    }
                }
            }
            colCursor += g[0].length() + letterGap;
        }

        // Unified 2-cell thick obsidian outer contour border (autoBorder).
        for (int r = 0; r < gridH; r++) {
            for (int c = 0; c < gridW; c++) {
                if (map[r][c] == 2) continue;
                boolean near = false;
                for (int dr = -2; dr <= 2 && !near; dr++) {
                    for (int dc = -2; dc <= 2 && !near; dc++) {
                        if (Math.abs(dr) + Math.abs(dc) > 3) continue;
                        int nr = r + dr;
                        int nc = c + dc;
                        if (nr >= 0 && nr < gridH && nc >= 0 && nc < gridW && map[nr][nc] == 2) {
                            near = true;
                        }
                    }
                }
                if (near) {
                    map[r][c] = 1;
                }
            }
        }

        float unit = 0.56f;
        float startX = -(gridW * unit) * 0.5f;
        float baseY = -1.1f;
        float letterFrontZ = 0.42f;
        float outlineFrontZ = 0.0f;
        float extrudeDepth = 11.5f;

        for (int r = 0; r < gridH; r++) {
            for (int c = 0; c < gridW; c++) {
                byte cell = map[r][c];
                if (cell == 0) continue;

                float x0 = startX + c * unit;
                float x1 = x0 + unit;
                float y1 = baseY + (gridH - r) * unit;
                float y0 = y1 - unit;

                float normX = ((x0 + x1) * 0.5f) / ((gridW * unit) * 0.5f);
                float curveZ = -normX * normX * 1.45f;

                boolean isLetter = cell == 2;
                float zFront = (isLetter ? letterFrontZ : outlineFrontZ) + curveZ;
                float zBack = (isLetter ? -extrudeDepth : -extrudeDepth - 0.6f) + curveZ;
                float seed = letterIndexMap[r][c] * 1.73f + r * 0.13f;

                if (isLetter) {
                    boolean topExposed = r == 0 || map[r - 1][c] != 2;
                    boolean botExposed = r == gridH - 1 || map[r + 1][c] != 2;
                    boolean leftExposed = c == 0 || map[r][c - 1] != 2;
                    boolean rightExposed = c == gridW - 1 || map[r][c + 1] != 2;

                    float rowRatio = (float) (r - pad) / Math.max(1f, rows - 1f);
                    int frontCol = sampleStoneFaceColor(rowRatio, r, c, letterIndexMap[r][c]);
                    float frontMat = topExposed ? MAT_TOP_RIM : MAT_STONE_FRONT;

                    emitQuad(v,
                        x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront,
                        0f, 0f, 1f, topExposed ? 0xFFFFFFFF : frontCol, frontMat, seed);

                    float lipZ = outlineFrontZ + curveZ;
                    if (topExposed) {
                        emitQuad(v, x0, y1, zFront, x1, y1, zFront, x1, y1, lipZ, x0, y1, lipZ,
                            0f, 1f, 0f, 0xFFFFFFFF, MAT_TOP_RIM, seed);
                    }
                    if (botExposed) {
                        emitQuad(v, x0, y0, lipZ, x1, y0, lipZ, x1, y0, zFront, x0, y0, zFront,
                            0f, -1f, 0f, 0xFF565E6A, MAT_DEEP_EXTRUDE, seed);
                    }
                    if (leftExposed) {
                        emitQuad(v, x0, y0, lipZ, x0, y0, zFront, x0, y1, zFront, x0, y1, lipZ,
                            -1f, 0f, 0f, 0xFF8C96A3, MAT_STONE_FRONT, seed);
                    }
                    if (rightExposed) {
                        emitQuad(v, x1, y0, zFront, x1, y0, lipZ, x1, y1, lipZ, x1, y1, zFront,
                            1f, 0f, 0f, 0xFF8C96A3, MAT_STONE_FRONT, seed);
                    }
                } else {
                    emitQuad(v,
                        x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront,
                        0f, 0f, 1f, 0xFF101319, MAT_OUTLINE, seed);
                }

                boolean outerT = r == 0 || map[r - 1][c] == 0;
                boolean outerB = r == gridH - 1 || map[r + 1][c] == 0;
                boolean outerL = c == 0 || map[r][c - 1] == 0;
                boolean outerR = c == gridW - 1 || map[r][c + 1] == 0;

                float wallFrontZ = outlineFrontZ + curveZ;
                if (outerT) {
                    emitQuad(v, x0, y1, wallFrontZ, x1, y1, wallFrontZ, x1, y1, zBack, x0, y1, zBack,
                        0f, 1f, 0f, 0xFF424C5A, MAT_DEEP_EXTRUDE, seed);
                }
                if (outerB) {
                    emitQuad(v, x0, y0, zBack, x1, y0, zBack, x1, y0, wallFrontZ, x0, y0, wallFrontZ,
                        0f, -1f, 0f, 0xFF232933, MAT_DEEP_EXTRUDE, seed);
                }
                if (outerL) {
                    emitQuad(v, x0, y0, zBack, x0, y0, wallFrontZ, x0, y1, wallFrontZ, x0, y1, zBack,
                        -1f, 0f, 0f, 0xFF2D3441, MAT_DEEP_EXTRUDE, seed);
                }
                if (outerR) {
                    emitQuad(v, x1, y0, wallFrontZ, x1, y0, zBack, x1, y1, zBack, x1, y1, wallFrontZ,
                        1f, 0f, 0f, 0xFF333B49, MAT_DEEP_EXTRUDE, seed);
                }
            }
        }

        buildOutlinedSubtitle(v, baseY - 1.5f);

        int vertexCount = v.size() / FLOATS_PER_VERTEX;
        ByteBuffer buf = ByteBuffer.allocateDirect(vertexCount * BYTES_PER_VERTEX)
            .order(ByteOrder.nativeOrder());
        for (int i = 0; i < v.size(); i += FLOATS_PER_VERTEX) {
            buf.putFloat(v.get(i));
            buf.putFloat(v.get(i + 1));
            buf.putFloat(v.get(i + 2));
            buf.putFloat(v.get(i + 3));
            buf.putFloat(v.get(i + 4));
            buf.putFloat(v.get(i + 5));
            buf.putInt(Float.floatToRawIntBits(v.get(i + 6)));
            buf.putFloat(v.get(i + 7));
            buf.putFloat(v.get(i + 8));
        }
        buf.flip();
        return new BuiltMesh(buf, vertexCount);
    }

    private static int sampleStoneFaceColor(float rowRatio, int r, int c, int letterIdx) {
        int hash = ((r * 73856093) ^ (c * 19349663) ^ (letterIdx * 83492791)) & 0xFF;
        // Bold chiseled pixel-art stone cracks on front face.
        boolean crack = (hash < 24) && rowRatio > 0.14f && rowRatio < 0.88f;
        if (crack) {
            return 0xFF565E69;
        }
        float shade = 1.0f - rowRatio * 0.30f;
        float speckle = ((hash & 15) - 7.5f) * 0.012f;
        float k = Math.max(0.55f, Math.min(1.0f, shade + speckle));
        int cr = Math.round(236 * k);
        int cg = Math.round(240 * k);
        int cb = Math.round(246 * k);
        return (0xFF << 24) | (cr << 16) | (cg << 8) | cb;
    }

    private static void buildOutlinedSubtitle(List<Float> v, float centerY) {
        int rows = SUBTITLE.length;
        int cols = SUBTITLE[0].length();
        float cell = 0.28f;
        float textW = cols * cell;
        float textH = rows * cell;
        float tx0 = -textW * 0.5f;
        float tyTop = centerY + textH * 0.5f;

        float barX0 = tx0 - 1.6f;
        float barX1 = tx0 + textW + 1.6f;
        float barY0 = centerY - textH * 0.5f - 0.55f;
        float barY1 = centerY + textH * 0.5f + 0.55f;
        float zBarFront = 0.72f;
        float zBarBack = -3.8f;

        emitQuad(v, barX0, barY0, zBarFront, barX1, barY0, zBarFront, barX1, barY1, zBarFront, barX0, barY1, zBarFront,
            0, 0, 1, 0xFF10151C, MAT_OUTLINE, 9f);
        emitQuad(v, barX0, barY1, zBarFront, barX1, barY1, zBarFront, barX1, barY1, zBarBack, barX0, barY1, zBarBack,
            0, 1, 0, 0xFF5FB848, MAT_ACCENT, 9f);
        emitQuad(v, barX0, barY0, zBarBack, barX1, barY0, zBarBack, barX1, barY0, zBarFront, barX0, barY0, zBarFront,
            0, -1, 0, 0xFF0A0E13, MAT_DEEP_EXTRUDE, 9f);
        emitQuad(v, barX0, barY0, zBarBack, barX0, barY0, zBarFront, barX0, barY1, zBarFront, barX0, barY1, zBarBack,
            -1, 0, 0, 0xFF72D055, MAT_ACCENT, 9f);
        emitQuad(v, barX1, barY0, zBarFront, barX1, barY0, zBarBack, barX1, barY1, zBarBack, barX1, barY1, zBarFront,
            1, 0, 0, 0xFF72D055, MAT_ACCENT, 9f);

        float trim = 0.16f;
        float zTrim = zBarFront + 0.08f;
        emitQuad(v, barX0, barY1 - trim, zTrim, barX1, barY1 - trim, zTrim, barX1, barY1, zTrim, barX0, barY1, zTrim,
            0, 0.25f, 0.96f, 0xFF9DF068, MAT_ACCENT, 10f);
        emitQuad(v, barX0, barY0, zTrim, barX1, barY0, zTrim, barX1, barY0 + trim, zTrim, barX0, barY0 + trim, zTrim,
            0, -0.25f, 0.96f, 0xFF3E782A, MAT_ACCENT, 10f);

        float gzFront = zBarFront + 0.36f;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (SUBTITLE[r].charAt(c) != '#') continue;
                float gx0 = tx0 + c * cell;
                float gx1 = gx0 + cell;
                float gy1 = tyTop - r * cell;
                float gy0 = gy1 - cell;
                int faceCol = r <= 1 ? 0xFFFFF9E2 : (r >= 4 ? 0xFFD9CCA3 : 0xFFF5EED2);
                emitQuad(v, gx0, gy0, gzFront, gx1, gy0, gzFront, gx1, gy1, gzFront, gx0, gy1, gzFront,
                    0, 0, 1, faceCol, MAT_SUBTITLE, 12f);
                emitQuad(v, gx0, gy1, gzFront, gx1, gy1, gzFront, gx1, gy1, zBarFront, gx0, gy1, zBarFront,
                    0, 1, 0, 0xFFFFFFFF, MAT_SUBTITLE, 12f);
                emitQuad(v, gx0, gy0, zBarFront, gx1, gy0, zBarFront, gx1, gy0, gzFront, gx0, gy0, gzFront,
                    0, -1, 0, 0xFF7D7458, MAT_DEEP_EXTRUDE, 12f);
            }
        }
    }

    private static void emitQuad(
        List<Float> v,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float nx, float ny, float nz,
        int argb,
        float matId,
        float seed
    ) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        float rgbaBits = Float.intBitsToFloat((a << 24) | (b << 16) | (g << 8) | r);

        push(v, x0, y0, z0, nx, ny, nz, rgbaBits, matId, seed);
        push(v, x1, y1, z1, nx, ny, nz, rgbaBits, matId, seed);
        push(v, x2, y2, z2, nx, ny, nz, rgbaBits, matId, seed);

        push(v, x0, y0, z0, nx, ny, nz, rgbaBits, matId, seed);
        push(v, x2, y2, z2, nx, ny, nz, rgbaBits, matId, seed);
        push(v, x3, y3, z3, nx, ny, nz, rgbaBits, matId, seed);
    }

    private static void push(
        List<Float> v,
        float x, float y, float z,
        float nx, float ny, float nz,
        float rgbaBits,
        float matId,
        float seed
    ) {
        v.add(x); v.add(y); v.add(z);
        v.add(nx); v.add(ny); v.add(nz);
        v.add(rgbaBits);
        v.add(matId);
        v.add(seed);
    }
}

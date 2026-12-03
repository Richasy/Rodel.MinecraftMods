package io.github.richasy.rodel.ui.mc.render.title3d;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * Vector-precise procedural 3D architectural stone geometry for the iconic
 * {@code MINECRAFT} + floating 3D {@code JAVA EDITION} promotional poster wordmark.
 *
 * <p>Uses exact polygonal box extrusions (zero coarse stair-stepped voxels), crisp inner
 * Creeper-face cutout inside 'A', thin dark contact outlines, deep above-horizon 3D underside
 * extrusion, and floating 3D carved-stone {@code JAVA EDITION} letters with no background box.
 */
public final class PosterTitleMesh {
    public static final int FLOATS_PER_VERTEX = 9;
    public static final int BYTES_PER_VERTEX = 36;

    // Material codes for rodel_poster3d.fsh:
    // 0 = warm chiseled light-stone front face (with analytical fwidth masonry joints)
    // 1 = medium warm stone left/right 3D extruded wall
    // 2 = deep dark warm charcoal-stone 3D underside extrusion
    // 3 = crisp pitch-dark recessed inner cutout (e.g. Creeper face inside 'A' and tight rim contour)
    // 4 = floating 3D light-stone JAVA EDITION letter front face
    private static final float MAT_STONE_FRONT = 0f;
    private static final float MAT_STONE_SIDE = 1f;
    private static final float MAT_STONE_BOTTOM = 2f;
    private static final float MAT_CUTOUT_DARK = 3f;
    private static final float MAT_SUBTITLE_FRONT = 4f;

    // Crisp 10-row architectural block letter grids (each cell is exact sharp geometry, zero fuzzy halo).
    private static final String[][] LETTERS = {
        // M (8x10) — bold straight outer pillars with clean stepped center V notch matching reference key art
        {
            "##    ##",
            "###  ###",
            "########",
            "########",
            "## ## ##",
            "##    ##",
            "##    ##",
            "##    ##",
            "##    ##",
            "##    ##"
        },
        // I (4x10) — pure bold vertical monolith
        {
            "####",
            "####",
            "####",
            "####",
            "####",
            "####",
            "####",
            "####",
            "####",
            "####"
        },
        // N (8x10)
        {
            "###   ##",
            "####  ##",
            "##### ##",
            "########",
            "########",
            "## #####",
            "##  ####",
            "##   ###",
            "##   ###",
            "##   ###"
        },
        // E (7x10)
        {
            "#######",
            "#######",
            "###    ",
            "###    ",
            "###### ",
            "###### ",
            "###    ",
            "###    ",
            "#######",
            "#######"
        },
        // C (7x10)
        {
            "#######",
            "#######",
            "###    ",
            "###    ",
            "###    ",
            "###    ",
            "###    ",
            "###    ",
            "#######",
            "#######"
        },
        // R (7x10)
        {
            "#######",
            "#######",
            "##   ##",
            "##   ##",
            "###### ",
            "###### ",
            "##  ###",
            "##  ###",
            "##   ##",
            "##   ##"
        },
        // A (8x10) — solid monumental stone block with the exact iconic Creeper face cutout!
        {
            "########",
            "########",
            "#  ##  #",
            "#  ##  #",
            "###  ###",
            "##    ##",
            "##    ##",
            "## ## ##",
            "###  ###",
            "###  ###"
        },
        // F (7x10)
        {
            "#######",
            "#######",
            "###    ",
            "###    ",
            "###### ",
            "###### ",
            "###    ",
            "###    ",
            "###    ",
            "###    "
        },
        // T (8x10)
        {
            "########",
            "########",
            "  ####  ",
            "  ####  ",
            "  ####  ",
            "  ####  ",
            "  ####  ",
            "  ####  ",
            "  ####  ",
            "  ####  "
        }
    };

    // Crisp 7-row floating 3D "JAVA EDITION" block letters — ZERO background box!
    private static final String[][] SUB_LETTERS = {
        // J
        {"#####", "   ##", "   ##", "   ##", "## ##", "#####", " ### "},
        // A
        {" ### ", "#####", "## ##", "#####", "#####", "## ##", "## ##"},
        // V
        {"## ##", "## ##", "## ##", "## ##", " ### ", " ### ", "  #  "},
        // A
        {" ### ", "#####", "## ##", "#####", "#####", "## ##", "## ##"},
        // SPACE
        {"   ", "   ", "   ", "   ", "   ", "   ", "   "},
        // E
        {"#####", "##   ", "##   ", "#### ", "##   ", "##   ", "#####"},
        // D
        {"#### ", "## ##", "## ##", "## ##", "## ##", "## ##", "#### "},
        // I
        {"####", " ## ", " ## ", " ## ", " ## ", " ## ", "####"},
        // T
        {"######", "  ##  ", "  ##  ", "  ##  ", "  ##  ", "  ##  ", "  ##  "},
        // I
        {"####", " ## ", " ## ", " ## ", " ## ", " ## ", "####"},
        // O
        {" ### ", "#####", "## ##", "## ##", "## ##", "#####", " ### "},
        // N
        {"##  ##", "### ##", "######", "######", "## ###", "##  ##", "##  ##"}
    };

    private PosterTitleMesh() {}

    public record BuiltMesh(ByteBuffer vertexData, int vertexCount) {}

    public static BuiltMesh build() {
        List<Float> v = new ArrayList<>(120_000);

        float unit = 0.68f;
        float letterGap = 0.50f;
        float extrudeDepth = 7.4f;
        float outlinePad = 0.14f; // Razor-thin crisp dark contact silhouette behind letters (NO chunky blob!)

        float totalW = 0f;
        for (int i = 0; i < LETTERS.length; i++) {
            totalW += LETTERS[i][0].length() * unit;
            if (i + 1 < LETTERS.length) {
                totalW += letterGap;
            }
        }
        float startX = -totalW * 0.5f;
        float baseY = -1.6f; // Positioned cleanly so the camera below horizon reveals deep crisp underside extrusion!

        float cursorX = startX;
        for (int li = 0; li < LETTERS.length; li++) {
            String[] g = LETTERS[li];
            int rows = g.length;
            int cols = g[0].length();
            float seed = li * 3.17f;

            // Emit clean dark backing for the inner Creeper face cutout inside 'A' so it reads pitch black.
            if (li == 6) {
                float ax0 = cursorX + 0.5f * unit;
                float ax1 = cursorX + (cols - 0.5f) * unit;
                float ay0 = baseY + 1.8f * unit;
                float ay1 = baseY + (rows - 1.2f) * unit;
                emitQuad(v, ax0, ay0, -1.6f, ax1, ay0, -1.6f, ax1, ay1, -1.6f, ax0, ay1, -1.6f,
                    0, 0, 1, 0xFF0A0A0C, MAT_CUTOUT_DARK, seed);
            }

            emitLetterGrid(v, g, cursorX, baseY, unit, 0f, -extrudeDepth, outlinePad, MAT_STONE_FRONT, seed, true);
            cursorX += cols * unit + letterGap;
        }

        // Floating 3D carved-stone "JAVA EDITION" centered cleanly directly beneath MINECRAFT — NO box!
        float subUnit = 0.30f;
        float subGap = 0.36f;
        float subDepth = 2.6f;
        float subTotalW = 0f;
        for (int i = 0; i < SUB_LETTERS.length; i++) {
            subTotalW += SUB_LETTERS[i][0].length() * subUnit;
            if (i + 1 < SUB_LETTERS.length) {
                subTotalW += subGap;
            }
        }
        float subCursorX = -subTotalW * 0.5f;
        float subBaseY = baseY - 2.65f;
        for (int i = 0; i < SUB_LETTERS.length; i++) {
            String[] g = SUB_LETTERS[i];
            if (!g[0].isBlank()) {
                emitLetterGrid(v, g, subCursorX, subBaseY, subUnit, 0.9f, 0.9f - subDepth, 0.08f, MAT_SUBTITLE_FRONT, 40f + i, false);
            }
            subCursorX += g[0].length() * subUnit + subGap;
        }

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

    private static void emitLetterGrid(
        List<Float> v,
        String[] g,
        float originX,
        float originY,
        float unit,
        float zFront,
        float zBack,
        float outlinePad,
        float frontMat,
        float seed,
        boolean mainTitle
    ) {
        int rows = g.length;
        int cols = g[0].length();

        int frontCol = mainTitle ? 0xFFC7C1BA : 0xFFD9D4CE;
        int sideCol = mainTitle ? 0xFF817B74 : 0xFF8C867F;
        int botCol = mainTitle ? 0xFF534E48 : 0xFF56514B;
        int topCol = mainTitle ? 0xFFE6E1DC : 0xFFECE8E3;

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (g[r].charAt(c) == ' ') continue;
                float x0 = originX + c * unit;
                float x1 = x0 + unit;
                float y1 = originY + (rows - r) * unit;
                float y0 = y1 - unit;

                // Front clean carved stone face.
                emitQuad(v, x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront,
                    0f, 0f, 1f, frontCol, frontMat, seed);

                boolean solidL = isSolid(g, r, c - 1);
                boolean solidR = isSolid(g, r, c + 1);
                boolean solidT = isSolid(g, r - 1, c);
                boolean solidB = isSolid(g, r + 1, c);

                // Exposed 3D extruded faces.
                if (!solidT) {
                    emitQuad(v, x0, y1, zFront, x1, y1, zFront, x1, y1, zBack, x0, y1, zBack,
                        0f, 1f, 0f, topCol, MAT_STONE_SIDE, seed);
                }
                if (!solidB) {
                    emitQuad(v, x0, y0, zBack, x1, y0, zBack, x1, y0, zFront, x0, y0, zFront,
                        0f, -1f, 0f, botCol, MAT_STONE_BOTTOM, seed);
                }
                if (!solidL) {
                    emitQuad(v, x0, y0, zBack, x0, y0, zFront, x0, y1, zFront, x0, y1, zBack,
                        -1f, 0f, 0f, sideCol, MAT_STONE_SIDE, seed);
                }
                if (!solidR) {
                    emitQuad(v, x1, y0, zFront, x1, y0, zBack, x1, y1, zBack, x1, y1, zFront,
                        1f, 0f, 0f, sideCol, MAT_STONE_SIDE, seed);
                }

                // Tight dark contact rim directly behind the front face edge for crisp separation on bright skies.
                if (outlinePad > 0f) {
                    float ox0 = solidL ? x0 : x0 - outlinePad;
                    float ox1 = solidR ? x1 : x1 + outlinePad;
                    float oy0 = solidB ? y0 : y0 - outlinePad;
                    float oy1 = solidT ? y1 : y1 + outlinePad;
                    float oz = zFront - 0.04f;
                    emitQuad(v, ox0, oy0, oz, ox1, oy0, oz, ox1, oy1, oz, ox0, oy1, oz,
                        0f, 0f, 1f, 0xFF12100E, MAT_CUTOUT_DARK, seed);
                }
            }
        }
    }

    private static boolean isSolid(String[] g, int r, int c) {
        if (r < 0 || r >= g.length || c < 0 || c >= g[r].length()) {
            return false;
        }
        return g[r].charAt(c) != ' ';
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

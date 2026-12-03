package io.github.richasy.rodel.ui.mc.render.title3d;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Procedural 3D sculpted stone & moss promotional poster mesh generator for the
 * iconic beveled {@code MINECRAFT} block wordmark and {@code JAVA EDITION} plaque.
 * Zero static PNG logos — every chamfer, voxel extrusion, Creeper-face 'A' cutout,
 * and mossy top ridge is generated geometrically in pure Java.
 */
public final class PosterTitleMesh {
    public static final int FLOATS_PER_VERTEX = 9; // pos(3) + normal(3) + color(1 int bits) + uv(2)
    public static final int BYTES_PER_VERTEX = 36;

    private static final float MAT_STONE_FRONT = 0f;
    private static final float MAT_STONE_BEVEL = 1f;
    private static final float MAT_BASALT_SIDE = 2f;
    private static final float MAT_MOSS_CAP = 3f;
    private static final float MAT_PLAQUE = 4f;

    // Sculpted 7-row poster letter grids ('#' = solid stone, 'M' = top mossy cap stone, ' ' = empty).
    // Notice the signature Creeper face carved inside the 'A' letterform!
    private static final String[][] LETTERS = {
        // M (7x7)
        {
            "MM   MM",
            "### ###",
            "#######",
            "## # ##",
            "##   ##",
            "##   ##",
            "##   ##"
        },
        // I (5x7)
        {
            "MMMMM",
            "  #  ",
            "  #  ",
            "  #  ",
            "  #  ",
            "  #  ",
            "#####"
        },
        // N (6x7)
        {
            "MM  MM",
            "### ##",
            "######",
            "######",
            "## ###",
            "##  ##",
            "##  ##"
        },
        // E (5x7)
        {
            "MMMMM",
            "##   ",
            "##   ",
            "#### ",
            "##   ",
            "##   ",
            "#####"
        },
        // C (5x7)
        {
            " MMMM",
            "##   ",
            "##   ",
            "##   ",
            "##   ",
            "##   ",
            " ####"
        },
        // R (6x7)
        {
            "MMMMM ",
            "##  ##",
            "##  ##",
            "##### ",
            "## ## ",
            "##  ##",
            "##  ##"
        },
        // A (6x7) — iconic Creeper eyes + mouth cutout inside the block silhouette!
        {
            " MMMM ",
            "######",
            "# ## #",
            "######",
            "##  ##",
            "##  ##",
            "##  ##"
        },
        // F (5x7)
        {
            "MMMMM",
            "##   ",
            "##   ",
            "#### ",
            "##   ",
            "##   ",
            "##   "
        },
        // T (6x7)
        {
            "MMMMMM",
            "  ##  ",
            "  ##  ",
            "  ##  ",
            "  ##  ",
            "  ##  ",
            "  ##  "
        }
    };

    // Crisp 5-row sub-plaque lettering for "JAVA EDITION" carved in raised emerald/platinum relief.
    private static final String[] PLAQUE_TEXT = {
        "  ###  ###  #   #  ###       ##### ####  ### ##### ###  ###  #   #",
        "    # #   # #   # #   #      #     #   #  #    #    #  #   # ##  #",
        "    # #####  # #  #####      ####  #   #  #    #    #  #   # # # #",
        "#   # #   #  # #  #   #      #     #   #  #    #    #  #   # #  ##",
        " ###  #   #   #   #   #      ##### ####  ###   #   ###  ###  #   #"
    };

    private PosterTitleMesh() {}

    public record BuiltMesh(ByteBuffer vertexData, int vertexCount) {}

    public static BuiltMesh build() {
        List<Float> v = new ArrayList<>(48_000);

        float voxel = 1.0f;
        float letterGap = 1.15f;
        float extrudeDepth = 3.6f;
        float bevelInset = 0.14f;
        float bevelDepth = 0.26f;

        // Compute total horizontal span for exact centering.
        float totalW = 0f;
        for (int i = 0; i < LETTERS.length; i++) {
            totalW += LETTERS[i][0].length() * voxel;
            if (i + 1 < LETTERS.length) {
                totalW += letterGap;
            }
        }
        float startX = -totalW * 0.5f;
        float baseY = -1.6f; // Lift wordmark slightly so JAVA EDITION plaque sits balanced underneath.

        float cursorX = startX;
        for (int li = 0; li < LETTERS.length; li++) {
            String[] grid = LETTERS[li];
            int rows = grid.length;
            int cols = grid[0].length();
            float seed = li * 1.37f;

            // Slight subtle organic poster arc (outer letters gently curve backward ~0.35 units for hero depth).
            float letterCenter = cursorX + cols * 0.5f;
            float normX = letterCenter / (totalW * 0.5f);
            float arcZ = -normX * normX * 0.65f;

            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    char ch = grid[r].charAt(c);
                    if (ch == ' ') {
                        continue;
                    }
                    boolean mossy = ch == 'M';
                    float x0 = cursorX + c * voxel;
                    float x1 = x0 + voxel;
                    float y1 = baseY + (rows - r) * voxel;
                    float y0 = y1 - voxel;
                    float zFront = arcZ;
                    float zBack = arcZ - extrudeDepth;

                    boolean solidL = isSolid(grid, r, c - 1);
                    boolean solidR = isSolid(grid, r, c + 1);
                    boolean solidT = isSolid(grid, r - 1, c);
                    boolean solidB = isSolid(grid, r + 1, c);

                    // Subtle per-block tonal shift like carved stone blocks.
                    int frontColor = ((r + c + li) & 1) == 0 ? 0xFFC5C9CE : 0xFFB8BDC3;
                    int bevelColor = 0xFFE3E6EA;
                    int sideColor = 0xFF565D67;
                    int bottomColor = 0xFF393F48;
                    int mossTopColor = ((c + li) & 1) == 0 ? 0xFF78BC44 : 0xFF67A836;
                    int mossLipColor = 0xFF5A9830;

                    float ix0 = solidL ? x0 : x0 + bevelInset;
                    float ix1 = solidR ? x1 : x1 - bevelInset;
                    float iy0 = solidB ? y0 : y0 + bevelInset;
                    float iy1 = solidT ? y1 : y1 - bevelInset;
                    float zBevel = zFront - bevelDepth;

                    // 1. Front recessed carved stone face (z = zFront).
                    emitQuad(v,
                        ix0, iy0, zFront, ix1, iy0, zFront, ix1, iy1, zFront, ix0, iy1, zFront,
                        0f, 0f, 1f, frontColor, MAT_STONE_FRONT, seed);

                    // 2. Exposed 45-degree chamfer bevel slopes + deep Z-extrusion walls.
                    if (!solidT) {
                        // Top chamfer (mossy green cap on upper ridge, bright stone bevel on inner shelves).
                        float topMat = mossy ? MAT_MOSS_CAP : MAT_STONE_BEVEL;
                        int topCol = mossy ? mossLipColor : bevelColor;
                        emitQuad(v,
                            ix0, iy1, zFront, ix1, iy1, zFront, x1, y1, zBevel, x0, y1, zBevel,
                            0f, 0.707f, 0.707f, topCol, topMat, seed);
                        // Top deep extruded surface (moss grass cap or sunlit stone top).
                        emitQuad(v,
                            x0, y1, zBevel, x1, y1, zBevel, x1, y1, zBack, x0, y1, zBack,
                            0f, 1f, 0f, mossy ? mossTopColor : 0xFFCFD4DA, mossy ? MAT_MOSS_CAP : MAT_STONE_BEVEL, seed);
                        if (mossy) {
                            // Subtle sculpted moss overhang lip on the upper front edge.
                            float lipY0 = iy1 - 0.16f;
                            float lipZ = zFront + 0.08f;
                            emitQuad(v,
                                ix0, lipY0, lipZ, ix1, lipY0, lipZ, ix1, iy1 + 0.04f, lipZ, ix0, iy1 + 0.04f, lipZ,
                                0f, 0.15f, 0.98f, mossLipColor, MAT_MOSS_CAP, seed);
                        }
                    }
                    if (!solidB) {
                        emitQuad(v,
                            x0, y0, zBevel, x1, y0, zBevel, ix1, iy0, zFront, ix0, iy0, zFront,
                            0f, -0.707f, 0.707f, 0xFF747B85, MAT_BASALT_SIDE, seed);
                        emitQuad(v,
                            x0, y0, zBack, x1, y0, zBack, x1, y0, zBevel, x0, y0, zBevel,
                            0f, -1f, 0f, bottomColor, MAT_BASALT_SIDE, seed);
                    }
                    if (!solidL) {
                        emitQuad(v,
                            x0, y0, zBevel, ix0, iy0, zFront, ix0, iy1, zFront, x0, y1, zBevel,
                            -0.707f, 0f, 0.707f, 0xFFA2A8B0, MAT_STONE_BEVEL, seed);
                        emitQuad(v,
                            x0, y0, zBack, x0, y0, zBevel, x0, y1, zBevel, x0, y1, zBack,
                            -1f, 0f, 0f, sideColor, MAT_BASALT_SIDE, seed);
                    }
                    if (!solidR) {
                        emitQuad(v,
                            ix1, iy0, zFront, x1, y0, zBevel, x1, y1, zBevel, ix1, iy1, zFront,
                            0.707f, 0f, 0.707f, 0xFFB6BCC4, MAT_STONE_BEVEL, seed);
                        emitQuad(v,
                            x1, y0, zBevel, x1, y0, zBack, x1, y1, zBack, x1, y1, zBevel,
                            1f, 0f, 0f, sideColor, MAT_BASALT_SIDE, seed);
                    }
                }
            }
            cursorX += cols * voxel + letterGap;
        }

        // 3. Sculpted 3D "JAVA EDITION" architectural plaque centered underneath.
        buildJavaEditionPlaque(v, baseY - 1.55f);

        int vertexCount = v.size() / FLOATS_PER_VERTEX;
        ByteBuffer buf = ByteBuffer.allocateDirect(vertexCount * BYTES_PER_VERTEX)
            .order(java.nio.ByteOrder.nativeOrder());
        for (int i = 0; i < v.size(); i += FLOATS_PER_VERTEX) {
            buf.putFloat(v.get(i));     // px
            buf.putFloat(v.get(i + 1)); // py
            buf.putFloat(v.get(i + 2)); // pz
            buf.putFloat(v.get(i + 3)); // nx
            buf.putFloat(v.get(i + 4)); // ny
            buf.putFloat(v.get(i + 5)); // nz
            buf.putInt(Float.floatToRawIntBits(v.get(i + 6))); // RGBA8 packed int
            buf.putFloat(v.get(i + 7)); // matId
            buf.putFloat(v.get(i + 8)); // seed
        }
        buf.flip();
        return new BuiltMesh(buf, vertexCount);
    }

    private static void buildJavaEditionPlaque(List<Float> v, float centerY) {
        float plaqueW = 24.0f;
        float plaqueH = 2.05f;
        float zFront = 0.25f;
        float zBack = -1.15f;
        float x0 = -plaqueW * 0.5f;
        float x1 = plaqueW * 0.5f;
        float y0 = centerY - plaqueH * 0.5f;
        float y1 = centerY + plaqueH * 0.5f;

        // Dark chiseled slate bar backing.
        int slateFront = 0xFF1D282C;
        int slateEdge = 0xFF10171A;
        int emeraldTrim = 0xFF76B446;

        emitQuad(v, x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront, 0, 0, 1, slateFront, MAT_PLAQUE, 9f);
        emitQuad(v, x0, y1, zFront, x1, y1, zFront, x1, y1, zBack, x0, y1, zBack, 0, 1, 0, emeraldTrim, MAT_PLAQUE, 9f);
        emitQuad(v, x0, y0, zBack, x1, y0, zBack, x1, y0, zFront, x0, y0, zFront, 0, -1, 0, slateEdge, MAT_PLAQUE, 9f);
        emitQuad(v, x0, y0, zBack, x0, y0, zFront, x0, y1, zFront, x0, y1, zBack, -1, 0, 0, emeraldTrim, MAT_PLAQUE, 9f);
        emitQuad(v, x1, y0, zFront, x1, y0, zBack, x1, y1, zBack, x1, y1, zFront, 1, 0, 0, emeraldTrim, MAT_PLAQUE, 9f);

        // Thin top/bottom emerald accent bevel strips on front face.
        float trim = 0.14f;
        float zTrim = zFront + 0.05f;
        emitQuad(v, x0, y1 - trim, zTrim, x1, y1 - trim, zTrim, x1, y1, zTrim, x0, y1, zTrim, 0, 0.3f, 0.95f, emeraldTrim, MAT_PLAQUE, 9f);
        emitQuad(v, x0, y0, zTrim, x1, y0, zTrim, x1, y0 + trim, zTrim, x0, y0 + trim, zTrim, 0, -0.3f, 0.95f, 0xFF426A28, MAT_PLAQUE, 9f);

        // Raised 3D pixel-sculpted "JAVA EDITION" glyphs centered on the plaque.
        int rows = PLAQUE_TEXT.length;
        int cols = PLAQUE_TEXT[0].length();
        float cell = 0.24f;
        float textW = cols * cell;
        float textH = rows * cell;
        float tx0 = -textW * 0.5f;
        float tyTop = centerY + textH * 0.5f;
        float gzFront = zFront + 0.22f;
        int letterFace = 0xFFF3F6EE;
        int letterSide = 0xFF8FA39A;

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (PLAQUE_TEXT[r].charAt(c) != '#') {
                    continue;
                }
                float gx0 = tx0 + c * cell;
                float gx1 = gx0 + cell;
                float gy1 = tyTop - r * cell;
                float gy0 = gy1 - cell;
                emitQuad(v, gx0, gy0, gzFront, gx1, gy0, gzFront, gx1, gy1, gzFront, gx0, gy1, gzFront,
                    0, 0, 1, letterFace, MAT_PLAQUE, 11f);
                emitQuad(v, gx0, gy1, gzFront, gx1, gy1, gzFront, gx1, gy1, zFront, gx0, gy1, zFront,
                    0, 1, 0, 0xFFFFFFFF, MAT_PLAQUE, 11f);
                emitQuad(v, gx0, gy0, zFront, gx1, gy0, zFront, gx1, gy0, gzFront, gx0, gy0, gzFront,
                    0, -1, 0, letterSide, MAT_PLAQUE, 11f);
            }
        }
    }

    private static boolean isSolid(String[] grid, int r, int c) {
        if (r < 0 || r >= grid.length || c < 0 || c >= grid[r].length()) {
            return false;
        }
        return grid[r].charAt(c) != ' ';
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
        // Pack ARGB -> ABGR little-endian RGBA8_UNORM for Vulkan vertex buffer.
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        float rgbaBits = Float.intBitsToFloat((a << 24) | (b << 16) | (g << 8) | r);

        // Two triangles: (0, 1, 2) and (0, 2, 3)
        pushVertex(v, x0, y0, z0, nx, ny, nz, rgbaBits, matId, seed);
        pushVertex(v, x1, y1, z1, nx, ny, nz, rgbaBits, matId, seed);
        pushVertex(v, x2, y2, z2, nx, ny, nz, rgbaBits, matId, seed);

        pushVertex(v, x0, y0, z0, nx, ny, nz, rgbaBits, matId, seed);
        pushVertex(v, x2, y2, z2, nx, ny, nz, rgbaBits, matId, seed);
        pushVertex(v, x3, y3, z3, nx, ny, nz, rgbaBits, matId, seed);
    }

    private static void pushVertex(
        List<Float> v,
        float x, float y, float z,
        float nx, float ny, float nz,
        float rgbaBits,
        float matId,
        float seed
    ) {
        v.add(x);
        v.add(y);
        v.add(z);
        v.add(nx);
        v.add(ny);
        v.add(nz);
        v.add(rgbaBits);
        v.add(matId);
        v.add(seed);
    }
}

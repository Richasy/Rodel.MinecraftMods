package io.github.richasy.rodel.ui.mc.hud.vitals;

import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaMeshBuilder;
import io.github.richasy.rodel.ui.screens.hud.HudVitalSprite;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Sculpts glossy injection-molded 3D voxel micro-relief meshes for every {@link HudVitalSprite},
 * sharing {@link io.github.richasy.rodel.ui.mc.render.diorama.DioramaPipelines}'s 44-byte vertex
 * format, studio key-light raytraced shadows, smooth 4-corner ambient occlusion, and ABS / metallic
 * / translucent crystal materials.
 */
public final class HudVitalsVoxelSculptor {
    private static final int GX = 11;
    private static final int GY = 11;
    private static final int GZ = 7;
    private static final float HALF_X = GX * 0.5f;
    private static final float HALF_Y = GY * 0.5f;
    private static final float HALF_Z = GZ * 0.5f;
    private static final int BYTES_PER_VERTEX = DioramaMeshBuilder.BYTES_PER_VERTEX;

    // Normalized studio key light matching WorldDioramaRenderer & rodel_diorama3d.fsh.
    private static final float SUN_LEN = (float) Math.sqrt(0.38 * 0.38 + 0.84 * 0.84 + 0.40 * 0.40);
    private static final float SUN_X = -0.38f / SUN_LEN;
    private static final float SUN_Y = 0.84f / SUN_LEN;
    private static final float SUN_Z = 0.40f / SUN_LEN;

    // Material classes matching rodel_diorama3d.fsh:
    private static final float MAT_ABS = 0f;
    private static final float MAT_WATER = 4f;
    private static final float MAT_EMISSIVE = 5f;
    private static final float MAT_METAL = 6f;
    private static final float MAT_PLINTH = 7f;
    private static final float PART_SMOOTH = 1f;

    // Canonical 9x9 silhouettes (row 0 = top y=9, row 8 = bottom y=1, col 0 = x=1 .. col 8 = x=9).
    private static final String[] HEART_MASK = {
        ".##...##.",
        "####.####",
        "#########",
        "#########",
        "#########",
        ".#######.",
        "..#####..",
        "...###...",
        "....#...."
    };

    private static final String[] ARMOR_MASK = {
        "###...###",
        "####.####",
        "#########",
        "#########",
        ".#######.",
        ".#######.",
        ".#######.",
        "..#####..",
        "...###..."
    };

    private static final String[] FOOD_MEAT_MASK = {
        "..###....",
        ".#####...",
        "#######..",
        "#######..",
        "######...",
        ".####....",
        ".........",
        ".........",
        "........."
    };

    private static final String[] FOOD_BONE_MASK = {
        ".........",
        ".........",
        ".........",
        ".........",
        ".........",
        ".....#...",
        "......##.",
        "......###",
        ".......#."
    };

    private static final String[] AIR_MASK = {
        "..####...",
        ".######..",
        "########.",
        "########.",
        "########.",
        "########.",
        ".######..",
        "..####...",
        "........."
    };

    private static final String[] COMPASS_RING_MASK = {
        "..#####..",
        ".#######.",
        "#########",
        "#########",
        "#########",
        "#########",
        "#########",
        ".#######.",
        "..#####.."
    };

    private static final String[] CLOUD_MASK = {
        ".........",
        "..###....",
        ".######..",
        "#########",
        "#########",
        ".#######.",
        ".........",
        ".........",
        "........."
    };

    public record BuiltVitalMesh(
        ByteBuffer opaqueData,
        int opaqueVertexCount,
        ByteBuffer translucentData,
        int translucentVertexCount
    ) {}

    private static final class VoxelCell {
        boolean filled;
        boolean translucent;
        int rgb24;
        float alpha = 1f;
        float matClass = MAT_ABS;
        float glow;
    }

    private static final class VertexWriter {
        private byte[] buf;
        private int pos;
        private int vertexCount;

        private VertexWriter(int initialVertices) {
            this.buf = new byte[Math.max(256, initialVertices) * BYTES_PER_VERTEX];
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

        VoxelCell[][][] grid = new VoxelCell[GX][GY][GZ];
        for (int x = 0; x < GX; x++) {
            for (int y = 0; y < GY; y++) {
                for (int z = 0; z < GZ; z++) {
                    grid[x][y][z] = new VoxelCell();
                }
            }
        }

        int socketRim = hc ? 0xFFFFFF : (light ? 0x7A8798 : 0x2F3B4A);
        int socketBowl = hc ? 0x101010 : (light ? 0x4E5B6C : 0x121922);

        switch (sprite) {
            case HEART_EMPTY -> sculptSocket(grid, HEART_MASK, socketRim, socketBowl, false);
            case HEART_BLINKING_EMPTY -> sculptSocket(grid, HEART_MASK, 0xF5F0E4, socketBowl, true);
            case HEART_FULL -> sculptHeart(grid, rgb24(hud.vitalHeart()), brighten(rgb24(hud.vitalHeart()), 1.24f), MAT_ABS, false, false, false, socketRim, socketBowl);
            case HEART_HALF -> sculptHeart(grid, rgb24(hud.vitalHeart()), brighten(rgb24(hud.vitalHeart()), 1.24f), MAT_ABS, true, false, false, socketRim, socketBowl);
            case HEART_FULL_FLASH -> sculptHeart(grid, brighten(rgb24(hud.vitalHeart()), 1.38f), 0xFFFBF2, MAT_EMISSIVE, false, false, true, socketRim, socketBowl);
            case HEART_HALF_FLASH -> sculptHeart(grid, brighten(rgb24(hud.vitalHeart()), 1.38f), 0xFFFBF2, MAT_EMISSIVE, true, false, true, socketRim, socketBowl);
            case HEART_HARDCORE_FULL -> sculptHeart(grid, rgb24(hud.vitalHeart()), brighten(rgb24(hud.vitalHeart()), 1.20f), MAT_ABS, false, true, false, socketRim, socketBowl);
            case HEART_HARDCORE_HALF -> sculptHeart(grid, rgb24(hud.vitalHeart()), brighten(rgb24(hud.vitalHeart()), 1.20f), MAT_ABS, true, true, false, socketRim, socketBowl);
            case HEART_ABSORPTION_FULL -> sculptHeart(grid, rgb24(hud.vitalAbsorption()), 0xFFF1A8, MAT_METAL, false, false, false, socketRim, socketBowl);
            case HEART_ABSORPTION_HALF -> sculptHeart(grid, rgb24(hud.vitalAbsorption()), 0xFFF1A8, MAT_METAL, true, false, false, socketRim, socketBowl);
            case HEART_POISON_FULL -> sculptHeart(grid, rgb24(hud.vitalPoison()), brighten(rgb24(hud.vitalPoison()), 1.28f), MAT_ABS, false, false, false, socketRim, socketBowl);
            case HEART_POISON_HALF -> sculptHeart(grid, rgb24(hud.vitalPoison()), brighten(rgb24(hud.vitalPoison()), 1.28f), MAT_ABS, true, false, false, socketRim, socketBowl);
            case HEART_WITHER_FULL -> sculptWitherHeart(grid, rgb24(hud.vitalWither()), false, socketRim, socketBowl);
            case HEART_WITHER_HALF -> sculptWitherHeart(grid, rgb24(hud.vitalWither()), true, socketRim, socketBowl);
            case HEART_FROZEN_FULL -> sculptFrozenHeart(grid, rgb24(hud.vitalFrozen()), false, socketRim, socketBowl);
            case HEART_FROZEN_HALF -> sculptFrozenHeart(grid, rgb24(hud.vitalFrozen()), true, socketRim, socketBowl);
            case HEART_MOUNT_FULL -> sculptMountHeart(grid, rgb24(hud.vitalMount()), false, socketRim, socketBowl);
            case HEART_MOUNT_HALF -> sculptMountHeart(grid, rgb24(hud.vitalMount()), true, socketRim, socketBowl);

            case ARMOR_EMPTY -> sculptSocket(grid, ARMOR_MASK, socketRim, socketBowl, false);
            case ARMOR_FULL -> sculptArmor(grid, rgb24(hud.vitalArmor()), false, socketRim, socketBowl);
            case ARMOR_HALF -> sculptArmor(grid, rgb24(hud.vitalArmor()), true, socketRim, socketBowl);

            case FOOD_EMPTY -> sculptFoodEmpty(grid, socketRim, socketBowl);
            case FOOD_FULL -> sculptFood(grid, rgb24(hud.vitalFood()), false, socketRim, socketBowl);
            case FOOD_HALF -> sculptFood(grid, rgb24(hud.vitalFood()), true, socketRim, socketBowl);
            case FOOD_HUNGER_FULL -> sculptFood(grid, rgb24(hud.vitalHunger()), false, socketRim, socketBowl);
            case FOOD_HUNGER_HALF -> sculptFood(grid, rgb24(hud.vitalHunger()), true, socketRim, socketBowl);

            case AIR_FULL -> sculptAirBubble(grid, rgb24(hud.vitalAir()));
            case AIR_POPPING -> sculptAirPopping(grid, rgb24(hud.vitalAir()));

            case TELEMETRY_COMPASS -> sculptCompassEmblem(grid, light, hc);
            case TELEMETRY_SUN -> sculptSunEmblem(grid, light, hc);
            case TELEMETRY_RAIN -> sculptRainEmblem(grid, rgb24(hud.vitalAir()), light, hc);
            case TELEMETRY_STORM -> sculptStormEmblem(grid, rgb24(hud.vitalAbsorption()), light, hc);
        }

        return emitMesh(grid);
    }

    private static void sculptSocket(
        VoxelCell[][][] grid,
        String[] mask,
        int rimRgb,
        int bowlRgb,
        boolean brightRim
    ) {
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(mask, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(mask, row, col);
                if (inner) {
                    setOpaque(grid, x, y, 1, bowlRgb, MAT_PLINTH, 0f);
                    setOpaque(grid, x, y, 2, bowlRgb, MAT_PLINTH, 0f);
                } else {
                    setOpaque(grid, x, y, 1, darken(rimRgb, 0.60f), MAT_PLINTH, 0f);
                    setOpaque(grid, x, y, 2, darken(rimRgb, 0.80f), MAT_PLINTH, 0f);
                    setOpaque(grid, x, y, 3, rimRgb, brightRim ? MAT_EMISSIVE : MAT_PLINTH, brightRim ? 0.28f : 0f);
                }
            }
        }
    }

    private static void sculptHeart(
        VoxelCell[][][] grid,
        int baseRgb,
        int crestRgb,
        float matClass,
        boolean half,
        boolean hardcore,
        boolean flashRim,
        int socketRim,
        int socketBowl
    ) {
        int plinthRgb = darken(baseRgb, 0.56f);
        int deepRgb = darken(baseRgb, 0.82f);
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(HEART_MASK, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(HEART_MASK, row, col);
                if (half && col >= 5) {
                    if (inner) {
                        setOpaque(grid, x, y, 1, socketBowl, MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, socketBowl, MAT_PLINTH, 0f);
                    } else {
                        setOpaque(grid, x, y, 1, darken(socketRim, 0.60f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, darken(socketRim, 0.80f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 3, flashRim ? 0xF5F0E4 : socketRim, flashRim ? MAT_EMISSIVE : MAT_PLINTH, 0f);
                    }
                    continue;
                }
                setOpaque(grid, x, y, 1, plinthRgb, matClass, 0f);
                setOpaque(grid, x, y, 2, deepRgb, matClass, 0f);
                setOpaque(grid, x, y, 3, (flashRim && !inner) ? 0xFFFBF2 : baseRgb, matClass, flashRim ? 0.22f : 0f);
                if (inner) {
                    setOpaque(grid, x, y, 4, baseRgb, matClass, 0f);
                }
            }
        }
        // Plump top-left glossy lobe specular catchlight.
        setOpaque(grid, 3, 8, 4, crestRgb, matClass, 0.14f);
        setOpaque(grid, 3, 7, 5, crestRgb, matClass, 0.20f);
        setOpaque(grid, 4, 7, 5, brighten(baseRgb, 1.14f), matClass, 0.10f);
        if (!half) {
            setOpaque(grid, 7, 7, 5, brighten(baseRgb, 1.10f), matClass, 0.06f);
        }

        if (hardcore) {
            // Menacing sculpted obsidian V-brow ridges echoing Minecraft's Hardcore heart emblem.
            int brow = 0x1D161E;
            setOpaque(grid, 3, 7, 5, brow, MAT_PLINTH, 0f);
            setOpaque(grid, 4, 6, 5, brow, MAT_PLINTH, 0f);
            if (!half) {
                setOpaque(grid, 6, 6, 5, brow, MAT_PLINTH, 0f);
                setOpaque(grid, 7, 7, 5, brow, MAT_PLINTH, 0f);
            }
        }
    }

    private static void sculptWitherHeart(
        VoxelCell[][][] grid,
        int baseRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        sculptHeart(grid, baseRgb, brighten(baseRgb, 1.25f), MAT_PLINTH, half, false, false, socketRim, socketBowl);
        // Sculpted pale ash fissure highlights so Wither hearts stay unmistakably readable in Dark mode.
        int ash = 0xA89CA4;
        setOpaque(grid, 3, 7, 5, ash, MAT_ABS, 0.10f);
        setOpaque(grid, 4, 5, 5, ash, MAT_ABS, 0.10f);
        if (!half) {
            setOpaque(grid, 6, 6, 5, ash, MAT_ABS, 0.10f);
        }
    }

    private static void sculptFrozenHeart(
        VoxelCell[][][] grid,
        int baseRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        int plinthRgb = darken(baseRgb, 0.58f);
        int coreRgb = darken(baseRgb, 0.82f);
        int frostShell = brighten(baseRgb, 1.26f);
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(HEART_MASK, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(HEART_MASK, row, col);
                if (half && col >= 5) {
                    if (inner) {
                        setOpaque(grid, x, y, 1, socketBowl, MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, socketBowl, MAT_PLINTH, 0f);
                    } else {
                        setOpaque(grid, x, y, 1, darken(socketRim, 0.60f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, darken(socketRim, 0.80f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 3, socketRim, MAT_PLINTH, 0f);
                    }
                    continue;
                }
                setOpaque(grid, x, y, 1, plinthRgb, MAT_ABS, 0f);
                setOpaque(grid, x, y, 2, coreRgb, MAT_ABS, 0f);
                setOpaque(grid, x, y, 3, baseRgb, MAT_ABS, 0.08f);
                if (inner) {
                    setTranslucent(grid, x, y, 4, frostShell, 0.82f, MAT_WATER);
                }
            }
        }
        setOpaque(grid, 3, 7, 5, 0xE8FAFF, MAT_EMISSIVE, 0.28f);
        if (!half) {
            setTranslucent(grid, 7, 7, 5, 0xCFF6FF, 0.80f, MAT_WATER);
        }
    }

    private static void sculptMountHeart(
        VoxelCell[][][] grid,
        int baseRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        sculptHeart(grid, baseRgb, brighten(baseRgb, 1.22f), MAT_ABS, half, false, false, socketRim, socketBowl);
        // Sculpted brass saddle stud at heart center.
        setOpaque(grid, 5, 5, 5, 0xF0D696, MAT_METAL, 0.14f);
    }

    private static void sculptArmor(
        VoxelCell[][][] grid,
        int baseRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        int plinthRgb = darken(baseRgb, 0.56f);
        int shadeRgb = darken(baseRgb, 0.78f);
        int keelRgb = brighten(baseRgb, 1.24f);
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(ARMOR_MASK, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(ARMOR_MASK, row, col);
                if (half && col >= 5) {
                    if (inner) {
                        setOpaque(grid, x, y, 1, socketBowl, MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, socketBowl, MAT_PLINTH, 0f);
                    } else {
                        setOpaque(grid, x, y, 1, darken(socketRim, 0.60f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, darken(socketRim, 0.80f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 3, socketRim, MAT_PLINTH, 0f);
                    }
                    continue;
                }
                setOpaque(grid, x, y, 1, plinthRgb, MAT_METAL, 0f);
                setOpaque(grid, x, y, 2, shadeRgb, MAT_METAL, 0f);
                setOpaque(grid, x, y, 3, baseRgb, MAT_METAL, 0f);
                if (inner || row <= 1) {
                    setOpaque(grid, x, y, 4, baseRgb, MAT_METAL, 0f);
                }
            }
        }
        // Architectural raised sternum ridge + sunlit left shoulder pauldron catchlight.
        for (int y = 3; y <= 7; y++) {
            setOpaque(grid, 5, y, 5, keelRgb, MAT_METAL, 0.14f);
        }
        setOpaque(grid, 2, 8, 5, keelRgb, MAT_METAL, 0.12f);
        if (!half) {
            setOpaque(grid, 8, 8, 5, baseRgb, MAT_METAL, 0.06f);
        }
    }

    private static void sculptFoodEmpty(VoxelCell[][][] grid, int socketRim, int socketBowl) {
        String[] combined = new String[9];
        for (int r = 0; r < 9; r++) {
            StringBuilder sb = new StringBuilder(9);
            for (int c = 0; c < 9; c++) {
                boolean set = isMaskSet(FOOD_MEAT_MASK, r, c) || isMaskSet(FOOD_BONE_MASK, r, c);
                sb.append(set ? '#' : '.');
            }
            combined[r] = sb.toString();
        }
        sculptSocket(grid, combined, socketRim, socketBowl, false);
    }

    private static void sculptFood(
        VoxelCell[][][] grid,
        int meatRgb,
        boolean half,
        int socketRim,
        int socketBowl
    ) {
        int plinthRgb = darken(meatRgb, 0.54f);
        int roastShade = darken(meatRgb, 0.74f);
        int glazeHighlight = brighten(meatRgb, 1.28f);
        int boneRgb = 0xEFE8DA;
        int boneShade = 0xC6BDAA;

        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                int x = col + 1;
                int y = 9 - row;
                boolean isMeat = isMaskSet(FOOD_MEAT_MASK, row, col);
                boolean isBone = isMaskSet(FOOD_BONE_MASK, row, col);
                if (!isMeat && !isBone) {
                    continue;
                }
                // Half-food keeps the right-hand / bone + lower-right haunch filled (matching right-to-left hunger fill)
                // while recessing the upper-left half into an architectural empty socket.
                if (half && col <= 3 && row <= 3) {
                    boolean inner = isInnerCell(FOOD_MEAT_MASK, row, col);
                    if (inner) {
                        setOpaque(grid, x, y, 1, socketBowl, MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, socketBowl, MAT_PLINTH, 0f);
                    } else {
                        setOpaque(grid, x, y, 1, darken(socketRim, 0.60f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 2, darken(socketRim, 0.80f), MAT_PLINTH, 0f);
                        setOpaque(grid, x, y, 3, socketRim, MAT_PLINTH, 0f);
                    }
                    continue;
                }
                if (isMeat) {
                    boolean inner = isInnerCell(FOOD_MEAT_MASK, row, col);
                    setOpaque(grid, x, y, 1, plinthRgb, MAT_ABS, 0f);
                    setOpaque(grid, x, y, 2, roastShade, MAT_ABS, 0f);
                    setOpaque(grid, x, y, 3, meatRgb, MAT_ABS, 0f);
                    if (inner) {
                        setOpaque(grid, x, y, 4, meatRgb, MAT_ABS, 0f);
                    }
                } else {
                    setOpaque(grid, x, y, 1, darken(boneShade, 0.76f), MAT_ABS, 0f);
                    setOpaque(grid, x, y, 2, boneShade, MAT_ABS, 0f);
                    setOpaque(grid, x, y, 3, boneRgb, MAT_ABS, 0f);
                }
            }
        }
        if (!half) {
            setOpaque(grid, 3, 7, 5, glazeHighlight, MAT_ABS, 0.14f);
            setOpaque(grid, 4, 7, 5, glazeHighlight, MAT_ABS, 0.14f);
            setOpaque(grid, 4, 6, 5, brighten(meatRgb, 1.16f), MAT_ABS, 0.10f);
        } else {
            setOpaque(grid, 5, 6, 5, glazeHighlight, MAT_ABS, 0.12f);
        }
    }

    private static void sculptAirBubble(VoxelCell[][][] grid, int airRgb) {
        int rimCyan = brighten(airRgb, 1.15f);
        int deepCyan = darken(airRgb, 0.78f);
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(AIR_MASK, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(AIR_MASK, row, col);
                if (!inner) {
                    // Crisp translucent crystal perimeter shell.
                    setTranslucent(grid, x, y, 1, darken(deepCyan, 0.74f), 0.86f, MAT_WATER);
                    setTranslucent(grid, x, y, 2, deepCyan, 0.88f, MAT_WATER);
                    setTranslucent(grid, x, y, 3, rimCyan, 0.90f, MAT_WATER);
                } else {
                    // Lighter hollow refracting dome interior.
                    setTranslucent(grid, x, y, 1, deepCyan, 0.48f, MAT_WATER);
                    setTranslucent(grid, x, y, 4, brighten(airRgb, 1.26f), 0.70f, MAT_WATER);
                }
            }
        }
        // Glossy white-cyan specular catchlight highlight cube on upper-left bubble dome.
        setOpaque(grid, 3, 7, 5, 0xF2FDFF, MAT_EMISSIVE, 0.28f);
        setOpaque(grid, 4, 7, 5, 0xD8F8FF, MAT_EMISSIVE, 0.20f);
        setOpaque(grid, 3, 6, 5, 0xD8F8FF, MAT_EMISSIVE, 0.20f);
    }

    private static void sculptAirPopping(VoxelCell[][][] grid, int airRgb) {
        int dropRgb = brighten(airRgb, 1.24f);
        int[][] drops = {
            {2, 8}, {8, 8}, {2, 2}, {8, 2},
            {5, 9}, {9, 5}, {5, 1}, {1, 5}
        };
        for (int[] d : drops) {
            setTranslucent(grid, d[0], d[1], 2, darken(dropRgb, 0.82f), 0.84f, MAT_WATER);
            setTranslucent(grid, d[0], d[1], 3, dropRgb, 0.88f, MAT_WATER);
            setTranslucent(grid, d[0], d[1], 4, 0xE8FAFF, 0.76f, MAT_WATER);
        }
        setOpaque(grid, 5, 5, 4, 0xF2FDFF, MAT_EMISSIVE, 0.28f);
    }

    private static void sculptCompassEmblem(VoxelCell[][][] grid, boolean light, boolean hc) {
        int bezelDark = hc ? 0xCCCCCC : (light ? 0x8F6B28 : 0x9C752A);
        int bezelBright = hc ? 0xFFFFFF : 0xE5BE67;
        int dialFace = hc ? 0x101010 : (light ? 0x263242 : 0x1A222E);
        int needleNorth = hc ? 0xFF4444 : 0xF04444;
        int needleSouth = hc ? 0xFFFFFF : 0xD7E1EE;
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(COMPASS_RING_MASK, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(COMPASS_RING_MASK, row, col);
                if (!inner) {
                    setOpaque(grid, x, y, 1, darken(bezelDark, 0.68f), MAT_METAL, 0f);
                    setOpaque(grid, x, y, 2, bezelDark, MAT_METAL, 0f);
                    setOpaque(grid, x, y, 3, bezelBright, MAT_METAL, 0.05f);
                    setOpaque(grid, x, y, 4, bezelBright, MAT_METAL, 0.08f);
                } else {
                    setOpaque(grid, x, y, 1, darken(dialFace, 0.72f), MAT_PLINTH, 0f);
                    setOpaque(grid, x, y, 2, dialFace, MAT_PLINTH, 0f);
                }
            }
        }
        setOpaque(grid, 5, 8, 3, bezelBright, MAT_METAL, 0.08f);
        setOpaque(grid, 5, 2, 3, bezelBright, MAT_METAL, 0.05f);
        setOpaque(grid, 2, 5, 3, bezelBright, MAT_METAL, 0.05f);
        setOpaque(grid, 8, 5, 3, bezelBright, MAT_METAL, 0.05f);
        int[][] north = {{6, 6}, {7, 7}, {6, 7}, {7, 6}};
        for (int[] p : north) {
            setOpaque(grid, p[0], p[1], 3, darken(needleNorth, 0.78f), MAT_ABS, 0f);
            setOpaque(grid, p[0], p[1], 4, needleNorth, MAT_EMISSIVE, 0.16f);
        }
        int[][] south = {{4, 4}, {3, 3}, {4, 3}, {3, 4}};
        for (int[] p : south) {
            setOpaque(grid, p[0], p[1], 3, darken(needleSouth, 0.78f), MAT_METAL, 0f);
            setOpaque(grid, p[0], p[1], 4, needleSouth, MAT_METAL, 0.06f);
        }
        setOpaque(grid, 5, 5, 3, bezelDark, MAT_METAL, 0f);
        setOpaque(grid, 5, 5, 4, bezelBright, MAT_METAL, 0.10f);
        setOpaque(grid, 5, 5, 5, 0xFFF5C4, MAT_EMISSIVE, 0.22f);
    }

    private static void sculptSunEmblem(VoxelCell[][][] grid, boolean light, boolean hc) {
        int rayRgb = hc ? 0xFFFF00 : (light ? 0xE59B1A : 0xF2B830);
        int coreRgb = hc ? 0xFFFF55 : 0xFFD95A;
        int crownRgb = 0xFFF6C2;
        int[][] rays = {
            {5, 9}, {5, 1}, {1, 5}, {9, 5},
            {2, 8}, {8, 8}, {2, 2}, {8, 2}
        };
        for (int[] r : rays) {
            setOpaque(grid, r[0], r[1], 2, darken(rayRgb, 0.72f), MAT_METAL, 0f);
            setOpaque(grid, r[0], r[1], 3, rayRgb, MAT_EMISSIVE, 0.16f);
        }
        for (int x = 3; x <= 7; x++) {
            for (int y = 3; y <= 7; y++) {
                boolean corner = (x == 3 || x == 7) && (y == 3 || y == 7);
                if (corner) {
                    continue;
                }
                setOpaque(grid, x, y, 1, darken(rayRgb, 0.58f), MAT_METAL, 0f);
                setOpaque(grid, x, y, 2, rayRgb, MAT_METAL, 0.06f);
                setOpaque(grid, x, y, 3, coreRgb, MAT_EMISSIVE, 0.18f);
                if (x >= 4 && x <= 6 && y >= 4 && y <= 6) {
                    setOpaque(grid, x, y, 4, coreRgb, MAT_EMISSIVE, 0.24f);
                }
            }
        }
        setOpaque(grid, 4, 6, 5, crownRgb, MAT_EMISSIVE, 0.30f);
        setOpaque(grid, 5, 6, 5, crownRgb, MAT_EMISSIVE, 0.26f);
        setOpaque(grid, 4, 5, 5, crownRgb, MAT_EMISSIVE, 0.26f);
    }

    private static void sculptRainEmblem(VoxelCell[][][] grid, int airRgb, boolean light, boolean hc) {
        int cloudTop = hc ? 0xFFFFFF : (light ? 0xDCE5F0 : 0xE6EEF8);
        int cloudMid = hc ? 0xCCCCCC : (light ? 0xA8B8CC : 0xB2C2D6);
        int cloudBase = hc ? 0x888888 : 0x7A8BA0;
        sculptCloudVolume(grid, cloudTop, cloudMid, cloudBase);
        int drop = hc ? 0x00FFFF : brighten(airRgb, 1.15f);
        int[][] drops = {{3, 2}, {3, 1}, {5, 3}, {5, 2}, {7, 2}, {7, 1}};
        for (int[] d : drops) {
            setTranslucent(grid, d[0], d[1], 2, darken(drop, 0.78f), 0.86f, MAT_WATER);
            setTranslucent(grid, d[0], d[1], 3, drop, 0.90f, MAT_WATER);
            setTranslucent(grid, d[0], d[1], 4, 0xE8FAFF, 0.78f, MAT_WATER);
        }
    }

    private static void sculptStormEmblem(VoxelCell[][][] grid, int boltGoldRgb, boolean light, boolean hc) {
        int cloudTop = hc ? 0xCCCCCC : (light ? 0x5B697D : 0x6A788C);
        int cloudMid = hc ? 0x888888 : 0x455264;
        int cloudBase = hc ? 0x444444 : 0x2A3442;
        sculptCloudVolume(grid, cloudTop, cloudMid, cloudBase);
        int bolt = hc ? 0xFFFF00 : brighten(boltGoldRgb, 1.12f);
        int[][] boltCells = {{6, 4}, {5, 4}, {5, 3}, {6, 3}, {6, 2}, {5, 2}, {4, 1}};
        for (int[] b : boltCells) {
            setOpaque(grid, b[0], b[1], 3, darken(bolt, 0.78f), MAT_METAL, 0.14f);
            setOpaque(grid, b[0], b[1], 4, bolt, MAT_EMISSIVE, 0.34f);
            setOpaque(grid, b[0], b[1], 5, 0xFFF7B8, MAT_EMISSIVE, 0.38f);
        }
    }

    private static void sculptCloudVolume(VoxelCell[][][] grid, int topRgb, int midRgb, int baseRgb) {
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 9; col++) {
                if (!isMaskSet(CLOUD_MASK, row, col)) {
                    continue;
                }
                int x = col + 1;
                int y = 9 - row;
                boolean inner = isInnerCell(CLOUD_MASK, row, col);
                int body = row <= 2 ? topRgb : (row >= 5 ? baseRgb : midRgb);
                setOpaque(grid, x, y, 1, darken(baseRgb, 0.72f), MAT_ABS, 0f);
                setOpaque(grid, x, y, 2, baseRgb, MAT_ABS, 0f);
                setOpaque(grid, x, y, 3, body, MAT_ABS, 0f);
                if (inner || row <= 3) {
                    setOpaque(grid, x, y, 4, row <= 3 ? topRgb : midRgb, MAT_ABS, 0.04f);
                }
            }
        }
        setOpaque(grid, 4, 7, 5, brighten(topRgb, 1.12f), MAT_ABS, 0.08f);
        setOpaque(grid, 5, 7, 5, brighten(topRgb, 1.10f), MAT_ABS, 0.08f);
    }

    private static BuiltVitalMesh emitMesh(VoxelCell[][][] grid) {
        VertexWriter opaque = new VertexWriter(1024);
        VertexWriter trans = new VertexWriter(512);

        for (int x = 0; x < GX; x++) {
            for (int y = 0; y < GY; y++) {
                for (int z = 0; z < GZ; z++) {
                    VoxelCell cell = grid[x][y][z];
                    if (!cell.filled) {
                        continue;
                    }
                    VertexWriter writer = cell.translucent ? trans : opaque;
                    float x0 = x - HALF_X;
                    float y0 = y - HALF_Y;
                    float z0 = z - HALF_Z;
                    float x1 = x0 + 1f;
                    float y1 = y0 + 1f;
                    float z1 = z0 + 1f;

                    // +Z front face (facing viewer)
                    if (shouldEmitFace(grid, x, y, z + 1, cell.translucent)) {
                        emitFace(grid, writer, cell, x, y, z, 0, 0, 1,
                            x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
                    }
                    // -Z back face
                    if (shouldEmitFace(grid, x, y, z - 1, cell.translucent)) {
                        emitFace(grid, writer, cell, x, y, z, 0, 0, -1,
                            x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
                    }
                    // +Y top face
                    if (shouldEmitFace(grid, x, y + 1, z, cell.translucent)) {
                        emitFace(grid, writer, cell, x, y, z, 0, 1, 0,
                            x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
                    }
                    // -Y bottom face
                    if (shouldEmitFace(grid, x, y - 1, z, cell.translucent)) {
                        emitFace(grid, writer, cell, x, y, z, 0, -1, 0,
                            x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
                    }
                    // +X right face
                    if (shouldEmitFace(grid, x + 1, y, z, cell.translucent)) {
                        emitFace(grid, writer, cell, x, y, z, 1, 0, 0,
                            x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
                    }
                    // -X left face
                    if (shouldEmitFace(grid, x - 1, y, z, cell.translucent)) {
                        emitFace(grid, writer, cell, x, y, z, -1, 0, 0,
                            x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
                    }
                }
            }
        }

        return new BuiltVitalMesh(
            opaque.toDirectBuffer(),
            opaque.vertexCount,
            trans.toDirectBuffer(),
            trans.vertexCount
        );
    }

    private static void emitFace(
        VoxelCell[][][] grid,
        VertexWriter writer,
        VoxelCell cell,
        int vx, int vy, int vz,
        int nx, int ny, int nz,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3
    ) {
        float sun = computeSunVisibility(grid, vx + nx * 0.52f + 0.5f, vy + ny * 0.52f + 0.5f, vz + nz * 0.52f + 0.5f);
        float a0 = cell.translucent ? cell.alpha : computeCornerAo(grid, vx, vy, vz, nx, ny, nz, x0, y0, z0);
        float a1 = cell.translucent ? cell.alpha : computeCornerAo(grid, vx, vy, vz, nx, ny, nz, x1, y1, z1);
        float a2 = cell.translucent ? cell.alpha : computeCornerAo(grid, vx, vy, vz, nx, ny, nz, x2, y2, z2);
        float a3 = cell.translucent ? cell.alpha : computeCornerAo(grid, vx, vy, vz, nx, ny, nz, x3, y3, z3);
        writer.quad(
            x0, y0, z0, a0, sun,
            x1, y1, z1, a1, sun,
            x2, y2, z2, a2, sun,
            x3, y3, z3, a3, sun,
            nx, ny, nz,
            cell.rgb24,
            cell.matClass,
            cell.glow,
            PART_SMOOTH
        );
    }

    private static float computeCornerAo(
        VoxelCell[][][] grid,
        int vx, int vy, int vz,
        int nx, int ny, int nz,
        float wx, float wy, float wz
    ) {
        int sx = (wx - (vx - HALF_X)) > 0.5f ? 1 : -1;
        int sy = (wy - (vy - HALF_Y)) > 0.5f ? 1 : -1;
        int sz = (wz - (vz - HALF_Z)) > 0.5f ? 1 : -1;

        int ax = vx + nx;
        int ay = vy + ny;
        int az = vz + nz;

        int occ = 0;
        if (nx != 0) {
            boolean s1 = isOpaque(grid, ax, ay + sy, az);
            boolean s2 = isOpaque(grid, ax, ay, az + sz);
            boolean c = isOpaque(grid, ax, ay + sy, az + sz);
            occ = (s1 && s2) ? 3 : ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0));
        } else if (ny != 0) {
            boolean s1 = isOpaque(grid, ax + sx, ay, az);
            boolean s2 = isOpaque(grid, ax, ay, az + sz);
            boolean c = isOpaque(grid, ax + sx, ay, az + sz);
            occ = (s1 && s2) ? 3 : ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0));
        } else {
            boolean s1 = isOpaque(grid, ax + sx, ay, az);
            boolean s2 = isOpaque(grid, ax, ay + sy, az);
            boolean c = isOpaque(grid, ax + sx, ay + sy, az);
            occ = (s1 && s2) ? 3 : ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0));
        }
        return switch (occ) {
            case 0 -> 1.00f;
            case 1 -> 0.86f;
            case 2 -> 0.72f;
            default -> 0.58f;
        };
    }

    private static float computeSunVisibility(VoxelCell[][][] grid, float ox, float oy, float oz) {
        for (int step = 1; step <= 10; step++) {
            float t = step * 0.48f;
            int gx = (int) Math.floor(ox + SUN_X * t);
            int gy = (int) Math.floor(oy + SUN_Y * t);
            int gz = (int) Math.floor(oz + SUN_Z * t);
            if (gx < 0 || gx >= GX || gy < 0 || gy >= GY || gz < 0 || gz >= GZ) {
                return 1.0f;
            }
            if (grid[gx][gy][gz].filled && !grid[gx][gy][gz].translucent) {
                return 0.42f;
            }
        }
        return 1.0f;
    }

    private static boolean shouldEmitFace(VoxelCell[][][] grid, int nx, int ny, int nz, boolean selfTrans) {
        if (nx < 0 || nx >= GX || ny < 0 || ny >= GY || nz < 0 || nz >= GZ) {
            return true;
        }
        VoxelCell other = grid[nx][ny][nz];
        if (!other.filled) {
            return true;
        }
        return !selfTrans && other.translucent;
    }

    private static boolean isOpaque(VoxelCell[][][] grid, int x, int y, int z) {
        if (x < 0 || x >= GX || y < 0 || y >= GY || z < 0 || z >= GZ) {
            return false;
        }
        VoxelCell c = grid[x][y][z];
        return c.filled && !c.translucent;
    }

    private static void setOpaque(VoxelCell[][][] grid, int x, int y, int z, int rgb24, float matClass, float glow) {
        if (x < 0 || x >= GX || y < 0 || y >= GY || z < 0 || z >= GZ) {
            return;
        }
        VoxelCell c = grid[x][y][z];
        c.filled = true;
        c.translucent = false;
        c.rgb24 = rgb24 & 0xFFFFFF;
        c.alpha = 1f;
        c.matClass = matClass;
        c.glow = glow;
    }

    private static void setTranslucent(VoxelCell[][][] grid, int x, int y, int z, int rgb24, float alpha, float matClass) {
        if (x < 0 || x >= GX || y < 0 || y >= GY || z < 0 || z >= GZ) {
            return;
        }
        VoxelCell c = grid[x][y][z];
        c.filled = true;
        c.translucent = true;
        c.rgb24 = rgb24 & 0xFFFFFF;
        c.alpha = alpha;
        c.matClass = matClass;
        c.glow = 0f;
    }

    private static boolean isMaskSet(String[] mask, int row, int col) {
        if (row < 0 || row >= mask.length || col < 0 || col >= mask[row].length()) {
            return false;
        }
        return mask[row].charAt(col) == '#';
    }

    private static boolean isInnerCell(String[] mask, int row, int col) {
        return isMaskSet(mask, row - 1, col)
            && isMaskSet(mask, row + 1, col)
            && isMaskSet(mask, row, col - 1)
            && isMaskSet(mask, row, col + 1);
    }

    private static int rgb24(int argb) {
        return argb & 0x00FFFFFF;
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

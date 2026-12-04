package io.github.richasy.seemore.core.mesh;

/**
 * 8-byte (64-bit) axis-aligned greedy voxel quad uploaded directly into SeeMore's Vulkan SSBO Arena.
 *
 * <p>Bit layout (LSB to MSB, matching GLSL {@code uvec2} / {@code uint64_t} unpacking):
 * <ul>
 *   <li>Word 0, bits 0..4 (5 bits): local X origin inside 32x32x32 section ({@code 0..31}).</li>
 *   <li>Word 0, bits 5..9 (5 bits): local Y origin inside 32x32x32 section ({@code 0..31}).</li>
 *   <li>Word 0, bits 10..14 (5 bits): local Z origin inside 32x32x32 section ({@code 0..31}).</li>
 *   <li>Word 0, bits 15..19 (5 bits): greedy width minus 1 ({@code 0..31} -> {@code 1..32} voxels).</li>
 *   <li>Word 0, bits 20..24 (5 bits): greedy height minus 1 ({@code 0..31} -> {@code 1..32} voxels).</li>
 *   <li>Word 0, bits 25..27 (3 bits): cardinal face direction ({@code 0=+Y, 1=-Y, 2=+Z, 3=-Z, 4=+X, 5=-X}).</li>
 *   <li>Word 0, bits 28..31 (4 bits): packed sky light ({@code 0..15}).</li>
 *   <li>Word 1, bits 0..3 (4 bits): packed block light ({@code 0..15}).</li>
 *   <li>Word 1, bits 4..23 (20 bits): GPU material-palette index ({@code 0..1048575}, encoding shaded albedo, texture atlas reference, biome tint, and emissive parameters).</li>
 *   <li>Word 1, bits 24..31 (8 bits): per-quad shading flags (ambient occlusion bits, fluid/cutout/foliage markers).</li>
 * </ul>
 *
 * <p>At 8 bytes per greedy quad, 1,000,000 live quads occupy just 7.63 MiB of device-local VRAM.
 */
public final class PackedQuad {
    public static final int BYTES = Long.BYTES;

    public static final int FACE_POS_Y = 0;
    public static final int FACE_NEG_Y = 1;
    public static final int FACE_POS_Z = 2;
    public static final int FACE_NEG_Z = 3;
    public static final int FACE_POS_X = 4;
    public static final int FACE_NEG_X = 5;
    public static final int FACE_COUNT = 6;

    private static final long POS_MASK = 0x1FL;
    private static final long FACE_MASK = 0x7L;
    private static final long NIBBLE_MASK = 0xFL;
    private static final long MATERIAL_MASK = 0xF_FFFFL;
    private static final long FLAGS_MASK = 0xFFL;

    private static final int Y_SHIFT = 5;
    private static final int Z_SHIFT = 10;
    private static final int WIDTH_SHIFT = 15;
    private static final int HEIGHT_SHIFT = 20;
    private static final int FACE_SHIFT = 25;
    private static final int SKY_LIGHT_SHIFT = 28;
    private static final int BLOCK_LIGHT_SHIFT = 32;
    private static final int MATERIAL_SHIFT = 36;
    private static final int FLAGS_SHIFT = 56;

    private PackedQuad() {
    }

    public static long pack(
            int x,
            int y,
            int z,
            int width,
            int height,
            int faceDir,
            int skyLight,
            int blockLight,
            int materialId,
            int shadingFlags) {
        if ((x | y | z) < 0 || x > 31 || y > 31 || z > 31) {
            throw new IllegalArgumentException("Local coords out of [0..31]: (" + x + "," + y + "," + z + ")");
        }
        if (width < 1 || width > 32 || height < 1 || height > 32) {
            throw new IllegalArgumentException("Quad dimensions out of [1..32]: " + width + "x" + height);
        }
        if (faceDir < 0 || faceDir >= FACE_COUNT) {
            throw new IllegalArgumentException("faceDir out of [0..5]: " + faceDir);
        }
        return (x & POS_MASK)
                | ((y & POS_MASK) << Y_SHIFT)
                | ((z & POS_MASK) << Z_SHIFT)
                | (((width - 1) & POS_MASK) << WIDTH_SHIFT)
                | (((height - 1) & POS_MASK) << HEIGHT_SHIFT)
                | ((faceDir & FACE_MASK) << FACE_SHIFT)
                | ((skyLight & NIBBLE_MASK) << SKY_LIGHT_SHIFT)
                | ((blockLight & NIBBLE_MASK) << BLOCK_LIGHT_SHIFT)
                | ((materialId & MATERIAL_MASK) << MATERIAL_SHIFT)
                | ((shadingFlags & FLAGS_MASK) << FLAGS_SHIFT);
    }

    public static int x(long quad) {
        return (int) (quad & POS_MASK);
    }

    public static int y(long quad) {
        return (int) ((quad >>> Y_SHIFT) & POS_MASK);
    }

    public static int z(long quad) {
        return (int) ((quad >>> Z_SHIFT) & POS_MASK);
    }

    public static int width(long quad) {
        return (int) ((quad >>> WIDTH_SHIFT) & POS_MASK) + 1;
    }

    public static int height(long quad) {
        return (int) ((quad >>> HEIGHT_SHIFT) & POS_MASK) + 1;
    }

    public static int faceDir(long quad) {
        return (int) ((quad >>> FACE_SHIFT) & FACE_MASK);
    }

    public static int skyLight(long quad) {
        return (int) ((quad >>> SKY_LIGHT_SHIFT) & NIBBLE_MASK);
    }

    public static int blockLight(long quad) {
        return (int) ((quad >>> BLOCK_LIGHT_SHIFT) & NIBBLE_MASK);
    }

    public static int materialId(long quad) {
        return (int) ((quad >>> MATERIAL_SHIFT) & MATERIAL_MASK);
    }

    public static int shadingFlags(long quad) {
        return (int) ((quad >>> FLAGS_SHIFT) & FLAGS_MASK);
    }

    public static int lowWord(long quad) {
        return (int) quad;
    }

    public static int highWord(long quad) {
        return (int) (quad >>> 32);
    }
}

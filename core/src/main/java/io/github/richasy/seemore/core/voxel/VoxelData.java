package io.github.richasy.seemore.core.voxel;

/**
 * Allocation-free 64-bit packed voxel atom stored inside off-heap 32x32x32 LOD sections.
 *
 * <p>Bit layout (LSB to MSB):
 * <ul>
 *   <li>Bits 0..23 (24 bits): global palette state ID ({@code 0} = air, up to 16,777,215 block states).</li>
 *   <li>Bits 24..39 (16 bits): global biome ID (up to 65,535 biomes).</li>
 *   <li>Bits 40..43 (4 bits): sky light ({@code 0..15}).</li>
 *   <li>Bits 44..47 (4 bits): block light ({@code 0..15}).</li>
 *   <li>Bits 48..51 (4 bits): material classification flags ({@link #FLAG_OPAQUE}, {@link #FLAG_TRANSLUCENT}, {@link #FLAG_CUTOUT}, {@link #FLAG_FLUID}).</li>
 *   <li>Bits 52..55 (4 bits): sub-voxel occupancy / density nibble ({@code 0..15}) for crisp MIP aggregation.</li>
 *   <li>Bits 56..63 (8 bits): reserved metadata (emissive / foliage tint / waterlogged hints).</li>
 * </ul>
 *
 * <p>{@link #AIR} is guaranteed to be {@code 0L}, so zero-initialized off-heap {@link java.lang.foreign.MemorySegment}
 * allocations immediately represent empty sections.
 */
public final class VoxelData {
    public static final long AIR = 0L;

    public static final int FLAG_OPAQUE = 1;
    public static final int FLAG_TRANSLUCENT = 1 << 1;
    public static final int FLAG_CUTOUT = 1 << 2;
    public static final int FLAG_FLUID = 1 << 3;

    private static final long STATE_MASK = 0xFF_FFFFL;
    private static final long BIOME_MASK = 0xFFFFL;
    private static final long NIBBLE_MASK = 0xFL;
    private static final long BYTE_MASK = 0xFFL;

    private static final int BIOME_SHIFT = 24;
    private static final int SKY_LIGHT_SHIFT = 40;
    private static final int BLOCK_LIGHT_SHIFT = 44;
    private static final int FLAGS_SHIFT = 48;
    private static final int OCCUPANCY_SHIFT = 52;
    private static final int META_SHIFT = 56;

    private VoxelData() {
    }

    public static long pack(
            int stateId,
            int biomeId,
            int skyLight,
            int blockLight,
            int flags,
            int occupancy,
            int metadata) {
        return (stateId & STATE_MASK)
                | ((biomeId & BIOME_MASK) << BIOME_SHIFT)
                | ((skyLight & NIBBLE_MASK) << SKY_LIGHT_SHIFT)
                | ((blockLight & NIBBLE_MASK) << BLOCK_LIGHT_SHIFT)
                | ((flags & NIBBLE_MASK) << FLAGS_SHIFT)
                | ((occupancy & NIBBLE_MASK) << OCCUPANCY_SHIFT)
                | ((metadata & BYTE_MASK) << META_SHIFT);
    }

    public static boolean isAir(long voxel) {
        return (voxel & STATE_MASK) == 0L;
    }

    public static int stateId(long voxel) {
        return (int) (voxel & STATE_MASK);
    }

    public static int biomeId(long voxel) {
        return (int) ((voxel >>> BIOME_SHIFT) & BIOME_MASK);
    }

    public static int skyLight(long voxel) {
        return (int) ((voxel >>> SKY_LIGHT_SHIFT) & NIBBLE_MASK);
    }

    public static int blockLight(long voxel) {
        return (int) ((voxel >>> BLOCK_LIGHT_SHIFT) & NIBBLE_MASK);
    }

    public static int flags(long voxel) {
        return (int) ((voxel >>> FLAGS_SHIFT) & NIBBLE_MASK);
    }

    public static int occupancy(long voxel) {
        return (int) ((voxel >>> OCCUPANCY_SHIFT) & NIBBLE_MASK);
    }

    public static int metadata(long voxel) {
        return (int) ((voxel >>> META_SHIFT) & BYTE_MASK);
    }

    public static boolean isOpaque(long voxel) {
        return (flags(voxel) & FLAG_OPAQUE) != 0;
    }

    public static boolean isTranslucent(long voxel) {
        return (flags(voxel) & FLAG_TRANSLUCENT) != 0;
    }

    public static boolean isFluid(long voxel) {
        return (flags(voxel) & FLAG_FLUID) != 0;
    }
}

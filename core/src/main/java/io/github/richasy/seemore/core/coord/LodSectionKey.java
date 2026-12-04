package io.github.richasy.seemore.core.coord;

/**
 * Allocation-free 64-bit spatial key addressing a 32x32x32 voxel LOD section across levels 0..5.
 *
 * <p>Bit layout (MSB to LSB):
 * <ul>
 *   <li>Bits 60..63 (4 bits): unsigned LOD level ({@code 0..5}; level {@code L} has voxel size {@code 1 << L} blocks and spans {@code 32 << L} blocks per axis).</li>
 *   <li>Bits 48..59 (12 bits): signed section Y coordinate ({@code -2048..+2047}, covering {@code [-65536, +65535]} blocks at L0).</li>
 *   <li>Bits 24..47 (24 bits): signed section Z coordinate ({@code -8388608..+8388607}).</li>
 *   <li>Bits 0..23 (24 bits): signed section X coordinate ({@code -8388608..+8388607}).</li>
 * </ul>
 */
public final class LodSectionKey {
    public static final int SECTION_SIZE = 32;
    public static final int SECTION_SHIFT = 5;
    public static final int MIN_LOD = 0;
    public static final int MAX_LOD = 5;
    public static final int LOD_COUNT = MAX_LOD - MIN_LOD + 1;

    private static final int X_BITS = 24;
    private static final int Z_BITS = 24;
    private static final int Y_BITS = 12;
    private static final int LOD_BITS = 4;

    private static final int Z_SHIFT = X_BITS;
    private static final int Y_SHIFT = X_BITS + Z_BITS;
    private static final int LOD_SHIFT = X_BITS + Z_BITS + Y_BITS;

    private static final long X_MASK = (1L << X_BITS) - 1L;
    private static final long Z_MASK = (1L << Z_BITS) - 1L;
    private static final long Y_MASK = (1L << Y_BITS) - 1L;
    private static final long LOD_MASK = (1L << LOD_BITS) - 1L;

    public static final int MIN_XZ = -(1 << (X_BITS - 1));
    public static final int MAX_XZ = (1 << (X_BITS - 1)) - 1;
    public static final int MIN_Y = -(1 << (Y_BITS - 1));
    public static final int MAX_Y = (1 << (Y_BITS - 1)) - 1;

    private LodSectionKey() {
    }

    /**
     * Packs a LOD level and signed 3D section coordinates into a 64-bit key.
     */
    public static long pack(int lodLevel, int sectionX, int sectionY, int sectionZ) {
        if (lodLevel < MIN_LOD || lodLevel > MAX_LOD) {
            throw new IllegalArgumentException("lodLevel out of range [0..5]: " + lodLevel);
        }
        if (sectionX < MIN_XZ || sectionX > MAX_XZ) {
            throw new IllegalArgumentException("sectionX out of 24-bit signed range: " + sectionX);
        }
        if (sectionY < MIN_Y || sectionY > MAX_Y) {
            throw new IllegalArgumentException("sectionY out of 12-bit signed range: " + sectionY);
        }
        if (sectionZ < MIN_XZ || sectionZ > MAX_XZ) {
            throw new IllegalArgumentException("sectionZ out of 24-bit signed range: " + sectionZ);
        }
        return ((lodLevel & LOD_MASK) << LOD_SHIFT)
                | ((sectionY & Y_MASK) << Y_SHIFT)
                | ((sectionZ & Z_MASK) << Z_SHIFT)
                | (sectionX & X_MASK);
    }

    public static int lodLevel(long key) {
        return (int) ((key >>> LOD_SHIFT) & LOD_MASK);
    }

    public static int sectionX(long key) {
        return (int) ((key << (64 - X_BITS)) >> (64 - X_BITS));
    }

    public static int sectionZ(long key) {
        return (int) ((key << (64 - Z_SHIFT - Z_BITS)) >> (64 - Z_BITS));
    }

    public static int sectionY(long key) {
        return (int) ((key << (64 - Y_SHIFT - Y_BITS)) >> (64 - Y_BITS));
    }

    /**
     * Returns the parent section key at {@code lodLevel + 1}.
     */
    public static long parentKey(long key) {
        int lod = lodLevel(key);
        if (lod >= MAX_LOD) {
            throw new IllegalArgumentException("Cannot compute parent of MAX_LOD section");
        }
        return pack(lod + 1, sectionX(key) >> 1, sectionY(key) >> 1, sectionZ(key) >> 1);
    }

    /**
     * Returns the voxel width in world blocks for a given LOD level ({@code 1 << lodLevel}).
     */
    public static int voxelSizeBlocks(int lodLevel) {
        return 1 << lodLevel;
    }

    /**
     * Returns the section span in world blocks along one axis ({@code 32 << lodLevel}).
     */
    public static int sectionSpanBlocks(int lodLevel) {
        return SECTION_SIZE << lodLevel;
    }

    /**
     * Computes the world-space minimum block coordinate along one axis for a section coordinate.
     */
    public static int sectionToBlockOrigin(int lodLevel, int sectionCoord) {
        return sectionCoord << (SECTION_SHIFT + lodLevel);
    }

    /**
     * Computes the section coordinate along one axis containing a given world block coordinate.
     */
    public static int blockToSectionCoord(int lodLevel, int blockCoord) {
        return blockCoord >> (SECTION_SHIFT + lodLevel);
    }

    public static String format(long key) {
        return "L" + lodLevel(key) + "(" + sectionX(key) + "," + sectionY(key) + "," + sectionZ(key) + ")";
    }
}

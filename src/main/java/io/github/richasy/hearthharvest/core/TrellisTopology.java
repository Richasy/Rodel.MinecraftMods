package io.github.richasy.hearthharvest.core;

/**
 * Pure topology and vine-climbing rules for the single-block Wooden Trellis supporting posts,
 * lattice walls, intersections, overhead vineyard arches/canopies, and shear-trimming stops.
 */
public final class TrellisTopology {
    public static final int MAX_VERTICAL_CLIMB = 4;
    public static final int MAX_CANOPY_REACH = 3;

    /** Visual and structural geometry resolved automatically from neighboring trellis blocks. */
    public enum TrellisShape {
        POST,
        WALL_X,
        WALL_Z,
        CROSS,
        CANOPY
    }

    private TrellisTopology() {}

    /**
     * Resolves a trellis block's structural form from its horizontal trellis neighbors and vertical
     * support below. Horizontally bridged segments with air beneath automatically become overhead
     * pergola {@link TrellisShape#CANOPY} beams.
     */
    public static TrellisShape resolveShape(
        boolean connectNorth,
        boolean connectSouth,
        boolean connectEast,
        boolean connectWest,
        boolean hasSolidSupportBelow,
        boolean hasTrellisBelow
    ) {
        boolean hasX = connectEast || connectWest;
        boolean hasZ = connectNorth || connectSouth;
        boolean hasHorizontal = hasX || hasZ;
        if (!hasSolidSupportBelow && !hasTrellisBelow && hasHorizontal) {
            return TrellisShape.CANOPY;
        }
        if (hasX && hasZ) {
            return TrellisShape.CROSS;
        }
        if (hasX) {
            return TrellisShape.WALL_X;
        }
        if (hasZ) {
            return TrellisShape.WALL_Z;
        }
        return TrellisShape.POST;
    }

    /** Returns true when a vine may climb upward onto an empty trellis directly above. */
    public static boolean canClimbUp(int verticalVineHeight, boolean trimmed) {
        return !trimmed && verticalVineHeight > 0 && verticalVineHeight < MAX_VERTICAL_CLIMB;
    }

    /** Returns true when a vine may spread horizontally across an empty overhead canopy segment. */
    public static boolean canSpreadAcrossCanopy(int distanceFromVerticalStem, boolean trimmed) {
        return !trimmed && distanceFromVerticalStem >= 0 && distanceFromVerticalStem < MAX_CANOPY_REACH;
    }
}

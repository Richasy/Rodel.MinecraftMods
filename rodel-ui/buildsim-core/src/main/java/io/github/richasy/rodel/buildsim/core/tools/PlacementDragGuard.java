package io.github.richasy.rodel.buildsim.core.tools;

/**
 * Pure-Java ergonomic guardrails preventing accidental multi-block placement or erasure during
 * light clicks—especially when the modeling camera views roof eaves or slabs at shallow grazing
 * angles nearly parallel to the horizontal build plane.
 */
public final class PlacementDragGuard {
    /** Minimum pointer travel (GUI pixels) before a press upgrades into continuous flat drag. */
    public static final double DRAG_ACTIVATION_DISTANCE_PX = 14.0;
    /** Minimum button hold time (ms) before continuous flat drag can activate. */
    public static final long DRAG_ACTIVATION_HOLD_MS = 140L;
    /** Minimum |ray.dir.y| (~12.7 degrees) required for safe horizontal plane projection. */
    public static final double MIN_PLANE_RAY_ABS_Y = 0.22;
    /** Maximum single-update Chebyshev step along a drag line to stop grazing ray leaps. */
    public static final int MAX_DRAG_STEP_CELLS = 8;
    /** Pointer travel (GUI pixels) above which an RMB press becomes camera look/pan instead of click. */
    public static final double RIGHT_CLICK_DRAG_THRESHOLD_PX = 6.0;

    private PlacementDragGuard() {}

    public static boolean isSafePlaneRay(double rayDirY) {
        return Double.isFinite(rayDirY) && Math.abs(rayDirY) >= MIN_PLANE_RAY_ABS_Y;
    }

    public static boolean shouldActivateContinuousDrag(
        double dx,
        double dy,
        long elapsedMs,
        double rayDirY
    ) {
        if (elapsedMs < DRAG_ACTIVATION_HOLD_MS || !isSafePlaneRay(rayDirY)) {
            return false;
        }
        double distSq = dx * dx + dy * dy;
        return Double.isFinite(distSq) && distSq >= (DRAG_ACTIVATION_DISTANCE_PX * DRAG_ACTIVATION_DISTANCE_PX);
    }

    public static boolean exceedsRightClickThreshold(double dx, double dy) {
        double distSq = dx * dx + dy * dy;
        return Double.isFinite(distSq) && distSq > (RIGHT_CLICK_DRAG_THRESHOLD_PX * RIGHT_CLICK_DRAG_THRESHOLD_PX);
    }

    public static double anchorDragPlaneY(double clickY, int targetBlockY) {
        if (!Double.isFinite(clickY)) {
            return targetBlockY + 0.5;
        }
        return Math.max((double) targetBlockY, Math.min(targetBlockY + 1.0, clickY));
    }

    public static boolean isWithinStepLimit(int fromX, int fromZ, int targetX, int targetZ) {
        int step = Math.max(Math.abs(targetX - fromX), Math.abs(targetZ - fromZ));
        return step <= MAX_DRAG_STEP_CELLS;
    }
}

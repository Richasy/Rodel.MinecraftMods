package io.github.richasy.rodel.worldmap.ui;

import java.util.Arrays;

/**
 * Pure-Java vertical terrain anchoring and airborne player framing math shared by both the live
 * corner 3D miniature medallion and the fullscreen interactive 3D World Map.
 *
 * <p>Keeps 3D terrain seated solidly on the sculpted medallion plinth and centered in the
 * fullscreen camera frustum regardless of player flight altitude, steep cliffs, or deep valleys.
 */
public final class WorldMapElevationMath {
    private static final double PLINTH_VISIBLE_DEPTH = 4.0;
    private static final double MEDALLION_MAX_HEADROOM = 12.0;
    private static final float MEDALLION_MIN_FOOT_REL_Y = -4.5f;
    private static final float MEDALLION_MAX_FIGURE_REL_Y = 11.5f;
    private static final double MINIMAP_AIRBORNE_THRESHOLD = 1.25;
    private static final float MINIMAP_MAX_EXTRA_HOVER = 6.5f;
    private static final double MINIMAP_HOVER_SCALE = 18.0;
    private static final double FULLSCREEN_AIRBORNE_THRESHOLD = 1.5;
    private static final double SNAP_DISTANCE_BLOCKS = 48.0;

    /**
     * Computed relative vertical placement for the 3D player minifigure and its optional vertical
     * altitude drop-line back to the terrain directly beneath the player.
     */
    public record PlayerVerticalPose(float figureRelY, float groundRelY, boolean showTether) {}

    private WorldMapElevationMath() {}

    /**
     * Computes the target world-space Y anchor for the 3D minimap medallion from sampled terrain
     * surface top heights ({@code blockY + 1}) within the medallion footprint.
     *
     * <p>The returned anchor is anchored to actual terrain rather than raw {@code playerY}, so
     * flying high in Creative mode never drops terrain below the medallion plinth clip plane.
     */
    public static double computeMedallionAnchorY(
        int[] surfaceTopYs,
        int count,
        double playerGroundTopY,
        boolean hasPlayerGround,
        boolean cutaway,
        int sliceY,
        double playerY
    ) {
        if (count <= 0) {
            return cutaway ? Math.min(playerY, sliceY - 3.0) : playerY;
        }
        int[] sorted = Arrays.copyOf(surfaceTopYs, count);
        Arrays.sort(sorted);
        double p05 = percentileSorted(sorted, 0.05);
        double p50 = percentileSorted(sorted, 0.50);
        double p90 = percentileSorted(sorted, 0.90);

        double base = hasPlayerGround ? (0.65 * p50 + 0.35 * playerGroundTopY) : p50;
        // When local valleys dip below the medallion tray while hilltops still have headroom,
        // gently lower the anchor so the entire slope sits cleanly inside the sculpted frame.
        if (p05 < base - PLINTH_VISIBLE_DEPTH) {
            double lowered = Math.max(p05 + PLINTH_VISIBLE_DEPTH, p90 - MEDALLION_MAX_HEADROOM);
            if (lowered < base) {
                base = lowered;
            }
        }
        if (cutaway) {
            // In cutaway mode never lift the anchor above the slice ceiling lip.
            return Math.min(base, sliceY - 1.5);
        }
        return base;
    }

    /**
     * Computes the target world-space Y camera focus for the fullscreen 3D World Map from local
     * terrain around the horizontal focus point {@code (focusX, focusZ)}.
     */
    public static double computeFullscreenFocusY(
        int[] surfaceTopYs,
        int count,
        double centerSurfaceTopY,
        boolean hasCenterSurface,
        boolean cutaway,
        int sliceY,
        double fallbackY
    ) {
        if (count <= 0) {
            return cutaway ? Math.min(fallbackY, sliceY - 2.0) : fallbackY;
        }
        int[] sorted = Arrays.copyOf(surfaceTopYs, count);
        Arrays.sort(sorted);
        double median = percentileSorted(sorted, 0.50);
        double focus = hasCenterSurface ? (0.55 * median + 0.45 * centerSurfaceTopY) : median;
        return cutaway ? Math.min(focus, sliceY - 1.5) : focus;
    }

    /**
     * Resolves the 3D minifigure's vertical position inside the corner minimap medallion.
     *
     * <p>Grounded players stand directly on the terrain surface; airborne/flying players hover
     * smoothly above the ground (and clear any tree canopy below) using a soft asymptotic curve
     * paired with a vertical altitude tether down to their exact ground footprint.
     */
    public static PlayerVerticalPose computeMinimapPlayerDisplay(
        double playerY,
        double playerGroundTopY,
        double playerVisualTopY,
        boolean hasPlayerGround,
        double anchorY
    ) {
        float rawRelY = (float) (playerY - anchorY);
        if (!hasPlayerGround) {
            float clamped = clamp(rawRelY, MEDALLION_MIN_FOOT_REL_Y, MEDALLION_MAX_FIGURE_REL_Y);
            return new PlayerVerticalPose(clamped, clamped, false);
        }
        float groundRelY = clamp((float) (playerGroundTopY - anchorY), MEDALLION_MIN_FOOT_REL_Y, 10.5f);
        double altitude = playerY - playerGroundTopY;
        if (altitude <= MINIMAP_AIRBORNE_THRESHOLD) {
            float figureRelY = clamp(rawRelY, Math.max(MEDALLION_MIN_FOOT_REL_Y, groundRelY - 0.5f), MEDALLION_MAX_FIGURE_REL_Y);
            return new PlayerVerticalPose(figureRelY, groundRelY, false);
        }
        double excess = altitude - MINIMAP_AIRBORNE_THRESHOLD;
        float hover = (float) (MINIMAP_AIRBORNE_THRESHOLD + MINIMAP_MAX_EXTRA_HOVER * (1.0 - Math.exp(-excess / MINIMAP_HOVER_SCALE)));
        float figureRelY = groundRelY + hover;
        if (playerVisualTopY > playerGroundTopY && playerY >= playerVisualTopY - 0.25) {
            float canopyClear = Math.min(10.5f, (float) (playerVisualTopY - anchorY) + 0.55f);
            if (canopyClear > figureRelY) {
                figureRelY = canopyClear;
            }
        }
        figureRelY = clamp(figureRelY, Math.min(MEDALLION_MAX_FIGURE_REL_Y, groundRelY + 1.25f), MEDALLION_MAX_FIGURE_REL_Y);
        boolean showTether = (figureRelY - groundRelY) > 1.15f;
        return new PlayerVerticalPose(figureRelY, groundRelY, showTether);
    }

    /**
     * Resolves the 3D minifigure's vertical position inside the fullscreen 3D World Map so flying
     * players remain visually connected to the terrain below across all zoom levels.
     */
    public static PlayerVerticalPose computeFullscreenPlayerDisplay(
        double playerY,
        double playerGroundTopY,
        boolean hasPlayerGround,
        double focusY,
        float zoomBlocks
    ) {
        float rawRelY = (float) (playerY - focusY);
        if (!hasPlayerGround) {
            return new PlayerVerticalPose(rawRelY, rawRelY, false);
        }
        float groundRelY = (float) (playerGroundTopY - focusY);
        double altitude = playerY - playerGroundTopY;
        if (altitude <= FULLSCREEN_AIRBORNE_THRESHOLD) {
            return new PlayerVerticalPose(rawRelY, groundRelY, false);
        }
        float maxHover = clamp(zoomBlocks * 0.40f, 10f, 44f);
        double excess = altitude - FULLSCREEN_AIRBORNE_THRESHOLD;
        float hover = (float) (
            FULLSCREEN_AIRBORNE_THRESHOLD
                + (maxHover - FULLSCREEN_AIRBORNE_THRESHOLD) * (1.0 - Math.exp(-excess / (maxHover * 1.15)))
        );
        return new PlayerVerticalPose(groundRelY + hover, groundRelY, true);
    }

    /**
     * Exponentially damps vertical camera anchor updates across frames while snapping immediately
     * on first frame, reduced-motion / High-Contrast mode, long stalls, or large teleports.
     */
    public static double smoothAnchorY(
        double current,
        double target,
        float dtSeconds,
        boolean initialized,
        boolean instant
    ) {
        if (!initialized
            || instant
            || dtSeconds <= 0f
            || dtSeconds > 0.5f
            || Math.abs(target - current) > SNAP_DISTANCE_BLOCKS) {
            return target;
        }
        double alpha = 1.0 - Math.exp(-10.0 * dtSeconds);
        return current + (target - current) * alpha;
    }

    private static double percentileSorted(int[] sorted, double q) {
        if (sorted.length == 1) {
            return sorted[0];
        }
        double pos = Math.max(0.0, Math.min(1.0, q)) * (sorted.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(sorted.length - 1, lo + 1);
        double frac = pos - lo;
        return sorted[lo] + (sorted[hi] - sorted[lo]) * frac;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}

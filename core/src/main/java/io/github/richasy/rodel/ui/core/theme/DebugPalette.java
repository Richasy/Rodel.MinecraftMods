package io.github.richasy.rodel.ui.core.theme;

/**
 * Immutable semantic design tokens for the F3 Debug Overlay, real-time performance histograms,
 * 4-layer TPS stacked telemetry, 8-slice Profiler donut chart, and Lightmap debug reticle.
 */
public record DebugPalette(
    int axisX,
    int axisY,
    int axisZ,
    int chartGrid,
    int chartBarBase,
    int tpsTick,
    int tpsTasks,
    int tpsOther,
    int tpsIdle,
    int pie0,
    int pie1,
    int pie2,
    int pie3,
    int pie4,
    int pie5,
    int pie6,
    int pie7,
    int lightmapReticle
) {
    /**
     * Returns the calibrated slice color for zero-based profiler slice {@code index}.
     */
    public int pieColor(int index) {
        return switch (Math.floorMod(index, 8)) {
            case 0 -> pie0;
            case 1 -> pie1;
            case 2 -> pie2;
            case 3 -> pie3;
            case 4 -> pie4;
            case 5 -> pie5;
            case 6 -> pie6;
            default -> pie7;
        };
    }

    /**
     * Returns the calibrated stacked TPS series color ({@code 0 = tick}, {@code 1 = tasks},
     * {@code 2 = other}, {@code 3 = idle}).
     */
    public int tpsSeriesColor(int seriesIndex) {
        return switch (seriesIndex) {
            case 0 -> tpsTick;
            case 1 -> tpsTasks;
            case 2 -> tpsOther;
            default -> tpsIdle;
        };
    }

    /**
     * Smoothly interpolates all F3 debug palette tokens between two theme snapshots.
     */
    public static DebugPalette lerp(DebugPalette a, DebugPalette b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        if (c <= 0f) {
            return a;
        }
        if (c >= 1f) {
            return b;
        }
        return new DebugPalette(
            ColorUtil.lerp(a.axisX, b.axisX, c),
            ColorUtil.lerp(a.axisY, b.axisY, c),
            ColorUtil.lerp(a.axisZ, b.axisZ, c),
            ColorUtil.lerp(a.chartGrid, b.chartGrid, c),
            ColorUtil.lerp(a.chartBarBase, b.chartBarBase, c),
            ColorUtil.lerp(a.tpsTick, b.tpsTick, c),
            ColorUtil.lerp(a.tpsTasks, b.tpsTasks, c),
            ColorUtil.lerp(a.tpsOther, b.tpsOther, c),
            ColorUtil.lerp(a.tpsIdle, b.tpsIdle, c),
            ColorUtil.lerp(a.pie0, b.pie0, c),
            ColorUtil.lerp(a.pie1, b.pie1, c),
            ColorUtil.lerp(a.pie2, b.pie2, c),
            ColorUtil.lerp(a.pie3, b.pie3, c),
            ColorUtil.lerp(a.pie4, b.pie4, c),
            ColorUtil.lerp(a.pie5, b.pie5, c),
            ColorUtil.lerp(a.pie6, b.pie6, c),
            ColorUtil.lerp(a.pie7, b.pie7, c),
            ColorUtil.lerp(a.lightmapReticle, b.lightmapReticle, c)
        );
    }
}

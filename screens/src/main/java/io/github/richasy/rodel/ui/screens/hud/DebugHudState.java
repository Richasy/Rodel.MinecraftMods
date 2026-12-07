package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.scene.IconId;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable pure-Java presentation model for the redesigned F3 Debug Overlay, ALWAYS_ON compact
 * MiniHUD strip, real-time performance histograms (FPS, TPS, Ping, Bandwidth), 16x16 Lightmap
 * inspector card, and 8-slice Profiler donut chart.
 */
public record DebugHudState(
    boolean visible,
    boolean fullOverlay,
    float compactTopOffsetLogical,
    List<DebugCard> leftCards,
    List<DebugCard> rightCards,
    List<String> compactLines,
    List<HotkeyChip> hotkeyChips,
    @Nullable HistogramChartData bottomLeftChart,
    @Nullable HistogramChartData bottomRightChart,
    @Nullable LightmapCardData lightmapCard,
    @Nullable ProfilerPieData profilerPie,
    float hotbarReservedWidthLogical
) {
    public static final float DEFAULT_COMPACT_TOP_OFFSET_LOGICAL = 18f;
    public static final float DEFAULT_HOTBAR_RESERVED_WIDTH_LOGICAL = 560f;

    public static final DebugHudState EMPTY = new DebugHudState(
        false,
        false,
        DEFAULT_COMPACT_TOP_OFFSET_LOGICAL,
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        null,
        null,
        null,
        null,
        DEFAULT_HOTBAR_RESERVED_WIDTH_LOGICAL
    );

    /**
     * Semantic telemetry card groupings partitioning F3 diagnostics across left and right columns.
     */
    public enum GroupId {
        RUNTIME,
        SPATIAL,
        WORLD,
        WORLD_ENGINE,
        SYSTEM,
        TARGET,
        EXTENSIONS
    }

    /**
     * Semantic value coloring mapped onto theme tokens without hardcoded literal hex values.
     */
    public enum ValueTone {
        NORMAL,
        MUTED,
        QUIET,
        PRIMARY,
        SUCCESS,
        WARNING,
        CRITICAL
    }

    /**
     * Spatial coordinate axis identifier mapped onto {@code DebugPalette.axisX/Y/Z}.
     */
    public enum AxisTag {
        NONE,
        X,
        Y,
        Z
    }

    /**
     * Single axis coordinate cell inside the SPATIAL card's 3-up coordinate strip.
     */
    public record AxisCoord(AxisTag axis, String label, String value) {
        public AxisCoord {
            axis = axis != null ? axis : AxisTag.NONE;
            label = label != null ? label : "";
            value = value != null ? value : "";
        }
    }

    /**
     * Key-value telemetry row with optional namespace dim prefix, spawn-light warning dot, and
     * 3px micro progress bar ({@code progressRatio < 0f} hides the bar).
     */
    public record MetricRow(
        String label,
        String value,
        ValueTone valueTone,
        @Nullable String namespacePrefix,
        boolean showLightWarnDot,
        float progressRatio
    ) {
        public MetricRow {
            label = label != null ? label : "";
            value = value != null ? value : "";
            valueTone = valueTone != null ? valueTone : ValueTone.NORMAL;
            namespacePrefix = blankToNull(namespacePrefix);
            progressRatio = Float.isFinite(progressRatio)
                ? (progressRatio < 0f ? -1f : Math.min(1f, progressRatio))
                : -1f;
        }

        /**
         * Returns {@code true} when this metric row displays a 3px micro progress bar.
         */
        public boolean hasProgressBar() {
            return progressRatio >= 0f;
        }
    }

    /**
     * Single architectural telemetry card rendered in either the left or right F3 column.
     */
    public record DebugCard(
        GroupId group,
        String title,
        IconId icon,
        List<AxisCoord> axisStrip,
        List<MetricRow> rows,
        int overflowTagCount
    ) {
        public DebugCard {
            group = group != null ? group : GroupId.RUNTIME;
            title = title != null ? title : "";
            icon = icon != null ? icon : IconId.INFO;
            axisStrip = copyNonNull(axisStrip);
            rows = copyNonNull(rows);
            overflowTagCount = Math.max(0, overflowTagCount);
        }
    }

    /**
     * Compact shortcut pill displayed inside the top-center F3 hotkey strip.
     */
    public record HotkeyChip(String shortcut, String label, IconId icon, boolean active) {
        public HotkeyChip {
            shortcut = shortcut != null ? shortcut : "";
            label = label != null ? label : "";
            icon = icon != null ? icon : IconId.INFO;
        }
    }

    /**
     * Single sample column for either a single-bar performance histogram ({@code totalRatio} +
     * {@code tone}) or a 4-segment stacked TPS histogram ({@code seg0Ratio..seg3Ratio}).
     */
    public record ChartSample(
        float totalRatio,
        ValueTone tone,
        float seg0Ratio,
        float seg1Ratio,
        float seg2Ratio,
        float seg3Ratio
    ) {
        public ChartSample {
            totalRatio = clamp01(totalRatio);
            tone = tone != null ? tone : ValueTone.NORMAL;
            seg0Ratio = clamp01(seg0Ratio);
            seg1Ratio = clamp01(seg1Ratio);
            seg2Ratio = clamp01(seg2Ratio);
            seg3Ratio = clamp01(seg3Ratio);
        }
    }

    /**
     * Horizontal scale reference rule drawn across a histogram plot at normalized height
     * {@code normalizedY} ({@code 0f} bottom to {@code 1f} top).
     */
    public record ReferenceLine(float normalizedY, String label) {
        public ReferenceLine {
            normalizedY = clamp01(normalizedY);
            label = label != null ? label : "";
        }
    }

    /**
     * Compact bottom legend item mapping a label to a calibrated stacked series color index.
     */
    public record LegendItem(String label, int seriesIndex) {
        public LegendItem {
            label = label != null ? label : "";
            seriesIndex = Math.max(0, seriesIndex);
        }
    }

    /**
     * Complete immutable presentation state for a real-time performance histogram card
     * (FPS, TPS, Ping, or Bandwidth).
     */
    public record HistogramChartData(
        String title,
        IconId icon,
        String minText,
        String avgText,
        String maxText,
        List<ChartSample> samples,
        List<ReferenceLine> refLines,
        List<LegendItem> legend,
        boolean stacked
    ) {
        public HistogramChartData {
            title = title != null ? title : "";
            icon = icon != null ? icon : IconId.STATS;
            minText = minText != null ? minText : "";
            avgText = avgText != null ? avgText : "";
            maxText = maxText != null ? maxText : "";
            samples = copyNonNull(samples);
            refLines = copyNonNull(refLines);
            legend = copyNonNull(legend);
        }
    }

    /**
     * One profiler timing slice rendered inside the right-hand legend of {@link ProfilerPieData}.
     */
    public record PieSlice(int index, String name, float percent, float globalPercent) {
        public PieSlice {
            index = Math.max(0, index);
            name = name != null ? name : "";
            percent = Float.isFinite(percent) ? Math.max(0f, Math.min(100f, percent)) : 0f;
            globalPercent = Float.isFinite(globalPercent)
                ? Math.max(0f, Math.min(100f, globalPercent))
                : 0f;
        }
    }

    /**
     * Immutable presentation state for the F3+1 Profiler architectural donut card.
     */
    public record ProfilerPieData(
        String pathTitle,
        String centerPercentText,
        List<PieSlice> slices
    ) {
        public ProfilerPieData {
            pathTitle = pathTitle != null ? pathTitle : "";
            centerPercentText = centerPercentText != null ? centerPercentText : "";
            slices = copyNonNull(slices);
        }
    }

    /**
     * Immutable presentation state for the F3+4 16x16 Lightmap inspector card with live texel reticle.
     */
    public record LightmapCardData(int blockLight, int skyLight) {
        public LightmapCardData {
            blockLight = Math.max(0, Math.min(15, blockLight));
            skyLight = Math.max(0, Math.min(15, skyLight));
        }
    }

    public DebugHudState {
        compactTopOffsetLogical = Float.isFinite(compactTopOffsetLogical)
            ? Math.max(0f, compactTopOffsetLogical)
            : DEFAULT_COMPACT_TOP_OFFSET_LOGICAL;
        leftCards = copyNonNull(leftCards);
        rightCards = copyNonNull(rightCards);
        compactLines = copyNonBlankStrings(compactLines);
        hotkeyChips = copyNonNull(hotkeyChips);
        hotbarReservedWidthLogical = Float.isFinite(hotbarReservedWidthLogical)
            ? Math.max(0f, hotbarReservedWidthLogical)
            : DEFAULT_HOTBAR_RESERVED_WIDTH_LOGICAL;
    }

    /**
     * Returns {@code true} when the overlay is enabled and has at least one visible telemetry card,
     * compact MiniHUD line, hotkey chip, performance chart, lightmap card, or profiler donut.
     */
    public boolean hasVisibleContent() {
        if (!visible) {
            return false;
        }
        if (bottomLeftChart != null || bottomRightChart != null || lightmapCard != null || profilerPie != null) {
            return true;
        }
        if (fullOverlay) {
            return !leftCards.isEmpty() || !rightCards.isEmpty() || !hotkeyChips.isEmpty();
        }
        return !compactLines.isEmpty();
    }

    /**
     * Returns {@code true} when high-level visibility, overlay mode, card counts, and active chart
     * slots match {@code other}, letting high-frequency telemetry and chart sample ticks repaint
     * with zero Taffy layout recomputes.
     */
    public boolean isStructurallyCompatible(@Nullable DebugHudState other) {
        if (other == null) {
            return false;
        }
        if (this.hasVisibleContent() != other.hasVisibleContent()) {
            return false;
        }
        if (this.fullOverlay != other.fullOverlay) {
            return false;
        }
        if (Math.abs(this.compactTopOffsetLogical - other.compactTopOffsetLogical) > 0.01f) {
            return false;
        }
        if (Math.abs(this.hotbarReservedWidthLogical - other.hotbarReservedWidthLogical) > 0.01f) {
            return false;
        }
        if (this.leftCards.size() != other.leftCards.size()
            || this.rightCards.size() != other.rightCards.size()
            || this.compactLines.size() != other.compactLines.size()
            || this.hotkeyChips.size() != other.hotkeyChips.size()) {
            return false;
        }
        if ((this.bottomLeftChart != null) != (other.bottomLeftChart != null)) {
            return false;
        }
        if (this.bottomLeftChart != null && other.bottomLeftChart != null
            && this.bottomLeftChart.legend().isEmpty() != other.bottomLeftChart.legend().isEmpty()) {
            return false;
        }
        if ((this.bottomRightChart != null) != (other.bottomRightChart != null)) {
            return false;
        }
        if (this.bottomRightChart != null && other.bottomRightChart != null
            && this.bottomRightChart.legend().isEmpty() != other.bottomRightChart.legend().isEmpty()) {
            return false;
        }
        if ((this.lightmapCard != null) != (other.lightmapCard != null)) {
            return false;
        }
        return (this.profilerPie != null) == (other.profilerPie != null);
    }

    private static float clamp01(float value) {
        return Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 0f;
    }

    private static <T> List<T> copyNonNull(@Nullable List<T> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<T> cleaned = new ArrayList<>(raw.size());
        for (T item : raw) {
            if (item != null) {
                cleaned.add(item);
            }
        }
        return cleaned.isEmpty() ? List.of() : List.copyOf(cleaned);
    }

    private static List<String> copyNonBlankStrings(@Nullable List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<String> cleaned = new ArrayList<>(raw.size());
        for (String line : raw) {
            if (line != null && !line.isBlank()) {
                cleaned.add(line);
            }
        }
        return cleaned.isEmpty() ? List.of() : List.copyOf(cleaned);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}

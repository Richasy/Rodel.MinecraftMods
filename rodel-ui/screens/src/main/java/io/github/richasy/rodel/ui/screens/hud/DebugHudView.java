package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.DebugPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Retained pure-Java presentation view for the redesigned F3 Debug Overlay, compact ALWAYS_ON
 * MiniHUD strip, real-time performance histograms (FPS, stacked TPS, Bandwidth, Ping), 16x16
 * Lightmap inspector card, and flat 2D architectural Profiler donut chart.
 */
public final class DebugHudView {
    public static final String ANCHOR_LIGHTMAP = "hud_debug_lightmap";
    public static final String ANCHOR_PROFILER_DONUT = "hud_debug_profiler_donut";

    private static final float EDGE_MARGIN = 16f;
    private static final float CARD_GAP = 8f;
    private static final float HIST_HEIGHT_BASE = 122f;
    private static final float HIST_HEIGHT_LEGEND = 138f;
    private static final float LIGHTMAP_CARD_W = 176f;
    private static final float LIGHTMAP_CARD_H = 174f;
    private static final float PROFILER_CARD_MIN_H = 144f;
    private static final float CLEARANCE_EXTRA_GAP = 10f;

    private final Box root;
    private final DebugOverlayCanvasNode overlayNode;
    private DebugHudState currentState = DebugHudState.EMPTY;

    public DebugHudView() {
        this.root = Ui.box().id("hud-debug-root").fillSize();
        this.overlayNode = new DebugOverlayCanvasNode().id("hud-debug-canvas").fillSize().visible(false);
        this.root.add(overlayNode);
    }

    /**
     * Returns the retained root container node of this F3 debug view.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied F3 debug presentation state.
     */
    public DebugHudState state() {
        return currentState;
    }

    /**
     * Updates the retained debug overlay with {@code nextState}.
     *
     * @return {@code true} when layout structure changed, {@code false} for zero-layout visual updates
     */
    public boolean update(DebugHudState nextState) {
        DebugHudState resolved = nextState != null ? nextState : DebugHudState.EMPTY;
        boolean structural = !currentState.isStructurallyCompatible(resolved);
        boolean changed = !currentState.equals(resolved);
        this.currentState = resolved;
        overlayNode.updateState(resolved, structural, changed);
        return structural;
    }

    /**
     * Returns the vertical logical height occupied by active bottom-left debug charts so unfocused
     * Chat shifts cleanly above them.
     */
    public float estimatedBottomLeftChartHeightLogical() {
        if (!currentState.visible() || currentState.bottomLeftChart() == null) {
            return 0f;
        }
        return histogramHeight(currentState.bottomLeftChart()) + EDGE_MARGIN + CLEARANCE_EXTRA_GAP;
    }

    /**
     * Returns the vertical logical height occupied by active bottom-right debug charts, Lightmap,
     * and Profiler donut cards so bottom-right Subtitles shift cleanly above them.
     */
    public float estimatedBottomRightChartHeightLogical() {
        if (!currentState.visible()) {
            return 0f;
        }
        float total = 0f;
        if (currentState.bottomRightChart() != null) {
            total += histogramHeight(currentState.bottomRightChart());
        }
        if (currentState.lightmapCard() != null) {
            if (total > 0f) {
                total += CARD_GAP;
            }
            total += LIGHTMAP_CARD_H;
        }
        if (currentState.profilerPie() != null) {
            if (total > 0f) {
                total += CARD_GAP;
            }
            total += PROFILER_CARD_MIN_H;
        }
        return total > 0f ? (total + EDGE_MARGIN + CLEARANCE_EXTRA_GAP) : 0f;
    }

    private static float histogramHeight(DebugHudState.HistogramChartData chart) {
        return chart.legend().isEmpty() ? HIST_HEIGHT_BASE : HIST_HEIGHT_LEGEND;
    }

    private static final class DebugOverlayCanvasNode extends UiNode<DebugOverlayCanvasNode> {
        private static final float HOTKEY_STRIP_TOP = 14f;
        private static final float HOTKEY_STRIP_HEIGHT = 24f;
        private static final float HOTKEY_PAD_X = 6f;
        private static final float HOTKEY_CHIP_GAP = 4f;
        private static final float HOTKEY_CHIP_H = 18f;
        private static final float HOTKEY_ICON_SIZE = 10.5f;
        private static final float HOTKEY_KEY_FONT = 10f;
        private static final float HOTKEY_LABEL_FONT = 10.5f;

        private static final float COMPACT_PAD_X = 10f;
        private static final float COMPACT_PAD_Y = 6f;
        private static final float COMPACT_ROW_H = 16.5f;
        private static final float COMPACT_FONT = 11.5f;
        private static final float COMPACT_MIN_W = 200f;
        private static final float COMPACT_MAX_W = 430f;

        private static final float CARD_HEADER_H = 22f;
        private static final float CARD_PAD_X = 9f;
        private static final float CARD_PAD_Y = 6f;
        private static final float CARD_ICON_SIZE = 11.5f;
        private static final float CARD_TITLE_FONT = 10.5f;
        private static final float AXIS_STRIP_H = 26f;
        private static final float AXIS_CELL_GAP = 4f;
        private static final float AXIS_LABEL_FONT = 9.5f;
        private static final float AXIS_VALUE_FONT = 11.5f;
        private static final float ROW_H = 16f;
        private static final float ROW_PROGRESS_H = 22f;
        private static final float ROW_LABEL_FONT = 10.5f;
        private static final float ROW_VALUE_FONT = 11f;
        private static final float OVERFLOW_BADGE_H = 17f;
        private static final float WARN_DOT_SIZE = 5f;
        private static final float MICRO_BAR_H = 3f;

        private static final float CHART_HEADER_H = 22f;
        private static final float CHART_PAD_X = 9f;
        private static final float CHART_PAD_BOTTOM = 8f;
        private static final float CHART_LEGEND_H = 16f;
        private static final float CHART_TITLE_FONT = 10.5f;
        private static final float CHART_STAT_FONT = 9.5f;
        private static final float CHART_REF_FONT = 9f;
        private static final float CHART_SWATCH_SIZE = 6f;

        private static final float LIGHTMAP_WELL_SIZE = 118f;
        private static final float LIGHTMAP_AXIS_FONT = 9.5f;

        private static final float PROFILER_DONUT_SIZE = 104f;
        private static final float PROFILER_CENTER_PCT_FONT = 13.5f;
        private static final float PROFILER_CENTER_PATH_FONT = 9f;
        private static final float PROFILER_ROW_H = 14.5f;
        private static final float PROFILER_SLICE_FONT = 10f;
        private static final float PROFILER_SWATCH_SIZE = 6.5f;

        private static final float HOTBAR_LIFT_CLEARANCE = 112f;

        private DebugHudState state = DebugHudState.EMPTY;

        void updateState(DebugHudState next, boolean structural, boolean changed) {
            this.state = next;
            boolean show = next.hasVisibleContent();
            boolean prevVisible = isVisible();
            visible(show);
            if (structural && prevVisible == show) {
                markLayoutDirty();
            } else if (changed) {
                markVisualDirty();
            }
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            float w = knownDimensions.hasWidth()
                ? knownDimensions.width()
                : (Float.isFinite(constraint.availableWidth()) ? constraint.availableWidth() : 0f);
            float h = knownDimensions.hasHeight()
                ? knownDimensions.height()
                : (Float.isFinite(constraint.availableHeight()) ? constraint.availableHeight() : 0f);
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!state.hasVisibleContent() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            Rect vp = bounds();

            // 1. Compute bottom chart/lightmap/profiler wing geometry first so side telemetry cards
            // never collide with bottom diagnostics.
            float wingAvail = (vp.width() - state.hotbarReservedWidthLogical()) * 0.5f - EDGE_MARGIN - 10f;
            boolean liftAboveHotbar = wingAvail < 236f;
            float chartW = liftAboveHotbar
                ? Math.min(320f, Math.max(220f, vp.width() * 0.34f))
                : Math.min(340f, Math.max(236f, wingAvail));
            float bottomBaseY = liftAboveHotbar
                ? Math.max(vp.y() + 180f, vp.bottom() - HOTBAR_LIFT_CLEARANCE)
                : (vp.bottom() - EDGE_MARGIN);

            float leftBottomLimit = vp.bottom() - EDGE_MARGIN;
            if (state.bottomLeftChart() != null) {
                float h = histogramHeight(state.bottomLeftChart());
                Rect leftChartRect = new Rect(vp.x() + EDGE_MARGIN, bottomBaseY - h, chartW, h);
                renderHistogramCard(canvas, measurer, theme, leftChartRect, state.bottomLeftChart());
                leftBottomLimit = leftChartRect.y() - CARD_GAP;
            }

            float rightCursorBottom = bottomBaseY;
            if (state.bottomRightChart() != null) {
                float h = histogramHeight(state.bottomRightChart());
                Rect rightChartRect = new Rect(
                    vp.right() - EDGE_MARGIN - chartW,
                    rightCursorBottom - h,
                    chartW,
                    h
                );
                renderHistogramCard(canvas, measurer, theme, rightChartRect, state.bottomRightChart());
                rightCursorBottom = rightChartRect.y() - CARD_GAP;
            }

            if (state.lightmapCard() != null) {
                float lmW = Math.min(LIGHTMAP_CARD_W, Math.max(168f, chartW));
                Rect lmRect = new Rect(
                    vp.right() - EDGE_MARGIN - lmW,
                    rightCursorBottom - LIGHTMAP_CARD_H,
                    lmW,
                    LIGHTMAP_CARD_H
                );
                renderLightmapCard(canvas, measurer, theme, lmRect, state.lightmapCard());
                rightCursorBottom = lmRect.y() - CARD_GAP;
            }

            if (state.profilerPie() != null) {
                float pieW = Math.max(chartW, 304f);
                pieW = Math.min(pieW, Math.max(240f, vp.width() * 0.44f));
                float pieH = computeProfilerCardHeight(state.profilerPie());
                Rect pieRect = new Rect(
                    vp.right() - EDGE_MARGIN - pieW,
                    rightCursorBottom - pieH,
                    pieW,
                    pieH
                );
                renderProfilerCard(canvas, measurer, theme, pieRect, state.profilerPie());
                rightCursorBottom = pieRect.y() - CARD_GAP;
            }

            // 2. Render either compact ALWAYS_ON MiniHUD strip or full grouped F3 telemetry cards.
            if (!state.fullOverlay()) {
                if (!state.compactLines().isEmpty()) {
                    renderCompactMiniHud(canvas, measurer, theme, vp);
                }
                return;
            }

            float sideColW = Math.min(344f, Math.max(248f, vp.width() * 0.275f));

            if (!state.hotkeyChips().isEmpty()) {
                renderHotkeyStrip(canvas, measurer, theme, vp);
            }

            // Left telemetry column
            float leftY = vp.y() + EDGE_MARGIN;
            for (DebugHudState.DebugCard card : state.leftCards()) {
                float availH = leftBottomLimit - leftY;
                if (availH < CARD_HEADER_H + CARD_PAD_Y * 2f + ROW_H) {
                    break;
                }
                float cardH = Math.min(measureCardHeight(card), availH);
                Rect cardRect = new Rect(vp.x() + EDGE_MARGIN, leftY, sideColW, cardH);
                renderDebugCard(canvas, measurer, theme, cardRect, card);
                leftY += cardH + CARD_GAP;
            }

            // Right telemetry column
            float rightY = vp.y() + EDGE_MARGIN;
            float rightBottomLimit = rightCursorBottom;
            for (DebugHudState.DebugCard card : state.rightCards()) {
                float availH = rightBottomLimit - rightY;
                if (availH < CARD_HEADER_H + CARD_PAD_Y * 2f + ROW_H) {
                    break;
                }
                float cardH = Math.min(measureCardHeight(card), availH);
                Rect cardRect = new Rect(vp.right() - EDGE_MARGIN - sideColW, rightY, sideColW, cardH);
                renderDebugCard(canvas, measurer, theme, cardRect, card);
                rightY += cardH + CARD_GAP;
            }
        }

        private void renderCompactMiniHud(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect vp
        ) {
            List<String> lines = state.compactLines();
            float maxTextW = 0f;
            for (String line : lines) {
                maxTextW = Math.max(maxTextW, measurer.measureWidth(line, FontRole.UI_REGULAR, COMPACT_FONT));
            }
            float maxAllowed = Math.min(COMPACT_MAX_W, Math.max(COMPACT_MIN_W, vp.width() * 0.42f));
            float plateW = Math.max(COMPACT_MIN_W, Math.min(maxAllowed, (float) Math.ceil(maxTextW) + COMPACT_PAD_X * 2f + 8f));
            float plateH = COMPACT_PAD_Y * 2f + lines.size() * COMPACT_ROW_H;
            Rect plate = new Rect(vp.x() + EDGE_MARGIN, vp.y() + state.compactTopOffsetLogical(), plateW, plateH);

            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, plate, true);

            // Signature 2.5px leading-edge accent strip inside the compact strip.
            float radius = theme.cornerRadius();
            int accent = theme.isHighContrast() ? theme.focus() : theme.primary();
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(plate.x() + 2f, plate.y() + 4f, 2.5f, Math.max(4f, plate.height() - 8f)),
                radius,
                accent
            );

            float textX = plate.x() + COMPACT_PAD_X + 3f;
            float textMaxW = Math.max(40f, plate.width() - COMPACT_PAD_X * 2f - 3f);
            float lineH = measurer.lineHeight(FontRole.UI_REGULAR, COMPACT_FONT);
            int divider = ColorUtil.withAlpha(HudWidgetNodes.dividerColor(theme), theme.isHighContrast() ? 1.0f : 0.65f);

            float cursorY = plate.y() + COMPACT_PAD_Y;
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) {
                    HudWidgetNodes.emitFlat(canvas, new Rect(textX, Math.round(cursorY), textMaxW, 1f), radius, divider);
                }
                float ty = Math.round(cursorY + (COMPACT_ROW_H - lineH) * 0.5f);
                canvas.text(
                    lines.get(i),
                    textX,
                    ty,
                    textMaxW,
                    FontRole.UI_REGULAR,
                    COMPACT_FONT,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                cursorY += COMPACT_ROW_H;
            }
        }

        private void renderHotkeyStrip(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect vp
        ) {
            List<DebugHudState.HotkeyChip> chips = state.hotkeyChips();
            float[] chipWidths = new float[chips.size()];
            float totalChipsW = 0f;
            for (int i = 0; i < chips.size(); i++) {
                DebugHudState.HotkeyChip chip = chips.get(i);
                float keyW = measurer.measureWidth(chip.shortcut(), FontRole.UI_SEMIBOLD, HOTKEY_KEY_FONT);
                float lblW = measurer.measureWidth(chip.label(), FontRole.UI_REGULAR, HOTKEY_LABEL_FONT);
                float w = 6f + keyW + 5f + HOTKEY_ICON_SIZE + 4f + lblW + 6f;
                chipWidths[i] = (float) Math.ceil(w);
                totalChipsW += chipWidths[i];
                if (i > 0) {
                    totalChipsW += HOTKEY_CHIP_GAP;
                }
            }
            float stripW = totalChipsW + HOTKEY_PAD_X * 2f;
            if (stripW > vp.width() - EDGE_MARGIN * 2f) {
                return;
            }
            float stripX = Math.round(vp.x() + (vp.width() - stripW) * 0.5f);
            Rect stripRect = new Rect(stripX, vp.y() + HOTKEY_STRIP_TOP, stripW, HOTKEY_STRIP_HEIGHT);
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, stripRect, true);

            float radius = theme.cornerRadius();
            float keyLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, HOTKEY_KEY_FONT);
            float lblLineH = measurer.lineHeight(FontRole.UI_REGULAR, HOTKEY_LABEL_FONT);
            float cx = stripRect.x() + HOTKEY_PAD_X;
            float cy = Math.round(stripRect.y() + (HOTKEY_STRIP_HEIGHT - HOTKEY_CHIP_H) * 0.5f);

            for (int i = 0; i < chips.size(); i++) {
                DebugHudState.HotkeyChip chip = chips.get(i);
                Rect chipRect = new Rect(cx, cy, chipWidths[i], HOTKEY_CHIP_H);

                if (chip.active()) {
                    int fill = theme.isHighContrast()
                        ? ColorUtil.withAlpha(theme.focus(), 0.25f)
                        : ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.20f : 0.28f);
                    int border = theme.isHighContrast() ? theme.focus() : theme.primary();
                    canvas.surface(chipRect, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
                } else {
                    int idleFill = theme.isHighContrast()
                        ? theme.surface()
                        : ColorUtil.withAlpha(theme.isLight() ? theme.edge() : theme.ink(), theme.isLight() ? 0.14f : 0.06f);
                    int idleBorder = HudWidgetNodes.dividerColor(theme);
                    canvas.surface(chipRect, radius, idleFill, idleFill, 1f, idleBorder, BevelStyle.FLAT, 0, 0, 0);
                }

                int keyColor = chip.active()
                    ? (theme.isHighContrast() ? theme.focus() : HudWidgetNodes.resolveSemanticTextColor(theme, theme.primary()))
                    : theme.ink();
                int iconColor = chip.active()
                    ? (theme.isHighContrast() ? theme.focus() : HudWidgetNodes.resolveSocketIconColor(theme, theme.primary()))
                    : theme.muted();
                int lblColor = chip.active()
                    ? theme.ink()
                    : (theme.isHighContrast() ? theme.ink() : theme.muted());

                float x = chipRect.x() + 5f;
                float keyW = measurer.measureWidth(chip.shortcut(), FontRole.UI_SEMIBOLD, HOTKEY_KEY_FONT);
                canvas.text(
                    chip.shortcut(),
                    x,
                    Math.round(chipRect.y() + (HOTKEY_CHIP_H - keyLineH) * 0.5f),
                    keyW + 2f,
                    FontRole.UI_SEMIBOLD,
                    HOTKEY_KEY_FONT,
                    keyColor,
                    DrawCommand.TextAlign.LEFT,
                    false
                );
                x += keyW + 5f;
                canvas.icon(
                    chip.icon(),
                    x,
                    Math.round(chipRect.y() + (HOTKEY_CHIP_H - HOTKEY_ICON_SIZE) * 0.5f),
                    HOTKEY_ICON_SIZE,
                    iconColor,
                    true
                );
                x += HOTKEY_ICON_SIZE + 4f;
                float remW = Math.max(8f, chipRect.right() - x - 4f);
                canvas.text(
                    chip.label(),
                    x,
                    Math.round(chipRect.y() + (HOTKEY_CHIP_H - lblLineH) * 0.5f),
                    remW,
                    FontRole.UI_REGULAR,
                    HOTKEY_LABEL_FONT,
                    lblColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );

                cx += chipWidths[i] + HOTKEY_CHIP_GAP;
            }
        }

        private float measureCardHeight(DebugHudState.DebugCard card) {
            float h = CARD_HEADER_H + CARD_PAD_Y;
            if (!card.axisStrip().isEmpty()) {
                h += AXIS_STRIP_H + 5f;
            }
            for (DebugHudState.MetricRow row : card.rows()) {
                h += row.hasProgressBar() ? ROW_PROGRESS_H : ROW_H;
            }
            if (card.overflowTagCount() > 0) {
                h += OVERFLOW_BADGE_H + 3f;
            }
            h += CARD_PAD_Y;
            return h;
        }

        private void renderDebugCard(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect cardRect,
            DebugHudState.DebugCard card
        ) {
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, cardRect, true);

            float radius = theme.cornerRadius();
            int groupAccent = resolveGroupAccent(theme, card.group());
            int divider = HudWidgetNodes.dividerColor(theme);

            // Header wash band
            Rect headerRect = new Rect(cardRect.x() + 1f, cardRect.y() + 1f, Math.max(0f, cardRect.width() - 2f), CARD_HEADER_H - 1f);
            if (!theme.isHighContrast()) {
                int wash = ColorUtil.withAlpha(
                    theme.isLight() ? theme.edge() : theme.ink(),
                    theme.isLight() ? 0.16f : 0.06f
                );
                HudWidgetNodes.emitFlat(canvas, headerRect, radius, wash);
            }
            // Leading 2.5px vertical group accent bar inside header
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 3f, cardRect.y() + 4f, 2.5f, CARD_HEADER_H - 8f),
                radius,
                groupAccent
            );
            // Header icon + uppercase category label
            float iconX = cardRect.x() + 10f;
            float iconY = Math.round(cardRect.y() + (CARD_HEADER_H - CARD_ICON_SIZE) * 0.5f);
            canvas.icon(
                card.icon(),
                iconX,
                iconY,
                CARD_ICON_SIZE,
                HudWidgetNodes.resolveSocketIconColor(theme, groupAccent),
                true
            );
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, CARD_TITLE_FONT);
            float titleX = iconX + CARD_ICON_SIZE + 6f;
            canvas.text(
                card.title(),
                titleX,
                Math.round(cardRect.y() + (CARD_HEADER_H - titleLineH) * 0.5f),
                Math.max(40f, cardRect.right() - titleX - CARD_PAD_X),
                FontRole.UI_SEMIBOLD,
                CARD_TITLE_FONT,
                theme.isHighContrast() ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.LEFT,
                true
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 1f, cardRect.y() + CARD_HEADER_H, Math.max(0f, cardRect.width() - 2f), 1f),
                radius,
                divider
            );

            float innerX = cardRect.x() + CARD_PAD_X;
            float innerW = Math.max(40f, cardRect.width() - CARD_PAD_X * 2f);
            float cursorY = cardRect.y() + CARD_HEADER_H + CARD_PAD_Y;
            float contentBottom = cardRect.bottom() - CARD_PAD_Y;

            // Optional 3-up axis coordinate strip (SPATIAL card)
            if (!card.axisStrip().isEmpty() && cursorY + AXIS_STRIP_H <= contentBottom + 0.5f) {
                renderAxisStrip(canvas, measurer, theme, new Rect(innerX, cursorY, innerW, AXIS_STRIP_H), card.axisStrip());
                cursorY += AXIS_STRIP_H + 5f;
            }

            // Key-value metric rows
            float labelLineH = measurer.lineHeight(FontRole.UI_REGULAR, ROW_LABEL_FONT);
            float valLineH = measurer.lineHeight(FontRole.UI_REGULAR, ROW_VALUE_FONT);
            int labelColor = theme.isHighContrast() ? theme.ink() : theme.muted();
            float reserveOverflowH = card.overflowTagCount() > 0 ? (OVERFLOW_BADGE_H + 3f) : 0f;

            for (DebugHudState.MetricRow row : card.rows()) {
                float rh = row.hasProgressBar() ? ROW_PROGRESS_H : ROW_H;
                if (cursorY + rh + reserveOverflowH > contentBottom + 0.5f) {
                    break;
                }
                float textBandH = row.hasProgressBar() ? (rh - MICRO_BAR_H - 3f) : rh;
                int valColor = resolveToneColor(theme, row.valueTone());

                if (row.label().isEmpty()) {
                    float vx = innerX;
                    float vw = innerW;
                    if (row.showLightWarnDot()) {
                        drawWarnDot(canvas, theme, vx, cursorY + (textBandH - WARN_DOT_SIZE) * 0.5f);
                        vx += WARN_DOT_SIZE + 5f;
                        vw = Math.max(20f, vw - WARN_DOT_SIZE - 5f);
                    }
                    renderValueWithOptionalNamespace(
                        canvas,
                        measurer,
                        theme,
                        row.namespacePrefix(),
                        row.value(),
                        vx,
                        Math.round(cursorY + (textBandH - valLineH) * 0.5f),
                        vw,
                        valColor,
                        DrawCommand.TextAlign.LEFT
                    );
                } else {
                    float labelW = Math.min(100f, innerW * 0.34f);
                    canvas.text(
                        row.label(),
                        innerX,
                        Math.round(cursorY + (textBandH - labelLineH) * 0.5f),
                        labelW,
                        FontRole.UI_REGULAR,
                        ROW_LABEL_FONT,
                        labelColor,
                        DrawCommand.TextAlign.LEFT,
                        true
                    );

                    float valAreaX = innerX + labelW + 6f;
                    float valAreaW = Math.max(36f, innerW - labelW - 6f);
                    if (row.showLightWarnDot()) {
                        drawWarnDot(canvas, theme, valAreaX, cursorY + (textBandH - WARN_DOT_SIZE) * 0.5f);
                        valAreaX += WARN_DOT_SIZE + 5f;
                        valAreaW = Math.max(24f, valAreaW - WARN_DOT_SIZE - 5f);
                    }
                    renderValueWithOptionalNamespace(
                        canvas,
                        measurer,
                        theme,
                        row.namespacePrefix(),
                        row.value(),
                        valAreaX,
                        Math.round(cursorY + (textBandH - valLineH) * 0.5f),
                        valAreaW,
                        valColor,
                        DrawCommand.TextAlign.RIGHT
                    );
                }

                if (row.hasProgressBar()) {
                    Rect barTrack = new Rect(innerX, cursorY + rh - MICRO_BAR_H - 1f, innerW, MICRO_BAR_H);
                    int trackColor = theme.isHighContrast() ? theme.surface() : theme.hud().barTrack();
                    canvas.surface(
                        barTrack,
                        radius,
                        trackColor,
                        trackColor,
                        theme.isHighContrast() ? 1f : 0f,
                        theme.isHighContrast() ? theme.edge() : 0,
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                    float fillW = Math.max(2f, barTrack.width() * row.progressRatio());
                    int fillColor = row.valueTone() == DebugHudState.ValueTone.NORMAL
                        ? (theme.isHighContrast() ? theme.focus() : theme.primary())
                        : valColor;
                    HudWidgetNodes.emitFlat(canvas, new Rect(barTrack.x(), barTrack.y(), fillW, barTrack.height()), radius, fillColor);
                }

                cursorY += rh;
            }

            // Target long-tag overflow badge (+N more)
            if (card.overflowTagCount() > 0 && cursorY + 3f + OVERFLOW_BADGE_H <= contentBottom + 0.5f) {
                cursorY += 3f;
                String overflowLabel = "+" + card.overflowTagCount() + " more";
                float badgeW = Math.min(innerW, Math.max(66f, measurer.measureWidth(overflowLabel, FontRole.UI_SEMIBOLD, 10f) + 14f));
                Rect badgeRect = new Rect(innerX, cursorY, badgeW, OVERFLOW_BADGE_H);
                int badgeBg = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.isLight() ? theme.edge() : theme.ink(), theme.isLight() ? 0.18f : 0.08f);
                canvas.surface(badgeRect, radius, badgeBg, badgeBg, 1f, divider, BevelStyle.FLAT, 0, 0, 0);
                float badgeLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, 10f);
                canvas.text(
                    overflowLabel,
                    badgeRect.x() + 6f,
                    Math.round(badgeRect.y() + (OVERFLOW_BADGE_H - badgeLineH) * 0.5f),
                    badgeRect.width() - 12f,
                    FontRole.UI_SEMIBOLD,
                    10f,
                    theme.isHighContrast() ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.CENTER,
                    true
                );
            }
        }

        private void renderAxisStrip(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect stripRect,
            List<DebugHudState.AxisCoord> coords
        ) {
            int count = coords.size();
            float cellW = Math.max(36f, (stripRect.width() - AXIS_CELL_GAP * (count - 1)) / count);
            float labelLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, AXIS_LABEL_FONT);
            float valueLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, AXIS_VALUE_FONT);

            for (int i = 0; i < count; i++) {
                DebugHudState.AxisCoord c = coords.get(i);
                Rect cell = new Rect(stripRect.x() + i * (cellW + AXIS_CELL_GAP), stripRect.y(), cellW, stripRect.height());
                int axisColor = resolveAxisColor(theme, c.axis());
                HudWidgetNodes.paintRecessedSocket(canvas, theme, cell, axisColor);

                float contentX = cell.x() + 7f;
                float axisLabelW = Math.max(10f, measurer.measureWidth(c.label(), FontRole.UI_SEMIBOLD, AXIS_LABEL_FONT));
                canvas.text(
                    c.label(),
                    contentX,
                    Math.round(cell.y() + (cell.height() - labelLineH) * 0.5f),
                    axisLabelW + 2f,
                    FontRole.UI_SEMIBOLD,
                    AXIS_LABEL_FONT,
                    HudWidgetNodes.resolveSemanticTextColor(theme, axisColor),
                    DrawCommand.TextAlign.LEFT,
                    false
                );

                float valX = contentX + axisLabelW + 4f;
                float valW = Math.max(16f, cell.right() - valX - 5f);
                canvas.text(
                    c.value(),
                    valX,
                    Math.round(cell.y() + (cell.height() - valueLineH) * 0.5f),
                    valW,
                    FontRole.UI_SEMIBOLD,
                    AXIS_VALUE_FONT,
                    theme.ink(),
                    DrawCommand.TextAlign.RIGHT,
                    true
                );
            }
        }

        private void renderValueWithOptionalNamespace(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            @Nullable String namespacePrefix,
            String value,
            float x,
            float y,
            float maxWidth,
            int valueColor,
            DrawCommand.TextAlign align
        ) {
            if (namespacePrefix == null || namespacePrefix.isEmpty()) {
                canvas.text(
                    value,
                    x,
                    y,
                    maxWidth,
                    FontRole.UI_REGULAR,
                    ROW_VALUE_FONT,
                    valueColor,
                    align,
                    true
                );
                return;
            }
            float prefixW = measurer.measureWidth(namespacePrefix, FontRole.UI_REGULAR, ROW_VALUE_FONT);
            float valW = measurer.measureWidth(value, FontRole.UI_REGULAR, ROW_VALUE_FONT);
            int prefixColor = theme.isHighContrast()
                ? theme.muted()
                : ColorUtil.withAlpha(theme.muted(), 0.72f);

            if (prefixW + valW <= maxWidth) {
                float startX = align == DrawCommand.TextAlign.RIGHT ? (x + maxWidth - (prefixW + valW)) : x;
                canvas.text(namespacePrefix, startX, y, prefixW + 1f, FontRole.UI_REGULAR, ROW_VALUE_FONT, prefixColor, DrawCommand.TextAlign.LEFT, false);
                canvas.text(value, startX + prefixW, y, valW + 1f, FontRole.UI_REGULAR, ROW_VALUE_FONT, valueColor, DrawCommand.TextAlign.LEFT, false);
            } else {
                // Keep the meaningful identifier suffix visible when space is tight.
                float showPrefixW = Math.min(prefixW, maxWidth * 0.38f);
                canvas.text(namespacePrefix, x, y, showPrefixW, FontRole.UI_REGULAR, ROW_VALUE_FONT, prefixColor, DrawCommand.TextAlign.LEFT, true);
                canvas.text(value, x + showPrefixW, y, Math.max(16f, maxWidth - showPrefixW), FontRole.UI_REGULAR, ROW_VALUE_FONT, valueColor, DrawCommand.TextAlign.LEFT, true);
            }
        }

        private void renderHistogramCard(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect cardRect,
            DebugHudState.HistogramChartData chart
        ) {
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, cardRect, true);

            float radius = theme.cornerRadius();
            DebugPalette debug = theme.debug();
            int accent = theme.isHighContrast() ? theme.focus() : theme.primary();
            int divider = HudWidgetNodes.dividerColor(theme);

            // Header bar
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 3f, cardRect.y() + 4f, 2.5f, CHART_HEADER_H - 8f),
                radius,
                accent
            );
            float iconX = cardRect.x() + 10f;
            float iconY = Math.round(cardRect.y() + (CHART_HEADER_H - CARD_ICON_SIZE) * 0.5f);
            canvas.icon(
                chart.icon(),
                iconX,
                iconY,
                CARD_ICON_SIZE,
                HudWidgetNodes.resolveSocketIconColor(theme, accent),
                true
            );

            String statsSummary = "MIN " + chart.minText() + " · AVG " + chart.avgText() + " · MAX " + chart.maxText();
            float statsW = Math.min(cardRect.width() * 0.66f, measurer.measureWidth(statsSummary, FontRole.UI_REGULAR, CHART_STAT_FONT) + 4f);
            float titleX = iconX + CARD_ICON_SIZE + 5f;
            float titleMaxW = Math.max(36f, cardRect.right() - CHART_PAD_X - statsW - 6f - titleX);
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, CHART_TITLE_FONT);
            float statsLineH = measurer.lineHeight(FontRole.UI_REGULAR, CHART_STAT_FONT);

            canvas.text(
                chart.title(),
                titleX,
                Math.round(cardRect.y() + (CHART_HEADER_H - titleLineH) * 0.5f),
                titleMaxW,
                FontRole.UI_SEMIBOLD,
                CHART_TITLE_FONT,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
            canvas.text(
                statsSummary,
                cardRect.right() - CHART_PAD_X - statsW,
                Math.round(cardRect.y() + (CHART_HEADER_H - statsLineH) * 0.5f),
                statsW,
                FontRole.UI_REGULAR,
                CHART_STAT_FONT,
                theme.isHighContrast() ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.RIGHT,
                true
            );

            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 1f, cardRect.y() + CHART_HEADER_H, Math.max(0f, cardRect.width() - 2f), 1f),
                radius,
                divider
            );

            // Plot socket
            boolean hasLegend = !chart.legend().isEmpty();
            float plotTop = cardRect.y() + CHART_HEADER_H + 6f;
            float plotBottom = cardRect.bottom() - CHART_PAD_BOTTOM - (hasLegend ? CHART_LEGEND_H + 4f : 0f);
            Rect plotRect = new Rect(
                cardRect.x() + CHART_PAD_X,
                plotTop,
                Math.max(40f, cardRect.width() - CHART_PAD_X * 2f),
                Math.max(32f, plotBottom - plotTop)
            );
            HudWidgetNodes.paintRecessedSocket(canvas, theme, plotRect, 0);

            Rect innerPlot = new Rect(
                plotRect.x() + 3f,
                plotRect.y() + 3f,
                Math.max(10f, plotRect.width() - 6f),
                Math.max(10f, plotRect.height() - 6f)
            );

            // Reference lines behind bars
            float refLineH = measurer.lineHeight(FontRole.UI_REGULAR, CHART_REF_FONT);
            for (DebugHudState.ReferenceLine ref : chart.refLines()) {
                float ry = Math.round(innerPlot.bottom() - ref.normalizedY() * innerPlot.height());
                if (ry < innerPlot.y() || ry > innerPlot.bottom()) {
                    continue;
                }
                HudWidgetNodes.emitFlat(canvas, new Rect(innerPlot.x(), ry, innerPlot.width(), 1f), radius, debug.chartGrid());
            }

            // Sample bars packed right-to-left (newest sample at far right)
            List<DebugHudState.ChartSample> samples = chart.samples();
            int sampleCount = samples.size();
            if (sampleCount > 0) {
                int maxBars = Math.max(1, (int) Math.floor(innerPlot.width() / 2f));
                int visibleCount = Math.min(sampleCount, maxBars);
                float slotW = innerPlot.width() / Math.max(1, Math.min(120, maxBars));
                float barW = Math.max(1.5f, slotW - 0.5f);
                int startIndex = sampleCount - visibleCount;

                for (int i = 0; i < visibleCount; i++) {
                    DebugHudState.ChartSample s = samples.get(startIndex + i);
                    float bx = innerPlot.right() - (visibleCount - i) * slotW;
                    if (bx < innerPlot.x() - 0.5f) {
                        continue;
                    }
                    if (chart.stacked()) {
                        float stackY = innerPlot.bottom();
                        stackY = emitStackedSegment(canvas, bx, stackY, barW, innerPlot.y(), s.seg0Ratio() * innerPlot.height(), radius, debug.tpsTick());
                        stackY = emitStackedSegment(canvas, bx, stackY, barW, innerPlot.y(), s.seg1Ratio() * innerPlot.height(), radius, debug.tpsTasks());
                        stackY = emitStackedSegment(canvas, bx, stackY, barW, innerPlot.y(), s.seg2Ratio() * innerPlot.height(), radius, debug.tpsOther());
                        emitStackedSegment(canvas, bx, stackY, barW, innerPlot.y(), s.seg3Ratio() * innerPlot.height(), radius, debug.tpsIdle());
                    } else {
                        float bh = Math.max(2f, Math.min(innerPlot.height(), s.totalRatio() * innerPlot.height()));
                        float by = innerPlot.bottom() - bh;
                        int barColor = resolveHistogramBarColor(theme, s.tone());
                        HudWidgetNodes.emitFlat(canvas, new Rect(bx, by, barW, bh), radius, barColor);
                        if (!theme.isHighContrast() && bh >= 4f) {
                            int cap = ColorUtil.lerp(barColor, theme.bevelHighlight(), 0.35f);
                            HudWidgetNodes.emitFlat(canvas, new Rect(bx, by, barW, 1f), radius, cap);
                        }
                    }
                }
            }

            // Reference line labels on top of bars at the far left edge of the plot
            int refLabelColor = theme.isHighContrast() ? theme.ink() : theme.muted();
            int refPillBg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.72f : 0.64f);
            for (DebugHudState.ReferenceLine ref : chart.refLines()) {
                if (ref.label().isEmpty()) {
                    continue;
                }
                float ry = Math.round(innerPlot.bottom() - ref.normalizedY() * innerPlot.height());
                float labelY = Math.max(innerPlot.y() + 1f, Math.min(innerPlot.bottom() - refLineH, ry - refLineH));
                float maxLblW = Math.min(72f, innerPlot.width() * 0.45f);
                float pillW = Math.min(maxLblW, measurer.measureWidth(ref.label(), FontRole.UI_REGULAR, CHART_REF_FONT)) + 4f;
                HudWidgetNodes.emitFlat(canvas, new Rect(innerPlot.x() + 1f, labelY, pillW, refLineH), radius, refPillBg);
                canvas.text(
                    ref.label(),
                    innerPlot.x() + 3f,
                    labelY,
                    maxLblW,
                    FontRole.UI_REGULAR,
                    CHART_REF_FONT,
                    refLabelColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }

            // Optional stacked series legend
            if (hasLegend) {
                float ly = plotRect.bottom() + 4f;
                float lx = plotRect.x();
                float legendLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, CHART_REF_FONT);
                for (DebugHudState.LegendItem item : chart.legend()) {
                    int swatchColor = debug.tpsSeriesColor(item.seriesIndex());
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(lx, Math.round(ly + (CHART_LEGEND_H - CHART_SWATCH_SIZE) * 0.5f), CHART_SWATCH_SIZE, CHART_SWATCH_SIZE),
                        radius,
                        swatchColor
                    );
                    lx += CHART_SWATCH_SIZE + 4f;
                    float lw = measurer.measureWidth(item.label(), FontRole.UI_SEMIBOLD, CHART_REF_FONT);
                    canvas.text(
                        item.label(),
                        lx,
                        Math.round(ly + (CHART_LEGEND_H - legendLineH) * 0.5f),
                        lw + 2f,
                        FontRole.UI_SEMIBOLD,
                        CHART_REF_FONT,
                        theme.isHighContrast() ? theme.ink() : theme.muted(),
                        DrawCommand.TextAlign.LEFT,
                        false
                    );
                    lx += lw + 10f;
                }
            }
        }

        private static float emitStackedSegment(
            SceneCanvas canvas,
            float x,
            float bottomY,
            float w,
            float minY,
            float rawHeight,
            float radius,
            int color
        ) {
            if (rawHeight <= 0.35f || bottomY <= minY) {
                return bottomY;
            }
            float h = Math.min(rawHeight, bottomY - minY);
            float topY = bottomY - h;
            HudWidgetNodes.emitFlat(canvas, new Rect(x, topY, w, h), radius, color);
            return topY;
        }

        private void renderLightmapCard(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect cardRect,
            DebugHudState.LightmapCardData lightmap
        ) {
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, cardRect, true);

            float radius = theme.cornerRadius();
            int accent = theme.isHighContrast() ? theme.focus() : theme.debug().lightmapReticle();
            int divider = HudWidgetNodes.dividerColor(theme);

            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 3f, cardRect.y() + 4f, 2.5f, CHART_HEADER_H - 8f),
                radius,
                accent
            );
            float iconX = cardRect.x() + 10f;
            canvas.icon(
                IconId.THEME_LIGHT,
                iconX,
                Math.round(cardRect.y() + (CHART_HEADER_H - CARD_ICON_SIZE) * 0.5f),
                CARD_ICON_SIZE,
                HudWidgetNodes.resolveSocketIconColor(theme, accent),
                true
            );
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, CHART_TITLE_FONT);
            canvas.text(
                "LIGHTMAP",
                iconX + CARD_ICON_SIZE + 5f,
                Math.round(cardRect.y() + (CHART_HEADER_H - titleLineH) * 0.5f),
                74f,
                FontRole.UI_SEMIBOLD,
                CHART_TITLE_FONT,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
            String coordBadge = "B:" + lightmap.blockLight() + " S:" + lightmap.skyLight();
            float statLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, CHART_STAT_FONT);
            canvas.text(
                coordBadge,
                cardRect.right() - CHART_PAD_X - 64f,
                Math.round(cardRect.y() + (CHART_HEADER_H - statLineH) * 0.5f),
                64f,
                FontRole.UI_SEMIBOLD,
                CHART_STAT_FONT,
                HudWidgetNodes.resolveSemanticTextColor(theme, accent),
                DrawCommand.TextAlign.RIGHT,
                false
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 1f, cardRect.y() + CHART_HEADER_H, Math.max(0f, cardRect.width() - 2f), 1f),
                radius,
                divider
            );

            // Centered recessed 16x16 texture socket + ANCHOR_LIGHTMAP
            float wellSize = Math.min(LIGHTMAP_WELL_SIZE, cardRect.width() - CHART_PAD_X * 2f);
            float wellX = Math.round(cardRect.x() + (cardRect.width() - wellSize) * 0.5f);
            float wellY = cardRect.y() + CHART_HEADER_H + 8f;
            Rect wellRect = new Rect(wellX, wellY, wellSize, wellSize);
            HudWidgetNodes.paintRecessedSocket(canvas, theme, wellRect, 0);

            Rect texRect = new Rect(wellRect.x() + 3f, wellRect.y() + 3f, Math.max(8f, wellRect.width() - 6f), Math.max(8f, wellRect.height() - 6f));
            canvas.anchorMarker(ANCHOR_LIGHTMAP, texRect);

            // Crisp axis caption below texture socket
            float axisY = wellRect.bottom() + 6f;
            float axisLineH = measurer.lineHeight(FontRole.UI_REGULAR, LIGHTMAP_AXIS_FONT);
            canvas.text(
                "BLOCK 0..15  ·  SKY 0..15",
                cardRect.x() + CHART_PAD_X,
                Math.round(axisY + (16f - axisLineH) * 0.5f),
                cardRect.width() - CHART_PAD_X * 2f,
                FontRole.UI_REGULAR,
                LIGHTMAP_AXIS_FONT,
                theme.isHighContrast() ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.CENTER,
                true
            );
        }

        private float computeProfilerCardHeight(DebugHudState.ProfilerPieData pie) {
            float legendH = Math.max(1, pie.slices().size()) * PROFILER_ROW_H + 8f;
            float contentH = Math.max(PROFILER_DONUT_SIZE + 8f, legendH);
            return Math.max(PROFILER_CARD_MIN_H, CHART_HEADER_H + 12f + contentH);
        }

        private void renderProfilerCard(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect cardRect,
            DebugHudState.ProfilerPieData pie
        ) {
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, cardRect, true);

            float radius = theme.cornerRadius();
            DebugPalette debug = theme.debug();
            int accent = theme.isHighContrast() ? theme.focus() : debug.pieColor(0);
            int divider = HudWidgetNodes.dividerColor(theme);

            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 3f, cardRect.y() + 4f, 2.5f, CHART_HEADER_H - 8f),
                radius,
                accent
            );
            float iconX = cardRect.x() + 10f;
            canvas.icon(
                IconId.STATS,
                iconX,
                Math.round(cardRect.y() + (CHART_HEADER_H - CARD_ICON_SIZE) * 0.5f),
                CARD_ICON_SIZE,
                HudWidgetNodes.resolveSocketIconColor(theme, accent),
                true
            );
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, CHART_TITLE_FONT);
            String title = pie.pathTitle().isEmpty() ? "PROFILER" : ("PROFILER · " + pie.pathTitle());
            canvas.text(
                title,
                iconX + CARD_ICON_SIZE + 5f,
                Math.round(cardRect.y() + (CHART_HEADER_H - titleLineH) * 0.5f),
                Math.max(60f, cardRect.width() - 108f),
                FontRole.UI_SEMIBOLD,
                CHART_TITLE_FONT,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
            float hintLineH = measurer.lineHeight(FontRole.UI_REGULAR, CHART_REF_FONT);
            canvas.text(
                "[0..9] Drill",
                cardRect.right() - CHART_PAD_X - 64f,
                Math.round(cardRect.y() + (CHART_HEADER_H - hintLineH) * 0.5f),
                64f,
                FontRole.UI_REGULAR,
                CHART_REF_FONT,
                theme.isHighContrast() ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.RIGHT,
                false
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(cardRect.x() + 1f, cardRect.y() + CHART_HEADER_H, Math.max(0f, cardRect.width() - 2f), 1f),
                radius,
                divider
            );

            // Left donut socket + ANCHOR_PROFILER_DONUT + centered readout inside hollow ring
            float bodyTop = cardRect.y() + CHART_HEADER_H + 8f;
            float bodyH = Math.max(PROFILER_DONUT_SIZE, cardRect.bottom() - bodyTop - 8f);
            float donutY = Math.round(bodyTop + (bodyH - PROFILER_DONUT_SIZE) * 0.5f);
            Rect donutWell = new Rect(cardRect.x() + CHART_PAD_X, donutY, PROFILER_DONUT_SIZE, PROFILER_DONUT_SIZE);
            HudWidgetNodes.paintRecessedSocket(canvas, theme, donutWell, 0);
            canvas.anchorMarker(ANCHOR_PROFILER_DONUT, donutWell);

            // Center hole readout (sits cleanly inside 56% inner donut diameter)
            float holeW = PROFILER_DONUT_SIZE * 0.48f;
            float holeX = donutWell.x() + (donutWell.width() - holeW) * 0.5f;
            float pctLineH = measurer.lineHeight(FontRole.UI_BOLD, PROFILER_CENTER_PCT_FONT);
            float pathLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, PROFILER_CENTER_PATH_FONT);
            float centerBlockH = pctLineH + pathLineH + 1f;
            float centerY = Math.round(donutWell.y() + (donutWell.height() - centerBlockH) * 0.5f);
            canvas.text(
                pie.centerPercentText(),
                holeX,
                centerY,
                holeW,
                FontRole.UI_BOLD,
                PROFILER_CENTER_PCT_FONT,
                theme.ink(),
                DrawCommand.TextAlign.CENTER,
                true
            );
            canvas.text(
                pie.pathTitle(),
                holeX,
                centerY + pctLineH + 1f,
                holeW,
                FontRole.UI_SEMIBOLD,
                PROFILER_CENTER_PATH_FONT,
                theme.isHighContrast() ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.CENTER,
                true
            );

            // Right slice legend table (up to 8 slices)
            float legX = donutWell.right() + 10f;
            float legW = Math.max(72f, cardRect.right() - CHART_PAD_X - legX);
            float sliceLineH = measurer.lineHeight(FontRole.UI_REGULAR, PROFILER_SLICE_FONT);
            float rowY = bodyTop + 2f;

            for (int i = 0; i < pie.slices().size(); i++) {
                DebugHudState.PieSlice slice = pie.slices().get(i);
                int sliceColor = debug.pieColor(i);

                String idxLabel = "[" + slice.index() + "]";
                canvas.text(
                    idxLabel,
                    legX,
                    Math.round(rowY + (PROFILER_ROW_H - sliceLineH) * 0.5f),
                    18f,
                    FontRole.UI_REGULAR,
                    CHART_REF_FONT,
                    theme.isHighContrast() ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.LEFT,
                    false
                );

                HudWidgetNodes.emitFlat(
                    canvas,
                    new Rect(legX + 18f, Math.round(rowY + (PROFILER_ROW_H - PROFILER_SWATCH_SIZE) * 0.5f), PROFILER_SWATCH_SIZE, PROFILER_SWATCH_SIZE),
                    radius,
                    sliceColor
                );

                String pctStr = String.format(Locale.ROOT, "%.1f%%", slice.percent());
                float pctW = 36f;
                float nameX = legX + 18f + PROFILER_SWATCH_SIZE + 5f;
                float nameW = Math.max(24f, legX + legW - pctW - 4f - nameX);
                canvas.text(
                    slice.name(),
                    nameX,
                    Math.round(rowY + (PROFILER_ROW_H - sliceLineH) * 0.5f),
                    nameW,
                    FontRole.UI_REGULAR,
                    PROFILER_SLICE_FONT,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                canvas.text(
                    pctStr,
                    legX + legW - pctW,
                    Math.round(rowY + (PROFILER_ROW_H - sliceLineH) * 0.5f),
                    pctW,
                    FontRole.UI_SEMIBOLD,
                    PROFILER_SLICE_FONT,
                    theme.ink(),
                    DrawCommand.TextAlign.RIGHT,
                    false
                );
                rowY += PROFILER_ROW_H;
            }
        }

        private static void drawWarnDot(SceneCanvas canvas, UiTheme theme, float x, float y) {
            int warn = theme.isHighContrast() ? theme.focus() : theme.semantics().warning();
            HudWidgetNodes.emitFlat(canvas, new Rect(Math.round(x), Math.round(y), WARN_DOT_SIZE, WARN_DOT_SIZE), theme.cornerRadius(), warn);
        }

        private static int resolveGroupAccent(UiTheme theme, DebugHudState.GroupId group) {
            if (theme.isHighContrast()) {
                return theme.focus();
            }
            return switch (group) {
                case RUNTIME -> theme.primary();
                case SPATIAL -> theme.debug().axisZ();
                case WORLD -> theme.semantics().warning();
                case WORLD_ENGINE -> theme.semantics().info();
                case SYSTEM -> theme.debug().pie2();
                case TARGET -> theme.semantics().success();
                case EXTENSIONS -> theme.debug().pie5();
            };
        }

        private static int resolveAxisColor(UiTheme theme, DebugHudState.AxisTag axis) {
            if (theme.isHighContrast()) {
                return theme.focus();
            }
            return switch (axis) {
                case X -> theme.debug().axisX();
                case Y -> theme.debug().axisY();
                case Z -> theme.debug().axisZ();
                case NONE -> theme.muted();
            };
        }

        private static int resolveToneColor(UiTheme theme, DebugHudState.ValueTone tone) {
            if (theme.isHighContrast()) {
                return switch (tone) {
                    case PRIMARY, SUCCESS, WARNING, CRITICAL -> theme.focus();
                    case MUTED, QUIET -> theme.muted();
                    case NORMAL -> theme.ink();
                };
            }
            return switch (tone) {
                case NORMAL -> theme.ink();
                case MUTED -> theme.muted();
                case QUIET -> ColorUtil.withAlpha(theme.muted(), 0.78f);
                case PRIMARY -> HudWidgetNodes.resolveSemanticTextColor(theme, theme.primary());
                case SUCCESS -> HudWidgetNodes.resolveSemanticTextColor(theme, theme.semantics().success());
                case WARNING -> HudWidgetNodes.resolveSemanticTextColor(theme, theme.semantics().warning());
                case CRITICAL -> HudWidgetNodes.resolveSemanticTextColor(theme, theme.semantics().critical());
            };
        }

        private static int resolveHistogramBarColor(UiTheme theme, DebugHudState.ValueTone tone) {
            if (theme.isHighContrast()) {
                return tone == DebugHudState.ValueTone.CRITICAL || tone == DebugHudState.ValueTone.WARNING
                    ? theme.focus()
                    : theme.ink();
            }
            return switch (tone) {
                case CRITICAL -> theme.semantics().critical();
                case WARNING -> theme.semantics().warning();
                case PRIMARY -> theme.primary();
                case SUCCESS -> theme.semantics().success();
                case NORMAL, MUTED, QUIET -> theme.debug().chartBarBase();
            };
        }
    }
}

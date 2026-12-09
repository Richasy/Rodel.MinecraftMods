package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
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
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;

/**
 * Retained pure-Java view for the multiplayer Player Tab List overlay. Renders a top-center
 * architectural frosted glass plate with balanced multi-column rows, sharp recessed player face
 * sockets, theme-adapted rich text names, objective scores or sculpted ruby mini-hearts, and a
 * 5-bar architectural signal meter.
 */
public final class TabListHudView {
    public static final String ANCHOR_FACE_PREFIX = "hud_tab_face_";

    private final Box root;
    private final TabListPanelNode panelNode;
    private TabListHudState currentState = TabListHudState.EMPTY;

    public TabListHudView() {
        this.root = Ui.box().id("hud-tablist-root").fillSize();
        this.panelNode = new TabListPanelNode().id("hud-tablist-panel").visible(false);

        Box wrapper = Ui.box()
            .id("hud-tablist-wrapper")
            .absolute()
            .left(0f)
            .right(0f)
            .top(18f)
            .column()
            .alignItems(FlexAlign.CENTER)
            .children(panelNode);

        this.root.add(wrapper);
    }

    /**
     * Returns the canonical player face socket anchor identifier for {@code index}.
     */
    public static String faceAnchorId(int index) {
        return ANCHOR_FACE_PREFIX + index;
    }

    /**
     * Returns the retained root container node of this Tab List view.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied Tab List presentation state.
     */
    public TabListHudState state() {
        return currentState;
    }

    /**
     * Updates the retained Tab List view with {@code nextState}.
     *
     * @return {@code true} when layout structure changed, {@code false} for zero-layout visual updates
     */
    public boolean update(TabListHudState nextState) {
        TabListHudState resolved = nextState != null ? nextState : TabListHudState.EMPTY;
        boolean structural = !currentState.isStructurallyCompatible(resolved);
        boolean changed = !currentState.equals(resolved);
        this.currentState = resolved;
        panelNode.updateState(resolved, structural, changed);
        return structural;
    }

    private static final class TabListPanelNode extends UiNode<TabListPanelNode> {
        private static final float PAD_X = 10f;
        private static final float PAD_Y = 8f;
        private static final float COLUMN_GAP = 8f;
        private static final float ROW_HEIGHT = 24f;
        private static final float ROW_INSET_X = 4f;
        private static final float FACE_SIZE = 16f;
        private static final float FACE_FALLBACK_ICON_SIZE = 12f;
        private static final float NAME_GAP_LEFT = 7f;
        private static final float NAME_GAP_RIGHT = 8f;
        private static final float OBJECTIVE_PING_GAP = 8f;
        private static final float SCORE_COL_WIDTH = 46f;
        private static final float HEARTS_COL_WIDTH = 66f;
        private static final float COL_WIDTH_BASE = 204f;
        private static final float COL_WIDTH_SCORE = 248f;
        private static final float COL_WIDTH_HEARTS = 268f;
        private static final float HEADER_LINE_HEIGHT = 17f;
        private static final float FOOTER_LINE_HEIGHT = 17f;
        private static final float HEADER_FONT_SIZE = 12.5f;
        private static final float FOOTER_FONT_SIZE = 12f;
        private static final float NAME_FONT_SIZE = 12.5f;
        private static final float SCORE_FONT_SIZE = 12f;
        private static final float HEART_BADGE_FONT_SIZE = 11.5f;
        private static final float SECTION_GAP_TOP = 5f;
        private static final float SECTION_GAP_BOTTOM = 6f;
        private static final float MIN_HEADER_FOOTER_WIDTH = 240f;
        private static final float MAX_HEADER_FOOTER_WIDTH = 560f;
        private static final float PING_BAR_COUNT = 5f;
        private static final float PING_BAR_WIDTH = 2f;
        private static final float PING_BAR_GAP = 1.5f;
        private static final float PING_METER_WIDTH =
            PING_BAR_COUNT * PING_BAR_WIDTH + (PING_BAR_COUNT - 1f) * PING_BAR_GAP;
        private static final float PING_MAX_HEIGHT = 12f;
        private static final float SPECTATOR_ALPHA = 0.55f;
        private static final float MINI_HEART_W = 5f;
        private static final float MINI_HEART_H = 6f;
        private static final float MINI_HEART_GAP = 1.5f;
        private static final float MINI_HEART_ROW_W = 10f * MINI_HEART_W + 9f * MINI_HEART_GAP;

        private TabListHudState state = TabListHudState.EMPTY;

        void updateState(TabListHudState next, boolean structural, boolean changed) {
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
            if (!state.hasVisibleContent()) {
                return Size2f.ZERO;
            }
            int cols = state.columnCount();
            int rows = state.rowsPerColumn();
            float colWidth = state.hasObjective()
                ? (state.heartsObjective() ? COL_WIDTH_HEARTS : COL_WIDTH_SCORE)
                : COL_WIDTH_BASE;
            float gridW = cols > 0 ? cols * colWidth + (cols - 1) * COLUMN_GAP : 0f;

            float textW = 0f;
            for (HudRichText.Line line : state.headerLines()) {
                textW = Math.max(textW, HudRichText.measureLineWidth(line, measurer, HEADER_FONT_SIZE));
            }
            for (HudRichText.Line line : state.footerLines()) {
                textW = Math.max(textW, HudRichText.measureLineWidth(line, measurer, FOOTER_FONT_SIZE));
            }
            float bannerW = (!state.headerLines().isEmpty() || !state.footerLines().isEmpty())
                ? Math.max(MIN_HEADER_FOOTER_WIDTH, Math.min(MAX_HEADER_FOOTER_WIDTH, (float) Math.ceil(textW) + 16f))
                : 0f;

            float measuredW = Math.max(gridW, bannerW) + PAD_X * 2f;
            if (Float.isFinite(constraint.availableWidth()) && constraint.availableWidth() > 0f) {
                float maxAllowedW = Math.max(160f, constraint.availableWidth() - 36f);
                measuredW = Math.min(measuredW, maxAllowedW);
            }

            boolean hasHeader = !state.headerLines().isEmpty();
            boolean hasPlayers = rows > 0;
            boolean hasFooter = !state.footerLines().isEmpty();
            float measuredH = PAD_Y * 2f;
            if (hasHeader) {
                measuredH += state.headerLines().size() * HEADER_LINE_HEIGHT;
                if (hasPlayers || hasFooter) {
                    measuredH += SECTION_GAP_TOP + 1f + SECTION_GAP_BOTTOM;
                }
            }
            if (hasPlayers) {
                measuredH += rows * ROW_HEIGHT;
                if (hasFooter) {
                    measuredH += SECTION_GAP_TOP + 1f + SECTION_GAP_BOTTOM;
                }
            }
            if (hasFooter) {
                measuredH += state.footerLines().size() * FOOTER_LINE_HEIGHT;
            }

            float w = knownDimensions.hasWidth() ? knownDimensions.width() : measuredW;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!state.hasVisibleContent() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            float radius = theme.cornerRadius();
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, bounds(), true);

            float innerLeft = bounds().x() + PAD_X;
            float innerWidth = Math.max(0f, bounds().width() - PAD_X * 2f);
            float cursorY = bounds().y() + PAD_Y;
            int dividerColor = HudWidgetNodes.dividerColor(theme);

            boolean hasHeader = !state.headerLines().isEmpty();
            int playerCount = state.visiblePlayerCount();
            int cols = state.columnCount();
            int rows = state.rowsPerColumn();
            boolean hasPlayers = playerCount > 0 && cols > 0 && rows > 0;
            boolean hasFooter = !state.footerLines().isEmpty();

            if (hasHeader) {
                float lineH = measurer.lineHeight(FontRole.UI_REGULAR, HEADER_FONT_SIZE);
                for (HudRichText.Line headerLine : state.headerLines()) {
                    float textY = Math.round(cursorY + (HEADER_LINE_HEIGHT - lineH) * 0.5f);
                    HudRichText.renderLine(
                        canvas,
                        measurer,
                        theme,
                        headerLine,
                        innerLeft,
                        textY,
                        innerWidth,
                        HEADER_FONT_SIZE,
                        theme.ink(),
                        DrawCommand.TextAlign.CENTER,
                        true
                    );
                    cursorY += HEADER_LINE_HEIGHT;
                }
                if (hasPlayers || hasFooter) {
                    cursorY += SECTION_GAP_TOP;
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(innerLeft, Math.round(cursorY), innerWidth, 1f),
                        radius,
                        dividerColor
                    );
                    cursorY += 1f + SECTION_GAP_BOTTOM;
                }
            }

            if (hasPlayers) {
                float colWidth = Math.max(80f, (innerWidth - COLUMN_GAP * (cols - 1)) / cols);
                float gridTop = cursorY;
                float gridHeight = rows * ROW_HEIGHT;
                int rowRuleColor = theme.isHighContrast()
                    ? dividerColor
                    : ColorUtil.withAlpha(dividerColor, 0.55f);

                for (int c = 1; c < cols; c++) {
                    float sepX = Math.round(innerLeft + c * colWidth + (c - 1) * COLUMN_GAP + COLUMN_GAP * 0.5f);
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(sepX, gridTop + 2f, 1f, Math.max(0f, gridHeight - 4f)),
                        radius,
                        dividerColor
                    );
                }

                float nameLineH = measurer.lineHeight(FontRole.UI_REGULAR, NAME_FONT_SIZE);
                float scoreLineH = measurer.lineHeight(FontRole.UI_REGULAR, SCORE_FONT_SIZE);
                int baseScoreColor = theme.isHighContrast()
                    ? theme.primary()
                    : HudWidgetNodes.resolveSemanticTextColor(
                        theme,
                        theme.isLight() ? theme.semantics().warning() : theme.hud().vitalAbsorption()
                    );

                for (int i = 0; i < playerCount; i++) {
                    TabListHudState.PlayerEntry entry = state.players().get(i);
                    int col = i / rows;
                    int row = i % rows;
                    float colX = innerLeft + col * (colWidth + COLUMN_GAP);
                    float rowY = gridTop + row * ROW_HEIGHT;

                    if (row > 0) {
                        HudWidgetNodes.emitFlat(
                            canvas,
                            new Rect(
                                colX + ROW_INSET_X,
                                Math.round(rowY),
                                Math.max(0f, colWidth - ROW_INSET_X * 2f),
                                1f
                            ),
                            radius,
                            rowRuleColor
                        );
                    }

                    float rowLeft = colX + ROW_INSET_X;
                    float rowRight = colX + colWidth - ROW_INSET_X;

                    // 1. Left 16x16 sharp recessed player face socket
                    Rect faceRect = new Rect(
                        Math.round(rowLeft),
                        Math.round(rowY + (ROW_HEIGHT - FACE_SIZE) * 0.5f),
                        FACE_SIZE,
                        FACE_SIZE
                    );
                    HudWidgetNodes.paintRecessedSocket(canvas, theme, faceRect, 0);
                    if (entry.hasFace()) {
                        String anchorId = entry.anchorId().isBlank() ? faceAnchorId(i) : entry.anchorId();
                        canvas.anchorMarker(anchorId, faceRect);
                    } else {
                        int fallbackColor = entry.spectator()
                            ? ColorUtil.withAlpha(theme.muted(), SPECTATOR_ALPHA)
                            : theme.muted();
                        float iconOffset = (FACE_SIZE - FACE_FALLBACK_ICON_SIZE) * 0.5f;
                        canvas.icon(
                            IconId.PERSON,
                            faceRect.x() + iconOffset,
                            faceRect.y() + iconOffset,
                            FACE_FALLBACK_ICON_SIZE,
                            fallbackColor,
                            true
                        );
                    }

                    // 2. Far-right 5-bar architectural signal meter
                    float meterX = rowRight - PING_METER_WIDTH;
                    float meterBottom = Math.round(rowY + (ROW_HEIGHT + PING_MAX_HEIGHT) * 0.5f);
                    renderSignalMeter(canvas, theme, meterX, meterBottom, entry.latencyMs(), entry.spectator());

                    // 3. Optional objective column (hearts or integer score)
                    float nameRightEdge = meterX - NAME_GAP_RIGHT;
                    if (state.hasObjective()) {
                        float objRight = meterX - OBJECTIVE_PING_GAP;
                        if (state.heartsObjective()) {
                            float objW = Math.min(HEARTS_COL_WIDTH, Math.max(32f, colWidth * 0.34f));
                            float objX = objRight - objW;
                            if (!entry.spectator()) {
                                renderHeartsObjective(canvas, measurer, theme, entry, objX, rowY, objW, ROW_HEIGHT);
                            }
                            nameRightEdge = objX - NAME_GAP_RIGHT;
                        } else {
                            float objW = Math.min(SCORE_COL_WIDTH, Math.max(28f, colWidth * 0.28f));
                            float objX = objRight - objW;
                            if (!entry.spectator()) {
                                HudRichText.renderLine(
                                    canvas,
                                    measurer,
                                    theme,
                                    entry.scoreText(),
                                    objX,
                                    Math.round(rowY + (ROW_HEIGHT - scoreLineH) * 0.5f),
                                    objW,
                                    SCORE_FONT_SIZE,
                                    baseScoreColor,
                                    DrawCommand.TextAlign.RIGHT,
                                    true
                                );
                            }
                            nameRightEdge = objX - NAME_GAP_RIGHT;
                        }
                    }

                    // 4. Middle rich-text player display name
                    float nameX = faceRect.right() + NAME_GAP_LEFT;
                    float nameMaxW = Math.max(20f, nameRightEdge - nameX);
                    int nameInk = entry.spectator()
                        ? ColorUtil.withAlpha(theme.ink(), SPECTATOR_ALPHA)
                        : theme.ink();
                    HudRichText.renderLine(
                        canvas,
                        measurer,
                        theme,
                        entry.displayName(),
                        nameX,
                        Math.round(rowY + (ROW_HEIGHT - nameLineH) * 0.5f),
                        nameMaxW,
                        NAME_FONT_SIZE,
                        nameInk,
                        DrawCommand.TextAlign.LEFT,
                        true
                    );
                }

                cursorY += gridHeight;
                if (hasFooter) {
                    cursorY += SECTION_GAP_TOP;
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(innerLeft, Math.round(cursorY), innerWidth, 1f),
                        radius,
                        dividerColor
                    );
                    cursorY += 1f + SECTION_GAP_BOTTOM;
                }
            }

            if (hasFooter) {
                float lineH = measurer.lineHeight(FontRole.UI_REGULAR, FOOTER_FONT_SIZE);
                int footerInk = theme.isHighContrast() ? theme.ink() : theme.muted();
                for (HudRichText.Line footerLine : state.footerLines()) {
                    float textY = Math.round(cursorY + (FOOTER_LINE_HEIGHT - lineH) * 0.5f);
                    HudRichText.renderLine(
                        canvas,
                        measurer,
                        theme,
                        footerLine,
                        innerLeft,
                        textY,
                        innerWidth,
                        FOOTER_FONT_SIZE,
                        footerInk,
                        DrawCommand.TextAlign.CENTER,
                        true
                    );
                    cursorY += FOOTER_LINE_HEIGHT;
                }
            }
        }

        private static void renderHeartsObjective(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            TabListHudState.PlayerEntry entry,
            float colX,
            float rowY,
            float colW,
            float rowH
        ) {
            int hp = entry.healthValue();
            int displayed = entry.displayedHealthValue();
            int effectiveMax = Math.max(hp, displayed);
            float alphaScale = entry.spectator() ? SPECTATOR_ALPHA : 1.0f;
            float radius = theme.cornerRadius();

            if (effectiveMax > 20 || colW < MINI_HEART_ROW_W) {
                String hpText = Integer.toString(hp);
                float iconSize = 11f;
                float gap = 3f;
                float textW = (float) Math.ceil(measurer.measureWidth(hpText, FontRole.UI_BOLD, HEART_BADGE_FONT_SIZE));
                float badgeW = Math.min(colW, iconSize + gap + textW);
                float badgeX = colX + Math.max(0f, colW - badgeW);
                int heartAccent = entry.healthBlinking() ? theme.hud().vitalAbsorption() : theme.hud().vitalHeart();
                int iconColor = ColorUtil.withAlpha(
                    HudWidgetNodes.resolveSocketIconColor(theme, heartAccent),
                    alphaScale
                );
                int textColor = ColorUtil.withAlpha(
                    HudWidgetNodes.resolveSemanticTextColor(theme, heartAccent),
                    alphaScale
                );

                if (entry.healthBlinking() && !theme.isHighContrast()) {
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(badgeX - 3f, rowY + 4f, badgeW + 6f, Math.max(2f, rowH - 8f)),
                        radius,
                        ColorUtil.withAlpha(theme.hud().vitalAbsorption(), 0.22f * alphaScale)
                    );
                }

                canvas.icon(
                    IconId.HEART,
                    badgeX,
                    Math.round(rowY + (rowH - iconSize) * 0.5f),
                    iconSize,
                    iconColor,
                    true
                );
                float lineH = measurer.lineHeight(FontRole.UI_BOLD, HEART_BADGE_FONT_SIZE);
                float textX = badgeX + iconSize + gap;
                canvas.text(
                    hpText,
                    textX,
                    Math.round(rowY + (rowH - lineH) * 0.5f),
                    Math.max(12f, colX + colW - textX),
                    FontRole.UI_BOLD,
                    HEART_BADGE_FONT_SIZE,
                    textColor,
                    DrawCommand.TextAlign.LEFT,
                    false
                );
                return;
            }

            float startX = colX + colW - MINI_HEART_ROW_W;
            float pipY = Math.round(rowY + (rowH - MINI_HEART_H) * 0.5f);
            int rubyBase = ColorUtil.withAlpha(theme.hud().vitalHeart(), alphaScale);
            int inkContour = HudOverlayNodes.boldInkContour(theme, 1.0f);
            int rubyTop = theme.isHighContrast() ? rubyBase : ColorUtil.lerp(rubyBase, theme.bevelHighlight(), 0.26f);
            int rubyBot = theme.isHighContrast() ? rubyBase : ColorUtil.lerp(rubyBase, inkContour, 0.24f);
            int blinkAccent = ColorUtil.withAlpha(theme.hud().vitalAbsorption(), alphaScale);
            int emptyFill = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.hud().slotBorder(), 0.36f * alphaScale);
            int contourColor = entry.healthBlinking()
                ? blinkAccent
                : (theme.isHighContrast()
                    ? theme.edge()
                    : ColorUtil.withAlpha(HudOverlayNodes.boldInkContour(theme, 0.78f), alphaScale));
            int specCatch = ColorUtil.withAlpha(theme.bevelHighlight(), 0.76f * alphaScale);

            for (int h = 0; h < 10; h++) {
                int threshold = (h + 1) * 2;
                float px = startX + h * (MINI_HEART_W + MINI_HEART_GAP);
                Rect pip = new Rect(px, pipY, MINI_HEART_W, MINI_HEART_H);

                HudWidgetNodes.emitFlat(canvas, pip.outset(0.5f), radius, contourColor);
                HudWidgetNodes.emitFlat(canvas, pip, radius, emptyFill);

                if (hp >= threshold) {
                    canvas.surface(pip, radius, rubyTop, rubyBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    if (!theme.isHighContrast()) {
                        HudWidgetNodes.emitFlat(canvas, new Rect(px, pipY, MINI_HEART_W, 1f), radius, specCatch);
                    }
                } else if (hp == threshold - 1) {
                    float halfW = MINI_HEART_W * 0.5f;
                    Rect leftHalf = new Rect(px, pipY, halfW, MINI_HEART_H);
                    canvas.surface(leftHalf, radius, rubyTop, rubyBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    if (!theme.isHighContrast()) {
                        HudWidgetNodes.emitFlat(canvas, new Rect(px, pipY, halfW, 1f), radius, specCatch);
                    }
                    if (entry.healthBlinking() && displayed >= threshold) {
                        HudWidgetNodes.emitFlat(
                            canvas,
                            new Rect(px + halfW, pipY, halfW, MINI_HEART_H),
                            radius,
                            blinkAccent
                        );
                    }
                } else if (entry.healthBlinking() && displayed >= threshold) {
                    HudWidgetNodes.emitFlat(canvas, pip, radius, blinkAccent);
                } else if (entry.healthBlinking() && displayed == threshold - 1) {
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(px, pipY, MINI_HEART_W * 0.5f, MINI_HEART_H),
                        radius,
                        blinkAccent
                    );
                }
            }
        }

        private static void renderSignalMeter(
            SceneCanvas canvas,
            UiTheme theme,
            float meterX,
            float meterBottom,
            int latencyMs,
            boolean spectator
        ) {
            int litBars;
            int activeColor;
            if (latencyMs < 0) {
                litBars = 0;
                activeColor = theme.quiet();
            } else if (latencyMs < 150) {
                litBars = 5;
                activeColor = theme.semantics().success();
            } else if (latencyMs < 300) {
                litBars = 4;
                activeColor = theme.isHighContrast()
                    ? theme.semantics().success()
                    : ColorUtil.lerp(theme.semantics().success(), theme.semantics().warning(), 0.28f);
            } else if (latencyMs < 600) {
                litBars = 3;
                activeColor = theme.semantics().warning();
            } else if (latencyMs < 1000) {
                litBars = 2;
                activeColor = theme.isHighContrast()
                    ? theme.semantics().warning()
                    : ColorUtil.lerp(theme.semantics().warning(), theme.semantics().critical(), 0.50f);
            } else {
                litBars = 1;
                activeColor = theme.semantics().critical();
            }

            float alphaScale = spectator ? SPECTATOR_ALPHA : 1.0f;
            int litColor = ColorUtil.withAlpha(
                HudWidgetNodes.resolveSocketIconColor(theme, activeColor),
                alphaScale
            );
            int unlitColor = theme.isHighContrast()
                ? ColorUtil.withAlpha(theme.quiet(), alphaScale)
                : ColorUtil.withAlpha(theme.muted(), (theme.isLight() ? 0.30f : 0.26f) * alphaScale);
            float radius = theme.cornerRadius();

            for (int b = 0; b < 5; b++) {
                float barH = 4f + b * 2f;
                float barX = meterX + b * (PING_BAR_WIDTH + PING_BAR_GAP);
                Rect bar = new Rect(barX, meterBottom - barH, PING_BAR_WIDTH, barH);
                HudWidgetNodes.emitFlat(canvas, bar, radius, b < litBars ? litColor : unlitColor);
            }
        }
    }
}

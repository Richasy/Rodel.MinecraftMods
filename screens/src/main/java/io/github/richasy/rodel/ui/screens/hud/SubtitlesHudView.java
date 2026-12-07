package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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

import java.util.List;
import java.util.Objects;

/**
 * Retained bottom-right spatial sound subtitles HUD rendered on a tight-fitting translucent
 * architectural frosted plate with 1px horizontal hairline dividers, dedicated left/right
 * directional chevron gutters, and zero-layout intensity decay updates.
 */
public final class SubtitlesHudView {
    private static final float RIGHT_OFFSET = 20f;

    private final Box root;
    private final SubtitlesPlateNode plateNode;
    private SubtitlesHudState currentState = SubtitlesHudState.EMPTY;

    public SubtitlesHudView() {
        this.root = Ui.box().id("hud-subtitles-root").fillSize();
        this.plateNode = new SubtitlesPlateNode()
            .id("hud-subtitles-plate")
            .absolute()
            .right(RIGHT_OFFSET)
            .bottom(SubtitlesHudState.DEFAULT_BOTTOM_OFFSET)
            .visible(false);
        this.root.children(plateNode);
    }

    /**
     * Returns the retained root container node of this Subtitles HUD.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied Subtitles HUD snapshot.
     */
    public SubtitlesHudState state() {
        return currentState;
    }

    /**
     * Applies a new subtitles snapshot. Returns {@code true} only when visibility, entry count,
     * {@code bottomOffsetLogical}, or text labels change; intensity-only decay and direction
     * changes update visuals strictly without triggering Taffy layout.
     */
    public boolean update(SubtitlesHudState nextState) {
        SubtitlesHudState resolved = Objects.requireNonNull(nextState, "nextState");
        boolean structural = !currentState.isStructurallyCompatible(resolved);

        boolean hasEntries = !resolved.entries().isEmpty();
        boolean offsetChanged = Math.abs(currentState.bottomOffsetLogical() - resolved.bottomOffsetLogical()) > 0.01f;
        if (offsetChanged) {
            plateNode.bottom(resolved.bottomOffsetLogical());
        }
        plateNode.visible(hasEntries);
        plateNode.updateEntries(resolved.entries(), structural);

        this.currentState = resolved;
        return structural;
    }

    private static final class SubtitlesPlateNode extends UiNode<SubtitlesPlateNode> {
        static final float MIN_WIDTH = 180f;
        static final float MAX_WIDTH = 340f;
        static final float ROW_HEIGHT = 24f;
        private static final float PAD_X = 8f;
        private static final float PAD_Y = 4f;
        private static final float GUTTER_WIDTH = 16f;
        private static final float TEXT_GUTTER_GAP = 6f;
        private static final float CHEVRON_SIZE = 12f;
        private static final float FONT_SIZE = 12.5f;

        private List<SubtitlesHudState.SubtitleEntry> entries = List.of();

        SubtitlesPlateNode() {
            shrink(0f);
        }

        void updateEntries(List<SubtitlesHudState.SubtitleEntry> nextEntries, boolean structural) {
            boolean contentChanged = !this.entries.equals(nextEntries);
            this.entries = nextEntries;
            if (structural) {
                markLayoutDirty();
            } else if (contentChanged) {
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
            if (entries.isEmpty()) {
                return Size2f.ZERO;
            }
            float widestText = 0f;
            for (SubtitlesHudState.SubtitleEntry entry : entries) {
                widestText = Math.max(
                    widestText,
                    measurer.measureWidth(entry.text(), FontRole.UI_REGULAR, FONT_SIZE)
                );
            }
            float contentWidth = PAD_X * 2f
                + GUTTER_WIDTH * 2f
                + TEXT_GUTTER_GAP * 2f
                + (float) Math.ceil(widestText);
            float measuredW = Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, contentWidth));
            float measuredH = PAD_Y * 2f + entries.size() * ROW_HEIGHT;
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : measuredW;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (entries.isEmpty() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.cornerRadius();
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, bounds(), true);

            int dividerColor = HudWidgetNodes.dividerColor(theme);
            int chevronBaseColor = theme.isHighContrast()
                ? theme.primary()
                : HudWidgetNodes.resolveSemanticTextColor(theme, theme.primary());
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, FONT_SIZE);

            float innerLeft = bounds().x() + PAD_X;
            float innerRight = bounds().right() - PAD_X;
            float innerWidth = Math.max(0f, innerRight - innerLeft);
            float textX = innerLeft + GUTTER_WIDTH + TEXT_GUTTER_GAP;
            float textMaxW = Math.max(24f, innerWidth - GUTTER_WIDTH * 2f - TEXT_GUTTER_GAP * 2f);

            for (int i = 0; i < entries.size(); i++) {
                SubtitlesHudState.SubtitleEntry entry = entries.get(i);
                float rowY = bounds().y() + PAD_Y + i * ROW_HEIGHT;
                if (i > 0) {
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(innerLeft, Math.round(rowY), innerWidth, 1f),
                        radius,
                        dividerColor
                    );
                }

                float intensity = entry.intensity();
                int textColor = ColorUtil.withAlpha(theme.ink(), intensity);
                canvas.text(
                    entry.text(),
                    textX,
                    Math.round(rowY + (ROW_HEIGHT - lineH) * 0.5f),
                    textMaxW,
                    FontRole.UI_REGULAR,
                    FONT_SIZE,
                    textColor,
                    DrawCommand.TextAlign.CENTER,
                    true
                );

                float chevronY = Math.round(rowY + (ROW_HEIGHT - CHEVRON_SIZE) * 0.5f);
                int chevronColor = ColorUtil.withAlpha(chevronBaseColor, intensity);
                if (entry.direction() == SubtitlesHudState.Direction.LEFT) {
                    float chevronX = innerLeft + (GUTTER_WIDTH - CHEVRON_SIZE) * 0.5f;
                    canvas.icon(IconId.CHEVRON_LEFT, chevronX, chevronY, CHEVRON_SIZE, chevronColor, true);
                } else if (entry.direction() == SubtitlesHudState.Direction.RIGHT) {
                    float chevronX = innerRight - GUTTER_WIDTH + (GUTTER_WIDTH - CHEVRON_SIZE) * 0.5f;
                    canvas.icon(IconId.CHEVRON_RIGHT, chevronX, chevronY, CHEVRON_SIZE, chevronColor, true);
                }
            }
        }
    }
}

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
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.List;
import java.util.Objects;

/**
 * Retained bottom-left unfocused HUD console log stream rendered inside a calm translucent
 * terminal surface modulated by the highest visible line opacity, with crisp unobstructed text
 * rows and zero-layout opacity fade updates.
 */
public final class ChatHudView {
    static final float LEFT_OFFSET = 18f;
    static final float CHAT_FONT_SIZE = 12.5f;
    static final float LINE_HEIGHT = 18f;
    static final float PAD_Y = 7f;
    static final float LEFT_TEXT_INSET = 12f;
    static final float RIGHT_PAD = 10f;
    static final float NOTICE_HEIGHT = 22f;
    static final float NOTICE_GAP = 4f;
    static final float CENTER_COLUMN_GUTTER = 16f;
    static final float MIN_SIDE_LANE_WIDTH = 300f;
    static final float NARROW_STACK_CLEARANCE_GAP = 12f;

    /**
     * Resolved unfocused chat placement guaranteeing zero horizontal or vertical overlap with the
     * centered bottom HUD stack (ActionBar, Held-Item banner, Vitals, and Hotbar) across all
     * viewport aspect ratios and GUI scales.
     */
    public record UnfocusedPlacement(float widthLogical, float bottomOffsetLogical) {}

    private final Box root;
    private final ChatHudPlateNode plateNode;
    private ChatHudState.ChatFeedState currentState = ChatHudState.ChatFeedState.EMPTY;

    public ChatHudView() {
        this.root = Ui.box().id("hud-chat-root").fillSize();
        this.plateNode = new ChatHudPlateNode()
            .id("hud-chat-plate")
            .absolute()
            .left(LEFT_OFFSET)
            .bottom(ChatHudState.DEFAULT_BOTTOM_OFFSET_LOGICAL)
            .visible(false);
        this.root.children(plateNode);
    }

    /**
     * Returns the retained root container node of the unfocused chat HUD.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied unfocused chat feed snapshot.
     */
    public ChatHudState.ChatFeedState state() {
        return currentState;
    }

    /**
     * Applies {@code nextState} to the retained unfocused chat view. Opacity fade ticks and
     * same-count line refreshes update visuals only with zero Taffy layout recomputation.
     *
     * @return {@code true} if structural layout changed, {@code false} for visual-only updates
     */
    public boolean update(ChatHudState.ChatFeedState nextState) {
        ChatHudState.ChatFeedState resolved = Objects.requireNonNull(nextState, "nextState");
        boolean structural = !currentState.isStructurallyCompatible(resolved);

        boolean showPlate = resolved.hasUnfocusedContent();
        boolean offsetChanged = Math.abs(currentState.bottomOffsetLogical() - resolved.bottomOffsetLogical()) > 0.01f;
        if (offsetChanged) {
            plateNode.bottom(resolved.bottomOffsetLogical());
        }
        plateNode.visible(showPlate);
        plateNode.updateFeed(resolved, structural);

        this.currentState = resolved;
        return structural;
    }

    /**
     * Solves unfocused chat width and bottom offset against the viewport width and active
     * bottom-center HUD stack height. On standard/wide viewports (e.g., 1280 logical width at 4K
     * GUI scale 6 or 1080p GUI scale 3), clamps width cleanly left of the centered ActionBar/Vitals
     * column with a 16px gutter; on narrow viewports where the left lane is narrower than 300px,
     * keeps a comfortable readable width and lifts chat cleanly above the bottom-center stack.
     */
    public static UnfocusedPlacement resolveUnfocusedPlacement(
        float desiredWidthLogical,
        float viewportWidthLogical,
        float baseBottomLogical,
        float bottomCenterStackHeightLogical
    ) {
        float desired = Float.isFinite(desiredWidthLogical)
            ? Math.max(120f, desiredWidthLogical)
            : ChatHudState.DEFAULT_WIDTH_LOGICAL;
        float baseBottom = Float.isFinite(baseBottomLogical)
            ? Math.max(0f, baseBottomLogical)
            : ChatHudState.DEFAULT_BOTTOM_OFFSET_LOGICAL;
        if (!Float.isFinite(viewportWidthLogical) || viewportWidthLogical <= 0f) {
            return new UnfocusedPlacement(desired, baseBottom);
        }
        float centerLeft = (viewportWidthLogical - HudView.CORE_WIDTH) * 0.5f;
        float maxSideWidth = centerLeft - LEFT_OFFSET - CENTER_COLUMN_GUTTER;
        if (maxSideWidth >= MIN_SIDE_LANE_WIDTH) {
            return new UnfocusedPlacement(Math.max(120f, Math.min(desired, maxSideWidth)), baseBottom);
        }
        float narrowMaxWidth = Math.max(240f, viewportWidthLogical - LEFT_OFFSET * 2f);
        float resolvedWidth = Math.max(120f, Math.min(desired, narrowMaxWidth));
        float stackHeight = Float.isFinite(bottomCenterStackHeightLogical)
            ? Math.max(0f, bottomCenterStackHeightLogical)
            : 0f;
        float resolvedBottom = stackHeight > 0f
            ? Math.max(baseBottom, stackHeight + NARROW_STACK_CLEARANCE_GAP)
            : baseBottom;
        return new UnfocusedPlacement(resolvedWidth, resolvedBottom);
    }

    /**
     * Paints the calm translucent terminal backdrop shared by the unfocused HUD stream and the
     * unified focused console window.
     */
    static void paintTerminalBackdrop(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        boolean frostedBackdrop
    ) {
        if (bounds.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(
                bounds,
                radius,
                theme.surface(),
                theme.surface(),
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            return;
        }
        if (frostedBackdrop && bounds.width() > 6f && bounds.height() > 6f) {
            Rect blurBounds = new Rect(
                bounds.x() + 1.5f,
                bounds.y() + 1.5f,
                Math.max(2f, bounds.width() - 3f),
                Math.max(2f, bounds.height() - 3f)
            );
            canvas.localBlur(
                blurBounds,
                1.0f,
                0.92f,
                theme.hud().blurTint(),
                theme.isLight() ? 0.24f : 0.20f,
                theme.isLight()
            );
        }
        int bodyFill = theme.isLight()
            ? ColorUtil.withAlpha(theme.surface(), 0.64f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.shadow(), 0.48f), 0.76f);
        HudWidgetNodes.emitFlat(canvas, bounds, radius, bodyFill);
    }

    /**
     * Paints a crisp 1px outer frame around a terminal container with no heavy dark underside bar.
     */
    static void paintTerminalFrame(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        boolean focused
    ) {
        if (bounds.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            int borderColor = focused ? theme.focus() : theme.edge();
            canvas.surface(
                bounds,
                radius,
                0,
                0,
                2.0f,
                borderColor,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            return;
        }
        int borderColor = theme.isLight()
            ? ColorUtil.withAlpha(theme.edge(), focused ? 0.88f : 0.70f)
            : ColorUtil.withAlpha(theme.edge(), focused ? 0.78f : 0.58f);
        canvas.surface(bounds, radius, 0, 0, 1.0f, borderColor, BevelStyle.FLAT, 0, 0, 0);
        int topHighlight = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.16f);
        HudWidgetNodes.emitFlat(
            canvas,
            new Rect(bounds.x() + 1f, bounds.y() + 1f, Math.max(0f, bounds.width() - 2f), 1.0f),
            radius,
            topHighlight
        );
    }

    /**
     * Renders one clean terminal output line with {@link HudRichText#renderLine} at 12.5f logical
     * size and no arbitrary left-edge color bars.
     */
    static void paintChatRow(
        SceneCanvas canvas,
        TextMeasurer measurer,
        UiTheme theme,
        List<ChatHudState.ChatLineEntry> lines,
        int index,
        int renderedCount,
        float leftEdge,
        float rightEdge,
        float rowY,
        float rowHeight,
        float lineTextHeight,
        boolean applyLineOpacity
    ) {
        ChatHudState.ChatLineEntry entry = lines.get(index);
        float opacity = applyLineOpacity ? entry.opacity() : 1f;
        if (opacity <= ChatHudState.OPACITY_EPSILON) {
            return;
        }
        boolean pushedOpacity = opacity < 0.999f;
        if (pushedOpacity) {
            canvas.pushTransform(0f, 0f, opacity);
        }
        try {
            float textX = leftEdge + LEFT_TEXT_INSET;
            float textMaxW = Math.max(24f, rightEdge - textX);
            float textY = Math.round(rowY + (rowHeight - lineTextHeight) * 0.5f);
            HudRichText.renderLine(
                canvas,
                measurer,
                theme,
                entry.content(),
                textX,
                textY,
                textMaxW,
                CHAT_FONT_SIZE,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        } finally {
            if (pushedOpacity) {
                canvas.popTransform();
            }
        }
    }

    /**
     * Paints a compact semantic banner strip inside a chat panel (used for restricted chat and
     * queued-message notices).
     */
    static void paintNoticeStrip(
        SceneCanvas canvas,
        TextMeasurer measurer,
        UiTheme theme,
        Rect stripRect,
        IconId icon,
        String message,
        int accentColor,
        int surfaceTint
    ) {
        if (stripRect.isEmpty() || message.isBlank()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (!theme.isHighContrast()) {
            HudWidgetNodes.emitFlat(canvas, stripRect, radius, surfaceTint);
        } else {
            HudWidgetNodes.emitFlat(canvas, stripRect, radius, theme.surface());
        }
        float iconSize = 12f;
        float iconX = stripRect.x() + 8f;
        float iconY = Math.round(stripRect.y() + (stripRect.height() - iconSize) * 0.5f);
        int resolvedAccent = HudWidgetNodes.resolveSemanticTextColor(theme, accentColor);
        canvas.icon(icon, iconX, iconY, iconSize, resolvedAccent, true);

        float textX = iconX + iconSize + 5f;
        float textMaxW = Math.max(24f, stripRect.right() - textX - 6f);
        float fontSize = 11.5f;
        float lineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        canvas.text(
            message,
            textX,
            Math.round(stripRect.y() + (stripRect.height() - lineH) * 0.5f),
            textMaxW,
            FontRole.UI_SEMIBOLD,
            fontSize,
            theme.isHighContrast() ? theme.ink() : resolvedAccent,
            DrawCommand.TextAlign.LEFT,
            true
        );
    }

    private static final class ChatHudPlateNode extends UiNode<ChatHudPlateNode> {
        private ChatHudState.ChatFeedState feed = ChatHudState.ChatFeedState.EMPTY;

        ChatHudPlateNode() {
            shrink(0f);
        }

        void updateFeed(ChatHudState.ChatFeedState next, boolean structural) {
            boolean changed = !this.feed.equals(next);
            this.feed = next;
            if (structural) {
                markLayoutDirty();
            } else if (changed) {
                markVisualDirty();
            }
        }

        private float extraNoticeHeight() {
            float extra = 0f;
            if (feed.restrictedNotice() != null) {
                extra += NOTICE_HEIGHT + (feed.visibleLines().isEmpty() && feed.queueNotice() == null ? 0f : NOTICE_GAP);
            }
            if (feed.queueNotice() != null) {
                extra += NOTICE_HEIGHT + (feed.visibleLines().isEmpty() ? 0f : NOTICE_GAP);
            }
            return extra;
        }

        private int renderedLineCount() {
            int count = feed.visibleLines().size();
            if (count == 0) {
                return 0;
            }
            float availH = Math.max(LINE_HEIGHT, feed.maxHeightLogical() - PAD_Y * 2f - extraNoticeHeight());
            int maxFit = Math.max(1, (int) Math.floor(availH / LINE_HEIGHT));
            return Math.min(count, maxFit);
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
            if (!feed.hasUnfocusedContent()) {
                return Size2f.ZERO;
            }
            int lines = renderedLineCount();
            float measuredH = Math.min(
                feed.maxHeightLogical(),
                PAD_Y * 2f + extraNoticeHeight() + lines * LINE_HEIGHT
            );
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : feed.widthLogical();
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!feed.hasUnfocusedContent() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            String restricted = feed.restrictedNotice();
            String queue = feed.queueNotice();
            float plateOpacity = (restricted != null || queue != null)
                ? 1f
                : feed.maxLineOpacity();
            if (plateOpacity <= ChatHudState.OPACITY_EPSILON) {
                return;
            }

            boolean pushedPlate = plateOpacity < 0.999f;
            if (pushedPlate) {
                canvas.pushTransform(0f, 0f, plateOpacity);
            }
            try {
                paintTerminalBackdrop(canvas, theme, bounds(), true);
                paintTerminalFrame(canvas, theme, bounds(), false);
            } finally {
                if (pushedPlate) {
                    canvas.popTransform();
                }
            }

            float innerX = bounds().x() + 4f;
            float innerW = Math.max(0f, bounds().width() - 8f);
            float topCursor = bounds().y() + PAD_Y;
            float bottomCursor = bounds().bottom() - PAD_Y;

            if (restricted != null) {
                Rect noticeRect = new Rect(innerX, topCursor, innerW, NOTICE_HEIGHT);
                paintNoticeStrip(
                    canvas,
                    measurer,
                    theme,
                    noticeRect,
                    IconId.WARNING,
                    restricted,
                    theme.semantics().warning(),
                    theme.semantics().warningSurface()
                );
                topCursor += NOTICE_HEIGHT + NOTICE_GAP;
            }

            if (queue != null) {
                Rect queueRect = new Rect(innerX, bottomCursor - NOTICE_HEIGHT, innerW, NOTICE_HEIGHT);
                paintNoticeStrip(
                    canvas,
                    measurer,
                    theme,
                    queueRect,
                    IconId.INFO,
                    queue,
                    theme.semantics().info(),
                    ColorUtil.withAlpha(theme.semantics().infoSurface(), theme.isLight() ? 0.85f : 0.78f)
                );
                bottomCursor -= NOTICE_HEIGHT + NOTICE_GAP;
            }

            List<ChatHudState.ChatLineEntry> visibleLines = feed.visibleLines();
            int count = renderedLineCount();
            float viewportH = Math.max(0f, bottomCursor - topCursor);
            if (count > 0 && viewportH > 1f) {
                Rect contentClip = new Rect(
                    bounds().x() + 1f,
                    topCursor,
                    Math.max(0f, bounds().width() - 2f),
                    viewportH
                );
                float lineTextH = measurer.lineHeight(FontRole.UI_REGULAR, CHAT_FONT_SIZE);
                float rightEdge = bounds().right() - RIGHT_PAD;

                canvas.pushClip(contentClip);
                try {
                    for (int i = 0; i < count; i++) {
                        float rowY = bottomCursor - (i + 1) * LINE_HEIGHT;
                        paintChatRow(
                            canvas,
                            measurer,
                            theme,
                            visibleLines,
                            i,
                            count,
                            bounds().x(),
                            rightEdge,
                            rowY,
                            LINE_HEIGHT,
                            lineTextH,
                            true
                        );
                    }
                } finally {
                    canvas.popClip();
                }
            }
        }
    }
}

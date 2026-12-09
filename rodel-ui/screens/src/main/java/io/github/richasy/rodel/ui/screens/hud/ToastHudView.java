package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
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
import io.github.richasy.rodel.ui.screens.hud.ToastHudState.NowPlayingCard;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState.ToastCard;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState.ToastKind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Retained pure-Java view for all in-game notification toasts and the left-anchored Now Playing
 * pill. Drives slide-in/out motion purely through {@link SceneCanvas#pushTransform(float, float, float)}
 * with zero Taffy layout recomputes during animation frames and instant snapping under reduced
 * motion or High-Contrast themes.
 */
public final class ToastHudView {
    public static final String ANCHOR_ITEM_PREFIX = "hud_toast_item_";
    public static final String ANCHOR_SUBITEM_SUFFIX = "_sub";

    private final Box root;
    private final ToastOverlayNode overlayNode;
    private ToastHudState currentState = ToastHudState.EMPTY;

    public ToastHudView() {
        this.root = Ui.box().id("hud-toast-root").fillSize();
        this.overlayNode = new ToastOverlayNode()
            .id("hud-toast-overlay")
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .visible(false);
        this.root.add(overlayNode);
    }

    /**
     * Returns the canonical primary item anchor identifier for toast {@code index}.
     */
    public static String itemAnchorId(int index) {
        return ANCHOR_ITEM_PREFIX + index;
    }

    /**
     * Returns the canonical secondary item badge anchor identifier derived from {@code anchorId}.
     */
    public static String subItemAnchorId(String anchorId) {
        return anchorId + ANCHOR_SUBITEM_SUFFIX;
    }

    /**
     * Returns the retained root container node of this Toast HUD view.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied Toast HUD presentation state.
     */
    public ToastHudState state() {
        return currentState;
    }

    /**
     * Updates the retained Toast HUD with {@code nextState}.
     *
     * @return {@code true} when toast slot structure changed, {@code false} for zero-layout visual ticks
     */
    public boolean update(ToastHudState nextState) {
        ToastHudState resolved = nextState != null ? nextState : ToastHudState.EMPTY;
        boolean structural = !currentState.isStructurallyCompatible(resolved);
        boolean changed = !currentState.equals(resolved);
        this.currentState = resolved;
        overlayNode.updateState(resolved, changed);
        return structural;
    }

    private static final class ToastOverlayNode extends UiNode<ToastOverlayNode> {
        private static final float RIGHT_MARGIN = 18f;
        private static final float TOP_MARGIN = 18f;
        private static final float SLOT_PITCH = 68f;
        private static final float CARD_GAP = 8f;
        private static final float MIN_CARD_WIDTH = 316f;
        private static final float MAX_CARD_WIDTH = 364f;
        private static final float BASE_CARD_HEIGHT = 60f;
        private static final float ICON_LEFT_PAD = 12f;
        private static final float CARD_PAD_Y = 6f;
        private static final float ICON_REGION_SIZE = 48f;
        private static final float PRIMARY_ITEM_ANCHOR_SIZE = 48f;
        private static final float RECIPE_PRIMARY_ANCHOR_SIZE = 42f;
        private static final float FACE_ANCHOR_SIZE = 40f;
        private static final float SUB_ANCHOR_SIZE = 22f;
        private static final float FALLBACK_ICON_SIZE = 32f;
        private static final float TEXT_GAP = 11f;
        private static final float RIGHT_TEXT_PAD = 14f;
        private static final float TITLE_FONT_SIZE = 13f;
        private static final float BODY_FONT_SIZE = 11.5f;
        private static final float TITLE_BODY_GAP = 3f;
        private static final float BODY_LINE_GAP = 2f;
        private static final float PROGRESS_HEIGHT = 4f;
        private static final float SLIDE_OVERSHOOT = 8f;

        private static final float LEFT_MARGIN = 18f;
        private static final float BOTTOM_MARGIN = 20f;
        private static final float NOW_PLAYING_HEIGHT = 38f;
        private static final float NOW_PLAYING_LEFT_PAD = 12f;
        private static final float NOW_PLAYING_ICON_SIZE = 22f;
        private static final float NOW_PLAYING_TEXT_GAP = 9f;
        private static final float NOW_PLAYING_RIGHT_PAD = 14f;
        private static final float NOW_PLAYING_FONT_SIZE = 12.5f;
        private static final float NOW_PLAYING_MIN_WIDTH = 176f;
        private static final float NOW_PLAYING_MAX_WIDTH = 340f;

        private ToastHudState state = ToastHudState.EMPTY;
        private boolean reducedMotion;

        void updateState(ToastHudState next, boolean changed) {
            this.state = next;
            visible(next.hasVisibleContent());
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            this.reducedMotion = instant;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!state.hasVisibleContent() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            UiRoot r = root();
            boolean isReduced = reducedMotion || (r != null && r.motion().isReducedMotion());
            boolean snapMotion = isReduced || theme.isHighContrast();

            renderRightToasts(canvas, measurer, theme, snapMotion);

            NowPlayingCard nowPlaying = state.nowPlaying();
            if (nowPlaying != null && nowPlaying.isVisible()) {
                renderNowPlaying(canvas, measurer, theme, nowPlaying, snapMotion);
            }
        }

        private void renderRightToasts(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            boolean snapMotion
        ) {
            List<ToastCard> cards = state.rightToasts();
            if (cards.isEmpty()) {
                return;
            }

            List<Integer> order = new ArrayList<>(cards.size());
            for (int i = 0; i < cards.size(); i++) {
                if (cards.get(i).isVisible()) {
                    order.add(i);
                }
            }
            if (order.isEmpty()) {
                return;
            }
            order.sort(Comparator.comparingInt(idx -> cards.get(idx).slotIndex()));

            float titleH = measurer.lineHeight(FontRole.UI_SEMIBOLD, TITLE_FONT_SIZE);
            float bodyH = measurer.lineHeight(FontRole.UI_REGULAR, BODY_FONT_SIZE);
            float maxViewportCardW = Math.max(180f, Math.min(MAX_CARD_WIDTH, bounds().width() - RIGHT_MARGIN * 2f));
            float minViewportCardW = Math.min(MIN_CARD_WIDTH, maxViewportCardW);
            float baseTopMargin = Math.max(TOP_MARGIN, state.topRightOffsetLogical());
            float nextMinY = bounds().y() + baseTopMargin;
            float radius = theme.cornerRadius();

            for (int idx : order) {
                ToastCard card = cards.get(idx);
                float maxTextW = measurer.measureWidth(card.title(), FontRole.UI_SEMIBOLD, TITLE_FONT_SIZE);
                for (String line : card.bodyLines()) {
                    if (!line.isEmpty()) {
                        maxTextW = Math.max(maxTextW, measurer.measureWidth(line, FontRole.UI_REGULAR, BODY_FONT_SIZE));
                    }
                }
                float desiredW = ICON_LEFT_PAD + ICON_REGION_SIZE + TEXT_GAP + (float) Math.ceil(maxTextW) + RIGHT_TEXT_PAD;
                float cardW = Math.max(minViewportCardW, Math.min(maxViewportCardW, desiredW));

                int bodyCount = card.bodyLines().size();
                float textBlockH = titleH
                    + (bodyCount > 0 ? TITLE_BODY_GAP + bodyCount * bodyH + (bodyCount - 1) * BODY_LINE_GAP : 0f);
                float progressReserve = card.showProgress() ? (PROGRESS_HEIGHT + 2f) : 0f;
                float slotMinH = Math.max(BASE_CARD_HEIGHT, card.occupiedSlots() * SLOT_PITCH - CARD_GAP);
                float visualIconH = card.hasItemAnchor()
                    ? PRIMARY_ITEM_ANCHOR_SIZE
                    : (card.hasFaceAnchor() ? FACE_ANCHOR_SIZE : FALLBACK_ICON_SIZE);
                float cardH = Math.max(
                    slotMinH,
                    (float) Math.ceil(CARD_PAD_Y * 2f + Math.max(visualIconH, textBlockH) + progressReserve)
                );

                float slotY = bounds().y() + baseTopMargin + card.slotIndex() * SLOT_PITCH;
                float cardY = Math.max(slotY, nextMinY);
                nextMinY = cardY + cardH + CARD_GAP;

                float cardX = bounds().right() - RIGHT_MARGIN - cardW;
                Rect cardRect = new Rect(
                    Math.round(cardX),
                    Math.round(cardY),
                    Math.round(cardW),
                    Math.round(cardH)
                );

                float t = snapMotion ? 1f : card.visiblePortion();
                float slideX = snapMotion ? 0f : (1f - t) * (cardRect.width() + RIGHT_MARGIN + SLIDE_OVERSHOOT);
                float opacity = snapMotion ? 1f : Math.min(1f, t * 1.35f);

                canvas.pushTransform(slideX, 0f, opacity);
                try {
                    HudWidgetNodes.paintArchitecturalPlate(canvas, theme, cardRect, true);

                    int accent = resolveToastAccent(theme, card.kind());
                    float contentBottom = card.showProgress()
                        ? (cardRect.bottom() - PROGRESS_HEIGHT - 2f)
                        : cardRect.bottom();
                    HudWidgetNodes.paintLeadingAccentBar(canvas, theme, cardRect, contentBottom, accent);

                    float contentH = Math.max(ICON_REGION_SIZE, contentBottom - cardRect.y());
                    float iconRegionY = cardRect.y() + Math.round((contentH - ICON_REGION_SIZE) * 0.5f);
                    Rect iconRegion = new Rect(cardRect.x() + ICON_LEFT_PAD, iconRegionY, ICON_REGION_SIZE, ICON_REGION_SIZE);

                    String primaryAnchor = card.anchorId().isBlank() ? itemAnchorId(idx) : card.anchorId();
                    if (card.hasItemAnchor()) {
                        float itemSize = card.hasSecondaryItemAnchor()
                            ? RECIPE_PRIMARY_ANCHOR_SIZE
                            : PRIMARY_ITEM_ANCHOR_SIZE;
                        float itemX = card.hasSecondaryItemAnchor()
                            ? iconRegion.x()
                            : iconRegion.x() + (ICON_REGION_SIZE - itemSize) * 0.5f;
                        float itemY = card.hasSecondaryItemAnchor()
                            ? iconRegion.y()
                            : iconRegion.y() + (ICON_REGION_SIZE - itemSize) * 0.5f;
                        canvas.anchorMarker(primaryAnchor, new Rect(itemX, itemY, itemSize, itemSize));
                    } else if (card.hasFaceAnchor()) {
                        Rect iconRect = new Rect(
                            iconRegion.x() + (ICON_REGION_SIZE - FACE_ANCHOR_SIZE) * 0.5f,
                            iconRegion.y() + (ICON_REGION_SIZE - FACE_ANCHOR_SIZE) * 0.5f,
                            FACE_ANCHOR_SIZE,
                            FACE_ANCHOR_SIZE
                        );
                        canvas.anchorMarker(primaryAnchor, iconRect);
                    } else {
                        IconId fallback = card.fallbackIcon();
                        IconId icon = fallback != null ? fallback : defaultIconForKind(card.kind());
                        float iconX = iconRegion.x() + (ICON_REGION_SIZE - FALLBACK_ICON_SIZE) * 0.5f;
                        float iconY = iconRegion.y() + (ICON_REGION_SIZE - FALLBACK_ICON_SIZE) * 0.5f;
                        canvas.icon(
                            icon,
                            iconX,
                            iconY,
                            FALLBACK_ICON_SIZE,
                            HudWidgetNodes.resolveSocketIconColor(theme, accent),
                            true
                        );
                    }

                    if (card.hasSecondaryItemAnchor()) {
                        Rect subRect = new Rect(
                            iconRegion.right() - SUB_ANCHOR_SIZE,
                            iconRegion.bottom() - SUB_ANCHOR_SIZE,
                            SUB_ANCHOR_SIZE,
                            SUB_ANCHOR_SIZE
                        );
                        canvas.anchorMarker(subItemAnchorId(primaryAnchor), subRect);
                    }

                    float textX = iconRegion.right() + TEXT_GAP;
                    float textMaxW = Math.max(40f, cardRect.right() - RIGHT_TEXT_PAD - textX);
                    float textTop = cardRect.y() + Math.round((contentH - textBlockH) * 0.5f);
                    int titleColor = card.kind() == ToastKind.SYSTEM_CRITICAL
                        ? HudWidgetNodes.resolveSemanticTextColor(theme, theme.semantics().critical())
                        : theme.ink();
                    canvas.text(
                        card.title(),
                        textX,
                        textTop,
                        textMaxW,
                        FontRole.UI_SEMIBOLD,
                        TITLE_FONT_SIZE,
                        titleColor,
                        DrawCommand.TextAlign.LEFT,
                        true
                    );

                    float lineY = textTop + titleH + TITLE_BODY_GAP;
                    for (int b = 0; b < bodyCount; b++) {
                        String bodyLine = card.bodyLines().get(b);
                        if (!bodyLine.isEmpty()) {
                            canvas.text(
                                bodyLine,
                                textX,
                                lineY,
                                textMaxW,
                                FontRole.UI_REGULAR,
                                BODY_FONT_SIZE,
                                theme.muted(),
                                DrawCommand.TextAlign.LEFT,
                                true
                            );
                        }
                        lineY += bodyH + BODY_LINE_GAP;
                    }

                    if (card.showProgress()) {
                        Rect railRect = new Rect(
                            cardRect.x() + 1f,
                            cardRect.bottom() - PROGRESS_HEIGHT - 1f,
                            Math.max(0f, cardRect.width() - 2f),
                            PROGRESS_HEIGHT
                        );
                        HudWidgetNodes.emitFlat(canvas, railRect, radius, theme.hud().barTrack());
                        float fillW = Math.round(railRect.width() * card.progress());
                        if (fillW > 0.5f) {
                            Rect fillRect = new Rect(
                                railRect.x(),
                                railRect.y(),
                                Math.min(railRect.width(), fillW),
                                railRect.height()
                            );
                            HudWidgetNodes.emitFlat(canvas, fillRect, radius, theme.primary());
                        }
                    }
                } finally {
                    canvas.popTransform();
                }
            }
        }

        private void renderNowPlaying(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            NowPlayingCard card,
            boolean snapMotion
        ) {
            float titleW = measurer.measureWidth(card.songTitle(), FontRole.UI_SEMIBOLD, NOW_PLAYING_FONT_SIZE);
            float maxAllowedW = Math.max(140f, Math.min(NOW_PLAYING_MAX_WIDTH, bounds().width() - LEFT_MARGIN * 2f));
            float minAllowedW = Math.min(NOW_PLAYING_MIN_WIDTH, maxAllowedW);
            float desiredW = NOW_PLAYING_LEFT_PAD
                + NOW_PLAYING_ICON_SIZE
                + NOW_PLAYING_TEXT_GAP
                + (float) Math.ceil(titleW)
                + NOW_PLAYING_RIGHT_PAD;
            float pillW = Math.max(minAllowedW, Math.min(maxAllowedW, desiredW));

            float pillY = card.anchoredAtBottomLeft()
                ? (bounds().bottom() - BOTTOM_MARGIN - NOW_PLAYING_HEIGHT)
                : (bounds().y() + card.topOffsetLogical());
            Rect pillRect = new Rect(
                Math.round(bounds().x() + LEFT_MARGIN),
                Math.round(pillY),
                Math.round(pillW),
                NOW_PLAYING_HEIGHT
            );

            float t = snapMotion ? 1f : card.visiblePortion();
            float slideX = snapMotion ? 0f : -(1f - t) * (pillRect.width() + LEFT_MARGIN + SLIDE_OVERSHOOT);
            float opacity = snapMotion ? 1f : Math.min(1f, t * 1.35f);

            canvas.pushTransform(slideX, 0f, opacity);
            try {
                HudWidgetNodes.paintArchitecturalPlate(canvas, theme, pillRect, true);

                int accent = theme.semantics().info();
                HudWidgetNodes.paintLeadingAccentBar(canvas, theme, pillRect, pillRect.bottom(), accent);

                float iconX = pillRect.x() + NOW_PLAYING_LEFT_PAD;
                float iconY = pillRect.y() + (NOW_PLAYING_HEIGHT - NOW_PLAYING_ICON_SIZE) * 0.5f;
                canvas.icon(
                    IconId.MUSIC,
                    iconX,
                    iconY,
                    NOW_PLAYING_ICON_SIZE,
                    HudWidgetNodes.resolveSocketIconColor(theme, accent),
                    true
                );

                float textX = iconX + NOW_PLAYING_ICON_SIZE + NOW_PLAYING_TEXT_GAP;
                float textMaxW = Math.max(32f, pillRect.right() - NOW_PLAYING_RIGHT_PAD - textX);
                float lineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, NOW_PLAYING_FONT_SIZE);
                canvas.text(
                    card.songTitle(),
                    textX,
                    Math.round(pillRect.y() + (NOW_PLAYING_HEIGHT - lineH) * 0.5f),
                    textMaxW,
                    FontRole.UI_SEMIBOLD,
                    NOW_PLAYING_FONT_SIZE,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            } finally {
                canvas.popTransform();
            }
        }

        private static int resolveToastAccent(UiTheme theme, ToastKind kind) {
            return switch (kind) {
                case ADVANCEMENT_TASK -> theme.semantics().success();
                case ADVANCEMENT_GOAL -> theme.hud().vitalAir();
                case ADVANCEMENT_CHALLENGE -> theme.hud().vitalAbsorption();
                case RECIPE -> theme.hud().vitalFood();
                case SYSTEM_INFO -> theme.semantics().info();
                case SYSTEM_WARNING -> theme.semantics().warning();
                case SYSTEM_CRITICAL -> theme.semantics().critical();
                case TUTORIAL -> theme.primary();
                case FRIEND -> theme.isHighContrast()
                    ? theme.semantics().info()
                    : ColorUtil.lerp(theme.semantics().info(), theme.hud().xpFill(), 0.42f);
            };
        }

        private static IconId defaultIconForKind(ToastKind kind) {
            return switch (kind) {
                case ADVANCEMENT_TASK -> IconId.TROPHY;
                case ADVANCEMENT_GOAL -> IconId.STAR;
                case ADVANCEMENT_CHALLENGE -> IconId.CROWN;
                case RECIPE -> IconId.BOOK_OPEN;
                case SYSTEM_INFO -> IconId.INFO;
                case SYSTEM_WARNING -> IconId.WARNING;
                case SYSTEM_CRITICAL -> IconId.ERROR;
                case TUTORIAL -> IconId.SPARKLE;
                case FRIEND -> IconId.PEOPLE;
            };
        }
    }
}

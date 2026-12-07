package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java illuminated folio view shared by {@code BookViewScreen} and {@code LecternScreen}.
 * Supports formatted Minecraft rich text spans, clickable link hit-testing, and subtle
 * zero-recompute page-turn motion (snapped instantly in High-Contrast / reduced motion).
 */
public final class BookViewView {
    private final BookViewState state;
    private final Box root;
    private final FolioPageNode pageNode;
    private final BevelButton prevBtn;
    private final BevelButton nextBtn;

    public BookViewView(BookViewState state) {
        this.state = state;
        this.root = Ui.box()
            .id("book-view-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.70f);

        Box folioCard = Ui.box()
            .id("book-view-card")
            .width(560f)
            .maxWidth(600f)
            .heightPercent(0.86f)
            .maxHeight(700f)
            .column()
            .padding(24f, 20f, 24f, 20f)
            .gap(14f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_FOLIO_BOOK, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> theme.inGame().folioAccent(), theme -> theme.containers().brassGold())
            .intensities(0.62f, 0.68f)
            .topCrownBar(true);

        // Header strip: book icon + title + page badge.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(10f);

        Box titleCluster = Ui.row().alignItems(FlexAlign.CENTER).gap(10f).grow(1f).minWidth(0f);
        titleCluster.children(
            Ui.icon(IconId.BOOK_OPEN).iconSize(20f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(state.strings().eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(state.strings().title()).fontRole(FontRole.UI_BOLD).fontSize(19f)
            )
        );

        Box pagePill = Ui.row().alignItems(FlexAlign.CENTER).gap(8f).shrink(0f);
        pagePill.add(
            Ui.dynamicLabel(state::pageIndicatorText)
                .id("book-page-indicator")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(12.5f)
                .muted()
        );
        if (state.isLecternMode()) {
            pagePill.add(Ui.badge(state.strings().eyebrow(), Badge.Tone.INFO));
        }

        headerRow.children(titleCluster, pagePill);

        // Reading document well.
        this.pageNode = new FolioPageNode(state);
        pageNode.id("book-page-well")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f);

        // Page navigation strip.
        Box navRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f);

        this.prevBtn = Ui.button(state.strings().prevPage())
            .id("book-prev-page")
            .leadingIcon(IconId.CHEVRON_LEFT)
            .height(34f)
            .minWidth(116f)
            .enabled(state.hasPrevPage())
            .onClick(state::prevPage);

        Box centerProgress = Ui.row().alignItems(FlexAlign.CENTER).justifyContent(Justify.CENTER).grow(1f).children(
            Ui.dynamicLabel(state::pageIndicatorText)
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(12.5f)
                .muted()
        );

        this.nextBtn = Ui.button(state.strings().nextPage())
            .id("book-next-page")
            .trailingIcon(IconId.CHEVRON_RIGHT)
            .height(34f)
            .minWidth(116f)
            .enabled(state.hasNextPage())
            .onClick(state::nextPage);

        navRow.children(prevBtn, centerProgress, nextBtn);

        // Equal 2-column footer (WinUI 3 ContentDialog discipline).
        Box footerRow = Ui.row()
            .widthPercent(1f)
            .gap(10f);

        if (state.canTakeBook()) {
            footerRow.children(
                Ui.button(state.strings().takeBookLabel())
                    .id("lectern-take-book")
                    .leadingIcon(IconId.BOOK_OPEN)
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::takeBook),
                Ui.accentButton(state.strings().doneLabel())
                    .id("book-view-done")
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::close)
            );
        } else {
            footerRow.children(
                Ui.box().grow(1f).minWidth(0f),
                Ui.accentButton(state.strings().doneLabel())
                    .id("book-view-done")
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::close)
            );
        }

        folioCard.children(slab, headerRow, pageNode, navRow, footerRow);
        root.children(veil, folioCard);
    }

    public Box root() {
        return root;
    }

    public void syncFromState() {
        prevBtn.enabled(state.hasPrevPage());
        nextBtn.enabled(state.hasNextPage());
        pageNode.onStateUpdated();
        FrostedOrnamentSlab.requestRepaint(root);
    }

    private static final class FolioPageNode extends UiNode<FolioPageNode> {
        private record HitSpan(Rect rect, int actionId) {}

        private final BookViewState state;
        private final SpringMotion slideAnim = new SpringMotion(0f, SpringSpec.GENTLE);
        private final SpringMotion fadeAnim = new SpringMotion(1f, SpringSpec.GENTLE);
        private final List<HitSpan> hitSpans = new ArrayList<>();
        private int observedTurnNonce;
        private int hoveredActionId = -1;

        FolioPageNode(BookViewState state) {
            this.state = state;
            this.observedTurnNonce = state.turnNonce();
        }

        void onStateUpdated() {
            int nonce = state.turnNonce();
            if (nonce != observedTurnNonce) {
                observedTurnNonce = nonce;
                float dir = state.lastTurnDirection() >= 0 ? 1f : -1f;
                slideAnim.snap(dir * 16f);
                slideAnim.setTarget(0f);
                fadeAnim.snap(0.28f);
                fadeAnim.setTarget(1f);
            }
            markVisualDirty();
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return hoveredActionId >= 0 ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            boolean changed = slideAnim.advance(deltaSeconds, instant);
            changed |= fadeAnim.advance(deltaSeconds, instant);
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button != 0) {
                return false;
            }
            for (HitSpan span : hitSpans) {
                if (span.rect().contains(x, y)) {
                    state.clickSpan(span.actionId());
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean onScroll(float x, float y, double deltaX, double deltaY) {
            if (deltaY < -0.1 && state.hasNextPage()) {
                state.nextPage();
                return true;
            }
            if (deltaY > 0.1 && state.hasPrevPage()) {
                state.prevPage();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            InGamePalette ig = theme.inGame();
            TextMeasurer measurer = ctx.textMeasurer();

            // Crisp architectural folio well.
            canvas.surface(
                b,
                0f,
                ig.folioWellSurface(),
                ig.folioWellSurface(),
                1f,
                ig.folioWellBorder(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );

            // Subtle top & bottom folio rule hairlines inside the page well.
            if (!theme.isHighContrast()) {
                canvas.surface(new Rect(b.x() + 18f, b.y() + 12f, Math.max(0f, b.width() - 36f), 1f), 0f, ig.folioRule(), ig.folioRule(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(b.x() + 18f, b.bottom() - 13f, Math.max(0f, b.width() - 36f), 1f), 0f, ig.folioRule(), ig.folioRule(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            hitSpans.clear();
            hoveredActionId = -1;
            float offsetX = theme.isHighContrast() ? 0f : slideAnim.value();
            float alpha = theme.isHighContrast() ? 1f : Math.max(0.15f, Math.min(1f, fadeAnim.value()));

            float padX = 22f;
            float padY = 22f;
            float fontSize = 15.5f;
            float lineHeight = Math.max(20f, measurer.lineHeight(FontRole.UI_REGULAR, fontSize) + 7f);

            canvas.pushClip(new Rect(b.x() + 2f, b.y() + 2f, Math.max(0f, b.width() - 4f), Math.max(0f, b.height() - 4f)));
            canvas.pushTransform(offsetX, 0f, alpha);
            try {
                List<BookViewState.TextLine> lines = state.lines();
                if (lines.isEmpty()) {
                    canvas.text(
                        state.strings().emptyPageHint(),
                        b.x() + padX,
                        b.y() + padY + 8f,
                        Math.max(20f, b.width() - padX * 2f),
                        FontRole.UI_REGULAR,
                        14f,
                        theme.muted(),
                        DrawCommand.TextAlign.CENTER,
                        false
                    );
                } else {
                    float y = b.y() + padY;
                    float maxBottom = b.bottom() - 18f;
                    for (BookViewState.TextLine line : lines) {
                        if (y > maxBottom) {
                            break;
                        }
                        float x = b.x() + padX;
                        for (BookViewState.TextSpan span : line.spans()) {
                            if (span.text().isEmpty()) {
                                continue;
                            }
                            FontRole role = span.bold() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
                            float w = measurer.measureWidth(span.text(), role, fontSize);
                            int color = resolveSpanColor(theme, span);
                            boolean clickable = span.clickActionId() >= 0;
                            Rect spanRect = new Rect(x + offsetX, y, Math.max(4f, w), lineHeight);
                            boolean hovered = clickable && spanRect.contains(ctx.pointerX(), ctx.pointerY());
                            if (clickable) {
                                hitSpans.add(new HitSpan(spanRect, span.clickActionId()));
                                if (hovered) {
                                    hoveredActionId = span.clickActionId();
                                    int hoverWash = theme.isHighContrast()
                                        ? ColorUtil.withAlpha(theme.focus(), 0.25f)
                                        : ColorUtil.withAlpha(ig.folioLink(), 0.14f);
                                    canvas.surface(new Rect(x - 2f, y - 1f, w + 4f, lineHeight - 2f), 0f, hoverWash, hoverWash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                                }
                            }
                            canvas.text(span.text(), x, y, w + 4f, role, fontSize, color, DrawCommand.TextAlign.LEFT, false);
                            float textH = measurer.lineHeight(role, fontSize);
                            if (span.underlined() || hovered) {
                                canvas.surface(new Rect(x, y + textH + 1f, w, 1f), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                            }
                            if (span.strikethrough()) {
                                canvas.surface(new Rect(x, y + textH * 0.52f, w, 1f), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                            }
                            x += w;
                        }
                        y += lineHeight;
                    }
                }
            } finally {
                canvas.popTransform();
                canvas.popClip();
            }
        }

        private static int resolveSpanColor(UiTheme theme, BookViewState.TextSpan span) {
            if (theme.isHighContrast()) {
                return span.clickActionId() >= 0 ? theme.inGame().folioLink() : theme.ink();
            }
            if (span.customColorRgb() != null) {
                int rgb = span.customColorRgb() & 0x00FFFFFF;
                // Vanilla written books often encode default black (#000000) for parchment; adapt legibly in Dark mode.
                if (!theme.isLight() && rgb == 0x000000) {
                    return theme.ink();
                }
                if (theme.isLight() && rgb == 0xFFFFFF) {
                    return theme.ink();
                }
                return 0xFF000000 | rgb;
            }
            if (span.clickActionId() >= 0) {
                return theme.inGame().folioLink();
            }
            return theme.ink();
        }
    }
}

package io.github.richasy.rodel.ui.screens.reporting;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.DividerEntry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.Entry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.MessageEntry;
import io.github.richasy.rodel.ui.screens.social.PlayerAvatarNode;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Full-page split-centered frosted workbench replacing vanilla {@code ChatSelectionScreen}.
 * Uses the canonical top-left back anchor, right-aligned Confirm CTA in the header slot (no
 * redundant bottom action bar), a wrapped context callout, and full-row selectable chat transcripts.
 */
public final class ChatSelectionView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private ChatSelectionView() {}

    public static Box compose(ChatSelectionState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        ChatSelectionState.Strings strings = state.strings();

        Box root = Ui.box()
            .id("chat-selection-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("chat-selection-backdrop");

        Badge selectedBadge = Ui.badge(state.selectedBadgeText().get())
            .id("chat-selection-badge")
            .tone(Badge.Tone.ACCENT)
            .icon(IconId.CHAT)
            .shrink(0f);

        EditorialButton confirmBtn = Ui.editorialButton(strings.confirmLabel())
            .id("chat-selection-confirm")
            .variant(Variant.PRIMARY_SOLID)
            .height(34f)
            .fontSize(13f)
            .minWidth(120f)
            .shrink(0f)
            .enabled(state.canConfirm().get())
            .onClick(state::invokeConfirm);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "chat-selection-header",
                strings.eyebrow(),
                "chat-selection-eyebrow",
                strings.title(),
                "chat-selection-title",
                selectedBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f,
                confirmBtn
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "chat-selection-back-anchor",
                "chat-selection-back-btn",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeBack
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("chat-selection-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("chat-selection-eyebrow")
                .titleId("chat-selection-title")
                .badge(selectedBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("chat-selection-back-btn", strings.backLabel(), state::invokeBack)
                .rightAction(confirmBtn)
                .build();
            floatingBackAnchor = null;
        }

        ConfirmDialogView.NoticeCalloutNode contextBanner = new ConfirmDialogView.NoticeCalloutNode(
            ConfirmDialogState.NoticeTone.INFO,
            null,
            strings.contextNotice()
        )
            .id("chat-selection-context-notice")
            .widthPercent(1f)
            .shrink(0f);

        BevelButton loadMoreBtn = Ui.button(strings.loadMoreLabel())
            .id("chat-selection-load-more")
            .subtle()
            .leadingIcon(IconId.ARROW_UP)
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeLoadMore);

        Box loadMoreRow = Ui.row()
            .id("chat-selection-load-more-row")
            .widthPercent(1f)
            .shrink(0f)
            .justifyContent(Justify.CENTER)
            .children(loadMoreBtn);

        Box transcriptList = Ui.column()
            .id("chat-selection-list")
            .widthPercent(1f)
            .shrink(0f);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f, 0f, 0f, 24f)
            .gap(12f)
            .children(loadMoreRow, transcriptList);

        ScrollArea scroll = Ui.scrollArea()
            .id("chat-selection-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box centeredColumn = Ui.column()
            .id("chat-selection-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .grow(1f)
            .minHeight(0f)
            .gap(14f)
            .children(contextBanner, scroll);

        Box bodyStage = Ui.column()
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 8f, horizPad, 0f)
            .children(centeredColumn);

        Box pageColumn = Ui.column()
            .fillSize()
            .children(headerBar, bodyStage);

        Runnable rebuild = () -> {
            selectedBadge.text(state.selectedBadgeText().get());
            selectedBadge.visible(!state.selectedBadgeText().get().isBlank());
            confirmBtn.enabled(state.canConfirm().get());
            loadMoreRow.visible(state.hasMoreHistory().get());

            transcriptList.clearChildren();
            List<Entry> items = state.entries().get();
            if (items.isEmpty()) {
                transcriptList.add(
                    new EmptyState(IconId.CHAT, strings.emptyTitle(), strings.emptyDescription())
                        .id("chat-selection-empty")
                        .widthPercent(1f)
                );
                return;
            }

            DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
                .id("chat-selection-card")
                .widthPercent(1f)
                .shrink(0f);
            for (int i = 0; i < items.size(); i++) {
                if (i > 0) {
                    card.add(DialogChrome.hairline());
                }
                Entry entry = items.get(i);
                if (entry instanceof DividerEntry div) {
                    card.add(buildDividerRow(div));
                } else if (entry instanceof MessageEntry msg) {
                    card.add(new ChatLogRowNode(msg, strings.contextTagLabel(), () -> state.invokeToggle(msg.chatId())));
                }
            }
            transcriptList.add(card);
        };
        state.setViewSyncCallback(rebuild);
        rebuild.run();

        root.add(backdrop);
        root.add(pageColumn);
        if (floatingBackAnchor != null) {
            root.add(floatingBackAnchor);
        }
        return root;
    }

    public static void registerShortcuts(UiRoot root, ChatSelectionState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeBack);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("chat-selection-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("chat-selection-header"),
            null,
            root.findById("chat-selection-column"),
            snap
        );
    }

    private static Box buildDividerRow(DividerEntry div) {
        return Ui.row()
            .id("chat-divider-" + div.id())
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 8f, 16f, 8f)
            .justifyContent(Justify.CENTER)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.ink(), t.isLight() ? 0.03f : 0.04f))
            .children(
                Ui.label(div.text())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11.5f)
                    .muted()
            );
    }

    private static final class ChatLogRowNode extends UiNode<ChatLogRowNode> {
        private final MessageEntry entry;
        private final Runnable onToggle;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        ChatLogRowNode(MessageEntry entry, String contextTagLabel, Runnable onToggle) {
            this.entry = entry;
            this.onToggle = onToggle;
            id("chat-msg-" + entry.chatId());
            row();
            widthPercent(1f);
            shrink(0f);
            padding(16f, 11f, 16f, 11f);
            gap(12f);
            alignItems(FlexAlign.CENTER);

            if (entry.reportable()) {
                Checkbox cb = Ui.checkbox(entry.selected())
                    .id("chat-msg-check-" + entry.chatId())
                    .width(18f)
                    .height(18f)
                    .shrink(0f)
                    .onChange(ignored -> onToggle.run());
                add(cb);
            } else {
                add(Ui.box()
                    .id("chat-msg-spacer-" + entry.chatId())
                    .width(18f)
                    .height(18f)
                    .shrink(0f));
            }

            add(new PlayerAvatarNode(entry.senderName(), 30f, PlayerAvatarNode.StatusDot.NONE)
                .id("chat-msg-avatar-" + entry.chatId()));

            Box textCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(4f);

            Box metaRow = Ui.row()
                .widthPercent(1f)
                .shrink(0f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.label(entry.heading().isBlank() ? entry.senderName() : entry.heading())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(12.5f)
                        .color(t -> entry.reportable() ? t.ink() : t.muted())
                        .grow(1f)
                        .minWidth(0f)
                );
            if (!entry.reportable() && !contextTagLabel.isBlank()) {
                metaRow.add(Ui.badge(contextTagLabel).tone(Badge.Tone.NEUTRAL).shrink(0f));
            } else if (entry.tagLabel() != null) {
                metaRow.add(Ui.badge(entry.tagLabel()).tone(Badge.Tone.WARNING).shrink(0f));
            }

            textCol.add(metaRow);
            textCol.add(
                new WrappedParagraphNode(
                    entry.content(),
                    13f,
                    FontRole.UI_REGULAR,
                    t -> entry.reportable() ? t.ink() : t.muted()
                )
            );
            add(textCol);
        }

        @Override
        public boolean isInteractive() {
            return entry.reportable();
        }

        @Override
        public boolean isFocusable() {
            return entry.reportable();
        }

        @Override
        public CursorShape preferredCursor() {
            return entry.reportable() ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(entry.reportable() && (isHovered() || isFocused()) ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return entry.reportable() && button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (entry.reportable() && button == 0 && inside) {
                onToggle.run();
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (entry.reportable() && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
                onToggle.run();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            float hT = hoverAnim.value();

            if (!entry.reportable()) {
                int ctxFill = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.025f : 0.03f);
                canvas.surface(r, radius, ctxFill, ctxFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                return;
            }

            if (entry.selected()) {
                int selFill = theme.isHighContrast()
                    ? theme.surfaceHover()
                    : ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.08f : 0.12f);
                canvas.surface(r, radius, selFill, selFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            if (hT > 0.01f && !theme.isHighContrast()) {
                int hFill = ColorUtil.withAlpha(theme.surfaceHover(), (theme.isLight() ? 0.72f : 0.48f) * hT);
                canvas.surface(r, radius, hFill, hFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 2f, -2f);
            }
        }
    }
}

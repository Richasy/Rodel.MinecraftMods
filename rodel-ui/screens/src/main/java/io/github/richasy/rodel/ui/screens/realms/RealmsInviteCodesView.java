package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.List;

/**
 * Centered architectural sheet for {@code RealmsInviteCodesScreen}.
 */
public final class RealmsInviteCodesView {
    private static final float CONTENT_MAX_WIDTH = 820f;

    private RealmsInviteCodesView() {}

    public static Box compose(RealmsInviteCodesState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-codes-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-codes-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-codes-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-codes-back", state.backTooltip(), state::back)
            .rightContent(
                Ui.editorialButton(state.createCodeLabel())
                    .id("realms-codes-create")
                    .variant(Variant.PRIMARY_SOLID)
                    .icon(IconId.ADD)
                    .height(36f)
                    .fontSize(12.5f)
                    .onClick(state::createCode)
            )
            .build();

        Box list = Ui.column()
            .id("realms-codes-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 16f, 16f, 16f)
            .gap(10f);

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(list);
        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-codes-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll);

        Runnable sync = () -> {
            list.clearChildren();
            List<RealmsModels.InviteCodeItem> items = state.codes().get();
            if (state.loading().get() && items.isEmpty()) {
                list.add(
                    Ui.column().widthPercent(1f).padding(16f, 28f, 16f, 28f).gap(10f).alignItems(FlexAlign.CENTER).children(
                        Ui.label(state.loadingLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).muted(),
                        Ui.indeterminateProgressBar().width(180f).barHeight(4f)
                    )
                );
                return;
            }
            if (items.isEmpty()) {
                list.add(Ui.emptyState(IconId.LINK, state.emptyTitle(), null).framed(false));
                return;
            }
            String copied = state.recentlyCopiedCode().get();
            for (RealmsModels.InviteCodeItem item : items) {
                boolean isCopied = item.code().equals(copied);
                DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
                    .id("realms-code-" + item.code())
                    .row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(14f, 12f, 14f, 12f)
                    .gap(10f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.column().grow(1f).minWidth(0f).gap(4f).children(
                            Ui.row().gap(8f).alignItems(FlexAlign.CENTER).children(
                                Ui.label(item.code()).fontRole(FontRole.UI_BOLD).fontSize(14f),
                                Ui.badge(
                                    item.active() ? state.activeBadge() : state.inactiveBadge(),
                                    item.active() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL
                                )
                            ),
                            Ui.label(item.expirationLabel()).fontRole(FontRole.UI_REGULAR).fontSize(12f).muted()
                        ),
                        Ui.button(isCopied ? state.copiedLabel() : state.copyLabel())
                            .leadingIcon(isCopied ? IconId.CHECK : IconId.COPY)
                            .height(34f)
                            .horizontalPadding(10f)
                            .onClick(() -> state.copyCode(item.code())),
                        Ui.button(state.editLabel())
                            .leadingIcon(IconId.EDIT)
                            .height(34f)
                            .horizontalPadding(10f)
                            .onClick(() -> state.editCode(item.code())),
                        Ui.criticalButton(state.deleteLabel())
                            .leadingIcon(IconId.DELETE)
                            .height(34f)
                            .horizontalPadding(10f)
                            .onClick(() -> state.deleteCode(item.code()))
                    );
                list.add(card);
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        Box shell = Ui.column().fillSize().children(
            header,
            Ui.column().grow(1f).widthPercent(1f).minHeight(0f).padding(sideInset, 4f, sideInset, bottomInset)
                .alignItems(FlexAlign.CENTER).children(pane)
        );
        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsInviteCodesState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-codes-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-codes-header"), null, root.findById("realms-codes-pane"), snap);
    }
}

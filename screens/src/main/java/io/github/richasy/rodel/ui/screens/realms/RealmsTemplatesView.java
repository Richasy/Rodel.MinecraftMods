package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.List;

/**
 * Searchable catalog sheet for {@code RealmsSelectWorldTemplateScreen}.
 */
public final class RealmsTemplatesView {
    private static final float CONTENT_MAX_WIDTH = 860f;

    private RealmsTemplatesView() {}

    public static Box compose(RealmsTemplatesState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-templates-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-templates-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-templates-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-templates-back", state.backTooltip(), state::cancel)
            .build();

        Box toolbar = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 14f, 16f, 12f)
            .gap(8f)
            .children(
                Ui.searchBox(state.searchPlaceholder())
                    .id("realms-templates-search")
                    .frosted(true)
                    .widthPercent(1f)
                    .height(36f)
                    .onChange(state::updateSearch)
            );
        if (!state.subtitle().isBlank()) {
            toolbar.add(
                new ConfirmDialogView.WrappedCopyNode(state.subtitle(), 12.5f, UiTheme::muted)
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        Box list = Ui.column()
            .id("realms-templates-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 12f, 16f, 16f)
            .gap(8f);

        BevelButton cancelBtn = Ui.button(state.cancelLabel()).id("realms-templates-cancel").grow(1f).minWidth(0f).height(38f).onClick(state::cancel);
        EditorialButton selectBtn = Ui.editorialButton(state.selectLabel())
            .id("realms-templates-select")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .grow(1f).minWidth(0f).height(38f)
            .onClick(state::confirmSelection);

        Runnable sync = () -> {
            list.clearChildren();
            List<RealmsModels.TemplateItem> items = state.filtered();
            String selected = state.selectedId().get();
            selectBtn.enabled(!selected.isBlank() && !items.isEmpty());
            if (items.isEmpty()) {
                list.add(Ui.emptyState(IconId.WORLD, state.emptyTitle(), null).framed(false));
                return;
            }
            for (RealmsModels.TemplateItem t : items) {
                Box badges = Ui.row().gap(6f).alignItems(FlexAlign.CENTER);
                if (!t.version().isBlank()) badges.add(Ui.badge(t.version(), Badge.Tone.NEUTRAL));
                if (!t.recommendedPlayers().isBlank()) badges.add(Ui.badge(t.recommendedPlayers(), Badge.Tone.INFO));

                Box actions = Ui.row().gap(6f).alignItems(FlexAlign.CENTER).shrink(0f);
                if (t.linkUrl() != null && !t.linkUrl().isBlank()) {
                    actions.add(
                        Ui.button(state.websiteLabel())
                            .leadingIcon(IconId.OPEN_EXTERNAL)
                            .height(30f)
                            .fontSize(11.5f)
                            .horizontalPadding(10f)
                            .onClick(() -> state.openUrl(t.linkUrl()))
                    );
                }
                if (t.trailerUrl() != null && !t.trailerUrl().isBlank()) {
                    actions.add(
                        Ui.button(state.trailerLabel())
                            .leadingIcon(IconId.PLAY)
                            .height(30f)
                            .fontSize(11.5f)
                            .horizontalPadding(10f)
                            .onClick(() -> state.openUrl(t.trailerUrl()))
                    );
                }

                RealmsChrome.SelectableRowCard card = new RealmsChrome.SelectableRowCard()
                    .id("realms-template-" + t.id())
                    .selected(t.id().equals(selected))
                    .padding(14f, 11f, 14f, 11f)
                    .gap(12f)
                    .alignItems(FlexAlign.CENTER)
                    .onClick(() -> state.select(t.id()))
                    .onDoubleClick(() -> {
                        state.select(t.id());
                        state.confirmSelection();
                    })
                    .children(
                        Ui.column().grow(1f).minWidth(0f).gap(4f).children(
                            Ui.label(t.name()).fontRole(FontRole.UI_BOLD).fontSize(14f).widthPercent(1f),
                            Ui.row().gap(8f).alignItems(FlexAlign.CENTER).children(
                                Ui.label(t.author()).fontRole(FontRole.UI_REGULAR).fontSize(12f).muted(),
                                badges
                            )
                        ),
                        actions
                    );
                list.add(card);
            }
            if (state.hasMore().get()) {
                list.add(
                    Ui.button(state.loadMoreLabel())
                        .id("realms-templates-load-more")
                        .widthPercent(1f)
                        .height(36f)
                        .onClick(state::loadMore)
                );
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(list);
        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-templates-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(toolbar, DialogChrome.hairline(), scroll, DialogChrome.hairline(), DialogChrome.dialogFooter("realms-templates-footer", List.of(selectBtn, cancelBtn)));

        Box shell = Ui.column().fillSize().children(
            header,
            Ui.column().grow(1f).widthPercent(1f).minHeight(0f).padding(sideInset, 4f, sideInset, bottomInset)
                .alignItems(FlexAlign.CENTER).children(pane)
        );
        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsTemplatesState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::cancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-templates-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-templates-header"), null, root.findById("realms-templates-pane"), snap);
    }
}

package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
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

import java.util.List;

/**
 * Centered architectural routing selector for {@code RealmsPreferredRegionSelectionScreen}.
 */
public final class RealmsPreferredRegionView {
    private static final float CONTENT_MAX_WIDTH = 760f;

    private RealmsPreferredRegionView() {}

    public static Box compose(RealmsPreferredRegionState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-region-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-region-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-region-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-region-back", state.backTooltip(), state::cancel)
            .build();

        Box listContainer = Ui.column()
            .id("realms-region-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 16f, 16f, 16f)
            .gap(8f);

        Runnable sync = () -> {
            listContainer.clearChildren();
            String selected = state.selectedId().get();
            listContainer.add(Ui.label(state.automaticHeading()).fontRole(FontRole.UI_BOLD).fontSize(13f).muted());
            for (RealmsModels.RegionOption opt : state.options()) {
                if (opt.automatic()) {
                    listContainer.add(regionCard(opt, opt.id().equals(selected), state));
                }
            }
            listContainer.add(DialogChrome.hairline());
            listContainer.add(Ui.label(state.manualHeading()).fontRole(FontRole.UI_BOLD).fontSize(13f).muted());
            for (RealmsModels.RegionOption opt : state.options()) {
                if (!opt.automatic()) {
                    listContainer.add(regionCard(opt, opt.id().equals(selected), state));
                }
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        BevelButton cancelBtn = Ui.button(state.cancelLabel()).id("realms-region-cancel").grow(1f).minWidth(0f).height(38f).onClick(state::cancel);
        EditorialButton doneBtn = Ui.editorialButton(state.doneLabel()).id("realms-region-done").variant(Variant.PRIMARY_SOLID).icon(IconId.CHECK)
            .grow(1f).minWidth(0f).height(38f).onClick(state::done);

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(listContainer);
        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-region-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll, DialogChrome.hairline(), DialogChrome.dialogFooter("realms-region-footer", List.of(doneBtn, cancelBtn)));

        Box shell = Ui.column().fillSize().children(
            header,
            Ui.column().grow(1f).widthPercent(1f).minHeight(0f).padding(sideInset, 4f, sideInset, bottomInset)
                .alignItems(FlexAlign.CENTER).children(pane)
        );
        return root.children(backdrop, shell);
    }

    private static RealmsChrome.SelectableRowCard regionCard(
        RealmsModels.RegionOption opt,
        boolean selected,
        RealmsPreferredRegionState state
    ) {
        RealmsChrome.SelectableRowCard card = new RealmsChrome.SelectableRowCard()
            .id("realms-region-" + opt.id())
            .selected(selected)
            .padding(14f, 10f, 14f, 10f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .onClick(() -> state.select(opt.id()))
            .children(
                Ui.icon(opt.automatic() ? IconId.SPARKLE : IconId.GLOBE).iconSize(16f),
                Ui.label(opt.name()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13.5f).grow(1f).minWidth(0f)
            );
        if (!opt.automatic()) {
            card.add(Ui.badge(state.qualityLabel(opt.quality()), RealmsChrome.qualityTone(opt.quality())));
        }
        return card;
    }

    public static void registerShortcuts(UiRoot root, RealmsPreferredRegionState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::cancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-region-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-region-header"), null, root.findById("realms-region-pane"), snap);
    }
}

package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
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

import java.util.List;

/**
 * Centered local world picker for {@code RealmsSelectFileToUploadScreen}.
 */
public final class RealmsUploadSelectView {
    private static final float CONTENT_MAX_WIDTH = 780f;

    private RealmsUploadSelectView() {}

    public static Box compose(RealmsUploadSelectState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-upload-select-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-upload-select-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-upload-select-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-upload-select-back", state.backTooltip(), state::cancel)
            .build();

        Box toolbar = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 14f, 16f, 12f)
            .children(
                Ui.searchBox(state.searchPlaceholder())
                    .id("realms-upload-select-search")
                    .frosted(true)
                    .widthPercent(1f)
                    .height(36f)
                    .onChange(state::updateSearch)
            );

        Box list = Ui.column()
            .id("realms-upload-select-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 12f, 16f, 16f)
            .gap(8f);

        BevelButton cancelBtn = Ui.button(state.cancelLabel()).id("realms-upload-select-cancel").grow(1f).minWidth(0f).height(38f).onClick(state::cancel);
        EditorialButton uploadBtn = Ui.editorialButton(state.uploadLabel())
            .id("realms-upload-select-confirm")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CLOUD)
            .grow(1f).minWidth(0f).height(38f)
            .onClick(state::uploadSelected);

        Runnable sync = () -> {
            list.clearChildren();
            List<RealmsModels.UploadWorldItem> items = state.filtered();
            String selected = state.selectedLevelId().get();
            uploadBtn.enabled(state.canUploadSelected());
            if (items.isEmpty()) {
                list.add(Ui.emptyState(IconId.WORLD, state.emptyTitle(), null).framed(false));
                return;
            }
            for (RealmsModels.UploadWorldItem w : items) {
                Box badges = Ui.row().gap(6f).alignItems(FlexAlign.CENTER);
                if (w.hardcore()) badges.add(Ui.badge(state.hardcoreBadge(), Badge.Tone.CRITICAL));
                if (w.incompatible()) badges.add(Ui.badge(state.incompatibleBadge(), Badge.Tone.WARNING));

                RealmsChrome.SelectableRowCard card = new RealmsChrome.SelectableRowCard()
                    .id("realms-upload-world-" + w.levelId())
                    .selected(w.levelId().equals(selected))
                    .enabled(!w.incompatible())
                    .padding(14f, 11f, 14f, 11f)
                    .gap(12f)
                    .alignItems(FlexAlign.CENTER)
                    .onClick(() -> state.select(w.levelId()))
                    .children(
                        Ui.icon(IconId.WORLD).iconSize(18f),
                        Ui.column().grow(1f).minWidth(0f).gap(3f).children(
                            Ui.label(w.name()).fontRole(FontRole.UI_BOLD).fontSize(14f).widthPercent(1f),
                            Ui.label(w.summaryMeta()).fontRole(FontRole.UI_REGULAR).fontSize(12f).muted().widthPercent(1f)
                        ),
                        badges
                    );
                list.add(card);
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(list);
        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-upload-select-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(toolbar, DialogChrome.hairline(), scroll, DialogChrome.hairline(), DialogChrome.dialogFooter("realms-upload-select-footer", List.of(uploadBtn, cancelBtn)));

        Box shell = Ui.column().fillSize().children(
            header,
            Ui.column().grow(1f).widthPercent(1f).minHeight(0f).padding(sideInset, 4f, sideInset, bottomInset)
                .alignItems(FlexAlign.CENTER).children(pane)
        );
        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsUploadSelectState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::cancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-upload-select-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-upload-select-header"), null, root.findById("realms-upload-select-pane"), snap);
    }
}

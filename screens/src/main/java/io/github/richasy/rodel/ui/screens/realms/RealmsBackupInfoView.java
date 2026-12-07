package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

/**
 * Centered architectural metadata inspection sheet for {@code RealmsBackupInfoScreen}.
 */
public final class RealmsBackupInfoView {
    private static final float CONTENT_MAX_WIDTH = 740f;

    private RealmsBackupInfoView() {}

    public static Box compose(RealmsBackupInfoState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-backup-info-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-backup-info-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-backup-info-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-backup-info-back", state.backTooltip(), state::back)
            .build();

        Box content = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 20f)
            .gap(16f);

        content.add(Ui.label(state.metadataHeading()).fontRole(FontRole.UI_BOLD).fontSize(14f));
        DialogChrome.FlatInsetCard metaCard = new DialogChrome.FlatInsetCard(false).widthPercent(1f).column();
        for (int i = 0; i < state.metadataRows().size(); i++) {
            if (i > 0) metaCard.add(DialogChrome.hairline());
            RealmsModels.KeyValueRow row = state.metadataRows().get(i);
            metaCard.add(RealmsChrome.keyValueRow(row.key(), row.value()));
        }
        content.add(metaCard);

        content.add(Ui.label(state.changesHeading()).fontRole(FontRole.UI_BOLD).fontSize(14f));
        DialogChrome.FlatInsetCard changesCard = new DialogChrome.FlatInsetCard(false).widthPercent(1f).column();
        if (state.changeRows().isEmpty()) {
            changesCard.add(
                Ui.label(state.emptyChangesLabel())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12.5f)
                    .muted()
                    .padding(12f, 12f, 12f, 12f)
            );
        } else {
            for (int i = 0; i < state.changeRows().size(); i++) {
                if (i > 0) changesCard.add(DialogChrome.hairline());
                RealmsModels.KeyValueRow row = state.changeRows().get(i);
                changesCard.add(RealmsChrome.keyValueRow(row.key(), row.value()));
            }
        }
        content.add(changesCard);

        ScrollArea scroll = Ui.scrollArea()
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(content);

        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-backup-info-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll);

        Box shell = Ui.column()
            .fillSize()
            .children(
                header,
                Ui.column()
                    .grow(1f)
                    .widthPercent(1f)
                    .minHeight(0f)
                    .padding(sideInset, 4f, sideInset, bottomInset)
                    .alignItems(FlexAlign.CENTER)
                    .children(pane)
            );
        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsBackupInfoState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-backup-info-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-backup-info-header"), null, root.findById("realms-backup-info-pane"), snap);
    }
}

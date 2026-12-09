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
 * Centered architectural snapshots list for {@code RealmsBackupScreen}.
 */
public final class RealmsBackupsView {
    private static final float CONTENT_MAX_WIDTH = 840f;

    private RealmsBackupsView() {}

    public static Box compose(RealmsBackupsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-backups-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-backups-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-backups-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-backups-back", state.backTooltip(), state::back)
            .rightContent(
                Ui.editorialButton(state.downloadLatestLabel())
                    .id("realms-backups-download")
                    .variant(Variant.PRIMARY_SOLID)
                    .icon(IconId.CLOUD)
                    .height(36f)
                    .fontSize(12.5f)
                    .onClick(state::downloadLatest)
            )
            .build();

        Box listContainer = Ui.column()
            .id("realms-backups-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 16f, 16f, 16f)
            .gap(10f);

        ScrollArea scroll = Ui.scrollArea()
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(listContainer);

        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-backups-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll);

        Runnable sync = () -> {
            listContainer.clearChildren();
            List<RealmsModels.BackupItem> items = state.backups().get();
            if (state.loading().get() && items.isEmpty()) {
                listContainer.add(
                    Ui.column()
                        .widthPercent(1f)
                        .padding(16f, 28f, 16f, 28f)
                        .gap(10f)
                        .alignItems(FlexAlign.CENTER)
                        .children(
                            Ui.label(state.loadingLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).muted(),
                            Ui.indeterminateProgressBar().width(180f).barHeight(4f)
                        )
                );
                return;
            }
            if (items.isEmpty()) {
                listContainer.add(
                    Ui.emptyState(IconId.BACKUP, state.emptyTitle(), state.emptyDescription()).framed(false)
                );
                return;
            }
            for (RealmsModels.BackupItem b : items) {
                Box badges = Ui.row().gap(6f).alignItems(FlexAlign.CENTER);
                if (!b.sizeLabel().isBlank()) {
                    badges.add(Ui.badge(b.sizeLabel(), Badge.Tone.NEUTRAL));
                }
                if (b.uploadedVersion()) {
                    badges.add(Ui.badge(state.uploadedBadgeLabel(), Badge.Tone.INFO));
                }
                if (b.changeCount() > 0) {
                    badges.add(Ui.badge(state.formatChangesCount(b.changeCount()), Badge.Tone.ACCENT));
                }

                DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
                    .id("realms-backup-" + b.backupId())
                    .row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(14f, 12f, 14f, 12f)
                    .gap(12f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.column()
                            .grow(1f)
                            .minWidth(0f)
                            .gap(6f)
                            .children(
                                Ui.label(b.timestampLabel())
                                    .fontRole(FontRole.UI_BOLD)
                                    .fontSize(14f)
                                    .widthPercent(1f),
                                badges
                            ),
                        Ui.button(state.inspectLabel())
                            .id("realms-backup-inspect-" + b.backupId())
                            .leadingIcon(IconId.INFO)
                            .height(34f)
                            .horizontalPadding(12f)
                            .onClick(() -> state.inspect(b.backupId())),
                        Ui.editorialButton(state.restoreLabel())
                            .id("realms-backup-restore-" + b.backupId())
                            .variant(Variant.PRIMARY_SOLID)
                            .icon(IconId.UNDO)
                            .height(34f)
                            .onClick(() -> state.restore(b.backupId()))
                    );
                listContainer.add(card);
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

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

    public static void registerShortcuts(UiRoot root, RealmsBackupsState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-backups-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-backups-header"), null, root.findById("realms-backups-pane"), snap);
    }
}

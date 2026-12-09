package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.List;

/**
 * Centered frosted architectural confirmation screen replacing vanilla {@code BackupConfirmScreen}.
 * Provides optional cached-data erasure checkbox and explicit footer actions without a top-right
 * close button.
 */
public final class BackupConfirmView {
    private BackupConfirmView() {}

    public static Box compose(BackupConfirmState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact
            ? Math.max(300f, logicalWidth - 32f)
            : Math.min(582f, Math.max(320f, logicalWidth - 48f));

        Box root = Ui.box()
            .id("backup-confirm-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("backup-confirm-backdrop");

        Box scrimStage = Ui.column()
            .id("backup-confirm-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        Box header = Ui.row()
            .id("backup-confirm-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(20f, 0f, 20f, 0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(IconId.BACKUP)
                    .iconSize(20f)
                    .shrink(0f)
                    .color(UiTheme::primary),
                Ui.label(state.title())
                    .id("backup-confirm-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(17f)
                    .grow(1f)
                    .minWidth(0f)
            );

        Box body = Ui.column()
            .id("backup-confirm-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f)
            .children(
                Ui.paragraph(state.description())
                    .id("backup-confirm-description")
                    .fontSize(13.5f)
            );

        if (state.promptForCacheErase()) {
            Checkbox eraseCheckbox = Ui.checkbox(state.eraseCacheLabel(), state.eraseCache().get())
                .id("backup-confirm-erase-cache")
                .onChange(state::setEraseCache);
            body.add(eraseCheckbox);
        }

        EditorialButton backupBtn = Ui.editorialButton(state.backupAndProceedLabel())
            .id("backup-confirm-backup")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.BACKUP)
            .iconSize(15f)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13f)
            .onClick(state::invokeBackupAndProceed);

        BevelButton skipBtn = Ui.button(state.skipAndProceedLabel())
            .id("backup-confirm-skip")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13f)
            .horizontalPadding(10f)
            .onClick(state::invokeSkipAndProceed);

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("backup-confirm-cancel")
            .fontSize(13f)
            .horizontalPadding(10f)
            .onClick(state::invokeCancel);

        Box footer;
        if (compact) {
            cancelBtn.widthPercent(1f).height(36f);
            Box primaryRow = Ui.row()
                .widthPercent(1f)
                .shrink(0f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER)
                .children(backupBtn, skipBtn);
            footer = Ui.column()
                .id("backup-confirm-footer")
                .widthPercent(1f)
                .shrink(0f)
                .padding(20f, 14f, 20f, 14f)
                .gap(8f)
                .children(primaryRow, cancelBtn);
        } else {
            cancelBtn.grow(1f).minWidth(0f).height(38f);
            footer = DialogChrome.dialogFooter(
                "backup-confirm-footer",
                List.of(backupBtn, skipBtn, cancelBtn)
            );
        }

        FrostedOrnamentSlab panel = FrostedOrnamentSlab.acrylic()
            .surfaceOpacity(0.90f, 0.84f)
            .borderAlpha(0.82f)
            .popoverHighContrast(true)
            .id("backup-confirm-panel")
            .width(maxPanelW)
            .children(header, DialogChrome.hairline(), body, DialogChrome.hairline(), footer);

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, BackupConfirmState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeCancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("backup-confirm-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("backup-confirm-panel"), snap);
    }
}

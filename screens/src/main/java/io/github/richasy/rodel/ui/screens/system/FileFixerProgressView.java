package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.List;
import java.util.Locale;

/**
 * Centered architectural frosted progress dialog replacing vanilla {@code FileFixerProgressScreen},
 * showing overall file-upgrade progress, live file/stage KPI metrics, current phase sub-progress,
 * and a WinUI 3 right-half-width Cancel button.
 */
public final class FileFixerProgressView {
    private FileFixerProgressView() {}

    public static Box compose(FileFixerProgressState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 560f;

        Box root = Ui.box()
            .id("file-fixer-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("file-fixer-backdrop");

        Box scrimStage = Ui.column()
            .id("file-fixer-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.50f : 0.62f));

        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.WRENCH, false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("file-fixer-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("file-fixer-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("file-fixer-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        Label statusLabel = Ui.label(state.scanningText())
            .id("file-fixer-status")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .grow(1f)
            .minWidth(0f);

        Label overallPctLabel = Ui.label("")
            .id("file-fixer-percent")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .color(UiTheme::primary)
            .shrink(0f);

        Box statusRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(statusLabel, overallPctLabel);

        ProgressBar overallBar = Ui.progressBar(0.0)
            .id("file-fixer-overall-bar")
            .widthPercent(1f)
            .barHeight(8f);

        Label upgradedVal = Ui.label("0")
            .id("file-fixer-upgraded-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16f);
        Label totalVal = Ui.label("0")
            .id("file-fixer-total-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16f);
        Label stageVal = Ui.label("0/0")
            .id("file-fixer-stage-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16f);

        Box metricsRow = Ui.row()
            .id("file-fixer-metrics")
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .children(
                metricTile(state.upgradedMetricLabel(), upgradedVal),
                metricTile(state.totalMetricLabel(), totalVal),
                metricTile(state.stageMetricLabel(), stageVal)
            );

        Label phaseLabel = Ui.label("")
            .id("file-fixer-phase-label")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f)
            .grow(1f)
            .minWidth(0f);
        Label phasePctLabel = Ui.label("0%")
            .id("file-fixer-phase-percent")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f)
            .muted()
            .shrink(0f);
        ProgressBar phaseBar = Ui.progressBar(0.0)
            .id("file-fixer-phase-bar")
            .widthPercent(1f)
            .barHeight(5f);

        DialogChrome.FlatInsetCard phaseCard = new DialogChrome.FlatInsetCard(false)
            .id("file-fixer-phase-card")
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 11f, 14f, 11f)
            .gap(8f)
            .children(
                Ui.row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .gap(8f)
                    .alignItems(FlexAlign.CENTER)
                    .children(phaseLabel, phasePctLabel),
                phaseBar
            );

        Box body = Ui.column()
            .id("file-fixer-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 18f)
            .gap(12f)
            .children(statusRow, overallBar, metricsRow, phaseCard);

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("file-fixer-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .enabled(state.cancelEnabled().get())
            .onClick(state::invokeCancel);

        Box footer = DialogChrome.dialogFooter("file-fixer-footer", List.of(cancelBtn));

        Runnable syncAll = () -> {
            boolean scanning = state.scanning().get();
            cancelBtn.enabled(state.cancelEnabled().get());
            if (scanning) {
                statusLabel.text(state.scanningText());
                overallPctLabel.text("");
                overallBar.indeterminate(true);
                metricsRow.visible(false);
                phaseCard.visible(false);
            } else {
                float p = state.totalProgress().get();
                int pct = Math.max(0, Math.min(100, (int) Math.floor(p * 100f)));
                String phase = state.typeLabel().get();
                statusLabel.text(state.title());
                overallPctLabel.text(pct + "%");
                overallBar.progress(p);

                upgradedVal.text(String.valueOf(state.totalFinished().get()));
                totalVal.text(String.valueOf(state.totalOperations().get()));
                stageVal.text(state.stageCurrent().get() + "/" + state.stageTotal().get());
                metricsRow.visible(true);

                float tp = state.typeProgress().get();
                int tPct = Math.max(0, Math.min(100, (int) Math.floor(tp * 100f)));
                phaseLabel.text(!phase.isBlank() ? phase : state.title());
                phasePctLabel.text(tPct + "%");
                phaseBar.progress(tp);
                phaseCard.visible(!phase.isBlank());
            }
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("file-fixer-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body,
                DialogChrome.hairline(),
                footer
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("file-fixer-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("file-fixer-panel"), snap);
    }

    private static Box metricTile(String label, Label valueLabel) {
        return Ui.column()
            .grow(1f)
            .minWidth(0f)
            .padding(12f, 10f)
            .gap(4f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.ink(), t.isLight() ? 0.045f : 0.055f))
            .children(
                Ui.label(label)
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11f)
                    .muted(),
                valueLabel
            );
    }
}

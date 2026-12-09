package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.Locale;

/**
 * Centered frosted architectural status &amp; progress card shared by {@code GenericMessageScreen},
 * {@code ProgressScreen}, {@code GenericWaitingScreen}, {@code ConnectScreen}, and
 * {@code ServerReconfigScreen}.
 */
public final class StatusProgressView {
    private StatusProgressView() {}

    public static Box compose(StatusProgressState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 500f;

        Box root = Ui.box()
            .id("status-progress-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("status-progress-backdrop");

        Box scrimStage = Ui.column()
            .id("status-progress-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.50f : 0.62f));

        // --- 1. Header ---
        boolean initiallyCompleted = state.mode().get() == StatusProgressState.Mode.COMPLETED;
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(
            initiallyCompleted ? IconId.CHECK : state.icon(),
            t -> state.mode().get() == StatusProgressState.Mode.COMPLETED
                ? t.semantics().success()
                : t.primary()
        );

        Label titleLabel = Ui.label(state.title().get())
            .id("status-progress-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(17.5f)
            .widthPercent(1f);

        Box headerText = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            headerText.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("status-progress-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        headerText.add(titleLabel);

        Box header = Ui.row()
            .id("status-progress-header")
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, headerText);

        // --- 2. Body (optional wrapped message + live stage/progress bar + optional action hint) ---
        Box body = Ui.column()
            .id("status-progress-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 18f)
            .gap(12f);

        String messageText = state.message().get();
        if (!messageText.isBlank()) {
            body.add(
                new ConfirmDialogView.WrappedCopyNode(messageText, 13.5f)
                    .id("status-progress-message")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        Label stageLabel = Ui.label(state.stage().get())
            .id("status-progress-stage-text")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .muted()
            .grow(1f)
            .minWidth(0f);

        Label percentLabel = Ui.label("")
            .id("status-progress-percent")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .color(UiTheme::primary)
            .shrink(0f);

        Box stageRow = Ui.row()
            .id("status-progress-stage-row")
            .widthPercent(1f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(stageLabel, percentLabel);

        ProgressBar progressBar = Ui.progressBar(state.progress().get())
            .id("status-progress-bar")
            .widthPercent(1f)
            .barHeight(6f);

        Label hintLabel = Ui.label(state.actionHint().get())
            .id("status-progress-hint")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .muted()
            .widthPercent(1f);

        body.add(stageRow);
        body.add(progressBar);
        body.add(hintLabel);

        // --- 3. Optional Footer Action ---
        AbstractButtonNode<?> actionButton = initiallyCompleted
            ? Ui.editorialButton(state.actionLabel().get())
                .id("status-progress-action")
                .variant(Variant.PRIMARY_SOLID)
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .enabled(state.actionEnabled().get())
                .onClick(state::invokeAction)
            : Ui.button(state.actionLabel().get())
                .id("status-progress-action")
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .horizontalPadding(14f)
                .enabled(state.actionEnabled().get())
                .onClick(state::invokeAction);

        Box footerDivider = hairline();
        Box footer = Ui.row()
            .id("status-progress-footer")
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(Ui.box().grow(1f).minWidth(0f), actionButton);

        Runnable syncAll = () -> {
            titleLabel.text(state.title().get());
            String st = state.stage().get();
            StatusProgressState.Mode mode = state.mode().get();
            float p = state.progress().get();

            if (mode == StatusProgressState.Mode.COMPLETED) {
                progressBar.visible(false);
                percentLabel.visible(false);
                stageLabel.text(st);
                stageRow.visible(!st.isBlank());
            } else if (mode == StatusProgressState.Mode.DETERMINATE) {
                progressBar.visible(true);
                progressBar.progress(p);
                int pct = Math.max(0, Math.min(100, Math.round(p * 100f)));
                percentLabel.text(pct + "%");
                percentLabel.visible(true);
                stageLabel.text(st);
                stageRow.visible(true);
            } else {
                progressBar.visible(true);
                progressBar.indeterminate(true);
                percentLabel.visible(false);
                stageLabel.text(st);
                stageRow.visible(!st.isBlank());
            }

            String hint = state.actionHint().get();
            hintLabel.text(hint);
            hintLabel.visible(!hint.isBlank());

            boolean showFooter = state.actionVisible().get();
            footerDivider.visible(showFooter);
            footer.visible(showFooter);
            actionButton.label(state.actionLabel().get());
            actionButton.enabled(state.actionEnabled().get());
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("status-progress-panel")
            .width(maxPanelW)
            .children(
                header,
                hairline(),
                body,
                footerDivider,
                footer
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, StatusProgressState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeEscape);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("status-progress-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("status-progress-panel"), snap);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }
}

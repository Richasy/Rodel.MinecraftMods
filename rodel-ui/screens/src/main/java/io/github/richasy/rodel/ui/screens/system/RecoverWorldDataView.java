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
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState.DiagnosticFile;

import java.util.List;
import java.util.Locale;

/**
 * Centered architectural frosted dialog replacing vanilla {@code RecoverWorldDataScreen},
 * displaying {@code level.dat} and {@code level.dat_old} diagnostics inside a sharp 90-degree
 * inset ledger alongside inline bug-tracker access and restore actions.
 */
public final class RecoverWorldDataView {
    private RecoverWorldDataView() {}

    public static Box compose(RecoverWorldDataState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 680f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 580f;

        Box root = Ui.box()
            .id("recover-world-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("recover-world-backdrop");

        Box scrimStage = Ui.column()
            .id("recover-world-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.WRENCH, true);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("recover-world-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("recover-world-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("recover-world-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        Box body = Ui.column()
            .id("recover-world-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 18f)
            .gap(14f);

        if (!state.message().isBlank()) {
            body.add(new WrappedParagraphNode(state.message(), 13.5f).id("recover-world-message"));
        }

        if (!state.files().isEmpty()) {
            DialogChrome.FlatInsetCard ledger = new DialogChrome.FlatInsetCard(false)
                .id("recover-world-diagnostics")
                .widthPercent(1f)
                .shrink(0f);
            for (int i = 0; i < state.files().size(); i++) {
                if (i > 0) {
                    ledger.add(DialogChrome.hairline());
                }
                ledger.add(buildDiagnosticRow(state.files().get(i)));
            }
            body.add(ledger);
        }

        if (!state.bugTrackerLabel().isBlank()) {
            BevelButton bugBtn = Ui.button(state.bugTrackerLabel())
                .id("recover-world-bugtracker")
                .subtle()
                .leadingIcon(IconId.OPEN_EXTERNAL)
                .height(30f)
                .fontSize(12.5f)
                .horizontalPadding(10f)
                .shrink(0f)
                .onClick(state::invokeReportBug);
            body.add(
                Ui.row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .alignItems(FlexAlign.CENTER)
                    .children(bugBtn)
            );
        }

        EditorialButton restoreBtn = Ui.editorialButton(state.restoreLabel())
            .id("recover-world-restore")
            .variant(Variant.PRIMARY_SOLID)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .enabled(state.canRestore())
            .onClick(state::invokeRestore);
        if (!state.canRestore() && state.noFallbackTooltip() != null) {
            restoreBtn.tooltip(state.noFallbackTooltip());
        }

        BevelButton backBtn = Ui.button(state.backLabel())
            .id("recover-world-back")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeBack);

        Box footer = DialogChrome.dialogFooter("recover-world-footer", List.of(backBtn, restoreBtn));

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("recover-world-panel")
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

    public static void registerShortcuts(UiRoot root, RecoverWorldDataState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeBack);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("recover-world-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("recover-world-panel"), snap);
    }

    private static Box buildDiagnosticRow(DiagnosticFile file) {
        Badge.Tone badgeTone = switch (file.health()) {
            case OK -> Badge.Tone.SUCCESS;
            case MISSING -> Badge.Tone.WARNING;
            case CORRUPTED -> Badge.Tone.CRITICAL;
        };
        IconId icon = switch (file.health()) {
            case OK -> IconId.SUCCESS;
            case MISSING -> IconId.WARNING;
            case CORRUPTED -> IconId.ERROR;
        };

        Box topRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(icon)
                    .iconSize(15f)
                    .shrink(0f)
                    .color(t -> switch (file.health()) {
                        case OK -> t.semantics().success();
                        case MISSING -> t.semantics().warning();
                        case CORRUPTED -> t.semantics().critical();
                    }),
                Ui.label(file.fileName())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(13f)
                    .shrink(0f),
                Ui.label(file.timestampLabel())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .muted()
                    .grow(1f)
                    .minWidth(0f),
                Ui.badge(file.statusBadge())
                    .tone(badgeTone)
                    .shrink(0f)
            );

        Box row = Ui.column()
            .id("recover-file-" + file.id())
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 11f, 14f, 11f)
            .gap(5f)
            .children(topRow);

        if (file.detail() != null) {
            row.add(new WrappedParagraphNode(file.detail(), 11.5f, FontRole.UI_REGULAR, UiTheme::muted));
        }
        return row;
    }
}

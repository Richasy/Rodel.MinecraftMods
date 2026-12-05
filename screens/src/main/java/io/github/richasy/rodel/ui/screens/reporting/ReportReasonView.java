package io.github.richasy.rodel.ui.screens.reporting;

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
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonState.ReasonOption;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Centered architectural frosted dialog replacing vanilla {@code ReportReasonSelectionScreen},
 * displaying compatible report categories inside a sharp 90-degree scrollable list with single
 * left-bar selection discipline and a live wrapped description pane beneath.
 */
public final class ReportReasonView {
    private ReportReasonView() {}

    public static Box compose(ReportReasonState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 700f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 620f;
        float maxListH = Math.max(170f, Math.min(280f, logicalHeight - 320f));

        Box root = Ui.box()
            .id("report-reason-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("report-reason-backdrop");

        Box scrimStage = Ui.column()
            .id("report-reason-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.54f : 0.64f));

        // --- Header ---
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.SHIELD, false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("report-reason-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("report-reason-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        BevelButton readInfoBtn = Ui.button(state.readInfoLabel())
            .id("report-reason-read-info")
            .subtle()
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .height(30f)
            .fontSize(12f)
            .horizontalPadding(10f)
            .shrink(0f)
            .onClick(state::invokeReadInfo);

        Box header = Ui.row()
            .id("report-reason-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 16f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack, readInfoBtn);

        // --- Scrollable Category List ---
        Map<String, DialogChrome.DialogNavRow> rowsById = new LinkedHashMap<>();
        DialogChrome.FlatInsetCard listContainer = new DialogChrome.FlatInsetCard(false)
            .id("report-reason-list")
            .widthPercent(1f)
            .shrink(0f);

        List<ReasonOption> reasons = state.reasons();
        for (int i = 0; i < reasons.size(); i++) {
            if (i > 0) {
                listContainer.add(DialogChrome.hairline());
            }
            ReasonOption opt = reasons.get(i);
            DialogChrome.DialogNavRow row = new DialogChrome.DialogNavRow(
                "report-reason-item-" + opt.id(),
                null,
                opt.title(),
                null,
                null,
                true,
                () -> state.selectReason(opt.id())
            );
            rowsById.put(opt.id(), row);
            listContainer.add(row);
        }

        ScrollArea listScroll = Ui.scrollArea()
            .id("report-reason-scroll")
            .widthPercent(1f)
            .maxHeight(maxListH)
            .shrink(0f)
            .children(listContainer);

        // --- Live Description Callout ---
        WrappedParagraphNode descBody = new WrappedParagraphNode("", 12.5f, FontRole.UI_REGULAR, UiTheme::muted)
            .id("report-reason-desc-body");

        DialogChrome.FlatInsetCard descCard = new DialogChrome.FlatInsetCard(true)
            .id("report-reason-desc-card")
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 11f, 14f, 11f)
            .gap(5f)
            .children(
                Ui.label(state.descriptionHeading())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12f)
                    .widthPercent(1f),
                descBody
            );

        Box body = Ui.column()
            .id("report-reason-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(12f)
            .children(listScroll, descCard);

        // --- Footer ---
        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("report-reason-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeCancel);

        EditorialButton doneBtn = Ui.editorialButton(state.doneLabel())
            .id("report-reason-done")
            .variant(Variant.PRIMARY_SOLID)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::invokeConfirm);

        Box footer = DialogChrome.dialogFooter("report-reason-footer", List.of(cancelBtn, doneBtn));

        Runnable syncAll = () -> {
            ReasonOption selected = state.selectedReason();
            String selectedId = selected != null ? selected.id() : "";
            for (var entry : rowsById.entrySet()) {
                entry.getValue().selected(entry.getKey().equals(selectedId));
            }
            descBody.text(selected != null ? selected.description() : "");
            descCard.visible(selected != null && !selected.description().isBlank());
            doneBtn.enabled(selected != null);
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("report-reason-panel")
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

    public static void registerShortcuts(UiRoot root, ReportReasonState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeCancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("report-reason-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("report-reason-panel"), snap);
    }
}

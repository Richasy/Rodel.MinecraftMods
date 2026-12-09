package io.github.richasy.rodel.ui.screens.reporting;

import io.github.richasy.rodel.ui.core.input.CursorShape;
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
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerState.ReportKind;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Centered architectural frosted composer replacing vanilla {@code ChatReportScreen},
 * {@code SkinReportScreen}, and {@code NameReportScreen}. Uses sharp 90-degree inset selectors,
 * an interactive rotatable 3D {@link PlayerSkinPreviewNode} for skin reports, non-frosted inner
 * inputs, wrapped attestation copy, and an inline discard-draft modal.
 */
public final class AbuseReportComposerView {
    private AbuseReportComposerView() {}

    public static Box compose(AbuseReportComposerState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 720f;
        boolean skinSplit = state.kind() == ReportKind.SKIN && !compact;
        float maxPanelW = compact
            ? Math.max(300f, logicalWidth - 32f)
            : (skinSplit ? 648f : 580f);
        float maxScrollH = Math.max(200f, logicalHeight - 210f);
        AbuseReportComposerState.Strings strings = state.strings();

        Box root = Ui.box()
            .id("report-composer-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("report-composer-backdrop");

        Box scrimStage = Ui.column()
            .id("report-composer-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.54f : 0.64f));

        // --- Header ---
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.SHIELD, true);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!strings.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(strings.eyebrow().toUpperCase(Locale.ROOT))
                    .id("report-composer-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(strings.title())
                .id("report-composer-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("report-composer-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        // --- Form Column ---
        Box formCol = Ui.column()
            .id("report-composer-form")
            .grow(1f)
            .minWidth(0f)
            .gap(14f);

        if (state.kind() == ReportKind.NAME && state.reportedNameBanner() != null) {
            DialogChrome.FlatInsetCard banner = new DialogChrome.FlatInsetCard(true)
                .row()
                .id("report-name-banner")
                .widthPercent(1f)
                .shrink(0f)
                .padding(14f, 11f, 14f, 11f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.icon(IconId.FONT)
                        .iconSize(16f)
                        .shrink(0f)
                        .color(t -> t.semantics().critical()),
                    new WrappedParagraphNode(state.reportedNameBanner(), 13.5f, FontRole.UI_SEMIBOLD, UiTheme::ink)
                        .grow(1f)
                        .minWidth(0f)
                );
            formCol.add(banner);
        }

        DialogChrome.@Nullable DialogNavRow chatSelectorRow = null;
        DialogChrome.@Nullable DialogNavRow reasonSelectorRow = null;

        if (state.kind() == ReportKind.CHAT || state.kind() == ReportKind.SKIN) {
            DialogChrome.FlatInsetCard selectors = new DialogChrome.FlatInsetCard(false)
                .id("report-composer-selectors")
                .widthPercent(1f)
                .shrink(0f);

            if (state.kind() == ReportKind.CHAT) {
                chatSelectorRow = new DialogChrome.DialogNavRow(
                    "report-select-chat",
                    IconId.CHAT,
                    strings.selectChatLabel(),
                    state.selectedChatSummary().get(),
                    IconId.CHEVRON_RIGHT,
                    true,
                    state::invokeSelectChat
                );
                selectors.add(chatSelectorRow);
                selectors.add(DialogChrome.hairline());
            }

            reasonSelectorRow = new DialogChrome.DialogNavRow(
                "report-select-reason",
                IconId.INFO,
                strings.reasonSectionLabel(),
                state.selectedReasonTitle().get().isBlank()
                    ? strings.selectReasonPlaceholder()
                    : state.selectedReasonTitle().get(),
                IconId.CHEVRON_RIGHT,
                true,
                state::invokeSelectReason
            );
            selectors.add(reasonSelectorRow);
            formCol.add(selectors);
        }

        // Comments block
        Label counterLabel = Ui.label(state.comments().get().length() + " / " + state.maxCommentsLength())
            .id("report-comment-counter")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .muted()
            .shrink(0f);

        Box commentHeader = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.label(strings.commentLabel())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12.5f)
                    .grow(1f)
                    .minWidth(0f),
                counterLabel
            );

        TextInput commentInput = Ui.textInput()
            .id("report-comment-input")
            .placeholder(strings.commentPlaceholder())
            .text(state.comments().get())
            .maxLength(state.maxCommentsLength())
            .frosted(false)
            .widthPercent(1f)
            .height(38f)
            .onChange(val -> {
                state.setCommentsFromUi(val);
                counterLabel.text(val.length() + " / " + state.maxCommentsLength());
            });

        Box commentBlock = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f)
            .children(commentHeader, commentInput);
        formCol.add(commentBlock);

        // Attestation checkbox + wrapped copy
        Checkbox attestCheckbox = Ui.checkbox(state.attested().get())
            .id("report-attest-checkbox")
            .width(18f)
            .height(18f)
            .shrink(0f)
            .onChange(state::setAttestedFromUi);

        Box attestRow = new ClickableRowBox(() -> {
            boolean next = !attestCheckbox.isChecked();
            attestCheckbox.checked(next);
            state.setAttestedFromUi(next);
        })
            .id("report-attest-row")
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.START)
            .children(
                attestCheckbox,
                new WrappedParagraphNode(strings.attestationLabel(), 12.5f, FontRole.UI_REGULAR, UiTheme::muted)
                    .id("report-attest-text")
                    .margin(0f, 1.5f, 0f, 0f)
                    .grow(1f)
                    .minWidth(0f)
            );
        formCol.add(attestRow);

        // Validation hint row
        Label validationLabel = Ui.label(state.cannotSendReason().get())
            .id("report-validation-hint")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .color(t -> t.semantics().warning())
            .widthPercent(1f)
            .shrink(0f);
        formCol.add(validationLabel);

        // Body layout: optional 3D skin pedestal alongside form
        Box bodyContent;
        if (state.kind() == ReportKind.SKIN) {
            PlayerSkinPreviewNode skinPreview = new PlayerSkinPreviewNode(
                state.skinPreviewKey(),
                strings.skinDragHint()
            ).id("report-skin-preview");
            if (skinSplit) {
                bodyContent = Ui.row()
                    .id("report-composer-body")
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(20f, 16f, 20f, 16f)
                    .gap(16f)
                    .alignItems(FlexAlign.START)
                    .children(skinPreview, formCol);
            } else {
                bodyContent = Ui.column()
                    .id("report-composer-body")
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(20f, 16f, 20f, 16f)
                    .gap(14f)
                    .alignItems(FlexAlign.CENTER)
                    .children(skinPreview, formCol.widthPercent(1f));
            }
        } else {
            bodyContent = Ui.column()
                .id("report-composer-body")
                .widthPercent(1f)
                .shrink(0f)
                .padding(20f, 16f, 20f, 16f)
                .children(formCol.widthPercent(1f));
        }

        ScrollArea bodyScroll = Ui.scrollArea()
            .id("report-composer-scroll")
            .widthPercent(1f)
            .maxHeight(maxScrollH)
            .shrink(0f)
            .children(bodyContent);

        // --- Footer ---
        BevelButton backBtn = Ui.button(strings.backLabel())
            .id("report-composer-back")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .onClick(state::requestClose);

        EditorialButton sendBtn = Ui.editorialButton(strings.sendLabel())
            .id("report-composer-send")
            .variant(Variant.PRIMARY_SOLID)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .enabled(state.canSend().get())
            .onClick(state::invokeSend);

        Box footer = DialogChrome.dialogFooter("report-composer-footer", List.of(backBtn, sendBtn));

        DialogChrome.@Nullable DialogNavRow finalChatRow = chatSelectorRow;
        DialogChrome.@Nullable DialogNavRow finalReasonRow = reasonSelectorRow;
        Runnable syncAll = () -> {
            if (finalChatRow != null) {
                String summary = state.selectedChatSummary().get();
                finalChatRow.subtitle(summary.isBlank() ? null : summary);
            }
            if (finalReasonRow != null) {
                String reason = state.selectedReasonTitle().get();
                finalReasonRow.subtitle(reason.isBlank() ? strings.selectReasonPlaceholder() : reason);
            }
            boolean ready = state.canSend().get();
            String blocker = state.cannotSendReason().get();
            sendBtn.enabled(ready);
            sendBtn.tooltip(!ready && !blocker.isBlank() ? blocker : null);
            validationLabel.text(blocker);
            validationLabel.visible(!ready && !blocker.isBlank());
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("report-composer-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                bodyScroll,
                DialogChrome.hairline(),
                footer
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void bindOverlayAndShortcuts(UiRoot uiRoot, AbuseReportComposerState state) {
        uiRoot.shortcuts().register(KeyCode.ESCAPE, 0, () -> {
            if (uiRoot.overlays().dismissTop()) {
                return;
            }
            state.requestClose();
        });
        state.setDiscardPromptCallback(() -> openDiscardModal(uiRoot, state));
    }

    public static void openDiscardModal(UiRoot uiRoot, AbuseReportComposerState state) {
        if (uiRoot.overlays().isOpen("report-discard-modal")) {
            return;
        }
        AbuseReportComposerState.Strings s = state.strings();
        ModalDialog dialog = new ModalDialog(s.discardTitle())
            .icon(IconId.WARNING)
            .closeButton(false)
            .body(new WrappedParagraphNode(s.discardMessage(), 13.5f))
            .secondaryAction(s.discardReturnLabel(), () -> {})
            .primaryAction(s.discardSaveDraftLabel(), state::invokeSaveDraftAndClose)
            .criticalAction(s.discardLeaveLabel(), state::invokeDiscardAndClose);
        dialog.openOn(uiRoot, "report-discard-modal", true, null);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("report-composer-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("report-composer-panel"), snap);
    }

    private static final class ClickableRowBox extends Box {
        private final Runnable onToggle;

        ClickableRowBox(Runnable onToggle) {
            this.onToggle = onToggle;
            row();
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button == 0 && inside) {
                onToggle.run();
                return true;
            }
            return false;
        }
    }
}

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
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.social.PlayerAvatarNode;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.List;
import java.util.Locale;

/**
 * Centered architectural frosted dialog replacing vanilla {@code ReportPlayerScreen}, presenting
 * the reported player identity and a sharp 90-degree single-container menu of full-row report
 * categories with a WinUI 3 right-half-width Cancel button.
 */
public final class ReportPlayerView {
    private ReportPlayerView() {}

    public static Box compose(ReportPlayerState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 660f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 540f;

        Box root = Ui.box()
            .id("report-player-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("report-player-backdrop");

        Box scrimStage = Ui.column()
            .id("report-player-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.54f : 0.64f));

        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.SHIELD, true);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("report-player-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("report-player-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("report-player-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        Box body = Ui.column()
            .id("report-player-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f);

        // Target player identity strip
        if (!state.playerName().isBlank()) {
            Box nameCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(2f)
                .children(
                    Ui.label(state.playerName())
                        .id("report-player-target-name")
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(14f)
                        .widthPercent(1f)
                );
            if (!state.playerSubtitle().isBlank()) {
                nameCol.add(
                    Ui.label(state.playerSubtitle())
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(11.5f)
                        .muted()
                        .widthPercent(1f)
                );
            }
            DialogChrome.FlatInsetCard targetCard = new DialogChrome.FlatInsetCard(true)
                .row()
                .id("report-player-target")
                .widthPercent(1f)
                .shrink(0f)
                .padding(12f, 10f, 12f, 10f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    new PlayerAvatarNode(state.playerName(), 36f, PlayerAvatarNode.StatusDot.NONE),
                    nameCol
                );
            body.add(targetCard);
        }

        if (!state.message().isBlank()) {
            body.add(new WrappedParagraphNode(state.message(), 13.5f).id("report-player-message"));
        }

        String chatSub = state.chatEnabled()
            ? state.chatSubtitle()
            : (state.chatDisabledReason() != null ? state.chatDisabledReason() : state.chatSubtitle());
        DialogChrome.DialogNavRow chatRow = new DialogChrome.DialogNavRow(
            "report-type-chat",
            IconId.CHAT,
            state.chatTitle(),
            chatSub,
            IconId.CHEVRON_RIGHT,
            state.chatEnabled(),
            state::invokeReportChat
        );
        if (!state.chatEnabled() && state.chatDisabledReason() != null) {
            chatRow.disabledTooltip(state.chatDisabledReason());
        }

        DialogChrome.DialogNavRow skinRow = new DialogChrome.DialogNavRow(
            "report-type-skin",
            IconId.PERSON,
            state.skinTitle(),
            state.skinSubtitle(),
            IconId.CHEVRON_RIGHT,
            true,
            state::invokeReportSkin
        );

        DialogChrome.DialogNavRow nameRow = new DialogChrome.DialogNavRow(
            "report-type-name",
            IconId.FONT,
            state.nameTitle(),
            state.nameSubtitle(),
            IconId.CHEVRON_RIGHT,
            true,
            state::invokeReportName
        );

        DialogChrome.FlatInsetCard categoryList = new DialogChrome.FlatInsetCard(false)
            .id("report-player-categories")
            .widthPercent(1f)
            .shrink(0f)
            .children(
                chatRow,
                DialogChrome.hairline(),
                skinRow,
                DialogChrome.hairline(),
                nameRow
            );
        body.add(categoryList);

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("report-player-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeCancel);

        Box footer = DialogChrome.dialogFooter("report-player-footer", List.of(cancelBtn));

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("report-player-panel")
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

    public static void registerShortcuts(UiRoot root, ReportPlayerState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeCancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("report-player-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("report-player-panel"), snap);
    }
}

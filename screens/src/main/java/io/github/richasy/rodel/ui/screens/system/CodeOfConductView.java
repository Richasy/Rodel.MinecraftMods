package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.Locale;

/**
 * Centered architectural frosted dialog replacing vanilla {@code CodeOfConductScreen},
 * featuring a recessed scrollable document well for long server guidelines, opt-in checkbox,
 * and symmetrical Acknowledge / Disconnect footer buttons.
 */
public final class CodeOfConductView {
    private CodeOfConductView() {}

    public static Box compose(CodeOfConductState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 680f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 580f;
        float maxDocHeight = Math.max(140f, Math.min(320f, logicalHeight - 290f));

        Box root = Ui.box()
            .id("coc-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("coc-backdrop");

        Box scrimStage = Ui.column()
            .id("coc-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.55f : 0.65f));

        // --- 1. Header ---
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.SHIELD, false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("coc-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> t.muted())
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("coc-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("coc-header")
            .widthPercent(1f)
            .minHeight(64f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        String serverName = state.serverName();
        if (serverName != null && !serverName.isBlank()) {
            header.add(
                Ui.badge(serverName)
                    .id("coc-server-badge")
                    .tone(Badge.Tone.NEUTRAL)
                    .icon(IconId.SERVER)
                    .shrink(0f)
            );
        }

        // --- 2. Scrollable Document Well & Opt-In Checkbox ---
        Box docInner = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 12f, 14f, 12f)
            .children(
                new ConfirmDialogView.WrappedCopyNode(state.documentText(), 13.5f)
                    .id("coc-document")
                    .widthPercent(1f)
                    .shrink(0f)
            );

        ScrollArea docScroll = Ui.scrollArea()
            .id("coc-scroll")
            .widthPercent(1f)
            .maxHeight(maxDocHeight)
            .shrink(0f)
            .children(docInner);

        SurfacePanel docWell = Ui.panel()
            .column()
            .id("coc-document-well")
            .acrylic(false)
            .elevatedShadow(false)
            .widthPercent(1f)
            .shrink(0f)
            .children(docScroll);

        Box body = Ui.column()
            .id("coc-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f)
            .children(docWell);

        if (!state.checkboxLabel().isBlank()) {
            Checkbox optOut = Ui.checkbox(state.checkboxLabel(), state.isStopShowing())
                .id("coc-checkbox")
                .onChange(state::setStopShowing);
            state.setViewSyncCallback(() -> optOut.checked(state.isStopShowing()));
            body.add(optOut);
        }

        // --- 3. Footer ---
        var acknowledgeButton = Ui.editorialButton(state.acknowledgeLabel())
            .id("coc-acknowledge")
            .variant(Variant.PRIMARY_SOLID)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::invokeAcknowledge);

        BevelButton disconnectButton = Ui.button(state.disconnectLabel())
            .id("coc-disconnect")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeDisconnect);

        Box footer = Ui.row()
            .id("coc-footer")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(acknowledgeButton, disconnectButton);

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("coc-panel")
            .width(maxPanelW)
            .children(
                header,
                hairline(),
                body,
                hairline(),
                footer
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("coc-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("coc-panel"), snap);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }
}

package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState.ActionOption;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Centered architectural frosted dialog replacing vanilla {@code UnsupportedGraphicsWarningScreen},
 * presenting detected renderer/vendor/version telemetry inside a sharp 90-degree spec ledger and
 * honoring the WinUI 3 ContentDialog single-button half-width footer convention.
 */
public final class HardwareWarningView {
    private HardwareWarningView() {}

    public static Box compose(HardwareWarningState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 680f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 580f;

        Box root = Ui.box()
            .id("hardware-warning-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("hardware-warning-backdrop");

        Box scrimStage = Ui.column()
            .id("hardware-warning-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(
            IconId.DISPLAY,
            t -> t.semantics().warning()
        );
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("hardware-warning-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("hardware-warning-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("hardware-warning-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        Box body = Ui.column()
            .id("hardware-warning-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 18f)
            .gap(14f);

        if (!state.message().isBlank()) {
            body.add(new WrappedParagraphNode(state.message(), 13.5f).id("hardware-warning-message"));
        }

        if (!state.specLines().isEmpty()) {
            DialogChrome.FlatInsetCard specs = new DialogChrome.FlatInsetCard(false)
                .id("hardware-warning-specs")
                .widthPercent(1f)
                .shrink(0f)
                .padding(14f, 10f, 14f, 10f)
                .gap(6f);
            for (int i = 0; i < state.specLines().size(); i++) {
                specs.add(
                    new WrappedParagraphNode(state.specLines().get(i), 12f, FontRole.UI_SEMIBOLD, UiTheme::muted)
                        .id("hardware-spec-" + i)
                );
            }
            body.add(specs);
        }

        List<UiNode<?>> footerButtons = new ArrayList<>();
        for (ActionOption opt : state.actions()) {
            AbstractButtonNode<?> btn = opt.primary()
                ? Ui.editorialButton(opt.label())
                    .id("hardware-action-" + opt.id())
                    .variant(Variant.PRIMARY_SOLID)
                    .grow(1f)
                    .minWidth(0f)
                    .height(38f)
                    .fontSize(13.5f)
                    .onClick(opt.onClick())
                : Ui.button(opt.label())
                    .id("hardware-action-" + opt.id())
                    .grow(1f)
                    .minWidth(0f)
                    .height(38f)
                    .fontSize(13.5f)
                    .horizontalPadding(14f)
                    .onClick(opt.onClick());
            footerButtons.add(btn);
        }

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("hardware-warning-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body
            );
        if (!footerButtons.isEmpty()) {
            panel.add(DialogChrome.hairline());
            panel.add(DialogChrome.dialogFooter("hardware-warning-footer", footerButtons));
        }

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("hardware-warning-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("hardware-warning-panel"), snap);
    }
}

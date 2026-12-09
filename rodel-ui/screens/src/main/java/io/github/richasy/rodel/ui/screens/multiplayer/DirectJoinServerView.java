package io.github.richasy.rodel.ui.screens.multiplayer;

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
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.List;
import java.util.Locale;

/**
 * Centered frosted architectural modal workbench for standalone {@code DirectJoinServerScreen}.
 */
public final class DirectJoinServerView {
    private DirectJoinServerView() {}

    public static Box compose(DirectJoinServerState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 520f;

        Box root = Ui.box()
            .id("direct-join-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("direct-join-backdrop");

        Box scrimStage = Ui.column()
            .id("direct-join-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.PLUG, false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("direct-join-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("direct-join-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("direct-join-header")
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        TextInput addressInput = Ui.textInput(state.address().get())
            .id("direct-join-input")
            .placeholder(state.addressPlaceholder())
            .frosted(true)
            .maxLength(128)
            .widthPercent(1f)
            .height(38f)
            .onChange(state::updateAddress)
            .onSubmit(text -> state.submit());

        Label validationLabel = Ui.label(state.invalidAddressMessage())
            .id("direct-join-validation")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(t -> t.semantics().critical())
            .widthPercent(1f);

        Box fieldBlock = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f)
            .children(
                Ui.label(state.addressLabel())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12.5f)
                    .widthPercent(1f),
                addressInput,
                validationLabel
            );

        Box body = Ui.column()
            .id("direct-join-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 18f)
            .gap(14f);
        if (!state.subtitle().isBlank()) {
            body.add(
                new ConfirmDialogView.WrappedCopyNode(state.subtitle(), 13f, UiTheme::muted)
                    .id("direct-join-subtitle")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }
        body.add(fieldBlock);

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("direct-join-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::cancel);

        EditorialButton joinBtn = Ui.editorialButton(state.joinLabel())
            .id("direct-join-confirm")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.PLUG)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .enabled(state.validAddress().get())
            .onClick(state::submit);

        Runnable sync = () -> {
            boolean valid = state.validAddress().get();
            boolean showError = !state.address().get().isBlank() && !valid;
            validationLabel.visible(showError);
            joinBtn.enabled(valid);
        };
        state.setViewSyncCallback(sync);
        sync.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("direct-join-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body,
                DialogChrome.hairline(),
                DialogChrome.dialogFooter("direct-join-footer", List.of(joinBtn, cancelBtn))
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, DirectJoinServerState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::escape);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("direct-join-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("direct-join-panel"), snap);
    }
}

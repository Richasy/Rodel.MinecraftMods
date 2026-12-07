package io.github.richasy.rodel.ui.screens.realms;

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
 * Centered frosted architectural modal card for Realms form dialogs.
 */
public final class RealmsFormDialogView {
    private RealmsFormDialogView() {}

    public static Box compose(RealmsFormDialogState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 520f;

        Box root = Ui.box().id("realms-form-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-form-backdrop");

        Box scrimStage = Ui.column()
            .id("realms-form-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        Box titleStack = Ui.column().grow(1f).minWidth(0f).gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("realms-form-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(new ConfirmDialogView.FramedIconNode(state.icon(), false), titleStack);

        Box body = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 18f)
            .gap(14f);
        if (!state.subtitle().isBlank()) {
            body.add(
                new ConfirmDialogView.WrappedCopyNode(state.subtitle(), 13f, UiTheme::muted)
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        for (RealmsModels.FormField field : state.fields()) {
            TextInput input = Ui.textInput(state.value(field.key()))
                .id("realms-form-field-" + field.key())
                .placeholder(field.placeholder())
                .frosted(true)
                .maxLength(field.maxLength())
                .widthPercent(1f)
                .height(38f)
                .onChange(text -> state.updateField(field.key(), text))
                .onSubmit(text -> state.submit());
            body.add(
                Ui.column().widthPercent(1f).shrink(0f).gap(6f).children(
                    Ui.label(field.label()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).widthPercent(1f),
                    input
                )
            );
        }

        Label errorLabel = Ui.label(state.errorMessage().get())
            .id("realms-form-error")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f)
            .color(t -> t.semantics().critical())
            .widthPercent(1f);
        body.add(errorLabel);

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("realms-form-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::cancel);

        EditorialButton submitBtn = Ui.editorialButton(state.submitLabel())
            .id("realms-form-submit")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .enabled(state.isSubmitReady())
            .onClick(state::submit);

        Runnable sync = () -> {
            String err = state.errorMessage().get();
            errorLabel.text(err);
            errorLabel.visible(!err.isBlank());
            submitBtn.enabled(state.isSubmitReady());
        };
        state.setViewSyncCallback(sync);
        sync.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("realms-form-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body,
                DialogChrome.hairline(),
                DialogChrome.dialogFooter("realms-form-footer", List.of(submitBtn, cancelBtn))
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, RealmsFormDialogState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::cancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-form-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("realms-form-panel"), snap);
    }
}

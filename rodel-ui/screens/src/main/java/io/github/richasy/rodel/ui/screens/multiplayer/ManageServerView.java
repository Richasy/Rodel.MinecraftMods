package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Centered frosted architectural form card for standalone {@code ManageServerScreen}.
 */
public final class ManageServerView {
    private ManageServerView() {}

    public static Box compose(ManageServerState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 540f;

        Box root = Ui.box()
            .id("manage-server-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("manage-server-backdrop");

        Box scrimStage = Ui.column()
            .id("manage-server-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.SERVER, false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("manage-server-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("manage-server-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("manage-server-header")
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        TextInput nameInput = Ui.textInput(state.serverName().get())
            .id("manage-server-name")
            .placeholder(state.namePlaceholder())
            .frosted(true)
            .maxLength(128)
            .widthPercent(1f)
            .height(38f)
            .onChange(state::updateName)
            .onSubmit(text -> state.submit());

        TextInput ipInput = Ui.textInput(state.serverAddress().get())
            .id("manage-server-ip")
            .placeholder(state.addressPlaceholder())
            .frosted(true)
            .maxLength(128)
            .widthPercent(1f)
            .height(38f)
            .onChange(state::updateAddress)
            .onSubmit(text -> state.submit());

        Label validationLabel = Ui.label(state.invalidAddressMessage())
            .id("manage-server-validation")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(t -> t.semantics().critical())
            .widthPercent(1f);

        List<ComboBox.Item<String>> policyItems = List.of(
            ComboBox.Item.of(ServerEntryModel.PACK_POLICY_PROMPT, state.packPromptLabel()),
            ComboBox.Item.of(ServerEntryModel.PACK_POLICY_ENABLED, state.packEnabledLabel()),
            ComboBox.Item.of(ServerEntryModel.PACK_POLICY_DISABLED, state.packDisabledLabel())
        );
        ComboBox<String> packCombo = Ui.comboBox(policyItems, state.packPolicy().get())
            .id("manage-server-pack-policy")
            .frosted(true)
            .widthPercent(1f)
            .height(38f)
            .onChange(state::updatePackPolicy);

        Box body = Ui.column()
            .id("manage-server-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 18f)
            .gap(14f);
        if (!state.subtitle().isBlank()) {
            body.add(
                new ConfirmDialogView.WrappedCopyNode(state.subtitle(), 13f, UiTheme::muted)
                    .id("manage-server-subtitle")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }
        body.add(labeledField(state.nameLabel(), nameInput, null));
        body.add(labeledField(state.addressLabel(), ipInput, validationLabel));
        body.add(labeledField(state.packPolicyLabel(), packCombo, null));

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("manage-server-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::cancel);

        EditorialButton doneBtn = Ui.editorialButton(state.doneLabel())
            .id("manage-server-done")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .enabled(state.validAddress().get())
            .onClick(state::submit);

        Runnable sync = () -> {
            boolean valid = state.validAddress().get();
            boolean showError = !state.serverAddress().get().isBlank() && !valid;
            validationLabel.visible(showError);
            doneBtn.enabled(valid);
        };
        state.setViewSyncCallback(sync);
        sync.run();

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("manage-server-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body,
                DialogChrome.hairline(),
                DialogChrome.dialogFooter("manage-server-footer", List.of(doneBtn, cancelBtn))
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    private static Box labeledField(
        String labelText,
        UiNode<?> input,
        @Nullable Label footer
    ) {
        Box col = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f)
            .children(
                Ui.label(labelText)
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12.5f)
                    .widthPercent(1f),
                input
            );
        if (footer != null) {
            col.add(footer);
        }
        return col;
    }

    public static void registerShortcuts(UiRoot root, ManageServerState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::escape);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("manage-server-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("manage-server-panel"), snap);
    }
}

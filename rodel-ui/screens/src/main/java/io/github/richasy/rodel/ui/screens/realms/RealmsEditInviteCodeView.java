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
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Centered frosted architectural dialog for {@code RealmsEditInviteCodeScreen}.
 */
public final class RealmsEditInviteCodeView {
    private RealmsEditInviteCodeView() {}

    public static Box compose(RealmsEditInviteCodeState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 520f;

        Box root = Ui.box().id("realms-edit-code-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-edit-code-backdrop");

        Box scrimStage = Ui.column()
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        Box header = Ui.row()
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                new ConfirmDialogView.FramedIconNode(IconId.LINK, false),
                Ui.column().grow(1f).minWidth(0f).gap(2f).children(
                    Ui.label(state.eyebrow().toUpperCase(Locale.ROOT)).fontRole(FontRole.UI_SEMIBOLD).fontSize(10.5f).color(UiTheme::muted),
                    Ui.label(state.title()).id("realms-edit-code-title").fontRole(FontRole.UI_BOLD).fontSize(17.5f)
                )
            );

        ToggleSwitch activeToggle = Ui.toggle(state.active().get())
            .id("realms-edit-code-active")
            .onChange(state::updateActive);

        List<ComboBox.Item<Integer>> expItems = new ArrayList<>();
        for (int i = 0; i < state.expirationOptions().size(); i++) {
            expItems.add(ComboBox.Item.of(i, state.expirationOptions().get(i)));
        }
        ComboBox<Integer> expCombo = Ui.comboBox(expItems, state.expirationIndex().get())
            .id("realms-edit-code-expiration")
            .frosted(true)
            .width(210f)
            .height(34f)
            .onChange(state::updateExpirationIndex);

        Box body = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 18f)
            .gap(12f);
        if (state.existingCode() != null && !state.existingCode().isBlank()) {
            body.add(Ui.badge(state.existingCode(), Badge.Tone.ACCENT).id("realms-edit-code-value"));
        }
        body.add(
            new DialogChrome.FlatInsetCard(false).widthPercent(1f).column().children(
                Ui.settingRow(state.activeLabel()).icon(IconId.UNLOCK).control(activeToggle),
                DialogChrome.hairline(),
                Ui.settingRow(state.expirationLabel()).icon(IconId.CLOCK).control(expCombo)
            )
        );

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("realms-edit-code-cancel")
            .grow(1f).minWidth(0f).height(38f)
            .onClick(state::cancel);
        EditorialButton saveBtn = Ui.editorialButton(state.saveLabel())
            .id("realms-edit-code-save")
            .variant(Variant.PRIMARY_SOLID).icon(IconId.CHECK)
            .grow(1f).minWidth(0f).height(38f)
            .onClick(state::save);

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("realms-edit-code-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body,
                DialogChrome.hairline(),
                DialogChrome.dialogFooter("realms-edit-code-footer", List.of(saveBtn, cancelBtn))
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, RealmsEditInviteCodeState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::cancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-edit-code-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("realms-edit-code-panel"), snap);
    }
}

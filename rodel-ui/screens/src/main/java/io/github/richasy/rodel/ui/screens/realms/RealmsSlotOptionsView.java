package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Centered frosted architectural settings sheet for {@code RealmsSlotOptionsScreen}.
 */
public final class RealmsSlotOptionsView {
    private static final float CONTENT_MAX_WIDTH = 720f;

    private RealmsSlotOptionsView() {}

    public static Box compose(RealmsSlotOptionsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-slot-options-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-slot-options-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-slot-options-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-slot-options-back", state.backTooltip(), state::cancel)
            .build();

        TextInput nameInput = Ui.textInput(state.worldName().get())
            .id("realms-slot-name")
            .placeholder(state.worldNamePlaceholder())
            .frosted(true)
            .maxLength(32)
            .widthPercent(1f)
            .height(38f)
            .onChange(state::updateWorldName);

        List<ComboBox.Item<Integer>> modeItems = new ArrayList<>();
        for (int i = 0; i < state.gameModeOptions().size(); i++) {
            modeItems.add(ComboBox.Item.of(i, state.gameModeOptions().get(i)));
        }
        ComboBox<Integer> modeCombo = Ui.comboBox(modeItems, state.gameModeIndex().get())
            .id("realms-slot-gamemode")
            .frosted(true)
            .width(200f)
            .height(34f)
            .enabled(!state.hardcore())
            .onChange(state::updateGameMode);

        List<ComboBox.Item<Integer>> diffItems = new ArrayList<>();
        for (int i = 0; i < state.difficultyOptions().size(); i++) {
            diffItems.add(ComboBox.Item.of(i, state.difficultyOptions().get(i)));
        }
        ComboBox<Integer> diffCombo = Ui.comboBox(diffItems, state.difficultyIndex().get())
            .id("realms-slot-difficulty")
            .frosted(true)
            .width(200f)
            .height(34f)
            .enabled(!state.hardcore())
            .onChange(state::updateDifficulty);

        ToggleSwitch forceToggle = Ui.toggle(state.forceGameMode().get())
            .id("realms-slot-force")
            .enabled(!state.hardcore())
            .onChange(state::updateForceGameMode);

        Slider spawnSlider = Ui.slider(state.spawnProtection().get(), 0, 16)
            .id("realms-slot-spawn-protection")
            .step(1)
            .snapToStep(true)
            .width(220f)
            .valueFormatter(v -> {
                int n = Math.toIntExact(Math.round(v));
                return n <= 0
                    ? state.spawnProtectionOffLabel()
                    : String.format(Locale.ROOT, state.spawnProtectionBlocksPattern(), n);
            })
            .onChange(v -> state.updateSpawnProtection(Math.toIntExact(Math.round(v))));

        Box formBody = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 18f)
            .gap(14f)
            .children(
                Ui.column().widthPercent(1f).shrink(0f).gap(6f).children(
                    Ui.label(state.worldNameLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f),
                    nameInput
                ),
                new DialogChrome.FlatInsetCard(false)
                    .widthPercent(1f)
                    .column()
                    .children(
                        Ui.settingRow(state.gameModeLabel()).icon(IconId.GAMEPAD).control(modeCombo),
                        DialogChrome.hairline(),
                        Ui.settingRow(state.difficultyLabel()).icon(IconId.SHIELD).control(diffCombo),
                        DialogChrome.hairline(),
                        Ui.settingRow(state.forceGameModeLabel()).icon(IconId.LOCK).control(forceToggle),
                        DialogChrome.hairline(),
                        Ui.settingRow(state.spawnProtectionLabel()).icon(IconId.TARGET).control(spawnSlider)
                    )
            );

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("realms-slot-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .onClick(state::cancel);

        EditorialButton saveBtn = Ui.editorialButton(state.saveLabel())
            .id("realms-slot-save")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.SAVE)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .onClick(state::save);

        ScrollArea scroll = Ui.scrollArea()
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(formBody);

        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-slot-options-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(
                scroll,
                DialogChrome.hairline(),
                DialogChrome.dialogFooter("realms-slot-footer", List.of(saveBtn, cancelBtn))
            );

        Box shell = Ui.column()
            .fillSize()
            .children(
                header,
                Ui.column()
                    .grow(1f)
                    .widthPercent(1f)
                    .minHeight(0f)
                    .padding(sideInset, 4f, sideInset, bottomInset)
                    .alignItems(FlexAlign.CENTER)
                    .justifyContent(Justify.CENTER)
                    .children(pane)
            );

        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsSlotOptionsState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::cancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-slot-options-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-slot-options-header"), null, root.findById("realms-slot-options-pane"), snap);
    }
}

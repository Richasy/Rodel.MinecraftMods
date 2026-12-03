package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Single-page flattened 2-column Create World Desktop Workbench eliminating Minecraft's
 * fragmented 3-tab wizard in favor of immediate clarity, live summary feedback, and native
 * Game Rules / Data Packs / Experiments / Preset Customizer entry points.
 */
public final class CreateWorldView {
    private CreateWorldView() {}

    public static Box compose(CreateWorldState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 980f;
        boolean stacked = logicalWidth < 860f;
        CreateWorldStrings strings = state.strings();

        Box root = Ui.column()
            .id("create-world-root")
            .fillSize()
            .background(UiTheme::surfaceBottomSheen);

        boolean[] syncing = {false};

        // --- 1. Header Bar (56px) ---
        Badge folderBadge = Ui.badge(strings.formatFolderBadge(state.targetFolder().get()), Badge.Tone.NEUTRAL)
            .id("create-world-folder-badge")
            .icon(IconId.FOLDER);

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        BevelButton themeButton = Ui.iconButton(
            initialDark ? IconId.THEME_LIGHT : IconId.THEME_DARK,
            initialThemeTip
        )
            .id("create-world-theme-toggle")
            .subtle()
            .size(34f, 34f)
            .onClick(state::invokeToggleTheme);

        Box headerBar = Ui.row()
            .id("create-world-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(16f, 0f, 16f, 0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .background(UiTheme::surfaceTopSheen)
            .children(
                Ui.subtleButton(strings.backLabel())
                    .id("create-world-back")
                    .leadingIcon(IconId.ARROW_LEFT)
                    .height(34f)
                    .horizontalPadding(12f)
                    .onClick(state::invokeBack),
                Ui.label(strings.title())
                    .id("create-world-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(16.5f),
                folderBadge,
                Ui.spacer(),
                themeButton
            );

        // --- 2. Left Column: Core Identity & Mode Card ---
        TextInput worldNameInput = Ui.textInput(state.worldName().get())
            .id("create-world-name-input")
            .placeholder(strings.worldNamePlaceholder())
            .width(compact ? 210f : 260f)
            .validator(text -> text.trim().isEmpty() ? strings.worldNameErrorEmpty() : null)
            .onChange(text -> {
                if (!syncing[0]) {
                    state.updateWorldNameFromUser(text);
                }
            })
            .onSubmit(text -> state.invokeCreateWorld());

        SettingRow worldNameRow = Ui.settingRow(strings.worldNameLabel())
            .id("create-world-name-row")
            .icon(IconId.WORLD)
            .control(worldNameInput);

        SegmentedControl<String> gameModeControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(CreateWorldState.MODE_SURVIVAL, strings.gameModeSurvival()),
                SegmentedControl.Item.of(CreateWorldState.MODE_HARDCORE, strings.gameModeHardcore()),
                SegmentedControl.Item.of(CreateWorldState.MODE_CREATIVE, strings.gameModeCreative())
            ),
            state.gameMode().get()
        )
            .id("create-world-gamemode-control")
            .onChange(mode -> {
                if (!syncing[0]) {
                    state.updateGameModeFromUser(mode);
                }
            });

        SettingRow gameModeRow = Ui.settingRow(
            strings.gameModeLabel(),
            strings.gameModeDescription(state.effectiveGameMode())
        )
            .id("create-world-gamemode-row")
            .icon(IconId.GAMEPAD)
            .control(gameModeControl);

        SegmentedControl<String> difficultyControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(CreateWorldState.DIFFICULTY_PEACEFUL, strings.difficultyPeaceful()),
                SegmentedControl.Item.of(CreateWorldState.DIFFICULTY_EASY, strings.difficultyEasy()),
                SegmentedControl.Item.of(CreateWorldState.DIFFICULTY_NORMAL, strings.difficultyNormal()),
                SegmentedControl.Item.of(CreateWorldState.DIFFICULTY_HARD, strings.difficultyHard())
            ),
            state.effectiveDifficulty()
        )
            .id("create-world-difficulty-control")
            .onChange(diff -> {
                if (!syncing[0]) {
                    state.updateDifficultyFromUser(diff);
                }
            });

        SettingRow difficultyRow = Ui.settingRow(strings.difficultyLabel(), strings.difficultyDesc())
            .id("create-world-difficulty-row")
            .icon(IconId.SHIELD)
            .control(difficultyControl);

        ToggleSwitch allowCommandsToggle = Ui.toggle(state.effectiveAllowCommands())
            .id("create-world-commands-toggle")
            .stateLabels(strings.toggleOn(), strings.toggleOff())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.updateAllowCommandsFromUser(val);
                }
            });

        SettingRow allowCommandsRow = Ui.settingRow(strings.allowCommandsLabel(), strings.allowCommandsDesc())
            .id("create-world-commands-row")
            .icon(IconId.FLASH)
            .control(allowCommandsToggle);

        SettingGroupCard coreCard = Ui.settingGroup(strings.coreCardTitle())
            .id("create-world-core-card")
            .subtitle(strings.coreCardSubtitle())
            .row(worldNameRow, gameModeRow, difficultyRow, allowCommandsRow);

        // --- 3. Left Column: World Generation Card ---
        TextInput seedInput = Ui.textInput(state.seed().get())
            .id("create-world-seed-input")
            .placeholder(strings.seedPlaceholder())
            .clearable(true)
            .width(compact ? 210f : 260f)
            .onChange(text -> {
                if (!syncing[0]) {
                    state.updateSeedFromUser(text);
                }
            });

        SettingRow seedRow = Ui.settingRow(strings.seedLabel())
            .id("create-world-seed-row")
            .icon(IconId.SPARKLE)
            .control(seedInput);

        List<CreateWorldState.WorldTypeOption> cachedTypes = new ArrayList<>(state.worldTypes().get());
        ComboBox<String> worldTypeCombo = Ui.comboBox(buildWorldTypeItems(cachedTypes), state.worldTypeId().get())
            .id("create-world-type-combo")
            .searchPlaceholder(strings.comboFilterPlaceholder())
            .width(compact ? 170f : 210f)
            .onChange(id -> {
                if (!syncing[0]) {
                    state.updateWorldTypeFromUser(id);
                }
            });

        BevelButton customizeButton = Ui.button(strings.customizePresetLabel())
            .id("create-world-customize-btn")
            .leadingIcon(IconId.WRENCH)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeCustomizePreset);

        Box worldTypeControlCluster = Ui.row()
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(worldTypeCombo, customizeButton);

        SettingRow worldTypeRow = Ui.settingRow(strings.worldTypeLabel(), strings.worldTypeDesc())
            .id("create-world-type-row")
            .icon(IconId.GLOBE)
            .control(worldTypeControlCluster);

        ToggleSwitch structuresToggle = Ui.toggle(state.effectiveGenerateStructures())
            .id("create-world-structures-toggle")
            .stateLabels(strings.toggleOn(), strings.toggleOff())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.updateGenerateStructuresFromUser(val);
                }
            });

        SettingRow structuresRow = Ui.settingRow(strings.generateStructuresLabel(), strings.generateStructuresDesc())
            .id("create-world-structures-row")
            .icon(IconId.HOME)
            .control(structuresToggle);

        ToggleSwitch bonusChestToggle = Ui.toggle(state.effectiveBonusChest())
            .id("create-world-bonus-chest-toggle")
            .stateLabels(strings.toggleOn(), strings.toggleOff())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.updateBonusChestFromUser(val);
                }
            });

        SettingRow bonusChestRow = Ui.settingRow(strings.bonusChestLabel(), strings.bonusChestDesc())
            .id("create-world-bonus-chest-row")
            .icon(IconId.STAR)
            .control(bonusChestToggle);

        SettingGroupCard genCard = Ui.settingGroup(strings.worldGenCardTitle())
            .id("create-world-gen-card")
            .subtitle(strings.worldGenCardSubtitle())
            .row(seedRow, worldTypeRow, structuresRow, bonusChestRow);

        // --- 4. Right Column: Live World Summary + Advanced Configuration + Create CTA ---
        Label sumNameVal = summaryValueLabel("create-world-summary-name");
        Label sumFolderVal = summaryValueLabel("create-world-summary-folder");
        Label sumModeVal = summaryValueLabel("create-world-summary-mode");
        Label sumDifficultyVal = summaryValueLabel("create-world-summary-difficulty");
        Label sumCommandsVal = summaryValueLabel("create-world-summary-commands");
        Label sumTerrainVal = summaryValueLabel("create-world-summary-terrain");
        Label sumSeedVal = summaryValueLabel("create-world-summary-seed");
        Label sumPacksVal = summaryValueLabel("create-world-summary-packs");

        SettingGroupCard summaryCard = Ui.settingGroup(strings.summaryCardTitle())
            .id("create-world-summary-card")
            .subtitle(strings.summaryCardSubtitle())
            .row(
                createSummaryRow(strings.summaryNameKey(), sumNameVal),
                createSummaryRow(strings.summaryFolderKey(), sumFolderVal),
                createSummaryRow(strings.summaryModeKey(), sumModeVal),
                createSummaryRow(strings.summaryDifficultyKey(), sumDifficultyVal),
                createSummaryRow(strings.summaryCommandsKey(), sumCommandsVal),
                createSummaryRow(strings.summaryTerrainKey(), sumTerrainVal),
                createSummaryRow(strings.summarySeedKey(), sumSeedVal),
                createSummaryRow(strings.summaryDataPacksKey(), sumPacksVal)
            );

        BevelButton gameRulesBtn = Ui.button(strings.configureButtonLabel())
            .id("create-world-gamerules-btn")
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeOpenGameRules);

        SettingRow gameRulesRow = Ui.settingRow(strings.gameRulesLabel(), strings.gameRulesDesc())
            .id("create-world-gamerules-row")
            .icon(IconId.SLIDERS)
            .control(gameRulesBtn);

        Badge dataPackBadge = Ui.badge(strings.formatDataPackCount(state.dataPackCount().get()), Badge.Tone.INFO)
            .id("create-world-datapacks-badge");

        BevelButton dataPacksBtn = Ui.button(strings.configureButtonLabel())
            .id("create-world-datapacks-btn")
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeOpenDataPacks);

        SettingRow dataPacksRow = Ui.settingRow(strings.dataPacksLabel(), strings.dataPacksDesc())
            .id("create-world-datapacks-row")
            .icon(IconId.PACK)
            .badge(dataPackBadge)
            .control(dataPacksBtn);

        BevelButton experimentsBtn = Ui.button(strings.configureButtonLabel())
            .id("create-world-experiments-btn")
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeOpenExperiments);

        SettingRow experimentsRow = Ui.settingRow(strings.experimentsLabel(), strings.experimentsDesc())
            .id("create-world-experiments-row")
            .icon(IconId.SPARKLE)
            .control(experimentsBtn);

        SettingGroupCard advancedCard = Ui.settingGroup(strings.advancedCardTitle())
            .id("create-world-advanced-card")
            .row(gameRulesRow, dataPacksRow, experimentsRow);

        BevelButton createSubmitBtn = Ui.accentButton(strings.createWorldCta())
            .id("create-world-submit")
            .leadingIcon(IconId.SPARKLE)
            .widthPercent(1f)
            .height(44f)
            .fontSize(15f)
            .onClick(state::invokeCreateWorld);

        // --- 5. Live State Synchronization ---
        Runnable syncAll = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                boolean hardcore = state.hardcoreLocked().get();
                boolean debug = state.debugMode().get();
                String effectiveMode = state.effectiveGameMode();
                String effectiveDiff = state.effectiveDifficulty();
                boolean effectiveCmd = state.effectiveAllowCommands();
                boolean effectiveStruct = state.effectiveGenerateStructures();
                boolean effectiveChest = state.effectiveBonusChest();

                folderBadge.text(strings.formatFolderBadge(state.targetFolder().get()));

                boolean dark = state.themeMode().get() == ThemeMode.DARK;
                String tip = dark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
                themeButton.leadingIcon(dark ? IconId.THEME_LIGHT : IconId.THEME_DARK).label(tip).tooltip(tip);

                if (!worldNameInput.text().equals(state.worldName().get())) {
                    worldNameInput.text(state.worldName().get());
                }
                if (!seedInput.text().equals(state.seed().get())) {
                    seedInput.text(state.seed().get());
                }

                gameModeControl.select(state.gameMode().get());
                gameModeControl.enabled(!debug);
                gameModeRow.description(strings.gameModeDescription(effectiveMode));

                difficultyControl.select(effectiveDiff);
                difficultyControl.enabled(!hardcore && !debug);
                difficultyRow.description(hardcore ? strings.difficultyLockedHardcoreDesc() : strings.difficultyDesc());

                allowCommandsToggle.checked(effectiveCmd);
                allowCommandsToggle.enabled(!hardcore && !debug);
                allowCommandsRow.description(
                    hardcore ? strings.allowCommandsLockedHardcoreDesc() : strings.allowCommandsDesc()
                );

                List<CreateWorldState.WorldTypeOption> currentTypes = state.worldTypes().get();
                if (!currentTypes.equals(cachedTypes)) {
                    cachedTypes.clear();
                    cachedTypes.addAll(currentTypes);
                    worldTypeCombo.items(buildWorldTypeItems(cachedTypes));
                }
                worldTypeCombo.select(state.worldTypeId().get());
                customizeButton.visible(state.hasPresetCustomizer().get());

                structuresToggle.checked(effectiveStruct);
                structuresToggle.enabled(!debug);

                bonusChestToggle.checked(effectiveChest);
                bonusChestToggle.enabled(!hardcore && !debug);

                experimentsRow.visible(state.experimentsAvailable().get());
                dataPackBadge.text(strings.formatDataPackCount(state.dataPackCount().get()));

                // Live World Summary values
                String displayName = state.worldName().get().trim();
                sumNameVal.text(displayName.isEmpty() ? strings.worldNamePlaceholder() : displayName);
                sumFolderVal.text(strings.formatFolderBadge(state.targetFolder().get()));
                sumModeVal.text(strings.gameModeDisplayName(effectiveMode));
                sumDifficultyVal.text(strings.difficultyDisplayName(effectiveDiff));
                sumCommandsVal.text(effectiveCmd ? strings.toggleOn() : strings.toggleOff());
                sumTerrainVal.text(state.selectedWorldTypeLabel());
                String trimmedSeed = state.seed().get().trim();
                sumSeedVal.text(trimmedSeed.isEmpty() ? strings.seedRandomLabel() : trimmedSeed);
                sumPacksVal.text(strings.formatDataPackCount(state.dataPackCount().get()));

                createSubmitBtn.enabled(state.canCreateWorld());
            } finally {
                syncing[0] = false;
            }
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        // --- 6. Assemble 2-Column (or Compact Stacked) Body ---
        Box body;
        if (stacked) {
            Box stackedCards = Ui.column()
                .id("create-world-stacked-cards")
                .widthPercent(1f)
                .shrink(0f)
                .padding(16f, 16f, 16f, 20f)
                .gap(16f)
                .children(coreCard, genCard, summaryCard, advancedCard, createSubmitBtn);

            ScrollArea fullScroll = Ui.scrollArea()
                .id("create-world-left-scroll")
                .widthPercent(1f)
                .grow(1f)
                .minHeight(0f)
                .children(stackedCards);

            body = Ui.column()
                .id("create-world-body")
                .widthPercent(1f)
                .grow(1f)
                .minHeight(0f)
                .children(fullScroll);
        } else {
            Box leftCards = Ui.column()
                .id("create-world-left-cards")
                .widthPercent(1f)
                .shrink(0f)
                .padding(20f, 18f, 20f, 22f)
                .gap(16f)
                .children(coreCard, genCard);

            ScrollArea leftScroll = Ui.scrollArea()
                .id("create-world-left-scroll")
                .grow(62f)
                .minWidth(0f)
                .heightPercent(1f)
                .children(leftCards);

            Box rightCards = Ui.column()
                .id("create-world-right-cards")
                .widthPercent(1f)
                .shrink(0f)
                .padding(18f, 18f, 18f, 16f)
                .gap(16f)
                .children(summaryCard, advancedCard);

            ScrollArea rightScroll = Ui.scrollArea()
                .id("create-world-right-scroll")
                .widthPercent(1f)
                .grow(1f)
                .minHeight(0f)
                .children(rightCards);

            Box ctaFooter = Ui.column()
                .id("create-world-cta-footer")
                .widthPercent(1f)
                .shrink(0f)
                .padding(18f, 14f, 18f, 16f)
                .children(createSubmitBtn);

            Box rightColumn = Ui.column()
                .id("create-world-right-column")
                .grow(38f)
                .minWidth(0f)
                .heightPercent(1f)
                .background(UiTheme::surfaceTopSheen)
                .children(
                    rightScroll,
                    Ui.box().widthPercent(1f).height(1f).shrink(0f).background(t -> t.semantics().divider()),
                    ctaFooter
                );

            body = Ui.row()
                .id("create-world-body")
                .widthPercent(1f)
                .grow(1f)
                .minHeight(0f)
                .children(
                    leftScroll,
                    Ui.box().width(1f).heightPercent(1f).shrink(0f).background(t -> t.semantics().divider()),
                    rightColumn
                );
        }

        return root.children(
            headerBar,
            Ui.box().widthPercent(1f).height(1f).shrink(0f).background(t -> t.semantics().divider()),
            body
        );
    }

    private static Label summaryValueLabel(String id) {
        return Ui.label("")
            .id(id)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f)
            .shrink(1f)
            .minWidth(0f);
    }

    private static Box createSummaryRow(String key, Label valueLabel) {
        return Ui.row()
            .widthPercent(1f)
            .minHeight(34f)
            .shrink(0f)
            .padding(14f, 5f, 14f, 5f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                Ui.label(key)
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12.5f)
                    .shrink(0f)
                    .muted(),
                valueLabel
            );
    }

    private static List<ComboBox.Item<String>> buildWorldTypeItems(List<CreateWorldState.WorldTypeOption> options) {
        List<ComboBox.Item<String>> items = new ArrayList<>(options.size());
        for (CreateWorldState.WorldTypeOption option : options) {
            items.add(ComboBox.Item.of(option.id(), option.label()));
        }
        return items;
    }
}

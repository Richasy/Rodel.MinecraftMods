package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.IconView;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Living Game UI "Adventure Forge" Create World workbench floating frosted Vulkan Acrylic cards
 * over the breathing 4K Alpine Fjord vista. Features tactile 3-column Game Mode choice cards with
 * specular glints, live World Crest &amp; Summary preview, native Game Rules / Data Packs /
 * Experiments / Preset Customizer entry points, and a sculpted signature hero CTA.
 */
public final class CreateWorldView {
    private CreateWorldView() {}

    /**
     * Plays the 3-layer staggered workbench entrance choreography on initial screen open.
     */
    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        ScreenMotion.playBackdropCurtain(root.findById("create-world-backdrop"), instant);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("create-world-header"),
            root.findById("create-world-left-scroll"),
            root.findById("create-world-right-column"),
            instant
        );
    }

    public static Box compose(CreateWorldState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 980f;
        boolean stacked = logicalWidth < 860f;
        float outerPadX = compact ? 16f : 28f;
        float outerPadBottom = compact ? 16f : 26f;
        float colGap = compact ? 14f : 20f;
        CreateWorldStrings strings = state.strings();

        LivingBackdropNode backdrop = LivingBackdropNode.cinematicStage()
            .id("create-world-backdrop");

        Box root = Ui.column()
            .id("create-world-root")
            .fillSize();

        boolean[] syncing = {false};

        // --- 1. Frameless Floating Editorial Header ---
        Badge folderBadge = Ui.badge(strings.formatFolderBadge(state.targetFolder().get()), Badge.Tone.NEUTRAL)
            .id("create-world-folder-badge")
            .icon(IconId.FOLDER);

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        EditorialButton themeButton = EditorialHeader.createThemeToggle(
            "create-world-theme-toggle",
            initialDark,
            initialThemeTip,
            state::invokeToggleTheme
        );

        Box headerBar = EditorialHeader.builder(strings.title())
            .id("create-world-header")
            .titleId("create-world-title")
            .eyebrow("NEW ADVENTURE")
            .compact(compact)
            .horizontalPadding(outerPadX)
            .badge(folderBadge)
            .backButton("create-world-back", strings.backLabel(), state::invokeBack)
            .rightAction(themeButton)
            .build();

        // --- 2. Left Forge Column: Core Identity & Visual Game Mode Showcase Card ---
        TextInput worldNameInput = Ui.textInput(state.worldName().get())
            .id("create-world-name-input")
            .placeholder(strings.worldNamePlaceholder())
            .width(compact ? 220f : 280f)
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

        GameModeSelector gameModeControl = new GameModeSelector(
            strings,
            state.gameMode().get(),
            compact
        )
            .id("create-world-gamemode-control")
            .onChange(mode -> {
                if (!syncing[0]) {
                    state.updateGameModeFromUser(mode);
                }
            });

        Label gameModeDescLabel = Ui.label(strings.gameModeDescription(state.effectiveGameMode()))
            .id("create-world-gamemode-desc")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .widthPercent(1f)
            .muted();

        Box gameModeSection = Ui.column()
            .id("create-world-gamemode-row")
            .widthPercent(1f)
            .shrink(0f)
            .padding(18f, 14f, 18f, 14f)
            .gap(10f)
            .children(
                Ui.row()
                    .widthPercent(1f)
                    .alignItems(FlexAlign.CENTER)
                    .gap(8f)
                    .children(
                        Ui.icon(IconId.GAMEPAD).iconSize(16f).shrink(0f).color(UiTheme::muted),
                        Ui.label(strings.gameModeLabel())
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(13.5f)
                            .shrink(0f)
                    ),
                gameModeControl,
                gameModeDescLabel
            );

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
            .row(worldNameRow, gameModeSection, difficultyRow, allowCommandsRow);

        // --- 3. Left Forge Column: World Generation Card ---
        TextInput seedInput = Ui.textInput(state.seed().get())
            .id("create-world-seed-input")
            .placeholder(strings.seedPlaceholder())
            .clearable(true)
            .width(compact ? 220f : 280f)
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

        // --- 4. Right Column: Floating World Crest & Summary + Advanced Config + Forged Hero CTA ---
        Label sumNameVal = Ui.label("")
            .id("create-world-summary-name")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 19f : 21f)
            .widthPercent(1f);

        Badge crestModeBadge = Ui.badge("", Badge.Tone.ACCENT)
            .id("create-world-crest-mode")
            .icon(IconId.GAMEPAD);
        Badge crestDiffBadge = Ui.badge("", Badge.Tone.NEUTRAL)
            .id("create-world-crest-difficulty")
            .icon(IconId.SHIELD);
        Badge crestTerrainBadge = Ui.badge("", Badge.Tone.NEUTRAL)
            .id("create-world-crest-terrain")
            .icon(IconId.GLOBE);

        Label sumFolderVal = summaryValueLabel("create-world-summary-folder");
        Label sumModeVal = summaryValueLabel("create-world-summary-mode");
        Label sumDifficultyVal = summaryValueLabel("create-world-summary-difficulty");
        Label sumCommandsVal = summaryValueLabel("create-world-summary-commands");
        Label sumTerrainVal = summaryValueLabel("create-world-summary-terrain");
        Label sumSeedVal = summaryValueLabel("create-world-summary-seed");
        Label sumPacksVal = summaryValueLabel("create-world-summary-packs");

        Box crestHeader = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 14f)
            .gap(8f)
            .children(
                Ui.label(strings.summaryCardTitle().toUpperCase(Locale.ROOT))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .widthPercent(1f)
                    .muted(),
                sumNameVal,
                Ui.row()
                    .widthPercent(1f)
                    .wrap()
                    .gap(6f)
                    .alignItems(FlexAlign.CENTER)
                    .children(crestModeBadge, crestDiffBadge, crestTerrainBadge)
            );

        Box summaryRows = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 6f, 20f, 12f)
            .children(
                createSummaryRow(strings.summaryFolderKey(), sumFolderVal, false),
                createSummaryRow(strings.summaryModeKey(), sumModeVal, true),
                createSummaryRow(strings.summaryDifficultyKey(), sumDifficultyVal, true),
                createSummaryRow(strings.summaryCommandsKey(), sumCommandsVal, true),
                createSummaryRow(strings.summaryTerrainKey(), sumTerrainVal, true),
                createSummaryRow(strings.summarySeedKey(), sumSeedVal, true),
                createSummaryRow(strings.summaryDataPacksKey(), sumPacksVal, true)
            );

        AcrylicCard summaryCard = new AcrylicCard()
            .id("create-world-summary-card")
            .children(
                crestHeader,
                createCardHairline(20f),
                summaryRows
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

        EditorialButton createSubmitBtn = Ui.editorialButton(strings.createWorldCta())
            .id("create-world-submit")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.SPARKLE)
            .iconSize(17f)
            .metaRight("ENTER")
            .widthPercent(1f)
            .height(52f)
            .fontSize(16.5f)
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
                EditorialHeader.syncThemeToggle(themeButton, dark, tip);

                if (!worldNameInput.text().equals(state.worldName().get())) {
                    worldNameInput.text(state.worldName().get());
                }
                if (!seedInput.text().equals(state.seed().get())) {
                    seedInput.text(state.seed().get());
                }

                gameModeControl.select(state.gameMode().get());
                gameModeControl.enabled(!debug);
                gameModeDescLabel.text(strings.gameModeDescription(effectiveMode));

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

                // Live World Crest & Summary values
                String displayName = state.worldName().get().trim();
                sumNameVal.text(displayName.isEmpty() ? strings.worldNamePlaceholder() : displayName);

                String modeDisplay = strings.gameModeDisplayName(effectiveMode);
                String diffDisplay = strings.difficultyDisplayName(effectiveDiff);
                String terrainDisplay = state.selectedWorldTypeLabel();

                crestModeBadge
                    .text(modeDisplay)
                    .tone(toneForGameMode(effectiveMode))
                    .icon(iconForGameMode(effectiveMode));
                crestDiffBadge
                    .text(diffDisplay)
                    .tone(CreateWorldState.DIFFICULTY_HARD.equals(effectiveDiff)
                        ? Badge.Tone.WARNING
                        : Badge.Tone.NEUTRAL);
                crestTerrainBadge.text(terrainDisplay);

                sumFolderVal.text(strings.formatFolderBadge(state.targetFolder().get()));
                sumModeVal.text(modeDisplay);
                sumDifficultyVal.text(diffDisplay);
                sumCommandsVal.text(effectiveCmd ? strings.toggleOn() : strings.toggleOff());
                sumTerrainVal.text(terrainDisplay);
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

        // --- 6. Assemble 2-Column Floating Glass Stage (or Compact Stacked) ---
        Box body;
        if (stacked) {
            Box stackedCards = Ui.column()
                .id("create-world-stacked-cards")
                .widthPercent(1f)
                .shrink(0f)
                .padding(outerPadX, 4f, outerPadX, outerPadBottom)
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
                .padding(0f, 0f, 4f, 4f)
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
                .padding(0f, 0f, 4f, 4f)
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
                .padding(0f, 12f, 4f, 0f)
                .children(createSubmitBtn);

            Box rightColumn = Ui.column()
                .id("create-world-right-column")
                .grow(38f)
                .minWidth(0f)
                .heightPercent(1f)
                .children(rightScroll, ctaFooter);

            body = Ui.row()
                .id("create-world-body")
                .widthPercent(1f)
                .grow(1f)
                .minHeight(0f)
                .padding(outerPadX, 4f, outerPadX, outerPadBottom)
                .gap(colGap)
                .children(leftScroll, rightColumn);
        }

        return root.children(
            backdrop,
            headerBar,
            body
        );
    }

    private static Badge.Tone toneForGameMode(String modeId) {
        return switch (modeId) {
            case CreateWorldState.MODE_HARDCORE -> Badge.Tone.CRITICAL;
            case CreateWorldState.MODE_CREATIVE -> Badge.Tone.INFO;
            case CreateWorldState.MODE_DEBUG -> Badge.Tone.WARNING;
            default -> Badge.Tone.ACCENT;
        };
    }

    private static IconId iconForGameMode(String modeId) {
        return switch (modeId) {
            case CreateWorldState.MODE_HARDCORE -> IconId.SHIELD;
            case CreateWorldState.MODE_CREATIVE -> IconId.SPARKLE;
            case CreateWorldState.MODE_DEBUG -> IconId.WRENCH;
            default -> IconId.GAMEPAD;
        };
    }

    private static Label summaryValueLabel(String id) {
        return Ui.label("")
            .id(id)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f)
            .shrink(1f)
            .minWidth(0f);
    }

    private static Box createSummaryRow(String key, Label valueLabel, boolean topHairline) {
        Box wrapper = Ui.column()
            .widthPercent(1f)
            .shrink(0f);
        if (topHairline) {
            wrapper.add(
                Ui.box()
                    .widthPercent(1f)
                    .height(1f)
                    .shrink(0f)
                    .background(t -> t.isHighContrast()
                        ? t.edge()
                        : ColorUtil.withAlpha(t.semantics().divider(), 0.65f))
            );
        }
        wrapper.add(
            Ui.row()
                .widthPercent(1f)
                .minHeight(33f)
                .shrink(0f)
                .padding(0f, 5f, 0f, 5f)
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
                )
        );
        return wrapper;
    }

    private static Box createCardHairline(float insetX) {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .padding(0f, insetX)
            .children(
                Ui.box()
                    .widthPercent(1f)
                    .height(1f)
                    .background(t -> t.isHighContrast()
                        ? t.edge()
                        : ColorUtil.withAlpha(t.semantics().divider(), 0.80f))
            );
    }

    private static List<ComboBox.Item<String>> buildWorldTypeItems(List<CreateWorldState.WorldTypeOption> options) {
        List<ComboBox.Item<String>> items = new ArrayList<>(options.size());
        for (CreateWorldState.WorldTypeOption option : options) {
            items.add(ComboBox.Item.of(option.id(), option.label()));
        }
        return items;
    }

    /**
     * Floating Vulkan Acrylic glass card for the live World Crest &amp; Summary showcase.
     */
    private static final class AcrylicCard extends UiNode<AcrylicCard> {
        private AcrylicCard() {
            column();
            widthPercent(1f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            float radius = theme.cornerRadius();
            if (theme.acrylicBlurRadius() > 0f) {
                canvas.shadow(r, radius, 14f, 0f, 0f, 5f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.78f : 0.72f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                int border = ColorUtil.withAlpha(theme.edge(), 0.75f);
                canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), 0.88f);
                int border = ColorUtil.withAlpha(theme.edge(), 0.72f);
                canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.70f : 0.32f);
                canvas.surface(
                    new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
                    0f,
                    topSpecular,
                    topSpecular,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        }
    }

    /**
     * 3-column tactile Game Mode Choice Card strip supporting direct card clicks and full
     * keyboard arrow/Home/End navigation across Survival, Hardcore, and Creative modes.
     */
    static final class GameModeSelector extends UiNode<GameModeSelector> {
        private static final List<String> MODE_ORDER = List.of(
            CreateWorldState.MODE_SURVIVAL,
            CreateWorldState.MODE_HARDCORE,
            CreateWorldState.MODE_CREATIVE
        );

        private final List<GameModeCard> cards;
        private String selectedMode;
        private boolean enabled = true;
        private @Nullable Consumer<String> onChange;

        private GameModeSelector(CreateWorldStrings strings, String initialMode, boolean compact) {
            this.selectedMode = initialMode != null ? initialMode : CreateWorldState.MODE_SURVIVAL;
            row();
            widthPercent(1f);
            shrink(0f);
            gap(10f);

            GameModeCard survival = new GameModeCard(
                CreateWorldState.MODE_SURVIVAL,
                IconId.GAMEPAD,
                strings.gameModeSurvival(),
                strings.gameModeSurvivalDesc(),
                false,
                compact,
                () -> pickFromUser(CreateWorldState.MODE_SURVIVAL)
            ).id("create-world-mode-survival");

            GameModeCard hardcore = new GameModeCard(
                CreateWorldState.MODE_HARDCORE,
                IconId.SHIELD,
                strings.gameModeHardcore(),
                strings.gameModeHardcoreDesc(),
                true,
                compact,
                () -> pickFromUser(CreateWorldState.MODE_HARDCORE)
            ).id("create-world-mode-hardcore");

            GameModeCard creative = new GameModeCard(
                CreateWorldState.MODE_CREATIVE,
                IconId.SPARKLE,
                strings.gameModeCreative(),
                strings.gameModeCreativeDesc(),
                false,
                compact,
                () -> pickFromUser(CreateWorldState.MODE_CREATIVE)
            ).id("create-world-mode-creative");

            this.cards = List.of(survival, hardcore, creative);
            children(survival, hardcore, creative);
            syncCards();
        }

        String value() {
            return selectedMode;
        }

        GameModeSelector select(String modeId) {
            String next = modeId != null ? modeId : CreateWorldState.MODE_SURVIVAL;
            if (!Objects.equals(this.selectedMode, next)) {
                this.selectedMode = next;
                syncCards();
            }
            return this;
        }

        GameModeSelector enabled(boolean enabled) {
            this.enabled = enabled;
            syncCards();
            return this;
        }

        GameModeSelector onChange(@Nullable Consumer<String> onChange) {
            this.onChange = onChange;
            return this;
        }

        private void pickFromUser(String modeId) {
            if (!enabled) {
                return;
            }
            if (!Objects.equals(selectedMode, modeId)) {
                selectedMode = modeId;
                syncCards();
                if (onChange != null) {
                    onChange.accept(modeId);
                }
            }
        }

        private void syncCards() {
            for (GameModeCard card : cards) {
                card.updateState(Objects.equals(card.modeId, selectedMode), enabled);
            }
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return enabled;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (!enabled) {
                return false;
            }
            int currentIdx = MODE_ORDER.indexOf(selectedMode);
            if (currentIdx < 0) {
                currentIdx = 0;
            }
            int nextIdx = switch (keyCode) {
                case KeyCode.RIGHT, KeyCode.DOWN -> Math.min(MODE_ORDER.size() - 1, currentIdx + 1);
                case KeyCode.LEFT, KeyCode.UP -> Math.max(0, currentIdx - 1);
                case KeyCode.HOME -> 0;
                case KeyCode.END -> MODE_ORDER.size() - 1;
                default -> -1;
            };
            if (nextIdx < 0) {
                return false;
            }
            if (nextIdx != currentIdx) {
                pickFromUser(MODE_ORDER.get(nextIdx));
            }
            return true;
        }

        @Override
        protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(bounds(), ctx.theme().focus(), 1.5f, 3f);
            }
        }
    }

    /**
     * Individual selectable Game Mode Choice Card with bold 24px Fluent icon, mode title,
     * 1-line flavor copy, subtle hover lift/wash, accent glow border, and top-left specular glint.
     */
    private static final class GameModeCard extends UiNode<GameModeCard> {
        private final String modeId;
        private final boolean hardcore;
        private final Runnable onPicked;
        private final Box contentGroup;
        private final IconView checkMark;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private final SpringMotion selectAnim = new SpringMotion(0f, SpringSpec.SNAPPY);

        private boolean selected;
        private boolean enabled = true;

        private GameModeCard(
            String modeId,
            IconId icon,
            String title,
            String flavor,
            boolean hardcore,
            boolean compact,
            Runnable onPicked
        ) {
            this.modeId = modeId;
            this.hardcore = hardcore;
            this.onPicked = onPicked;

            column();
            grow(1f);
            minWidth(0f);
            height(compact ? 104f : 112f);
            padding(14f, 12f, 14f, 12f);

            IconView modeIcon = Ui.icon(icon)
                .iconSize(24f)
                .shrink(0f)
                .color(this::resolveIconColor);

            this.checkMark = Ui.icon(IconId.CHECK)
                .iconSize(14f)
                .shrink(0f)
                .color(t -> t.isHighContrast()
                    ? t.selectionInk()
                    : (hardcore ? t.semantics().critical() : t.primary()));
            this.checkMark.visible(false);

            Box iconRow = Ui.row()
                .widthPercent(1f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.SPACE_BETWEEN)
                .children(modeIcon, checkMark);

            Label titleLabel = Ui.label(title)
                .fontRole(FontRole.UI_BOLD)
                .fontSize(15f)
                .widthPercent(1f)
                .color(t -> {
                    if (t.isHighContrast()) {
                        return selected ? t.selectionInk() : t.ink();
                    }
                    return enabled ? t.ink() : ColorUtil.withAlpha(t.ink(), 0.45f);
                });

            Label flavorLabel = Ui.label(flavor)
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(11.5f)
                .widthPercent(1f)
                .color(t -> {
                    if (t.isHighContrast()) {
                        return selected ? t.selectionInk() : t.muted();
                    }
                    return enabled ? t.muted() : ColorUtil.withAlpha(t.muted(), 0.45f);
                });

            Box textStack = Ui.column()
                .widthPercent(1f)
                .minWidth(0f)
                .gap(3f)
                .children(titleLabel, flavorLabel);

            this.contentGroup = Ui.column()
                .fillSize()
                .minWidth(0f)
                .justifyContent(Justify.SPACE_BETWEEN)
                .gap(6f)
                .children(iconRow, textStack);

            add(contentGroup);
        }

        private void updateState(boolean selected, boolean enabled) {
            this.selected = selected;
            this.enabled = enabled;
            this.checkMark.visible(selected);
        }

        private int resolveIconColor(UiTheme theme) {
            if (theme.isHighContrast()) {
                return selected ? theme.selectionInk() : theme.ink();
            }
            if (!enabled) {
                return ColorUtil.withAlpha(theme.muted(), 0.45f);
            }
            if (selected) {
                return hardcore ? theme.semantics().critical() : theme.primary();
            }
            return ColorUtil.lerp(theme.muted(), theme.ink(), hoverAnim.value());
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return enabled ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
            selectAnim.setTarget(selected ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            selectAnim.advance(deltaSeconds, instant);
            contentGroup.visual().offsetY(instant ? 0f : -hoverAnim.value() * 1.5f);
            super.tick(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return enabled && button == 0;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (enabled && button == 0) {
                onPicked.run();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }

            if (theme.isHighContrast()) {
                int fill = selected
                    ? theme.selectionSurface()
                    : (enabled && isHovered() ? theme.surfaceHover() : theme.surface());
                int border = selected ? theme.focus() : theme.edge();
                canvas.surface(r, 0f, fill, fill, selected ? 2f : 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
                return;
            }

            boolean light = theme.isLight();
            float hT = hoverAnim.value();
            float sT = selectAnim.value();
            float radius = theme.cornerRadius();
            int accent = hardcore ? sem.critical() : theme.primary();

            int baseFill = ColorUtil.lerp(
                ColorUtil.withAlpha(theme.surface(), light ? 0.42f : 0.34f),
                ColorUtil.withAlpha(theme.surfaceHover(), light ? 0.72f : 0.56f),
                hT
            );
            int unselectedBorder = ColorUtil.lerp(
                ColorUtil.withAlpha(theme.edge(), 0.55f),
                ColorUtil.withAlpha(theme.edge(), 0.90f),
                hT
            );
            int selectedBorder = ColorUtil.withAlpha(accent, 0.88f);
            int border = ColorUtil.lerp(unselectedBorder, selectedBorder, sT);

            canvas.surface(r, radius, baseFill, baseFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            if (sT > 0.01f) {
                int glowTint = ColorUtil.withAlpha(
                    accent,
                    sT * (light ? (0.13f + hT * 0.04f) : (0.18f + hT * 0.05f))
                );
                canvas.surface(r, radius, glowTint, glowTint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            canvas.surface(r, radius, 0, 0, selected ? 1.5f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            // Signature top-left L-shaped specular glint on selected choice card.
            if (selected && enabled && r.width() > 20f && r.height() > 20f) {
                int glint = ColorUtil.withAlpha(theme.glint(), light ? 0.85f : 0.80f);
                float gx = r.x() + 5f;
                float gy = r.y() + 5f;
                canvas.surface(new Rect(gx, gy, 7.5f, 1.5f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(gx, gy, 1.5f, 7.5f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}

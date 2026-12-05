package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Living Game UI Create World Workbench composed as the seamless architectural sibling of
 * {@code TitleScreenView.SIDEBAR} and {@code SettingsWorkbenchView}: an anchored Title-Screen-aligned
 * left rail (with inline back icon, 4-section navigation, live compact world dossier, and sculpted
 * primary CTA) paired with a completely borderless right stage floating directly over the expanded
 * full-screen 4-level Vulkan progressive frosted blur.
 */
public final class CreateWorldView {
    private CreateWorldView() {}

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(
            root.findById("create-world-backdrop"),
            snap || preserveBackdropCurtain
        );
        UiNode<?> leftRail = root.findById("create-world-left-rail");
        UiNode<?> stagePane = root.findById("create-world-stage-pane");
        UiNode<?> stageHeader = root.findById("create-world-stage-header");
        UiNode<?> contentColumn = root.findById("create-world-content-column");
        if (snap) {
            motion.clear();
            snapToIdentity(leftRail);
            snapToIdentity(stagePane);
            snapToIdentity(stageHeader);
            snapToIdentity(contentColumn);
            return;
        }
        motion.animateEntrance(leftRail, -6f, 0f, 0.22f, 0.000f);
        motion.animateEntrance(stagePane, 0f, 16f, 0.30f, 0.075f);
    }

    public static Box compose(CreateWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        boolean dense = !compact && (logicalWidth < 1120f || logicalHeight < 620f);

        float leftPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float leftRailTop = EditorialHeader.backButtonTop(compact, ultraNarrow);
        float bottomPad = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float colW = ultraNarrow
            ? Math.max(128f, Math.min(180f, logicalWidth * 0.30f))
            : (compact ? Math.min(244f, Math.max(176f, logicalWidth * 0.30f)) : (dense ? 276f : 304f));

        float stageGap = ultraNarrow ? 14f : (compact ? 28f : 52f);
        float stageTop = EditorialHeader.pageTopInset(compact, ultraNarrow);
        float rightPad = leftPad;

        CreateWorldStrings strings = state.strings();

        Box root = Ui.box()
            .id("create-world-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("create-world-backdrop");

        boolean[] syncing = {false};
        List<Runnable> ruleControlSyncers = new ArrayList<>();
        Runnable[] syncAllRef = new Runnable[1];
        ScrollArea[] contentScrollRef = new ScrollArea[1];
        NavRail<?>[] navRailRef = new NavRail<?>[1];

        // =========================================================================
        // 1. SECTION 1 — BASICS & MODE (Identity, 3-Card Game Mode, Core Rules, Quick Game Rules)
        // =========================================================================
        TextInput worldNameInput = Ui.textInput(state.worldName().get())
            .id("create-world-name-input")
            .placeholder(strings.worldNamePlaceholder())
            .width(compact ? 210f : 272f)
            .validator(text -> text.trim().isEmpty() ? strings.worldNameErrorEmpty() : null)
            .onChange(text -> {
                if (!syncing[0]) {
                    state.updateWorldNameFromUser(text);
                }
            })
            .onSubmit(text -> state.invokeCreateWorld());

        SettingRow worldNameRow = Ui.settingRow(strings.worldNameLabel())
            .id("create-world-name-row")
            .cardStyle(true)
            .control(worldNameInput);

        EditorialSection identitySection = new EditorialSection(strings.identitySectionTitle())
            .id("create-world-identity-section")
            .row(worldNameRow);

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

        EditorialSection gameModeSection = new EditorialSection(strings.gameModeLabel())
            .id("create-world-gamemode-section")
            .row(gameModeControl);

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
            .cardStyle(true)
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
            .cardStyle(true)
            .control(allowCommandsToggle);

        EditorialSection coreRulesSection = new EditorialSection(strings.coreRulesSectionTitle())
            .id("create-world-core-rules-section")
            .row(difficultyRow)
            .row(allowCommandsRow);
        for (ModOptionEntryModel modOpt : state.modOptionsForSection(CreateWorldSection.GENERAL)) {
            coreRulesSection.row(buildModOptionRow(modOpt, state, strings, compact, syncing, ruleControlSyncers));
        }

        // Quick Common Game Rules (e.g. Keep Inventory, Mob Griefing, Daylight Cycle) — bidirectionally synced!
        List<GameRuleEntryModel> featuredRules = state.featuredGameRules();
        BevelButton viewAllRulesBtn = Ui.button(strings.quickRulesViewAllLabel())
            .id("create-world-quick-rules-all")
            .subtle()
            .flat(true)
            .alignLeft(true)
            .trailingIcon(IconId.CHEVRON_RIGHT)
            .fontSize(12f)
            .height(28f)
            .horizontalPadding(8f)
            .onClick(() -> {
                state.activeSection().set(CreateWorldSection.RULES);
                if (navRailRef[0] != null) {
                    @SuppressWarnings("unchecked")
                    NavRail<CreateWorldSection> nav = (NavRail<CreateWorldSection>) navRailRef[0];
                    nav.select(CreateWorldSection.RULES);
                }
                if (contentScrollRef[0] != null) {
                    contentScrollRef[0].setScrollY(0f);
                }
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });

        EditorialSection quickRulesSection = new EditorialSection(strings.quickRulesSectionTitle())
            .id("create-world-quick-rules-section")
            .headerAction(viewAllRulesBtn);

        for (GameRuleEntryModel rule : featuredRules) {
            SettingRow quickRow = buildGameRuleRow(
                rule,
                "quick-rule-",
                state,
                strings,
                syncing,
                ruleControlSyncers
            );
            quickRulesSection.row(quickRow);
        }
        quickRulesSection.visible(!featuredRules.isEmpty());

        Box generalStage = Ui.column()
            .id("create-world-section-general")
            .widthPercent(1f)
            .shrink(0f)
            .gap(24f)
            .children(identitySection, gameModeSection, coreRulesSection, quickRulesSection);

        // =========================================================================
        // 2. SECTION 2 — WORLD GENERATION (Seed + Random/Copy, World Type + Customize, Features)
        // =========================================================================
        boolean[] seedCopiedFlag = {false};

        TextInput seedInput = Ui.textInput(state.seed().get())
            .id("create-world-seed-input")
            .placeholder(strings.seedPlaceholder())
            .clearable(true)
            .width(compact ? 172f : 236f)
            .onChange(text -> {
                if (!syncing[0]) {
                    seedCopiedFlag[0] = false;
                    state.updateSeedFromUser(text);
                }
            });

        EditorialButton randomSeedBtn = Ui.editorialButton(strings.seedGenerateTooltip())
            .id("create-world-seed-random")
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.REFRESH)
            .tooltip(strings.seedGenerateTooltip())
            .size(32f, 32f)
            .iconSize(16f)
            .shrink(0f)
            .onClick(() -> {
                seedCopiedFlag[0] = false;
                state.randomizeSeedFromUser();
            });

        EditorialButton copySeedBtn = Ui.editorialButton(strings.seedCopyTooltip())
            .id("create-world-seed-copy")
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.COPY)
            .tooltip(strings.seedCopyTooltip())
            .size(32f, 32f)
            .iconSize(16f)
            .shrink(0f)
            .enabled(!state.seed().get().trim().isEmpty());
        copySeedBtn.onClick(() -> {
            String currentSeed = state.seed().get().trim();
            if (currentSeed.isEmpty()) {
                return;
            }
            UiRoot uiRoot = copySeedBtn.root();
            if (uiRoot != null) {
                uiRoot.platform().setClipboard(currentSeed);
            }
            seedCopiedFlag[0] = true;
            copySeedBtn.icon(IconId.CHECK).tooltip(strings.seedCopiedTooltip());
        });

        Box seedControlCluster = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .shrink(0f)
            .gap(6f)
            .children(seedInput, randomSeedBtn, copySeedBtn);

        SettingRow seedRow = Ui.settingRow(strings.seedLabel(), strings.seedDesc())
            .id("create-world-seed-row")
            .cardStyle(true)
            .control(seedControlCluster);

        List<CreateWorldState.WorldTypeOption> cachedTypes = new ArrayList<>(state.worldTypes().get());
        ComboBox<String> worldTypeCombo = Ui.comboBox(buildWorldTypeItems(cachedTypes), state.worldTypeId().get())
            .id("create-world-type-combo")
            .searchPlaceholder(strings.comboFilterPlaceholder())
            .width(compact ? 176f : 224f)
            .onChange(id -> {
                if (!syncing[0]) {
                    state.updateWorldTypeFromUser(id);
                }
            });

        BevelButton customizeButton = Ui.button(strings.customizePresetLabel())
            .id("create-world-customize-btn")
            .flat(true)
            .leadingIcon(IconId.WRENCH)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeCustomizePreset);

        Box worldTypeControlCluster = Ui.row()
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .shrink(0f)
            .children(worldTypeCombo, customizeButton);

        SettingRow worldTypeRow = Ui.settingRow(strings.worldTypeLabel(), strings.worldTypeDesc())
            .id("create-world-type-row")
            .cardStyle(true)
            .control(worldTypeControlCluster);

        EditorialSection terrainSection = new EditorialSection(strings.terrainSectionTitle())
            .id("create-world-terrain-section")
            .row(seedRow)
            .row(worldTypeRow);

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
            .cardStyle(true)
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
            .cardStyle(true)
            .control(bonusChestToggle);

        EditorialSection featuresSection = new EditorialSection(strings.featuresSectionTitle())
            .id("create-world-features-section")
            .row(structuresRow)
            .row(bonusChestRow);
        for (ModOptionEntryModel modOpt : state.modOptionsForSection(CreateWorldSection.WORLD)) {
            featuresSection.row(buildModOptionRow(modOpt, state, strings, compact, syncing, ruleControlSyncers));
        }

        Box worldGenStage = Ui.column()
            .id("create-world-section-world")
            .widthPercent(1f)
            .shrink(0f)
            .gap(24f)
            .children(terrainSection, featuresSection);

        // =========================================================================
        // 3. SECTION 3 — EMBEDDED GAME RULES WORKBENCH (Vanilla + Mod Rules)
        // =========================================================================
        Map<String, String> ruleCategories = new LinkedHashMap<>();
        Map<String, List<GameRuleEntryModel>> groupedRules = new LinkedHashMap<>();
        for (GameRuleEntryModel rule : state.gameRules()) {
            ruleCategories.putIfAbsent(rule.categoryId(), rule.categoryLabel());
            groupedRules.computeIfAbsent(rule.categoryId(), ignored -> new ArrayList<>()).add(rule);
        }

        List<ComboBox.Item<String>> ruleCategoryItems = new ArrayList<>(ruleCategories.size() + 1);
        ruleCategoryItems.add(ComboBox.Item.of(
            CreateWorldState.RULE_CATEGORY_ALL,
            strings.rulesAllCategories(),
            String.valueOf(state.gameRules().size()),
            null
        ));
        for (Map.Entry<String, String> cat : ruleCategories.entrySet()) {
            int count = groupedRules.getOrDefault(cat.getKey(), List.of()).size();
            ruleCategoryItems.add(ComboBox.Item.of(
                cat.getKey(),
                cat.getValue(),
                String.valueOf(count),
                null
            ));
        }

        ComboBox<String> ruleCategoryCombo = Ui.comboBox(ruleCategoryItems, state.ruleCategoryFilter().get())
            .id("create-world-rules-category-combo")
            .frosted(true)
            .searchPlaceholder(strings.comboFilterPlaceholder())
            .searchable(ruleCategoryItems.size() > 6)
            .width(compact ? 172f : 228f)
            .height(34f)
            .fontSize(13f)
            .iconSize(15f)
            .shrink(0f)
            .onChange(catId -> {
                state.ruleCategoryFilter().set(catId);
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });

        TextInput ruleFilterInput = Ui.searchBox(strings.rulesFilterPlaceholder())
            .id("create-world-rules-filter")
            .frosted(true)
            .text(state.ruleFilterQuery().get())
            .fontSize(13f)
            .grow(1f)
            .minWidth(110f)
            .height(34f)
            .onChange(q -> {
                state.ruleFilterQuery().set(q);
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });

        BevelButton resetAllRulesBtn = Ui.criticalButton(strings.rulesResetAllLabel())
            .id("create-world-rules-reset-all")
            .flat(true)
            .frosted(true)
            .leadingIcon(IconId.RESET)
            .fontSize(13f)
            .iconSize(15f)
            .height(34f)
            .horizontalPadding(12f)
            .shrink(0f)
            .enabled(state.modifiedGameRuleCount() > 0)
            .onClick(state::invokeResetAllGameRules);

        Box rulesToolbar = Ui.row()
            .id("create-world-rules-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(ruleCategoryCombo, ruleFilterInput, resetAllRulesBtn);

        List<RuleGroupEntry> ruleGroups = new ArrayList<>();
        Box rulesListContainer = Ui.column()
            .id("create-world-rules-list")
            .widthPercent(1f)
            .shrink(0f)
            .gap(22f);

        for (Map.Entry<String, List<GameRuleEntryModel>> entry : groupedRules.entrySet()) {
            String catId = entry.getKey();
            String catLabel = ruleCategories.getOrDefault(catId, catId);
            EditorialSection groupSection = new EditorialSection(catLabel)
                .id("create-world-rule-group-" + sanitizeId(catId));
            List<IndexedRuleRow> rows = new ArrayList<>();
            for (GameRuleEntryModel rule : entry.getValue()) {
                SettingRow row = buildGameRuleRow(
                    rule,
                    "rule-",
                    state,
                    strings,
                    syncing,
                    ruleControlSyncers
                );
                groupSection.row(row);
                rows.add(new IndexedRuleRow(rule, row));
            }
            rulesListContainer.add(groupSection);
            ruleGroups.add(new RuleGroupEntry(catId, groupSection, rows));
        }

        EmptyState rulesEmpty = Ui.emptyState(
            IconId.SEARCH,
            strings.rulesNoResultsTitle(),
            strings.rulesNoResultsDesc()
        )
            .id("create-world-rules-empty")
            .actionIcon(IconId.CLOSE)
            .actionRole(BevelButton.Role.STANDARD)
            .action(strings.rulesClearFilterLabel(), () -> {
                ruleFilterInput.clear();
                state.ruleFilterQuery().set("");
                state.ruleCategoryFilter().set(CreateWorldState.RULE_CATEGORY_ALL);
                ruleCategoryCombo.select(CreateWorldState.RULE_CATEGORY_ALL);
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });
        rulesEmpty.visible(false);

        BevelButton legacyRulesBtn = Ui.button(strings.configureButtonLabel())
            .id("create-world-gamerules-btn")
            .flat(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeOpenGameRules);

        SettingRow legacyRulesRow = Ui.settingRow(strings.rulesLegacyFallbackLabel(), strings.rulesLegacyFallbackDesc())
            .id("create-world-gamerules-row")
            .icon(IconId.SLIDERS)
            .cardStyle(true)
            .control(legacyRulesBtn);
        legacyRulesRow.visible(state.gameRules().isEmpty());
        rulesToolbar.visible(!state.gameRules().isEmpty());

        Box rulesStage = Ui.column()
            .id("create-world-section-rules")
            .widthPercent(1f)
            .shrink(0f)
            .gap(18f)
            .children(rulesToolbar, rulesListContainer, rulesEmpty, legacyRulesRow);

        // =========================================================================
        // 4. SECTION 4 — DATA PACKS & EXPERIMENTS
        // =========================================================================
        Badge dataPackBadge = Ui.badge(strings.formatDataPackCount(state.dataPackCount().get()), Badge.Tone.INFO)
            .id("create-world-datapacks-badge");

        BevelButton dataPacksBtn = Ui.button(strings.configureButtonLabel())
            .id("create-world-datapacks-btn")
            .flat(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeOpenDataPacks);

        SettingRow dataPacksRow = Ui.settingRow(strings.dataPacksLabel(), strings.dataPacksDesc())
            .id("create-world-datapacks-row")
            .icon(IconId.PACK)
            .cardStyle(true)
            .badge(dataPackBadge)
            .control(dataPacksBtn);

        BevelButton experimentsBtn = Ui.button(strings.configureButtonLabel())
            .id("create-world-experiments-btn")
            .flat(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeOpenExperiments);

        SettingRow experimentsRow = Ui.settingRow(strings.experimentsLabel(), strings.experimentsDesc())
            .id("create-world-experiments-row")
            .icon(IconId.SPARKLE)
            .cardStyle(true)
            .control(experimentsBtn);

        EditorialSection extensionsSection = new EditorialSection(strings.extensionsSectionTitle())
            .id("create-world-extensions-section")
            .row(dataPacksRow)
            .row(experimentsRow);
        for (ModOptionEntryModel modOpt : state.modOptionsForSection(CreateWorldSection.MORE)) {
            extensionsSection.row(buildModOptionRow(modOpt, state, strings, compact, syncing, ruleControlSyncers));
        }

        Box moreStage = Ui.column()
            .id("create-world-section-more")
            .widthPercent(1f)
            .shrink(0f)
            .gap(24f)
            .children(extensionsSection);

        // =========================================================================
        // 5. RIGHT BORDERLESS STAGE HEADER & EDGE-FLUSH SCROLLAREA
        // =========================================================================
        Label stageEyebrow = Ui.label(formatStageEyebrow(strings.title(), state.activeSection().get().metaHint()))
            .id("create-world-eyebrow")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .widthPercent(1f);

        Label sectionTitle = Ui.label(strings.sectionLabel(state.activeSection().get()))
            .id("create-world-section-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 20f : 24f)
            .color(UiTheme::ink)
            .widthPercent(1f);

        Label sectionSubtitle = Ui.label(strings.sectionSubtitle(state.activeSection().get()))
            .id("create-world-section-subtitle")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .color(UiTheme::muted)
            .widthPercent(1f);

        InfoBar debugBanner = Ui.infoBar(
            InfoBar.Tone.WARNING,
            strings.debugModeNoticeTitle(),
            strings.gameModeDebugDesc()
        )
            .id("create-world-debug-banner")
            .closable(false);
        Box debugBannerWrap = Ui.box()
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f, 8f, 0f, 0f)
            .children(debugBanner);
        debugBanner.visible(state.debugMode().get());
        debugBannerWrap.visible(state.debugMode().get());

        SectionRule stageHeaderRule = new SectionRule(0f, 0f, 0.72f);

        Box stageHeaderText = Ui.column()
            .id("create-world-stage-header-text")
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f, 0f, 0f, compact ? 10f : 14f)
            .gap(4f)
            .children(stageEyebrow, sectionTitle, sectionSubtitle, debugBannerWrap);

        Box stageHeader = Ui.column()
            .id("create-world-stage-header")
            .widthPercent(1f)
            .maxWidth(860f + rightPad)
            .padding(0f, 0f, rightPad, 0f)
            .shrink(0f)
            .children(stageHeaderText, stageHeaderRule);

        Box contentColumn = Ui.column()
            .id("create-world-content-column")
            .widthPercent(1f)
            .maxWidth(860f + rightPad)
            .shrink(0f)
            .padding(0f, 16f, rightPad, 24f)
            .gap(24f)
            .children(generalStage, worldGenStage, rulesStage, moreStage);

        ScrollArea contentScroll = Ui.scrollArea()
            .id("create-world-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(contentColumn);
        contentScrollRef[0] = contentScroll;

        Box stagePane = Ui.column()
            .id("create-world-stage-pane")
            .widthPercent(1f)
            .grow(1f)
            .minWidth(0f)
            .heightPercent(1f)
            .minHeight(0f)
            .children(stageHeader, contentScroll);

        Box stageWrapper = Ui.row()
            .id("create-world-stage-wrapper")
            .absolute()
            .left(leftPad + colW + stageGap)
            .top(stageTop)
            .right(0f)
            .bottom(bottomPad)
            .children(stagePane);

        // =========================================================================
        // 6. LEFT TITLE-SCREEN-ALIGNED ARCHITECTURAL RAIL (Back + Nav + Live Dossier + Hero CTA)
        // =========================================================================
        EditorialButton backButton = EditorialHeader.createBackButton(
            "create-world-back",
            strings.backLabel(),
            state::invokeBack
        );

        Label pageTitle = Ui.label(strings.title())
            .id("create-world-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(EditorialHeader.titleFontSize(compact))
            .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
            .grow(1f)
            .minWidth(0f);

        Box titleRow = Ui.row()
            .id("create-world-title-row")
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(EditorialHeader.titleGap(compact))
            .children(backButton, pageTitle);

        Label folderMetaLabel = Ui.label(strings.formatFolderBadge(state.targetFolder().get()).toUpperCase(Locale.ROOT))
            .id("create-world-folder-label")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(10.5f)
            .color(t -> t.isHighContrast() ? t.muted() : t.semantics().editorialInk())
            .widthPercent(1f);

        Box metaHeader = Ui.column()
            .id("create-world-meta-header")
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .children(
                Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
                folderMetaLabel
            );

        int[] lastModifiedRulesCount = {state.modifiedGameRuleCount()};
        int[] lastPackCount = {state.dataPackCount().get()};
        NavRail<CreateWorldSection> navRail = Ui.navRail(
            buildNavItems(strings, lastModifiedRulesCount[0], lastPackCount[0]),
            state.activeSection().get()
        )
            .id("create-world-nav")
            .frameless(true)
            .itemHeight(compact ? 38f : 42f)
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f);
        navRailRef[0] = navRail;

        ScrollArea navScroll = Ui.scrollArea()
            .id("create-world-nav-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(navRail);

        // Compact live world dossier right above the sculpted primary CTA
        Label dossierNameLabel = Ui.label("")
            .id("create-world-summary-name")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
            .widthPercent(1f);

        Label dossierMetaLabel = Ui.label("")
            .id("create-world-summary-meta")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .color(t -> {
                if (state.hardcoreLocked().get()) {
                    return t.semantics().critical();
                }
                return t.isHighContrast() ? t.muted() : t.semantics().editorialMeta();
            })
            .widthPercent(1f);

        Box dossierBox = Ui.column()
            .id("create-world-live-dossier")
            .widthPercent(1f)
            .shrink(0f)
            .gap(3f)
            .padding(0f, 2f, 0f, 4f)
            .children(dossierNameLabel, dossierMetaLabel);

        EditorialButton createSubmitBtn = Ui.editorialButton(strings.createWorldCta())
            .id("create-world-submit")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.PLAY)
            .iconSize(16.5f)
            .metaRight("ENTER")
            .widthPercent(1f)
            .height(compact ? 44f : 48f)
            .fontSize(compact ? 15f : 16f)
            .shrink(0f)
            .onClick(state::invokeCreateWorld);

        Box leftBottomStack = Ui.column()
            .id("create-world-left-bottom")
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .children(
                Ui.box().widthPercent(1f).height(1f).shrink(0f).background(t -> t.semantics().divider()),
                dossierBox,
                createSubmitBtn
            );

        Box leftRail = Ui.column()
            .id("create-world-left-rail")
            .absolute()
            .left(leftPad)
            .top(leftRailTop)
            .bottom(bottomPad)
            .width(colW)
            .gap(compact ? 9f : 12f)
            .children(
                titleRow,
                metaHeader,
                navScroll,
                leftBottomStack
            );

        // =========================================================================
        // 7. LIVE STATE & SECTION VISIBILITY COORDINATOR
        // =========================================================================
        CreateWorldSection[] lastRenderedSection = {state.activeSection().get()};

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
                CreateWorldSection activeSec = state.activeSection().get();

                folderMetaLabel.text(strings.formatFolderBadge(state.targetFolder().get()).toUpperCase(Locale.ROOT));

                if (!worldNameInput.text().equals(state.worldName().get())) {
                    worldNameInput.text(state.worldName().get());
                }
                if (!seedInput.text().equals(state.seed().get())) {
                    seedInput.text(state.seed().get());
                }
                boolean hasSeed = !state.seed().get().trim().isEmpty();
                copySeedBtn.enabled(hasSeed);
                if (!hasSeed || !seedCopiedFlag[0]) {
                    copySeedBtn.icon(IconId.COPY).tooltip(strings.seedCopyTooltip());
                }

                gameModeControl.select(state.gameMode().get());
                gameModeControl.enabled(!debug);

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
                bonusChestRow.description(hardcore ? strings.bonusChestLockedHardcoreDesc() : strings.bonusChestDesc());

                debugBanner.visible(debug);
                debugBannerWrap.visible(debug);

                experimentsRow.visible(state.experimentsAvailable().get());
                int packCount = state.dataPackCount().get();
                dataPackBadge.text(strings.formatDataPackCount(packCount));

                // Sync all quick + full GameRule rows
                for (Runnable syncer : ruleControlSyncers) {
                    syncer.run();
                }

                int modifiedRules = state.modifiedGameRuleCount();
                resetAllRulesBtn.enabled(modifiedRules > 0);
                if (modifiedRules != lastModifiedRulesCount[0] || packCount != lastPackCount[0]) {
                    lastModifiedRulesCount[0] = modifiedRules;
                    lastPackCount[0] = packCount;
                    navRail.items(buildNavItems(strings, modifiedRules, packCount));
                    navRail.select(activeSec);
                }

                // Compact live dossier in left column
                String displayName = state.worldName().get().trim();
                dossierNameLabel.text(displayName.isEmpty() ? strings.worldNamePlaceholder() : displayName);

                String modeDisplay = strings.gameModeDisplayName(effectiveMode);
                String diffDisplay = strings.difficultyDisplayName(effectiveDiff);
                String terrainDisplay = state.selectedWorldTypeLabel();
                String seedSummary = hasSeed ? state.seed().get().trim() : strings.seedRandomLabel();
                dossierMetaLabel.text(modeDisplay + " · " + diffDisplay + " · " + terrainDisplay + " · " + seedSummary);

                // Section header & visibility
                stageEyebrow.text(formatStageEyebrow(strings.title(), activeSec.metaHint()));
                sectionTitle.text(strings.sectionLabel(activeSec));
                String sub = strings.sectionSubtitle(activeSec);
                sectionSubtitle.text(sub);
                sectionSubtitle.visible(!sub.isBlank());

                generalStage.visible(activeSec == CreateWorldSection.GENERAL);
                worldGenStage.visible(activeSec == CreateWorldSection.WORLD);
                rulesStage.visible(activeSec == CreateWorldSection.RULES);
                moreStage.visible(activeSec == CreateWorldSection.MORE);

                if (activeSec == CreateWorldSection.RULES && !state.gameRules().isEmpty()) {
                    String activeCat = state.ruleCategoryFilter().get();
                    ruleCategoryCombo.select(activeCat);
                    boolean showAll = CreateWorldState.RULE_CATEGORY_ALL.equals(activeCat);
                    String query = state.ruleFilterQuery().get().trim().toLowerCase(Locale.ROOT);
                    int visibleRules = 0;
                    for (RuleGroupEntry group : ruleGroups) {
                        boolean catMatch = showAll || group.categoryId().equals(activeCat);
                        int groupVisible = 0;
                        for (IndexedRuleRow row : group.rows()) {
                            boolean match = catMatch && row.model().matchesQuery(query);
                            row.row().visible(match);
                            row.row().highlighted(!query.isEmpty() && match);
                            if (match) {
                                groupVisible++;
                                visibleRules++;
                            }
                        }
                        group.section().visible(groupVisible > 0);
                    }
                    rulesEmpty.visible(visibleRules == 0);
                } else {
                    rulesEmpty.visible(false);
                }

                createSubmitBtn.enabled(state.canCreateWorld());

                if (activeSec != lastRenderedSection[0]) {
                    lastRenderedSection[0] = activeSec;
                    playSectionSwitchTransition(root, stageHeader, contentColumn);
                }
            } finally {
                syncing[0] = false;
            }
        };
        syncAllRef[0] = syncAll;

        navRail.onSelect(section -> {
            state.activeSection().set(section);
            contentScroll.setScrollY(0f);
            syncAll.run();
            List<NavRail.Item<CreateWorldSection>> navItems = navRail.items();
            for (int i = 0; i < navItems.size() && i < navRail.children().size(); i++) {
                if (navItems.get(i).id() == section) {
                    navScroll.scrollIntoView(navRail.children().get(i));
                    break;
                }
            }
        });

        state.setViewSyncCallback(syncAll);
        syncAll.run();

        return root.children(backdrop, leftRail, stageWrapper);
    }

    private static SettingRow buildGameRuleRow(
        GameRuleEntryModel rule,
        String idPrefix,
        CreateWorldState state,
        CreateWorldStrings strings,
        boolean[] syncing,
        List<Runnable> syncers
    ) {
        String safeId = sanitizeId(rule.id());
        String desc = rule.description();
        String localizedDefault = rule.valueKind() == GameRuleEntryModel.ValueKind.BOOLEAN
            ? ("true".equalsIgnoreCase(rule.defaultValueText()) ? strings.toggleOn() : strings.toggleOff())
            : rule.defaultValueText();
        String fallbackDefault = strings.formatRuleDefault(localizedDefault);
        String rowDesc = (desc != null && !desc.isBlank()) ? desc : fallbackDefault;

        Badge modifiedBadge = Ui.badge(strings.rulesModifiedBadge(), Badge.Tone.INFO);
        modifiedBadge.visible(!rule.isDefault().getAsBoolean());

        EditorialButton resetBtn = Ui.editorialButton(strings.rulesResetTooltip())
            .id(idPrefix + "reset-" + safeId)
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.UNDO)
            .tooltip(strings.rulesResetTooltip())
            .size(30f, 30f)
            .iconSize(15f)
            .shrink(0f)
            .onClick(() -> {
                rule.onReset().run();
                state.syncView();
            });
        resetBtn.visible(!rule.isDefault().getAsBoolean());

        UiNode<?> valueControl;
        if (rule.valueKind() == GameRuleEntryModel.ValueKind.BOOLEAN) {
            ToggleSwitch sw = Ui.toggle(rule.booleanGetter().getAsBoolean())
                .id(idPrefix + "ctrl-" + safeId)
                .stateLabels(strings.toggleOn(), strings.toggleOff())
                .onChange(val -> {
                    if (!syncing[0]) {
                        rule.booleanSetter().accept(val);
                        state.syncView();
                    }
                });
            syncers.add(() -> {
                sw.checked(rule.booleanGetter().getAsBoolean());
                boolean modified = !rule.isDefault().getAsBoolean();
                modifiedBadge.visible(modified);
                resetBtn.visible(modified);
            });
            valueControl = sw;
        } else {
            TextInput intInput = Ui.textInput(rule.integerGetter().get())
                .id(idPrefix + "ctrl-" + safeId)
                .width(116f)
                .height(32f)
                .validator(text -> rule.integerValidator().apply(text))
                .onChange(text -> {
                    if (!syncing[0] && rule.integerValidator().apply(text) == null) {
                        rule.integerSetter().accept(text);
                        state.syncView();
                    }
                });
            syncers.add(() -> {
                String liveVal = rule.integerGetter().get();
                if (!intInput.isFocused() && !intInput.text().equals(liveVal)) {
                    intInput.text(liveVal);
                }
                boolean modified = !rule.isDefault().getAsBoolean();
                modifiedBadge.visible(modified);
                resetBtn.visible(modified);
            });
            valueControl = intInput;
        }

        Box controlCluster = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .shrink(0f)
            .gap(6f)
            .children(resetBtn, valueControl);

        return Ui.settingRow(rule.title(), rowDesc)
            .id(idPrefix + "row-" + safeId)
            .cardStyle(true)
            .badge(modifiedBadge)
            .control(controlCluster);
    }

    private static SettingRow buildModOptionRow(
        ModOptionEntryModel opt,
        CreateWorldState state,
        CreateWorldStrings strings,
        boolean compact,
        boolean[] syncing,
        List<Runnable> syncers
    ) {
        String safeId = sanitizeId(opt.id());
        SettingRow row = Ui.settingRow(opt.title(), opt.description())
            .id("create-world-mod-row-" + safeId)
            .cardStyle(true);

        boolean initialEnabled = opt.enabledGetter().getAsBoolean();
        switch (opt.kind()) {
            case TOGGLE -> {
                ToggleSwitch sw = Ui.toggle(opt.booleanGetter().getAsBoolean())
                    .id("create-world-mod-ctrl-" + safeId)
                    .stateLabels(strings.toggleOn(), strings.toggleOff())
                    .enabled(initialEnabled)
                    .onChange(val -> {
                        if (!syncing[0]) {
                            opt.booleanSetter().accept(val);
                            state.syncView();
                        }
                    });
                syncers.add(() -> {
                    sw.checked(opt.booleanGetter().getAsBoolean());
                    sw.enabled(opt.enabledGetter().getAsBoolean());
                });
                row.control(sw);
            }
            case CYCLE -> {
                List<String> choices = opt.cycleOptions();
                if (choices.size() >= 2 && choices.size() <= 4) {
                    List<SegmentedControl.Item<Integer>> segItems = new ArrayList<>(choices.size());
                    for (int i = 0; i < choices.size(); i++) {
                        segItems.add(SegmentedControl.Item.of(i, choices.get(i)));
                    }
                    SegmentedControl<Integer> seg = Ui.segmented(segItems, opt.cycleIndexGetter().getAsInt())
                        .id("create-world-mod-ctrl-" + safeId)
                        .enabled(initialEnabled)
                        .onChange(idx -> {
                            if (!syncing[0]) {
                                opt.cycleIndexSetter().accept(idx);
                                state.syncView();
                            }
                        });
                    syncers.add(() -> {
                        seg.select(opt.cycleIndexGetter().getAsInt());
                        seg.enabled(opt.enabledGetter().getAsBoolean());
                    });
                    row.control(seg);
                } else {
                    List<ComboBox.Item<Integer>> comboItems = new ArrayList<>(choices.size());
                    for (int i = 0; i < choices.size(); i++) {
                        comboItems.add(ComboBox.Item.of(i, choices.get(i)));
                    }
                    ComboBox<Integer> combo = Ui.comboBox(comboItems, opt.cycleIndexGetter().getAsInt())
                        .id("create-world-mod-ctrl-" + safeId)
                        .searchPlaceholder(strings.comboFilterPlaceholder())
                        .width(compact ? 176f : 224f)
                        .enabled(initialEnabled)
                        .onChange(idx -> {
                            if (!syncing[0]) {
                                opt.cycleIndexSetter().accept(idx);
                                state.syncView();
                            }
                        });
                    syncers.add(() -> {
                        combo.select(opt.cycleIndexGetter().getAsInt());
                        combo.enabled(opt.enabledGetter().getAsBoolean());
                    });
                    row.control(combo);
                }
            }
            case ACTION -> {
                String initialBtnLabel = opt.actionLabelGetter().get();
                if (initialBtnLabel == null || initialBtnLabel.isBlank()) {
                    initialBtnLabel = strings.configureButtonLabel();
                }
                BevelButton btn = Ui.button(initialBtnLabel)
                    .id("create-world-mod-ctrl-" + safeId)
                    .flat(true)
                    .height(34f)
                    .fontSize(12.5f)
                    .horizontalPadding(14f)
                    .enabled(initialEnabled)
                    .onClick(() -> {
                        opt.onAction().run();
                        state.syncView();
                    });
                syncers.add(() -> {
                    String nextLabel = opt.actionLabelGetter().get();
                    if (nextLabel != null && !nextLabel.isBlank()) {
                        btn.label(nextLabel);
                    }
                    btn.enabled(opt.enabledGetter().getAsBoolean());
                });
                row.control(btn);
            }
        }
        return row;
    }

    private static List<NavRail.Item<CreateWorldSection>> buildNavItems(
        CreateWorldStrings strings,
        int modifiedRuleCount,
        int dataPackCount
    ) {
        List<NavRail.Item<CreateWorldSection>> items = new ArrayList<>(CreateWorldSection.values().length);
        for (CreateWorldSection sec : CreateWorldSection.values()) {
            if (sec == CreateWorldSection.RULES && modifiedRuleCount > 0) {
                items.add(NavRail.Item.of(
                    sec,
                    strings.sectionLabel(sec),
                    sec.icon(),
                    null,
                    String.valueOf(modifiedRuleCount),
                    Badge.Tone.INFO
                ));
            } else if (sec == CreateWorldSection.MORE && dataPackCount > 0) {
                items.add(NavRail.Item.of(
                    sec,
                    strings.sectionLabel(sec),
                    sec.icon(),
                    null,
                    String.valueOf(dataPackCount),
                    Badge.Tone.NEUTRAL
                ));
            } else {
                items.add(NavRail.Item.of(
                    sec,
                    strings.sectionLabel(sec),
                    sec.icon(),
                    sec.metaHint(),
                    null,
                    Badge.Tone.NEUTRAL
                ));
            }
        }
        return items;
    }

    private static void playSectionSwitchTransition(
        UiNode<?> root,
        UiNode<?> stageHeader,
        UiNode<?> contentColumn
    ) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null) {
            return;
        }
        MotionController motion = uiRoot.motion();
        if (motion.isReducedMotion() || uiRoot.theme().isHighContrast()) {
            snapToIdentity(stageHeader);
            snapToIdentity(contentColumn);
            return;
        }
        motion.animateEntrance(stageHeader, 0f, 4f, 0.16f, 0.000f);
        motion.animateEntrance(contentColumn, 0f, 10f, 0.20f, 0.015f);
    }

    private static void snapToIdentity(@Nullable UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    private static String formatStageEyebrow(String title, String tag) {
        String cleanTitle = title != null ? title.trim().toUpperCase(Locale.ROOT) : "";
        String cleanTag = tag != null ? tag.trim().toUpperCase(Locale.ROOT) : "";
        if (cleanTitle.isEmpty()) {
            return cleanTag;
        }
        if (cleanTag.isEmpty()) {
            return cleanTitle;
        }
        return cleanTitle + "  ·  " + cleanTag;
    }

    private static List<ComboBox.Item<String>> buildWorldTypeItems(List<CreateWorldState.WorldTypeOption> options) {
        List<ComboBox.Item<String>> items = new ArrayList<>(options.size());
        for (CreateWorldState.WorldTypeOption option : options) {
            items.add(ComboBox.Item.of(option.id(), option.label()));
        }
        return items;
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) (c + ('a' - 'A')));
            } else {
                sb.append('-');
            }
        }
        return sb.toString();
    }

    private record IndexedRuleRow(GameRuleEntryModel model, SettingRow row) {}

    private record RuleGroupEntry(String categoryId, EditorialSection section, List<IndexedRuleRow> rows) {}

    /**
     * Borderless editorial section matching {@code SettingsWorkbenchView.EditorialSection}:
     * bold muted section title + optional right action + 6px vertical gap of floating cards.
     */
    private static final class EditorialSection extends UiNode<EditorialSection> {
        private final Box headerActionSlot;
        private final Box rowsContainer;

        private EditorialSection(String title) {
            column();
            widthPercent(1f);
            shrink(0f);

            String displayTitle = title != null ? title.trim().toUpperCase(Locale.ROOT) : "";
            Label titleLabel = new Label(displayTitle)
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(11.5f)
                .color(UiTheme::muted)
                .grow(1f)
                .minWidth(0f);

            this.headerActionSlot = new Box().row().alignItems(FlexAlign.CENTER).shrink(0f);
            this.headerActionSlot.visible(false);

            Box headerRow = new Box()
                .row()
                .widthPercent(1f)
                .padding(0f, 0f, 0f, 8f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.SPACE_BETWEEN)
                .children(titleLabel, headerActionSlot);

            this.rowsContainer = new Box()
                .column()
                .widthPercent(1f)
                .gap(6f);

            add(headerRow);
            add(rowsContainer);
        }

        private EditorialSection headerAction(@Nullable UiNode<?> action) {
            headerActionSlot.clearChildren();
            if (action != null) {
                headerActionSlot.add(action);
            }
            headerActionSlot.visible(action != null);
            return this;
        }

        private EditorialSection row(UiNode<?> row) {
            rowsContainer.add(row);
            return this;
        }
    }

    private static final class SectionRule extends UiNode<SectionRule> {
        private final float leftInset;
        private final float rightInset;
        private final float alpha;

        private SectionRule(float leftInset, float rightInset, float alpha) {
            this.leftInset = leftInset;
            this.rightInset = rightInset;
            this.alpha = alpha;
            widthPercent(1f);
            height(1f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            int color = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.semantics().divider(), alpha);
            float li = theme.isHighContrast() ? 0f : leftInset;
            float ri = theme.isHighContrast() ? 0f : rightInset;
            float lineW = Math.max(0f, r.width() - li - ri);
            if (lineW > 0f) {
                canvas.surface(new Rect(r.x() + li, r.y(), lineW, r.height()), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    /**
     * 3-column architectural Game Mode Choice Card strip with strict 90-degree corners,
     * localized 74px Fluent Reveal, strict 3px left Selection Indicator only on the selected card,
     * 2-line wrapped readable descriptions (zero duplicate description text below), and full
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
            gap(8f);

            GameModeCard survival = new GameModeCard(
                CreateWorldState.MODE_SURVIVAL,
                IconId.GAMEPAD,
                strings.gameModeSurvival(),
                strings.gameModeSurvivalDesc(),
                ModeAccent.SURVIVAL,
                compact,
                () -> pickFromUser(CreateWorldState.MODE_SURVIVAL)
            ).id("create-world-mode-survival");

            GameModeCard hardcore = new GameModeCard(
                CreateWorldState.MODE_HARDCORE,
                IconId.SHIELD,
                strings.gameModeHardcore(),
                strings.gameModeHardcoreDesc(),
                ModeAccent.HARDCORE,
                compact,
                () -> pickFromUser(CreateWorldState.MODE_HARDCORE)
            ).id("create-world-mode-hardcore");

            GameModeCard creative = new GameModeCard(
                CreateWorldState.MODE_CREATIVE,
                IconId.SPARKLE,
                strings.gameModeCreative(),
                strings.gameModeCreativeDesc(),
                ModeAccent.CREATIVE,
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

    private enum ModeAccent {
        SURVIVAL,
        HARDCORE,
        CREATIVE;

        int resolve(UiTheme theme) {
            SemanticPalette sem = theme.semantics();
            return switch (this) {
                case SURVIVAL -> sem.info();
                case HARDCORE -> sem.critical();
                case CREATIVE -> sem.success();
            };
        }
    }

    private static final class GameModeCard extends UiNode<GameModeCard> {
        private final String modeId;
        private final IconId icon;
        private final String title;
        private final String description;
        private final ModeAccent modeAccent;
        private final boolean compact;
        private final Runnable onSelect;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private boolean selected;
        private boolean enabled = true;

        private GameModeCard(
            String modeId,
            IconId icon,
            String title,
            String description,
            ModeAccent modeAccent,
            boolean compact,
            Runnable onSelect
        ) {
            this.modeId = modeId;
            this.icon = icon;
            this.title = title;
            this.description = description != null ? description : "";
            this.modeAccent = modeAccent;
            this.compact = compact;
            this.onSelect = onSelect;
            grow(1f);
            minWidth(0f);
            height(compact ? 92f : 100f);
        }

        private void updateState(boolean selected, boolean enabled) {
            this.selected = selected;
            this.enabled = enabled;
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return enabled ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return enabled && button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (enabled && button == 0 && inside) {
                onSelect.run();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float hT = hoverAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int accentColor = modeAccent.resolve(theme);

            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = selected ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
                border = selected ? theme.focus() : theme.edge();
            } else if (!enabled) {
                fill = ColorUtil.withAlpha(theme.surfaceDisabled(), 0.45f);
                border = ColorUtil.withAlpha(theme.edge(), 0.16f);
            } else if (selected) {
                int baseFill = ColorUtil.withAlpha(accentColor, theme.isLight() ? 0.12f : 0.16f);
                int hoverFill = ColorUtil.withAlpha(accentColor, theme.isLight() ? 0.17f : 0.22f);
                fill = ColorUtil.lerp(baseFill, hoverFill, hT);
                border = ColorUtil.withAlpha(accentColor, theme.isLight() ? 0.62f : 0.60f);
            } else {
                int restFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surface(), 0.52f)
                    : ColorUtil.withAlpha(theme.surface(), 0.38f);
                int hoverFill = ColorUtil.lerp(
                    theme.isLight()
                        ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.78f)
                        : ColorUtil.withAlpha(theme.surfaceHover(), 0.54f),
                    ColorUtil.withAlpha(accentColor, theme.isLight() ? 0.10f : 0.12f),
                    0.35f
                );
                fill = ColorUtil.lerp(restFill, hoverFill, hT);
                int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.22f : 0.20f);
                int hoverBorder = ColorUtil.withAlpha(accentColor, theme.isLight() ? 0.48f : 0.46f);
                border = ColorUtil.lerp(restBorder, hoverBorder, hT);
            }

            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (enabled && isWithinRevealRange(ctx, 74f)) {
                int revealBorder = ColorUtil.withAlpha(accentColor, theme.isLight() ? 0.66f : 0.78f);
                int revealFill = ColorUtil.withAlpha(accentColor, hT * (theme.isLight() ? 0.09f : 0.13f));
                canvas.reveal(
                    r,
                    radius,
                    toLocalPointerX(ctx),
                    toLocalPointerY(ctx),
                    74f,
                    125f,
                    1.15f,
                    revealBorder,
                    revealFill,
                    0f
                );
            }

            // Strict Fluent Selection Indicator: 3px vertical left bar ONLY when selected == true.
            if (selected) {
                float barH = Math.max(24f, r.height() * 0.50f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int barCol = theme.isHighContrast() ? theme.focus() : accentColor;
                canvas.surface(indicator, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float padX = compact ? 13f : 15f;
            float padTop = compact ? 12f : 14f;
            float leftX = r.x() + padX;
            float rightX = r.right() - padX;
            float iconSize = compact ? 16f : 17.5f;

            int iconColor = !enabled
                ? theme.quiet()
                : (selected
                    ? (theme.isHighContrast() ? theme.selectionInk() : accentColor)
                    : ColorUtil.lerp(theme.muted(), accentColor, hT * 0.85f));
            int titleColor = !enabled
                ? theme.quiet()
                : (selected && theme.isHighContrast() ? theme.selectionInk() : theme.ink());
            int descColor = !enabled
                ? theme.quiet()
                : (selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted());

            // Top row: mode icon (Filled when selected, Regular otherwise) + bold mode name (left bar indicates selection)
            float headerRowH = 22f;
            float headerCy = r.y() + padTop + headerRowH * 0.5f;
            canvas.icon(icon, leftX, headerCy - iconSize * 0.5f, iconSize, iconColor, selected);

            float titleFont = compact ? 14f : 15f;
            float titleLineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, titleFont);
            float titleX = leftX + iconSize + 8f;
            float titleMaxW = Math.max(0f, rightX - titleX);
            canvas.text(
                title,
                titleX,
                headerCy - titleLineH * 0.5f,
                titleMaxW,
                FontRole.UI_SEMIBOLD,
                titleFont,
                titleColor,
                DrawCommand.TextAlign.LEFT,
                true
            );

            // Clean 2-line wrapped description (zero duplicate text below selector!)
            float descFont = compact ? 11f : 11.5f;
            float descLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, descFont);
            float descTopY = r.y() + padTop + headerRowH + 8f;
            float descMaxW = Math.max(0f, rightX - leftX);
            List<String> lines = wrapTwoLines(description, ctx.textMeasurer(), FontRole.UI_REGULAR, descFont, descMaxW);
            boolean overflowed = false;
            if (lines.size() == 1) {
                canvas.text(
                    lines.getFirst(),
                    leftX,
                    descTopY,
                    descMaxW,
                    FontRole.UI_REGULAR,
                    descFont,
                    descColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            } else if (lines.size() >= 2) {
                String line1 = lines.get(0);
                String line2 = lines.get(1);
                overflowed = ctx.textMeasurer().measureWidth(line2, FontRole.UI_REGULAR, descFont) > descMaxW + 0.5f;
                canvas.text(
                    line1,
                    leftX,
                    descTopY,
                    descMaxW,
                    FontRole.UI_REGULAR,
                    descFont,
                    descColor,
                    DrawCommand.TextAlign.LEFT,
                    false
                );
                canvas.text(
                    line2,
                    leftX,
                    descTopY + descLineH + 2f,
                    descMaxW,
                    FontRole.UI_REGULAR,
                    descFont,
                    descColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }

            if (isHovered() && overflowed && !description.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(description, transformedBounds()));
            }
        }

        private static List<String> wrapTwoLines(
            String text,
            TextMeasurer measurer,
            FontRole role,
            float fontSize,
            float maxW
        ) {
            if (text == null || text.isBlank() || maxW <= 8f) {
                return List.of();
            }
            String clean = text.strip();
            if (measurer.measureWidth(clean, role, fontSize) <= maxW) {
                return List.of(clean);
            }
            int len = clean.length();
            int i = 0;
            int lastBreak = -1;
            while (i < len) {
                int cp = clean.codePointAt(i);
                int next = i + Character.charCount(cp);
                float w = measurer.measureWidth(clean.substring(0, next), role, fontSize);
                if (w > maxW && i > 0) {
                    int split = lastBreak > 0 ? lastBreak : i;
                    String first = clean.substring(0, split).stripTrailing();
                    String rest = clean.substring(split).stripLeading();
                    return rest.isEmpty() ? List.of(first) : List.of(first, rest);
                }
                if (Character.isWhitespace(cp) || isBreakableCjkOrPunct(cp)) {
                    lastBreak = next;
                }
                i = next;
            }
            return List.of(clean);
        }

        private static boolean isBreakableCjkOrPunct(int cp) {
            return cp == '，' || cp == '、' || cp == '。' || cp == ',' || cp == '-' || cp == '/'
                || (cp >= 0x2E80 && cp <= 0x9FFF)
                || (cp >= 0xAC00 && cp <= 0xD7AF);
        }
    }
}

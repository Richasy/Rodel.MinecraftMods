package io.github.richasy.rodel.ui.screens.settings;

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
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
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

/**
 * Declarative Unified Settings Workbench composed as the seamless architectural sibling of
 * {@code TitleScreenView.SIDEBAR}: an anchored Title-Screen-aligned left rail paired with a
 * completely borderless right settings column floating directly over the expanded full-screen
 * 4-level Vulkan progressive frosted blur.
 */
public final class SettingsWorkbenchView {
    private SettingsWorkbenchView() {}

    public static Box compose(SettingsWorkbenchState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = logicalWidth < 680f;
        boolean compact = logicalWidth < 960f || (logicalHeight > 0f && (logicalWidth / logicalHeight) < 1.5f);
        boolean dense = !compact && (logicalWidth < 1120f || logicalHeight < 620f);

        float leftPad = ultraNarrow ? 12f : (compact ? 24f : 44f);
        float topPad = ultraNarrow ? 14f : (compact ? 22f : 34f);
        float bottomPad = ultraNarrow ? 12f : (compact ? 18f : 28f);
        float colW = ultraNarrow
            ? Math.max(128f, Math.min(180f, logicalWidth * 0.30f))
            : (compact ? Math.min(244f, Math.max(176f, logicalWidth * 0.30f)) : (dense ? 276f : 304f));

        float stageGap = ultraNarrow ? 14f : (compact ? 28f : 52f);
        float stageTop = topPad;
        float rightPad = ultraNarrow ? 12f : (compact ? 20f : 44f);

        SettingsStrings strings = state.strings();

        Box root = Ui.box()
            .id("settings-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("settings-backdrop");

        List<Runnable> controlSyncers = new ArrayList<>();
        boolean[] syncing = {false};

        // --- 1. Group setting items by (category, groupTitle) into de-boxed EditorialSections ---
        Map<GroupKey, List<SettingItemModel>> groupedModels = new LinkedHashMap<>();
        for (SettingItemModel item : state.items()) {
            GroupKey key = new GroupKey(item.category(), item.groupTitle());
            groupedModels.computeIfAbsent(key, ignored -> new ArrayList<>()).add(item);
        }

        List<ItemGroupEntry> itemGroups = new ArrayList<>();
        Box itemsContainer = Ui.column()
            .id("settings-items-container")
            .widthPercent(1f)
            .shrink(0f)
            .gap(26f);

        for (Map.Entry<GroupKey, List<SettingItemModel>> entry : groupedModels.entrySet()) {
            GroupKey key = entry.getKey();
            EditorialSection section = new EditorialSection(key.groupTitle())
                .id("settings-group-" + sanitizeId(key.category().name() + "-" + key.groupTitle()));
            List<IndexedItemRow> rows = new ArrayList<>();

            for (SettingItemModel model : entry.getValue()) {
                SettingRow row = buildSettingRow(model, state, strings, compact, syncing, controlSyncers);
                section.row(row);
                rows.add(new IndexedItemRow(model, row));
            }

            itemsContainer.add(section);
            itemGroups.add(new ItemGroupEntry(key.category(), section, rows));
        }

        // --- 2. Key Binds section (filter pills, conflict banner, de-boxed EditorialSections) ---
        Map<String, String> keybindCategories = new LinkedHashMap<>();
        Map<String, List<KeybindEntryModel>> groupedKeybinds = new LinkedHashMap<>();
        for (KeybindEntryModel kb : state.keybinds()) {
            keybindCategories.putIfAbsent(kb.categoryId(), kb.categoryLabel());
            groupedKeybinds.computeIfAbsent(kb.categoryId(), ignored -> new ArrayList<>()).add(kb);
        }

        InfoBar keybindConflictBar = Ui.infoBar(
            InfoBar.Tone.CRITICAL,
            strings.keybindConflictsTitle(),
            strings.formatKeybindConflictsMessage(state.conflictCount())
        )
            .id("settings-keybind-conflicts")
            .closable(false)
            .action(strings.keybindResetAll(), state::invokeResetAllKeybinds);
        keybindConflictBar.visible(false);

        BevelButton resetAllKeybindsBtn = Ui.criticalButton(strings.keybindResetAll())
            .id("settings-keybind-reset-all")
            .flat(true)
            .leadingIcon(IconId.RESET)
            .fontSize(12.5f)
            .height(34f)
            .horizontalPadding(12f)
            .shrink(0f)
            .enabled(state.hasAnyModifiedKeybind())
            .onClick(state::invokeResetAllKeybinds);

        Runnable[] syncVisibilityRef = new Runnable[1];

        List<ComboBox.Item<String>> keybindCategoryItems = new ArrayList<>(keybindCategories.size() + 1);
        keybindCategoryItems.add(ComboBox.Item.of(
            SettingsWorkbenchState.KEYBIND_CATEGORY_ALL,
            strings.keybindAllCategories(),
            String.valueOf(state.keybinds().size()),
            null
        ));
        for (Map.Entry<String, String> cat : keybindCategories.entrySet()) {
            int count = groupedKeybinds.getOrDefault(cat.getKey(), List.of()).size();
            keybindCategoryItems.add(ComboBox.Item.of(
                cat.getKey(),
                cat.getValue(),
                String.valueOf(count),
                null
            ));
        }

        ComboBox<String> keybindCategoryCombo = Ui.comboBox(
            keybindCategoryItems,
            state.keybindCategoryFilter().get()
        )
            .id("settings-keybind-category-combo")
            .searchPlaceholder(strings.comboFilterPlaceholder())
            .searchable(keybindCategoryItems.size() > 6)
            .width(compact ? 184f : 248f)
            .height(34f)
            .shrink(0f)
            .onChange(catId -> {
                state.keybindCategoryFilter().set(catId);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        TextInput keybindFilterInput = Ui.searchBox(strings.keybindFilterPlaceholder())
            .id("settings-keybind-filter")
            .frosted(true)
            .text(state.keybindFilterQuery().get())
            .grow(1f)
            .minWidth(110f)
            .height(34f)
            .onChange(q -> {
                state.keybindFilterQuery().set(q);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        Box keybindToolbar = Ui.row()
            .id("settings-keybind-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(keybindCategoryCombo, keybindFilterInput, resetAllKeybindsBtn);

        List<KeybindGroupEntry> keybindGroups = new ArrayList<>();
        Box keybindsContainer = Ui.column()
            .id("settings-keybinds-container")
            .widthPercent(1f)
            .shrink(0f)
            .gap(22f)
            .children(keybindConflictBar, keybindToolbar);

        for (Map.Entry<String, List<KeybindEntryModel>> entry : groupedKeybinds.entrySet()) {
            String catId = entry.getKey();
            String catLabel = keybindCategories.getOrDefault(catId, catId);
            EditorialSection section = new EditorialSection(catLabel)
                .id("settings-keybind-group-" + sanitizeId(catId));
            List<IndexedKeybindRow> rows = new ArrayList<>();

            for (KeybindEntryModel kb : entry.getValue()) {
                KeybindRecorder recorder = Ui.keybindRecorder(kb.bindingLabel().get())
                    .id("keybind-" + kb.id())
                    .defaultLabel(kb.defaultLabel())
                    .unboundLabel(strings.keybindUnbound())
                    .listeningLabel(strings.keybindListening())
                    .modified(!kb.isDefault().getAsBoolean())
                    .conflict(kb.hasConflict().getAsBoolean(), kb.conflictTooltip().get())
                    .width(compact ? 172f : 196f)
                    .onKeyCapture((code, mods) -> {
                        kb.onKeyCapture().accept(code, mods);
                        state.syncView();
                    })
                    .onMouseCapture(btn -> {
                        kb.onMouseCapture().accept(btn);
                        state.syncView();
                    })
                    .onUnbind(() -> {
                        kb.onUnbind().run();
                        state.syncView();
                    })
                    .onReset(() -> {
                        kb.onReset().run();
                        state.syncView();
                    });

                SettingRow row = Ui.settingRow(kb.actionLabel())
                    .id("keybind-row-" + kb.id())
                    .cardStyle(true)
                    .control(recorder);

                controlSyncers.add(() -> {
                    recorder.bindingLabel(kb.bindingLabel().get());
                    recorder.modified(!kb.isDefault().getAsBoolean());
                    recorder.conflict(kb.hasConflict().getAsBoolean(), kb.conflictTooltip().get());
                });

                section.row(row);
                rows.add(new IndexedKeybindRow(kb, row, recorder));
            }

            keybindsContainer.add(section);
            keybindGroups.add(new KeybindGroupEntry(catId, section, rows));
        }

        // --- 3. Language section (inline filterable de-boxed list with Fluent Selection Indicator) ---
        TextInput languageFilterInput = Ui.searchBox(strings.languageFilterPlaceholder())
            .id("settings-language-filter")
            .text(state.languageFilterQuery().get())
            .width(compact ? 168f : 224f)
            .height(32f)
            .onChange(q -> {
                state.languageFilterQuery().set(q);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        EditorialSection languageSection = new EditorialSection(strings.languageCardTitle())
            .id("settings-language-card")
            .subtitle(strings.languageCardSubtitle())
            .headerAction(languageFilterInput);

        List<IndexedLanguageRow> languageRows = new ArrayList<>();
        for (LanguageEntryModel lang : state.languages()) {
            LanguageRowNode rowNode = new LanguageRowNode(lang, state, strings.languageActiveBadge());
            rowNode.id("language-row-" + sanitizeId(lang.code()));
            languageSection.row(rowNode);
            languageRows.add(new IndexedLanguageRow(lang, rowNode));
        }

        // --- 4. Pinned Borderless Editorial Category Header & Scrollable Stage Column ---
        Label stageEyebrow = Ui.label(formatStageEyebrow(strings.title(), categoryMetaHint(state.activeCategory().get())))
            .id("settings-eyebrow")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .widthPercent(1f);

        Label sectionHeaderTitle = Ui.label(strings.categoryLabel(state.activeCategory().get()))
            .id("settings-section-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 20f : 24f)
            .color(UiTheme::ink)
            .widthPercent(1f);

        Label sectionHeaderSubtitle = Ui.label(strings.categorySubtitle(state.activeCategory().get()))
            .id("settings-section-subtitle")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .color(UiTheme::muted)
            .widthPercent(1f);

        InfoBar restartBanner = Ui.infoBar(
            InfoBar.Tone.WARNING,
            strings.restartRequiredTitle(),
            state.restartBannerText().get()
        )
            .id("settings-restart-banner")
            .closable(false);
        Box restartBannerWrap = Ui.box()
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f, 8f, 0f, 0f)
            .children(restartBanner);
        restartBanner.visible(state.restartRequired().get());
        restartBannerWrap.visible(state.restartRequired().get());

        ScrollArea[] contentScrollRef = new ScrollArea[1];

        TabStrip<String> controlsTabs = Ui.tabStrip(
            buildControlsTabs(strings, state.conflictCount()),
            state.controlsSubTab().get()
        )
            .id("settings-controls-tabs")
            .flushStart(true)
            .onSelect(tab -> {
                state.controlsSubTab().set(tab);
                if (contentScrollRef[0] != null) {
                    contentScrollRef[0].setScrollY(0f);
                }
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        SectionRule stageHeaderRule = new SectionRule(0f, 0f, 0.72f);

        Box stageHeaderText = Ui.column()
            .id("settings-section-header")
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f, 0f, 0f, compact ? 10f : 14f)
            .gap(4f)
            .children(stageEyebrow, sectionHeaderTitle, sectionHeaderSubtitle, restartBannerWrap);

        Box stageHeader = Ui.column()
            .id("settings-stage-header")
            .widthPercent(1f)
            .maxWidth(860f + rightPad)
            .padding(0f, 0f, rightPad, 0f)
            .shrink(0f)
            .children(stageHeaderText, controlsTabs, stageHeaderRule);

        EmptyState searchEmpty = Ui.emptyState(
            IconId.SEARCH,
            strings.noResultsTitle(),
            strings.noResultsDescription()
        ).id("settings-search-empty");
        searchEmpty.visible(false);

        Box contentColumn = Ui.column()
            .id("settings-content-column")
            .widthPercent(1f)
            .maxWidth(860f + rightPad)
            .shrink(0f)
            .padding(0f, 16f, rightPad, 24f)
            .gap(26f)
            .children(
                itemsContainer,
                keybindsContainer,
                languageSection,
                searchEmpty
            );

        ScrollArea contentScroll = Ui.scrollArea()
            .id("settings-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(contentColumn);
        contentScrollRef[0] = contentScroll;

        Box stagePane = Ui.column()
            .id("settings-stage-pane")
            .widthPercent(1f)
            .grow(1f)
            .minWidth(0f)
            .heightPercent(1f)
            .minHeight(0f)
            .children(stageHeader, contentScroll);

        Box stageWrapper = Ui.row()
            .id("settings-stage-wrapper")
            .absolute()
            .left(leftPad + colW + stageGap)
            .top(stageTop)
            .right(0f)
            .bottom(bottomPad)
            .children(stagePane);

        // --- 5. Left Title-Screen-Aligned Floating Architectural Column ---
        EditorialButton backButton = Ui.editorialButton(strings.backLabel())
            .id("settings-back")
            .variant(EditorialButton.Variant.MINIMAL_ICON)
            .icon(IconId.ARROW_LEFT)
            .tooltip(strings.backLabel())
            .size(34f, 34f)
            .iconSize(17f)
            .shrink(0f)
            .onClick(state::invokeBack);

        Label pageTitle = Ui.label(strings.title())
            .id("settings-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 22f : 26f)
            .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
            .grow(1f)
            .minWidth(0f);

        Box titleRow = Ui.row()
            .id("settings-title-row")
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(backButton, pageTitle);

        Box metaHeader = Ui.column()
            .id("settings-meta-header")
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .children(
                Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
                Ui.label(state.versionLine().toUpperCase(Locale.ROOT))
                    .id("settings-backend-badge")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> t.isHighContrast() ? t.muted() : t.semantics().editorialInk())
                    .widthPercent(1f)
            );

        TextInput globalSearch = Ui.searchBox(strings.searchPlaceholder())
            .id("settings-search")
            .frosted(true)
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .widthPercent(1f)
            .height(36f)
            .shrink(0f)
            .onChange(q -> {
                state.searchQuery().set(q);
                contentScroll.setScrollY(0f);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        Box navTopRule = Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.isHighContrast()
                ? t.edge()
                : ColorUtil.withAlpha(t.semantics().divider(), 0.72f));

        int[] lastConflictCount = {state.conflictCount()};
        NavRail<SettingsCategory> navRail = Ui.navRail(
            buildNavItems(strings, lastConflictCount[0]),
            state.activeCategory().get()
        )
            .id("settings-nav")
            .frameless(true)
            .itemHeight(compact ? 38f : 42f)
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f);

        ScrollArea navScroll = Ui.scrollArea()
            .id("settings-nav-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(navRail);

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        EditorialButton themeButton = Ui.editorialButton(initialThemeTip)
            .id("settings-theme-toggle")
            .variant(EditorialButton.Variant.MINIMAL_ICON)
            .icon(initialDark ? IconId.THEME_LIGHT : IconId.THEME_DARK)
            .tooltip(initialThemeTip)
            .size(36f, 36f)
            .iconSize(17f)
            .shrink(0f)
            .onClick(state::invokeToggleTheme);

        Box leftFooter = Ui.row()
            .id("settings-left-footer")
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                themeButton,
                Ui.label("ESC · CTRL+F")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(10.5f)
                    .color(t -> t.isHighContrast() ? t.muted() : t.semantics().editorialMeta())
            );

        Box leftRail = Ui.column()
            .id("settings-left-rail")
            .absolute()
            .left(leftPad)
            .top(topPad)
            .bottom(bottomPad)
            .width(colW)
            .gap(compact ? 9f : 12f)
            .children(
                titleRow,
                metaHeader,
                globalSearch,
                navTopRule,
                navScroll,
                leftFooter
            );

        // --- 6. Visibility, Search, and Live Control Sync Coordinator ---
        SettingsCategory[] lastRenderedCategory = {state.activeCategory().get()};
        String[] lastRenderedControlsTab = {state.controlsSubTab().get()};

        Runnable syncVisibility = () -> {
            String rawQuery = state.searchQuery().get().trim();
            String query = rawQuery.toLowerCase(Locale.ROOT);
            boolean searching = !query.isEmpty();
            SettingsCategory activeCat = state.activeCategory().get();

            // Restart banner state
            boolean showRestart = state.restartRequired().get();
            restartBanner.message(state.restartBannerText().get());
            restartBanner.visible(showRestart);
            restartBannerWrap.visible(showRestart);

            // Keybind category selector and reset state
            String activeKbCat = state.keybindCategoryFilter().get();
            keybindCategoryCombo.select(activeKbCat);
            resetAllKeybindsBtn.enabled(state.hasAnyModifiedKeybind());

            int conflicts = Math.max(0, lastConflictCount[0]);
            if (lastConflictCount[0] < 0 || activeCat == SettingsCategory.CONTROLS || searching) {
                conflicts = state.conflictCount();
                if (conflicts != lastConflictCount[0]) {
                    lastConflictCount[0] = conflicts;
                    navRail.items(buildNavItems(strings, conflicts));
                    navRail.select(activeCat);
                    controlsTabs.tabs(buildControlsTabs(strings, conflicts));
                    controlsTabs.select(state.controlsSubTab().get());
                }
            }

            if (searching) {
                controlsTabs.visible(false);
                stageHeaderRule.visible(true);
                keybindToolbar.visible(false);
                keybindConflictBar.visible(false);
                languageFilterInput.visible(false);

                int totalMatches = 0;

                // Regular setting items across ALL categories
                int itemGroupMatches = 0;
                for (ItemGroupEntry group : itemGroups) {
                    int groupMatches = 0;
                    String catLabel = strings.categoryLabel(group.category());
                    boolean categoryMatches = catLabel.toLowerCase(Locale.ROOT).contains(query);
                    for (IndexedItemRow row : group.rows()) {
                        boolean match = categoryMatches || row.model().matchesQuery(query);
                        row.row().visible(match);
                        row.row().highlighted(match);
                        if (match) {
                            groupMatches++;
                            totalMatches++;
                        }
                    }
                    group.section().categoryTag(catLabel);
                    group.section().visible(groupMatches > 0);
                    if (groupMatches > 0) {
                        itemGroupMatches++;
                    }
                }
                itemsContainer.visible(itemGroupMatches > 0);

                // Keybinds across all keybind categories
                int keybindMatches = 0;
                for (KeybindGroupEntry group : keybindGroups) {
                    int groupMatches = 0;
                    for (IndexedKeybindRow row : group.rows()) {
                        boolean match = row.model().matchesQuery(query);
                        row.row().visible(match);
                        row.row().highlighted(match);
                        if (match) {
                            groupMatches++;
                            keybindMatches++;
                            totalMatches++;
                        }
                    }
                    group.section().categoryTag(strings.categoryLabel(SettingsCategory.CONTROLS));
                    group.section().visible(groupMatches > 0);
                }
                keybindsContainer.visible(keybindMatches > 0);

                // Languages
                int languageMatches = 0;
                for (IndexedLanguageRow row : languageRows) {
                    boolean match = row.model().matchesQuery(query);
                    row.node().visible(match);
                    row.node().highlighted(match);
                    if (match) {
                        languageMatches++;
                        totalMatches++;
                    }
                }
                languageSection.categoryTag(strings.categoryLabel(SettingsCategory.LANGUAGE));
                languageSection.visible(languageMatches > 0);

                stageEyebrow.text(formatStageEyebrow(strings.title(), "SEARCH"));
                sectionHeaderTitle.text(strings.searchResultsTitle());
                sectionHeaderSubtitle.text(strings.formatSearchResultsSubtitle(totalMatches));
                sectionHeaderSubtitle.visible(true);
                searchEmpty.visible(totalMatches == 0);
            } else {
                searchEmpty.visible(false);
                stageEyebrow.text(formatStageEyebrow(strings.title(), categoryMetaHint(activeCat)));
                sectionHeaderTitle.text(strings.categoryLabel(activeCat));
                String sub = strings.categorySubtitle(activeCat);
                sectionHeaderSubtitle.text(sub);
                sectionHeaderSubtitle.visible(!sub.isBlank());

                boolean isControls = activeCat == SettingsCategory.CONTROLS;
                boolean showKeybindsTab = isControls
                    && SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS.equals(state.controlsSubTab().get());
                controlsTabs.visible(isControls);
                stageHeaderRule.visible(!isControls);

                // Regular setting items for active category (hidden when viewing Key Binds sub-tab)
                int visibleGroups = 0;
                for (ItemGroupEntry group : itemGroups) {
                    boolean showGroup = group.category() == activeCat && !showKeybindsTab;
                    for (IndexedItemRow row : group.rows()) {
                        row.row().visible(showGroup);
                        row.row().highlighted(false);
                    }
                    group.section().categoryTag(null);
                    group.section().visible(showGroup);
                    if (showGroup) {
                        visibleGroups++;
                    }
                }
                itemsContainer.visible(visibleGroups > 0);

                // Keybinds section
                keybindsContainer.visible(showKeybindsTab);
                if (showKeybindsTab) {
                    keybindToolbar.visible(true);
                    keybindConflictBar.message(strings.formatKeybindConflictsMessage(conflicts));
                    keybindConflictBar.visible(conflicts > 0);
                    boolean showAllKb = SettingsWorkbenchState.KEYBIND_CATEGORY_ALL.equals(activeKbCat);
                    String kbFilter = state.keybindFilterQuery().get().trim().toLowerCase(Locale.ROOT);
                    int visibleKeybinds = 0;
                    for (KeybindGroupEntry group : keybindGroups) {
                        boolean catMatch = showAllKb || group.categoryId().equals(activeKbCat);
                        int groupVisible = 0;
                        for (IndexedKeybindRow row : group.rows()) {
                            boolean match = catMatch && (kbFilter.isEmpty() || row.model().matchesQuery(kbFilter));
                            row.row().visible(match);
                            row.row().highlighted(!kbFilter.isEmpty() && match);
                            if (match) {
                                groupVisible++;
                                visibleKeybinds++;
                            }
                        }
                        group.section().categoryTag(null);
                        group.section().visible(groupVisible > 0);
                    }
                    searchEmpty.visible(visibleKeybinds == 0 && !kbFilter.isEmpty());
                }

                // Language section
                boolean isLanguage = activeCat == SettingsCategory.LANGUAGE;
                languageSection.categoryTag(null);
                languageSection.visible(isLanguage && !languageRows.isEmpty());
                languageFilterInput.visible(isLanguage);
                if (isLanguage) {
                    String langFilter = state.languageFilterQuery().get().trim().toLowerCase(Locale.ROOT);
                    for (IndexedLanguageRow row : languageRows) {
                        boolean match = row.model().matchesQuery(langFilter);
                        row.node().visible(match);
                        row.node().highlighted(false);
                    }
                }

                String activeSubTab = state.controlsSubTab().get();
                boolean categoryChanged = activeCat != lastRenderedCategory[0];
                boolean controlsTabChanged = isControls && !Objects.equals(activeSubTab, lastRenderedControlsTab[0]);
                lastRenderedCategory[0] = activeCat;
                lastRenderedControlsTab[0] = activeSubTab;
                if (categoryChanged || controlsTabChanged) {
                    playPageSwitchTransition(root, stageHeader, contentColumn);
                }
            }
        };
        syncVisibilityRef[0] = syncVisibility;

        // --- 7. Wire Search Clear, NavRail Selection, and Live Sync ---
        searchEmpty.action(strings.clearSearchLabel(), () -> {
            globalSearch.clear();
            state.searchQuery().set("");
            keybindFilterInput.clear();
            state.keybindFilterQuery().set("");
            contentScroll.setScrollY(0f);
            syncVisibility.run();
        });

        navRail.onSelect(cat -> {
            state.activeCategory().set(cat);
            if (!state.searchQuery().get().isEmpty()) {
                globalSearch.clear();
                state.searchQuery().set("");
            }
            contentScroll.setScrollY(0f);
            syncVisibility.run();
            List<NavRail.Item<SettingsCategory>> navItems = navRail.items();
            for (int i = 0; i < navItems.size() && i < navRail.children().size(); i++) {
                if (navItems.get(i).id() == cat) {
                    navScroll.scrollIntoView(navRail.children().get(i));
                    break;
                }
            }
        });

        Runnable syncAllControls = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                for (Runnable syncer : controlSyncers) {
                    syncer.run();
                }
                boolean dark = state.themeMode().get() == ThemeMode.DARK;
                String tip = dark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
                EditorialHeader.syncThemeToggle(themeButton, dark, tip);
                syncVisibility.run();
            } finally {
                syncing[0] = false;
            }
        };
        state.setViewSyncCallback(syncAllControls);

        syncAllControls.run();

        return root.children(backdrop, leftRail, stageWrapper);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("settings-backdrop"), snap);
        UiNode<?> leftRail = root.findById("settings-left-rail");
        UiNode<?> stagePane = root.findById("settings-stage-pane");
        UiNode<?> stageHeader = root.findById("settings-stage-header");
        UiNode<?> contentColumn = root.findById("settings-content-column");
        if (snap) {
            motion.clear();
            snapToIdentity(leftRail);
            snapToIdentity(stagePane);
            snapToIdentity(stageHeader);
            snapToIdentity(contentColumn);
            return;
        }
        // Left rail stays softly anchored on Title Screen's axis while borderless Settings
        // details float gently upward into place as the progressive blur unfolds full-screen.
        motion.animateEntrance(leftRail, -6f, 0f, 0.22f, 0.000f);
        motion.animateEntrance(stagePane, 0f, 16f, 0.30f, 0.075f);
    }

    private static void playPageSwitchTransition(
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

    private static String categoryMetaHint(SettingsCategory category) {
        return switch (category) {
            case VIDEO -> "DISPLAY";
            case AUDIO -> "AUDIO";
            case CONTROLS -> "INPUT";
            case LANGUAGE -> "LOCALE";
            case ACCESSIBILITY -> "ACCESS";
            case CHAT -> "SOCIAL";
            case ONLINE_SKIN -> "PROFILE";
            case APPEARANCE -> "RODEL";
        };
    }

    private static SettingRow buildSettingRow(
        SettingItemModel model,
        SettingsWorkbenchState state,
        SettingsStrings strings,
        boolean compact,
        boolean[] syncing,
        List<Runnable> controlSyncers
    ) {
        SettingRow row = Ui.settingRow(model.title(), model.description())
            .id("setting-row-" + sanitizeId(model.id()))
            .icon(model.icon())
            .cardStyle(true);

        String badgeText = model.badgeText();
        if (badgeText != null && !badgeText.isBlank()) {
            row.badge(badgeText, Badge.Tone.INFO);
        }

        boolean initialEnabled = state.isItemEnabled(model);
        String ctrlId = "setting-ctrl-" + sanitizeId(model.id());

        switch (model) {
            case SettingItemModel.ToggleItem toggle -> {
                ToggleSwitch sw = Ui.toggle(Boolean.TRUE.equals(toggle.getter().get()))
                    .id(ctrlId)
                    .stateLabels(strings.toggleOn(), strings.toggleOff())
                    .enabled(initialEnabled)
                    .onChange(val -> {
                        if (!syncing[0]) {
                            toggle.setter().accept(val);
                            state.syncView();
                        }
                    });
                controlSyncers.add(() -> {
                    sw.checked(Boolean.TRUE.equals(toggle.getter().get()));
                    sw.enabled(state.isItemEnabled(toggle));
                });
                row.control(sw);
            }
            case SettingItemModel.SegmentedItem seg -> {
                List<SegmentedControl.Item<String>> segItems = new ArrayList<>(seg.choices().size());
                for (SettingItemModel.OptionChoice choice : seg.choices()) {
                    segItems.add(new SegmentedControl.Item<>(
                        choice.id(),
                        choice.label(),
                        choice.icon(),
                        choice.enabled(),
                        choice.tooltip()
                    ));
                }
                SegmentedControl<String> ctrl = Ui.segmented(segItems, seg.getter().get())
                    .id(ctrlId)
                    .enabled(initialEnabled)
                    .onChange(val -> {
                        if (!syncing[0]) {
                            seg.setter().accept(val);
                            state.syncView();
                        }
                    });
                controlSyncers.add(() -> {
                    ctrl.select(seg.getter().get());
                    ctrl.enabled(state.isItemEnabled(seg));
                });
                row.control(ctrl);
            }
            case SettingItemModel.ComboItem combo -> {
                List<ComboBox.Item<String>> comboItems = new ArrayList<>(combo.choices().size());
                for (SettingItemModel.OptionChoice choice : combo.choices()) {
                    comboItems.add(new ComboBox.Item<>(
                        choice.id(),
                        choice.label(),
                        choice.subtitle(),
                        choice.icon(),
                        choice.enabled()
                    ));
                }
                ComboBox<String> ctrl = Ui.comboBox(comboItems, combo.getter().get())
                    .id(ctrlId)
                    .searchable(combo.searchable())
                    .searchPlaceholder(strings.comboFilterPlaceholder())
                    .width(compact ? 188f : 236f)
                    .enabled(initialEnabled)
                    .onChange(val -> {
                        if (!syncing[0]) {
                            combo.setter().accept(val);
                            state.syncView();
                        }
                    });
                controlSyncers.add(() -> {
                    ctrl.select(combo.getter().get());
                    ctrl.enabled(state.isItemEnabled(combo));
                });
                row.control(ctrl);
            }
            case SettingItemModel.SliderItem slider -> {
                Slider ctrl = Ui.slider(slider.getter().getAsDouble())
                    .id(ctrlId)
                    .range(slider.min(), slider.max())
                    .step(slider.step())
                    .snapToStep(slider.snapToStep())
                    .valueFormatter(slider.formatter())
                    .width(compact ? 196f : 248f)
                    .enabled(initialEnabled)
                    .onChange(val -> {
                        if (!syncing[0]) {
                            slider.setter().accept(val);
                            state.syncView();
                        }
                    });
                Double defVal = slider.defaultValue();
                if (defVal != null) {
                    ctrl.defaultValue(defVal);
                }
                controlSyncers.add(() -> {
                    ctrl.value(slider.getter().getAsDouble());
                    ctrl.enabled(state.isItemEnabled(slider));
                });
                row.control(ctrl);
            }
            case SettingItemModel.ActionItem action -> {
                BevelButton btn = (action.accent() ? Ui.accentButton(action.buttonLabel()) : Ui.button(action.buttonLabel()))
                    .id(ctrlId)
                    .fontSize(13f)
                    .height(34f)
                    .horizontalPadding(14f)
                    .enabled(initialEnabled)
                    .onClick(() -> {
                        action.onInvoke().run();
                        state.syncView();
                    });
                controlSyncers.add(() -> btn.enabled(state.isItemEnabled(action)));
                row.control(btn);
            }
        }

        return row;
    }

    private static List<NavRail.Item<SettingsCategory>> buildNavItems(SettingsStrings strings, int conflictCount) {
        List<NavRail.Item<SettingsCategory>> items = new ArrayList<>(SettingsCategory.values().length);
        for (SettingsCategory cat : SettingsCategory.values()) {
            if (cat == SettingsCategory.CONTROLS && conflictCount > 0) {
                items.add(NavRail.Item.of(
                    cat,
                    strings.categoryLabel(cat),
                    cat.icon(),
                    null,
                    String.valueOf(conflictCount),
                    Badge.Tone.CRITICAL
                ));
            } else {
                items.add(NavRail.Item.of(
                    cat,
                    strings.categoryLabel(cat),
                    cat.icon(),
                    categoryMetaHint(cat),
                    null,
                    Badge.Tone.NEUTRAL
                ));
            }
        }
        return items;
    }

    private static List<TabStrip.Tab<String>> buildControlsTabs(SettingsStrings strings, int conflictCount) {
        String conflictBadge = conflictCount > 0 ? String.valueOf(conflictCount) : null;
        return List.of(
            TabStrip.Tab.of(
                SettingsWorkbenchState.CONTROLS_TAB_GENERAL,
                strings.controlsTabGeneral(),
                IconId.SLIDERS
            ),
            new TabStrip.Tab<>(
                SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS,
                strings.controlsTabKeybinds(),
                IconId.KEYBOARD,
                conflictBadge,
                true
            )
        );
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

    private record GroupKey(SettingsCategory category, String groupTitle) {}

    private record IndexedItemRow(SettingItemModel model, SettingRow row) {}

    private record ItemGroupEntry(SettingsCategory category, EditorialSection section, List<IndexedItemRow> rows) {}

    private record IndexedKeybindRow(KeybindEntryModel model, SettingRow row, KeybindRecorder recorder) {}

    private record KeybindGroupEntry(String categoryId, EditorialSection section, List<IndexedKeybindRow> rows) {}

    private record IndexedLanguageRow(LanguageEntryModel model, LanguageRowNode node) {}

    /**
     * De-boxed editorial section floating directly over the expanded progressive blur:
     * tracked bold section header + delicate 1px horizontal rule + hairline-separated rows
     * with zero enclosing cards or box borders.
     */
    private static final class EditorialSection extends UiNode<EditorialSection> {
        private final Label titleLabel;
        private final Label subtitleLabel;
        private final Label categoryTagLabel;
        private final Box headerActionSlot;
        private final Box rowsContainer;

        private EditorialSection(String title) {
            column();
            widthPercent(1f);
            shrink(0f);

            String displayTitle = title != null ? title.trim().toUpperCase(Locale.ROOT) : "";
            this.titleLabel = new Label(displayTitle)
                .fontRole(FontRole.UI_BOLD)
                .fontSize(11.5f)
                .color(UiTheme::muted)
                .widthPercent(1f);
            this.subtitleLabel = new Label("")
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(12f)
                .color(UiTheme::quiet)
                .widthPercent(1f);
            this.subtitleLabel.visible(false);

            this.categoryTagLabel = new Label("")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(10.5f)
                .color(UiTheme::quiet)
                .shrink(0f);
            this.categoryTagLabel.visible(false);

            this.headerActionSlot = new Box().row().alignItems(FlexAlign.CENTER).shrink(0f);
            this.headerActionSlot.visible(false);

            Box headerText = new Box()
                .column()
                .grow(1f)
                .minWidth(0f)
                .gap(2f)
                .children(titleLabel, subtitleLabel);

            Box rightCluster = new Box()
                .row()
                .alignItems(FlexAlign.CENTER)
                .shrink(0f)
                .gap(10f)
                .children(categoryTagLabel, headerActionSlot);

            Box headerRow = new Box()
                .row()
                .widthPercent(1f)
                .padding(0f, 0f, 0f, 8f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.SPACE_BETWEEN)
                .children(headerText, rightCluster);

            this.rowsContainer = new Box()
                .column()
                .widthPercent(1f)
                .gap(6f);

            add(headerRow);
            add(rowsContainer);
        }

        private EditorialSection subtitle(@Nullable String subtitle) {
            String text = subtitle != null ? subtitle : "";
            subtitleLabel.text(text);
            subtitleLabel.visible(!text.isBlank());
            return this;
        }

        private EditorialSection categoryTag(@Nullable String categoryTag) {
            String text = categoryTag != null ? categoryTag.trim().toUpperCase(Locale.ROOT) : "";
            categoryTagLabel.text(text);
            categoryTagLabel.visible(!text.isBlank());
            return this;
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
     * Interactive language list row honoring strict Fluent Selection Indicator discipline:
     * the 3px vertical left pill and checkmark render strictly on the active selected language,
     * while hover and search matches apply subtle surface tints only.
     */
    private static final class LanguageRowNode extends UiNode<LanguageRowNode> {
        private final LanguageEntryModel model;
        private final SettingsWorkbenchState state;
        private final String activeBadgeText;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private boolean highlighted;

        private LanguageRowNode(
            LanguageEntryModel model,
            SettingsWorkbenchState state,
            String activeBadgeText
        ) {
            this.model = model;
            this.state = state;
            this.activeBadgeText = activeBadgeText;
            widthPercent(1f);
            height(48f);
            shrink(0f);
        }

        private void highlighted(boolean highlighted) {
            this.highlighted = highlighted;
        }

        private boolean isSelected() {
            return Objects.equals(state.selectedLanguageCode().get(), model.code());
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button == 0 && inside) {
                state.invokeSelectLanguage(model.code());
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                state.invokeSelectLanguage(model.code());
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            boolean selected = isSelected();
            float hT = hoverAnim.value();
            Rect r = bounds();

            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = selected ? theme.selectionSurface() : ((isHovered() || highlighted) ? theme.surfaceHover() : theme.surface());
                border = selected ? theme.focus() : theme.edge();
            } else if (selected) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.56f : 0.54f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.68f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.44f : 0.46f);
            } else if (highlighted) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), 0.46f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.58f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), 0.40f);
            } else {
                int restFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surface(), 0.52f)
                    : ColorUtil.withAlpha(theme.surface(), 0.38f);
                int hoverFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.78f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.54f);
                fill = ColorUtil.lerp(restFill, hoverFill, hT);
                int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.22f : 0.20f);
                int hoverBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.46f : 0.44f);
                border = ColorUtil.lerp(restBorder, hoverBorder, hT);
            }

            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (isWithinRevealRange(ctx, 74f)) {
                int revealBorder = theme.isLight()
                    ? ColorUtil.withAlpha(theme.primary(), 0.58f)
                    : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), 0.76f);
                int revealFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.primary(), hT * 0.075f)
                    : ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.13f);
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

            // Strict Fluent Selection Indicator: 3px vertical left pill ONLY when selected == true.
            if (selected) {
                float barH = Math.max(16f, r.height() * 0.50f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillColor = theme.isHighContrast() ? theme.focus() : theme.semantics().selectionIndicator();
                canvas.surface(indicator, 0f, pillColor, pillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float cy = r.y() + r.height() * 0.5f;
            float leftX = r.x() + 12f;
            float rightLimit = r.right() - 12f;

            if (selected) {
                float checkSize = 16f;
                int checkColor = theme.isHighContrast() ? theme.selectionInk() : theme.primary();
                canvas.icon(IconId.CHECK, rightLimit - checkSize, cy - checkSize * 0.5f, checkSize, checkColor);
                rightLimit -= checkSize + 10f;

                if (!activeBadgeText.isBlank()) {
                    float bFont = 10.5f;
                    float bw = ctx.textMeasurer().measureWidth(activeBadgeText, FontRole.UI_SEMIBOLD, bFont) + 12f;
                    float bh = 18f;
                    Rect badgeRect = new Rect(rightLimit - bw, cy - bh * 0.5f, bw, bh);
                    int bBg = theme.isHighContrast()
                        ? theme.surface()
                        : ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.14f : 0.18f);
                    int bInk = theme.isHighContrast()
                        ? theme.selectionInk()
                        : (theme.isLight() ? theme.primary() : theme.primaryHighlight());
                    canvas.surface(badgeRect, 0f, bBg, bBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    float blh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, bFont);
                    canvas.text(
                        activeBadgeText,
                        badgeRect.x(),
                        badgeRect.y() + (bh - blh) * 0.5f,
                        bw,
                        FontRole.UI_SEMIBOLD,
                        bFont,
                        bInk,
                        DrawCommand.TextAlign.CENTER,
                        false
                    );
                    rightLimit = badgeRect.x() - 10f;
                }
            }

            // Locale code subtle tag on the right
            float codeFont = 11.5f;
            float codeW = ctx.textMeasurer().measureWidth(model.code(), FontRole.UI_REGULAR, codeFont);
            float codeLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, codeFont);
            int codeInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.quiet();
            canvas.text(
                model.code(),
                rightLimit - codeW,
                cy - codeLineH * 0.5f,
                codeW + 2f,
                FontRole.UI_REGULAR,
                codeFont,
                codeInk,
                DrawCommand.TextAlign.RIGHT,
                false
            );
            rightLimit -= codeW + 14f;

            // Primary native language name + region subtitle
            FontRole nameRole = selected ? FontRole.UI_BOLD : FontRole.UI_SEMIBOLD;
            float nameFont = 13.5f;
            float nameLineH = ctx.textMeasurer().lineHeight(nameRole, nameFont);
            int nameInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.ink();
            String subtitle = model.region();
            float textMaxW = Math.max(0f, rightLimit - leftX);

            float nameW = ctx.textMeasurer().measureWidth(model.name(), nameRole, nameFont);
            boolean nameTruncated = nameW > textMaxW + 0.5f;
            boolean subTruncated = false;

            if (subtitle.isBlank()) {
                canvas.text(
                    model.name(),
                    leftX,
                    cy - nameLineH * 0.5f,
                    textMaxW,
                    nameRole,
                    nameFont,
                    nameInk,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            } else {
                float subFont = 11.5f;
                float subLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, subFont);
                float subW = ctx.textMeasurer().measureWidth(subtitle, FontRole.UI_REGULAR, subFont);
                subTruncated = subW > textMaxW + 0.5f;
                float totalH = nameLineH + 2f + subLineH;
                float topY = cy - totalH * 0.5f;
                int subInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted();
                canvas.text(
                    model.name(),
                    leftX,
                    topY,
                    textMaxW,
                    nameRole,
                    nameFont,
                    nameInk,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                canvas.text(
                    subtitle,
                    leftX,
                    topY + nameLineH + 2f,
                    textMaxW,
                    FontRole.UI_REGULAR,
                    subFont,
                    subInk,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 2f, 2f);
            }

            if ((isHovered() || (isFocused() && ctx.focusVisible())) && (nameTruncated || subTruncated)) {
                String full = subtitle.isBlank() ? model.name() : (model.name() + " · " + subtitle);
                if (!full.isBlank()) {
                    ctx.requestTooltip(new TooltipRequest(full, transformedBounds()));
                }
            }
        }
    }
}

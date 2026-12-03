package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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
import io.github.richasy.rodel.ui.core.widget.IconView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Declarative Unified Settings Workbench view replacing vanilla Minecraft's fragmented modal
 * option grids with a cohesive desktop navigation rail, live cross-category search, authentic
 * desktop controls (ToggleSwitch, SegmentedControl, ComboBox, Slider, KeybindRecorder), and
 * instant-apply reactivity.
 */
public final class SettingsWorkbenchView {
    private SettingsWorkbenchView() {}

    public static Box compose(SettingsWorkbenchState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 960f;
        float outerH = compact ? 16f : 28f;
        SettingsStrings strings = state.strings();

        Box root = Ui.box()
            .id("settings-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.leftRail()
            .id("settings-backdrop");

        List<Runnable> controlSyncers = new ArrayList<>();
        boolean[] syncing = {false};

        // --- 1. Group setting items by (category, groupTitle) in stable insertion order ---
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
            .gap(18f);

        for (Map.Entry<GroupKey, List<SettingItemModel>> entry : groupedModels.entrySet()) {
            GroupKey key = entry.getKey();
            SettingGroupCard card = Ui.settingGroup(key.groupTitle())
                .id("settings-group-" + sanitizeId(key.category().name() + "-" + key.groupTitle()));
            List<IndexedItemRow> rows = new ArrayList<>();

            for (SettingItemModel model : entry.getValue()) {
                SettingRow row = buildSettingRow(model, state, strings, compact, syncing, controlSyncers);
                card.row(row);
                rows.add(new IndexedItemRow(model, row));
            }

            itemsContainer.add(card);
            itemGroups.add(new ItemGroupEntry(key.category(), card, rows));
        }

        // --- 2. Key Binds section (filter bar, conflict banner, grouped KeybindRecorder cards) ---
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
            .leadingIcon(IconId.RESET)
            .fontSize(12.5f)
            .height(32f)
            .horizontalPadding(12f)
            .enabled(state.hasAnyModifiedKeybind())
            .onClick(state::invokeResetAllKeybinds);

        Box keybindFilterPills = Ui.row()
            .id("settings-keybind-filter-pills")
            .grow(1f)
            .minWidth(0f)
            .gap(6f)
            .wrap()
            .alignItems(FlexAlign.CENTER);

        Map<String, BevelButton> keybindFilterButtons = new LinkedHashMap<>();
        Runnable[] syncVisibilityRef = new Runnable[1];

        BevelButton allCatBtn = createFilterPill(
            SettingsWorkbenchState.KEYBIND_CATEGORY_ALL,
            strings.keybindAllCategories(),
            state,
            () -> {
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            }
        );
        keybindFilterButtons.put(SettingsWorkbenchState.KEYBIND_CATEGORY_ALL, allCatBtn);
        keybindFilterPills.add(allCatBtn);

        for (Map.Entry<String, String> cat : keybindCategories.entrySet()) {
            BevelButton pill = createFilterPill(
                cat.getKey(),
                cat.getValue(),
                state,
                () -> {
                    if (syncVisibilityRef[0] != null) {
                        syncVisibilityRef[0].run();
                    }
                }
            );
            keybindFilterButtons.put(cat.getKey(), pill);
            keybindFilterPills.add(pill);
        }

        Box keybindToolbar = Ui.row()
            .id("settings-keybind-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(keybindFilterPills, resetAllKeybindsBtn);

        List<KeybindGroupEntry> keybindGroups = new ArrayList<>();
        Box keybindsContainer = Ui.column()
            .id("settings-keybinds-container")
            .widthPercent(1f)
            .shrink(0f)
            .gap(18f)
            .children(keybindConflictBar, keybindToolbar);

        for (Map.Entry<String, List<KeybindEntryModel>> entry : groupedKeybinds.entrySet()) {
            String catId = entry.getKey();
            String catLabel = keybindCategories.getOrDefault(catId, catId);
            SettingGroupCard card = Ui.settingGroup(catLabel)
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
                    .icon(IconId.KEYBOARD)
                    .control(recorder);

                controlSyncers.add(() -> {
                    recorder.bindingLabel(kb.bindingLabel().get());
                    recorder.modified(!kb.isDefault().getAsBoolean());
                    recorder.conflict(kb.hasConflict().getAsBoolean(), kb.conflictTooltip().get());
                });

                card.row(row);
                rows.add(new IndexedKeybindRow(kb, row, recorder));
            }

            keybindsContainer.add(card);
            keybindGroups.add(new KeybindGroupEntry(catId, card, rows));
        }

        // --- 3. Language section (inline filterable list with Fluent Selection Indicator) ---
        TextInput languageFilterInput = Ui.searchBox(strings.languageFilterPlaceholder())
            .id("settings-language-filter")
            .text(state.languageFilterQuery().get())
            .width(compact ? 168f : 224f)
            .onChange(q -> {
                state.languageFilterQuery().set(q);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        SettingGroupCard languageCard = Ui.settingGroup(strings.languageCardTitle())
            .id("settings-language-card")
            .subtitle(strings.languageCardSubtitle())
            .headerAction(languageFilterInput);

        List<IndexedLanguageRow> languageRows = new ArrayList<>();
        for (LanguageEntryModel lang : state.languages()) {
            LanguageRowNode rowNode = new LanguageRowNode(lang, state, strings.languageActiveBadge());
            rowNode.id("language-row-" + sanitizeId(lang.code()));
            languageCard.row(rowNode);
            languageRows.add(new IndexedLanguageRow(lang, rowNode));
        }

        // --- 4. Top-of-content Editorial Category Header, Restart InfoBar, Controls TabStrip, EmptyState ---
        IconView sectionHeaderIcon = Ui.icon(state.activeCategory().get().icon())
            .id("settings-section-icon")
            .iconSize(22f)
            .shrink(0f)
            .color(UiTheme::primary);
        Label sectionHeaderTitle = Ui.label(strings.categoryLabel(state.activeCategory().get()))
            .id("settings-section-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(22f)
            .widthPercent(1f);
        Label sectionHeaderSubtitle = Ui.label(strings.categorySubtitle(state.activeCategory().get()))
            .id("settings-section-subtitle")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(13f)
            .widthPercent(1f)
            .muted();
        Box sectionHeader = Ui.row()
            .id("settings-section-header")
            .widthPercent(1f)
            .shrink(0f)
            .padding(2f, 2f, 2f, 4f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                sectionHeaderIcon,
                Ui.column().grow(1f).minWidth(0f).gap(3f).children(sectionHeaderTitle, sectionHeaderSubtitle)
            );

        InfoBar restartBanner = Ui.infoBar(
            InfoBar.Tone.WARNING,
            strings.restartRequiredTitle(),
            state.restartBannerText().get()
        )
            .id("settings-restart-banner")
            .closable(false);
        restartBanner.visible(state.restartRequired().get());

        TabStrip<String> controlsTabs = Ui.tabStrip(
            buildControlsTabs(strings, state.conflictCount()),
            state.controlsSubTab().get()
        )
            .id("settings-controls-tabs")
            .onSelect(tab -> {
                state.controlsSubTab().set(tab);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        EmptyState searchEmpty = Ui.emptyState(
            IconId.SEARCH,
            strings.noResultsTitle(),
            strings.noResultsDescription()
        ).id("settings-search-empty");
        searchEmpty.visible(false);

        // --- 5. Frameless Gliding Navigation Rail + Breathing ScrollArea ---
        int[] lastConflictCount = {state.conflictCount()};
        NavRail<SettingsCategory> navRail = Ui.navRail(
            buildNavItems(strings, lastConflictCount[0]),
            state.activeCategory().get()
        )
            .id("settings-nav")
            .frameless(true)
            .width(compact ? 196f : 236f)
            .padding(4f, 12f, 4f, 16f)
            .heightPercent(1f);

        Box contentColumn = Ui.column()
            .id("settings-content-column")
            .widthPercent(1f)
            .maxWidth(960f)
            .shrink(0f)
            .gap(18f)
            .children(
                sectionHeader,
                restartBanner,
                controlsTabs,
                itemsContainer,
                keybindsContainer,
                languageCard,
                searchEmpty
            );

        Box scrollWrapper = Ui.column()
            .id("settings-scroll-wrapper")
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(0f, 12f, compact ? 4f : 12f, 28f)
            .children(contentColumn);

        ScrollArea contentScroll = Ui.scrollArea()
            .id("settings-scroll")
            .grow(1f)
            .minWidth(0f)
            .heightPercent(1f)
            .children(scrollWrapper);

        // --- 6. Frameless Floating Editorial Header Controls ---
        TextInput globalSearch = Ui.searchBox(strings.searchPlaceholder())
            .id("settings-search")
            .frosted(true)
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 220f : 310f)
            .onChange(q -> {
                state.searchQuery().set(q);
                contentScroll.setScrollY(0f);
                if (syncVisibilityRef[0] != null) {
                    syncVisibilityRef[0].run();
                }
            });

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        EditorialButton themeButton = EditorialHeader.createThemeToggle(
            "settings-theme-toggle",
            initialDark,
            initialThemeTip,
            state::invokeToggleTheme
        );

        Box headerBar = EditorialHeader.builder(strings.title())
            .id("settings-header")
            .eyebrow(strings.categoryLabel(state.activeCategory().get()))
            .eyebrowId("settings-eyebrow")
            .titleId("settings-title")
            .badge(
                Ui.badge(state.activeGraphicsBackend().get(), Badge.Tone.INFO)
                    .id("settings-backend-badge")
                    .icon(IconId.DISPLAY)
            )
            .compact(compact)
            .horizontalPadding(0f)
            .backButton("settings-back", strings.backLabel(), state::invokeBack)
            .rightContent(globalSearch, themeButton)
            .build();
        Label headerEyebrow = headerBar.findById("settings-eyebrow") instanceof Label l ? l : null;

        // --- 7. Visibility, Search, and Live Control Sync Coordinator ---
        Runnable syncVisibility = () -> {
            String rawQuery = state.searchQuery().get().trim();
            String query = rawQuery.toLowerCase(Locale.ROOT);
            boolean searching = !query.isEmpty();
            SettingsCategory activeCat = state.activeCategory().get();

            if (headerEyebrow != null) {
                headerEyebrow.text(
                    (searching ? strings.searchResultsTitle() : strings.categoryLabel(activeCat))
                        .toUpperCase(Locale.ROOT)
                );
            }

            // Restart banner state
            restartBanner.message(state.restartBannerText().get());
            restartBanner.visible(state.restartRequired().get());

            // Keybind filter pills active styling
            String activeKbCat = state.keybindCategoryFilter().get();
            for (Map.Entry<String, BevelButton> e : keybindFilterButtons.entrySet()) {
                e.getValue().role(e.getKey().equals(activeKbCat) ? BevelButton.Role.ACCENT : BevelButton.Role.SUBTLE);
            }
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
                    group.card().subtitle(catLabel);
                    group.card().visible(groupMatches > 0);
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
                    group.card().subtitle(strings.categoryLabel(SettingsCategory.CONTROLS));
                    group.card().visible(groupMatches > 0);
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
                languageCard.visible(languageMatches > 0);

                sectionHeaderIcon.icon(IconId.SEARCH);
                sectionHeaderTitle.text(strings.searchResultsTitle());
                sectionHeaderSubtitle.text(strings.formatSearchResultsSubtitle(totalMatches));
                sectionHeaderSubtitle.visible(true);
                searchEmpty.visible(totalMatches == 0);
            } else {
                searchEmpty.visible(false);
                sectionHeaderIcon.icon(activeCat.icon());
                sectionHeaderTitle.text(strings.categoryLabel(activeCat));
                String sub = strings.categorySubtitle(activeCat);
                sectionHeaderSubtitle.text(sub);
                sectionHeaderSubtitle.visible(!sub.isBlank());

                boolean isControls = activeCat == SettingsCategory.CONTROLS;
                boolean showKeybindsTab = isControls
                    && SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS.equals(state.controlsSubTab().get());
                controlsTabs.visible(isControls);

                // Regular setting items for active category (hidden when viewing Key Binds sub-tab)
                int visibleGroups = 0;
                for (ItemGroupEntry group : itemGroups) {
                    boolean showGroup = group.category() == activeCat && !showKeybindsTab;
                    for (IndexedItemRow row : group.rows()) {
                        row.row().visible(showGroup);
                        row.row().highlighted(false);
                    }
                    group.card().subtitle(null);
                    group.card().visible(showGroup);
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
                    for (KeybindGroupEntry group : keybindGroups) {
                        boolean showGroup = showAllKb || group.categoryId().equals(activeKbCat);
                        for (IndexedKeybindRow row : group.rows()) {
                            row.row().visible(showGroup);
                            row.row().highlighted(false);
                        }
                        group.card().subtitle(null);
                        group.card().visible(showGroup);
                    }
                }

                // Language section
                boolean isLanguage = activeCat == SettingsCategory.LANGUAGE;
                languageCard.visible(isLanguage && !languageRows.isEmpty());
                languageFilterInput.visible(isLanguage);
                if (isLanguage) {
                    String langFilter = state.languageFilterQuery().get().trim().toLowerCase(Locale.ROOT);
                    for (IndexedLanguageRow row : languageRows) {
                        boolean match = row.model().matchesQuery(langFilter);
                        row.node().visible(match);
                        row.node().highlighted(false);
                    }
                }
            }
        };
        syncVisibilityRef[0] = syncVisibility;

        // --- 8. Wire Search Clear, NavRail Selection, Live Sync, and Floating Split Stage ---
        searchEmpty.action(strings.clearSearchLabel(), () -> {
            globalSearch.clear();
            state.searchQuery().set("");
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
        });

        // Register full live synchronization hook on state so dependent controls update in-place.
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

        Box bodyRow = Ui.row()
            .id("settings-body")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .gap(compact ? 16f : 28f)
            .children(navRail, contentScroll);

        Box layout = Ui.column()
            .id("settings-layout")
            .fillSize()
            .padding(outerH, 6f, outerH, 0f)
            .children(headerBar, bodyRow);

        syncAllControls.run();

        return root.children(backdrop, layout);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("settings-backdrop"), snap);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("settings-header"),
            root.findById("settings-nav"),
            root.findById("settings-scroll"),
            snap
        );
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
            .icon(model.icon());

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
                    .width(compact ? 196f : 244f)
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
                    .width(compact ? 210f : 264f)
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

    private static BevelButton createFilterPill(
        String categoryId,
        String label,
        SettingsWorkbenchState state,
        Runnable onChanged
    ) {
        boolean active = categoryId.equals(state.keybindCategoryFilter().get());
        return Ui.button(label)
            .id("settings-keybind-filter-" + sanitizeId(categoryId))
            .role(active ? BevelButton.Role.ACCENT : BevelButton.Role.SUBTLE)
            .fontSize(12.5f)
            .height(30f)
            .horizontalPadding(12f)
            .onClick(() -> {
                state.keybindCategoryFilter().set(categoryId);
                onChanged.run();
            });
    }

    private static List<NavRail.Item<SettingsCategory>> buildNavItems(SettingsStrings strings, int conflictCount) {
        List<NavRail.Item<SettingsCategory>> items = new ArrayList<>(SettingsCategory.values().length);
        for (SettingsCategory cat : SettingsCategory.values()) {
            if (cat == SettingsCategory.CONTROLS && conflictCount > 0) {
                items.add(NavRail.Item.of(
                    cat,
                    strings.categoryLabel(cat),
                    cat.icon(),
                    String.valueOf(conflictCount),
                    Badge.Tone.CRITICAL
                ));
            } else {
                items.add(NavRail.Item.of(cat, strings.categoryLabel(cat), cat.icon()));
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

    private record ItemGroupEntry(SettingsCategory category, SettingGroupCard card, List<IndexedItemRow> rows) {}

    private record IndexedKeybindRow(KeybindEntryModel model, SettingRow row, KeybindRecorder recorder) {}

    private record KeybindGroupEntry(String categoryId, SettingGroupCard card, List<IndexedKeybindRow> rows) {}

    private record IndexedLanguageRow(LanguageEntryModel model, LanguageRowNode node) {}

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
            height(46f);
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

            int fill = 0;
            if (theme.isHighContrast()) {
                if (selected) {
                    fill = theme.selectionSurface();
                } else if (isHovered() || highlighted) {
                    fill = theme.surfaceHover();
                }
            } else if (selected) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), 0.52f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.72f),
                    hT
                );
            } else if (highlighted) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), 0.28f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.54f),
                    hT
                );
            } else if (hT > 0.01f) {
                fill = ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.42f);
            }

            if ((fill >>> 24) > 0) {
                canvas.surface(r, 0f, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            // Strict Fluent Selection Indicator: 3px vertical left pill ONLY when selected == true.
            if (selected) {
                float barH = Math.max(16f, r.height() * 0.52f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillColor = theme.isHighContrast() ? theme.focus() : theme.primary();
                canvas.surface(indicator, 0f, pillColor, pillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float cy = r.y() + r.height() * 0.5f;
            float leftX = r.x() + 16f;
            float rightLimit = r.right() - 16f;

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
                        : ColorUtil.withAlpha(theme.primary(), 0.22f);
                    int bInk = theme.isHighContrast()
                        ? theme.selectionInk()
                        : (theme.isLight() ? theme.primaryBorder() : theme.primaryHighlight());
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
        }
    }
}

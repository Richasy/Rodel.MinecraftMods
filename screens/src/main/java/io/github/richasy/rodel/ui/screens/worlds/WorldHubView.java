package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.TrackSize;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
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
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Declarative Master-Detail desktop workbench for Singleplayer Worlds.
 * Replaces vanilla's narrow flat list + bottom button strip with live search, sorting,
 * game-mode filtering, double-click launch, inline Rename/Delete modal dialogs,
 * and a rich selected-world detail inspector honoring Fluent Selection Indicator discipline.
 */
public final class WorldHubView {
    private static final String RENAME_MODAL_ID = "world-rename-modal";
    private static final String DELETE_MODAL_ID = "world-delete-modal";

    private WorldHubView() {}

    public static Box compose(WorldHubState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 960f;
        boolean stacked = logicalWidth < 860f;
        WorldHubStrings strings = state.strings();

        Box root = Ui.column()
            .id("world-hub-root")
            .fillSize()
            .background(UiTheme::surfaceBottomSheen);

        boolean[] syncing = {false};
        Runnable[] syncInspectorRef = new Runnable[1];

        // --- 1. Header Controls ---
        Badge totalCountBadge = Ui.badge(strings.formatWorldCount(state.worlds().get().size()), Badge.Tone.INFO)
            .id("world-hub-count-badge")
            .icon(IconId.WORLD);

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("world-hub-search")
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 176f : 244f);

        ComboBox<WorldSortMode> sortCombo = Ui.comboBox(buildSortItems(strings), state.sortMode().get())
            .id("world-hub-sort")
            .width(compact ? 140f : 164f);

        BevelButton refreshButton = Ui.iconButton(IconId.REFRESH, strings.refreshTooltip())
            .id("world-hub-refresh")
            .subtle()
            .size(34f, 34f)
            .onClick(state::invokeRefresh);

        BevelButton createButton = Ui.accentButton(strings.createNewWorldLabel())
            .id("world-hub-create")
            .leadingIcon(IconId.ADD)
            .fontSize(13f)
            .height(34f)
            .horizontalPadding(compact ? 12f : 14f)
            .onClick(state::invokeCreateNewWorld);

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        BevelButton themeButton = Ui.iconButton(
            initialDark ? IconId.THEME_LIGHT : IconId.THEME_DARK,
            initialThemeTip
        )
            .id("world-hub-theme-toggle")
            .subtle()
            .size(34f, 34f)
            .onClick(state::invokeToggleTheme);

        Box headerBar = Ui.row()
            .id("world-hub-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(16f, 0f, 16f, 0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .background(UiTheme::surfaceTopSheen)
            .children(
                Ui.subtleButton(strings.backLabel())
                    .id("world-hub-back")
                    .leadingIcon(IconId.ARROW_LEFT)
                    .height(34f)
                    .horizontalPadding(12f)
                    .onClick(state::invokeBack),
                Ui.label(strings.title())
                    .id("world-hub-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(16.5f),
                totalCountBadge,
                Ui.spacer(),
                searchBox,
                sortCombo,
                refreshButton,
                createButton,
                themeButton
            );

        // --- 2. Filter Strip ---
        int[] lastFilterCounts = computeFilterCounts(state);
        SegmentedControl<WorldFilterMode> filterControl = Ui.segmented(
            buildFilterItems(strings, lastFilterCounts),
            state.filterMode().get()
        )
            .id("world-hub-filter");

        Label filteredSummaryLabel = Ui.label("")
            .id("world-hub-filtered-summary")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .muted();

        Box filterStrip = Ui.row()
            .id("world-hub-filter-strip")
            .widthPercent(1f)
            .height(48f)
            .shrink(0f)
            .padding(16f, 0f, 16f, 0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .background(UiTheme::surfaceTopSheen)
            .children(filterControl, Ui.spacer(), filteredSummaryLabel);

        // --- 3. Left Master Pane (World List, Loading, Error, Empty States) ---
        ProgressBar loadingProgress = Ui.indeterminateProgressBar()
            .id("world-hub-loading-bar")
            .width(240f);
        Box loadingPanel = Ui.column()
            .id("world-hub-loading")
            .widthPercent(1f)
            .padding(24f, 40f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                loadingProgress,
                Ui.label(strings.loadingLabel())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(13f)
                    .muted()
            );

        InfoBar errorBar = Ui.infoBar(InfoBar.Tone.CRITICAL, strings.loadErrorTitle(), state.loadError().get())
            .id("world-hub-error")
            .closable(false)
            .action(strings.retryLabel(), state::invokeRefresh);

        EmptyState emptyNoWorlds = Ui.emptyState(
            IconId.WORLD,
            strings.emptyNoWorldsTitle(),
            strings.emptyNoWorldsDescription()
        )
            .id("world-hub-empty-worlds")
            .action(strings.createNewWorldLabel(), state::invokeCreateNewWorld);

        EmptyState emptyNoMatches = Ui.emptyState(
            IconId.SEARCH,
            strings.emptyNoMatchesTitle(),
            strings.emptyNoMatchesDescription()
        )
            .id("world-hub-empty-search");

        Box rowsContainer = Ui.column()
            .id("world-hub-rows")
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f);

        Box listContent = Ui.column()
            .id("world-hub-list-content")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 14f, 16f, 18f)
            .gap(10f)
            .children(loadingPanel, errorBar, emptyNoWorlds, emptyNoMatches, rowsContainer);

        ScrollArea masterScroll = Ui.scrollArea()
            .id("world-hub-list-scroll")
            .fillSize()
            .children(listContent);

        Box masterPane = Ui.column()
            .id("world-hub-master")
            .minWidth(0f)
            .minHeight(0f)
            .children(masterScroll);
        if (stacked) {
            masterPane.widthPercent(1f).grow(55f);
        } else {
            masterPane.heightPercent(1f).grow(58f);
        }

        // --- 4. Right Detail Inspector Pane ---
        EmptyState inspectorEmpty = Ui.emptyState(
            IconId.WORLD,
            strings.noSelectionTitle(),
            strings.noSelectionDescription()
        )
            .id("world-hub-inspector-empty");

        ImageView detailIcon = Ui.image(null)
            .id("world-detail-icon")
            .size(72f, 72f)
            .shrink(0f)
            .fallbackIcon(IconId.WORLD);

        Label detailName = Ui.label("")
            .id("world-detail-name")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(18f)
            .widthPercent(1f);

        Label detailFolder = Ui.label("")
            .id("world-detail-folder")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .widthPercent(1f)
            .muted();

        Box detailBadgesRow = Ui.row()
            .id("world-detail-badges")
            .widthPercent(1f)
            .wrap()
            .gap(6f)
            .alignItems(FlexAlign.CENTER);

        Box detailHeader = Ui.row()
            .id("world-detail-header")
            .widthPercent(1f)
            .shrink(0f)
            .gap(14f)
            .alignItems(FlexAlign.CENTER)
            .children(
                detailIcon,
                Ui.column()
                    .grow(1f)
                    .minWidth(0f)
                    .gap(4f)
                    .children(detailName, detailFolder, detailBadgesRow)
            );

        InfoBar detailWarningBar = Ui.infoBar(InfoBar.Tone.WARNING, "", "")
            .id("world-detail-warning")
            .closable(false);

        BevelButton playButton = Ui.accentButton("")
            .id("world-detail-play")
            .leadingIcon(IconId.PLAY)
            .widthPercent(1f)
            .height(42f)
            .fontSize(14.5f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                if (selected != null && selected.primaryActionActive()) {
                    state.invokePlayWorld(selected.levelId());
                }
            });

        Label metaLastPlayedValue = Ui.label("")
            .id("world-detail-meta-last-played")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f);
        Label metaVersionValue = Ui.label("")
            .id("world-detail-meta-version")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f);
        Label metaGameModeValue = Ui.label("")
            .id("world-detail-meta-gamemode")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f);

        SettingGroupCard metadataCard = Ui.settingGroup(strings.detailsSectionTitle())
            .id("world-detail-meta-card")
            .row(
                createMetaRow(strings.lastPlayedLabel(), metaLastPlayedValue),
                createMetaRow(strings.versionLabel(), metaVersionValue),
                createMetaRow(strings.gameModeLabel(), metaGameModeValue)
            );

        BevelButton renameButton = Ui.button(strings.renameAction())
            .id("world-detail-rename")
            .leadingIcon(IconId.EDIT)
            .height(36f)
            .fontSize(13f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                UiRoot uiRoot = root.root();
                if (selected != null && selected.canEdit() && uiRoot != null) {
                    openRenameModal(uiRoot, state, selected, strings);
                }
            });

        BevelButton backupButton = Ui.button(strings.backupAction())
            .id("world-detail-backup")
            .leadingIcon(IconId.BACKUP)
            .height(36f)
            .fontSize(13f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                if (selected != null && selected.canEdit()) {
                    state.invokeBackupWorld(selected.levelId());
                }
            });

        BevelButton openFolderButton = Ui.button(strings.openFolderAction())
            .id("world-detail-folder-btn")
            .leadingIcon(IconId.FOLDER_OPEN)
            .height(36f)
            .fontSize(13f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                if (selected != null && !selected.locked()) {
                    state.invokeOpenWorldFolder(selected.levelId());
                }
            });

        BevelButton recreateButton = Ui.button(strings.recreateAction())
            .id("world-detail-recreate")
            .leadingIcon(IconId.COPY)
            .height(36f)
            .fontSize(13f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                if (selected != null && selected.canRecreate()) {
                    state.invokeRecreateWorld(selected.levelId());
                }
            });

        Box quickActionsGrid = Ui.grid(TrackSize.fr(1f), TrackSize.fr(1f))
            .id("world-detail-actions-grid")
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .children(renameButton, backupButton, openFolderButton, recreateButton);

        BevelButton moreEditButton = Ui.subtleButton(strings.moreEditAction())
            .id("world-detail-more-edit")
            .leadingIcon(IconId.WRENCH)
            .trailingIcon(IconId.CHEVRON_RIGHT)
            .alignLeft(true)
            .widthPercent(1f)
            .height(36f)
            .fontSize(13f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                if (selected != null && selected.canEdit()) {
                    state.invokeOpenAdvancedEdit(selected.levelId());
                }
            });

        BevelButton deleteButton = Ui.criticalButton(strings.deleteAction())
            .id("world-detail-delete")
            .leadingIcon(IconId.DELETE)
            .widthPercent(1f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(() -> {
                WorldEntryModel selected = state.selectedWorld();
                UiRoot uiRoot = root.root();
                if (selected != null && selected.canDelete() && uiRoot != null) {
                    openDeleteModal(uiRoot, state, selected, strings);
                }
            });

        Box detailContent = Ui.column()
            .id("world-hub-inspector-detail")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 20f)
            .gap(14f)
            .children(
                detailHeader,
                detailWarningBar,
                playButton,
                metadataCard,
                quickActionsGrid,
                moreEditButton,
                Ui.divider(),
                deleteButton
            );

        Box inspectorWrapper = Ui.column()
            .id("world-hub-inspector-wrapper")
            .widthPercent(1f)
            .shrink(0f)
            .children(inspectorEmpty, detailContent);

        ScrollArea inspectorScroll = Ui.scrollArea()
            .id("world-hub-inspector-scroll")
            .fillSize()
            .children(inspectorWrapper);

        Box inspectorPane = Ui.column()
            .id("world-hub-inspector")
            .minWidth(0f)
            .minHeight(0f)
            .background(UiTheme::surfaceTopSheen)
            .children(inspectorScroll);
        if (stacked) {
            inspectorPane.widthPercent(1f).grow(45f);
        } else {
            inspectorPane.heightPercent(1f).grow(42f);
        }

        // --- 5. Inspector & Row List Synchronization ---
        Map<String, WorldRowNode> rowPool = new LinkedHashMap<>();
        List<WorldEntryModel> lastRenderedList = new ArrayList<>();

        Runnable syncInspector = () -> {
            WorldEntryModel selected = state.selectedWorld();
            boolean hasSelection = selected != null && !state.loading().get() && !state.hasLoadError();
            inspectorEmpty.visible(!hasSelection);
            detailContent.visible(hasSelection);
            if (!hasSelection || selected == null) {
                return;
            }

            detailIcon.texture(selected.iconHandle());
            detailName.text(selected.levelName());
            detailFolder.text(strings.formatFolderPath(selected.levelId()));

            detailBadgesRow.clearChildren();
            detailBadgesRow.add(
                Ui.badge(selected.gameModeLabel(), toneForGameMode(selected))
                    .id("world-detail-badge-gamemode")
            );
            if (selected.commandsAllowed()) {
                detailBadgesRow.add(
                    Ui.badge(strings.commandsBadge(), Badge.Tone.INFO)
                        .id("world-detail-badge-commands")
                        .icon(IconId.FLASH)
                );
            }
            if (selected.experimental()) {
                detailBadgesRow.add(
                    Ui.badge(strings.experimentalBadge(), Badge.Tone.WARNING)
                        .id("world-detail-badge-experimental")
                        .icon(IconId.SPARKLE)
                );
            }
            detailBadgesRow.add(buildCompatibilityBadge(selected, strings));

            if (selected.locked()) {
                detailWarningBar.tone(InfoBar.Tone.CRITICAL)
                    .title(strings.warningLockedTitle())
                    .message(strings.warningLockedMessage())
                    .visible(true);
            } else if (!selected.compatible()) {
                detailWarningBar.tone(InfoBar.Tone.CRITICAL)
                    .title(strings.warningIncompatibleTitle())
                    .message(strings.warningIncompatibleMessage())
                    .visible(true);
            } else if (selected.downgrade()) {
                detailWarningBar.tone(InfoBar.Tone.WARNING)
                    .title(strings.warningDowngradeTitle())
                    .message(strings.warningDowngradeMessage())
                    .visible(true);
            } else if (selected.requiresUpgrade()) {
                detailWarningBar.tone(InfoBar.Tone.WARNING)
                    .title(strings.warningUpgradeTitle())
                    .message(strings.warningUpgradeMessage())
                    .visible(true);
            } else {
                detailWarningBar.visible(false);
            }

            playButton.label(selected.primaryActionLabel());
            playButton.enabled(selected.primaryActionActive());

            metaLastPlayedValue.text(
                selected.formattedLastPlayed().isBlank() ? strings.neverPlayedLabel() : selected.formattedLastPlayed()
            );
            metaVersionValue.text(selected.versionName());
            metaGameModeValue.text(selected.gameModeLabel());

            renameButton.enabled(selected.canEdit());
            backupButton.enabled(selected.canEdit());
            openFolderButton.enabled(!selected.locked());
            recreateButton.enabled(selected.canRecreate());
            moreEditButton.enabled(selected.canEdit());
            deleteButton.enabled(selected.canDelete());
        };
        syncInspectorRef[0] = syncInspector;

        Consumer<String> selectWorldInPlace = levelId -> {
            state.selectWorld(levelId);
            if (syncInspectorRef[0] != null) {
                syncInspectorRef[0].run();
            }
        };

        Runnable syncAll = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                boolean isLoading = state.loading().get();
                boolean hasError = state.hasLoadError();
                List<WorldEntryModel> allWorlds = state.worlds().get();

                totalCountBadge.text(strings.formatWorldCount(allWorlds.size()));

                int[] nextCounts = computeFilterCounts(state);
                if (!Arrays.equals(lastFilterCounts, nextCounts)) {
                    System.arraycopy(nextCounts, 0, lastFilterCounts, 0, nextCounts.length);
                    filterControl.items(buildFilterItems(strings, lastFilterCounts));
                }
                filterControl.select(state.filterMode().get());
                sortCombo.select(state.sortMode().get());

                if (!searchBox.text().equals(state.searchQuery().get())) {
                    searchBox.text(state.searchQuery().get());
                }

                boolean dark = state.themeMode().get() == ThemeMode.DARK;
                String tip = dark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
                themeButton.leadingIcon(dark ? IconId.THEME_LIGHT : IconId.THEME_DARK).label(tip).tooltip(tip);

                loadingPanel.visible(isLoading);
                errorBar.message(state.loadError().get());
                errorBar.visible(!isLoading && hasError);

                if (isLoading || hasError) {
                    emptyNoWorlds.visible(false);
                    emptyNoMatches.visible(false);
                    rowsContainer.visible(false);
                    filteredSummaryLabel.visible(false);
                    syncInspector.run();
                    return;
                }

                List<WorldEntryModel> visibleWorlds = state.filteredAndSortedWorlds();
                state.ensureValidSelection(visibleWorlds);

                boolean noWorldsAtAll = allWorlds.isEmpty();
                boolean noSearchMatches = !noWorldsAtAll && visibleWorlds.isEmpty();
                emptyNoWorlds.visible(noWorldsAtAll);
                emptyNoMatches.visible(noSearchMatches);
                rowsContainer.visible(!visibleWorlds.isEmpty());

                boolean filtering = !state.searchQuery().get().trim().isEmpty()
                    || state.filterMode().get() != WorldFilterMode.ALL;
                filteredSummaryLabel.text(strings.formatFilteredCount(visibleWorlds.size(), allWorlds.size()));
                filteredSummaryLabel.visible(filtering && !noWorldsAtAll);

                if (!visibleWorlds.equals(lastRenderedList)) {
                    lastRenderedList.clear();
                    lastRenderedList.addAll(visibleWorlds);
                    rowsContainer.clearChildren();
                    Map<String, WorldRowNode> nextPool = new LinkedHashMap<>();
                    for (WorldEntryModel entry : visibleWorlds) {
                        WorldRowNode existing = rowPool.get(entry.levelId());
                        WorldRowNode rowNode;
                        if (existing != null && existing.model().equals(entry)) {
                            rowNode = existing;
                        } else {
                            rowNode = new WorldRowNode(entry, state, strings, selectWorldInPlace);
                            rowNode.id("world-row-" + sanitizeId(entry.levelId()));
                        }
                        nextPool.put(entry.levelId(), rowNode);
                        rowsContainer.add(rowNode);
                    }
                    rowPool.clear();
                    rowPool.putAll(nextPool);
                }

                syncInspector.run();
            } finally {
                syncing[0] = false;
            }
        };
        state.setViewSyncCallback(syncAll);

        // --- 6. Wire Interactive Header & Filter Callbacks ---
        searchBox.onChange(query -> {
            if (!syncing[0]) {
                state.searchQuery().set(query);
                masterScroll.setScrollY(0f);
                syncAll.run();
            }
        });

        sortCombo.onChange(mode -> {
            if (!syncing[0]) {
                state.sortMode().set(mode);
                masterScroll.setScrollY(0f);
                syncAll.run();
            }
        });

        filterControl.onChange(mode -> {
            if (!syncing[0]) {
                state.filterMode().set(mode);
                masterScroll.setScrollY(0f);
                syncAll.run();
            }
        });

        emptyNoMatches.action(strings.clearSearchLabel(), () -> {
            state.searchQuery().set("");
            state.filterMode().set(WorldFilterMode.ALL);
            searchBox.clear();
            masterScroll.setScrollY(0f);
            syncAll.run();
        });

        // --- 7. Compose Master-Detail Split Body ---
        Box splitDivider = stacked
            ? Ui.box().widthPercent(1f).height(1f).shrink(0f).background(t -> t.semantics().divider())
            : Ui.box().width(1f).heightPercent(1f).shrink(0f).background(t -> t.semantics().divider());

        Box bodyContainer = (stacked ? Ui.column() : Ui.row())
            .id("world-hub-body")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(masterPane, splitDivider, inspectorPane);

        syncAll.run();

        return root.children(
            headerBar,
            Ui.box().widthPercent(1f).height(1f).shrink(0f).background(t -> t.semantics().divider()),
            filterStrip,
            Ui.box().widthPercent(1f).height(1f).shrink(0f).background(t -> t.semantics().divider()),
            bodyContainer
        );
    }

    private static void openRenameModal(
        UiRoot uiRoot,
        WorldHubState state,
        WorldEntryModel world,
        WorldHubStrings strings
    ) {
        Label errorLabel = Ui.label(strings.renameErrorEmpty())
            .id("world-rename-error")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .color(t -> t.semantics().critical());
        errorLabel.visible(false);

        TextInput nameInput = Ui.textInput(world.levelName())
            .id("world-rename-input")
            .placeholder(strings.renamePlaceholder())
            .widthPercent(1f)
            .validator(text -> text.trim().isEmpty() ? strings.renameErrorEmpty() : null);

        ModalDialog[] modalRef = new ModalDialog[1];
        Runnable attemptCommit = () -> {
            String trimmed = nameInput.text().trim();
            if (trimmed.isEmpty()) {
                errorLabel.visible(true);
                return;
            }
            errorLabel.visible(false);
            if (modalRef[0] != null) {
                modalRef[0].dismiss();
            }
            state.invokeRenameWorld(world.levelId(), trimmed);
        };

        nameInput.onChange(text -> errorLabel.visible(text.trim().isEmpty()));
        nameInput.onSubmit(text -> attemptCommit.run());

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(8f)
            .children(
                Ui.label(strings.renameFieldLabel())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(13f),
                nameInput,
                errorLabel
            );

        ModalDialog modal = Ui.modalDialog(strings.renameModalTitle())
            .id(RENAME_MODAL_ID)
            .icon(IconId.EDIT)
            .subtitle(strings.renameModalSubtitle())
            .body(body)
            .secondaryAction(strings.cancelLabel(), null)
            .primaryAction(strings.renameConfirm(), attemptCommit, false);
        modalRef[0] = modal;

        modal.openOn(uiRoot, RENAME_MODAL_ID, true, null);
        uiRoot.focus(nameInput);
        nameInput.selectAll();
    }

    private static void openDeleteModal(
        UiRoot uiRoot,
        WorldHubState state,
        WorldEntryModel world,
        WorldHubStrings strings
    ) {
        InfoBar warning = Ui.infoBar(
            InfoBar.Tone.CRITICAL,
            strings.deleteWarningTitle(),
            strings.formatDeleteWarning(world.levelName())
        )
            .id("world-delete-warning-bar")
            .closable(false);

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(10f)
            .children(
                warning,
                Ui.label(strings.formatFolderPath(world.levelId()))
                    .id("world-delete-folder")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .muted()
            );

        ModalDialog modal = Ui.modalDialog(strings.deleteModalTitle())
            .id(DELETE_MODAL_ID)
            .icon(IconId.WARNING)
            .subtitle(world.levelName())
            .body(body)
            .secondaryAction(strings.cancelLabel(), null)
            .criticalAction(strings.deleteConfirm(), () -> state.invokeDeleteWorld(world.levelId()));

        modal.openOn(uiRoot, DELETE_MODAL_ID, true, null);
    }

    private static Box createMetaRow(String label, Label valueLabel) {
        return Ui.row()
            .widthPercent(1f)
            .minHeight(36f)
            .shrink(0f)
            .padding(14f, 6f, 14f, 6f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                Ui.label(label)
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12.5f)
                    .muted(),
                valueLabel
            );
    }

    private static Badge buildCompatibilityBadge(WorldEntryModel world, WorldHubStrings strings) {
        if (world.locked()) {
            return Ui.badge(strings.lockedBadge(), Badge.Tone.CRITICAL)
                .id("world-detail-badge-compat")
                .icon(IconId.LOCK);
        }
        if (!world.compatible()) {
            return Ui.badge(strings.incompatibleBadge(), Badge.Tone.CRITICAL)
                .id("world-detail-badge-compat")
                .icon(IconId.WARNING);
        }
        if (world.downgrade()) {
            return Ui.badge(strings.downgradeBadge(), Badge.Tone.WARNING)
                .id("world-detail-badge-compat")
                .icon(IconId.WARNING);
        }
        if (world.requiresUpgrade()) {
            return Ui.badge(strings.upgradeBadge(), Badge.Tone.WARNING)
                .id("world-detail-badge-compat")
                .icon(IconId.WARNING);
        }
        return Ui.badge(world.versionName(), Badge.Tone.SUCCESS)
            .id("world-detail-badge-compat")
            .icon(IconId.CHECK);
    }

    private static Badge.Tone toneForGameMode(WorldEntryModel world) {
        if (world.hardcore() || "hardcore".equalsIgnoreCase(world.gameModeId())) {
            return Badge.Tone.CRITICAL;
        }
        return switch (world.gameModeId()) {
            case "creative" -> Badge.Tone.INFO;
            case "survival" -> Badge.Tone.ACCENT;
            default -> Badge.Tone.NEUTRAL;
        };
    }

    private static List<ComboBox.Item<WorldSortMode>> buildSortItems(WorldHubStrings strings) {
        List<ComboBox.Item<WorldSortMode>> items = new ArrayList<>(WorldSortMode.values().length);
        for (WorldSortMode mode : WorldSortMode.values()) {
            items.add(ComboBox.Item.of(mode, strings.sortLabel(mode), IconId.SORT));
        }
        return items;
    }

    private static int[] computeFilterCounts(WorldHubState state) {
        WorldFilterMode[] modes = WorldFilterMode.values();
        int[] counts = new int[modes.length];
        for (int i = 0; i < modes.length; i++) {
            counts[i] = state.countForFilter(modes[i]);
        }
        return counts;
    }

    private static List<SegmentedControl.Item<WorldFilterMode>> buildFilterItems(
        WorldHubStrings strings,
        int[] counts
    ) {
        WorldFilterMode[] modes = WorldFilterMode.values();
        List<SegmentedControl.Item<WorldFilterMode>> items = new ArrayList<>(modes.length);
        for (int i = 0; i < modes.length; i++) {
            WorldFilterMode mode = modes[i];
            String label = strings.filterLabel(mode) + " (" + counts[i] + ")";
            items.add(SegmentedControl.Item.of(mode, label));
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

    /**
     * Interactive saved-world row implementing strict Fluent Selection Indicator discipline:
     * the 3px vertical left pill renders strictly on the active {@code selected == true} row,
     * single-click selects without tearing down the row, and double-click launches immediately.
     */
    private static final class WorldRowNode extends UiNode<WorldRowNode> {
        private final WorldEntryModel model;
        private final WorldHubState state;
        private final Consumer<String> onSelect;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private WorldRowNode(
            WorldEntryModel model,
            WorldHubState state,
            WorldHubStrings strings,
            Consumer<String> onSelect
        ) {
            this.model = model;
            this.state = state;
            this.onSelect = onSelect;

            row();
            widthPercent(1f);
            minHeight(72f);
            shrink(0f);
            padding(14f, 10f, 14f, 10f);
            gap(12f);
            alignItems(FlexAlign.CENTER);

            ImageView icon = Ui.image(model.iconHandle())
                .size(48f, 48f)
                .shrink(0f)
                .fallbackIcon(IconId.WORLD);

            Box titleLine = Ui.row()
                .widthPercent(1f)
                .minWidth(0f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.label(model.levelName())
                        .fontRole(FontRole.UI_BOLD)
                        .fontSize(14.5f)
                        .shrink(1f)
                        .minWidth(0f),
                    Ui.badge(model.gameModeLabel(), toneForGameMode(model))
                );

            if (model.hasWarning()) {
                String warnText = model.locked()
                    ? strings.lockedBadge()
                    : (!model.compatible()
                        ? strings.incompatibleBadge()
                        : (model.downgrade() ? strings.downgradeBadge() : strings.upgradeBadge()));
                titleLine.add(
                    Ui.badge(warnText, Badge.Tone.WARNING)
                        .icon(IconId.WARNING)
                );
            }

            String lastPlayed = model.formattedLastPlayed().isBlank()
                ? strings.neverPlayedLabel()
                : model.formattedLastPlayed();
            StringBuilder meta = new StringBuilder();
            meta.append(model.levelId());
            if (!lastPlayed.isBlank()) {
                meta.append(" · ").append(lastPlayed);
            }
            if (!model.versionName().isBlank()) {
                meta.append(" · ").append(model.versionName());
            }

            Label metaLabel = Ui.label(meta.toString())
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(12f)
                .widthPercent(1f)
                .muted();

            Box textColumn = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(4f)
                .children(titleLine, metaLabel);

            add(icon);
            add(textColumn);
        }

        private WorldEntryModel model() {
            return model;
        }

        private boolean isSelected() {
            return Objects.equals(state.selectedLevelId().get(), model.levelId());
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
            super.tick(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button != 0) {
                return false;
            }
            onSelect.accept(model.levelId());
            if (clickCount == 2 && model.primaryActionActive()) {
                state.invokePlayWorld(model.levelId());
            }
            return true;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.SPACE) {
                onSelect.accept(model.levelId());
                return true;
            }
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER) {
                boolean wasSelected = isSelected();
                onSelect.accept(model.levelId());
                if (wasSelected && model.primaryActionActive()) {
                    state.invokePlayWorld(model.levelId());
                }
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
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = selected ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
                border = selected ? theme.focus() : theme.edge();
            } else if (selected) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), 0.62f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.80f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), 0.55f);
            } else {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.surface(), 0.86f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.76f),
                    hT
                );
                border = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.edge(), 0.65f),
                    theme.edge(),
                    hT
                );
            }

            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            // Strict Fluent Selection Indicator: 3px vertical left pill ONLY on selected == true.
            if (selected) {
                float barH = Math.max(24f, r.height() * 0.56f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillColor = theme.isHighContrast() ? theme.focus() : theme.primary();
                canvas.surface(indicator, 0f, pillColor, pillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 2f, 2f);
            }
        }
    }
}

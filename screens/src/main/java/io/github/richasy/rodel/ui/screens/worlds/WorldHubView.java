package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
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
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Flyout;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Living Game UI Singleplayer World Gallery — an open, centered single-stage showcase over the
 * full-screen progressively blurred 4K Alpine Fjord vista. Replaces rigid administrative sidebars
 * with a featured Continue Spotlight card for the most recently played world, a responsive
 * multi-column tactile world card grid with direct 1-click card launch, localized 74px Win10
 * Fluent Reveal, and on-demand frosted Acrylic right-click (or Shift+F10) management flyouts.
 */
public final class WorldHubView {
    private static final String MANAGE_FLYOUT_ID = "world-manage-flyout";
    private static final String RENAME_MODAL_ID = "world-rename-modal";
    private static final String DELETE_MODAL_ID = "world-delete-modal";

    private WorldHubView() {}

    /**
     * Returns the stable node ID assigned to the card (hero or grid) representing {@code levelId}.
     */
    public static String rowIdFor(String levelId) {
        return "world-row-" + sanitizeId(levelId != null ? levelId : "");
    }

    /**
     * Plays the gallery entrance choreography. Pass {@code preserveBackdropCurtain = true} when
     * arriving from another full-screen blurred screen (such as Create World or Edit World) so
     * the backdrop stays continuous without an unblur/reblur flash.
     */
    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(
            root.findById("world-hub-backdrop"),
            snap || preserveBackdropCurtain
        );
        UiNode<?> headerBand = root.findById("world-hub-header-band");
        UiNode<?> bodyBand = root.findById("world-hub-body-band");
        if (snap) {
            motion.clear();
            snapToIdentity(headerBand);
            snapToIdentity(bodyBand);
            return;
        }
        motion.animateEntrance(headerBand, 0f, -6f, 0.22f, 0.000f);
        motion.animateEntrance(bodyBand, 0f, 14f, 0.30f, 0.055f);
    }

    public static Box compose(WorldHubState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        boolean stackedRibbon = logicalWidth < 820f;
        int gridCols = logicalWidth >= 1420f ? 3 : (logicalWidth >= 820f ? 2 : 1);

        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float stageMaxW = 1360f;
        float contentSidePad = (ultraNarrow || compact)
            ? sideInset
            : Math.max(sideInset, Math.round((logicalWidth - stageMaxW) * 0.5f));
        float bottomPad = EditorialHeader.pageBottomInset(compact, ultraNarrow);

        WorldHubStrings strings = state.strings();

        Box root = Ui.box()
            .id("world-hub-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("world-hub-backdrop");

        boolean[] syncing = {false};
        SyncSlot syncAllSlot = new SyncSlot();

        // =========================================================================
        // 1. OPEN EDITORIAL TOP HEADER (Back + Headline + Honest Runtime Meta + Create)
        // =========================================================================
        EditorialButton createButton = Ui.editorialButton(strings.createNewWorldLabel())
            .id("world-hub-create")
            .variant(Variant.MATTE_OUTLINE)
            .icon(IconId.ADD)
            .fontSize(compact ? 12.5f : 13.5f)
            .iconSize(15f)
            .height(38f)
            .shrink(0f)
            .onClick(state::invokeCreateNewWorld);

        Box headerBar = EditorialHeader.builder(strings.title())
            .id("world-hub-header")
            .eyebrow(formatMeta(state, strings, state.worlds().get().size(), false))
            .eyebrowId("world-hub-meta")
            .titleId("world-hub-title")
            .viewport(logicalWidth, logicalHeight)
            .backButton("world-hub-back", strings.backLabel(), state::invokeBack)
            .rightAction(createButton)
            .build();
        UiNode<?> metaNode = headerBar.findById("world-hub-meta");

        // --- Unified Single-Row Control Ribbon (Tabs Left + Search & Sort Right) ---
        int[] lastFilterCounts = computeFilterCounts(state);
        TabStrip<WorldFilterMode> filterTabs = Ui.tabStrip(
            buildFilterTabs(strings, lastFilterCounts),
            state.filterMode().get()
        )
            .id("world-hub-filter")
            .flushStart(true)
            .showTrack(false);

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("world-hub-search")
            .borderless(true)
            .text(state.searchQuery().get())
            .height(32f);

        ComboBox<WorldSortMode> sortCombo = Ui.comboBox(buildSortItems(strings), state.sortMode().get())
            .id("world-hub-sort")
            .borderless(true)
            .width(compact ? 132f : 144f)
            .height(32f)
            .shrink(0f);

        Box controlRibbon;
        if (stackedRibbon) {
            searchBox.grow(1f).minWidth(100f);
            Box compactToolbar = Ui.row()
                .id("world-hub-toolbar")
                .widthPercent(1f)
                .shrink(0f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER)
                .children(searchBox, sortCombo);
            controlRibbon = Ui.column()
                .id("world-hub-ribbon")
                .widthPercent(1f)
                .shrink(0f)
                .gap(8f)
                .children(filterTabs, compactToolbar);
        } else {
            searchBox.width(logicalWidth >= 1320f ? 268f : 228f).shrink(0f);
            Box rightControls = Ui.row()
                .id("world-hub-toolbar")
                .shrink(0f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER)
                .children(searchBox, sortCombo);
            controlRibbon = Ui.row()
                .id("world-hub-ribbon")
                .widthPercent(1f)
                .shrink(0f)
                .gap(16f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.SPACE_BETWEEN)
                .children(filterTabs, rightControls);
        }

        Box controlRibbonWrap = Ui.column()
            .id("world-hub-ribbon-wrap")
            .widthPercent(1f)
            .shrink(0f)
            .padding(contentSidePad, 4f, contentSidePad, 0f)
            .children(controlRibbon);

        Box headerBand = Ui.column()
            .id("world-hub-header-band")
            .widthPercent(1f)
            .shrink(0f)
            .children(headerBar, controlRibbonWrap);

        // =========================================================================
        // 2. LIVING WORLD GALLERY STAGE (Hero Spotlight + Multi-Column Card Grid + Edge-Flush Scroll)
        // =========================================================================
        ProgressBar loadingProgress = Ui.indeterminateProgressBar()
            .id("world-hub-loading-bar")
            .width(240f);
        Box loadingPanel = Ui.column()
            .id("world-hub-loading")
            .widthPercent(1f)
            .padding(24f, 64f)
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

        Box heroSlot = Ui.column()
            .id("world-hub-hero-slot")
            .widthPercent(1f)
            .shrink(0f);

        Label otherWorldsLabel = Ui.label("")
            .id("world-hub-section-label")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::muted)
            .shrink(0f);

        Box sectionDivider = Ui.row()
            .id("world-hub-section-divider")
            .widthPercent(1f)
            .shrink(0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                otherWorldsLabel,
                new SectionRule(0f, 0f, 0.22f).grow(1f)
            );

        Box gridContainer = Ui.column()
            .id("world-hub-rows")
            .widthPercent(1f)
            .shrink(0f)
            .gap(12f);

        Box stageContent = Ui.column()
            .id("world-hub-list-content")
            .widthPercent(1f)
            .shrink(0f)
            .padding(contentSidePad, 14f, contentSidePad, bottomPad + 8f)
            .gap(18f)
            .children(loadingPanel, errorBar, heroSlot, sectionDivider, gridContainer);

        ScrollArea listScroll = Ui.scrollArea()
            .id("world-hub-list-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(stageContent);

        // --- Serene Unified Empty States (Zero Misalignment, Crisp Layering) ---
        EmptyState emptyNoWorlds = Ui.emptyState(
            IconId.WORLD,
            strings.emptyNoWorldsTitle(),
            strings.emptyNoWorldsDescription()
        )
            .id("world-hub-empty-worlds")
            .actionIcon(IconId.ADD)
            .actionRole(BevelButton.Role.ACCENT)
            .action(strings.createNewWorldLabel(), state::invokeCreateNewWorld);
        emptyNoWorlds.widthPercent(1f).maxWidth(540f);
        emptyNoWorlds.padding(36f, 48f, 36f, 52f);

        EmptyState emptyNoMatches = Ui.emptyState(
            IconId.SEARCH,
            strings.emptyNoMatchesTitle(),
            strings.emptyNoMatchesDescription()
        )
            .id("world-hub-empty-search")
            .actionIcon(IconId.CLOSE)
            .actionRole(BevelButton.Role.STANDARD);
        emptyNoMatches.widthPercent(1f).maxWidth(540f);
        emptyNoMatches.padding(36f, 44f, 36f, 48f);
        if (compact) {
            emptyNoMatches.padding(20f, 24f, 20f, 26f);
        }

        Box emptyStageHost = Ui.column()
            .id("world-hub-empty-stage")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(contentSidePad, 14f, contentSidePad, bottomPad)
            .children(emptyNoWorlds, emptyNoMatches);

        Box bodyBand = Ui.column()
            .id("world-hub-body-band")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(listScroll, emptyStageHost);

        Box mainLayout = Ui.column()
            .id("world-hub-layout")
            .fillSize()
            .children(headerBand, bodyBand);

        // =========================================================================
        // 3. LIVE GALLERY SYNCHRONIZATION (Hero + Responsive Grid + Contextual Flyout)
        // =========================================================================
        Map<String, WorldCardNode> cardPool = new LinkedHashMap<>();
        List<WorldEntryModel> lastRenderedList = new ArrayList<>();
        boolean[] lastShowHero = {false};

        BiConsumer<WorldEntryModel, Rect> openWorldMenu = (world, anchor) -> {
            UiRoot uiRoot = root.root();
            if (uiRoot != null) {
                state.selectWorld(world.levelId());
                openWorldMenuFlyout(uiRoot, state, world, strings, anchor);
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

                int[] nextCounts = computeFilterCounts(state);
                if (!Arrays.equals(lastFilterCounts, nextCounts)) {
                    System.arraycopy(nextCounts, 0, lastFilterCounts, 0, nextCounts.length);
                    filterTabs.tabs(buildFilterTabs(strings, lastFilterCounts));
                }
                filterTabs.select(state.filterMode().get());
                sortCombo.select(state.sortMode().get());

                if (!searchBox.text().equals(state.searchQuery().get())) {
                    searchBox.text(state.searchQuery().get());
                }

                List<WorldEntryModel> visibleWorlds = (!isLoading && !hasError)
                    ? state.filteredAndSortedWorlds()
                    : List.of();
                state.ensureValidSelection(visibleWorlds);

                boolean noWorldsAtAll = !isLoading && !hasError && allWorlds.isEmpty();
                boolean noMatches = !isLoading && !hasError && !allWorlds.isEmpty() && visibleWorlds.isEmpty();
                boolean showWorlds = !isLoading && !hasError && !visibleWorlds.isEmpty();
                boolean showEmptyStage = noWorldsAtAll || noMatches;

                boolean filtering = !state.searchQuery().get().trim().isEmpty()
                    || state.filterMode().get() != WorldFilterMode.ALL;
                boolean showHero = showWorlds && !filtering && state.sortMode().get() == WorldSortMode.RECENT;

                controlRibbon.visible(!noWorldsAtAll);
                controlRibbonWrap.visible(!noWorldsAtAll);
                createButton.visible(!noWorldsAtAll);

                loadingPanel.visible(isLoading);
                errorBar.message(state.loadError().get());
                errorBar.visible(!isLoading && hasError);
                listScroll.visible(!showEmptyStage);
                emptyStageHost.visible(showEmptyStage);
                emptyNoWorlds.visible(noWorldsAtAll);
                emptyNoMatches.visible(noMatches);
                heroSlot.visible(showHero);

                int gridStartIndex = showHero ? 1 : 0;
                int gridCount = showWorlds ? Math.max(0, visibleWorlds.size() - gridStartIndex) : 0;
                sectionDivider.visible(showHero && gridCount > 0);
                if (showHero && gridCount > 0) {
                    otherWorldsLabel.text(strings.formatOtherWorlds(gridCount));
                }
                gridContainer.visible(showWorlds && gridCount > 0);

                if (metaNode instanceof Label metaLabel) {
                    metaLabel.text(
                        formatMeta(state, strings, visibleWorlds.size(), filtering && !noWorldsAtAll)
                            .toUpperCase(Locale.ROOT)
                    );
                }

                if (!visibleWorlds.equals(lastRenderedList) || lastShowHero[0] != showHero) {
                    lastRenderedList.clear();
                    lastRenderedList.addAll(visibleWorlds);
                    lastShowHero[0] = showHero;

                    heroSlot.clearChildren();
                    gridContainer.clearChildren();

                    if (showHero && !visibleWorlds.isEmpty()) {
                        WorldEntryModel heroWorld = visibleWorlds.getFirst();
                        WorldHeroCard heroCard = new WorldHeroCard(
                            heroWorld,
                            state,
                            strings,
                            compact,
                            openWorldMenu
                        );
                        heroCard.id(rowIdFor(heroWorld.levelId()));
                        heroSlot.add(heroCard);
                    }

                    Map<String, WorldCardNode> nextPool = new LinkedHashMap<>();
                    List<WorldEntryModel> gridEntries = gridStartIndex < visibleWorlds.size()
                        ? visibleWorlds.subList(gridStartIndex, visibleWorlds.size())
                        : List.of();

                    for (int i = 0; i < gridEntries.size(); i += gridCols) {
                        Box row = Ui.row()
                            .widthPercent(1f)
                            .shrink(0f)
                            .gap(12f);
                        for (int c = 0; c < gridCols; c++) {
                            int idx = i + c;
                            if (idx < gridEntries.size()) {
                                WorldEntryModel entry = gridEntries.get(idx);
                                WorldCardNode existing = cardPool.get(entry.levelId());
                                WorldCardNode card;
                                if (existing != null && existing.model().equals(entry)) {
                                    card = existing;
                                } else {
                                    card = new WorldCardNode(
                                        entry,
                                        state,
                                        strings,
                                        compact,
                                        openWorldMenu
                                    );
                                    card.id(rowIdFor(entry.levelId()));
                                }
                                card.grow(1f).minWidth(0f);
                                nextPool.put(entry.levelId(), card);
                                row.add(card);
                            } else {
                                row.add(Ui.box().grow(1f).minWidth(0f));
                            }
                        }
                        gridContainer.add(row);
                    }
                    cardPool.clear();
                    cardPool.putAll(nextPool);
                }
            } finally {
                syncing[0] = false;
            }
        };
        syncAllSlot.action = syncAll;
        state.setViewSyncCallback(syncAll);

        // =========================================================================
        // 4. WIRE INTERACTIVE CONTROLS
        // =========================================================================
        searchBox.onChange(query -> {
            if (!syncing[0]) {
                state.searchQuery().set(query);
                listScroll.setScrollY(0f);
                syncAllSlot.run();
            }
        });

        sortCombo.onChange(mode -> {
            if (!syncing[0]) {
                state.sortMode().set(mode);
                listScroll.setScrollY(0f);
                syncAllSlot.run();
            }
        });

        filterTabs.onSelect(mode -> {
            if (!syncing[0]) {
                state.filterMode().set(mode);
                listScroll.setScrollY(0f);
                syncAllSlot.run();
            }
        });

        emptyNoMatches.action(strings.clearSearchLabel(), () -> {
            state.searchQuery().set("");
            state.filterMode().set(WorldFilterMode.ALL);
            searchBox.clear();
            listScroll.setScrollY(0f);
            syncAllSlot.run();
        });

        syncAll.run();

        return root.children(
            backdrop,
            mainLayout
        );
    }

    private static String formatMeta(
        WorldHubState state,
        WorldHubStrings strings,
        int visibleCount,
        boolean filtering
    ) {
        if (state.loading().get()) {
            return strings.loadingLabel().toUpperCase(Locale.ROOT);
        }
        int total = state.worlds().get().size();
        String countText = filtering
            ? strings.formatFilteredCount(visibleCount, total)
            : strings.formatWorldCount(total);
        String versionLine = state.versionLine().trim();
        if (versionLine.isEmpty()) {
            return countText.toUpperCase(Locale.ROOT);
        }
        return (countText + " · " + versionLine).toUpperCase(Locale.ROOT);
    }

    private static void openWorldMenuFlyout(
        UiRoot uiRoot,
        WorldHubState state,
        WorldEntryModel world,
        WorldHubStrings strings,
        Rect rawAnchor
    ) {
        uiRoot.overlays().dismiss(MANAGE_FLYOUT_ID);

        float menuWidth = 224f;
        Runnable dismissMenu = () -> uiRoot.overlays().dismiss(MANAGE_FLYOUT_ID);

        Box menuList = Ui.column()
            .id("world-manage-menu-list")
            .widthPercent(1f)
            .gap(2f)
            .children(
                new MenuActionItem(world.primaryActionLabel(), IconId.PLAY, true)
                    .id("world-menu-play")
                    .enabled(world.primaryActionActive())
                    .onClick(() -> {
                        dismissMenu.run();
                        if (world.primaryActionActive()) {
                            state.invokePlayWorld(world.levelId());
                        }
                    }),
                new SectionRule(4f, 4f, 0.55f).margin(0f, 4f, 0f, 4f),
                new MenuActionItem(strings.renameAction(), IconId.EDIT, false)
                    .id("world-menu-rename")
                    .enabled(world.canEdit())
                    .onClick(() -> {
                        dismissMenu.run();
                        openRenameModal(uiRoot, state, world, strings);
                    }),
                new MenuActionItem(strings.backupAction(), IconId.BACKUP, false)
                    .id("world-menu-backup")
                    .enabled(world.canEdit())
                    .onClick(() -> {
                        dismissMenu.run();
                        state.invokeBackupWorld(world.levelId());
                    }),
                new MenuActionItem(strings.openFolderAction(), IconId.FOLDER_OPEN, false)
                    .id("world-menu-folder")
                    .enabled(!world.locked())
                    .onClick(() -> {
                        dismissMenu.run();
                        state.invokeOpenWorldFolder(world.levelId());
                    }),
                new MenuActionItem(strings.recreateAction(), IconId.COPY, false)
                    .id("world-menu-recreate")
                    .enabled(world.canRecreate())
                    .onClick(() -> {
                        dismissMenu.run();
                        state.invokeRecreateWorld(world.levelId());
                    }),
                new MenuActionItem(strings.moreEditAction(), IconId.WRENCH, false)
                    .id("world-menu-more-edit")
                    .trailingIcon(IconId.CHEVRON_RIGHT)
                    .enabled(world.canEdit())
                    .onClick(() -> {
                        dismissMenu.run();
                        state.invokeOpenAdvancedEdit(world.levelId());
                    }),
                new SectionRule(4f, 4f, 0.55f).margin(0f, 4f, 0f, 4f),
                new MenuActionItem(strings.deleteAction(), IconId.DELETE, false)
                    .id("world-menu-delete")
                    .critical(true)
                    .enabled(world.canDelete())
                    .onClick(() -> {
                        dismissMenu.run();
                        openDeleteModal(uiRoot, state, world, strings);
                    })
            );

        Flyout flyout = Ui.flyout()
            .id(MANAGE_FLYOUT_ID)
            .title(world.levelName())
            .subtitle(strings.formatFolderPath(world.levelId()))
            .width(menuWidth)
            .padding(10f, 10f, 10f, 8f)
            .body(menuList);

        float alignedX = rawAnchor.width() > 2f
            ? Math.max(8f, rawAnchor.right() - menuWidth)
            : rawAnchor.x();
        Rect alignedAnchor = new Rect(alignedX, rawAnchor.y(), Math.max(1f, rawAnchor.width()), Math.max(1f, rawAnchor.height()));
        flyout.showAnchored(uiRoot, MANAGE_FLYOUT_ID, alignedAnchor, false, null);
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
            .height(36f);

        nameInput.onChange(text -> {
            if (!text.isBlank()) {
                errorLabel.visible(false);
            }
        });

        ModalSlot modalSlot = new ModalSlot();
        Runnable attemptCommit = () -> {
            String trimmed = nameInput.text().trim();
            if (trimmed.isEmpty()) {
                errorLabel.visible(true);
                uiRoot.focus(nameInput);
                return;
            }
            if (modalSlot.dialog != null) {
                modalSlot.dialog.dismiss();
            }
            state.invokeRenameWorld(world.levelId(), trimmed);
        };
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
            .primaryAction(strings.renameConfirm(), attemptCommit, false)
            .secondaryAction(strings.cancelLabel(), null);
        modalSlot.dialog = modal;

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
            .criticalAction(strings.deleteConfirm(), () -> state.invokeDeleteWorld(world.levelId()))
            .secondaryAction(strings.cancelLabel(), null);

        modal.openOn(uiRoot, DELETE_MODAL_ID, true, null);
    }

    private static @Nullable Badge buildWarningBadgeOrNull(WorldEntryModel world, WorldHubStrings strings) {
        if (world.locked()) {
            return Ui.badge(strings.lockedBadge(), Badge.Tone.CRITICAL)
                .id("world-hero-badge-compat")
                .icon(IconId.LOCK)
                .borderless(true);
        }
        if (!world.compatible()) {
            return Ui.badge(strings.incompatibleBadge(), Badge.Tone.CRITICAL)
                .id("world-hero-badge-compat")
                .icon(IconId.WARNING)
                .borderless(true);
        }
        if (world.downgrade()) {
            return Ui.badge(strings.downgradeBadge(), Badge.Tone.WARNING)
                .id("world-hero-badge-compat")
                .icon(IconId.WARNING)
                .borderless(true);
        }
        if (world.requiresUpgrade()) {
            return Ui.badge(strings.upgradeBadge(), Badge.Tone.WARNING)
                .id("world-hero-badge-compat")
                .icon(IconId.WARNING)
                .borderless(true);
        }
        return null;
    }

    private static @Nullable InfoBar buildWarningBarOrNull(WorldEntryModel world, WorldHubStrings strings) {
        if (world.locked()) {
            return Ui.infoBar(InfoBar.Tone.CRITICAL, strings.warningLockedTitle(), strings.warningLockedMessage())
                .id("world-hero-warning")
                .closable(false);
        }
        if (!world.compatible()) {
            return Ui.infoBar(InfoBar.Tone.CRITICAL, strings.warningIncompatibleTitle(), strings.warningIncompatibleMessage())
                .id("world-hero-warning")
                .closable(false);
        }
        if (world.downgrade()) {
            return Ui.infoBar(InfoBar.Tone.WARNING, strings.warningDowngradeTitle(), strings.warningDowngradeMessage())
                .id("world-hero-warning")
                .closable(false);
        }
        if (world.requiresUpgrade()) {
            return Ui.infoBar(InfoBar.Tone.WARNING, strings.warningUpgradeTitle(), strings.warningUpgradeMessage())
                .id("world-hero-warning")
                .closable(false);
        }
        return null;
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

    private static List<TabStrip.Tab<WorldFilterMode>> buildFilterTabs(
        WorldHubStrings strings,
        int[] counts
    ) {
        WorldFilterMode[] modes = WorldFilterMode.values();
        List<TabStrip.Tab<WorldFilterMode>> tabs = new ArrayList<>(modes.length);
        for (int i = 0; i < modes.length; i++) {
            WorldFilterMode mode = modes[i];
            IconId icon = switch (mode) {
                case ALL -> IconId.WORLD;
                case SURVIVAL -> IconId.GAMEPAD;
                case CREATIVE -> IconId.SPARKLE;
                case HARDCORE -> IconId.SHIELD;
            };
            tabs.add(new TabStrip.Tab<>(mode, strings.filterLabel(mode), icon, String.valueOf(counts[i]), true));
        }
        return tabs;
    }

    private static void snapToIdentity(@Nullable UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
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

    private static final class SyncSlot {
        private @Nullable Runnable action;

        private void run() {
            if (action != null) {
                action.run();
            }
        }
    }

    private static final class ModalSlot {
        private @Nullable ModalDialog dialog;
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
                canvas.surface(
                    new Rect(r.x() + li, r.y(), lineW, r.height()),
                    0f,
                    color,
                    color,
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
     * Featured Continue Spotlight card showcasing the player's most recently played world with
     * editorial scale, live 2x SSAA 3D miniature diorama, inline metadata, sculpted Play CTA,
     * direct 1-click launch anywhere on the card, and right-click (or Shift+F10) context menu.
     */
    private static final class WorldHeroCard extends UiNode<WorldHeroCard> {
        private final WorldEntryModel model;
        private final WorldHubState state;
        private final BiConsumer<WorldEntryModel, Rect> onOpenMenu;
        private final WorldDioramaNode diorama;
        private final EditorialButton playBtn;

        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private WorldHeroCard(
            WorldEntryModel model,
            WorldHubState state,
            WorldHubStrings strings,
            boolean compact,
            BiConsumer<WorldEntryModel, Rect> onOpenMenu
        ) {
            this.model = model;
            this.state = state;
            this.onOpenMenu = onOpenMenu;

            column();
            widthPercent(1f);
            shrink(0f);
            padding(compact ? 16f : 24f, compact ? 14f : 16f);
            gap(14f);

            float dioramaSize = compact ? 98f : 136f;
            this.diorama = new WorldDioramaNode(
                model,
                true,
                dioramaSize,
                dioramaSize
            ).id("world-hero-diorama");

            String lastPlayedText = model.formattedLastPlayed().isBlank()
                ? strings.neverPlayedLabel()
                : model.formattedLastPlayed();
            Label eyebrowText = Ui.label((strings.lastPlayedLabel() + " · " + lastPlayedText).toUpperCase(Locale.ROOT))
                .id("world-hero-eyebrow")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(10.5f)
                .color(t -> t.isHighContrast()
                    ? t.muted()
                    : ColorUtil.withAlpha(t.muted(), t.isLight() ? 0.78f : 0.70f))
                .grow(1f)
                .minWidth(0f);
            Box eyebrow = Ui.row()
                .widthPercent(1f)
                .gap(5f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.icon(IconId.CLOCK)
                        .iconSize(11.5f)
                        .shrink(0f)
                        .color(t -> t.isHighContrast()
                            ? t.muted()
                            : ColorUtil.withAlpha(t.muted(), t.isLight() ? 0.70f : 0.62f)),
                    eyebrowText
                );

            Label nameLabel = Ui.label(model.levelName())
                .id("world-hero-name")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(compact ? 19f : 23f)
                .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
                .widthPercent(1f);

            boolean isHardcore = model.hardcore() || "hardcore".equalsIgnoreCase(model.gameModeId());
            Box metaRow = Ui.row()
                .id("world-hero-meta-row")
                .widthPercent(1f)
                .wrap()
                .gap(8f)
                .alignItems(FlexAlign.CENTER);
            metaRow.add(
                Ui.badge(model.gameModeLabel(), isHardcore ? Badge.Tone.CRITICAL : Badge.Tone.NEUTRAL)
                    .id("world-hero-mode-badge")
                    .borderless(true)
            );
            String folderSegment = model.levelId().equalsIgnoreCase(model.levelName())
                ? model.versionName()
                : model.versionName() + " · " + strings.formatFolderPath(model.levelId());
            metaRow.add(
                Ui.label(folderSegment)
                    .id("world-hero-submeta")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12.5f)
                    .color(t -> t.isHighContrast()
                        ? t.ink()
                        : ColorUtil.lerp(t.ink(), t.muted(), t.isLight() ? 0.34f : 0.30f))
            );
            if (model.commandsAllowed()) {
                metaRow.add(
                    Ui.badge(strings.commandsBadge(), Badge.Tone.NEUTRAL)
                        .id("world-hero-commands-badge")
                        .borderless(true)
                );
            }
            if (model.experimental()) {
                metaRow.add(
                    Ui.badge(strings.experimentalBadge(), Badge.Tone.WARNING)
                        .id("world-hero-experimental-badge")
                        .icon(IconId.SPARKLE)
                        .borderless(true)
                );
            }
            Badge warnBadge = buildWarningBadgeOrNull(model, strings);
            if (warnBadge != null) {
                metaRow.add(warnBadge);
            }

            Box centerCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(6f)
                .children(eyebrow, nameLabel, metaRow);

            this.playBtn = Ui.editorialButton(model.primaryActionLabel())
                .id("world-hero-play")
                .variant(Variant.PRIMARY_SOLID)
                .icon(IconId.PLAY)
                .selected(true)
                .iconSize(16f)
                .height(compact ? 40f : 44f)
                .minWidth(compact ? 132f : 156f)
                .fontSize(compact ? 13.5f : 14.5f)
                .shrink(0f)
                .enabled(model.primaryActionActive())
                .onClick(() -> {
                    if (model.primaryActionActive()) {
                        state.invokePlayWorld(model.levelId());
                    }
                });

            Box mainRow = Ui.row()
                .widthPercent(1f)
                .shrink(0f)
                .gap(compact ? 14f : 22f)
                .alignItems(FlexAlign.CENTER)
                .children(diorama, centerCol, playBtn);
            add(mainRow);

            InfoBar warnBar = buildWarningBarOrNull(model, strings);
            if (warnBar != null) {
                add(warnBar);
            }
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
            return model.primaryActionActive() ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button == 1) {
                onOpenMenu.accept(model, new Rect(x, y, 1f, 1f));
                return true;
            }
            if (button != 0) {
                return false;
            }
            return model.primaryActionActive();
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0 && model.primaryActionActive()) {
                state.invokePlayWorld(model.levelId());
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                if (model.primaryActionActive()) {
                    state.invokePlayWorld(model.levelId());
                }
                return true;
            }
            if (keyCode == KeyCode.F10 && KeyCode.hasShift(modifiers)) {
                onOpenMenu.accept(model, transformedBounds());
                return true;
            }
            return false;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            boolean activeHover = isHovered() || playBtn.isHovered();
            diorama.setHighlighted(activeHover);
            hoverAnim.setTarget(activeHover ? 1f : 0f);
            pressAnim.setTarget(isPressed() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            pressAnim.advance(deltaSeconds, instant);
            super.tick(deltaSeconds, instant);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            boolean light = theme.isLight();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }

            float hT = hoverAnim.value();
            float pT = pressAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            if (theme.isHighContrast()) {
                int fill = isHovered() ? theme.surfaceHover() : theme.surface();
                int border = (isHovered() || isFocused()) ? theme.primary() : theme.edge();
                canvas.surface(r, 0f, fill, fill, (isHovered() || isFocused()) ? 2f : 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
            } else {
                canvas.shadow(
                    r,
                    radius,
                    14f,
                    0f,
                    0f,
                    4f,
                    ColorUtil.withAlpha(theme.shadow(), light ? 0.22f : 0.42f),
                    false,
                    false
                );
                int restBg = light
                    ? ColorUtil.withAlpha(theme.surface(), 0.74f)
                    : ColorUtil.withAlpha(theme.surface(), 0.50f);
                int hoverBg = light
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.86f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.62f);
                int fill = ColorUtil.lerp(restBg, hoverBg, hT);
                if (pT > 0.02f) {
                    fill = ColorUtil.lerp(fill, ColorUtil.withAlpha(theme.surfacePressed(), light ? 0.84f : 0.72f), pT * 0.55f);
                }
                canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

                if (r.width() > 40f && r.height() > 16f) {
                    int washLeft = ColorUtil.withAlpha(
                        light ? theme.bevelHighlight() : sem.selectionIndicator(),
                        light ? 0.14f : 0.05f
                    );
                    int washClear = ColorUtil.withAlpha(washLeft, 0f);
                    canvas.shadeGradient(
                        new Rect(r.x(), r.y(), Math.min(340f, r.width() * 0.42f), r.height()),
                        washLeft,
                        washClear,
                        true
                    );
                }

                boolean isHardcore = model.hardcore() || "hardcore".equalsIgnoreCase(model.gameModeId());
                boolean isCreative = "creative".equalsIgnoreCase(model.gameModeId());
                int auraPrimary;
                int auraSecondary;
                float auraStrength;
                if (isHardcore) {
                    auraPrimary = sem.critical();
                    auraSecondary = sem.warning();
                    auraStrength = 0.44f;
                } else if (model.experimental()) {
                    auraPrimary = sem.warning();
                    auraSecondary = theme.primary();
                    auraStrength = 0.38f;
                } else if (isCreative) {
                    auraPrimary = sem.info();
                    auraSecondary = theme.primary();
                    auraStrength = 0.36f;
                } else {
                    auraPrimary = sem.success();
                    auraSecondary = theme.primary();
                    auraStrength = 0.34f;
                }
                FrostedOrnamentSlab.paintOrnamentOverlay(
                    canvas,
                    theme,
                    r,
                    ContainerOrnamentPayload.MOTIF_STUDIO_DRAFTING,
                    ContainerOrnamentPayload.ROLE_SUPPORT,
                    auraPrimary,
                    auraSecondary,
                    auraStrength,
                    0.34f
                );
                FrostedOrnamentSlab.paintAccentStripes(
                    canvas,
                    theme,
                    r,
                    auraPrimary,
                    auraSecondary,
                    true,
                    2.0f,
                    false
                );

                if (isWithinRevealRange(ctx, 74f)) {
                    int lightBase = light ? theme.primary() : sem.selectionIndicator();
                    int revealBorder = ColorUtil.withAlpha(lightBase, light ? 0.48f : 0.62f);
                    int revealFill = ColorUtil.withAlpha(lightBase, hT * (light ? 0.045f : 0.075f));
                    canvas.reveal(
                        r,
                        radius,
                        toLocalPointerX(ctx),
                        toLocalPointerY(ctx),
                        74f,
                        120f,
                        1.0f,
                        revealBorder,
                        revealFill,
                        0f
                    );
                }
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 1.5f, 2f);
            }
        }
    }

    /**
     * Calm borderless architectural world card rendered in a responsive 2-column or 3-column grid
     * with a frameless pre-baked 2x SSAA 3D miniature diorama figurine (gentle hover lift),
     * concise inline metadata, localized 74px Win10 Fluent Reveal, direct 1-click launch anywhere
     * on the card, and right-click (or Shift+F10) contextual management flyout.
     */
    private static final class WorldCardNode extends UiNode<WorldCardNode> {
        private static final float THUMB_LEFT = 12f;
        private static final float THUMB_SIZE = 82f;

        private final WorldEntryModel model;
        private final WorldHubState state;
        private final WorldHubStrings strings;
        private final BiConsumer<WorldEntryModel, Rect> onOpenMenu;

        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private WorldCardNode(
            WorldEntryModel model,
            WorldHubState state,
            WorldHubStrings strings,
            boolean compact,
            BiConsumer<WorldEntryModel, Rect> onOpenMenu
        ) {
            this.model = model;
            this.state = state;
            this.strings = strings;
            this.onOpenMenu = onOpenMenu;

            float cardH = compact ? 90f : 98f;
            height(cardH);
            shrink(0f);
        }

        private WorldEntryModel model() {
            return model;
        }

        private Rect thumbnailRect(Rect r) {
            float sz = Math.min(THUMB_SIZE, r.height() - 10f);
            return new Rect(r.x() + THUMB_LEFT, r.y() + (r.height() - sz) * 0.5f, sz, sz);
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
            return model.primaryActionActive() ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button == 1) {
                onOpenMenu.accept(model, new Rect(x, y, 1f, 1f));
                return true;
            }
            if (button != 0) {
                return false;
            }
            return model.primaryActionActive();
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0 && model.primaryActionActive()) {
                state.invokePlayWorld(model.levelId());
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                if (model.primaryActionActive()) {
                    state.invokePlayWorld(model.levelId());
                }
                return true;
            }
            if (keyCode == KeyCode.F10 && KeyCode.hasShift(modifiers)) {
                onOpenMenu.accept(model, transformedBounds());
                return true;
            }
            return false;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() ? 1f : 0f);
            pressAnim.setTarget(isPressed() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            pressAnim.advance(deltaSeconds, instant);
            super.tick(deltaSeconds, instant);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            boolean light = theme.isLight();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }

            boolean blocked = isBlockedByOverlay(ctx);

            float hT = hoverAnim.value();
            float pT = pressAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            if (theme.isHighContrast()) {
                int fill = isHovered() ? theme.surfaceHover() : theme.surface();
                int border = (isHovered() || isFocused()) ? theme.primary() : theme.edge();
                canvas.surface(r, 0f, fill, fill, (isHovered() || isFocused()) ? 2f : 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
            } else {
                int restFill = light
                    ? ColorUtil.withAlpha(theme.surface(), 0.62f)
                    : ColorUtil.withAlpha(theme.surface(), 0.42f);
                int hoverFill = light
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.82f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.58f);
                int fill = ColorUtil.lerp(restFill, hoverFill, hT);
                if (pT > 0.02f) {
                    fill = ColorUtil.lerp(fill, ColorUtil.withAlpha(theme.surfacePressed(), light ? 0.84f : 0.72f), pT * 0.55f);
                }
                canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

                if (isWithinRevealRange(ctx, 74f)) {
                    int lightBase = light ? theme.primary() : sem.selectionIndicator();
                    int revealBorder = ColorUtil.withAlpha(lightBase, light ? 0.54f : 0.72f);
                    int revealFill = ColorUtil.withAlpha(lightBase, hT * (light ? 0.055f : 0.10f));
                    canvas.reveal(
                        r,
                        radius,
                        toLocalPointerX(ctx),
                        toLocalPointerY(ctx),
                        74f,
                        118f,
                        1.05f,
                        revealBorder,
                        revealFill,
                        0f
                    );
                }
            }

            Rect thumb = thumbnailRect(r);
            float liftY = theme.isHighContrast() ? 0f : (-2.0f * hT);
            Rect dioramaRect = new Rect(thumb.x(), thumb.y() + liftY, thumb.width(), thumb.height());
            canvas.customEffect(dioramaRect, WorldDioramaNode.EFFECT_ID, new WorldDioramaNode.Payload(
                model.levelId(),
                model.gameModeId(),
                model.hardcore(),
                false,
                0f,
                0f,
                theme.isHighContrast() ? 0f : hT,
                0f,
                light,
                theme.isHighContrast()
            ));

            TextMeasurer measurer = ctx.textMeasurer();
            float textLeft = thumb.right() + 14f;
            float textRight = r.right() - 16f;
            float availW = Math.max(40f, textRight - textLeft);

            boolean isHardcore = model.hardcore() || "hardcore".equalsIgnoreCase(model.gameModeId());
            String modeText = model.gameModeLabel();
            float modeFontSize = 10.5f;
            float modePadX = 6f;
            float modeW = modeText.isEmpty() ? 0f : (float) Math.ceil(measurer.measureWidth(modeText, FontRole.UI_SEMIBOLD, modeFontSize)) + modePadX * 2f;

            String warnText = resolveCompactWarning(model, strings);
            float warnW = warnText != null
                ? (float) Math.ceil(measurer.measureWidth(warnText, FontRole.UI_SEMIBOLD, modeFontSize)) + modePadX * 2f
                : 0f;
            float badgesReserve = (modeW > 0f ? modeW + 8f : 0f) + (warnW > 0f ? warnW + 6f : 0f);

            float titleFontSize = 14.5f;
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, titleFontSize);
            String subline = buildCardSubline(model, strings);
            float subFontSize = 12.0f;
            float subLineH = measurer.lineHeight(FontRole.UI_REGULAR, subFontSize);
            String timeText = model.formattedLastPlayed().isBlank()
                ? strings.neverPlayedLabel()
                : model.formattedLastPlayed();
            float timeFontSize = 10.5f;
            float timeLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, timeFontSize);
            float timeIconSize = 11f;
            float timeRowH = Math.max(timeLineH, timeIconSize);
            float titleToSubGap = 4f;
            float subToTimeGap = 7f;
            float textStackH = titleLineH + titleToSubGap + subLineH + subToTimeGap + timeRowH;
            float titleY = r.y() + Math.max(10f, (r.height() - textStackH) * 0.5f);
            float fullTitleW = measurer.measureWidth(model.levelName(), FontRole.UI_SEMIBOLD, titleFontSize);
            float maxTitleW = Math.max(36f, availW - badgesReserve);
            boolean titleTruncated = fullTitleW > maxTitleW + 0.5f;
            int titleCol = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.lerp(theme.ink(), sem.editorialInkActive(), hT);

            canvas.text(
                model.levelName(),
                textLeft,
                titleY,
                maxTitleW,
                FontRole.UI_SEMIBOLD,
                titleFontSize,
                titleCol,
                DrawCommand.TextAlign.LEFT,
                true
            );

            float badgeCursorX = textLeft + Math.min(fullTitleW, maxTitleW) + 8f;
            float badgeH = 18f;
            float badgeY = titleY + (titleLineH - badgeH) * 0.5f;
            if (modeW > 0f && badgeCursorX + modeW <= textRight + 2f) {
                drawMicroTag(
                    canvas,
                    measurer,
                    new Rect(badgeCursorX, badgeY, modeW, badgeH),
                    modeText,
                    modeFontSize,
                    isHardcore ? sem.critical() : theme.ink(),
                    isHardcore,
                    false,
                    theme
                );
                badgeCursorX += modeW + 6f;
            }
            if (warnText != null && warnW > 0f && badgeCursorX + warnW <= textRight + 2f) {
                boolean critWarn = model.locked() || !model.compatible();
                drawMicroTag(
                    canvas,
                    measurer,
                    new Rect(badgeCursorX, badgeY, warnW, badgeH),
                    warnText,
                    modeFontSize,
                    critWarn ? sem.critical() : sem.warning(),
                    critWarn,
                    !critWarn,
                    theme
                );
            }

            float subY = titleY + titleLineH + titleToSubGap;
            boolean subTruncated = measurer.measureWidth(subline, FontRole.UI_REGULAR, subFontSize) > availW + 0.5f;
            int subCol = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.lerp(theme.ink(), theme.muted(), light ? 0.34f : 0.30f);
            canvas.text(
                subline,
                textLeft,
                subY,
                availW,
                FontRole.UI_REGULAR,
                subFontSize,
                subCol,
                DrawCommand.TextAlign.LEFT,
                true
            );

            float timeRowY = subY + subLineH + subToTimeGap;
            int timeIconCol = theme.isHighContrast()
                ? theme.muted()
                : ColorUtil.withAlpha(theme.muted(), light ? 0.68f : 0.58f);
            int timeCol = theme.isHighContrast()
                ? theme.muted()
                : ColorUtil.withAlpha(theme.muted(), light ? 0.74f : 0.64f);
            canvas.icon(
                IconId.CLOCK,
                textLeft,
                timeRowY + (timeRowH - timeIconSize) * 0.5f,
                timeIconSize,
                timeIconCol,
                false
            );
            float timeTextX = textLeft + timeIconSize + 5f;
            float timeAvailW = Math.max(24f, textRight - timeTextX);
            canvas.text(
                timeText,
                timeTextX,
                timeRowY + (timeRowH - timeLineH) * 0.5f,
                timeAvailW,
                FontRole.UI_SEMIBOLD,
                timeFontSize,
                timeCol,
                DrawCommand.TextAlign.LEFT,
                true
            );

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 1.5f, 2f);
            }

            if (isHovered() && !blocked && (titleTruncated || subTruncated)) {
                String tip = model.levelName() + "\n" + subline;
                ctx.requestTooltip(new TooltipRequest(tip, transformedBounds()));
            }
        }

        private static String buildCardSubline(WorldEntryModel model, WorldHubStrings strings) {
            StringBuilder sb = new StringBuilder(model.versionName());
            if (!model.levelId().equalsIgnoreCase(model.levelName())) {
                sb.append(" · ").append(strings.formatFolderPath(model.levelId()));
            }
            if (model.commandsAllowed()) {
                sb.append(" · ").append(strings.commandsBadge());
            }
            if (model.experimental()) {
                sb.append(" · ").append(strings.experimentalBadge());
            }
            return sb.toString();
        }

        private static @Nullable String resolveCompactWarning(WorldEntryModel model, WorldHubStrings strings) {
            if (model.locked()) {
                return strings.lockedBadge();
            }
            if (!model.compatible()) {
                return strings.incompatibleBadge();
            }
            if (model.downgrade()) {
                return strings.downgradeBadge();
            }
            if (model.requiresUpgrade()) {
                return strings.upgradeBadge();
            }
            return null;
        }

        private static void drawMicroTag(
            SceneCanvas canvas,
            TextMeasurer measurer,
            Rect box,
            String text,
            float fontSize,
            int semanticColor,
            boolean isCritical,
            boolean isWarning,
            UiTheme theme
        ) {
            boolean light = theme.isLight();
            int bg;
            int border;
            int ink;
            if (theme.isHighContrast()) {
                bg = theme.surface();
                border = (isCritical || isWarning) ? semanticColor : theme.edge();
                ink = (isCritical || isWarning) ? semanticColor : theme.ink();
            } else if (isCritical || isWarning) {
                bg = ColorUtil.withAlpha(semanticColor, light ? 0.12f : 0.17f);
                border = 0;
                ink = semanticColor;
            } else {
                bg = ColorUtil.withAlpha(theme.ink(), light ? 0.06f : 0.08f);
                border = 0;
                ink = ColorUtil.withAlpha(theme.ink(), light ? 0.76f : 0.82f);
            }
            float bw = theme.isHighContrast() ? 1f : 0f;
            canvas.surface(box, 0f, bg, bg, bw, border, BevelStyle.FLAT, 0, 0, 0);
            float lineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            canvas.text(
                text,
                box.x(),
                box.y() + (box.height() - lineH) * 0.5f,
                box.width(),
                FontRole.UI_SEMIBOLD,
                fontSize,
                ink,
                DrawCommand.TextAlign.CENTER,
                false
            );
        }
    }

    /**
     * Frameless Fluent menu action row inside the frosted Acrylic world management flyout.
     */
    private static final class MenuActionItem extends AbstractButtonNode<MenuActionItem> {
        private final IconId leadingIcon;
        private final boolean emphasize;
        private @Nullable IconId trailingIcon;
        private boolean critical;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private MenuActionItem(String label, IconId leadingIcon, boolean emphasize) {
            super(label);
            this.leadingIcon = Objects.requireNonNull(leadingIcon, "leadingIcon");
            this.emphasize = emphasize;
            widthPercent(1f);
            height(34f);
            shrink(0f);
        }

        private MenuActionItem trailingIcon(@Nullable IconId icon) {
            this.trailingIcon = icon;
            return this;
        }

        private MenuActionItem critical(boolean critical) {
            this.critical = critical;
            return this;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            float w = known.hasWidth() ? known.width() : 200f;
            float h = known.hasHeight() ? known.height() : 34f;
            return new Size2f(w, h);
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
            pressAnim.setTarget(enabled && isPressed() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            pressAnim.advance(deltaSeconds, instant);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            boolean light = theme.isLight();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float hT = hoverAnim.value();
            float pT = pressAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            if (theme.isHighContrast()) {
                if (enabled && isHovered()) {
                    int border = critical ? sem.critical() : theme.focus();
                    canvas.surface(r, 0f, theme.surfaceHover(), theme.surfaceHover(), 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
                }
            } else if (enabled && hT > 0.01f) {
                int washBase = critical ? sem.critical() : sem.editorialWash();
                int fill = ColorUtil.withAlpha(washBase, hT * (critical ? (0.11f + pT * 0.05f) : (0.08f + pT * 0.04f)));
                int border = ColorUtil.withAlpha(critical ? sem.critical() : sem.editorialBorder(), hT * (critical ? 0.28f : 0.18f));
                canvas.surface(r, radius, fill, fill, 0.75f, border, BevelStyle.FLAT, 0, 0, 0);
            }

            if (enabled && !theme.isHighContrast() && isWithinRevealRange(ctx, 64f)) {
                int lightBase = critical ? sem.critical() : (light ? theme.primary() : sem.selectionIndicator());
                canvas.reveal(
                    r,
                    radius,
                    toLocalPointerX(ctx),
                    toLocalPointerY(ctx),
                    64f,
                    105f,
                    1.0f,
                    ColorUtil.withAlpha(lightBase, light ? 0.45f : 0.62f),
                    ColorUtil.withAlpha(lightBase, hT * (light ? 0.06f : 0.10f)),
                    0f
                );
            }

            int textCol;
            int iconCol;
            if (!enabled) {
                textCol = ColorUtil.withAlpha(theme.muted(), 0.48f);
                iconCol = textCol;
            } else if (critical) {
                textCol = ColorUtil.lerp(sem.critical(), sem.criticalHover(), hT);
                iconCol = textCol;
            } else if (emphasize) {
                textCol = theme.isHighContrast() ? theme.ink() : sem.editorialInkActive();
                iconCol = textCol;
            } else {
                textCol = ColorUtil.lerp(theme.ink(), sem.editorialInkActive(), hT);
                iconCol = ColorUtil.lerp(sem.editorialIcon(), sem.editorialInkActive(), hT);
            }

            float cy = r.y() + r.height() * 0.5f + (enabled && pT > 0.35f ? 0.5f : 0f);
            float icSize = 14.5f;
            float cx = r.x() + 10f;
            canvas.icon(leadingIcon, cx, cy - icSize * 0.5f, icSize, iconCol, emphasize && enabled);
            cx += icSize + 10f;

            float trailingReserve = trailingIcon != null ? 20f : 8f;
            float availTextW = Math.max(20f, r.right() - trailingReserve - cx);
            FontRole role = FontRole.UI_SEMIBOLD;
            float fontSize = 12.5f;
            float lineH = ctx.textMeasurer().lineHeight(role, fontSize);
            canvas.text(label, cx, cy - lineH * 0.5f, availTextW, role, fontSize, textCol, DrawCommand.TextAlign.LEFT, true);

            if (trailingIcon != null) {
                float arrowS = 13f;
                int arrowCol = ColorUtil.withAlpha(iconCol, 0.55f + hT * 0.35f);
                canvas.icon(trailingIcon, r.right() - 10f - arrowS + hT * 1.5f, cy - arrowS * 0.5f, arrowS, arrowCol, false);
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 1.5f, 1.5f);
            }
        }
    }
}

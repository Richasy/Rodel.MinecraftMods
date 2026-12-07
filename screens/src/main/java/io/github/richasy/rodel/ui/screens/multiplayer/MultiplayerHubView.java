package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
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
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Living Game UI Multiplayer Hub workbench floating frosted Vulkan Acrylic master-detail panes
 * over the breathing 4K Alpine Fjord vista. Features frameless editorial chrome, live server
 * search &amp; filtering, semantic latency badges, micro-gliding server cards, a rich Server
 * Showcase inspector with sculpted hero Join CTA, and zero-hop inline {@link ModalDialog} flows.
 */
public final class MultiplayerHubView {
    private static final int MAX_VISIBLE_PLAYER_CHIPS = 16;

    private MultiplayerHubView() {}

    /**
     * Plays the 3-layer staggered workbench entrance choreography on initial screen open.
     */
    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        playEntrance(root, motion, instant, false);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("mp-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("mp-header"),
            root.findById("mp-list-pane"),
            root.findById("mp-inspector-pane"),
            snap
        );
    }

    public static Badge.Tone resolveLatencyTone(ServerEntryModel model) {
        if (model.lan()) {
            return Badge.Tone.INFO;
        }
        return switch (model.state()) {
            case INITIAL, PINGING -> Badge.Tone.NEUTRAL;
            case UNREACHABLE, INCOMPATIBLE -> Badge.Tone.CRITICAL;
            case SUCCESSFUL -> {
                long ping = model.pingMs();
                if (ping < 0L) {
                    yield Badge.Tone.NEUTRAL;
                }
                if (ping < 60L) {
                    yield Badge.Tone.SUCCESS;
                }
                if (ping <= 150L) {
                    yield Badge.Tone.WARNING;
                }
                yield Badge.Tone.CRITICAL;
            }
        };
    }

    public static String resolveLatencyLabel(ServerEntryModel model, MultiplayerStrings strings) {
        if (model.lan()) {
            return strings.lanBadgeLabel();
        }
        return switch (model.state()) {
            case INITIAL, PINGING -> strings.pingingLabel();
            case UNREACHABLE -> strings.offlineLabel();
            case INCOMPATIBLE -> strings.incompatibleLabel();
            case SUCCESSFUL -> model.pingMs() >= 0L ? strings.formatPingMs(model.pingMs()) : strings.pingingLabel();
        };
    }

    public static Box compose(MultiplayerHubState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float outerPadX = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float outerPadBottom = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float paneGap = compact ? 14f : 20f;
        MultiplayerStrings strings = state.strings();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("mp-backdrop");

        Box root = Ui.column()
            .id("mp-root")
            .fillSize();

        // --- 1. Left Floating Acrylic Master List & Empty State ---
        Box serverListContainer = Ui.column()
            .id("mp-server-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 12f, 12f, 14f)
            .gap(8f);

        EmptyState listEmpty = Ui.emptyState(
            IconId.SERVER,
            strings.emptyServersTitle(),
            strings.emptyServersDescription()
        ).id("mp-empty-state").framed(false);
        listEmpty.visible(false);

        Box listWrapper = Ui.column()
            .id("mp-list-wrapper")
            .widthPercent(1f)
            .shrink(0f)
            .children(serverListContainer, listEmpty);

        ScrollArea listScroll = Ui.scrollArea()
            .id("mp-server-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(listWrapper);

        FrostedOrnamentSlab leftPane = FrostedOrnamentSlab.acrylic()
            .surfaceOpacity(0.78f, 0.72f)
            .id("mp-list-pane")
            .grow(compact ? 48f : 46f)
            .minWidth(0f)
            .heightPercent(1f)
            .children(listScroll);

        // --- 2. Right Floating Acrylic Server Showcase Pane ---
        EmptyState inspectorEmpty = Ui.emptyState(
            IconId.SERVER,
            strings.selectServerTitle(),
            strings.selectServerDescription()
        )
            .id("mp-inspector-empty")
            .framed(false)
            .grow(1f);

        ImageView inspectorIcon = Ui.image(null)
            .id("mp-inspector-icon")
            .size(72f, 72f)
            .shrink(0f)
            .fallbackIcon(IconId.SERVER);

        ThumbnailFrame inspectorIconFrame = new ThumbnailFrame(72f, 72f, inspectorIcon);

        Label inspectorName = Ui.label("")
            .id("mp-inspector-name")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 20f : 22f)
            .widthPercent(1f);

        Label inspectorIp = Ui.label("")
            .id("mp-inspector-ip")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(13f)
            .widthPercent(1f)
            .muted();

        Badge inspectorPingBadge = Ui.badge(strings.pingingLabel(), Badge.Tone.NEUTRAL)
            .id("mp-inspector-ping-badge");

        Badge inspectorVersionBadge = Ui.badge("", Badge.Tone.NEUTRAL)
            .id("mp-inspector-version-badge");
        inspectorVersionBadge.visible(false);

        Badge inspectorPlayersBadge = Ui.badge("", Badge.Tone.NEUTRAL)
            .id("mp-inspector-players-badge")
            .icon(IconId.PEOPLE);
        inspectorPlayersBadge.visible(false);

        Box inspectorBadgeRow = Ui.row()
            .id("mp-inspector-badges")
            .widthPercent(1f)
            .gap(6f)
            .wrap()
            .alignItems(FlexAlign.CENTER)
            .children(inspectorPingBadge, inspectorVersionBadge, inspectorPlayersBadge);

        Box inspectorHero = Ui.row()
            .id("mp-inspector-hero")
            .widthPercent(1f)
            .shrink(0f)
            .gap(16f)
            .alignItems(FlexAlign.CENTER)
            .children(
                inspectorIconFrame,
                Ui.column()
                    .grow(1f)
                    .minWidth(0f)
                    .gap(5f)
                    .children(inspectorName, inspectorIp, inspectorBadgeRow)
            );

        Box motdLinesContainer = Ui.column()
            .id("mp-inspector-motd-lines")
            .widthPercent(1f)
            .gap(3f);

        SectionCard motdCard = new SectionCard()
            .id("mp-inspector-motd-card")
            .children(
                Ui.label(strings.motdSectionLabel())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11.5f)
                    .muted(),
                motdLinesContainer
            );

        Box playerChipsRow = Ui.row()
            .id("mp-inspector-player-chips")
            .widthPercent(1f)
            .gap(6f)
            .wrap()
            .alignItems(FlexAlign.CENTER);

        SectionCard playerSampleCard = new SectionCard()
            .id("mp-inspector-player-sample")
            .children(
                Ui.label(strings.playersSectionLabel())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11.5f)
                    .muted(),
                playerChipsRow
            );
        playerSampleCard.visible(false);

        boolean[] syncing = {false};
        SegmentedControl<String> packPolicyControl = Ui.segmented(
            buildPackPolicyItems(strings),
            ServerEntryModel.PACK_POLICY_PROMPT
        )
            .id("mp-inspector-pack-policy")
            .widthPercent(1f)
            .onChange(policy -> {
                if (syncing[0]) {
                    return;
                }
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    state.invokeChangePackPolicy(selected.id(), policy);
                }
            });

        SectionCard packPolicySection = new SectionCard()
            .id("mp-inspector-pack-policy-section")
            .children(
                Ui.label(strings.resourcePacksLabel())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12f)
                    .muted(),
                packPolicyControl
            );

        EditorialButton joinButton = Ui.editorialButton(strings.joinServerLabel())
            .id("mp-inspector-join")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.PLAY)
            .iconSize(16.5f)
            .metaRight("ENTER")
            .widthPercent(1f)
            .height(50f)
            .fontSize(16f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null) {
                    state.invokeJoinServer(selected.id());
                }
            });

        BevelButton moveUpBtn = Ui.iconButton(IconId.ARROW_UP, strings.moveUpTooltip())
            .id("mp-inspector-move-up")
            .size(36f, 36f)
            .iconSize(15f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    state.invokeReorderServer(selected.id(), -1);
                }
            });

        BevelButton moveDownBtn = Ui.iconButton(IconId.ARROW_DOWN, strings.moveDownTooltip())
            .id("mp-inspector-move-down")
            .size(36f, 36f)
            .iconSize(15f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    state.invokeReorderServer(selected.id(), 1);
                }
            });

        BevelButton editBtn = Ui.button(strings.editLabel())
            .id("mp-inspector-edit")
            .leadingIcon(IconId.EDIT)
            .height(36f)
            .fontSize(13f)
            .horizontalPadding(14f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    openEditServerDialog(root, state, selected);
                }
            });

        BevelButton removeBtn = Ui.criticalButton(strings.removeLabel())
            .id("mp-inspector-delete")
            .leadingIcon(IconId.DELETE)
            .height(36f)
            .fontSize(13f)
            .horizontalPadding(14f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    openDeleteConfirmDialog(root, state, selected);
                }
            });

        Box actionRow = Ui.row()
            .id("mp-inspector-actions")
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(moveUpBtn, moveDownBtn, Ui.spacer(), editBtn, removeBtn);

        float detailPad = compact ? 18f : 24f;
        Box inspectorContent = Ui.column()
            .id("mp-inspector-content")
            .widthPercent(1f)
            .shrink(0f)
            .padding(detailPad, compact ? 18f : 22f, detailPad, compact ? 18f : 22f)
            .gap(16f)
            .children(
                inspectorHero,
                Ui.box().widthPercent(1f).height(1f).shrink(0f)
                    .background(t -> t.isHighContrast()
                        ? t.edge()
                        : ColorUtil.withAlpha(t.semantics().divider(), 0.72f)),
                motdCard,
                playerSampleCard,
                packPolicySection,
                joinButton,
                actionRow
            );

        Box inspectorScrollInner = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .children(inspectorEmpty, inspectorContent);

        ScrollArea inspectorScroll = Ui.scrollArea()
            .id("mp-inspector-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(inspectorScrollInner);

        FrostedOrnamentSlab rightPane = FrostedOrnamentSlab.acrylic()
            .surfaceOpacity(0.78f, 0.72f)
            .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_SUPPORT)
            .accent(UiTheme::primary, UiTheme::muted)
            .intensities(0.26f, 0.30f)
            .topCrownBar(false)
            .topCrownThickness(2.0f)
            .id("mp-inspector-pane")
            .grow(compact ? 52f : 54f)
            .minWidth(compact ? 290f : 350f)
            .heightPercent(1f)
            .children(inspectorScroll);

        // --- 3. Frameless Floating Editorial Header + Filter Strip ---
        SyncSlot syncSlot = new SyncSlot();

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("mp-search")
            .frosted(true)
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 148f : 216f)
            .onChange(q -> {
                state.searchQuery().set(q);
                listScroll.setScrollY(0f);
                syncSlot.run();
            });

        EditorialButton refreshBtn = Ui.editorialButton(strings.refreshLabel())
            .id("mp-refresh")
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.REFRESH)
            .tooltip(strings.refreshLabel())
            .size(38f, 38f)
            .iconSize(17.5f)
            .shrink(0f)
            .onClick(state::invokeRefresh);

        EditorialButton directConnectBtn = Ui.editorialButton(strings.directConnectLabel())
            .id("mp-direct-connect")
            .variant(Variant.MATTE_OUTLINE)
            .icon(IconId.FLASH)
            .fontSize(compact ? 12.5f : 13f)
            .iconSize(15f)
            .height(38f)
            .shrink(0f)
            .onClick(() -> openDirectConnectDialog(root, state));

        EditorialButton addServerBtn = Ui.editorialButton(strings.addServerLabel())
            .id("mp-add-server")
            .variant(Variant.MATTE_OUTLINE)
            .icon(IconId.ADD)
            .fontSize(compact ? 12.5f : 13f)
            .iconSize(15f)
            .height(38f)
            .shrink(0f)
            .onClick(() -> openAddServerDialog(root, state));

        Box headerBar = EditorialHeader.builder(strings.title())
            .id("mp-header")
            .titleId("mp-title")
            .eyebrow("MULTIPLAYER")
            .viewport(logicalWidth, logicalHeight)
            .backButton("mp-back", strings.backLabel(), state::invokeBack)
            .rightContent(searchBox, refreshBtn, directConnectBtn, addServerBtn)
            .build();

        SegmentedControl<ServerFilterMode> filterControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(ServerFilterMode.ALL, strings.filterAllLabel()),
                SegmentedControl.Item.of(ServerFilterMode.SAVED, strings.filterSavedLabel(), IconId.SERVER),
                SegmentedControl.Item.of(ServerFilterMode.LAN, strings.filterLanLabel(), IconId.WIFI)
            ),
            state.filterMode().get()
        )
            .id("mp-filter-control")
            .onChange(mode -> {
                state.filterMode().set(mode);
                listScroll.setScrollY(0f);
                syncSlot.run();
            });

        Badge lanScanningBadge = Ui.badge(strings.scanningLanLabel(), Badge.Tone.INFO)
            .id("mp-lan-scanning")
            .icon(IconId.WIFI);

        Box filterStrip = Ui.row()
            .id("mp-filter-strip")
            .widthPercent(1f)
            .shrink(0f)
            .padding(outerPadX, 4f, outerPadX, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(filterControl, Ui.spacer(), lanScanningBadge);

        // --- 4. Live Synchronization Coordinator (updates rows & inspector in-place without closing modals) ---
        Map<String, ServerRowNode> rowCache = new LinkedHashMap<>();
        List<String> lastRenderedOrder = new ArrayList<>();
        InspectorCache inspectorCache = new InspectorCache();

        Runnable syncView = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                filterControl.select(state.filterMode().get());
                lanScanningBadge.visible(Boolean.TRUE.equals(state.scanningLan().get()));

                List<ServerEntryModel> visibleServers = state.filteredServers();
                String currentSelectedId = state.selectedServerId().get();

                ServerEntryModel selectedModel = state.selectedServer();
                if (selectedModel == null && !visibleServers.isEmpty()) {
                    selectedModel = visibleServers.getFirst();
                    currentSelectedId = selectedModel.id();
                    state.selectedServerId().set(currentSelectedId);
                }

                boolean sequenceChanged = visibleServers.size() != lastRenderedOrder.size();
                if (!sequenceChanged) {
                    for (int i = 0; i < visibleServers.size(); i++) {
                        if (!visibleServers.get(i).id().equals(lastRenderedOrder.get(i))) {
                            sequenceChanged = true;
                            break;
                        }
                    }
                }

                if (sequenceChanged) {
                    serverListContainer.clearChildren();
                    rowCache.clear();
                    lastRenderedOrder.clear();
                    for (ServerEntryModel entry : visibleServers) {
                        ServerRowNode rowNode = new ServerRowNode(entry, state, strings, syncSlot::run);
                        rowNode.update(entry, entry.id().equals(currentSelectedId));
                        rowCache.put(entry.id(), rowNode);
                        lastRenderedOrder.add(entry.id());
                        serverListContainer.add(rowNode);
                    }
                } else {
                    for (ServerEntryModel entry : visibleServers) {
                        ServerRowNode rowNode = rowCache.get(entry.id());
                        if (rowNode != null) {
                            rowNode.update(entry, entry.id().equals(currentSelectedId));
                        }
                    }
                }

                boolean noVisible = visibleServers.isEmpty();
                serverListContainer.visible(!noVisible);
                listEmpty.visible(noVisible);
                if (noVisible) {
                    boolean filtered = !state.searchQuery().get().isBlank()
                        || state.filterMode().get() != ServerFilterMode.ALL;
                    if (filtered) {
                        listEmpty.icon(IconId.SEARCH)
                            .title(strings.noSearchResultsTitle())
                            .description(strings.noSearchResultsDescription())
                            .action(strings.clearSearchLabel(), () -> {
                                searchBox.clear();
                                state.searchQuery().set("");
                                state.filterMode().set(ServerFilterMode.ALL);
                                syncSlot.run();
                            });
                    } else {
                        listEmpty.icon(IconId.SERVER)
                            .title(strings.emptyServersTitle())
                            .description(strings.emptyServersDescription())
                            .action(strings.addServerLabel(), () -> openAddServerDialog(root, state));
                    }
                }

                if (selectedModel == null) {
                    inspectorEmpty.visible(true);
                    inspectorContent.visible(false);
                    rightPane
                        .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_SUPPORT)
                        .accent(UiTheme::primary, UiTheme::muted)
                        .intensities(0.24f, 0.28f)
                        .topCrownBar(false);
                } else {
                    inspectorEmpty.visible(false);
                    inspectorContent.visible(true);
                    applyServerShowcaseAccent(rightPane, selectedModel);

                    inspectorIcon.texture(selectedModel.iconHandle())
                        .fallbackIcon(selectedModel.lan() ? IconId.WIFI : IconId.SERVER);
                    inspectorName.text(selectedModel.name().isBlank() ? selectedModel.ip() : selectedModel.name());
                    inspectorIp.text(selectedModel.ip());

                    inspectorPingBadge.text(resolveLatencyLabel(selectedModel, strings))
                        .tone(resolveLatencyTone(selectedModel))
                        .icon(selectedModel.lan() ? IconId.WIFI : null);

                    if (!selectedModel.versionText().isBlank()) {
                        inspectorVersionBadge.text(selectedModel.versionText())
                            .tone(selectedModel.state() == ServerEntryModel.PingState.INCOMPATIBLE
                                ? Badge.Tone.CRITICAL
                                : Badge.Tone.NEUTRAL)
                            .visible(true);
                    } else {
                        inspectorVersionBadge.visible(false);
                    }

                    if (selectedModel.hasPlayerCount()) {
                        inspectorPlayersBadge.text(strings.formatPlayersOnline(
                            selectedModel.onlinePlayers(),
                            selectedModel.maxPlayers()
                        )).visible(true);
                    } else {
                        inspectorPlayersBadge.visible(false);
                    }

                    String motdValue = selectedModel.motd();
                    if (!Objects.equals(inspectorCache.motd, motdValue)) {
                        inspectorCache.motd = motdValue;
                        motdLinesContainer.clearChildren();
                        if (motdValue.isBlank()) {
                            motdLinesContainer.add(
                                Ui.label(strings.noMotdPlaceholder())
                                    .fontRole(FontRole.UI_REGULAR)
                                    .fontSize(12.5f)
                                    .widthPercent(1f)
                                    .muted()
                            );
                        } else {
                            for (String line : motdValue.lines().toList()) {
                                String trimmedLine = line.trim();
                                if (!trimmedLine.isEmpty()) {
                                    motdLinesContainer.add(
                                        Ui.label(trimmedLine)
                                            .fontRole(FontRole.UI_REGULAR)
                                            .fontSize(13f)
                                            .widthPercent(1f)
                                    );
                                }
                            }
                            if (motdLinesContainer.children().isEmpty()) {
                                motdLinesContainer.add(
                                    Ui.label(strings.noMotdPlaceholder())
                                        .fontRole(FontRole.UI_REGULAR)
                                        .fontSize(12.5f)
                                        .widthPercent(1f)
                                        .muted()
                                );
                            }
                        }
                    }

                    List<String> sample = selectedModel.playerSample();
                    if (!Objects.equals(inspectorCache.playerSample, sample)) {
                        inspectorCache.playerSample = sample;
                        playerChipsRow.clearChildren();
                        if (sample.isEmpty()) {
                            playerSampleCard.visible(false);
                        } else {
                            playerSampleCard.visible(true);
                            int limit = Math.min(sample.size(), MAX_VISIBLE_PLAYER_CHIPS);
                            for (int i = 0; i < limit; i++) {
                                playerChipsRow.add(
                                    Ui.badge(sample.get(i), Badge.Tone.NEUTRAL).icon(IconId.PERSON)
                                );
                            }
                            if (sample.size() > MAX_VISIBLE_PLAYER_CHIPS) {
                                playerChipsRow.add(
                                    Ui.badge("+" + (sample.size() - MAX_VISIBLE_PLAYER_CHIPS), Badge.Tone.INFO)
                                );
                            }
                        }
                    }

                    boolean isSaved = !selectedModel.lan();
                    packPolicySection.visible(isSaved);
                    actionRow.visible(isSaved);
                    if (isSaved) {
                        packPolicyControl.select(selectedModel.resourcePackPolicy());
                        int savedCount = state.savedServerCount();
                        int savedIdx = selectedModel.savedIndex();
                        moveUpBtn.enabled(savedIdx > 0);
                        moveDownBtn.enabled(savedIdx >= 0 && savedIdx < savedCount - 1);
                    }
                }
            } finally {
                syncing[0] = false;
            }
        };
        syncSlot.action = syncView;
        state.setViewSyncCallback(syncView);

        Box bodyRow = Ui.row()
            .id("mp-body")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .padding(outerPadX, 0f, outerPadX, outerPadBottom)
            .gap(paneGap)
            .children(leftPane, rightPane);

        syncView.run();

        return root.children(
            backdrop,
            headerBar,
            filterStrip,
            bodyRow
        );
    }

    private static List<SegmentedControl.Item<String>> buildPackPolicyItems(MultiplayerStrings strings) {
        return List.of(
            SegmentedControl.Item.of(ServerEntryModel.PACK_POLICY_PROMPT, strings.packPolicyPrompt()),
            SegmentedControl.Item.of(ServerEntryModel.PACK_POLICY_ENABLED, strings.packPolicyEnabled()),
            SegmentedControl.Item.of(ServerEntryModel.PACK_POLICY_DISABLED, strings.packPolicyDisabled())
        );
    }

    private static void openDirectConnectDialog(Box root, MultiplayerHubState state) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null) {
            return;
        }
        MultiplayerStrings strings = state.strings();
        ModalDialog dialog = Ui.modalDialog(strings.directConnectTitle())
            .id("mp-modal-direct-connect")
            .subtitle(strings.directConnectSubtitle())
            .icon(IconId.FLASH);

        TextInput ipInput = Ui.textInput(state.lastDirectIp().get())
            .id("mp-direct-ip-input")
            .placeholder(strings.directConnectPlaceholder())
            .leadingIcon(IconId.SERVER)
            .clearable(true)
            .widthPercent(1f);

        Runnable submit = () -> {
            String ip = ipInput.text().trim();
            if (ip.isEmpty()) {
                ipInput.errorMessage(strings.addressRequiredError());
                return;
            }
            ipInput.errorMessage(null);
            dialog.dismiss();
            state.invokeDirectConnect(ip);
        };

        ipInput.onChange(ignored -> ipInput.errorMessage(null));
        ipInput.onSubmit(ignored -> submit.run());

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(6f)
            .children(
                Ui.label(strings.serverAddressLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                ipInput
            );

        dialog.body(body)
            .primaryAction(strings.connectActionLabel(), submit, false)
            .secondaryAction(strings.cancelLabel(), null);

        dialog.openOn(uiRoot, "mp-modal-direct-connect", true, null);
        uiRoot.focus(ipInput);
        ipInput.selectAll();
    }

    private static void openAddServerDialog(Box root, MultiplayerHubState state) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null) {
            return;
        }
        MultiplayerStrings strings = state.strings();
        ModalDialog dialog = Ui.modalDialog(strings.addServerTitle())
            .id("mp-modal-add-server")
            .subtitle(strings.addServerSubtitle())
            .icon(IconId.ADD);

        TextInput nameInput = Ui.textInput(strings.defaultServerName())
            .id("mp-add-name-input")
            .placeholder(strings.serverNamePlaceholder())
            .widthPercent(1f);

        TextInput ipInput = Ui.textInput("")
            .id("mp-add-ip-input")
            .placeholder(strings.directConnectPlaceholder())
            .leadingIcon(IconId.SERVER)
            .widthPercent(1f);

        SegmentedControl<String> policyControl = Ui.segmented(
            buildPackPolicyItems(strings),
            ServerEntryModel.PACK_POLICY_PROMPT
        )
            .id("mp-add-pack-policy")
            .widthPercent(1f);

        Runnable submit = () -> {
            String ip = ipInput.text().trim();
            if (ip.isEmpty()) {
                ipInput.errorMessage(strings.addressRequiredError());
                uiRoot.focus(ipInput);
                return;
            }
            ipInput.errorMessage(null);
            String rawPolicy = policyControl.value();
            String policy = rawPolicy != null ? rawPolicy : ServerEntryModel.PACK_POLICY_PROMPT;
            dialog.dismiss();
            state.invokeAddServer(nameInput.text(), ip, policy);
        };

        ipInput.onChange(ignored -> ipInput.errorMessage(null));
        ipInput.onSubmit(ignored -> submit.run());

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(12f)
            .children(
                Ui.column().widthPercent(1f).gap(5f).children(
                    Ui.label(strings.serverNameLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                    nameInput
                ),
                Ui.column().widthPercent(1f).gap(5f).children(
                    Ui.label(strings.serverAddressLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                    ipInput
                ),
                Ui.column().widthPercent(1f).gap(5f).children(
                    Ui.label(strings.resourcePacksLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                    policyControl
                )
            );

        dialog.body(body)
            .primaryAction(strings.addServerLabel(), submit, false)
            .secondaryAction(strings.cancelLabel(), null);

        dialog.openOn(uiRoot, "mp-modal-add-server", true, null);
        uiRoot.focus(ipInput);
    }

    private static void openEditServerDialog(Box root, MultiplayerHubState state, ServerEntryModel server) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null) {
            return;
        }
        MultiplayerStrings strings = state.strings();
        ModalDialog dialog = Ui.modalDialog(strings.editServerTitle())
            .id("mp-modal-edit-server")
            .subtitle(strings.editServerSubtitle())
            .icon(IconId.EDIT);

        TextInput nameInput = Ui.textInput(server.name())
            .id("mp-edit-name-input")
            .placeholder(strings.serverNamePlaceholder())
            .widthPercent(1f);

        TextInput ipInput = Ui.textInput(server.ip())
            .id("mp-edit-ip-input")
            .placeholder(strings.directConnectPlaceholder())
            .leadingIcon(IconId.SERVER)
            .widthPercent(1f);

        SegmentedControl<String> policyControl = Ui.segmented(
            buildPackPolicyItems(strings),
            server.resourcePackPolicy()
        )
            .id("mp-edit-pack-policy")
            .widthPercent(1f);

        Runnable submit = () -> {
            String ip = ipInput.text().trim();
            if (ip.isEmpty()) {
                ipInput.errorMessage(strings.addressRequiredError());
                uiRoot.focus(ipInput);
                return;
            }
            ipInput.errorMessage(null);
            String rawPolicy = policyControl.value();
            String policy = rawPolicy != null ? rawPolicy : ServerEntryModel.PACK_POLICY_PROMPT;
            dialog.dismiss();
            state.invokeEditServer(server.id(), nameInput.text(), ip, policy);
        };

        ipInput.onChange(ignored -> ipInput.errorMessage(null));
        ipInput.onSubmit(ignored -> submit.run());

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(12f)
            .children(
                Ui.column().widthPercent(1f).gap(5f).children(
                    Ui.label(strings.serverNameLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                    nameInput
                ),
                Ui.column().widthPercent(1f).gap(5f).children(
                    Ui.label(strings.serverAddressLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                    ipInput
                ),
                Ui.column().widthPercent(1f).gap(5f).children(
                    Ui.label(strings.resourcePacksLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                    policyControl
                )
            );

        dialog.body(body)
            .primaryAction(strings.saveLabel(), submit, false)
            .secondaryAction(strings.cancelLabel(), null);

        dialog.openOn(uiRoot, "mp-modal-edit-server", true, null);
        uiRoot.focus(nameInput);
        nameInput.selectAll();
    }

    private static void openDeleteConfirmDialog(Box root, MultiplayerHubState state, ServerEntryModel server) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null) {
            return;
        }
        MultiplayerStrings strings = state.strings();
        String displayName = server.name().isBlank() ? server.ip() : server.name();
        ModalDialog dialog = Ui.modalDialog(strings.deleteConfirmTitle())
            .id("mp-modal-delete-server")
            .icon(IconId.WARNING)
            .body(
                Ui.label(strings.formatDeleteConfirmMessage(displayName))
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(13.5f)
                    .widthPercent(1f)
            )
            .criticalAction(strings.removeLabel(), () -> state.invokeDeleteServer(server.id()))
            .secondaryAction(strings.cancelLabel(), null);

        dialog.openOn(uiRoot, "mp-modal-delete-server", true, null);
    }

    private static final class SyncSlot {
        private @Nullable Runnable action;

        private void run() {
            if (action != null) {
                action.run();
            }
        }
    }

    private static final class InspectorCache {
        private @Nullable String motd;
        private @Nullable List<String> playerSample;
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

    private static void applyServerShowcaseAccent(FrostedOrnamentSlab pane, ServerEntryModel model) {
        Badge.Tone tone = resolveLatencyTone(model);
        switch (tone) {
            case SUCCESS -> pane
                .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_HERO)
                .accent(t -> t.semantics().success(), UiTheme::primary)
                .intensities(0.44f, 0.46f)
                .topCrownBar(true);
            case INFO -> pane
                .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_HERO)
                .accent(t -> t.semantics().info(), UiTheme::primary)
                .intensities(0.44f, 0.46f)
                .topCrownBar(true);
            case WARNING -> pane
                .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_HERO)
                .accent(t -> t.semantics().warning(), UiTheme::primary)
                .intensities(0.44f, 0.46f)
                .topCrownBar(true);
            case CRITICAL -> pane
                .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_HERO)
                .accent(t -> t.semantics().critical(), t -> t.semantics().warning())
                .intensities(0.42f, 0.42f)
                .topCrownBar(true);
            default -> pane
                .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_HERO)
                .accent(UiTheme::primary, UiTheme::muted)
                .intensities(0.36f, 0.40f)
                .topCrownBar(true);
        }
    }

    /**
     * Subtle contact-shadow frame elevating hero server favicons inside the frosted showcase pane.
     */
    private static final class ThumbnailFrame extends UiNode<ThumbnailFrame> {
        private ThumbnailFrame(float w, float h, ImageView imageView) {
            size(w, h);
            shrink(0f);
            add(imageView);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (theme.isHighContrast() || r.isEmpty()) {
                return;
            }
            canvas.shadow(
                r,
                theme.cornerRadius(),
                10f,
                0f,
                0f,
                3f,
                ColorUtil.withAlpha(theme.shadow(), 0.50f),
                false,
                false
            );
        }
    }

    /**
     * Subtle translucent subsection card inside the frosted Server Showcase (MOTD, player sample, pack policy).
     */
    private static final class SectionCard extends UiNode<SectionCard> {
        private SectionCard() {
            column();
            widthPercent(1f);
            shrink(0f);
            padding(14f, 11f, 14f, 11f);
            gap(8f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(bounds(), 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            int bg = ColorUtil.withAlpha(sem.inputSurface(), theme.isLight() ? 0.55f : 0.45f);
            int border = ColorUtil.withAlpha(sem.divider(), 0.80f);
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Interactive server list card honoring strict Fluent Selection Indicator discipline:
     * lightweight hover wash + +3px horizontal visual micro-glide on the favicon/text cluster
     * (keeping outer hitbox stationary), and 3px left vertical pill STRICTLY when {@code selected == true}.
     */
    private static final class ServerRowNode extends UiNode<ServerRowNode> {
        private final MultiplayerHubState state;
        private final MultiplayerStrings strings;
        private final Runnable onSelectionChanged;
        private final Box leftContentGroup;
        private final ImageView iconView;
        private final Label nameLabel;
        private final Label summaryLabel;
        private final Badge latencyBadge;
        private final Label playersLabel;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private ServerEntryModel model;
        private boolean selected;

        private ServerRowNode(
            ServerEntryModel initialModel,
            MultiplayerHubState state,
            MultiplayerStrings strings,
            Runnable onSelectionChanged
        ) {
            this.model = initialModel;
            this.state = state;
            this.strings = strings;
            this.onSelectionChanged = onSelectionChanged;

            String suffix = sanitizeId(initialModel.id());
            id("mp-server-row-" + suffix);
            row();
            widthPercent(1f);
            height(74f);
            shrink(0f);
            padding(14f, 10f, 14f, 10f);
            gap(12f);
            alignItems(FlexAlign.CENTER);

            this.iconView = Ui.image(initialModel.iconHandle())
                .id("mp-server-icon-" + suffix)
                .size(48f, 48f)
                .shrink(0f)
                .fallbackIcon(initialModel.lan() ? IconId.WIFI : IconId.SERVER);

            this.nameLabel = Ui.label("")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(14.5f)
                .widthPercent(1f)
                .color(t -> selected && t.isHighContrast() ? t.selectionInk() : t.ink());

            this.summaryLabel = Ui.label("")
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(12f)
                .widthPercent(1f)
                .color(t -> selected && t.isHighContrast() ? t.selectionInk() : t.muted());

            this.latencyBadge = Ui.badge(strings.pingingLabel(), Badge.Tone.NEUTRAL)
                .id("mp-server-badge-" + suffix);

            this.playersLabel = Ui.label("")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(11.5f)
                .color(t -> selected && t.isHighContrast() ? t.selectionInk() : t.muted());

            Box middleCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(4f)
                .justifyContent(Justify.CENTER)
                .children(nameLabel, summaryLabel);

            this.leftContentGroup = Ui.row()
                .grow(1f)
                .minWidth(0f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .children(iconView, middleCol);

            Box rightCol = Ui.column()
                .shrink(0f)
                .gap(4f)
                .alignItems(FlexAlign.END)
                .justifyContent(Justify.CENTER)
                .children(latencyBadge, playersLabel);

            children(leftContentGroup, rightCol);
        }

        private void update(ServerEntryModel nextModel, boolean nextSelected) {
            this.model = nextModel;
            this.selected = nextSelected;

            iconView.texture(nextModel.iconHandle())
                .fallbackIcon(nextModel.lan() ? IconId.WIFI : IconId.SERVER);

            nameLabel.text(nextModel.name().isBlank() ? nextModel.ip() : nextModel.name());
            String motdLine = nextModel.singleLineMotd();
            summaryLabel.text(!motdLine.isBlank() ? motdLine : nextModel.ip());

            latencyBadge.text(resolveLatencyLabel(nextModel, strings))
                .tone(resolveLatencyTone(nextModel))
                .icon(nextModel.lan() ? IconId.WIFI : null);

            if (nextModel.hasPlayerCount()) {
                playersLabel.text(strings.formatPlayersOnline(nextModel.onlinePlayers(), nextModel.maxPlayers()));
                playersLabel.visible(true);
            } else if (!nextModel.statusText().isBlank()) {
                playersLabel.text(nextModel.statusText());
                playersLabel.visible(true);
            } else {
                playersLabel.text("");
                playersLabel.visible(false);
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
            return CursorShape.POINTER;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            leftContentGroup.visual().offsetX(instant ? 0f : hoverAnim.value() * 3f);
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
            if (!Objects.equals(state.selectedServerId().get(), model.id())) {
                state.selectedServerId().set(model.id());
                onSelectionChanged.run();
            }
            if (clickCount >= 2) {
                state.invokeJoinServer(model.id());
            }
            return true;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER) {
                state.selectedServerId().set(model.id());
                onSelectionChanged.run();
                state.invokeJoinServer(model.id());
                return true;
            }
            if (keyCode == KeyCode.SPACE) {
                state.selectedServerId().set(model.id());
                onSelectionChanged.run();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            boolean light = theme.isLight();
            float hT = hoverAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            Rect r = bounds();

            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = selected ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
                border = selected ? theme.focus() : theme.edge();
            } else if (selected) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), light ? 0.72f : 0.56f),
                    ColorUtil.withAlpha(theme.surfaceHover(), light ? 0.82f : 0.72f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), 0.65f);
            } else {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.surface(), light ? 0.24f : 0.20f),
                    ColorUtil.withAlpha(theme.surfaceHover(), light ? 0.62f : 0.50f),
                    hT
                );
                border = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.edge(), 0.28f),
                    ColorUtil.withAlpha(theme.edge(), 0.72f),
                    hT
                );
            }

            canvas.surface(r, radius, fill, fill, theme.isHighContrast() ? 1.5f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            // Strict Fluent Selection Indicator: 3px left vertical pill ONLY when selected == true.
            if (selected) {
                float barH = Math.max(22f, r.height() * 0.54f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillColor = theme.isHighContrast() ? theme.focus() : theme.primary();
                canvas.surface(indicator, 0f, pillColor, pillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }

        @Override
        protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(bounds(), ctx.theme().focus(), 2f, 2f);
            }
        }
    }
}

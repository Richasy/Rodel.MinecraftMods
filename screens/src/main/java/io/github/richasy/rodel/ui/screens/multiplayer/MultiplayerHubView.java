package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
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
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Declarative Master-Detail Multiplayer Hub workbench featuring live server search &amp; filtering,
 * semantic latency badges, a rich right-hand server inspector with inline resource-pack policy
 * controls, and zero-hop inline {@link ModalDialog} flows for Direct Connect, Add, Edit, and Remove.
 */
public final class MultiplayerHubView {
    private static final int MAX_VISIBLE_PLAYER_CHIPS = 16;

    private MultiplayerHubView() {}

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
        boolean compact = logicalWidth < 960f;
        MultiplayerStrings strings = state.strings();

        Box root = Ui.column()
            .id("mp-root")
            .fillSize()
            .background(UiTheme::surfaceBottomSheen);

        // --- 1. Left Master List & Empty State ---
        Box serverListContainer = Ui.column()
            .id("mp-server-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 14f, 16f, 14f)
            .gap(8f);

        EmptyState listEmpty = Ui.emptyState(
            IconId.SERVER,
            strings.emptyServersTitle(),
            strings.emptyServersDescription()
        ).id("mp-empty-state");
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

        Box leftPane = Ui.column()
            .id("mp-list-pane")
            .grow(compact ? 52f : 58f)
            .minWidth(0f)
            .heightPercent(1f)
            .children(listScroll);

        // --- 2. Right Inspector Pane ---
        EmptyState inspectorEmpty = Ui.emptyState(
            IconId.SERVER,
            strings.selectServerTitle(),
            strings.selectServerDescription()
        )
            .id("mp-inspector-empty")
            .grow(1f);

        ImageView inspectorIcon = Ui.image(null)
            .id("mp-inspector-icon")
            .size(64f, 64f)
            .shrink(0f)
            .fallbackIcon(IconId.SERVER);

        Label inspectorName = Ui.label("")
            .id("mp-inspector-name")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(18f)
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
            .gap(14f)
            .alignItems(FlexAlign.CENTER)
            .children(
                inspectorIcon,
                Ui.column()
                    .grow(1f)
                    .minWidth(0f)
                    .gap(4f)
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
                    .quiet(),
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
                    .quiet(),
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

        BevelButton joinButton = Ui.accentButton(strings.joinServerLabel())
            .id("mp-inspector-join")
            .leadingIcon(IconId.PLAY)
            .widthPercent(1f)
            .height(42f)
            .fontSize(15f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null) {
                    state.invokeJoinServer(selected.id());
                }
            });

        BevelButton moveUpBtn = Ui.iconButton(IconId.ARROW_UP, strings.moveUpTooltip())
            .id("mp-inspector-move-up")
            .size(34f, 34f)
            .iconSize(15f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    state.invokeReorderServer(selected.id(), -1);
                }
            });

        BevelButton moveDownBtn = Ui.iconButton(IconId.ARROW_DOWN, strings.moveDownTooltip())
            .id("mp-inspector-move-down")
            .size(34f, 34f)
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
            .height(34f)
            .fontSize(13f)
            .horizontalPadding(12f)
            .onClick(() -> {
                ServerEntryModel selected = state.selectedServer();
                if (selected != null && !selected.lan()) {
                    openEditServerDialog(root, state, selected);
                }
            });

        BevelButton removeBtn = Ui.criticalButton(strings.removeLabel())
            .id("mp-inspector-delete")
            .leadingIcon(IconId.DELETE)
            .height(34f)
            .fontSize(13f)
            .horizontalPadding(12f)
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

        Box inspectorContent = Ui.column()
            .id("mp-inspector-content")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 18f)
            .gap(14f)
            .children(
                inspectorHero,
                Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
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

        Box rightPane = Ui.column()
            .id("mp-inspector-pane")
            .grow(compact ? 48f : 42f)
            .minWidth(compact ? 280f : 340f)
            .heightPercent(1f)
            .background(UiTheme::surfaceTopSheen)
            .children(inspectorScroll);

        // --- 3. Header Bar + Filter Strip ---
        SyncSlot syncSlot = new SyncSlot();

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("mp-search")
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 168f : 236f)
            .onChange(q -> {
                state.searchQuery().set(q);
                listScroll.setScrollY(0f);
                syncSlot.run();
            });

        BevelButton refreshBtn = compact
            ? Ui.iconButton(IconId.REFRESH, strings.refreshLabel())
                .id("mp-refresh")
                .size(34f, 34f)
                .iconSize(16f)
                .onClick(state::invokeRefresh)
            : Ui.button(strings.refreshLabel())
                .id("mp-refresh")
                .leadingIcon(IconId.REFRESH)
                .height(34f)
                .fontSize(13f)
                .horizontalPadding(12f)
                .onClick(state::invokeRefresh);

        BevelButton directConnectBtn = Ui.button(strings.directConnectLabel())
            .id("mp-direct-connect")
            .leadingIcon(IconId.FLASH)
            .height(34f)
            .fontSize(13f)
            .horizontalPadding(12f)
            .onClick(() -> openDirectConnectDialog(root, state));

        BevelButton addServerBtn = Ui.accentButton(strings.addServerLabel())
            .id("mp-add-server")
            .leadingIcon(IconId.ADD)
            .height(34f)
            .fontSize(13f)
            .horizontalPadding(14f)
            .onClick(() -> openAddServerDialog(root, state));

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        BevelButton themeButton = Ui.iconButton(
            initialDark ? IconId.THEME_LIGHT : IconId.THEME_DARK,
            initialThemeTip
        )
            .id("mp-theme-toggle")
            .subtle()
            .size(34f, 34f)
            .onClick(state::invokeToggleTheme);

        Box headerBar = Ui.row()
            .id("mp-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(16f, 0f, 16f, 0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .background(UiTheme::surfaceTopSheen)
            .children(
                Ui.subtleButton(strings.backLabel())
                    .id("mp-back")
                    .leadingIcon(IconId.ARROW_LEFT)
                    .height(34f)
                    .horizontalPadding(12f)
                    .onClick(state::invokeBack),
                Ui.label(strings.title())
                    .id("mp-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(16.5f),
                Ui.spacer(),
                searchBox,
                refreshBtn,
                directConnectBtn,
                addServerBtn,
                themeButton
            );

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
            .padding(16f, 8f, 16f, 8f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .background(UiTheme::surfaceTopSheen)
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
                // Theme toggle icon/tooltip
                boolean dark = state.themeMode().get() == ThemeMode.DARK;
                String tip = dark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
                themeButton.leadingIcon(dark ? IconId.THEME_LIGHT : IconId.THEME_DARK).label(tip).tooltip(tip);

                // Filter control + LAN scanning indicator
                filterControl.select(state.filterMode().get());
                lanScanningBadge.visible(Boolean.TRUE.equals(state.scanningLan().get()));

                List<ServerEntryModel> visibleServers = state.filteredServers();
                String currentSelectedId = state.selectedServerId().get();

                // Ensure selection stays valid when current selection disappears from full list
                ServerEntryModel selectedModel = state.selectedServer();
                if (selectedModel == null && !visibleServers.isEmpty()) {
                    selectedModel = visibleServers.getFirst();
                    currentSelectedId = selectedModel.id();
                    state.selectedServerId().set(currentSelectedId);
                }

                // Determine if row sequence changed (rebuild list children only when order/membership changed)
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

                // Empty state when no servers match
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

                // Inspector synchronization
                if (selectedModel == null) {
                    inspectorEmpty.visible(true);
                    inspectorContent.visible(false);
                } else {
                    inspectorEmpty.visible(false);
                    inspectorContent.visible(true);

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

                    // Multi-line MOTD lines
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

                    // Player sample badges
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

                    // Saved-server-only inline policy & management actions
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
            .children(
                leftPane,
                Ui.box().width(1f).heightPercent(1f).background(t -> t.semantics().divider()),
                rightPane
            );

        syncView.run();

        return root.children(
            headerBar,
            Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
            filterStrip,
            Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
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
            .secondaryAction(strings.cancelLabel(), null)
            .primaryAction(strings.connectActionLabel(), submit, false);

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
            .secondaryAction(strings.cancelLabel(), null)
            .primaryAction(strings.addServerLabel(), submit, false);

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
            .secondaryAction(strings.cancelLabel(), null)
            .primaryAction(strings.saveLabel(), submit, false);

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
            .secondaryAction(strings.cancelLabel(), null)
            .criticalAction(strings.removeLabel(), () -> state.invokeDeleteServer(server.id()));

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

    /**
     * Subtle architectural container card for inspector subsections (MOTD, player sample, pack policy).
     */
    private static final class SectionCard extends UiNode<SectionCard> {
        private SectionCard() {
            column();
            widthPercent(1f);
            shrink(0f);
            padding(12f, 10f, 12f, 10f);
            gap(8f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int bg = theme.isHighContrast() ? theme.surface() : sem.inputSurface();
            int border = theme.isHighContrast() ? theme.edge() : sem.divider();
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Interactive server list card honoring strict Fluent Selection Indicator discipline:
     * renders the 3px left vertical pill STRICTLY when {@code selected == true}, never on hover.
     */
    private static final class ServerRowNode extends UiNode<ServerRowNode> {
        private final MultiplayerHubState state;
        private final MultiplayerStrings strings;
        private final Runnable onSelectionChanged;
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
            height(68f);
            shrink(0f);
            padding(14f, 10f, 14f, 10f);
            gap(12f);
            alignItems(FlexAlign.CENTER);

            this.iconView = Ui.image(initialModel.iconHandle())
                .id("mp-server-icon-" + suffix)
                .size(44f, 44f)
                .shrink(0f)
                .fallbackIcon(initialModel.lan() ? IconId.WIFI : IconId.SERVER);

            this.nameLabel = Ui.label("")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(14f)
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
                .gap(3f)
                .justifyContent(Justify.CENTER)
                .children(nameLabel, summaryLabel);

            Box rightCol = Ui.column()
                .shrink(0f)
                .gap(4f)
                .alignItems(FlexAlign.END)
                .justifyContent(Justify.CENTER)
                .children(latencyBadge, playersLabel);

            children(iconView, middleCol, rightCol);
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
            SemanticPalette sem = theme.semantics();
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
                    ColorUtil.withAlpha(theme.selectionSurface(), 0.62f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.80f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), 0.65f);
            } else {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.surface(), 0.72f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.72f),
                    hT
                );
                border = ColorUtil.lerp(sem.divider(), theme.edge(), hT);
            }

            canvas.surface(r, radius, fill, fill, theme.isHighContrast() ? 1.5f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            // Strict Fluent Selection Indicator: 3px left vertical pill ONLY when selected == true.
            if (selected) {
                float barH = Math.max(20f, r.height() * 0.54f);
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

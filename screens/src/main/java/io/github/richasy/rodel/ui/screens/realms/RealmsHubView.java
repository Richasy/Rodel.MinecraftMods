package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.ingame.InGameOrnamentSlab;
import io.github.richasy.rodel.ui.screens.social.PlayerAvatarNode;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.List;

/**
 * Living Game UI master-detail workbench for {@code RealmsMainScreen}.
 */
public final class RealmsHubView {
    private static final int MAX_VISIBLE_PLAYERS = 12;

    private RealmsHubView() {}

    public static Box compose(RealmsHubState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float paneGap = compact ? 14f : 20f;
        RealmsHubState.Strings s = state.strings();

        Box root = Ui.box()
            .id("realms-hub-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("realms-hub-backdrop");

        // --- Header Actions ---
        EditorialButton joinCodeBtn = Ui.editorialButton(s.joinCodeLabel())
            .id("realms-hub-join-code")
            .variant(Variant.MATTE_OUTLINE)
            .icon(IconId.LINK)
            .height(36f)
            .fontSize(12.5f)
            .onClick(state::openJoinCode);

        EditorialButton invitesBtn = Ui.editorialButton(s.pendingInvitesLabel())
            .id("realms-hub-invites")
            .variant(Variant.MATTE_OUTLINE)
            .icon(IconId.PEOPLE)
            .height(36f)
            .fontSize(12.5f)
            .onClick(state::openPendingInvites);

        EditorialButton newsBtn = Ui.editorialButton(s.newsLabel())
            .id("realms-hub-news")
            .variant(Variant.MATTE_OUTLINE)
            .icon(IconId.BOOK_OPEN)
            .height(36f)
            .fontSize(12.5f)
            .onClick(state::openNews);

        EditorialButton addRealmBtn = Ui.editorialButton(s.addRealmLabel())
            .id("realms-hub-add")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CROWN)
            .height(36f)
            .fontSize(12.5f)
            .onClick(state::addRealm);

        BevelButton refreshBtn = Ui.iconButton(IconId.REFRESH, s.refreshTooltip())
            .id("realms-hub-refresh")
            .size(36f, 36f)
            .onClick(state::refresh);

        Box header = EditorialHeader.builder(s.title())
            .id("realms-hub-header")
            .eyebrow(s.eyebrow())
            .eyebrowId("realms-hub-eyebrow")
            .titleId("realms-hub-title")
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-hub-back", s.backTooltip(), state::back)
            .rightContent(
                compact
                    ? new io.github.richasy.rodel.ui.core.layout.UiNode<?>[] { joinCodeBtn, invitesBtn, addRealmBtn, refreshBtn }
                    : new io.github.richasy.rodel.ui.core.layout.UiNode<?>[] { joinCodeBtn, invitesBtn, newsBtn, addRealmBtn, refreshBtn }
            )
            .build();

        // --- Notifications Banner Container ---
        Box notificationsStrip = Ui.column()
            .id("realms-hub-notifications")
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f);

        // --- Left Pane: Search + Filter + Realm List ---
        TextInput searchBox = Ui.searchBox(s.searchPlaceholder())
            .id("realms-hub-search")
            .frosted(true)
            .widthPercent(1f)
            .height(36f)
            .onChange(state::updateSearchQuery);

        List<SegmentedControl.Item<RealmsModels.RealmFilter>> filterItems = List.of(
            SegmentedControl.Item.of(RealmsModels.RealmFilter.ALL, s.filterAll()),
            SegmentedControl.Item.of(RealmsModels.RealmFilter.OWNED, s.filterOwned()),
            SegmentedControl.Item.of(RealmsModels.RealmFilter.INVITED, s.filterInvited()),
            SegmentedControl.Item.of(RealmsModels.RealmFilter.SNAPSHOT, s.filterSnapshot())
        );
        SegmentedControl<RealmsModels.RealmFilter> filterControl = Ui.segmented(filterItems, state.filter().get())
            .id("realms-hub-filter")
            .widthPercent(1f)
            .fontSize(11.5f)
            .onChange(state::updateFilter);

        Box toolbar = Ui.column()
            .id("realms-hub-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 14f, 14f, 12f)
            .gap(10f)
            .children(searchBox, filterControl);

        Box listContainer = Ui.column()
            .id("realms-hub-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 10f, 12f, 14f)
            .gap(8f);

        ScrollArea listScroll = Ui.scrollArea()
            .id("realms-hub-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(listContainer);

        RealmsChrome.FrostedPane leftPane = new RealmsChrome.FrostedPane()
            .id("realms-hub-left-pane")
            .grow(compact ? 48f : 44f)
            .minWidth(280f)
            .heightPercent(1f)
            .children(toolbar, DialogChrome.hairline(), listScroll);

        // --- Right Pane: Sovereign Crown Inspector ---
        Box inspectorBody = Ui.column()
            .id("realms-hub-inspector-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(22f, 20f, 22f, 20f)
            .gap(16f);

        ScrollArea inspectorScroll = Ui.scrollArea()
            .id("realms-hub-inspector-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(inspectorBody);

        InGameOrnamentSlab rightPane = RealmsChrome.crownSlab(ContainerOrnamentPayload.ROLE_HERO)
            .id("realms-hub-inspector-pane")
            .grow(compact ? 52f : 56f)
            .minWidth(300f)
            .heightPercent(1f)
            .children(inspectorScroll);

        Box splitStage = (ultraNarrow ? Ui.column() : Ui.row())
            .id("realms-hub-stage")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .gap(paneGap)
            .children(leftPane, rightPane);

        Box shell = Ui.column()
            .id("realms-hub-shell")
            .fillSize()
            .children(
                header,
                Ui.column()
                    .grow(1f)
                    .widthPercent(1f)
                    .minHeight(0f)
                    .padding(sideInset, 4f, sideInset, bottomInset)
                    .gap(12f)
                    .children(notificationsStrip, splitStage)
            );

        Runnable syncAll = () -> {
            int inviteCount = state.pendingInvitesCount().get();
            invitesBtn.label(inviteCount > 0 ? s.pendingInvitesLabel() + " (" + inviteCount + ")" : s.pendingInvitesLabel());
            newsBtn.variant(state.hasUnreadNews().get() ? Variant.PRIMARY_SOLID : Variant.MATTE_OUTLINE);

            rebuildNotifications(notificationsStrip, state);
            rebuildList(listContainer, state);
            rebuildInspector(inspectorBody, state);
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        return root.children(backdrop, shell);
    }

    private static void rebuildNotifications(Box strip, RealmsHubState state) {
        strip.clearChildren();
        List<RealmsModels.NotificationItem> items = state.notifications().get();
        strip.visible(!items.isEmpty());
        for (RealmsModels.NotificationItem item : items) {
            InfoBar bar = Ui.infoBar(InfoBar.Tone.INFO, item.title(), item.message())
                .id("realms-notif-" + item.id())
                .closable(item.dismissable())
                .onClose(() -> state.dismissNotification(item.id()));
            if (item.actionLabel() != null && !item.actionLabel().isBlank()) {
                bar.action(item.actionLabel(), () -> state.openNotification(item.id()));
            }
            strip.add(bar);
        }
    }

    private static void rebuildList(Box listContainer, RealmsHubState state) {
        listContainer.clearChildren();
        RealmsHubState.Strings s = state.strings();
        List<RealmsModels.RealmSummary> allRealms = state.realms().get();
        List<RealmsModels.RealmSummary> visible = state.filteredRealms();

        if (state.loading().get() && allRealms.isEmpty()) {
            Box loadingBox = Ui.column()
                .widthPercent(1f)
                .padding(16f, 28f, 16f, 28f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.label(s.loadingLabel())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(13f)
                        .muted(),
                    Ui.indeterminateProgressBar()
                        .width(180f)
                        .barHeight(4f)
                );
            listContainer.add(loadingBox);
            return;
        }

        if (allRealms.isEmpty()) {
            EmptyState empty = Ui.emptyState(IconId.CROWN, s.emptyTitle(), s.emptyDesc())
                .id("realms-hub-empty")
                .framed(false);
            listContainer.add(empty);
            return;
        }

        if (visible.isEmpty()) {
            EmptyState noMatches = Ui.emptyState(IconId.SEARCH, s.noMatchesTitle(), s.noMatchesDesc())
                .id("realms-hub-no-matches")
                .framed(false);
            listContainer.add(noMatches);
            return;
        }

        RealmsModels.RealmSummary selected = state.selectedRealm();
        long selectedId = selected != null ? selected.id() : -1L;
        for (RealmsModels.RealmSummary realm : visible) {
            boolean isSelected = realm.id() == selectedId;
            Box titleRow = Ui.row()
                .widthPercent(1f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.label(realm.name().isBlank() ? s.statusUninitialized() : realm.name())
                        .fontRole(FontRole.UI_BOLD)
                        .fontSize(14f)
                        .grow(1f)
                        .minWidth(0f),
                    Ui.badge(state.statusLabel(realm.status()), RealmsChrome.statusTone(realm.status()))
                );

            Box metaRow = Ui.row()
                .widthPercent(1f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER);
            if (!realm.owner().isBlank()) {
                metaRow.add(
                    Ui.label(s.ownerLabel() + " · " + realm.owner())
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(12f)
                        .muted()
                        .shrink(1f)
                        .minWidth(0f)
                );
            }
            if (!realm.version().isBlank()) {
                metaRow.add(Ui.badge(realm.version(), realm.compatible() ? Badge.Tone.NEUTRAL : Badge.Tone.WARNING));
            }
            if (realm.onlineCount() > 0) {
                metaRow.add(Ui.badge(state.formatOnlineCount(realm.onlineCount()), Badge.Tone.SUCCESS));
            }
            if (realm.hardcore()) {
                metaRow.add(Ui.badge(s.badgeHardcore(), Badge.Tone.CRITICAL));
            }
            if (realm.minigame()) {
                metaRow.add(Ui.badge(s.badgeMinigame(), Badge.Tone.INFO));
            }
            if (realm.snapshot()) {
                metaRow.add(Ui.badge(s.badgeSnapshot(), Badge.Tone.ACCENT));
            }

            Box cardContent = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(5f)
                .children(titleRow, metaRow);

            RealmsChrome.SelectableRowCard card = new RealmsChrome.SelectableRowCard()
                .id("realm-row-" + realm.id())
                .selected(isSelected)
                .padding(14f, 11f, 14f, 11f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .onClick(() -> state.selectRealm(realm.id()))
                .onDoubleClick(() -> {
                    state.selectRealm(realm.id());
                    state.playSelected();
                })
                .children(
                    new PlayerAvatarNode(
                        realm.owner().isBlank() ? realm.name() : realm.owner(),
                        36f,
                        realm.status() == RealmsModels.RealmStatus.OPEN
                            ? PlayerAvatarNode.StatusDot.ONLINE
                            : PlayerAvatarNode.StatusDot.OFFLINE
                    ),
                    cardContent
                );
            listContainer.add(card);
        }
    }

    private static void rebuildInspector(Box body, RealmsHubState state) {
        body.clearChildren();
        RealmsHubState.Strings s = state.strings();
        RealmsModels.RealmSummary sel = state.selectedRealm();
        if (sel == null) {
            Box emptyCol = Ui.column()
                .widthPercent(1f)
                .padding(12f, 36f, 12f, 24f)
                .gap(16f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.emptyState(IconId.CROWN, s.selectPromptTitle(), s.selectPromptDesc()).framed(false),
                    Ui.editorialButton(s.learnMoreLabel())
                        .id("realms-hub-learn-more")
                        .variant(Variant.MATTE_OUTLINE)
                        .icon(IconId.INFO)
                        .height(36f)
                        .onClick(state::learnMore)
                );
            body.add(emptyCol);
            return;
        }

        Box badgeStrip = Ui.row()
            .widthPercent(1f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(Ui.badge(state.statusLabel(sel.status()), RealmsChrome.statusTone(sel.status())));
        if (!sel.version().isBlank()) {
            badgeStrip.add(Ui.badge(sel.version(), sel.compatible() ? Badge.Tone.NEUTRAL : Badge.Tone.WARNING));
        }
        if (sel.hardcore()) {
            badgeStrip.add(Ui.badge(s.badgeHardcore(), Badge.Tone.CRITICAL));
        }
        if (sel.minigame()) {
            badgeStrip.add(Ui.badge(sel.minigameName().isBlank() ? s.badgeMinigame() : sel.minigameName(), Badge.Tone.INFO));
        }
        if (sel.snapshot()) {
            badgeStrip.add(Ui.badge(s.badgeSnapshot(), Badge.Tone.ACCENT));
        }

        Box heroHeader = Ui.row()
            .widthPercent(1f)
            .gap(14f)
            .alignItems(FlexAlign.CENTER)
            .children(
                new PlayerAvatarNode(
                    sel.owner().isBlank() ? sel.name() : sel.owner(),
                    52f,
                    sel.status() == RealmsModels.RealmStatus.OPEN
                        ? PlayerAvatarNode.StatusDot.ONLINE
                        : PlayerAvatarNode.StatusDot.OFFLINE
                ),
                Ui.column()
                    .grow(1f)
                    .minWidth(0f)
                    .gap(6f)
                    .children(
                        Ui.label(sel.name().isBlank() ? s.statusUninitialized() : sel.name())
                            .id("realms-inspector-name")
                            .fontRole(FontRole.UI_BOLD)
                            .fontSize(21f)
                            .widthPercent(1f),
                        badgeStrip
                    )
            );
        body.add(heroHeader);

        if (!sel.motd().isBlank()) {
            body.add(
                new ConfirmDialogView.WrappedCopyNode(sel.motd(), 13.5f, UiTheme::muted)
                    .id("realms-inspector-motd")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        if (!sel.compatible()) {
            body.add(
                Ui.infoBar(InfoBar.Tone.WARNING, s.incompatibleWarningTitle(), s.incompatibleWarningDesc())
                    .closable(false)
            );
        }

        body.add(DialogChrome.hairline());

        // Metadata strip
        DialogChrome.FlatInsetCard metaCard = new DialogChrome.FlatInsetCard(true)
            .widthPercent(1f)
            .column()
            .children(
                RealmsChrome.keyValueRow(s.ownerLabel(), sel.owner().isBlank() ? "-" : sel.owner()),
                DialogChrome.hairline(),
                RealmsChrome.keyValueRow(s.onlinePlayersHeading(), state.formatOnlineCount(sel.onlineCount()))
            );
        body.add(metaCard);

        // Online players chips
        if (!sel.onlinePlayers().isEmpty()) {
            Box playerRow = Ui.row()
                .widthPercent(1f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER);
            int count = Math.min(MAX_VISIBLE_PLAYERS, sel.onlinePlayers().size());
            for (int i = 0; i < count; i++) {
                String playerName = sel.onlinePlayers().get(i);
                Box chip = Ui.row()
                    .padding(6f, 4f, 8f, 4f)
                    .gap(6f)
                    .alignItems(FlexAlign.CENTER)
                    .shrink(0f)
                    .background(UiTheme::surfaceTopSheen)
                    .children(
                        new PlayerAvatarNode(playerName, 24f, PlayerAvatarNode.StatusDot.ONLINE),
                        Ui.label(playerName).fontRole(FontRole.UI_SEMIBOLD).fontSize(12f)
                    );
                playerRow.add(chip);
            }
            body.add(playerRow);
        }

        body.add(DialogChrome.hairline());

        // Primary & secondary actions
        Box actions = Ui.row()
            .id("realms-inspector-actions")
            .widthPercent(1f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER);

        EditorialButton playBtn = Ui.editorialButton(s.playLabel())
            .id("realms-action-play")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.PLAY)
            .grow(1f)
            .minWidth(120f)
            .height(40f)
            .fontSize(14f)
            .enabled(sel.playable())
            .onClick(state::playSelected);
        actions.add(playBtn);

        if (sel.configurable()) {
            actions.add(
                Ui.button(s.configureLabel())
                    .id("realms-action-configure")
                    .leadingIcon(IconId.WRENCH)
                    .height(40f)
                    .fontSize(13f)
                    .horizontalPadding(16f)
                    .onClick(state::configureSelected)
            );
        }
        if (sel.renewable()) {
            actions.add(
                Ui.accentButton(s.renewLabel())
                    .id("realms-action-renew")
                    .leadingIcon(IconId.CROWN)
                    .height(40f)
                    .fontSize(13f)
                    .horizontalPadding(16f)
                    .onClick(state::renewSelected)
            );
        }
        if (sel.leavable()) {
            actions.add(
                Ui.criticalButton(s.leaveLabel())
                    .id("realms-action-leave")
                    .leadingIcon(IconId.EXIT)
                    .height(40f)
                    .fontSize(13f)
                    .horizontalPadding(16f)
                    .onClick(state::leaveSelected)
            );
        }

        body.add(actions);
    }

    public static void registerShortcuts(UiRoot root, RealmsHubState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
        root.shortcuts().register(KeyCode.F5, 0, state::refresh);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-hub-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("realms-hub-header"),
            root.findById("realms-hub-left-pane"),
            root.findById("realms-hub-inspector-pane"),
            snap
        );
    }
}

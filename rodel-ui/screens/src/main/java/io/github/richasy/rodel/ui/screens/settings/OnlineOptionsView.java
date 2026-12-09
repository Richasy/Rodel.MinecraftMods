package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java declarative workbench replacing vanilla {@code OnlineOptionsScreen}.
 */
public final class OnlineOptionsView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private OnlineOptionsView() {}

    public static Box compose(OnlineOptionsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        OnlineOptionsState.Strings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("online-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("online-backdrop");

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "online-header",
                strings.eyebrow(),
                "online-eyebrow",
                strings.title(),
                "online-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "online-back-anchor",
                "online-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeClose
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("online-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("online-eyebrow")
                .titleId("online-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("online-back", strings.backLabel(), state::invokeClose)
                .build();
            floatingBackAnchor = null;
        }

        Box contentColumn = Ui.column()
            .id("online-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f);

        if (state.offlineRestricted()) {
            contentColumn.add(
                Ui.infoBar(InfoBar.Tone.INFO, strings.friendsSectionTitle(), strings.offlineNote())
                    .id("online-offline-bar")
                    .closable(false)
            );
        }

        // --- 1. Friends Group ---
        boolean friendsEnabled = Boolean.TRUE.equals(state.friendsListEnabled().get());
        boolean friendDependentActive = state.isFriendControlsActive();

        ToggleSwitch friendsListToggle = Ui.toggle(friendsEnabled)
            .id("online-friends-list-toggle")
            .enabled(!state.offlineRestricted())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.requestFriendsListToggle(val);
                }
            });

        ToggleSwitch allowRequestsToggle = Ui.toggle(Boolean.TRUE.equals(state.allowFriendRequests().get()))
            .id("online-allow-requests-toggle")
            .enabled(friendDependentActive)
            .onChange(val -> {
                if (!syncing[0]) {
                    state.requestAllowFriendRequestsToggle(val);
                }
            });

        ToggleSwitch inGameNotifsToggle = Ui.toggle(Boolean.TRUE.equals(state.inGameNotifications().get()))
            .id("online-ingame-notifs-toggle")
            .enabled(friendDependentActive)
            .onChange(val -> {
                if (!syncing[0]) {
                    state.requestInGameNotificationsToggle(val);
                }
            });

        SettingGroupCard friendsGroup = Ui.settingGroup(strings.friendsSectionTitle())
            .id("online-friends-group")
            .subtitle(strings.friendsSectionSubtitle())
            .row(
                Ui.settingRow(strings.friendsListLabel())
                    .id("online-friends-list-row")
                    .icon(IconId.PEOPLE)
                    .control(friendsListToggle)
            )
            .row(
                Ui.settingRow(strings.allowFriendRequestsLabel(), strings.allowFriendRequestsDesc())
                    .id("online-allow-requests-row")
                    .icon(IconId.PERSON)
                    .control(allowRequestsToggle)
            )
            .row(
                Ui.settingRow(strings.inGameNotificationsLabel(), strings.inGameNotificationsDesc())
                    .id("online-ingame-notifs-row")
                    .icon(IconId.CHAT)
                    .control(inGameNotifsToggle)
            );

        @Nullable ComboBox<String> presenceCombo;
        @Nullable SettingRow presenceRow;
        if (!state.presenceOptions().isEmpty()) {
            List<ComboBox.Item<String>> items = new ArrayList<>(state.presenceOptions().size());
            for (OnlineOptionsState.PresenceOption opt : state.presenceOptions()) {
                items.add(ComboBox.Item.of(opt.id(), opt.label()));
            }
            String initialId = state.presenceSharingId().get();
            presenceCombo = Ui.comboBox(items, initialId)
                .id("online-presence-combo")
                .frosted(true)
                .height(34f)
                .width(190f)
                .enabled(friendDependentActive)
                .onChange(val -> {
                    if (!syncing[0] && val != null) {
                        state.requestPresenceSharing(val);
                    }
                });
            presenceRow = Ui.settingRow(strings.sharePresenceLabel(), findPresenceDesc(state, initialId))
                .id("online-presence-row")
                .icon(IconId.EYE)
                .control(presenceCombo);
            friendsGroup.row(presenceRow);
        } else {
            presenceCombo = null;
            presenceRow = null;
        }

        BevelButton xboxBtn = Ui.button(strings.xboxPrivacyAction())
            .id("online-xbox-btn")
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeOpenXboxPrivacy);

        friendsGroup.row(
            Ui.settingRow(strings.xboxPrivacyLabel(), strings.xboxPrivacyDesc())
                .id("online-xbox-row")
                .icon(IconId.SHIELD)
                .control(xboxBtn)
        );
        contentColumn.add(friendsGroup);

        // --- 2. Servers Group ---
        ToggleSwitch serverListingToggle = Ui.toggle(Boolean.TRUE.equals(state.allowServerListing().get()))
            .id("online-server-listing-toggle")
            .onChange(val -> {
                if (!syncing[0]) {
                    state.requestAllowServerListingToggle(val);
                }
            });

        SettingGroupCard serversGroup = Ui.settingGroup(strings.serversSectionTitle())
            .id("online-servers-group")
            .subtitle(strings.serversSectionSubtitle())
            .row(
                Ui.settingRow(strings.allowServerListingLabel(), strings.allowServerListingDesc())
                    .id("online-server-listing-row")
                    .icon(IconId.SERVER)
                    .control(serverListingToggle)
            );
        contentColumn.add(serversGroup);

        // --- 3. Realms Group ---
        ToggleSwitch realmsToggle = Ui.toggle(Boolean.TRUE.equals(state.realmsNotifications().get()))
            .id("online-realms-toggle")
            .onChange(val -> {
                if (!syncing[0]) {
                    state.requestRealmsNotificationsToggle(val);
                }
            });

        SettingGroupCard realmsGroup = Ui.settingGroup(strings.realmsSectionTitle())
            .id("online-realms-group")
            .subtitle(strings.realmsSectionSubtitle())
            .row(
                Ui.settingRow(strings.realmsNotificationsLabel(), strings.realmsNotificationsDesc())
                    .id("online-realms-row")
                    .icon(IconId.GLOBE)
                    .control(realmsToggle)
            );
        contentColumn.add(realmsGroup);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("online-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("online-stage")
            .fillSize()
            .children(headerBar, scrollArea);

        state.setViewSyncHook(() -> {
            syncing[0] = true;
            try {
                boolean listOn = Boolean.TRUE.equals(state.friendsListEnabled().get());
                boolean depActive = state.isFriendControlsActive();
                friendsListToggle.checked(listOn).enabled(!state.offlineRestricted());
                allowRequestsToggle.checked(Boolean.TRUE.equals(state.allowFriendRequests().get())).enabled(depActive);
                inGameNotifsToggle.checked(Boolean.TRUE.equals(state.inGameNotifications().get())).enabled(depActive);
                if (presenceCombo != null && presenceRow != null) {
                    String sel = state.presenceSharingId().get();
                    presenceCombo.select(sel).enabled(depActive);
                    presenceRow.description(findPresenceDesc(state, sel));
                }
                serverListingToggle.checked(Boolean.TRUE.equals(state.allowServerListing().get()));
                realmsToggle.checked(Boolean.TRUE.equals(state.realmsNotifications().get()));
            } finally {
                syncing[0] = false;
            }
        });

        if (floatingBackAnchor != null) {
            return root.children(backdrop, mainStage, floatingBackAnchor);
        }
        return root.children(backdrop, mainStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("online-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("online-header"),
            root.findById("online-content-column"),
            null,
            snap
        );
    }

    private static @Nullable String findPresenceDesc(OnlineOptionsState state, @Nullable String id) {
        if (id == null) {
            return null;
        }
        for (OnlineOptionsState.PresenceOption opt : state.presenceOptions()) {
            if (opt.id().equals(id)) {
                return opt.description();
            }
        }
        return null;
    }
}

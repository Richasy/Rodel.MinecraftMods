package io.github.richasy.rodel.ui.screens.social;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.FriendEntryModel;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.LoadState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.RequestEntryModel;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.Strings;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.Tab;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-page split-centered frosted workbench replacing vanilla {@code FriendsOverlayScreen},
 * uniting the Friends list, Add Friend input, live presence badges, and Pending incoming/outgoing
 * requests without a redundant bottom action bar.
 */
public final class FriendsOverlayView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private FriendsOverlayView() {}

    public static Box compose(FriendsOverlayState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        Strings strings = state.strings();

        Box root = Ui.box()
            .id("friends-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("friends-backdrop");

        Badge countBadge = Ui.badge(formatHeaderBadge(state))
            .id("friends-count-badge")
            .tone(Badge.Tone.NEUTRAL)
            .shrink(0f);

        BevelButton manageAccountBtn = Ui.button(strings.manageAccountLabel())
            .id("friends-account-btn")
            .subtle()
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeManageAccount);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "friends-header",
                strings.eyebrow(),
                "friends-eyebrow",
                strings.title(),
                "friends-title",
                countBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f,
                manageAccountBtn
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "friends-back-anchor",
                "friends-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeClose
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("friends-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("friends-eyebrow")
                .titleId("friends-title")
                .badge(countBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("friends-back", strings.backLabel(), state::invokeClose)
                .rightAction(manageAccountBtn)
                .build();
            floatingBackAnchor = null;
        }

        // --- Controls Bar (Tabs + Stable Add Friend Card) ---
        TabStrip<Tab> tabs = Ui.tabStrip(buildTabs(state), state.activeTab().get())
            .id("friends-tabs")
            .flushStart(true)
            .onSelect(state::setTab);

        TextInput addFriendInput = Ui.textInput()
            .id("friends-add-input")
            .placeholder(strings.addFriendPlaceholder())
            .text(state.addFriendInput().get())
            .leadingIcon(IconId.PERSON)
            .clearable(true)
            .maxLength(16)
            .frosted(true)
            .grow(1f)
            .minWidth(0f)
            .height(34f)
            .onChange(state::setAddFriendInput)
            .onSubmit(ignored -> state.invokeSendRequest());

        BevelButton sendBtn = Ui.button(strings.sendRequestLabel())
            .id("friends-add-btn")
            .accent()
            .leadingIcon(IconId.ADD)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeSendRequest);

        BevelButton copySelfBtn = Ui.button(state.selfUsername())
            .id("friends-copy-self-btn")
            .subtle()
            .leadingIcon(IconId.COPY)
            .height(28f)
            .fontSize(12f)
            .horizontalPadding(10f)
            .shrink(0f)
            .tooltip(strings.copyTooltip())
            .onClick(state::invokeCopySelfUsername);

        Box selfNameRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.label(strings.myProfilePrefix())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .color(t -> t.muted())
                    .shrink(0f),
                copySelfBtn
            );

        Label addFeedbackLabel = Ui.label("")
            .id("friends-add-feedback")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f)
            .color(t -> t.semantics().critical())
            .widthPercent(1f);
        addFeedbackLabel.visible(false);

        Box addRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(addFriendInput, sendBtn);

        Box addInner = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 12f, 16f, 12f)
            .gap(10f)
            .children(addRow, addFeedbackLabel);
        if (!state.selfUsername().isBlank()) {
            addInner.add(selfNameRow);
        }

        SettingGroupCard addFriendCard = Ui.settingGroup(strings.addFriendTitle())
            .id("friends-add-card")
            .subtitle(strings.addFriendSubtitle())
            .row(addInner);

        // Dynamic list container updated in-place so typing never blurs the Add Friend input
        Box dynamicContainer = Ui.column()
            .id("friends-dynamic-body")
            .widthPercent(1f)
            .shrink(0f)
            .gap(16f);

        Box contentColumn = Ui.column()
            .id("friends-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(14f)
            .children(tabs, addFriendCard, dynamicContainer);

        Runnable syncAll = () -> {
            Tab active = state.activeTab().get();
            LoadState load = state.loadState().get();

            countBadge.text(formatHeaderBadge(state));
            tabs.tabs(buildTabs(state));
            tabs.select(active);

            boolean showAddCard = active == Tab.FRIENDS && load == LoadState.READY;
            addFriendCard.visible(showAddCard);
            boolean busy = Boolean.TRUE.equals(state.addFriendBusy().get());
            sendBtn.enabled(!busy);
            addFriendInput.enabled(!busy);
            if (!addFriendInput.text().equals(state.addFriendInput().get())) {
                addFriendInput.text(state.addFriendInput().get());
            }
            String fb = state.addFriendFeedback().get();
            addFeedbackLabel.text(fb);
            addFeedbackLabel.visible(!fb.isBlank());

            boolean copied = Boolean.TRUE.equals(state.copiedFeedback().get());
            copySelfBtn.label(copied ? strings.copiedLabel() : state.selfUsername());
            copySelfBtn.leadingIcon(copied ? IconId.CHECK : IconId.COPY);

            List<UiNode<?>> children = new ArrayList<>();
            if (load == LoadState.LOADING) {
                String loadMsg = active == Tab.FRIENDS ? strings.loadingFriendsText() : strings.loadingRequestsText();
                SurfacePanel loadingCard = Ui.panel()
                    .column()
                    .id("friends-loading")
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(24f, 28f, 24f, 28f)
                    .gap(12f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.label(loadMsg)
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(14f),
                        Ui.progressBar(0.0)
                            .indeterminate(true)
                            .width(260f)
                            .barHeight(6f)
                    );
                children.add(loadingCard);
            } else if (load == LoadState.ERROR) {
                String err = state.errorMessage().get();
                children.add(
                    Ui.infoBar(InfoBar.Tone.CRITICAL, strings.title(), err)
                        .id("friends-error-bar")
                        .closable(false)
                );
            } else if (active == Tab.FRIENDS) {
                buildFriendsTabBody(state, children);
            } else {
                buildPendingTabBody(state, children);
            }
            dynamicContainer.clearChildren();
            dynamicContainer.children(children);
        };

        state.setViewSyncHook(syncAll);
        syncAll.run();

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("friends-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("friends-stage")
            .fillSize()
            .children(headerBar, scrollArea);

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
        ScreenMotion.playBackdropCurtain(root.findById("friends-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("friends-header"),
            root.findById("friends-content-column"),
            null,
            snap
        );
    }

    private static void buildFriendsTabBody(FriendsOverlayState state, List<UiNode<?>> out) {
        Strings strings = state.strings();
        List<FriendEntryModel> all = state.friends();
        if (all.isEmpty()) {
            out.add(
                Ui.emptyState(IconId.PEOPLE, strings.emptyFriendsTitle(), strings.emptyFriendsDesc())
                    .id("friends-empty")
                    .framed(true)
            );
            return;
        }

        List<FriendEntryModel> online = new ArrayList<>();
        List<FriendEntryModel> offline = new ArrayList<>();
        for (FriendEntryModel entry : all) {
            if (entry.online()) {
                online.add(entry);
            } else {
                offline.add(entry);
            }
        }

        if (!online.isEmpty()) {
            SettingGroupCard onlineGroup = Ui.settingGroup(strings.onlineSectionTitle() + " (" + online.size() + ")")
                .id("friends-online-group");
            for (FriendEntryModel f : online) {
                onlineGroup.row(buildFriendRow(state, f));
            }
            out.add(onlineGroup);
        }

        if (!offline.isEmpty()) {
            SettingGroupCard offlineGroup = Ui.settingGroup(strings.offlineSectionTitle() + " (" + offline.size() + ")")
                .id("friends-offline-group");
            for (FriendEntryModel f : offline) {
                offlineGroup.row(buildFriendRow(state, f));
            }
            out.add(offlineGroup);
        }
    }

    private static Box buildFriendRow(FriendsOverlayState state, FriendEntryModel friend) {
        Strings strings = state.strings();
        PlayerAvatarNode avatar = new PlayerAvatarNode(
            friend.name(),
            36f,
            friend.online() ? PlayerAvatarNode.StatusDot.ONLINE : PlayerAvatarNode.StatusDot.OFFLINE
        );

        Label nameLabel = Ui.label(friend.name())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .grow(1f)
            .minWidth(0f);

        Badge statusPill = Ui.badge(friend.presenceLabel())
            .tone(friend.online() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL)
            .shrink(0f);

        BevelButton removeBtn = Ui.button("")
            .id("friends-remove-" + friend.id())
            .subtleCritical()
            .iconOnly(true)
            .leadingIcon(IconId.DELETE)
            .size(32f, 32f)
            .iconSize(15f)
            .shrink(0f)
            .enabled(!friend.pendingRemoval())
            .tooltip(strings.removeFriendTooltip())
            .onClick(() -> state.invokeRemoveFriend(friend.id()));

        return Ui.row()
            .id("friends-row-" + friend.id())
            .widthPercent(1f)
            .minHeight(56f)
            .shrink(0f)
            .padding(16f, 10f, 16f, 10f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(avatar, nameLabel, statusPill, removeBtn);
    }

    private static void buildPendingTabBody(FriendsOverlayState state, List<UiNode<?>> out) {
        Strings strings = state.strings();
        List<RequestEntryModel> incoming = state.incomingRequests();
        List<RequestEntryModel> outgoing = state.outgoingRequests();
        if (incoming.isEmpty() && outgoing.isEmpty()) {
            out.add(
                Ui.emptyState(IconId.CHAT, strings.emptyPendingTitle(), strings.emptyPendingDesc())
                    .id("friends-empty")
                    .framed(true)
            );
            return;
        }

        if (!incoming.isEmpty()) {
            SettingGroupCard incomingGroup = Ui.settingGroup(strings.incomingSectionTitle() + " (" + incoming.size() + ")")
                .id("friends-incoming-group");
            for (RequestEntryModel req : incoming) {
                incomingGroup.row(buildIncomingRow(state, req));
            }
            out.add(incomingGroup);
        }

        if (!outgoing.isEmpty()) {
            SettingGroupCard outgoingGroup = Ui.settingGroup(strings.outgoingSectionTitle() + " (" + outgoing.size() + ")")
                .id("friends-outgoing-group");
            for (RequestEntryModel req : outgoing) {
                outgoingGroup.row(buildOutgoingRow(state, req));
            }
            out.add(outgoingGroup);
        }
    }

    private static Box buildIncomingRow(FriendsOverlayState state, RequestEntryModel req) {
        Strings strings = state.strings();
        PlayerAvatarNode avatar = new PlayerAvatarNode(req.name(), 34f, PlayerAvatarNode.StatusDot.NONE);
        Label name = Ui.label(req.name())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .grow(1f)
            .minWidth(0f);

        BevelButton acceptBtn = Ui.button(strings.acceptLabel())
            .id("friends-accept-" + req.id())
            .accent()
            .leadingIcon(IconId.CHECK)
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .enabled(!req.busy())
            .onClick(() -> state.invokeAcceptRequest(req.id()));

        BevelButton declineBtn = Ui.button(strings.declineLabel())
            .id("friends-decline-" + req.id())
            .subtleCritical()
            .leadingIcon(IconId.CLOSE)
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .enabled(!req.busy())
            .onClick(() -> state.invokeDeclineRequest(req.id()));

        return Ui.row()
            .id("friends-incoming-" + req.id())
            .widthPercent(1f)
            .minHeight(54f)
            .shrink(0f)
            .padding(16f, 10f, 16f, 10f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(avatar, name, acceptBtn, declineBtn);
    }

    private static Box buildOutgoingRow(FriendsOverlayState state, RequestEntryModel req) {
        Strings strings = state.strings();
        PlayerAvatarNode avatar = new PlayerAvatarNode(req.name(), 34f, PlayerAvatarNode.StatusDot.NONE);
        Label name = Ui.label(req.name())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .grow(1f)
            .minWidth(0f);

        BevelButton revokeBtn = Ui.button(strings.cancelRequestLabel())
            .id("friends-revoke-" + req.id())
            .subtleCritical()
            .leadingIcon(IconId.DELETE)
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .enabled(!req.busy())
            .onClick(() -> state.invokeRevokeRequest(req.id()));

        return Ui.row()
            .id("friends-outgoing-" + req.id())
            .widthPercent(1f)
            .minHeight(54f)
            .shrink(0f)
            .padding(16f, 10f, 16f, 10f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(avatar, name, revokeBtn);
    }

    private static List<TabStrip.Tab<Tab>> buildTabs(FriendsOverlayState state) {
        Strings strings = state.strings();
        int pendingCount = state.totalPendingCount();
        String pendingLabel = pendingCount > 0
            ? strings.pendingTabLabel() + " (" + pendingCount + ")"
            : strings.pendingTabLabel();
        return List.of(
            TabStrip.Tab.of(Tab.FRIENDS, strings.friendsTabLabel(), IconId.PEOPLE),
            TabStrip.Tab.of(Tab.PENDING, pendingLabel, IconId.CHAT)
        );
    }

    private static String formatHeaderBadge(FriendsOverlayState state) {
        Strings strings = state.strings();
        if (state.activeTab().get() == Tab.PENDING) {
            return String.format(strings.pendingCountFormat(), state.totalPendingCount());
        }
        return String.format(strings.friendsCountFormat(), state.friends().size());
    }
}

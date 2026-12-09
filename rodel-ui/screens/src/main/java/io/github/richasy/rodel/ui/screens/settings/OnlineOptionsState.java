package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Online Options workbench replacing vanilla
 * {@code OnlineOptionsScreen}.
 */
public final class OnlineOptionsState {
    public record PresenceOption(String id, String label, @Nullable String description) {
        public PresenceOption {
            id = id != null ? id : "";
            label = label != null ? label : "";
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String doneLabel,
        String offlineNote,
        String friendsSectionTitle,
        String friendsSectionSubtitle,
        String friendsListLabel,
        String allowFriendRequestsLabel,
        String allowFriendRequestsDesc,
        String inGameNotificationsLabel,
        String inGameNotificationsDesc,
        String sharePresenceLabel,
        String xboxPrivacyLabel,
        String xboxPrivacyDesc,
        String xboxPrivacyAction,
        String serversSectionTitle,
        String serversSectionSubtitle,
        String allowServerListingLabel,
        String allowServerListingDesc,
        String realmsSectionTitle,
        String realmsSectionSubtitle,
        String realmsNotificationsLabel,
        String realmsNotificationsDesc
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "Online & Privacy",
                "Online Options",
                "Back",
                "Done",
                "Sign in with a Microsoft account to manage Friends List settings",
                "Friends",
                "Manage Friends List visibility, requests, and Xbox privacy settings",
                "Friends List",
                "Allow Friend Requests",
                "Allow other players to send you friend requests",
                "In-Game Notifications",
                "Show toast notifications for friend activity while playing",
                "Share Presence",
                "Xbox Privacy Settings",
                "Configure multiplayer, chat, and club permissions on Xbox.com",
                "Open Settings",
                "Servers",
                "Control whether your username appears in multiplayer server lists",
                "Allow Server Listings",
                "Allow multiplayer servers to list your username publicly",
                "Realms",
                "News, invites, and Realms activity alerts",
                "Realms News & Invites",
                "Receive notifications about Realms news and invitations"
            );
        }
    }

    private final boolean offlineRestricted;
    private final Signal<Boolean> friendsListEnabled;
    private final Signal<Boolean> allowFriendRequests;
    private final Signal<Boolean> inGameNotifications;
    private final Signal<String> presenceSharingId;
    private final List<PresenceOption> presenceOptions;
    private final Signal<Boolean> allowServerListing;
    private final Signal<Boolean> realmsNotifications;
    private final Strings strings;

    private final @Nullable Consumer<Boolean> onFriendsListToggle;
    private final @Nullable Consumer<Boolean> onAllowFriendRequestsToggle;
    private final @Nullable Consumer<Boolean> onInGameNotificationsToggle;
    private final @Nullable Consumer<String> onPresenceSharingChanged;
    private final @Nullable Runnable onOpenXboxPrivacy;
    private final @Nullable Consumer<Boolean> onAllowServerListingToggle;
    private final @Nullable Consumer<Boolean> onRealmsNotificationsToggle;
    private final @Nullable Runnable onClose;
    private @Nullable Runnable viewSyncHook;

    public OnlineOptionsState(
        boolean offlineRestricted,
        boolean initialFriendsListEnabled,
        boolean initialAllowFriendRequests,
        boolean initialInGameNotifications,
        String initialPresenceSharingId,
        List<PresenceOption> presenceOptions,
        boolean initialAllowServerListing,
        boolean initialRealmsNotifications,
        Strings strings,
        @Nullable Consumer<Boolean> onFriendsListToggle,
        @Nullable Consumer<Boolean> onAllowFriendRequestsToggle,
        @Nullable Consumer<Boolean> onInGameNotificationsToggle,
        @Nullable Consumer<String> onPresenceSharingChanged,
        @Nullable Runnable onOpenXboxPrivacy,
        @Nullable Consumer<Boolean> onAllowServerListingToggle,
        @Nullable Consumer<Boolean> onRealmsNotificationsToggle,
        @Nullable Runnable onClose
    ) {
        this.offlineRestricted = offlineRestricted;
        this.friendsListEnabled = new Signal<>(initialFriendsListEnabled);
        this.allowFriendRequests = new Signal<>(initialAllowFriendRequests);
        this.inGameNotifications = new Signal<>(initialInGameNotifications);
        this.presenceSharingId = new Signal<>(initialPresenceSharingId != null ? initialPresenceSharingId : "");
        this.presenceOptions = presenceOptions != null ? List.copyOf(presenceOptions) : List.of();
        this.allowServerListing = new Signal<>(initialAllowServerListing);
        this.realmsNotifications = new Signal<>(initialRealmsNotifications);
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onFriendsListToggle = onFriendsListToggle;
        this.onAllowFriendRequestsToggle = onAllowFriendRequestsToggle;
        this.onInGameNotificationsToggle = onInGameNotificationsToggle;
        this.onPresenceSharingChanged = onPresenceSharingChanged;
        this.onOpenXboxPrivacy = onOpenXboxPrivacy;
        this.onAllowServerListingToggle = onAllowServerListingToggle;
        this.onRealmsNotificationsToggle = onRealmsNotificationsToggle;
        this.onClose = onClose;
    }

    public boolean offlineRestricted() {
        return offlineRestricted;
    }

    public Signal<Boolean> friendsListEnabled() {
        return friendsListEnabled;
    }

    public Signal<Boolean> allowFriendRequests() {
        return allowFriendRequests;
    }

    public Signal<Boolean> inGameNotifications() {
        return inGameNotifications;
    }

    public Signal<String> presenceSharingId() {
        return presenceSharingId;
    }

    public List<PresenceOption> presenceOptions() {
        return presenceOptions;
    }

    public Signal<Boolean> allowServerListing() {
        return allowServerListing;
    }

    public Signal<Boolean> realmsNotifications() {
        return realmsNotifications;
    }

    public Strings strings() {
        return strings;
    }

    public boolean isFriendControlsActive() {
        return !offlineRestricted && Boolean.TRUE.equals(friendsListEnabled.get());
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    public void syncView() {
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void syncFriendsState(boolean listEnabled, boolean allowRequests, boolean inGameNotifs) {
        friendsListEnabled.set(listEnabled);
        allowFriendRequests.set(allowRequests);
        inGameNotifications.set(inGameNotifs);
        syncView();
    }

    public void requestFriendsListToggle(boolean enabled) {
        if (offlineRestricted) {
            syncView();
            return;
        }
        friendsListEnabled.set(enabled);
        if (onFriendsListToggle != null) {
            onFriendsListToggle.accept(enabled);
        }
        syncView();
    }

    public void requestAllowFriendRequestsToggle(boolean enabled) {
        if (!isFriendControlsActive()) {
            syncView();
            return;
        }
        allowFriendRequests.set(enabled);
        if (onAllowFriendRequestsToggle != null) {
            onAllowFriendRequestsToggle.accept(enabled);
        }
        syncView();
    }

    public void requestInGameNotificationsToggle(boolean enabled) {
        if (!isFriendControlsActive()) {
            syncView();
            return;
        }
        inGameNotifications.set(enabled);
        if (onInGameNotificationsToggle != null) {
            onInGameNotificationsToggle.accept(enabled);
        }
        syncView();
    }

    public void requestPresenceSharing(String optionId) {
        if (!isFriendControlsActive()) {
            syncView();
            return;
        }
        presenceSharingId.set(optionId != null ? optionId : "");
        if (onPresenceSharingChanged != null) {
            onPresenceSharingChanged.accept(presenceSharingId.get());
        }
        syncView();
    }

    public void invokeOpenXboxPrivacy() {
        if (onOpenXboxPrivacy != null) {
            onOpenXboxPrivacy.run();
        }
    }

    public void requestAllowServerListingToggle(boolean enabled) {
        allowServerListing.set(enabled);
        if (onAllowServerListingToggle != null) {
            onAllowServerListingToggle.accept(enabled);
        }
        syncView();
    }

    public void requestRealmsNotificationsToggle(boolean enabled) {
        realmsNotifications.set(enabled);
        if (onRealmsNotificationsToggle != null) {
            onRealmsNotificationsToggle.accept(enabled);
        }
        syncView();
    }

    public void invokeClose() {
        if (onClose != null) {
            onClose.run();
        }
    }
}

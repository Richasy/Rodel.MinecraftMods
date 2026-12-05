package io.github.richasy.rodel.ui.screens.social;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model for the Minecraft 26.3 Friends social workbench,
 * managing Friends and Pending tabs, live presence status, add-friend validation,
 * incoming/outgoing requests, loading/error states, and removal workflows.
 */
public final class FriendsOverlayState {
    public enum Tab {
        FRIENDS,
        PENDING
    }

    public enum LoadState {
        LOADING,
        READY,
        ERROR
    }

    public record FriendEntryModel(
        String id,
        String name,
        boolean online,
        String presenceLabel,
        int sortOrder,
        boolean pendingRemoval
    ) {
        public FriendEntryModel {
            Objects.requireNonNull(id, "id");
            name = name != null ? name : "";
            presenceLabel = presenceLabel != null ? presenceLabel : "";
        }
    }

    public record RequestEntryModel(
        String id,
        String name,
        boolean busy
    ) {
        public RequestEntryModel {
            Objects.requireNonNull(id, "id");
            name = name != null ? name : "";
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String manageAccountLabel,
        String friendsTabLabel,
        String pendingTabLabel,
        String friendsCountFormat,
        String pendingCountFormat,
        String loadingFriendsText,
        String loadingRequestsText,
        String addFriendTitle,
        String addFriendSubtitle,
        String addFriendPlaceholder,
        String sendRequestLabel,
        String myProfilePrefix,
        String copyTooltip,
        String copiedLabel,
        String onlineSectionTitle,
        String offlineSectionTitle,
        String incomingSectionTitle,
        String outgoingSectionTitle,
        String acceptLabel,
        String declineLabel,
        String cancelRequestLabel,
        String removeFriendTooltip,
        String emptyFriendsTitle,
        String emptyFriendsDesc,
        String emptyPendingTitle,
        String emptyPendingDesc
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "Minecraft Social",
                "Friends",
                "Back",
                "Account Settings",
                "Friends",
                "Pending",
                "%d friends",
                "%d pending",
                "Loading friends…",
                "Loading requests…",
                "Add a Friend",
                "Send a friend request by Minecraft profile name",
                "Enter profile name…",
                "Send Request",
                "My profile name:",
                "Copy to clipboard",
                "Copied",
                "Online & Playing",
                "Offline",
                "Incoming Requests",
                "Sent Requests",
                "Accept",
                "Decline",
                "Cancel Request",
                "Remove Friend",
                "No Friends Yet",
                "Send a friend request above using a player's Minecraft username to connect.",
                "No Pending Requests",
                "Incoming and outgoing friend requests will appear here."
            );
        }
    }

    private final Strings strings;
    private final String selfUsername;
    private final Signal<Tab> activeTab = new Signal<>(Tab.FRIENDS);
    private final Signal<LoadState> loadState;
    private final Signal<String> errorMessage;
    private final Signal<String> addFriendInput = new Signal<>("");
    private final Signal<String> addFriendFeedback = new Signal<>("");
    private final Signal<Boolean> addFriendBusy = new Signal<>(false);
    private final Signal<Boolean> copiedFeedback = new Signal<>(false);

    private List<FriendEntryModel> friends;
    private List<RequestEntryModel> incomingRequests;
    private List<RequestEntryModel> outgoingRequests;

    private final Consumer<String> onSendRequest;
    private final Runnable onCopySelfUsername;
    private final Consumer<String> onRemoveFriend;
    private final Consumer<String> onAcceptRequest;
    private final Consumer<String> onDeclineRequest;
    private final Consumer<String> onRevokeRequest;
    private final Runnable onManageAccount;
    private final Runnable onClose;

    private @Nullable Runnable viewSyncHook;

    public FriendsOverlayState(
        Strings strings,
        String selfUsername,
        LoadState initialLoadState,
        @Nullable String initialError,
        List<FriendEntryModel> initialFriends,
        List<RequestEntryModel> initialIncoming,
        List<RequestEntryModel> initialOutgoing,
        Consumer<String> onSendRequest,
        Runnable onCopySelfUsername,
        Consumer<String> onRemoveFriend,
        Consumer<String> onAcceptRequest,
        Consumer<String> onDeclineRequest,
        Consumer<String> onRevokeRequest,
        Runnable onManageAccount,
        Runnable onClose
    ) {
        this.strings = Objects.requireNonNull(strings, "strings");
        this.selfUsername = selfUsername != null ? selfUsername : "";
        this.loadState = new Signal<>(initialLoadState != null ? initialLoadState : LoadState.LOADING);
        this.errorMessage = new Signal<>(initialError != null ? initialError : "");
        this.friends = initialFriends != null ? List.copyOf(initialFriends) : List.of();
        this.incomingRequests = initialIncoming != null ? List.copyOf(initialIncoming) : List.of();
        this.outgoingRequests = initialOutgoing != null ? List.copyOf(initialOutgoing) : List.of();
        this.onSendRequest = onSendRequest != null ? onSendRequest : name -> {};
        this.onCopySelfUsername = onCopySelfUsername != null ? onCopySelfUsername : () -> {};
        this.onRemoveFriend = onRemoveFriend != null ? onRemoveFriend : id -> {};
        this.onAcceptRequest = onAcceptRequest != null ? onAcceptRequest : id -> {};
        this.onDeclineRequest = onDeclineRequest != null ? onDeclineRequest : id -> {};
        this.onRevokeRequest = onRevokeRequest != null ? onRevokeRequest : id -> {};
        this.onManageAccount = onManageAccount != null ? onManageAccount : () -> {};
        this.onClose = onClose != null ? onClose : () -> {};
    }

    public Strings strings() {
        return strings;
    }

    public String selfUsername() {
        return selfUsername;
    }

    public Signal<Tab> activeTab() {
        return activeTab;
    }

    public Signal<LoadState> loadState() {
        return loadState;
    }

    public Signal<String> errorMessage() {
        return errorMessage;
    }

    public Signal<String> addFriendInput() {
        return addFriendInput;
    }

    public Signal<String> addFriendFeedback() {
        return addFriendFeedback;
    }

    public Signal<Boolean> addFriendBusy() {
        return addFriendBusy;
    }

    public Signal<Boolean> copiedFeedback() {
        return copiedFeedback;
    }

    public List<FriendEntryModel> friends() {
        return friends;
    }

    public List<RequestEntryModel> incomingRequests() {
        return incomingRequests;
    }

    public List<RequestEntryModel> outgoingRequests() {
        return outgoingRequests;
    }

    public int totalPendingCount() {
        return incomingRequests.size() + outgoingRequests.size();
    }

    public void setTab(Tab tab) {
        if (tab == null || tab == activeTab.get()) {
            return;
        }
        activeTab.set(tab);
        notifyViewSync();
    }

    public void setAddFriendInput(String text) {
        addFriendInput.set(text != null ? text : "");
        if (!addFriendFeedback.get().isEmpty()) {
            addFriendFeedback.set("");
        }
    }

    public void setAddFriendFeedback(String feedback) {
        addFriendFeedback.set(feedback != null ? feedback : "");
        notifyViewSync();
    }

    public void setAddFriendBusy(boolean busy) {
        addFriendBusy.set(busy);
        notifyViewSync();
    }

    public void clearAddFriendInput() {
        addFriendInput.set("");
        addFriendFeedback.set("");
        addFriendBusy.set(false);
        notifyViewSync();
    }

    public void setCopiedFeedback(boolean copied) {
        copiedFeedback.set(copied);
        notifyViewSync();
    }

    public void updateSnapshot(
        LoadState nextLoadState,
        @Nullable String nextError,
        List<FriendEntryModel> nextFriends,
        List<RequestEntryModel> nextIncoming,
        List<RequestEntryModel> nextOutgoing
    ) {
        this.loadState.set(nextLoadState != null ? nextLoadState : LoadState.READY);
        this.errorMessage.set(nextError != null ? nextError : "");
        this.friends = nextFriends != null ? List.copyOf(nextFriends) : List.of();
        this.incomingRequests = nextIncoming != null ? List.copyOf(nextIncoming) : List.of();
        this.outgoingRequests = nextOutgoing != null ? List.copyOf(nextOutgoing) : List.of();
        notifyViewSync();
    }

    public void invokeSendRequest() {
        if (Boolean.TRUE.equals(addFriendBusy.get())) {
            return;
        }
        onSendRequest.accept(addFriendInput.get().strip());
    }

    public void invokeCopySelfUsername() {
        onCopySelfUsername.run();
    }

    public void invokeRemoveFriend(String id) {
        onRemoveFriend.accept(id);
    }

    public void invokeAcceptRequest(String id) {
        onAcceptRequest.accept(id);
    }

    public void invokeDeclineRequest(String id) {
        onDeclineRequest.accept(id);
    }

    public void invokeRevokeRequest(String id) {
        onRevokeRequest.accept(id);
    }

    public void invokeManageAccount() {
        onManageAccount.run();
    }

    public void invokeClose() {
        onClose.run();
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    private void notifyViewSync() {
        Runnable hook = viewSyncHook;
        if (hook != null) {
            hook.run();
        }
    }
}

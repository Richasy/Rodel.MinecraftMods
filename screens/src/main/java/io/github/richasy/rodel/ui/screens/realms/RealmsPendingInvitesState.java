package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Reactive presentation model for {@code RealmsPendingInvitesScreen}.
 */
public final class RealmsPendingInvitesState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String acceptLabel;
    private final String rejectLabel;
    private final String emptyTitle;
    private final String emptyDescription;
    private final String loadingLabel;
    private final String ownerPrefix;

    private final Signal<List<RealmsModels.PendingInviteItem>> invites = new Signal<>(List.of());
    private final Signal<Boolean> loading = new Signal<>(true);
    private @Nullable Consumer<String> onAccept;
    private @Nullable Consumer<String> onReject;
    private @Nullable Runnable onBack;
    private @Nullable Runnable viewSyncCallback;

    public RealmsPendingInvitesState(
        String eyebrow,
        String title,
        String backTooltip,
        String acceptLabel,
        String rejectLabel,
        String emptyTitle,
        String emptyDescription,
        String loadingLabel,
        String ownerPrefix
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.acceptLabel = acceptLabel;
        this.rejectLabel = rejectLabel;
        this.emptyTitle = emptyTitle;
        this.emptyDescription = emptyDescription;
        this.loadingLabel = loadingLabel;
        this.ownerPrefix = ownerPrefix;
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String acceptLabel() { return acceptLabel; }
    public String rejectLabel() { return rejectLabel; }
    public String emptyTitle() { return emptyTitle; }
    public String emptyDescription() { return emptyDescription; }
    public String loadingLabel() { return loadingLabel; }
    public String ownerPrefix() { return ownerPrefix; }

    public Signal<List<RealmsModels.PendingInviteItem>> invites() { return invites; }
    public Signal<Boolean> loading() { return loading; }

    public void setViewSyncCallback(@Nullable Runnable callback) { this.viewSyncCallback = callback; }
    public void setOnAccept(@Nullable Consumer<String> onAccept) { this.onAccept = onAccept; }
    public void setOnReject(@Nullable Consumer<String> onReject) { this.onReject = onReject; }
    public void setOnBack(@Nullable Runnable onBack) { this.onBack = onBack; }

    public void updateInvites(List<RealmsModels.PendingInviteItem> items, boolean isLoading) {
        this.invites.set(List.copyOf(items));
        this.loading.set(isLoading);
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }

    public void accept(String invitationId) {
        if (onAccept != null) {
            onAccept.accept(invitationId);
        }
    }

    public void reject(String invitationId) {
        if (onReject != null) {
            onReject.accept(invitationId);
        }
    }

    public void back() {
        if (onBack != null) {
            onBack.run();
        }
    }
}

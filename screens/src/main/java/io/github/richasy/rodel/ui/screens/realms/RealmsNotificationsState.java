package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

/**
 * Reactive presentation model for {@code RealmsNotificationsScreen}.
 */
public final class RealmsNotificationsState {
    private final String eyebrow;
    private final String title;
    private final String unseenLabel;
    private final String newsLabel;
    private final String invitesLabel;
    private final String trialLabel;
    private final String allCaughtUpLabel;
    private final String openRealmsLabel;
    private final String backLabel;

    private final Signal<Integer> pendingInvites = new Signal<>(0);
    private final Signal<Boolean> unreadNews = new Signal<>(false);
    private final Signal<Boolean> unseenNotifications = new Signal<>(false);
    private final Signal<Boolean> trialAvailable = new Signal<>(false);

    private @Nullable Runnable onOpenRealms;
    private @Nullable Runnable onBack;
    private @Nullable Runnable viewSyncCallback;

    public RealmsNotificationsState(
        String eyebrow,
        String title,
        String unseenLabel,
        String newsLabel,
        String invitesLabel,
        String trialLabel,
        String allCaughtUpLabel,
        String openRealmsLabel,
        String backLabel
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.unseenLabel = unseenLabel;
        this.newsLabel = newsLabel;
        this.invitesLabel = invitesLabel;
        this.trialLabel = trialLabel;
        this.allCaughtUpLabel = allCaughtUpLabel;
        this.openRealmsLabel = openRealmsLabel;
        this.backLabel = backLabel;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String unseenLabel() {
        return unseenLabel;
    }

    public String newsLabel() {
        return newsLabel;
    }

    public String invitesLabel() {
        return invitesLabel;
    }

    public String trialLabel() {
        return trialLabel;
    }

    public String allCaughtUpLabel() {
        return allCaughtUpLabel;
    }

    public String openRealmsLabel() {
        return openRealmsLabel;
    }

    public String backLabel() {
        return backLabel;
    }

    public Signal<Integer> pendingInvites() {
        return pendingInvites;
    }

    public Signal<Boolean> unreadNews() {
        return unreadNews;
    }

    public Signal<Boolean> unseenNotifications() {
        return unseenNotifications;
    }

    public Signal<Boolean> trialAvailable() {
        return trialAvailable;
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void setOnOpenRealms(@Nullable Runnable onOpenRealms) {
        this.onOpenRealms = onOpenRealms;
    }

    public void setOnBack(@Nullable Runnable onBack) {
        this.onBack = onBack;
    }

    public void update(int invites, boolean news, boolean unseen, boolean trial) {
        this.pendingInvites.set(Math.max(0, invites));
        this.unreadNews.set(news);
        this.unseenNotifications.set(unseen);
        this.trialAvailable.set(trial);
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }

    public void openRealms() {
        if (onOpenRealms != null) {
            onOpenRealms.run();
        }
    }

    public void back() {
        if (onBack != null) {
            onBack.run();
        }
    }
}

package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

/**
 * Reactive presentation model for {@code RealmsMainScreen}.
 */
public final class RealmsHubState {
    public record Strings(
        String eyebrow,
        String title,
        String backTooltip,
        String searchPlaceholder,
        String filterAll,
        String filterOwned,
        String filterInvited,
        String filterSnapshot,
        String joinCodeLabel,
        String pendingInvitesLabel,
        String newsLabel,
        String addRealmLabel,
        String refreshTooltip,
        String playLabel,
        String configureLabel,
        String renewLabel,
        String leaveLabel,
        String learnMoreLabel,
        String ownerLabel,
        String statusOpen,
        String statusClosed,
        String statusExpired,
        String statusUninitialized,
        String badgeHardcore,
        String badgeMinigame,
        String badgeSnapshot,
        String onlineCountPattern,
        String loadingLabel,
        String emptyTitle,
        String emptyDesc,
        String noMatchesTitle,
        String noMatchesDesc,
        String selectPromptTitle,
        String selectPromptDesc,
        String incompatibleWarningTitle,
        String incompatibleWarningDesc,
        String onlinePlayersHeading
    ) {}

    private final Strings strings;
    private final Signal<List<RealmsModels.RealmSummary>> realms = new Signal<>(List.of());
    private final Signal<List<RealmsModels.NotificationItem>> notifications = new Signal<>(List.of());
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<RealmsModels.RealmFilter> filter = new Signal<>(RealmsModels.RealmFilter.ALL);
    private final Signal<Long> selectedRealmId = new Signal<>(-1L);
    private final Signal<Boolean> loading = new Signal<>(true);
    private final Signal<Integer> pendingInvitesCount = new Signal<>(0);
    private final Signal<Boolean> hasUnreadNews = new Signal<>(false);
    private final Signal<Boolean> trialAvailable = new Signal<>(false);
    private final Signal<Boolean> snapshotEnvironment = new Signal<>(false);

    private @Nullable Runnable onBack;
    private @Nullable Runnable onRefresh;
    private @Nullable Runnable onOpenJoinCode;
    private @Nullable Runnable onOpenPendingInvites;
    private @Nullable Runnable onOpenNews;
    private @Nullable Runnable onAddRealm;
    private @Nullable Runnable onLearnMore;
    private @Nullable LongConsumer onPlay;
    private @Nullable LongConsumer onConfigure;
    private @Nullable LongConsumer onRenew;
    private @Nullable LongConsumer onLeave;
    private @Nullable Consumer<String> onDismissNotification;
    private @Nullable Consumer<String> onOpenNotification;
    private @Nullable Runnable viewSyncCallback;

    public RealmsHubState(Strings strings) {
        this.strings = strings;
    }

    public Strings strings() {
        return strings;
    }

    public Signal<List<RealmsModels.RealmSummary>> realms() {
        return realms;
    }

    public Signal<List<RealmsModels.NotificationItem>> notifications() {
        return notifications;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<RealmsModels.RealmFilter> filter() {
        return filter;
    }

    public Signal<Long> selectedRealmId() {
        return selectedRealmId;
    }

    public Signal<Boolean> loading() {
        return loading;
    }

    public Signal<Integer> pendingInvitesCount() {
        return pendingInvitesCount;
    }

    public Signal<Boolean> hasUnreadNews() {
        return hasUnreadNews;
    }

    public Signal<Boolean> trialAvailable() {
        return trialAvailable;
    }

    public Signal<Boolean> snapshotEnvironment() {
        return snapshotEnvironment;
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void setOnBack(@Nullable Runnable onBack) {
        this.onBack = onBack;
    }

    public void setOnRefresh(@Nullable Runnable onRefresh) {
        this.onRefresh = onRefresh;
    }

    public void setOnOpenJoinCode(@Nullable Runnable onOpenJoinCode) {
        this.onOpenJoinCode = onOpenJoinCode;
    }

    public void setOnOpenPendingInvites(@Nullable Runnable onOpenPendingInvites) {
        this.onOpenPendingInvites = onOpenPendingInvites;
    }

    public void setOnOpenNews(@Nullable Runnable onOpenNews) {
        this.onOpenNews = onOpenNews;
    }

    public void setOnAddRealm(@Nullable Runnable onAddRealm) {
        this.onAddRealm = onAddRealm;
    }

    public void setOnLearnMore(@Nullable Runnable onLearnMore) {
        this.onLearnMore = onLearnMore;
    }

    public void setOnPlay(@Nullable LongConsumer onPlay) {
        this.onPlay = onPlay;
    }

    public void setOnConfigure(@Nullable LongConsumer onConfigure) {
        this.onConfigure = onConfigure;
    }

    public void setOnRenew(@Nullable LongConsumer onRenew) {
        this.onRenew = onRenew;
    }

    public void setOnLeave(@Nullable LongConsumer onLeave) {
        this.onLeave = onLeave;
    }

    public void setOnDismissNotification(@Nullable Consumer<String> onDismissNotification) {
        this.onDismissNotification = onDismissNotification;
    }

    public void setOnOpenNotification(@Nullable Consumer<String> onOpenNotification) {
        this.onOpenNotification = onOpenNotification;
    }

    public void updateRealms(List<RealmsModels.RealmSummary> items, boolean isLoading) {
        List<RealmsModels.RealmSummary> copy = List.copyOf(items);
        this.realms.set(copy);
        this.loading.set(isLoading);
        ensureValidSelection();
        notifySync();
    }

    public void updateNotifications(List<RealmsModels.NotificationItem> items) {
        this.notifications.set(List.copyOf(items));
        notifySync();
    }

    public void updateIndicators(int pendingInvites, boolean unreadNews, boolean trial, boolean snapshotEnv) {
        this.pendingInvitesCount.set(Math.max(0, pendingInvites));
        this.hasUnreadNews.set(unreadNews);
        this.trialAvailable.set(trial);
        this.snapshotEnvironment.set(snapshotEnv);
        notifySync();
    }

    public void updateSearchQuery(String query) {
        this.searchQuery.set(query != null ? query : "");
        ensureValidSelection();
        notifySync();
    }

    public void updateFilter(RealmsModels.RealmFilter next) {
        this.filter.set(next != null ? next : RealmsModels.RealmFilter.ALL);
        ensureValidSelection();
        notifySync();
    }

    public void selectRealm(long realmId) {
        this.selectedRealmId.set(realmId);
        notifySync();
    }

    public List<RealmsModels.RealmSummary> filteredRealms() {
        String q = searchQuery.get().trim().toLowerCase(Locale.ROOT);
        RealmsModels.RealmFilter activeFilter = filter.get();
        List<RealmsModels.RealmSummary> result = new ArrayList<>();
        for (RealmsModels.RealmSummary r : realms.get()) {
            boolean passesFilter = switch (activeFilter) {
                case ALL -> true;
                case OWNED -> r.selfOwned();
                case INVITED -> !r.selfOwned();
                case SNAPSHOT -> r.snapshot();
            };
            if (!passesFilter) {
                continue;
            }
            if (!q.isEmpty()) {
                boolean match = r.name().toLowerCase(Locale.ROOT).contains(q)
                    || r.owner().toLowerCase(Locale.ROOT).contains(q)
                    || r.motd().toLowerCase(Locale.ROOT).contains(q)
                    || r.minigameName().toLowerCase(Locale.ROOT).contains(q);
                if (!match) {
                    continue;
                }
            }
            result.add(r);
        }
        return result;
    }

    public RealmsModels.@Nullable RealmSummary selectedRealm() {
        long id = selectedRealmId.get();
        List<RealmsModels.RealmSummary> visible = filteredRealms();
        for (RealmsModels.RealmSummary r : visible) {
            if (r.id() == id) {
                return r;
            }
        }
        return visible.isEmpty() ? null : visible.get(0);
    }

    public String statusLabel(RealmsModels.RealmStatus status) {
        return switch (status) {
            case OPEN -> strings.statusOpen();
            case CLOSED -> strings.statusClosed();
            case EXPIRED -> strings.statusExpired();
            case UNINITIALIZED -> strings.statusUninitialized();
        };
    }

    public String formatOnlineCount(int count) {
        return String.format(Locale.ROOT, strings.onlineCountPattern(), count);
    }

    public void back() {
        if (onBack != null) {
            onBack.run();
        }
    }

    public void refresh() {
        if (onRefresh != null) {
            onRefresh.run();
        }
    }

    public void openJoinCode() {
        if (onOpenJoinCode != null) {
            onOpenJoinCode.run();
        }
    }

    public void openPendingInvites() {
        if (onOpenPendingInvites != null) {
            onOpenPendingInvites.run();
        }
    }

    public void openNews() {
        if (onOpenNews != null) {
            onOpenNews.run();
        }
    }

    public void addRealm() {
        if (onAddRealm != null) {
            onAddRealm.run();
        }
    }

    public void learnMore() {
        if (onLearnMore != null) {
            onLearnMore.run();
        }
    }

    public void playSelected() {
        RealmsModels.RealmSummary sel = selectedRealm();
        if (sel != null && sel.playable() && onPlay != null) {
            onPlay.accept(sel.id());
        }
    }

    public void configureSelected() {
        RealmsModels.RealmSummary sel = selectedRealm();
        if (sel != null && sel.configurable() && onConfigure != null) {
            onConfigure.accept(sel.id());
        }
    }

    public void renewSelected() {
        RealmsModels.RealmSummary sel = selectedRealm();
        if (sel != null && sel.renewable() && onRenew != null) {
            onRenew.accept(sel.id());
        }
    }

    public void leaveSelected() {
        RealmsModels.RealmSummary sel = selectedRealm();
        if (sel != null && sel.leavable() && onLeave != null) {
            onLeave.accept(sel.id());
        }
    }

    public void dismissNotification(String id) {
        if (onDismissNotification != null) {
            onDismissNotification.accept(id);
        }
    }

    public void openNotification(String id) {
        if (onOpenNotification != null) {
            onOpenNotification.accept(id);
        }
    }

    private void ensureValidSelection() {
        List<RealmsModels.RealmSummary> visible = filteredRealms();
        if (visible.isEmpty()) {
            selectedRealmId.set(-1L);
            return;
        }
        long current = selectedRealmId.get();
        for (RealmsModels.RealmSummary r : visible) {
            if (r.id() == current) {
                return;
            }
        }
        selectedRealmId.set(visible.get(0).id());
    }

    private void notifySync() {
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }
}

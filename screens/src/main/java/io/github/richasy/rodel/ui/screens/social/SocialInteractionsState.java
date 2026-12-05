package io.github.richasy.rodel.ui.screens.social;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model for the in-session Social Interactions workbench
 * ({@code All}, {@code Hidden}, and {@code Blocked} player management, live search filtering,
 * chat visibility toggles, and Mojang abuse reporting triggers).
 */
public final class SocialInteractionsState {
    public enum Tab {
        ALL,
        HIDDEN,
        BLOCKED
    }

    public record PlayerModel(
        String id,
        String name,
        boolean online,
        boolean hidden,
        boolean blocked,
        boolean self,
        boolean hasDraftReport,
        boolean reportEnabled,
        @Nullable String reportDisabledTooltip,
        String statusLabel
    ) {
        public PlayerModel {
            Objects.requireNonNull(id, "id");
            name = name != null ? name : "";
            statusLabel = statusLabel != null ? statusLabel : "";
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String manageBlockedLabel,
        String allTabLabel,
        String hiddenTabLabel,
        String blockedTabLabel,
        String searchPlaceholder,
        String draftReportBadge,
        String hideActionLabel,
        String hideActionTooltip,
        String showActionLabel,
        String showActionTooltip,
        String reportActionLabel,
        String reportActionTooltip,
        String emptyTitle,
        String emptySearchDesc,
        String emptyHiddenDesc,
        String emptyBlockedDesc
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "Session Players",
                "Social Interactions",
                "Back",
                "Manage Blocked",
                "All",
                "Hidden",
                "Blocked",
                "Search…",
                "Draft Report",
                "Hide",
                "Hide player messages",
                "Show",
                "Show player messages",
                "Report",
                "Report player",
                "No Players Shown",
                "No players found matching your search.",
                "No hidden players.",
                "No blocked players."
            );
        }
    }

    private final Strings strings;
    private final Signal<String> serverSummary;
    private final Signal<Tab> activeTab = new Signal<>(Tab.ALL);
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<String> statusNotice = new Signal<>("");

    private List<PlayerModel> players;
    private final Consumer<String> onToggleHide;
    private final Consumer<String> onReportPlayer;
    private final Runnable onManageBlocked;
    private final Runnable onClose;

    private @Nullable Runnable viewSyncHook;

    public SocialInteractionsState(
        Strings strings,
        String initialServerSummary,
        List<PlayerModel> initialPlayers,
        Consumer<String> onToggleHide,
        Consumer<String> onReportPlayer,
        Runnable onManageBlocked,
        Runnable onClose
    ) {
        this.strings = Objects.requireNonNull(strings, "strings");
        this.serverSummary = new Signal<>(initialServerSummary != null ? initialServerSummary : "");
        this.players = initialPlayers != null ? List.copyOf(initialPlayers) : List.of();
        this.onToggleHide = onToggleHide != null ? onToggleHide : id -> {};
        this.onReportPlayer = onReportPlayer != null ? onReportPlayer : id -> {};
        this.onManageBlocked = onManageBlocked != null ? onManageBlocked : () -> {};
        this.onClose = onClose != null ? onClose : () -> {};
    }

    public Strings strings() {
        return strings;
    }

    public Signal<String> serverSummary() {
        return serverSummary;
    }

    public Signal<Tab> activeTab() {
        return activeTab;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<String> statusNotice() {
        return statusNotice;
    }

    public List<PlayerModel> allPlayers() {
        return players;
    }

    public int countForTab(Tab tab) {
        int count = 0;
        for (PlayerModel p : players) {
            if (matchesTab(p, tab)) {
                count++;
            }
        }
        return count;
    }

    public List<PlayerModel> filteredPlayers() {
        Tab tab = activeTab.get();
        String q = searchQuery.get().strip().toLowerCase(Locale.ROOT);
        List<PlayerModel> result = new ArrayList<>();
        for (PlayerModel p : players) {
            if (!matchesTab(p, tab)) {
                continue;
            }
            if (!q.isEmpty() && !p.name().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            result.add(p);
        }
        return result;
    }

    public void setTab(Tab tab) {
        if (tab == null || tab == activeTab.get()) {
            return;
        }
        activeTab.set(tab);
        notifyViewSync();
    }

    public void setSearchQuery(String query) {
        String normalized = query != null ? query : "";
        if (normalized.equals(searchQuery.get())) {
            return;
        }
        searchQuery.set(normalized);
        notifyViewSync();
    }

    public void setStatusNotice(@Nullable String notice) {
        statusNotice.set(notice != null ? notice : "");
        notifyViewSync();
    }

    public void updatePlayers(String nextServerSummary, List<PlayerModel> nextPlayers) {
        serverSummary.set(nextServerSummary != null ? nextServerSummary : "");
        this.players = nextPlayers != null ? List.copyOf(nextPlayers) : List.of();
        notifyViewSync();
    }

    public void invokeToggleHide(String playerId) {
        onToggleHide.accept(playerId);
    }

    public void invokeReportPlayer(String playerId) {
        onReportPlayer.accept(playerId);
    }

    public void invokeManageBlocked() {
        onManageBlocked.run();
    }

    public void invokeClose() {
        onClose.run();
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    private static boolean matchesTab(PlayerModel player, Tab tab) {
        return switch (tab) {
            case ALL -> true;
            case HIDDEN -> player.hidden();
            case BLOCKED -> player.blocked();
        };
    }

    private void notifyViewSync() {
        Runnable hook = viewSyncHook;
        if (hook != null) {
            hook.run();
        }
    }
}

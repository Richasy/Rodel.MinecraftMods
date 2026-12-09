package io.github.richasy.rodel.ui.screens.ingame;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model for MC 26.3's {@code F3+F6} {@code DebugOptionsScreen}.
 */
public final class DebugOptionsState {
    public enum EntryStatus {
        ALWAYS_ON,
        IN_OVERLAY,
        NEVER
    }

    public enum StatusFilter {
        ALL,
        ALWAYS_ON,
        IN_OVERLAY,
        NEVER
    }

    public record ProfileOption(
        String id,
        String label,
        boolean active
    ) {}

    public record DebugEntryItem(
        String id,
        String displayName,
        String namespace,
        String categoryId,
        String categoryLabel,
        EntryStatus status,
        boolean allowed
    ) {}

    public record Strings(
        String shortcutBadge,
        String title,
        String subtitle,
        String searchPlaceholder,
        String filterAll,
        String statusAlwaysOn,
        String statusInOverlay,
        String statusNever,
        String notAllowedTooltip,
        String doneLabel,
        String activeSummaryFormat,
        String emptyTitle,
        String emptyDesc
    ) {}

    private final Strings strings;
    private final Consumer<String> onProfileSelect;
    private final BiConsumer<String, EntryStatus> onEntryStatusChange;
    private final Runnable onClose;

    private List<ProfileOption> profiles;
    private List<DebugEntryItem> entries;
    private String searchQuery = "";
    private StatusFilter statusFilter = StatusFilter.ALL;

    public DebugOptionsState(
        Strings strings,
        List<ProfileOption> profiles,
        List<DebugEntryItem> entries,
        Consumer<String> onProfileSelect,
        BiConsumer<String, EntryStatus> onEntryStatusChange,
        Runnable onClose
    ) {
        this.strings = strings;
        this.profiles = List.copyOf(profiles);
        this.entries = List.copyOf(entries);
        this.onProfileSelect = onProfileSelect;
        this.onEntryStatusChange = onEntryStatusChange;
        this.onClose = onClose;
    }

    public Strings strings() {
        return strings;
    }

    public List<ProfileOption> profiles() {
        return profiles;
    }

    public List<DebugEntryItem> entries() {
        return entries;
    }

    public void updateSnapshot(List<ProfileOption> profiles, List<DebugEntryItem> entries) {
        this.profiles = List.copyOf(profiles);
        this.entries = List.copyOf(entries);
    }

    public String searchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(String query) {
        this.searchQuery = query != null ? query : "";
    }

    public StatusFilter statusFilter() {
        return statusFilter;
    }

    public void setStatusFilter(StatusFilter filter) {
        this.statusFilter = filter != null ? filter : StatusFilter.ALL;
    }

    public int countEnabled() {
        int count = 0;
        for (DebugEntryItem item : entries) {
            if (item.status() != EntryStatus.NEVER) {
                count++;
            }
        }
        return count;
    }

    public void selectProfile(String profileId) {
        onProfileSelect.accept(profileId);
    }

    public void setEntryStatus(String entryId, EntryStatus status) {
        onEntryStatusChange.accept(entryId, status);
    }

    public void close() {
        onClose.run();
    }
}

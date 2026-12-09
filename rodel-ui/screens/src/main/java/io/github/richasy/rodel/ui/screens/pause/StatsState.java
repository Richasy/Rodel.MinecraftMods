package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure-Java presentation state for the World Statistics workbench replacing vanilla
 * {@code StatsScreen}.
 */
public final class StatsState {
    public enum Tab {
        GENERAL,
        ITEMS,
        MOBS
    }

    public enum SortMode {
        VALUE_DESC,
        NAME_ASC
    }

    public record KpiCard(String id, IconId icon, String label, String value) {
        public KpiCard {
            id = id != null ? id : "";
            Objects.requireNonNull(icon, "icon");
            label = label != null ? label : "";
            value = value != null ? value : "0";
        }
    }

    public record GeneralStatEntry(String id, String name, String formattedValue, int rawValue) {
        public GeneralStatEntry {
            id = id != null ? id : "";
            name = name != null ? name : "";
            formattedValue = formattedValue != null ? formattedValue : "0";
        }

        public boolean matches(String query) {
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return name.toLowerCase(Locale.ROOT).contains(q)
                || id.toLowerCase(Locale.ROOT).contains(q)
                || formattedValue.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public record ItemStatEntry(
        String itemId,
        String name,
        int mined,
        int broken,
        int crafted,
        int used,
        int pickedUp,
        int dropped
    ) {
        public ItemStatEntry {
            itemId = itemId != null ? itemId : "";
            name = name != null ? name : "";
        }

        public int total() {
            return mined + broken + crafted + used + pickedUp + dropped;
        }

        public boolean matches(String query) {
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return name.toLowerCase(Locale.ROOT).contains(q)
                || itemId.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public record MobStatEntry(String entityId, String name, int killed, int killedBy) {
        public MobStatEntry {
            entityId = entityId != null ? entityId : "";
            name = name != null ? name : "";
        }

        public int total() {
            return killed + killedBy;
        }

        public boolean matches(String query) {
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return name.toLowerCase(Locale.ROOT).contains(q)
                || entityId.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String doneLabel,
        String loadingMessage,
        String tabGeneral,
        String tabItems,
        String tabMobs,
        String searchPlaceholder,
        String sortByValueLabel,
        String sortByNameLabel,
        String colMined,
        String colBroken,
        String colCrafted,
        String colUsed,
        String colPickedUp,
        String colDropped,
        String colKilled,
        String colKilledBy,
        String emptyTitle,
        String emptyDesc,
        String statusEntriesFormat
    ) {
        public String formatEntries(int count) {
            try {
                return String.format(statusEntriesFormat, count);
            } catch (Exception e) {
                return statusEntriesFormat + " " + count;
            }
        }

        public static Strings englishDefaults() {
            return new Strings(
                "World Statistics",
                "Statistics",
                "Back",
                "Done",
                "Requesting statistics from server…",
                "General",
                "Items",
                "Mobs",
                "Search statistics…",
                "Highest Value",
                "Name (A–Z)",
                "Mined",
                "Broken",
                "Crafted",
                "Used",
                "Picked Up",
                "Dropped",
                "Killed",
                "Killed By",
                "No Recorded Activity",
                "Play in this world or adjust your search filter to see recorded entries.",
                "%d recorded entries"
            );
        }
    }

    private boolean loading;
    private final Signal<Tab> activeTab = new Signal<>(Tab.GENERAL);
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<SortMode> sortMode = new Signal<>(SortMode.VALUE_DESC);
    private List<KpiCard> kpis;
    private List<GeneralStatEntry> generalStats;
    private List<ItemStatEntry> itemStats;
    private List<MobStatEntry> mobStats;
    private final Strings strings;
    private final @Nullable Runnable onClose;
    private @Nullable Runnable viewSyncHook;
    private @Nullable Runnable rebuildHook;

    public StatsState(
        boolean loading,
        List<KpiCard> kpis,
        List<GeneralStatEntry> generalStats,
        List<ItemStatEntry> itemStats,
        List<MobStatEntry> mobStats,
        Strings strings,
        @Nullable Runnable onClose
    ) {
        this.loading = loading;
        this.kpis = kpis != null ? List.copyOf(kpis) : List.of();
        this.generalStats = generalStats != null ? List.copyOf(generalStats) : List.of();
        this.itemStats = itemStats != null ? List.copyOf(itemStats) : List.of();
        this.mobStats = mobStats != null ? List.copyOf(mobStats) : List.of();
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onClose = onClose;
    }

    public boolean isLoading() {
        return loading;
    }

    public Signal<Tab> activeTab() {
        return activeTab;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<SortMode> sortMode() {
        return sortMode;
    }

    public List<KpiCard> kpis() {
        return kpis;
    }

    public List<GeneralStatEntry> generalStats() {
        return generalStats;
    }

    public List<ItemStatEntry> itemStats() {
        return itemStats;
    }

    public List<MobStatEntry> mobStats() {
        return mobStats;
    }

    public Strings strings() {
        return strings;
    }

    public List<GeneralStatEntry> filteredGeneralStats() {
        String q = searchQuery.get();
        Comparator<GeneralStatEntry> cmp = sortMode.get() == SortMode.NAME_ASC
            ? Comparator.comparing(GeneralStatEntry::name, String.CASE_INSENSITIVE_ORDER)
            : Comparator.comparingInt(GeneralStatEntry::rawValue).reversed()
                .thenComparing(GeneralStatEntry::name, String.CASE_INSENSITIVE_ORDER);
        return generalStats.stream().filter(e -> e.matches(q)).sorted(cmp).toList();
    }

    public List<ItemStatEntry> filteredItemStats() {
        String q = searchQuery.get();
        Comparator<ItemStatEntry> cmp = sortMode.get() == SortMode.NAME_ASC
            ? Comparator.comparing(ItemStatEntry::name, String.CASE_INSENSITIVE_ORDER)
            : Comparator.comparingInt(ItemStatEntry::total).reversed()
                .thenComparing(ItemStatEntry::name, String.CASE_INSENSITIVE_ORDER);
        return itemStats.stream().filter(e -> e.matches(q)).sorted(cmp).toList();
    }

    public List<MobStatEntry> filteredMobStats() {
        String q = searchQuery.get();
        Comparator<MobStatEntry> cmp = sortMode.get() == SortMode.NAME_ASC
            ? Comparator.comparing(MobStatEntry::name, String.CASE_INSENSITIVE_ORDER)
            : Comparator.comparingInt(MobStatEntry::total).reversed()
                .thenComparing(MobStatEntry::name, String.CASE_INSENSITIVE_ORDER);
        return mobStats.stream().filter(e -> e.matches(q)).sorted(cmp).toList();
    }

    public int visibleEntryCount() {
        return switch (activeTab.get()) {
            case GENERAL -> filteredGeneralStats().size();
            case ITEMS -> filteredItemStats().size();
            case MOBS -> filteredMobStats().size();
        };
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    public void setRebuildHook(@Nullable Runnable hook) {
        this.rebuildHook = hook;
    }

    public void setStatsLoaded(
        List<KpiCard> kpis,
        List<GeneralStatEntry> generalStats,
        List<ItemStatEntry> itemStats,
        List<MobStatEntry> mobStats
    ) {
        this.loading = false;
        this.kpis = kpis != null ? List.copyOf(kpis) : List.of();
        this.generalStats = generalStats != null ? List.copyOf(generalStats) : List.of();
        this.itemStats = itemStats != null ? List.copyOf(itemStats) : List.of();
        this.mobStats = mobStats != null ? List.copyOf(mobStats) : List.of();
        if (rebuildHook != null) {
            rebuildHook.run();
        } else if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void selectTab(Tab tab) {
        activeTab.set(Objects.requireNonNull(tab, "tab"));
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void updateSearchQuery(String query) {
        searchQuery.set(query != null ? query : "");
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void updateSortMode(SortMode mode) {
        sortMode.set(Objects.requireNonNull(mode, "mode"));
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void invokeClose() {
        if (onClose != null) {
            onClose.run();
        }
    }
}

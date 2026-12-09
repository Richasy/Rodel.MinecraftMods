package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Singleplayer World Hub.
 * Intentionally decoupled from layout and widget nodes (enforced by ArchUnit).
 */
public final class WorldHubState {
    private final Signal<List<WorldEntryModel>> worlds;
    private final Signal<String> selectedLevelId;
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<WorldSortMode> sortMode = new Signal<>(WorldSortMode.RECENT);
    private final Signal<WorldFilterMode> filterMode = new Signal<>(WorldFilterMode.ALL);
    private final Signal<Boolean> loading;
    private final Signal<String> loadError = new Signal<>("");
    private final Signal<ThemeMode> themeMode;
    private final String versionLine;

    private final @Nullable Runnable onBack;
    private final @Nullable Runnable onRefresh;
    private final @Nullable Runnable onCreateNewWorld;
    private final @Nullable Consumer<String> onPlayWorld;
    private final @Nullable BiConsumer<String, String> onRenameWorld;
    private final @Nullable Consumer<String> onBackupWorld;
    private final @Nullable Consumer<String> onOpenWorldFolder;
    private final @Nullable Consumer<String> onOpenAdvancedEdit;
    private final @Nullable Consumer<String> onRecreateWorld;
    private final @Nullable Consumer<String> onDeleteWorld;
    private final WorldHubStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public WorldHubState(
        List<WorldEntryModel> initialWorlds,
        @Nullable String initialSelectedLevelId,
        boolean initialLoading,
        ThemeMode initialTheme,
        String versionLine,
        @Nullable Runnable onBack,
        @Nullable Runnable onRefresh,
        @Nullable Runnable onCreateNewWorld,
        @Nullable Consumer<String> onPlayWorld,
        @Nullable BiConsumer<String, String> onRenameWorld,
        @Nullable Consumer<String> onBackupWorld,
        @Nullable Consumer<String> onOpenWorldFolder,
        @Nullable Consumer<String> onOpenAdvancedEdit,
        @Nullable Consumer<String> onRecreateWorld,
        @Nullable Consumer<String> onDeleteWorld,
        WorldHubStrings strings
    ) {
        List<WorldEntryModel> safeWorlds = initialWorlds != null ? List.copyOf(initialWorlds) : List.of();
        this.worlds = new Signal<>(safeWorlds);
        String resolvedSelection = initialSelectedLevelId != null ? initialSelectedLevelId : "";
        this.selectedLevelId = new Signal<>(resolvedSelection);
        this.loading = new Signal<>(initialLoading);
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);
        this.versionLine = versionLine != null ? versionLine : "";
        this.onBack = onBack;
        this.onRefresh = onRefresh;
        this.onCreateNewWorld = onCreateNewWorld;
        this.onPlayWorld = onPlayWorld;
        this.onRenameWorld = onRenameWorld;
        this.onBackupWorld = onBackupWorld;
        this.onOpenWorldFolder = onOpenWorldFolder;
        this.onOpenAdvancedEdit = onOpenAdvancedEdit;
        this.onRecreateWorld = onRecreateWorld;
        this.onDeleteWorld = onDeleteWorld;
        this.strings = Objects.requireNonNull(strings, "strings");
        if (resolvedSelection.isEmpty() && !safeWorlds.isEmpty()) {
            List<WorldEntryModel> ordered = filteredAndSortedWorlds();
            if (!ordered.isEmpty()) {
                this.selectedLevelId.set(ordered.getFirst().levelId());
            }
        }
    }

    public Signal<List<WorldEntryModel>> worlds() {
        return worlds;
    }

    /**
     * Reactive selected world folder ID; empty string {@code ""} denotes no selection.
     */
    public Signal<String> selectedLevelId() {
        return selectedLevelId;
    }

    public @Nullable String selectedLevelIdOrNull() {
        String id = selectedLevelId.get();
        return id.isEmpty() ? null : id;
    }

    public void selectWorld(@Nullable String levelId) {
        selectedLevelId.set(levelId != null ? levelId : "");
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<WorldSortMode> sortMode() {
        return sortMode;
    }

    public Signal<WorldFilterMode> filterMode() {
        return filterMode;
    }

    public Signal<Boolean> loading() {
        return loading;
    }

    /**
     * Reactive error message from world loading; empty string {@code ""} denotes no error.
     */
    public Signal<String> loadError() {
        return loadError;
    }

    public boolean hasLoadError() {
        return !loadError.get().isBlank();
    }

    public void setLoadError(@Nullable String error) {
        loadError.set(error != null ? error : "");
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public String versionLine() {
        return versionLine;
    }

    public WorldHubStrings strings() {
        return strings;
    }

    public int countForFilter(WorldFilterMode mode) {
        int count = 0;
        for (WorldEntryModel entry : worlds.get()) {
            if (entry.matchesFilter(mode)) {
                count++;
            }
        }
        return count;
    }

    public List<WorldEntryModel> filteredAndSortedWorlds() {
        WorldFilterMode filter = filterMode.get();
        String query = searchQuery.get().trim().toLowerCase(Locale.ROOT);
        List<WorldEntryModel> matched = new ArrayList<>();
        for (WorldEntryModel entry : worlds.get()) {
            if (entry.matchesFilter(filter) && entry.matchesQuery(query)) {
                matched.add(entry);
            }
        }
        matched.sort(comparatorFor(sortMode.get()));
        return List.copyOf(matched);
    }

    public @Nullable WorldEntryModel selectedWorld() {
        String id = selectedLevelId.get();
        if (id.isEmpty()) {
            return null;
        }
        for (WorldEntryModel entry : worlds.get()) {
            if (id.equals(entry.levelId())) {
                return entry;
            }
        }
        return null;
    }

    public void ensureValidSelection(List<WorldEntryModel> visibleWorlds) {
        String current = selectedLevelId.get();
        if (!current.isEmpty()) {
            for (WorldEntryModel entry : visibleWorlds) {
                if (current.equals(entry.levelId())) {
                    return;
                }
            }
        }
        if (visibleWorlds.isEmpty()) {
            selectedLevelId.set("");
        } else {
            selectedLevelId.set(visibleWorlds.getFirst().levelId());
        }
    }

    /**
     * Moves the active selection by {@code delta} rows within the current filtered &amp; sorted list.
     *
     * @return the newly selected world entry, or {@code null} when no worlds are visible
     */
    public @Nullable WorldEntryModel selectRelative(int delta) {
        List<WorldEntryModel> visible = filteredAndSortedWorlds();
        if (visible.isEmpty()) {
            selectedLevelId.set("");
            return null;
        }
        String current = selectedLevelId.get();
        int curIdx = -1;
        for (int i = 0; i < visible.size(); i++) {
            if (current.equals(visible.get(i).levelId())) {
                curIdx = i;
                break;
            }
        }
        int nextIdx;
        if (curIdx < 0) {
            nextIdx = delta < 0 ? visible.size() - 1 : 0;
        } else {
            nextIdx = Math.max(0, Math.min(visible.size() - 1, curIdx + delta));
        }
        WorldEntryModel target = visible.get(nextIdx);
        selectedLevelId.set(target.levelId());
        return target;
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }

    public void invokeBack() {
        if (onBack != null) {
            onBack.run();
        }
    }

    public void invokeRefresh() {
        if (onRefresh != null) {
            onRefresh.run();
        }
    }

    public void invokeCreateNewWorld() {
        if (onCreateNewWorld != null) {
            onCreateNewWorld.run();
        }
    }

    public void invokePlayWorld(String levelId) {
        if (onPlayWorld != null && !levelId.isEmpty()) {
            onPlayWorld.accept(levelId);
        }
    }

    public void invokeRenameWorld(String levelId, String newName) {
        if (onRenameWorld != null && !levelId.isEmpty() && !newName.isBlank()) {
            onRenameWorld.accept(levelId, newName.trim());
        }
    }

    public void invokeBackupWorld(String levelId) {
        if (onBackupWorld != null && !levelId.isEmpty()) {
            onBackupWorld.accept(levelId);
        }
    }

    public void invokeOpenWorldFolder(String levelId) {
        if (onOpenWorldFolder != null && !levelId.isEmpty()) {
            onOpenWorldFolder.accept(levelId);
        }
    }

    public void invokeOpenAdvancedEdit(String levelId) {
        if (onOpenAdvancedEdit != null && !levelId.isEmpty()) {
            onOpenAdvancedEdit.accept(levelId);
        }
    }

    public void invokeRecreateWorld(String levelId) {
        if (onRecreateWorld != null && !levelId.isEmpty()) {
            onRecreateWorld.accept(levelId);
        }
    }

    public void invokeDeleteWorld(String levelId) {
        if (onDeleteWorld != null && !levelId.isEmpty()) {
            onDeleteWorld.accept(levelId);
        }
    }

    private static Comparator<WorldEntryModel> comparatorFor(WorldSortMode mode) {
        Comparator<WorldEntryModel> byName = Comparator
            .comparing((WorldEntryModel w) -> w.levelName().toLowerCase(Locale.ROOT))
            .thenComparing(WorldEntryModel::levelId);
        Comparator<WorldEntryModel> byRecent = Comparator
            .comparingLong(WorldEntryModel::lastPlayedEpochMs)
            .reversed()
            .thenComparing(byName);

        return switch (mode) {
            case RECENT -> byRecent;
            case NAME -> byName;
            case VERSION -> Comparator
                .comparing((WorldEntryModel w) -> w.versionName().toLowerCase(Locale.ROOT))
                .reversed()
                .thenComparing(byRecent);
            case GAMEMODE -> Comparator
                .comparing((WorldEntryModel w) -> w.gameModeLabel().toLowerCase(Locale.ROOT))
                .thenComparing(byRecent);
        };
    }
}

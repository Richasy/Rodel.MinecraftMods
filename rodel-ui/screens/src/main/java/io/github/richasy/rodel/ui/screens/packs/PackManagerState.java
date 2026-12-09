package io.github.richasy.rodel.ui.screens.packs;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Dual-Pane Resource &amp; Data Pack Manager.
 * Intentionally decoupled from layout and widget nodes (enforced by ArchUnit).
 */
public final class PackManagerState {
    private final Signal<List<PackEntryModel>> availablePacks;
    private final Signal<List<PackEntryModel>> selectedPacks;
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<String> focusedPackId = new Signal<>("");
    private final Signal<ThemeMode> themeMode;

    private final String title;
    private final String subtitle;
    private final String eyebrow;
    private final @Nullable Runnable onBack;
    private final @Nullable Runnable onApply;
    private final @Nullable Runnable onOpenPackFolder;
    private final @Nullable Runnable onRefresh;
    private final @Nullable Runnable onToggleTheme;
    private final @Nullable Consumer<String> onSelectPack;
    private final @Nullable Consumer<String> onUnselectPack;
    private final @Nullable Consumer<String> onMoveUp;
    private final @Nullable Consumer<String> onMoveDown;
    private final PackManagerStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public PackManagerState(
        String title,
        String subtitle,
        List<PackEntryModel> initialAvailable,
        List<PackEntryModel> initialSelected,
        ThemeMode initialTheme,
        @Nullable Runnable onBack,
        @Nullable Runnable onApply,
        @Nullable Runnable onOpenPackFolder,
        @Nullable Runnable onRefresh,
        @Nullable Runnable onToggleTheme,
        @Nullable Consumer<String> onSelectPack,
        @Nullable Consumer<String> onUnselectPack,
        @Nullable Consumer<String> onMoveUp,
        @Nullable Consumer<String> onMoveDown,
        PackManagerStrings strings
    ) {
        this(
            title,
            subtitle,
            "RESOURCES",
            initialAvailable,
            initialSelected,
            initialTheme,
            onBack,
            onApply,
            onOpenPackFolder,
            onRefresh,
            onToggleTheme,
            onSelectPack,
            onUnselectPack,
            onMoveUp,
            onMoveDown,
            strings
        );
    }

    public PackManagerState(
        String title,
        String subtitle,
        String eyebrow,
        List<PackEntryModel> initialAvailable,
        List<PackEntryModel> initialSelected,
        ThemeMode initialTheme,
        @Nullable Runnable onBack,
        @Nullable Runnable onApply,
        @Nullable Runnable onOpenPackFolder,
        @Nullable Runnable onRefresh,
        @Nullable Runnable onToggleTheme,
        @Nullable Consumer<String> onSelectPack,
        @Nullable Consumer<String> onUnselectPack,
        @Nullable Consumer<String> onMoveUp,
        @Nullable Consumer<String> onMoveDown,
        PackManagerStrings strings
    ) {
        this.title = title != null ? title : "";
        this.subtitle = subtitle != null ? subtitle : "";
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.availablePacks = new Signal<>(initialAvailable != null ? List.copyOf(initialAvailable) : List.of());
        this.selectedPacks = new Signal<>(initialSelected != null ? List.copyOf(initialSelected) : List.of());
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);
        this.onBack = onBack;
        this.onApply = onApply;
        this.onOpenPackFolder = onOpenPackFolder;
        this.onRefresh = onRefresh;
        this.onToggleTheme = onToggleTheme;
        this.onSelectPack = onSelectPack;
        this.onUnselectPack = onUnselectPack;
        this.onMoveUp = onMoveUp;
        this.onMoveDown = onMoveDown;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public Signal<List<PackEntryModel>> availablePacks() {
        return availablePacks;
    }

    public Signal<List<PackEntryModel>> selectedPacks() {
        return selectedPacks;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<String> focusedPackId() {
        return focusedPackId;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public String title() {
        return title;
    }

    public String subtitle() {
        return subtitle;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public PackManagerStrings strings() {
        return strings;
    }

    public List<PackEntryModel> filteredAvailablePacks() {
        return filterByQuery(availablePacks.get(), searchQuery.get());
    }

    public List<PackEntryModel> filteredSelectedPacks() {
        return filterByQuery(selectedPacks.get(), searchQuery.get());
    }

    private static List<PackEntryModel> filterByQuery(List<PackEntryModel> source, String rawQuery) {
        String lower = rawQuery != null ? rawQuery.trim().toLowerCase(Locale.ROOT) : "";
        if (lower.isEmpty()) {
            return source;
        }
        List<PackEntryModel> out = new ArrayList<>(source.size());
        for (PackEntryModel entry : source) {
            if (entry.matchesQuery(lower)) {
                out.add(entry);
            }
        }
        return out;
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

    public void invokeApply() {
        if (onApply != null) {
            onApply.run();
        }
    }

    public void invokeOpenPackFolder() {
        if (onOpenPackFolder != null) {
            onOpenPackFolder.run();
        }
    }

    public void invokeRefresh() {
        if (onRefresh != null) {
            onRefresh.run();
        }
    }

    public void invokeToggleTheme() {
        if (onToggleTheme != null) {
            onToggleTheme.run();
        } else {
            ThemeMode next = themeMode.get() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK;
            themeMode.set(next);
            syncView();
        }
    }

    public void invokeSelectPack(String packId) {
        if (onSelectPack != null && packId != null && !packId.isBlank()) {
            onSelectPack.accept(packId);
        }
    }

    public void invokeUnselectPack(String packId) {
        if (onUnselectPack != null && packId != null && !packId.isBlank()) {
            onUnselectPack.accept(packId);
        }
    }

    public void invokeMoveUp(String packId) {
        if (onMoveUp != null && packId != null && !packId.isBlank()) {
            onMoveUp.accept(packId);
        }
    }

    public void invokeMoveDown(String packId) {
        if (onMoveDown != null && packId != null && !packId.isBlank()) {
            onMoveDown.accept(packId);
        }
    }
}

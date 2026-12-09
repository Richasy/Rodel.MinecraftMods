package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Pure-Java presentation state for the Unified Settings Workbench.
 * Intentionally decoupled from layout and widget nodes (enforced by ArchUnit).
 */
public final class SettingsWorkbenchState {
    public static final String CONTROLS_TAB_GENERAL = "general";
    public static final String CONTROLS_TAB_KEYBINDS = "keybinds";
    public static final String KEYBIND_CATEGORY_ALL = "all";

    private final Signal<SettingsCategory> activeCategory;
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<Boolean> restartRequired;
    private final Signal<String> restartBannerText;
    private final Signal<String> selectedLanguageCode;
    private final Signal<String> activeGraphicsBackend;
    private final String versionLine;
    private final Signal<ThemeMode> themeMode;
    private final Signal<String> controlsSubTab = new Signal<>(CONTROLS_TAB_GENERAL);
    private final Signal<String> keybindCategoryFilter = new Signal<>(KEYBIND_CATEGORY_ALL);
    private final Signal<String> keybindFilterQuery = new Signal<>("");
    private final Signal<String> languageFilterQuery = new Signal<>("");

    private final List<SettingItemModel> items;
    private final List<KeybindEntryModel> keybinds;
    private final List<LanguageEntryModel> languages;
    private final @Nullable Runnable onBack;
    private final @Nullable Runnable onToggleTheme;
    private final @Nullable Consumer<String> onSelectLanguage;
    private final @Nullable Runnable onResetAllKeybinds;
    private final @Nullable Runnable onRefreshState;
    private final @Nullable Predicate<String> itemEnabledResolver;
    private final SettingsStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public SettingsWorkbenchState(
        SettingsCategory initialCategory,
        ThemeMode initialTheme,
        String activeGraphicsBackend,
        boolean restartRequired,
        String restartBannerText,
        String selectedLanguageCode,
        List<SettingItemModel> items,
        List<KeybindEntryModel> keybinds,
        List<LanguageEntryModel> languages,
        @Nullable Runnable onBack,
        @Nullable Runnable onToggleTheme,
        @Nullable Consumer<String> onSelectLanguage,
        @Nullable Runnable onResetAllKeybinds,
        @Nullable Runnable onRefreshState,
        @Nullable Predicate<String> itemEnabledResolver,
        SettingsStrings strings
    ) {
        this(
            initialCategory,
            initialTheme,
            activeGraphicsBackend,
            "Fabric  ·  " + (activeGraphicsBackend != null && !activeGraphicsBackend.isBlank() ? activeGraphicsBackend : "Vulkan"),
            restartRequired,
            restartBannerText,
            selectedLanguageCode,
            items,
            keybinds,
            languages,
            onBack,
            onToggleTheme,
            onSelectLanguage,
            onResetAllKeybinds,
            onRefreshState,
            itemEnabledResolver,
            strings
        );
    }

    public SettingsWorkbenchState(
        SettingsCategory initialCategory,
        ThemeMode initialTheme,
        String activeGraphicsBackend,
        String versionLine,
        boolean restartRequired,
        String restartBannerText,
        String selectedLanguageCode,
        List<SettingItemModel> items,
        List<KeybindEntryModel> keybinds,
        List<LanguageEntryModel> languages,
        @Nullable Runnable onBack,
        @Nullable Runnable onToggleTheme,
        @Nullable Consumer<String> onSelectLanguage,
        @Nullable Runnable onResetAllKeybinds,
        @Nullable Runnable onRefreshState,
        @Nullable Predicate<String> itemEnabledResolver,
        SettingsStrings strings
    ) {
        this.activeCategory = new Signal<>(initialCategory != null ? initialCategory : SettingsCategory.VIDEO);
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);
        String backend = activeGraphicsBackend != null ? activeGraphicsBackend : "Vulkan";
        this.activeGraphicsBackend = new Signal<>(backend);
        this.versionLine = (versionLine != null && !versionLine.isBlank()) ? versionLine : ("Fabric  ·  " + backend);
        this.restartRequired = new Signal<>(restartRequired);
        this.restartBannerText = new Signal<>(restartBannerText != null ? restartBannerText : "");
        this.selectedLanguageCode = new Signal<>(selectedLanguageCode != null ? selectedLanguageCode : "en_us");
        this.items = items != null ? List.copyOf(items) : List.of();
        this.keybinds = keybinds != null ? List.copyOf(keybinds) : List.of();
        this.languages = languages != null ? List.copyOf(languages) : List.of();
        this.onBack = onBack;
        this.onToggleTheme = onToggleTheme;
        this.onSelectLanguage = onSelectLanguage;
        this.onResetAllKeybinds = onResetAllKeybinds;
        this.onRefreshState = onRefreshState;
        this.itemEnabledResolver = itemEnabledResolver;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public Signal<SettingsCategory> activeCategory() {
        return activeCategory;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<Boolean> restartRequired() {
        return restartRequired;
    }

    public Signal<String> restartBannerText() {
        return restartBannerText;
    }

    public Signal<String> selectedLanguageCode() {
        return selectedLanguageCode;
    }

    public Signal<String> activeGraphicsBackend() {
        return activeGraphicsBackend;
    }

    public String versionLine() {
        return versionLine;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public Signal<String> controlsSubTab() {
        return controlsSubTab;
    }

    public Signal<String> keybindCategoryFilter() {
        return keybindCategoryFilter;
    }

    public Signal<String> keybindFilterQuery() {
        return keybindFilterQuery;
    }

    public Signal<String> languageFilterQuery() {
        return languageFilterQuery;
    }

    public List<SettingItemModel> items() {
        return items;
    }

    public List<KeybindEntryModel> keybinds() {
        return keybinds;
    }

    public List<LanguageEntryModel> languages() {
        return languages;
    }

    public SettingsStrings strings() {
        return strings;
    }

    public boolean isItemEnabled(SettingItemModel item) {
        if (!item.enabled()) {
            return false;
        }
        if (itemEnabledResolver != null) {
            return itemEnabledResolver.test(item.id());
        }
        return true;
    }

    public int conflictCount() {
        int count = 0;
        for (KeybindEntryModel entry : keybinds) {
            if (entry.hasConflict().getAsBoolean()) {
                count++;
            }
        }
        return count;
    }

    public boolean hasAnyModifiedKeybind() {
        for (KeybindEntryModel entry : keybinds) {
            if (!entry.isDefault().getAsBoolean()) {
                return true;
            }
        }
        return false;
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        if (onRefreshState != null) {
            onRefreshState.run();
        }
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }

    public void invokeBack() {
        if (onBack != null) {
            onBack.run();
        }
    }

    public void invokeToggleTheme() {
        if (onToggleTheme != null) {
            onToggleTheme.run();
        } else {
            ThemeMode next = themeMode.get() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK;
            themeMode.set(next);
        }
    }

    public void invokeSelectLanguage(String code) {
        if (code == null || code.isBlank() || code.equals(selectedLanguageCode.get())) {
            return;
        }
        selectedLanguageCode.set(code);
        if (onSelectLanguage != null) {
            onSelectLanguage.accept(code);
        }
        syncView();
    }

    public void invokeResetAllKeybinds() {
        if (onResetAllKeybinds != null) {
            onResetAllKeybinds.run();
        }
        syncView();
    }

    public void invokeRefreshState() {
        if (onRefreshState != null) {
            onRefreshState.run();
        }
    }
}

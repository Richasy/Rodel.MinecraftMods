package io.github.richasy.rodel.ui.screens.settings;

import java.util.EnumMap;
import java.util.Map;

/**
 * Localized static UI chrome strings supplied by the host platform (Minecraft translation keys)
 * so {@code :screens} remains 100% pure Java without hardcoded single-language labels.
 */
public record SettingsStrings(
    String title,
    String backLabel,
    String searchPlaceholder,
    String clearSearchLabel,
    String noResultsTitle,
    String noResultsDescription,
    String searchResultsTitle,
    String searchResultsSubtitleFormat,
    String restartRequiredTitle,
    String toggleOn,
    String toggleOff,
    String themeToLightTooltip,
    String themeToDarkTooltip,
    String controlsTabGeneral,
    String controlsTabKeybinds,
    String keybindAllCategories,
    String keybindFilterPlaceholder,
    String keybindConflictsTitle,
    String keybindConflictsMessageFormat,
    String keybindResetAll,
    String keybindUnbound,
    String keybindListening,
    String languageCardTitle,
    String languageCardSubtitle,
    String languageFilterPlaceholder,
    String languageLocateCurrentTooltip,
    String languageActiveBadge,
    String comboFilterPlaceholder,
    Map<SettingsCategory, String> categoryLabels,
    Map<SettingsCategory, String> categorySubtitles
) {
    public SettingsStrings {
        categoryLabels = copyCategoryMap(categoryLabels);
        categorySubtitles = copyCategoryMap(categorySubtitles);
    }

    public String categoryLabel(SettingsCategory category) {
        return categoryLabels.getOrDefault(category, category.name());
    }

    public String categorySubtitle(SettingsCategory category) {
        return categorySubtitles.getOrDefault(category, "");
    }

    public String formatSearchResultsSubtitle(int matchCount) {
        return String.format(searchResultsSubtitleFormat, matchCount);
    }

    public String formatKeybindConflictsMessage(int conflictCount) {
        return String.format(keybindConflictsMessageFormat, conflictCount);
    }

    private static Map<SettingsCategory, String> copyCategoryMap(Map<SettingsCategory, String> source) {
        EnumMap<SettingsCategory, String> copy = new EnumMap<>(SettingsCategory.class);
        if (source != null) {
            copy.putAll(source);
        }
        return Map.copyOf(copy);
    }

    /**
     * Clean English fallback strings for headless unit tests and SDK previews.
     */
    public static SettingsStrings englishDefaults() {
        EnumMap<SettingsCategory, String> labels = new EnumMap<>(SettingsCategory.class);
        labels.put(SettingsCategory.VIDEO, "Display & Graphics");
        labels.put(SettingsCategory.AUDIO, "Music & Sounds");
        labels.put(SettingsCategory.CONTROLS, "Controls & Key Binds");
        labels.put(SettingsCategory.LANGUAGE, "Language & Font");
        labels.put(SettingsCategory.ACCESSIBILITY, "Accessibility");
        labels.put(SettingsCategory.CHAT, "Chat & Social");
        labels.put(SettingsCategory.ONLINE_SKIN, "Skin & Online");
        labels.put(SettingsCategory.APPEARANCE, "Rodel UI & Resources");

        EnumMap<SettingsCategory, String> subtitles = new EnumMap<>(SettingsCategory.class);
        subtitles.put(SettingsCategory.VIDEO, "Display mode, RenderPearl graphics backend, quality presets, and visual detail");
        subtitles.put(SettingsCategory.AUDIO, "Master and per-channel audio mix, output device, subtitles, and music frequency");
        subtitles.put(SettingsCategory.CONTROLS, "Mouse sensitivity, movement toggles, and full keyboard/mouse key bindings");
        subtitles.put(SettingsCategory.LANGUAGE, "Interface localization, Unicode typography, and glyph variants");
        subtitles.put(SettingsCategory.ACCESSIBILITY, "High contrast, narration, visual comfort, and motion comfort controls");
        subtitles.put(SettingsCategory.CHAT, "Chat visibility, layout sizing, formatting, and safety filters");
        subtitles.put(SettingsCategory.ONLINE_SKIN, "Character skin layers, dominant hand, and online privacy preferences");
        subtitles.put(SettingsCategory.APPEARANCE, "Rodel UI theme, Title Screen layout, resource packs, telemetry, and credits");

        return new SettingsStrings(
            "Options",
            "Back",
            "Search all settings…",
            "Clear Search",
            "No Matching Settings",
            "Try searching by option name, keybind, language, or category keyword.",
            "Search Results",
            "%d matching settings across all categories",
            "Restart Required",
            "On",
            "Off",
            "Switch to Light theme",
            "Switch to Dark theme",
            "Controls & Mouse",
            "Key Binds",
            "All",
            "Filter keys or actions…",
            "Keybind Conflicts",
            "%d conflicting key bindings detected — rebind or reset to resolve.",
            "Reset All Keys",
            "Not Bound",
            "Press any key…",
            "Language",
            "Select a display language to apply immediately across the interface",
            "Filter languages…",
            "Locate Current Language",
            "Active",
            "Filter options…",
            labels,
            subtitles
        );
    }
}

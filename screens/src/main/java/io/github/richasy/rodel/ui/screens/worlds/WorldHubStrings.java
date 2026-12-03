package io.github.richasy.rodel.ui.screens.worlds;

import java.util.EnumMap;
import java.util.Map;

/**
 * Localized static UI chrome strings for the Singleplayer World Hub so {@code :screens}
 * stays 100% pure Java and platform-independent.
 */
public record WorldHubStrings(
    String title,
    String backLabel,
    String searchPlaceholder,
    String clearSearchLabel,
    String refreshTooltip,
    String createNewWorldLabel,
    String themeToLightTooltip,
    String themeToDarkTooltip,
    String worldCountFormat,
    String filteredCountFormat,
    Map<WorldSortMode, String> sortLabels,
    Map<WorldFilterMode, String> filterLabels,
    String loadingLabel,
    String loadErrorTitle,
    String retryLabel,
    String emptyNoWorldsTitle,
    String emptyNoWorldsDescription,
    String emptyNoMatchesTitle,
    String emptyNoMatchesDescription,
    String noSelectionTitle,
    String noSelectionDescription,
    String folderPathFormat,
    String detailsSectionTitle,
    String lastPlayedLabel,
    String neverPlayedLabel,
    String versionLabel,
    String gameModeLabel,
    String commandsBadge,
    String experimentalBadge,
    String lockedBadge,
    String upgradeBadge,
    String downgradeBadge,
    String incompatibleBadge,
    String warningLockedTitle,
    String warningLockedMessage,
    String warningDowngradeTitle,
    String warningDowngradeMessage,
    String warningUpgradeTitle,
    String warningUpgradeMessage,
    String warningIncompatibleTitle,
    String warningIncompatibleMessage,
    String renameAction,
    String backupAction,
    String openFolderAction,
    String recreateAction,
    String moreEditAction,
    String deleteAction,
    String renameModalTitle,
    String renameModalSubtitle,
    String renameFieldLabel,
    String renamePlaceholder,
    String renameErrorEmpty,
    String renameConfirm,
    String deleteModalTitle,
    String deleteWarningTitle,
    String deleteWarningFormat,
    String deleteConfirm,
    String cancelLabel
) {
    public WorldHubStrings {
        sortLabels = copyEnumMap(WorldSortMode.class, sortLabels);
        filterLabels = copyEnumMap(WorldFilterMode.class, filterLabels);
    }

    public String sortLabel(WorldSortMode mode) {
        return sortLabels.getOrDefault(mode, mode.name());
    }

    public String filterLabel(WorldFilterMode mode) {
        return filterLabels.getOrDefault(mode, mode.name());
    }

    public String formatWorldCount(int count) {
        return String.format(worldCountFormat, count);
    }

    public String formatFilteredCount(int shown, int total) {
        return String.format(filteredCountFormat, shown, total);
    }

    public String formatFolderPath(String levelId) {
        return String.format(folderPathFormat, levelId);
    }

    public String formatDeleteWarning(String worldName) {
        return String.format(deleteWarningFormat, worldName);
    }

    private static <E extends Enum<E>> Map<E, String> copyEnumMap(Class<E> type, Map<E, String> source) {
        EnumMap<E, String> copy = new EnumMap<>(type);
        if (source != null) {
            copy.putAll(source);
        }
        return Map.copyOf(copy);
    }

    /**
     * Clean English defaults for headless unit tests and SDK previews.
     */
    public static WorldHubStrings englishDefaults() {
        EnumMap<WorldSortMode, String> sorts = new EnumMap<>(WorldSortMode.class);
        sorts.put(WorldSortMode.RECENT, "Last Played");
        sorts.put(WorldSortMode.NAME, "Name");
        sorts.put(WorldSortMode.VERSION, "Version");
        sorts.put(WorldSortMode.GAMEMODE, "Game Mode");

        EnumMap<WorldFilterMode, String> filters = new EnumMap<>(WorldFilterMode.class);
        filters.put(WorldFilterMode.ALL, "All");
        filters.put(WorldFilterMode.SURVIVAL, "Survival");
        filters.put(WorldFilterMode.CREATIVE, "Creative");
        filters.put(WorldFilterMode.HARDCORE, "Hardcore");

        return new WorldHubStrings(
            "Select World",
            "Back",
            "Search worlds…",
            "Clear Search",
            "Refresh world list",
            "Create New World",
            "Switch to light theme",
            "Switch to dark theme",
            "%d worlds",
            "Showing %d of %d",
            sorts,
            filters,
            "Loading saved worlds…",
            "Unable to Load Worlds",
            "Retry",
            "No Worlds Yet",
            "Create your first Minecraft world to begin building and exploring.",
            "No Matching Worlds",
            "Try adjusting your search keywords or switching the game mode filter.",
            "Select a World",
            "Choose a world from the list to inspect details, launch, or manage backups.",
            "saves/%s",
            "World Information",
            "Last Played",
            "Not played yet",
            "Version",
            "Game Mode",
            "Commands",
            "Experimental",
            "Locked",
            "Upgrade",
            "Newer Version",
            "Incompatible",
            "World Locked",
            "This world is currently open in another instance of Minecraft.",
            "Created in a Newer Version",
            "Opening this world in an older version may cause corruption. Back up before continuing.",
            "World Upgrade Required",
            "This world was saved in an older Minecraft version and will be upgraded on launch.",
            "Incompatible World",
            "This world cannot be opened with the current version of Minecraft.",
            "Rename",
            "Backup",
            "Open Folder",
            "Recreate",
            "More Edit Options…",
            "Delete World",
            "Rename World",
            "Update the display name shown for this world save",
            "World Name",
            "Enter world name…",
            "World name cannot be empty.",
            "Save Name",
            "Delete World?",
            "Permanent Deletion",
            "\"%s\" will be permanently deleted and cannot be recovered.",
            "Delete Permanently",
            "Cancel"
        );
    }
}

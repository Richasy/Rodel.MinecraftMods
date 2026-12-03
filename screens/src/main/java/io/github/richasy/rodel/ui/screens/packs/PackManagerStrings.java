package io.github.richasy.rodel.ui.screens.packs;

/**
 * Localized static UI chrome strings supplied by the host platform for the Dual-Pane Pack Manager.
 */
public record PackManagerStrings(
    String backLabel,
    String applyLabel,
    String searchPlaceholder,
    String openFolderLabel,
    String openFolderTooltip,
    String refreshLabel,
    String dropHintTitle,
    String dropHintMessage,
    String availablePaneTitle,
    String selectedPaneTitle,
    String priorityHint,
    String addTooltip,
    String removeTooltip,
    String moveUpTooltip,
    String moveDownTooltip,
    String requiredBadgeLabel,
    String incompatibleBadgeLabel,
    String emptyAvailableTitle,
    String emptyAvailableDescription,
    String emptySelectedTitle,
    String emptySelectedDescription,
    String noSearchResultsTitle,
    String noSearchResultsDescription,
    String clearSearchLabel,
    String themeToLightTooltip,
    String themeToDarkTooltip
) {
    public static PackManagerStrings englishDefaults() {
        return new PackManagerStrings(
            "Cancel",
            "Done",
            "Search packs…",
            "Open Pack Folder",
            "Open the pack directory in your system file manager",
            "Refresh",
            "Drag & Drop Packs",
            "Drag and drop .zip pack files directly onto this window to install",
            "Available",
            "Selected",
            "Higher packs take priority",
            "Enable Pack",
            "Disable Pack",
            "Move Up",
            "Move Down",
            "Required",
            "Incompatible",
            "No Available Packs",
            "Drop .zip packs onto this window or open the pack folder to add more.",
            "No Active Packs",
            "Enable packs from the Available pane on the left.",
            "No Matching Packs",
            "Try a different search keyword or clear your filter.",
            "Clear Search",
            "Switch to light theme",
            "Switch to dark theme"
        );
    }
}

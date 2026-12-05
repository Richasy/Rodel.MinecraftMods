package io.github.richasy.rodel.ui.screens.pause;

import java.util.Locale;

/**
 * Localized strings for the In-World Live Game Rules Editor.
 */
public record InWorldGameRulesStrings(
    String eyebrow,
    String title,
    String backLabel,
    String cancelLabel,
    String doneLabel,
    String onLabel,
    String offLabel,
    String allCategoriesLabel,
    String comboFilterPlaceholder,
    String searchPlaceholder,
    String revertPendingLabel,
    String revertTooltip,
    String modifiedBadge,
    String defaultFormat,
    String invalidIntegerError,
    String loadingStatus,
    String cleanStatus,
    String pendingStatusFormat,
    String invalidStatus,
    String noResultsTitle,
    String noResultsDesc,
    String clearFilterLabel,
    String discardTitle,
    String discardMessage,
    String discardConfirmLabel,
    String discardCancelLabel
) {
    public String formatDefault(String value) {
        return String.format(Locale.ROOT, defaultFormat, value);
    }

    public String formatPendingStatus(int count) {
        return String.format(Locale.ROOT, pendingStatusFormat, count);
    }

    public static InWorldGameRulesStrings englishDefaults() {
        return new InWorldGameRulesStrings(
            "World Options · Live Rules",
            "Edit Game Rules",
            "Back",
            "Cancel",
            "Done",
            "On",
            "Off",
            "All Categories",
            "Filter options…",
            "Search game rules…",
            "Revert Changes",
            "Revert to server value",
            "Modified",
            "Default: %s",
            "Enter a valid integer.",
            "Retrieving live game rules from server…",
            "All game rules match the active world",
            "%d unsaved rule changes ready to apply",
            "Fix invalid numeric values before applying",
            "No Matching Game Rules",
            "Try a different rule name, identifier, or category filter.",
            "Clear Filter",
            "Game Rule Changes",
            "Are you sure you want to discard your pending game rule changes?",
            "Discard Changes",
            "Keep Editing"
        );
    }
}

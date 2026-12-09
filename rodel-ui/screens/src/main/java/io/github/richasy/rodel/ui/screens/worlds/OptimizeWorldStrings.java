package io.github.richasy.rodel.ui.screens.worlds;

/**
 * Localized UI strings for the World Optimization progress screen.
 */
public record OptimizeWorldStrings(
    String title,
    String convertedLabel,
    String skippedLabel,
    String totalLabel,
    String progressCounterFormat,
    String progressPercentFormat,
    String cancelLabel
) {
    public String formatCounter(int done, int total) {
        return String.format(progressCounterFormat, done, total);
    }

    public String formatPercent(int percent) {
        return String.format(progressPercentFormat, percent);
    }

    public static OptimizeWorldStrings englishDefaults(String worldName) {
        String safe = worldName != null && !worldName.isBlank() ? worldName : "World";
        return new OptimizeWorldStrings(
            "Optimizing World \"" + safe + "\"",
            "Converted",
            "Skipped",
            "Total Chunks",
            "%d / %d",
            "%d%%",
            "Cancel"
        );
    }
}

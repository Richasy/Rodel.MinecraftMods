package io.github.richasy.rodel.ui.screens.worlds;

/**
 * Localized UI strings for the World Experiments workbench.
 */
public record ExperimentsStrings(
    String title,
    String eyebrow,
    String backLabel,
    String warningTitle,
    String warningMessage,
    String groupTitle,
    String groupSubtitle,
    String toggleOn,
    String toggleOff,
    String emptyTitle,
    String emptyDescription,
    String activeCountFormat,
    String cancelLabel,
    String doneLabel
) {
    public String formatActiveCount(int count) {
        return String.format(activeCountFormat, count);
    }

    public static ExperimentsStrings englishDefaults() {
        return new ExperimentsStrings(
            "Experiments",
            "Create World · Preview Features",
            "Back",
            "Experimental Features",
            "Experiments are potential new features. Be careful as things might break. Experiments cannot be turned off after world creation.",
            "Available Experiments",
            "Enable preview gameplay packs for this new world",
            "On",
            "Off",
            "No Experiments Available",
            "There are no optional experimental feature packs available in this version.",
            "%d enabled",
            "Cancel",
            "Done"
        );
    }
}

package io.github.richasy.rodel.ui.screens.title;

import java.util.Objects;

/**
 * Localized strings for the Title Screen quick-language selector flyout.
 */
public record TitleLanguageStrings(
    String title,
    String filterPlaceholder,
    String locateCurrentTooltip,
    String activeBadge,
    String moreSettingsLabel,
    String noResultsTitle,
    String noResultsDescription
) {
    public TitleLanguageStrings {
        title = Objects.requireNonNullElse(title, "Language");
        filterPlaceholder = Objects.requireNonNullElse(filterPlaceholder, "Filter languages…");
        locateCurrentTooltip = Objects.requireNonNullElse(locateCurrentTooltip, "Locate Current Language");
        activeBadge = Objects.requireNonNullElse(activeBadge, "Active");
        moreSettingsLabel = Objects.requireNonNullElse(moreSettingsLabel, "More Language & Font Settings…");
        noResultsTitle = Objects.requireNonNullElse(noResultsTitle, "No Matching Languages");
        noResultsDescription = Objects.requireNonNullElse(
            noResultsDescription,
            "Try searching by language name, region, or locale code."
        );
    }

    public static TitleLanguageStrings englishDefaults() {
        return new TitleLanguageStrings(
            "Language",
            "Filter languages…",
            "Locate Current Language",
            "Active",
            "More Language & Font Settings…",
            "No Matching Languages",
            "Try searching by language name, region, or locale code."
        );
    }
}

package io.github.richasy.rodel.ui.screens.pause;

import java.util.Locale;

/**
 * Localized strings for the Chat &amp; Social Restrictions Inspector.
 */
public record RestrictionsStrings(
    String eyebrow,
    String title,
    String backLabel,
    String doneLabel,
    String activeSectionTitle,
    String activeSectionSubtitle,
    String permissionsSectionTitle,
    String permissionsSectionSubtitle,
    String clearTitle,
    String clearDesc,
    String allowedBadge,
    String deniedBadge,
    String statusAllClearFormat,
    String statusRestrictedFormat
) {
    public String formatAllClear(int allowed, int total) {
        return String.format(Locale.ROOT, statusAllClearFormat, allowed, total);
    }

    public String formatRestricted(int count) {
        return String.format(Locale.ROOT, statusRestrictedFormat, count);
    }

    public static RestrictionsStrings englishDefaults() {
        return new RestrictionsStrings(
            "World Options · Chat Safety",
            "Restrictions",
            "Back",
            "Done",
            "Active Restrictions",
            "Policy or client settings currently limiting communication",
            "Session Permissions",
            "Effective chat and command capabilities for this session",
            "No Active Restrictions",
            "Chat and command capabilities are unrestricted for this session.",
            "Allowed",
            "Denied",
            "%d of %d permissions active",
            "%d active restrictions"
        );
    }
}

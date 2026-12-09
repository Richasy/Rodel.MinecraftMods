package io.github.richasy.rodel.ui.screens.title;

import java.util.Locale;

/**
 * Two curated Title Screen home styles selectable by the player (live via F8 or utility icon).
 */
public enum TitleLayoutVariant {
    /** Sidebar style: logo crowned atop the left progressive-blur editorial column, leaving the 4K vista 100% open. */
    SIDEBAR,
    /** Centered monument style: giant hero 3D stone wordmark centered over the vista with symmetrical bottom commands. */
    CENTERED;

    public TitleLayoutVariant next() {
        return this == SIDEBAR ? CENTERED : SIDEBAR;
    }

    public static TitleLayoutVariant parseOrDefault(String name, TitleLayoutVariant fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        String normalized = name.strip().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "SIDEBAR", "SWISS_EDITORIAL" -> SIDEBAR;
            case "CENTERED", "MONUMENT_CENTER" -> CENTERED;
            default -> fallback;
        };
    }
}

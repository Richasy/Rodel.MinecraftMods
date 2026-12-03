package io.github.richasy.rodel.ui.screens.title;

/**
 * Distinct art-directed Title Screen visual layouts showcasing the framework's flexibility.
 */
public enum TitleLayoutVariant {
    /** Proposal A: Centered 3D poster title above a compact floating frosted command stage. */
    CINEMATIC_HORIZON,
    /** Proposal B: Full-height frosted glass left navigation rail + unobstructed right panoramic stage. */
    EDITORIAL_GLASS_RAIL,
    /** Proposal C: Monumental open panorama + centered 3D title + full-span bottom architectural glass dock. */
    ARCHITECTURAL_DOCK;

    public TitleLayoutVariant next() {
        TitleLayoutVariant[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static TitleLayoutVariant parseOrDefault(String name, TitleLayoutVariant fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        for (TitleLayoutVariant v : values()) {
            if (v.name().equalsIgnoreCase(name.strip())) {
                return v;
            }
        }
        return fallback;
    }
}

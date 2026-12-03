package io.github.richasy.rodel.ui.screens.title;

/**
 * Three restrained, typography- and composition-driven main menu art directions.
 */
public enum TitleLayoutVariant {
    /** Proposal 1: Centered monumental 3D stone title + clean solid primary anchor + frameless typographic nav. */
    MONUMENT_CENTER,
    /** Proposal 2: Swiss editorial left typographic column over soft feathered veil + open right 3D title vista. */
    SWISS_EDITORIAL,
    /** Proposal 3: 82% unobstructed gallery panorama + sleek 68px full-width frosted architectural bottom bar. */
    GALLERY_STAGE;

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

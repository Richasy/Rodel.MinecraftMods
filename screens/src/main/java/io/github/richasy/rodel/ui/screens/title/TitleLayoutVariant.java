package io.github.richasy.rodel.ui.screens.title;

/**
 * Three genuinely distinct AAA game main menu art directions built on the same pure-Java framework.
 */
public enum TitleLayoutVariant {
    /** Proposal 1: Frameless floating chamfered emerald/obsidian game menu over glowing twilight fireflies. */
    AETHER_CHRONICLE,
    /** Proposal 2: Asymmetrical cyber-obsidian diagonal energy veil with numbered blade nav & right 3D poster vista. */
    OBSIDIAN_PRISM,
    /** Proposal 3: Warm sunset amber atmosphere with gilded octagonal obsidian shrine deck and relic cards. */
    GOLDEN_RELIC;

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

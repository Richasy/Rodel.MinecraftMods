package io.github.richasy.rodel.ui.mc.api;

/**
 * Opt-in marker interface for screens that should receive Rodel UI's sharp 0px architectural
 * smoked-glass tooltip frames and FreeType 2 MiSans rich-text tooltip lines.
 */
public interface RodelTooltipStyleMarker {
    /**
     * Returns {@code true} when this screen currently opts into Rodel architectural tooltip styling.
     */
    default boolean useRodelTooltipStyle() {
        return true;
    }
}

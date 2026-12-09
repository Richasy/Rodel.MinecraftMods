package io.github.richasy.rodel.ui.mc.api.immersive;

import org.jspecify.annotations.Nullable;

/**
 * User-selectable framing personality for Rodel's immersive camera transitions.
 */
public enum ImmersiveCameraStyle {
    /** Classic 3A front-three-quarter inventory portrait and over-the-shoulder workstation framing. */
    HERO_SIDE,
    /** Closer over-the-shoulder framing for both inventory and workstations. */
    OVER_SHOULDER,
    /** Subtle first-person focal zoom without detaching into third person. */
    SUBTLE_ZOOM;

    public static ImmersiveCameraStyle parseOrDefault(@Nullable String raw, ImmersiveCameraStyle fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        for (ImmersiveCameraStyle value : values()) {
            if (value.name().equalsIgnoreCase(raw.trim())) {
                return value;
            }
        }
        return fallback;
    }
}

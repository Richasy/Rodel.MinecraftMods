package io.github.richasy.rodel.ui.mc.api.immersive;

import org.jspecify.annotations.Nullable;

/**
 * Behavior when third-person camera orbit is blocked by nearby walls or ineligible player state.
 */
public enum ImmersiveFallbackStrategy {
    /** Stay in first-person and apply a subtle focal pull-in alongside standard 2D panel pop-in. */
    LIGHT_PUSH_IN,
    /** Keep the vanilla perspective untouched and only play the 2D panel pop-in. */
    KEEP_VIEW;

    public static ImmersiveFallbackStrategy parseOrDefault(@Nullable String raw, ImmersiveFallbackStrategy fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        for (ImmersiveFallbackStrategy value : values()) {
            if (value.name().equalsIgnoreCase(raw.trim())) {
                return value;
            }
        }
        return fallback;
    }
}

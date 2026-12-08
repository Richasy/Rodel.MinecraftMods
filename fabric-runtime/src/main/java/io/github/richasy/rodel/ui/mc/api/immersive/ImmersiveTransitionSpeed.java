package io.github.richasy.rodel.ui.mc.api.immersive;

import org.jspecify.annotations.Nullable;

/**
 * Transition cadence governing both camera orbit duration and synchronized 2D panel pop-in.
 */
public enum ImmersiveTransitionSpeed {
    RELAXED(0.50f, 0.36f, 0.30f),
    STANDARD(0.38f, 0.28f, 0.24f),
    SNAPPY(0.25f, 0.19f, 0.17f);

    private final float enterSeconds;
    private final float exitSeconds;
    private final float uiPopSeconds;

    ImmersiveTransitionSpeed(float enterSeconds, float exitSeconds, float uiPopSeconds) {
        this.enterSeconds = enterSeconds;
        this.exitSeconds = exitSeconds;
        this.uiPopSeconds = uiPopSeconds;
    }

    public float enterSeconds() {
        return enterSeconds;
    }

    public float exitSeconds() {
        return exitSeconds;
    }

    public float uiPopSeconds() {
        return uiPopSeconds;
    }

    public static ImmersiveTransitionSpeed parseOrDefault(@Nullable String raw, ImmersiveTransitionSpeed fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        for (ImmersiveTransitionSpeed value : values()) {
            if (value.name().equalsIgnoreCase(raw.trim())) {
                return value;
            }
        }
        return fallback;
    }
}

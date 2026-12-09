package io.github.richasy.rodel.ui.core.motion;

/**
 * Time-curve easing functions aligned with Fluent / modern desktop motion choreography.
 */
@FunctionalInterface
public interface Easing {
    float apply(float t);

    Easing LINEAR = t -> clamp01(t);

    Easing EASE_OUT_CUBIC = t -> {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    };

    Easing EASE_OUT_QUINT = t -> {
        float u = 1f - clamp01(t);
        return 1f - u * u * u * u * u;
    };

    Easing EASE_OUT_EXPO = t -> {
        float x = clamp01(t);
        return x >= 1f ? 1f : 1f - (float) Math.pow(2.0, -10.0 * x);
    };

    Easing EASE_IN_OUT_CUBIC = t -> {
        float x = clamp01(t);
        return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2.0 * x + 2.0, 3.0) / 2f;
    };

    /** Fluent Decelerate curve: fast initial response with a calm, crisp settle. */
    Easing FLUENT_DECELERATE = cubicBezier(0.0f, 0.0f, 0.0f, 1.0f);

    /** Fluent Standard curve: balanced acceleration and deceleration for state changes. */
    Easing FLUENT_STANDARD = cubicBezier(0.8f, 0.0f, 0.2f, 1.0f);

    static Easing cubicBezier(float x1, float y1, float x2, float y2) {
        return t -> {
            float x = clamp01(t);
            if (x <= 0f) return 0f;
            if (x >= 1f) return 1f;
            float u = x;
            for (int i = 0; i < 6; i++) {
                float cx = sampleBezier(u, x1, x2) - x;
                float dx = sampleBezierDerivative(u, x1, x2);
                if (Math.abs(cx) < 1e-5f || Math.abs(dx) < 1e-5f) {
                    break;
                }
                u = clamp01(u - cx / dx);
            }
            return sampleBezier(u, y1, y2);
        };
    }

    private static float sampleBezier(float t, float p1, float p2) {
        float inv = 1f - t;
        return 3f * inv * inv * t * p1 + 3f * inv * t * t * p2 + t * t * t;
    }

    private static float sampleBezierDerivative(float t, float p1, float p2) {
        float inv = 1f - t;
        return 3f * inv * inv * p1 + 6f * inv * t * (p2 - p1) + 3f * t * t * (1f - p2);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}

package io.github.richasy.rodel.ui.core.theme;

/**
 * ARGB color manipulation helpers.
 */
public final class ColorUtil {
    public static final int OPAQUE_WHITE = 0xFFFFFFFF;

    private ColorUtil() {}

    public static int lerp(int from, int to, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((from >>> 24) & 0xFF) * (1f - clamped) + ((to >>> 24) & 0xFF) * clamped);
        int r = Math.round(((from >>> 16) & 0xFF) * (1f - clamped) + ((to >>> 16) & 0xFF) * clamped);
        int g = Math.round(((from >>> 8) & 0xFF) * (1f - clamped) + ((to >>> 8) & 0xFF) * clamped);
        int b = Math.round((from & 0xFF) * (1f - clamped) + (to & 0xFF) * clamped);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int argb, float alphaScale) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, alphaScale)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static int setAlpha(int argb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0x00FFFFFF);
    }
}

package io.github.richasy.hearthharvest.core;

/**
 * Pure, Minecraft-independent color math powering dynamic Cooking Pot broth tinting and
 * dish-matched aromatic steam wisps.
 */
public final class BrothColorCalculator {
    /** Clear simmering water tint when cooking begins. */
    public static final int WATER_BROTH_RGB = 0x6BB6CC;
    /** Warm neutral savory stock fallback when inputs have no explicit dish color yet. */
    public static final int SAVORY_STOCK_RGB = 0xC9955A;

    /** Resolved dynamic broth render state (negative rgb indicates empty pot with no broth surface). */
    public record BrothVisual(int rgb, int alpha) {
        public static final BrothVisual NONE = new BrothVisual(-1, 0);

        public boolean isVisible() {
            return rgb >= 0 && alpha > 0;
        }

        public int packedArgb() {
            return packArgb(rgb, alpha);
        }
    }

    private BrothColorCalculator() {}

    /**
     * Resolves the live broth surface tint and alpha from pot contents and simmering progress.
     *
     * @param targetDishRgb 24-bit RGB dish accent color (or negative to fall back to savory stock)
     * @param hasMeal true if finished meal portions sit in the pot
     * @param activelyCooking true if a matched recipe is currently simmering over heat
     * @param cookProgress01 normalized cooking progress in {@code [0.0F, 1.0F]}
     * @param hasInputs true if raw ingredients sit inside the pot
     */
    public static BrothVisual resolveLiveBroth(
        int targetDishRgb,
        boolean hasMeal,
        boolean activelyCooking,
        float cookProgress01,
        boolean hasInputs
    ) {
        int dishRgb = targetDishRgb >= 0 ? (targetDishRgb & 0xFFFFFF) : SAVORY_STOCK_RGB;
        if (hasMeal) {
            return new BrothVisual(dishRgb, 238);
        }
        if (activelyCooking) {
            float progress = clamp01(cookProgress01);
            // Smooth ease-out curve so even early simmering hints at the dish's signature palette
            float blend = 0.28F + 0.72F * (1.0F - (1.0F - progress) * (1.0F - progress));
            int rgb = lerpRgb(WATER_BROTH_RGB, dishRgb, blend);
            int alpha = Math.round(188 + 46 * progress);
            return new BrothVisual(rgb, alpha);
        }
        if (hasInputs) {
            int rgb = lerpRgb(WATER_BROTH_RGB, dishRgb, 0.35F);
            return new BrothVisual(rgb, 178);
        }
        return BrothVisual.NONE;
    }

    /** Softens a broth color toward warm steam white for appetizing rising steam wisps. */
    public static int steamTintRgb(int brothRgb) {
        if (brothRgb < 0) {
            return 0xEAE6DF;
        }
        return lerpRgb(brothRgb & 0xFFFFFF, 0xFFF5E8, 0.45F);
    }

    /** Linearly interpolates two 24-bit RGB colors with {@code t} clamped to {@code [0, 1]}. */
    public static int lerpRgb(int fromRgb, int toRgb, float t) {
        float k = clamp01(t);
        int r0 = (fromRgb >> 16) & 0xFF;
        int g0 = (fromRgb >> 8) & 0xFF;
        int b0 = fromRgb & 0xFF;
        int r1 = (toRgb >> 16) & 0xFF;
        int g1 = (toRgb >> 8) & 0xFF;
        int b1 = toRgb & 0xFF;
        int r = Math.round(r0 + (r1 - r0) * k);
        int g = Math.round(g0 + (g1 - g0) * k);
        int b = Math.round(b0 + (b1 - b0) * k);
        return (r << 16) | (g << 8) | b;
    }

    /** Packs 24-bit RGB and 8-bit alpha into ARGB int for 26.3 {@code SubmitNodeCollector}. */
    public static int packArgb(int rgb, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}

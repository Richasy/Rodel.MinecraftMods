package io.github.richasy.rodel.ui.core.theme;

/**
 * Immutable HUD design tokens for localized backdrop blur panels, hotbar slots,
 * progress/locator bars, survival vitals, crosshair, and attack cooldown indicators.
 */
public record HudPalette(
    int blurTint,
    float blurMaxTintOpacity,
    int slotFill,
    int slotBorder,
    int slotActiveFill,
    int slotActiveBorder,
    int slotActiveHighlight,
    int slotActiveShadow,
    int slotActiveGlint,
    int barTrack,
    int barBorder,
    int xpFill,
    int jumpFill,
    int locatorFill,
    int vitalHeart,
    int vitalAbsorption,
    int vitalPoison,
    int vitalWither,
    int vitalFrozen,
    int vitalArmor,
    int vitalFood,
    int vitalHunger,
    int vitalAir,
    int vitalMount,
    int textShadow,
    int crosshairColor,
    int cooldownTrack,
    int cooldownFill
) {
    /**
     * Smoothly interpolates all HUD tokens between two theme palettes.
     */
    public static HudPalette lerp(HudPalette a, HudPalette b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        if (c <= 0f) {
            return a;
        }
        if (c >= 1f) {
            return b;
        }
        return new HudPalette(
            ColorUtil.lerp(a.blurTint, b.blurTint, c),
            a.blurMaxTintOpacity + (b.blurMaxTintOpacity - a.blurMaxTintOpacity) * c,
            ColorUtil.lerp(a.slotFill, b.slotFill, c),
            ColorUtil.lerp(a.slotBorder, b.slotBorder, c),
            ColorUtil.lerp(a.slotActiveFill, b.slotActiveFill, c),
            ColorUtil.lerp(a.slotActiveBorder, b.slotActiveBorder, c),
            ColorUtil.lerp(a.slotActiveHighlight, b.slotActiveHighlight, c),
            ColorUtil.lerp(a.slotActiveShadow, b.slotActiveShadow, c),
            ColorUtil.lerp(a.slotActiveGlint, b.slotActiveGlint, c),
            ColorUtil.lerp(a.barTrack, b.barTrack, c),
            ColorUtil.lerp(a.barBorder, b.barBorder, c),
            ColorUtil.lerp(a.xpFill, b.xpFill, c),
            ColorUtil.lerp(a.jumpFill, b.jumpFill, c),
            ColorUtil.lerp(a.locatorFill, b.locatorFill, c),
            ColorUtil.lerp(a.vitalHeart, b.vitalHeart, c),
            ColorUtil.lerp(a.vitalAbsorption, b.vitalAbsorption, c),
            ColorUtil.lerp(a.vitalPoison, b.vitalPoison, c),
            ColorUtil.lerp(a.vitalWither, b.vitalWither, c),
            ColorUtil.lerp(a.vitalFrozen, b.vitalFrozen, c),
            ColorUtil.lerp(a.vitalArmor, b.vitalArmor, c),
            ColorUtil.lerp(a.vitalFood, b.vitalFood, c),
            ColorUtil.lerp(a.vitalHunger, b.vitalHunger, c),
            ColorUtil.lerp(a.vitalAir, b.vitalAir, c),
            ColorUtil.lerp(a.vitalMount, b.vitalMount, c),
            ColorUtil.lerp(a.textShadow, b.textShadow, c),
            ColorUtil.lerp(a.crosshairColor, b.crosshairColor, c),
            ColorUtil.lerp(a.cooldownTrack, b.cooldownTrack, c),
            ColorUtil.lerp(a.cooldownFill, b.cooldownFill, c)
        );
    }
}

package io.github.richasy.rodel.ui.core.theme;

import org.jspecify.annotations.Nullable;

/**
 * External hot-reloadable design token overrides loaded from {@code config/rodel-ui-tokens.json}.
 * Null fields inherit the active built-in RMCL theme defaults cleanly.
 */
public record TokenOverrides(
    @Nullable Float cornerRadius,
    @Nullable Float acrylicBlurRadius,
    @Nullable Integer accentPrimary,
    @Nullable Integer accentHover,
    @Nullable Boolean reducedMotion
) {
    public static final TokenOverrides EMPTY = new TokenOverrides(null, null, null, null, null);

    public UiTheme applyTo(UiTheme base) {
        if (base == null || base.isHighContrast()) {
            return base;
        }
        UiTheme result = base;
        if (cornerRadius != null && cornerRadius >= 0f && cornerRadius <= 24f) {
            result = result.withCornerRadius(cornerRadius);
        }
        if (acrylicBlurRadius != null && acrylicBlurRadius >= 0f && acrylicBlurRadius <= 48f) {
            result = result.withAcrylicBlurRadius(acrylicBlurRadius);
        }
        if (accentPrimary != null) {
            int hover = accentHover != null ? accentHover : ColorUtil.lerp(accentPrimary, 0xFFFFFFFF, 0.12f);
            int pressed = ColorUtil.lerp(accentPrimary, 0xFF000000, 0.35f);
            int border = ColorUtil.lerp(accentPrimary, 0xFF000000, 0.28f);
            int highlight = ColorUtil.lerp(accentPrimary, 0xFFFFFFFF, 0.38f);
            result = result.withAccent(accentPrimary, hover, pressed, result.primaryInk(), border, highlight);
        }
        return result;
    }
}

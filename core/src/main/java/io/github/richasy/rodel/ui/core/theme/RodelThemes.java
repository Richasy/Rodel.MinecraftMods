package io.github.richasy.rodel.ui.core.theme;

/**
 * Canonical RMCL color palettes synchronized with LauncherAppearance and LauncherSurfaceMaterials.
 */
public final class RodelThemes {
    private RodelThemes() {}

    public static final UiTheme LIGHT = new UiTheme(
        ThemeMode.LIGHT,
        0xFF30291E, // ink
        0xFF574A34, // muted
        0xFF75644D, // quiet
        0xEBFFFCEF, // surface (warm cream translucent)
        0xF4FFFFFA, // surfaceTopSheen
        0xE6F7F0DB, // surfaceBottomSheen
        0xF7FFF4D9, // surfaceHover
        0xFFC7A366, // surfacePressed
        0xDDE0DED7, // surfaceDisabled
        0xFF34240F, // pressedInk
        0xFFE7C991, // selectionSurface
        0xFF463116, // selectionInk
        0xA69B722F, // edge
        0xE0B8AD94, // buttonEdge
        0xF5FFFFF9, // bevelHighlight
        0x598C6A34, // bevelShadow
        0x7387602C, // insetShadow
        0xF2FFFFFA, // glint
        0x48694C1F, // shadow
        0xFF5B8730, // primary
        0xFF699739, // primaryHover
        0xFF29441C, // primaryPressed
        0xFFFFFFF0, // primaryInk
        0xFF3B5924, // primaryBorder
        0xFFA4C86B, // primaryHighlight
        0xFF334F21, // primaryShadow
        0xFF8B581D, // focus
        0x0CFFF8E4, // shadeTop
        0xB2FFF7E1, // shadeBottom
        0x48FFF8E4, // shadeLeft
        0x00FFF8E4, // shadeRight
        0f,         // cornerRadius (RMCL sharp architectural bevels)
        20f         // acrylicBlurRadius
    );

    public static final UiTheme DARK = new UiTheme(
        ThemeMode.DARK,
        0xFFF0F1E6, // ink
        0xFFC0CCC3, // muted
        0xFF93A4A0, // quiet
        0xE6182225, // surface (deep slate translucent)
        0xEA1E2B2F, // surfaceTopSheen
        0xE8131C1F, // surfaceBottomSheen
        0xF2344346, // surfaceHover
        0xFF283639, // surfacePressed
        0xCC333D40, // surfaceDisabled
        0xFFE0E7D6, // pressedInk
        0xFF3C4A4D, // selectionSurface
        0xFFF4F2E9, // selectionInk
        0xA86E827F, // edge
        0x8A5C6E6B, // buttonEdge
        0x54E2E6CF, // bevelHighlight
        0xC0020C0F, // bevelShadow
        0xC4040F13, // insetShadow
        0x99D2E6CE, // glint
        0x78040C0F, // shadow
        0xFF76AC47, // primary
        0xFF86BC55, // primaryHover
        0xFF304D25, // primaryPressed
        0xFFFFFFE9, // primaryInk
        0xFF476A31, // primaryBorder
        0xFFBCDB8E, // primaryHighlight
        0xFF355C24, // primaryShadow
        0xFFF4DE9B, // focus
        0x0C09161B, // shadeTop
        0xB8061216, // shadeBottom
        0x7209161B, // shadeLeft
        0x0009161B, // shadeRight
        0f,         // cornerRadius
        20f         // acrylicBlurRadius
    );

    public static final UiTheme HIGH_CONTRAST = new UiTheme(
        ThemeMode.HIGH_CONTRAST,
        0xFFFFFFFF, // ink
        0xFFEEEEEE, // muted
        0xFFC6C6C6, // quiet
        0xFF000000, // surface
        0xFF000000, // surfaceTopSheen
        0xFF000000, // surfaceBottomSheen
        0xFF202020, // surfaceHover
        0xFF000000, // surfacePressed
        0xFF000000, // surfaceDisabled
        0xFFFFFFFF, // pressedInk
        0xFFFFFF00, // selectionSurface
        0xFF000000, // selectionInk
        0xFFFFFFFF, // edge
        0xFFFFFFFF, // buttonEdge
        0x00000000, // bevelHighlight
        0x00000000, // bevelShadow
        0x00000000, // insetShadow
        0x00000000, // glint
        0x00000000, // shadow
        0xFFFFFF00, // primary
        0xFFFFF37A, // primaryHover
        0xFF000000, // primaryPressed
        0xFF000000, // primaryInk
        0xFFFFFFFF, // primaryBorder
        0x00000000, // primaryHighlight
        0x00000000, // primaryShadow
        0xFFFFFF00, // focus
        0x00000000, // shadeTop
        0x00000000, // shadeBottom
        0x00000000, // shadeLeft
        0x00000000, // shadeRight
        0f,
        0f
    );

    public static UiTheme of(ThemeMode mode) {
        return switch (mode) {
            case LIGHT -> LIGHT;
            case DARK -> DARK;
            case HIGH_CONTRAST -> HIGH_CONTRAST;
        };
    }
}

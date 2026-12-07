package io.github.richasy.rodel.ui.core.theme;

/**
 * Immutable design token snapshot matching Rodel Minecraft Launcher's Sprout appearance model.
 * Sibling mods may derive custom themes via {@link #withAccent(int, int, int, int, int, int)}.
 */
public record UiTheme(
    ThemeMode mode,
    int ink,
    int muted,
    int quiet,
    int surface,
    int surfaceTopSheen,
    int surfaceBottomSheen,
    int surfaceHover,
    int surfacePressed,
    int surfaceDisabled,
    int pressedInk,
    int selectionSurface,
    int selectionInk,
    int edge,
    int buttonEdge,
    int bevelHighlight,
    int bevelShadow,
    int insetShadow,
    int glint,
    int shadow,
    int primary,
    int primaryHover,
    int primaryPressed,
    int primaryInk,
    int primaryBorder,
    int primaryHighlight,
    int primaryShadow,
    int focus,
    int shadeTop,
    int shadeBottom,
    int shadeLeft,
    int shadeRight,
    float cornerRadius,
    float acrylicBlurRadius,
    SemanticPalette semantics,
    EditorialCtaPalette editorialCta,
    HudPalette hud,
    DebugPalette debug,
    ContainerPalette containers,
    InGamePalette inGame
) {
    public boolean isLight() {
        return mode == ThemeMode.LIGHT;
    }

    public boolean isDark() {
        return mode == ThemeMode.DARK;
    }

    public boolean isHighContrast() {
        return mode == ThemeMode.HIGH_CONTRAST;
    }

    public UiTheme withCornerRadius(float radius) {
        return new UiTheme(
            mode, ink, muted, quiet, surface, surfaceTopSheen, surfaceBottomSheen,
            surfaceHover, surfacePressed, surfaceDisabled, pressedInk,
            selectionSurface, selectionInk, edge, buttonEdge,
            bevelHighlight, bevelShadow, insetShadow, glint, shadow,
            primary, primaryHover, primaryPressed, primaryInk, primaryBorder, primaryHighlight, primaryShadow,
            focus, shadeTop, shadeBottom, shadeLeft, shadeRight, radius, acrylicBlurRadius,
            semantics, editorialCta, hud, debug, containers, inGame
        );
    }

    public UiTheme withAcrylicBlurRadius(float blur) {
        return new UiTheme(
            mode, ink, muted, quiet, surface, surfaceTopSheen, surfaceBottomSheen,
            surfaceHover, surfacePressed, surfaceDisabled, pressedInk,
            selectionSurface, selectionInk, edge, buttonEdge,
            bevelHighlight, bevelShadow, insetShadow, glint, shadow,
            primary, primaryHover, primaryPressed, primaryInk, primaryBorder, primaryHighlight, primaryShadow,
            focus, shadeTop, shadeBottom, shadeLeft, shadeRight, cornerRadius, blur,
            semantics, editorialCta, hud, debug, containers, inGame
        );
    }

    public UiTheme withAccent(
        int newPrimary,
        int newPrimaryHover,
        int newPrimaryPressed,
        int newPrimaryInk,
        int newPrimaryBorder,
        int newPrimaryHighlight
    ) {
        return new UiTheme(
            mode, ink, muted, quiet, surface, surfaceTopSheen, surfaceBottomSheen,
            surfaceHover, surfacePressed, surfaceDisabled, pressedInk,
            selectionSurface, selectionInk, edge, buttonEdge,
            bevelHighlight, bevelShadow, insetShadow, glint, shadow,
            newPrimary, newPrimaryHover, newPrimaryPressed, newPrimaryInk,
            newPrimaryBorder, newPrimaryHighlight, primaryShadow,
            focus, shadeTop, shadeBottom, shadeLeft, shadeRight, cornerRadius, acrylicBlurRadius,
            semantics, editorialCta, hud, debug, containers, inGame
        );
    }

    /**
     * Smoothly interpolates all visual tokens between two themes for animated theme cross-fades.
     */
    public static UiTheme lerp(UiTheme a, UiTheme b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        if (c <= 0.001f) return a;
        if (c >= 0.999f) return b;
        return new UiTheme(
            c < 0.5f ? a.mode : b.mode,
            ColorUtil.lerp(a.ink, b.ink, c),
            ColorUtil.lerp(a.muted, b.muted, c),
            ColorUtil.lerp(a.quiet, b.quiet, c),
            ColorUtil.lerp(a.surface, b.surface, c),
            ColorUtil.lerp(a.surfaceTopSheen, b.surfaceTopSheen, c),
            ColorUtil.lerp(a.surfaceBottomSheen, b.surfaceBottomSheen, c),
            ColorUtil.lerp(a.surfaceHover, b.surfaceHover, c),
            ColorUtil.lerp(a.surfacePressed, b.surfacePressed, c),
            ColorUtil.lerp(a.surfaceDisabled, b.surfaceDisabled, c),
            ColorUtil.lerp(a.pressedInk, b.pressedInk, c),
            ColorUtil.lerp(a.selectionSurface, b.selectionSurface, c),
            ColorUtil.lerp(a.selectionInk, b.selectionInk, c),
            ColorUtil.lerp(a.edge, b.edge, c),
            ColorUtil.lerp(a.buttonEdge, b.buttonEdge, c),
            ColorUtil.lerp(a.bevelHighlight, b.bevelHighlight, c),
            ColorUtil.lerp(a.bevelShadow, b.bevelShadow, c),
            ColorUtil.lerp(a.insetShadow, b.insetShadow, c),
            ColorUtil.lerp(a.glint, b.glint, c),
            ColorUtil.lerp(a.shadow, b.shadow, c),
            ColorUtil.lerp(a.primary, b.primary, c),
            ColorUtil.lerp(a.primaryHover, b.primaryHover, c),
            ColorUtil.lerp(a.primaryPressed, b.primaryPressed, c),
            ColorUtil.lerp(a.primaryInk, b.primaryInk, c),
            ColorUtil.lerp(a.primaryBorder, b.primaryBorder, c),
            ColorUtil.lerp(a.primaryHighlight, b.primaryHighlight, c),
            ColorUtil.lerp(a.primaryShadow, b.primaryShadow, c),
            ColorUtil.lerp(a.focus, b.focus, c),
            ColorUtil.lerp(a.shadeTop, b.shadeTop, c),
            ColorUtil.lerp(a.shadeBottom, b.shadeBottom, c),
            ColorUtil.lerp(a.shadeLeft, b.shadeLeft, c),
            ColorUtil.lerp(a.shadeRight, b.shadeRight, c),
            a.cornerRadius + (b.cornerRadius - a.cornerRadius) * c,
            a.acrylicBlurRadius + (b.acrylicBlurRadius - a.acrylicBlurRadius) * c,
            SemanticPalette.lerp(a.semantics, b.semantics, c),
            EditorialCtaPalette.lerp(a.editorialCta, b.editorialCta, c),
            HudPalette.lerp(a.hud, b.hud, c),
            DebugPalette.lerp(a.debug, b.debug, c),
            ContainerPalette.lerp(a.containers, b.containers, c),
            InGamePalette.lerp(a.inGame, b.inGame, c)
        );
    }
}

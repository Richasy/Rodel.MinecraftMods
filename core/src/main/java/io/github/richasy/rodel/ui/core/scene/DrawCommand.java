package io.github.richasy.rodel.ui.core.scene;

/**
 * Backend-agnostic 2D scene commands emitted by layout nodes and consumed by
 * either the RenderPearl Vulkan renderer or headless test assertions.
 */
public sealed interface DrawCommand {

    enum TextAlign {
        LEFT, CENTER, RIGHT
    }

    record Surface(
        Rect bounds,
        float cornerRadius,
        int fillTop,
        int fillBottom,
        float borderWidth,
        int borderColor,
        BevelStyle bevelStyle,
        int bevelHighlight,
        int bevelShadow,
        int glintColor
    ) implements DrawCommand {}

    record Shadow(
        Rect bounds,
        float cornerRadius,
        float blurSigma,
        float spread,
        float offsetX,
        float offsetY,
        int color,
        boolean inset,
        boolean cutout
    ) implements DrawCommand {}

    record Acrylic(
        Rect bounds,
        float cornerRadius,
        int tintColor,
        float blurRadius
    ) implements DrawCommand {}

    record ShadeGradient(
        Rect bounds,
        int startColor,
        int endColor,
        boolean horizontal
    ) implements DrawCommand {}

    record Text(
        String text,
        float x,
        float y,
        float maxWidth,
        FontRole fontRole,
        float size,
        int color,
        TextAlign align,
        boolean ellipsis
    ) implements DrawCommand {}

    record Icon(
        IconId icon,
        float x,
        float y,
        float size,
        int color
    ) implements DrawCommand {}

    record FocusRing(
        Rect bounds,
        int color,
        float thickness,
        float offset
    ) implements DrawCommand {}

    /**
     * Real-time procedural 3D sculpted promotional poster title (e.g. extruded stone/moss MINECRAFT wordmark).
     */
    record PosterTitle3D(
        Rect bounds,
        float parallaxX,
        float parallaxY,
        float timeSeconds,
        float entranceProgress,
        boolean lightTheme,
        boolean highContrast
    ) implements DrawCommand {}

    /**
     * Real-time GPU progressive variable-radius side blur &amp; photographic atmospheric scrim.
     */
    record Atmosphere(
        Rect bounds,
        int baseTintArgb,
        int accentGlowRgb,
        float styleMode,
        float timeSeconds,
        float parallaxX,
        float parallaxY,
        float curtainProgress,
        boolean lightTheme
    ) implements DrawCommand {}

    record PushClip(Rect bounds) implements DrawCommand {}

    record PopClip() implements DrawCommand {}

    record PushTransform(float offsetX, float offsetY, float opacity) implements DrawCommand {}

    record PopTransform() implements DrawCommand {}

    record NextStratum() implements DrawCommand {}
}

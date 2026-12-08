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

    record Reveal(
        Rect bounds,
        float cornerRadius,
        float pointerX,
        float pointerY,
        float borderRadiusPx,
        float fillRadiusPx,
        float borderWidth,
        int borderColor,
        int fillColor,
        float pressBloom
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

    record LocalBlur(
        Rect bounds,
        float featherPx,
        float blurStrength,
        int tintColor,
        float maxTintOpacity,
        boolean lightTheme
    ) implements DrawCommand {}

    record AnchorMarker(
        String anchorId,
        Rect bounds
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
        int color,
        boolean filled
    ) implements DrawCommand {}

    record Texture(
        Rect bounds,
        TextureHandle handle,
        float u0,
        float v0,
        float u1,
        float v1,
        int tintColor
    ) implements DrawCommand {}

    record FocusRing(
        Rect bounds,
        int color,
        float thickness,
        float offset
    ) implements DrawCommand {}

    /**
     * Extensible custom backend effect command (e.g. 3D promotional logo or progressive backdrop veil)
     * keeping screen-specific GPU effects cleanly decoupled from the core display list.
     */
    record Custom(
        Rect bounds,
        String effectId,
        Object payload
    ) implements DrawCommand {}

    record PushClip(Rect bounds) implements DrawCommand {}

    record PopClip() implements DrawCommand {}

    record PushTransform(
        float offsetX,
        float offsetY,
        float opacity,
        float scale,
        float pivotX,
        float pivotY
    ) implements DrawCommand {
        public PushTransform(float offsetX, float offsetY, float opacity) {
            this(offsetX, offsetY, opacity, 1f, 0f, 0f);
        }
    }

    record PopTransform() implements DrawCommand {}

    record NextStratum() implements DrawCommand {}
}

package io.github.richasy.rodel.ui.core.scene;

/**
 * Target sink receiving backend-agnostic {@link DrawCommand}s.
 */
public interface SceneCanvas {
    void emit(DrawCommand command);

    default void surface(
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
    ) {
        emit(new DrawCommand.Surface(
            bounds, cornerRadius, fillTop, fillBottom, borderWidth, borderColor,
            bevelStyle, bevelHighlight, bevelShadow, glintColor
        ));
    }

    default void reveal(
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
    ) {
        emit(new DrawCommand.Reveal(
            bounds, cornerRadius, pointerX, pointerY,
            borderRadiusPx, fillRadiusPx, borderWidth, borderColor, fillColor, pressBloom
        ));
    }

    default void shadow(
        Rect bounds,
        float cornerRadius,
        float blurSigma,
        float spread,
        float offsetX,
        float offsetY,
        int color,
        boolean inset,
        boolean cutout
    ) {
        emit(new DrawCommand.Shadow(bounds, cornerRadius, blurSigma, spread, offsetX, offsetY, color, inset, cutout));
    }

    default void acrylic(Rect bounds, float cornerRadius, int tintColor, float blurRadius) {
        emit(new DrawCommand.Acrylic(bounds, cornerRadius, tintColor, blurRadius));
    }

    default void localBlur(
        Rect bounds,
        float featherPx,
        float blurStrength,
        int tintColor,
        float maxTintOpacity,
        boolean lightTheme
    ) {
        emit(new DrawCommand.LocalBlur(bounds, featherPx, blurStrength, tintColor, maxTintOpacity, lightTheme));
    }

    default void anchorMarker(String anchorId, Rect bounds) {
        emit(new DrawCommand.AnchorMarker(anchorId, bounds));
    }

    default void shadeGradient(Rect bounds, int startColor, int endColor, boolean horizontal) {
        emit(new DrawCommand.ShadeGradient(bounds, startColor, endColor, horizontal));
    }

    default void text(
        String text,
        float x,
        float y,
        float maxWidth,
        FontRole role,
        float size,
        int color,
        DrawCommand.TextAlign align,
        boolean ellipsis
    ) {
        emit(new DrawCommand.Text(text, x, y, maxWidth, role, size, color, align, ellipsis));
    }

    default void icon(IconId icon, float x, float y, float size, int color, boolean filled) {
        emit(new DrawCommand.Icon(icon, x, y, size, color, filled));
    }

    default void texture(Rect bounds, TextureHandle handle, int tintColor) {
        texture(bounds, handle, 0f, 0f, 1f, 1f, tintColor);
    }

    default void texture(
        Rect bounds,
        TextureHandle handle,
        float u0,
        float v0,
        float u1,
        float v1,
        int tintColor
    ) {
        emit(new DrawCommand.Texture(bounds, handle, u0, v0, u1, v1, tintColor));
    }

    default void focusRing(Rect bounds, int color, float thickness, float offset) {
        emit(new DrawCommand.FocusRing(bounds, color, thickness, offset));
    }

    default void customEffect(Rect bounds, String effectId, Object payload) {
        emit(new DrawCommand.Custom(bounds, effectId, payload));
    }

    default void pushClip(Rect bounds) {
        emit(new DrawCommand.PushClip(bounds));
    }

    default void popClip() {
        emit(new DrawCommand.PopClip());
    }

    default void pushTransform(float offsetX, float offsetY, float opacity) {
        emit(new DrawCommand.PushTransform(offsetX, offsetY, opacity, 1f, 0f, 0f));
    }

    default void pushTransform(float offsetX, float offsetY, float opacity, float scale, float pivotX, float pivotY) {
        emit(new DrawCommand.PushTransform(offsetX, offsetY, opacity, scale, pivotX, pivotY));
    }

    default void popTransform() {
        emit(new DrawCommand.PopTransform());
    }

    default void nextStratum() {
        emit(new DrawCommand.NextStratum());
    }
}

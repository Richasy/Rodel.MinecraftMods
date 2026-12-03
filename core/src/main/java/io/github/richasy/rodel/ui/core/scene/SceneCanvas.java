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

    default void icon(IconId icon, float x, float y, float size, int color) {
        emit(new DrawCommand.Icon(icon, x, y, size, color));
    }

    default void focusRing(Rect bounds, int color, float thickness, float offset) {
        emit(new DrawCommand.FocusRing(bounds, color, thickness, offset));
    }

    default void posterTitle3D(
        Rect bounds,
        float parallaxX,
        float parallaxY,
        float timeSeconds,
        float entranceProgress,
        boolean lightTheme,
        boolean highContrast
    ) {
        emit(new DrawCommand.PosterTitle3D(bounds, parallaxX, parallaxY, timeSeconds, entranceProgress, lightTheme, highContrast));
    }

    default void atmosphere(
        Rect bounds,
        int baseTintArgb,
        int accentGlowRgb,
        float styleMode,
        float timeSeconds,
        float parallaxX,
        float parallaxY,
        float curtainProgress,
        boolean lightTheme
    ) {
        emit(new DrawCommand.Atmosphere(
            bounds, baseTintArgb, accentGlowRgb, styleMode, timeSeconds, parallaxX, parallaxY, curtainProgress, lightTheme
        ));
    }

    default void pushClip(Rect bounds) {
        emit(new DrawCommand.PushClip(bounds));
    }

    default void popClip() {
        emit(new DrawCommand.PopClip());
    }

    default void pushTransform(float offsetX, float offsetY, float opacity) {
        emit(new DrawCommand.PushTransform(offsetX, offsetY, opacity));
    }

    default void popTransform() {
        emit(new DrawCommand.PopTransform());
    }

    default void nextStratum() {
        emit(new DrawCommand.NextStratum());
    }
}

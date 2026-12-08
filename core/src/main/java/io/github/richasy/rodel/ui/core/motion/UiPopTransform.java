package io.github.richasy.rodel.ui.core.motion;

import io.github.richasy.rodel.ui.core.scene.Rect;

/**
 * Pure orthogonal 2D affine pop-in transform (translation, uniform scale around a pivot, and
 * opacity) shared between rendering and pointer hit-testing so animated panels, slot wells, and
 * tooltips remain 100% aligned during opening transitions and snap to exact integer pixels once
 * settled.
 */
public record UiPopTransform(
    float offsetX,
    float offsetY,
    float scale,
    float pivotX,
    float pivotY,
    float opacity
) {
    public static final UiPopTransform IDENTITY = new UiPopTransform(0f, 0f, 1f, 0f, 0f, 1f);

    public UiPopTransform {
        scale = Math.max(0.05f, scale);
        opacity = Math.max(0f, Math.min(1f, opacity));
    }

    public boolean hasScale() {
        return Math.abs(scale - 1f) >= 0.0005f;
    }

    public boolean isIdentity() {
        return Math.abs(offsetX) < 0.01f
            && Math.abs(offsetY) < 0.01f
            && !hasScale()
            && opacity >= 0.999f;
    }

    public float toScreenX(float layoutX) {
        if (!hasScale()) {
            return layoutX + offsetX;
        }
        return offsetX + pivotX + (layoutX - pivotX) * scale;
    }

    public float toScreenY(float layoutY) {
        if (!hasScale()) {
            return layoutY + offsetY;
        }
        return offsetY + pivotY + (layoutY - pivotY) * scale;
    }

    public float toLayoutX(float screenX) {
        if (!hasScale()) {
            return screenX - offsetX;
        }
        return pivotX + (screenX - offsetX - pivotX) / scale;
    }

    public float toLayoutY(float screenY) {
        if (!hasScale()) {
            return screenY - offsetY;
        }
        return pivotY + (screenY - offsetY - pivotY) / scale;
    }

    public Rect toScreenRect(Rect layoutRect) {
        if (layoutRect.isEmpty() || isIdentity()) {
            return layoutRect;
        }
        float x0 = toScreenX(layoutRect.x());
        float y0 = toScreenY(layoutRect.y());
        float x1 = toScreenX(layoutRect.right());
        float y1 = toScreenY(layoutRect.bottom());
        return new Rect(x0, y0, Math.max(0f, x1 - x0), Math.max(0f, y1 - y0));
    }

    /**
     * Converts this transform from logical pixels into another uniform coordinate space
     * (for example multiplying by {@code DESIGN_SCALE = 0.5f} for Minecraft GUI pixels).
     */
    public UiPopTransform scaledCoordinates(float factor) {
        if (isIdentity()) {
            return IDENTITY;
        }
        return new UiPopTransform(
            offsetX * factor,
            offsetY * factor,
            scale,
            pivotX * factor,
            pivotY * factor,
            opacity
        );
    }

    /**
     * Evaluates a crisp 2D pop-in transform from normalized progress {@code [0..1]}, snapping
     * immediately to {@link #IDENTITY} in reduced-motion mode or once settled.
     */
    public static UiPopTransform evaluate(
        float progress,
        float startOffsetX,
        float startOffsetY,
        float startScale,
        float pivotX,
        float pivotY,
        boolean reducedMotion
    ) {
        if (reducedMotion || progress >= 0.999f) {
            return IDENTITY;
        }
        float p = Math.max(0f, Math.min(1f, progress));
        float inv = 1f - p;
        float motionEase = 1f - inv * inv * inv * inv;
        float opacityEase = Math.min(1f, 1f - inv * inv * inv);
        float dx = startOffsetX * (1f - motionEase);
        float dy = startOffsetY * (1f - motionEase);
        float sc = startScale + (1f - startScale) * motionEase;
        return new UiPopTransform(dx, dy, sc, pivotX, pivotY, opacityEase);
    }
}

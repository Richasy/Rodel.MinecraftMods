package io.github.richasy.rodel.ui.core.motion;

import io.github.richasy.rodel.ui.core.scene.Rect;

/**
 * Compositor-level visual transform applied strictly during painting so animations
 * (entrances, fades, micro-lifts, crisp 2D pop-in scales) never dirty or recompute Taffy layout.
 */
public final class VisualStyle {
    private float offsetX;
    private float offsetY;
    private float opacity = 1f;
    private float scale = 1f;
    private float pivotX = Float.NaN;
    private float pivotY = Float.NaN;

    public float offsetX() {
        return offsetX;
    }

    public VisualStyle offsetX(float offsetX) {
        this.offsetX = offsetX;
        return this;
    }

    public float offsetY() {
        return offsetY;
    }

    public VisualStyle offsetY(float offsetY) {
        this.offsetY = offsetY;
        return this;
    }

    public float opacity() {
        return opacity;
    }

    public VisualStyle opacity(float opacity) {
        this.opacity = Math.max(0f, Math.min(1f, opacity));
        return this;
    }

    public float scale() {
        return scale;
    }

    public VisualStyle scale(float scale) {
        this.scale = Math.max(0.01f, scale);
        return this;
    }

    public float pivotX() {
        return pivotX;
    }

    public float pivotY() {
        return pivotY;
    }

    public VisualStyle pivot(float pivotX, float pivotY) {
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        return this;
    }

    public VisualStyle clearPivot() {
        this.pivotX = Float.NaN;
        this.pivotY = Float.NaN;
        return this;
    }

    public float resolvePivotX(Rect bounds) {
        return Float.isFinite(pivotX) ? pivotX : (bounds.x() + bounds.width() * 0.5f);
    }

    public float resolvePivotY(Rect bounds) {
        return Float.isFinite(pivotY) ? pivotY : (bounds.y() + bounds.height() * 0.5f);
    }

    public boolean hasScale() {
        return Math.abs(scale - 1f) >= 0.0005f;
    }

    public boolean isIdentity() {
        return Math.abs(offsetX) < 0.01f
            && Math.abs(offsetY) < 0.01f
            && opacity >= 0.999f
            && !hasScale();
    }
}

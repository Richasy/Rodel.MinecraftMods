package io.github.richasy.rodel.ui.core.motion;

/**
 * Compositor-level visual transform applied strictly during painting so animations
 * (entrances, fades, micro-lifts) never dirty or recompute Taffy layout.
 */
public final class VisualStyle {
    private float offsetX;
    private float offsetY;
    private float opacity = 1f;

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

    public boolean isIdentity() {
        return Math.abs(offsetX) < 0.01f && Math.abs(offsetY) < 0.01f && opacity >= 0.999f;
    }
}

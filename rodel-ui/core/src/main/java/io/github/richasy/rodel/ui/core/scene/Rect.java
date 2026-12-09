package io.github.richasy.rodel.ui.core.scene;

/**
 * Immutable 2D rectangle in logical UI units.
 */
public record Rect(float x, float y, float width, float height) {
    public static final Rect ZERO = new Rect(0f, 0f, 0f, 0f);

    public float right() {
        return x + width;
    }

    public float bottom() {
        return y + height;
    }

    public boolean isEmpty() {
        return width <= 0f || height <= 0f;
    }

    public boolean contains(float px, float py) {
        return !isEmpty() && px >= x && px < right() && py >= y && py < bottom();
    }

    public Rect intersect(Rect other) {
        float x0 = Math.max(x, other.x);
        float y0 = Math.max(y, other.y);
        float x1 = Math.min(right(), other.right());
        float y1 = Math.min(bottom(), other.bottom());
        if (x1 <= x0 || y1 <= y0) {
            return ZERO;
        }
        return new Rect(x0, y0, x1 - x0, y1 - y0);
    }

    public Rect outset(float amount) {
        return new Rect(x - amount, y - amount, width + amount * 2f, height + amount * 2f);
    }
}

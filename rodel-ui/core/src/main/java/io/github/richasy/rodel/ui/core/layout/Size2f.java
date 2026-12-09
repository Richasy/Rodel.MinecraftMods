package io.github.richasy.rodel.ui.core.layout;

/**
 * Immutable 2D logical size; {@link Float#NaN} denotes an unconstrained/unknown axis during intrinsic measurement.
 */
public record Size2f(float width, float height) {
    public static final Size2f ZERO = new Size2f(0f, 0f);

    public boolean hasWidth() {
        return !Float.isNaN(width);
    }

    public boolean hasHeight() {
        return !Float.isNaN(height);
    }
}

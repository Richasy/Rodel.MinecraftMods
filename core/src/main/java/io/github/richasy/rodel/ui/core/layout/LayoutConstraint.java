package io.github.richasy.rodel.ui.core.layout;

/**
 * Available layout space passed into intrinsic widget measurement without exposing third-party layout types.
 */
public record LayoutConstraint(
    float availableWidth,
    boolean definiteWidth,
    float availableHeight,
    boolean definiteHeight
) {
    public static final LayoutConstraint UNBOUNDED = new LayoutConstraint(Float.POSITIVE_INFINITY, false, Float.POSITIVE_INFINITY, false);
}

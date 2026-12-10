package io.github.richasy.rodel.ui.mc.api.camera;

import java.util.Objects;

/**
 * Immutable camera override output returned by a {@link ViewportCameraExtension} for a single frame.
 */
public record ViewportCameraFrame(
    CameraPose pose,
    CameraProjection projection,
    boolean detached,
    boolean suppressHands,
    boolean suppressOutline,
    boolean suppressViewEffects,
    boolean smartCull,
    boolean suppressHud
) {
    public ViewportCameraFrame {
        Objects.requireNonNull(pose, "pose");
        Objects.requireNonNull(projection, "projection");
    }

    public ViewportCameraFrame(
        CameraPose pose,
        CameraProjection projection,
        boolean detached,
        boolean suppressHands,
        boolean suppressOutline,
        boolean suppressViewEffects,
        boolean smartCull
    ) {
        this(pose, projection, detached, suppressHands, suppressOutline, suppressViewEffects, smartCull, false);
    }
}

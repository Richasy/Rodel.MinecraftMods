package io.github.richasy.rodel.ui.mc.api.camera;

/**
 * Per-frame read-only snapshot supplied to a {@link ViewportCameraExtension}.
 */
public record CameraFrameInput(
    double baseX,
    double baseY,
    double baseZ,
    float baseYawDeg,
    float basePitchDeg,
    boolean baseDetached,
    float baseFovDeg,
    int viewportWidth,
    int viewportHeight,
    float depthFar,
    float partialTick,
    float deltaSeconds,
    boolean reducedMotion
) {}

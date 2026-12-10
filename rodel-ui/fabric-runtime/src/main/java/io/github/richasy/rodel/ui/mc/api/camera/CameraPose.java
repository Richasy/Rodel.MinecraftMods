package io.github.richasy.rodel.ui.mc.api.camera;

/**
 * Immutable world-space camera pose (position and Euler orientation in degrees).
 */
public record CameraPose(
    double x,
    double y,
    double z,
    float yawDeg,
    float pitchDeg
) {}

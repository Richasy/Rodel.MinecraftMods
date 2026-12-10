package io.github.richasy.rodel.ui.mc.api.camera;

import java.util.Optional;

/**
 * Client extension point allowing external mods to drive detached perspective or centered
 * orthographic world viewports cleanly through {@code :fabric-runtime}.
 */
@FunctionalInterface
public interface ViewportCameraExtension {
    Optional<ViewportCameraFrame> resolve(CameraFrameInput input);
}

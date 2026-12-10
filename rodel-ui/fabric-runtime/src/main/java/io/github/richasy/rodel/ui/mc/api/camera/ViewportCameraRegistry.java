package io.github.richasy.rodel.ui.mc.api.camera;

import io.github.richasy.rodel.ui.mc.immersive.CameraOverrideCoordinator;

import java.util.Optional;

/**
 * Public registry coordinating exclusive external viewport camera leases without exposing engine
 * internals or conflicting with {@code ImmersiveCameraController}.
 */
public final class ViewportCameraRegistry {
    private ViewportCameraRegistry() {}

    /**
     * Acquires the exclusive camera lease for {@code ownerId}, superseding any previously active
     * external lease.
     */
    public static CameraLease acquire(String ownerId, ViewportCameraExtension extension) {
        return CameraOverrideCoordinator.get().acquire(ownerId, extension);
    }

    public static boolean hasActiveLease() {
        return CameraOverrideCoordinator.get().hasActiveLease();
    }

    public static Optional<String> activeOwnerId() {
        return CameraOverrideCoordinator.get().activeOwnerId();
    }
}

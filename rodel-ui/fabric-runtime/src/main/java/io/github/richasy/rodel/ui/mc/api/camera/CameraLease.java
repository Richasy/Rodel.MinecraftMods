package io.github.richasy.rodel.ui.mc.api.camera;

/**
 * Exclusive, idempotent lease over {@link ViewportCameraRegistry}.
 */
public interface CameraLease extends AutoCloseable {
    String ownerId();

    boolean isActive();

    @Override
    void close();
}

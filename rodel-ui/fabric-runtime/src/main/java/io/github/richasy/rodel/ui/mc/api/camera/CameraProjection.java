package io.github.richasy.rodel.ui.mc.api.camera;

/**
 * Sealed projection descriptor consumed by {@link ViewportCameraFrame}.
 */
public sealed interface CameraProjection permits CameraProjection.Perspective, CameraProjection.CenteredOrthographic {
    /**
     * Perspective projection with vertical field of view in degrees.
     */
    record Perspective(float fovDeg) implements CameraProjection {
        public Perspective {
            fovDeg = Math.max(15f, Math.min(120f, fovDeg));
        }

        public static Perspective ofFov(float fovDeg) {
            return new Perspective(fovDeg);
        }
    }

    /**
     * Centered symmetric orthographic projection measured in world blocks from screen center.
     */
    record CenteredOrthographic(float halfWidth, float halfHeight, float zNear, float zFar) implements CameraProjection {
        public CenteredOrthographic {
            halfWidth = Math.max(1.5f, halfWidth);
            halfHeight = Math.max(1.5f, halfHeight);
            zNear = Math.max(0.05f, zNear);
            zFar = Math.max(zNear + 32f, zFar);
        }
    }
}

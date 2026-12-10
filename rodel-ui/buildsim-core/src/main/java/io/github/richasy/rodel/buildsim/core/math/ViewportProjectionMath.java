package io.github.richasy.rodel.buildsim.core.math;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Pure-Java 3D modeling viewport camera, perspective/centered-orthographic projection, and exact
 * cursor ray unprojection / 3D Gizmo picking mathematics matching Minecraft 26.3's camera axes
 * (yaw 0 = +Z, yaw 90 = -X, pitch &gt; 0 = looking down) and Vulkan/OpenGL depth conventions.
 */
public final class ViewportProjectionMath {
    private ViewportProjectionMath() {}

    public record Vec3d(double x, double y, double z) {
        public Vec3d add(Vec3d v) {
            return new Vec3d(x + v.x, y + v.y, z + v.z);
        }

        public Vec3d subtract(Vec3d v) {
            return new Vec3d(x - v.x, y - v.y, z - v.z);
        }

        public Vec3d scale(double s) {
            return new Vec3d(x * s, y * s, z * s);
        }

        public double dot(Vec3d v) {
            return x * v.x + y * v.y + z * v.z;
        }

        public Vec3d cross(Vec3d v) {
            return new Vec3d(y * v.z - z * v.y, z * v.x - x * v.z, x * v.y - y * v.x);
        }

        public double length() {
            return Math.sqrt(dot(this));
        }

        public Vec3d normalized() {
            double len = length();
            return len < 1e-12 ? new Vec3d(0.0, 0.0, 0.0) : scale(1.0 / len);
        }
    }

    public record Ray3d(Vec3d origin, Vec3d direction) {}

    public record ScreenPoint(double x, double y) {}

    public record CameraBasis(Vec3d eye, Vec3d forward, Vec3d right, Vec3d up) {}

    public static Vec3d forwardFromYawPitch(double yawDeg, double pitchDeg) {
        double yaw = Math.toRadians(yawDeg);
        double pitch = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitch);
        return new Vec3d(-Math.sin(yaw) * cosPitch, -Math.sin(pitch), Math.cos(yaw) * cosPitch).normalized();
    }

    public static Vec3d rightFromYaw(double yawDeg) {
        double yaw = Math.toRadians(yawDeg);
        return new Vec3d(-Math.cos(yaw), 0.0, -Math.sin(yaw)).normalized();
    }

    public static CameraBasis basis(Vec3d eye, double yawDeg, double pitchDeg) {
        Vec3d forward = forwardFromYawPitch(yawDeg, pitchDeg);
        Vec3d right = rightFromYaw(yawDeg);
        Vec3d up = right.cross(forward).normalized();
        return new CameraBasis(eye, forward, right, up);
    }

    public static Vec3d orbitEye(Vec3d focus, double yawDeg, double pitchDeg, double distance) {
        Vec3d forward = forwardFromYawPitch(yawDeg, pitchDeg);
        return focus.subtract(forward.scale(Math.max(1.0, distance)));
    }

    /**
     * Computes centered orthographic half-extents (in world blocks) from vertical half-extent and
     * viewport aspect ratio.
     */
    public static double orthographicHalfWidth(double halfHeight, int viewportWidth, int viewportHeight) {
        double aspect = Math.max(1.0, viewportWidth) / Math.max(1.0, viewportHeight);
        return Math.max(1.5, halfHeight * aspect);
    }

    /**
     * Maps a camera-space depth ({@code d > 0} in front of eye) into NDC Z under either standard
     * or reversed-Z depth conventions for Vulkan ({@code zZeroToOne = true}) and OpenGL
     * ({@code zZeroToOne = false}) orthographic projections.
     */
    public static double orthographicNdcZ(
        double viewDepth,
        double zNear,
        double zFar,
        boolean reversedZ,
        boolean zZeroToOne
    ) {
        double t = (viewDepth - zNear) / Math.max(1e-6, zFar - zNear);
        double mapped = reversedZ ? (1.0 - t) : t;
        return zZeroToOne ? mapped : (mapped * 2.0 - 1.0);
    }

    /**
     * Builds an exact world-space picking ray for a perspective camera.
     */
    public static Ray3d unprojectPerspectiveRay(
        Vec3d eye,
        double yawDeg,
        double pitchDeg,
        double fovDeg,
        int viewportWidth,
        int viewportHeight,
        double screenX,
        double screenY
    ) {
        CameraBasis basis = basis(eye, yawDeg, pitchDeg);
        double safeW = Math.max(1.0, viewportWidth);
        double safeH = Math.max(1.0, viewportHeight);
        double tanHalfFov = Math.tan(Math.toRadians(Math.max(15.0, Math.min(120.0, fovDeg))) * 0.5);
        double aspect = safeW / safeH;
        double ndcX = (screenX / safeW) * 2.0 - 1.0;
        double ndcY = 1.0 - (screenY / safeH) * 2.0;
        Vec3d dir = basis.forward()
            .add(basis.right().scale(ndcX * tanHalfFov * aspect))
            .add(basis.up().scale(ndcY * tanHalfFov))
            .normalized();
        return new Ray3d(eye, dir);
    }

    /**
     * Builds an exact world-space parallel picking ray for a centered orthographic camera.
     */
    public static Ray3d unprojectOrthographicRay(
        Vec3d eye,
        double yawDeg,
        double pitchDeg,
        double halfWidth,
        double halfHeight,
        int viewportWidth,
        int viewportHeight,
        double screenX,
        double screenY
    ) {
        CameraBasis basis = basis(eye, yawDeg, pitchDeg);
        double safeW = Math.max(1.0, viewportWidth);
        double safeH = Math.max(1.0, viewportHeight);
        double ndcX = (screenX / safeW) * 2.0 - 1.0;
        double ndcY = 1.0 - (screenY / safeH) * 2.0;
        Vec3d rayOrigin = eye
            .add(basis.right().scale(ndcX * halfWidth))
            .add(basis.up().scale(ndcY * halfHeight));
        return new Ray3d(rayOrigin, basis.forward());
    }

    /**
     * Projects a world point to screen coordinates under a centered orthographic camera.
     */
    public static Optional<ScreenPoint> projectOrthographic(
        Vec3d world,
        Vec3d eye,
        double yawDeg,
        double pitchDeg,
        double halfWidth,
        double halfHeight,
        int viewportWidth,
        int viewportHeight
    ) {
        CameraBasis basis = basis(eye, yawDeg, pitchDeg);
        Vec3d delta = world.subtract(eye);
        double depth = delta.dot(basis.forward());
        if (depth <= 0.05) {
            return Optional.empty();
        }
        double ndcX = delta.dot(basis.right()) / Math.max(1e-6, halfWidth);
        double ndcY = delta.dot(basis.up()) / Math.max(1e-6, halfHeight);
        double sx = (ndcX + 1.0) * 0.5 * Math.max(1.0, viewportWidth);
        double sy = (1.0 - ndcY) * 0.5 * Math.max(1.0, viewportHeight);
        return Optional.of(new ScreenPoint(sx, sy));
    }

    /**
     * Intersects a ray with the horizontal plane {@code y = planeY}.
     */
    public static Optional<Vec3d> intersectPlaneY(Ray3d ray, double planeY) {
        double dy = ray.direction().y();
        if (Math.abs(dy) < 1e-6) {
            return Optional.empty();
        }
        double t = (planeY - ray.origin().y()) / dy;
        if (t <= 0.05) {
            return Optional.empty();
        }
        return Optional.of(ray.origin().add(ray.direction().scale(t)));
    }

    /**
     * Computes the closest parameter along a 3D Gizmo axis line to a cursor ray, rejecting nearly
     * parallel views or behind-camera intersections.
     */
    public static OptionalDouble closestParameterAlongAxis(Ray3d ray, Vec3d pivot, Vec3d unitAxis) {
        Vec3d delta = pivot.subtract(ray.origin());
        double b = unitAxis.dot(ray.direction());
        double d = unitAxis.dot(delta);
        double e = ray.direction().dot(delta);
        double denom = 1.0 - b * b;
        if (denom < 1e-4) {
            return OptionalDouble.empty();
        }
        double rayT = (e - b * d) / denom;
        if (rayT < 0.0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of((b * e - d) / denom);
    }
}

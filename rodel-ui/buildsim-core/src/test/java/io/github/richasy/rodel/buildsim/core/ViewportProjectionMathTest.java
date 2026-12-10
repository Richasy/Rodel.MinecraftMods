package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.Ray3d;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.ScreenPoint;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ViewportProjectionMathTest {
    @Test
    void orthographicProjectAndUnprojectRoundTripAcrossNegativeCoords() {
        Vec3d focus = new Vec3d(-42.5, 64.0, -18.5);
        double yaw = 135.0;
        double pitch = 35.0;
        Vec3d eye = ViewportProjectionMath.orbitEye(focus, yaw, pitch, 36.0);
        int vw = 1280;
        int vh = 720;
        double halfH = 14.0;
        double halfW = ViewportProjectionMath.orthographicHalfWidth(halfH, vw, vh);

        Vec3d target = new Vec3d(-39.0, 64.0, -15.0);
        Optional<ScreenPoint> projected = ViewportProjectionMath.projectOrthographic(
            target, eye, yaw, pitch, halfW, halfH, vw, vh
        );
        assertTrue(projected.isPresent());

        Ray3d ray = ViewportProjectionMath.unprojectOrthographicRay(
            eye, yaw, pitch, halfW, halfH, vw, vh, projected.get().x(), projected.get().y()
        );
        // Parallel rays share the camera forward vector regardless of pixel offset.
        Ray3d centerRay = ViewportProjectionMath.unprojectOrthographicRay(
            eye, yaw, pitch, halfW, halfH, vw, vh, vw * 0.5, vh * 0.5
        );
        assertEquals(centerRay.direction().x(), ray.direction().x(), 1e-9);
        assertEquals(centerRay.direction().y(), ray.direction().y(), 1e-9);
        assertEquals(centerRay.direction().z(), ray.direction().z(), 1e-9);

        Optional<Vec3d> hit = ViewportProjectionMath.intersectPlaneY(ray, 64.0);
        assertTrue(hit.isPresent());
        assertEquals(target.x(), hit.get().x(), 1e-5);
        assertEquals(target.y(), hit.get().y(), 1e-5);
        assertEquals(target.z(), hit.get().z(), 1e-5);
    }

    @Test
    void orthographicDepthConventionsMatchVulkanAndOpenGl() {
        // Vulkan reversed-Z: near -> 1.0, far -> 0.0
        assertEquals(1.0, ViewportProjectionMath.orthographicNdcZ(0.05, 0.05, 512.0, true, true), 1e-9);
        assertEquals(0.0, ViewportProjectionMath.orthographicNdcZ(512.0, 0.05, 512.0, true, true), 1e-9);
        // Vulkan standard culling Z: near -> 0.0, far -> 1.0
        assertEquals(0.0, ViewportProjectionMath.orthographicNdcZ(0.05, 0.05, 512.0, false, true), 1e-9);
        assertEquals(1.0, ViewportProjectionMath.orthographicNdcZ(512.0, 0.05, 512.0, false, true), 1e-9);
        // OpenGL reversed-Z: near -> +1.0, far -> -1.0
        assertEquals(1.0, ViewportProjectionMath.orthographicNdcZ(0.05, 0.05, 512.0, true, false), 1e-9);
        assertEquals(-1.0, ViewportProjectionMath.orthographicNdcZ(512.0, 0.05, 512.0, true, false), 1e-9);
    }

    @Test
    void perspectiveRayAndAxisGizmoPickingAreAccurate() {
        Vec3d focus = new Vec3d(0.0, 64.0, 0.0);
        Vec3d eye = ViewportProjectionMath.orbitEye(focus, 45.0, 30.0, 20.0);
        Ray3d centerRay = ViewportProjectionMath.unprojectPerspectiveRay(eye, 45.0, 30.0, 65.0, 1280, 720, 640, 360);
        Optional<Vec3d> planeHit = ViewportProjectionMath.intersectPlaneY(centerRay, 64.0);
        assertTrue(planeHit.isPresent());
        assertEquals(0.0, planeHit.get().x(), 1e-5);
        assertEquals(0.0, planeHit.get().z(), 1e-5);

        OptionalDouble alongX = ViewportProjectionMath.closestParameterAlongAxis(
            centerRay, focus, new Vec3d(1.0, 0.0, 0.0)
        );
        assertTrue(alongX.isPresent());
        assertEquals(0.0, alongX.getAsDouble(), 1e-5);
    }
}

package io.github.richasy.rodel.buildsim.client;

import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.CameraBasis;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.Ray3d;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.Vec3d;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.ui.BuildSimState;
import io.github.richasy.rodel.ui.mc.api.camera.CameraFrameInput;
import io.github.richasy.rodel.ui.mc.api.camera.CameraLease;
import io.github.richasy.rodel.ui.mc.api.camera.CameraPose;
import io.github.richasy.rodel.ui.mc.api.camera.CameraProjection;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraExtension;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraFrame;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraRegistry;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Client modeling viewport camera controller driving detached perspective and centered orthographic
 * free-fly choreography and orbit/pan/zoom camera views through {@code :fabric-runtime}'s generic
 * {@link ViewportCameraRegistry}.
 */
public final class ModelingCameraController implements ViewportCameraExtension {
    private static final ModelingCameraController INSTANCE = new ModelingCameraController();
    private static final float PERSPECTIVE_FOV_DEG = 58f;
    private static final double MIN_DISTANCE = 2.0;
    private static final double MAX_DISTANCE = 220.0;
    private static final float MIN_ORTHO_HALF_HEIGHT = 2.0f;
    private static final float MAX_ORTHO_HALF_HEIGHT = 96.0f;

    private @Nullable CameraLease lease;
    private boolean active;
    private BuildSimState.ProjectionMode projectionMode = BuildSimState.ProjectionMode.PERSPECTIVE;
    private BuildSimState.CameraMode cameraMode = BuildSimState.CameraMode.FREE;

    private double targetFocusX;
    private double targetFocusY;
    private double targetFocusZ;
    private double targetEyeX;
    private double targetEyeY;
    private double targetEyeZ;
    private float targetYawDeg = 135f;
    private float targetPitchDeg = 32f;
    private double targetDistance = 26.0;
    private float targetOrthoHalfHeight = 12f;

    private double focusX;
    private double focusY;
    private double focusZ;
    private double eyeX;
    private double eyeY;
    private double eyeZ;
    private float yawDeg = 135f;
    private float pitchDeg = 32f;
    private double distance = 26.0;
    private float orthoHalfHeight = 12f;

    private double flyForward;
    private double flyStrafe;
    private double flyVertical;
    private boolean flyBoost;
    private boolean flySlow;

    private int lastViewportWidth = 1280;
    private int lastViewportHeight = 720;

    private ModelingCameraController() {}

    public static ModelingCameraController get() {
        return INSTANCE;
    }

    public boolean isActive() {
        return active && lease != null && lease.isActive();
    }

    public BuildSimState.ProjectionMode projectionMode() {
        return projectionMode;
    }

    public BuildSimState.CameraMode cameraMode() {
        return cameraMode;
    }

    public void setCameraMode(BuildSimState.CameraMode mode) {
        if (mode == null || mode == this.cameraMode) {
            return;
        }
        if (mode == BuildSimState.CameraMode.ORBIT) {
            Vec3d fwd = ViewportProjectionMath.forwardFromYawPitch(yawDeg, pitchDeg);
            Vec3d tgtFwd = ViewportProjectionMath.forwardFromYawPitch(targetYawDeg, targetPitchDeg);
            double d = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, distance));
            double td = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, targetDistance));
            focusX = eyeX + fwd.x() * d;
            focusY = eyeY + fwd.y() * d;
            focusZ = eyeZ + fwd.z() * d;
            targetFocusX = targetEyeX + tgtFwd.x() * td;
            targetFocusY = targetEyeY + tgtFwd.y() * td;
            targetFocusZ = targetEyeZ + tgtFwd.z() * td;
        } else {
            Vec3d cur = computeOrbitEye(focusX, focusY, focusZ, yawDeg, pitchDeg, distance);
            Vec3d tgt = computeOrbitEye(targetFocusX, targetFocusY, targetFocusZ, targetYawDeg, targetPitchDeg, targetDistance);
            eyeX = cur.x();
            eyeY = cur.y();
            eyeZ = cur.z();
            targetEyeX = tgt.x();
            targetEyeY = tgt.y();
            targetEyeZ = tgt.z();
        }
        this.cameraMode = mode;
    }

    public void setFlyInput(double forward, double strafe, double vertical, boolean boost) {
        setFlyInput(forward, strafe, vertical, boost, false);
    }

    public void setFlyInput(double forward, double strafe, double vertical, boolean boost, boolean slow) {
        this.flyForward = Math.max(-1.0, Math.min(1.0, forward));
        this.flyStrafe = Math.max(-1.0, Math.min(1.0, strafe));
        this.flyVertical = Math.max(-1.0, Math.min(1.0, vertical));
        this.flyBoost = boost;
        this.flySlow = slow;
    }

    public void clearFlyInput() {
        this.flyForward = 0.0;
        this.flyStrafe = 0.0;
        this.flyVertical = 0.0;
        this.flyBoost = false;
        this.flySlow = false;
    }

    public void enter(SiteBox siteBox) {
        clearFlyInput();
        focusOn(siteBox, true);
        if (lease == null || !lease.isActive()) {
            lease = ViewportCameraRegistry.acquire("rodel_buildsim", this);
        }
        active = true;
    }

    public void exit() {
        active = false;
        clearFlyInput();
        if (lease != null) {
            lease.close();
            lease = null;
        }
    }

    public void focusOn(SiteBox box, boolean snap) {
        targetFocusX = box.centerX();
        targetFocusY = box.min().y() + Math.min(14.0, Math.max(4.0, box.sizeY() * 0.22));
        targetFocusZ = box.centerZ();
        double span = Math.max(Math.max(box.sizeX(), box.sizeZ()), box.sizeY() * 1.15);
        targetDistance = Math.max(14.0, Math.min(MAX_DISTANCE, span * 0.92));
        targetOrthoHalfHeight = (float) Math.max(MIN_ORTHO_HALF_HEIGHT, Math.min(MAX_ORTHO_HALF_HEIGHT, span * 0.36));
        syncTargetEyeFromFocus();
        if (snap) {
            snapNow();
        }
    }

    public void setProjectionMode(BuildSimState.ProjectionMode mode) {
        if (mode != null) {
            this.projectionMode = mode;
        }
    }

    public void applyPreset(BuildSimState.CameraPreset preset, boolean snap) {
        if (preset == null) {
            return;
        }
        switch (preset) {
            case ISO_THREE_QUARTER -> {
                targetYawDeg = 135f;
                targetPitchDeg = 32f;
            }
            case TOP_PLAN -> {
                targetYawDeg = 180f;
                targetPitchDeg = 89.2f;
            }
            case FRONT_ELEVATION -> {
                targetYawDeg = 180f;
                targetPitchDeg = 6f;
            }
        }
        syncTargetEyeFromFocus();
        if (snap) {
            snapNow();
        }
    }

    public void setPose(double fx, double fy, double fz, float yaw, float pitch, double dist, float orthoHalfH, boolean snap) {
        targetFocusX = fx;
        targetFocusY = fy;
        targetFocusZ = fz;
        targetYawDeg = normalizeYaw(yaw);
        targetPitchDeg = Math.max(-89f, Math.min(89.5f, pitch));
        targetDistance = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, dist));
        targetOrthoHalfHeight = Math.max(MIN_ORTHO_HALF_HEIGHT, Math.min(MAX_ORTHO_HALF_HEIGHT, orthoHalfH));
        syncTargetEyeFromFocus();
        if (snap) {
            snapNow();
        }
    }

    /**
     * Rotates viewing direction freely around the camera's own eye position (zero fixed orbit axis).
     */
    public void freeLook(double dx, double dy) {
        if (projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC) {
            orbit(dx, dy);
            return;
        }
        targetYawDeg = normalizeYaw((float) (targetYawDeg + dx * 0.34));
        targetPitchDeg = (float) Math.max(-88.5, Math.min(88.5, targetPitchDeg + dy * 0.30));
        syncTargetFocusFromEye();
    }

    /**
     * Direct zero-latency mouse look for Crosshair Precision Aim mode, matching vanilla Minecraft's
     * exact yaw/pitch feel when aiming into tight slab or roof recesses.
     */
    public void freeLookCrosshair(double dYawDeg, double dPitchDeg) {
        if (projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC) {
            targetYawDeg = normalizeYaw((float) (targetYawDeg + dYawDeg));
            targetPitchDeg = (float) Math.max(-85.0, Math.min(89.2, targetPitchDeg + dPitchDeg));
            yawDeg = targetYawDeg;
            pitchDeg = targetPitchDeg;
            syncTargetEyeFromFocus();
            eyeX = targetEyeX;
            eyeY = targetEyeY;
            eyeZ = targetEyeZ;
            return;
        }
        targetYawDeg = normalizeYaw((float) (targetYawDeg + dYawDeg));
        targetPitchDeg = (float) Math.max(-88.5, Math.min(88.5, targetPitchDeg + dPitchDeg));
        yawDeg = targetYawDeg;
        pitchDeg = targetPitchDeg;
        syncTargetFocusFromEye();
        focusX = targetFocusX;
        focusY = targetFocusY;
        focusZ = targetFocusZ;
    }

    /**
     * Aligns orbit pivot depth to a world reference point along the current view ray without
     * jumping the camera eye, enabling smooth temporary Alt+drag orbiting around hovered blocks.
     */
    public void alignOrbitDepthTo(double worldX, double worldY, double worldZ) {
        Vec3d eye = new Vec3d(targetEyeX, targetEyeY, targetEyeZ);
        Vec3d ref = new Vec3d(worldX, worldY, worldZ);
        double d = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, ref.subtract(eye).length()));
        targetDistance = d;
        distance = d;
        syncTargetFocusFromEye();
        Vec3d fwd = ViewportProjectionMath.forwardFromYawPitch(yawDeg, pitchDeg);
        focusX = eyeX + fwd.x() * d;
        focusY = eyeY + fwd.y() * d;
        focusZ = eyeZ + fwd.z() * d;
    }

    public void orbit(double dx, double dy) {
        targetYawDeg = normalizeYaw((float) (targetYawDeg + dx * 0.42));
        targetPitchDeg = (float) Math.max(-85.0, Math.min(89.2, targetPitchDeg + dy * 0.36));
        syncTargetEyeFromFocus();
    }

    public void pan(double dx, double dy) {
        double scale = projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC
            ? (orthoHalfHeight * 2.0) / Math.max(240.0, lastViewportHeight)
            : (Math.max(4.0, distance) * 0.0024);
        Vec3d eye = currentEye();
        CameraBasis basis = ViewportProjectionMath.basis(eye, yawDeg, pitchDeg);
        Vec3d shift = basis.right().scale(-dx * scale).add(basis.up().scale(dy * scale));
        targetFocusX += shift.x();
        targetFocusY += shift.y();
        targetFocusZ += shift.z();
        targetEyeX += shift.x();
        targetEyeY += shift.y();
        targetEyeZ += shift.z();
    }

    public void zoom(double scrollDeltaY) {
        zoom(scrollDeltaY, false);
    }

    public void zoom(double scrollDeltaY, boolean boost) {
        if (Math.abs(scrollDeltaY) < 1e-4) {
            return;
        }
        double factor = Math.pow(0.88, scrollDeltaY);
        if (projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC) {
            targetOrthoHalfHeight = (float) Math.max(
                MIN_ORTHO_HALF_HEIGHT,
                Math.min(MAX_ORTHO_HALF_HEIGHT, targetOrthoHalfHeight * factor)
            );
        } else if (cameraMode == BuildSimState.CameraMode.FREE) {
            Vec3d forward = ViewportProjectionMath.forwardFromYawPitch(targetYawDeg, targetPitchDeg);
            double step = scrollDeltaY * (boost ? 5.5 : 2.2);
            targetEyeX += forward.x() * step;
            targetEyeY += forward.y() * step;
            targetEyeZ += forward.z() * step;
            targetFocusX += forward.x() * step;
            targetFocusY += forward.y() * step;
            targetFocusZ += forward.z() * step;
        } else {
            targetDistance = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, targetDistance * factor));
            syncTargetEyeFromFocus();
        }
    }

    public void snapNow() {
        focusX = targetFocusX;
        focusY = targetFocusY;
        focusZ = targetFocusZ;
        eyeX = targetEyeX;
        eyeY = targetEyeY;
        eyeZ = targetEyeZ;
        yawDeg = targetYawDeg;
        pitchDeg = targetPitchDeg;
        distance = targetDistance;
        orthoHalfHeight = targetOrthoHalfHeight;
    }

    public Vec3d currentEye() {
        if (cameraMode == BuildSimState.CameraMode.FREE
            && projectionMode == BuildSimState.ProjectionMode.PERSPECTIVE) {
            return new Vec3d(eyeX, eyeY, eyeZ);
        }
        return computeOrbitEye(focusX, focusY, focusZ, yawDeg, pitchDeg, distance);
    }

    public float yawDeg() {
        return yawDeg;
    }

    public float pitchDeg() {
        return pitchDeg;
    }

    private Vec3d computeOrbitEye(double fx, double fy, double fz, float yaw, float pitch, double dist) {
        double effectiveDist = projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC
            ? Math.max(dist, 42.0)
            : dist;
        return ViewportProjectionMath.orbitEye(
            new Vec3d(fx, fy, fz),
            yaw,
            pitch,
            effectiveDist
        );
    }

    private void syncTargetEyeFromFocus() {
        Vec3d eye = ViewportProjectionMath.orbitEye(
            new Vec3d(targetFocusX, targetFocusY, targetFocusZ),
            targetYawDeg,
            targetPitchDeg,
            Math.max(MIN_DISTANCE, targetDistance)
        );
        targetEyeX = eye.x();
        targetEyeY = eye.y();
        targetEyeZ = eye.z();
    }

    private void syncTargetFocusFromEye() {
        Vec3d fwd = ViewportProjectionMath.forwardFromYawPitch(targetYawDeg, targetPitchDeg);
        double d = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, targetDistance));
        targetFocusX = targetEyeX + fwd.x() * d;
        targetFocusY = targetEyeY + fwd.y() * d;
        targetFocusZ = targetEyeZ + fwd.z() * d;
    }

    /**
     * Unprojects a cursor point in GUI/window pixels using the exact active projection parameters.
     */
    public Ray3d cursorRay(double screenX, double screenY, int screenW, int screenH) {
        Vec3d eye = currentEye();
        if (projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC) {
            double halfW = ViewportProjectionMath.orthographicHalfWidth(orthoHalfHeight, screenW, screenH);
            return ViewportProjectionMath.unprojectOrthographicRay(
                eye, yawDeg, pitchDeg, halfW, orthoHalfHeight, screenW, screenH, screenX, screenY
            );
        }
        return ViewportProjectionMath.unprojectPerspectiveRay(
            eye, yawDeg, pitchDeg, PERSPECTIVE_FOV_DEG, screenW, screenH, screenX, screenY
        );
    }

    @Override
    public Optional<ViewportCameraFrame> resolve(CameraFrameInput input) {
        if (!active) {
            return Optional.empty();
        }
        lastViewportWidth = Math.max(1, input.viewportWidth());
        lastViewportHeight = Math.max(1, input.viewportHeight());
        double dt = Math.min(0.1, Math.max(0.001, input.deltaSeconds()));
        applyFlyMotion(dt);

        if (input.reducedMotion()) {
            snapNow();
        } else {
            double alpha = 1.0 - Math.exp(-dt * 16.0);
            yawDeg = normalizeYaw(yawDeg + shortestAngleDelta(yawDeg, targetYawDeg) * (float) alpha);
            pitchDeg += (targetPitchDeg - pitchDeg) * (float) alpha;
            distance += (targetDistance - distance) * alpha;
            orthoHalfHeight += (targetOrthoHalfHeight - orthoHalfHeight) * (float) alpha;
            if (cameraMode == BuildSimState.CameraMode.FREE
                && projectionMode == BuildSimState.ProjectionMode.PERSPECTIVE) {
                eyeX += (targetEyeX - eyeX) * alpha;
                eyeY += (targetEyeY - eyeY) * alpha;
                eyeZ += (targetEyeZ - eyeZ) * alpha;
                Vec3d fwd = ViewportProjectionMath.forwardFromYawPitch(yawDeg, pitchDeg);
                focusX = eyeX + fwd.x() * distance;
                focusY = eyeY + fwd.y() * distance;
                focusZ = eyeZ + fwd.z() * distance;
            } else {
                focusX += (targetFocusX - focusX) * alpha;
                focusY += (targetFocusY - focusY) * alpha;
                focusZ += (targetFocusZ - focusZ) * alpha;
                Vec3d curEye = computeOrbitEye(focusX, focusY, focusZ, yawDeg, pitchDeg, distance);
                eyeX = curEye.x();
                eyeY = curEye.y();
                eyeZ = curEye.z();
            }
        }

        Vec3d eye = currentEye();
        CameraPose pose = new CameraPose(eye.x(), eye.y(), eye.z(), yawDeg, pitchDeg);
        CameraProjection projection;
        if (projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC) {
            float halfW = (float) ViewportProjectionMath.orthographicHalfWidth(
                orthoHalfHeight, lastViewportWidth, lastViewportHeight
            );
            projection = new CameraProjection.CenteredOrthographic(
                halfW,
                orthoHalfHeight,
                0.1f,
                Math.max(384f, input.depthFar())
            );
        } else {
            projection = CameraProjection.Perspective.ofFov(PERSPECTIVE_FOV_DEG);
        }

        return Optional.of(new ViewportCameraFrame(
            pose,
            projection,
            true,
            true,
            true,
            true,
            false,
            true
        ));
    }

    private static float normalizeYaw(float yaw) {
        float wrapped = yaw % 360f;
        if (wrapped > 180f) {
            wrapped -= 360f;
        } else if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }

    private static float shortestAngleDelta(float from, float to) {
        float diff = (to - from) % 360f;
        if (diff > 180f) {
            diff -= 360f;
        } else if (diff < -180f) {
            diff += 360f;
        }
        return diff;
    }

    private void applyFlyMotion(double dt) {
        if (Math.abs(flyForward) < 1e-4 && Math.abs(flyStrafe) < 1e-4 && Math.abs(flyVertical) < 1e-4) {
            return;
        }
        // Match Minecraft Creative flight: WASD always translates horizontally along camera yaw XZ;
        // Space ascends (+Y) and Shift descends (-Y) without pitch-induced altitude drift.
        double yawRad = Math.toRadians(targetYawDeg);
        Vec3d forwardVec = new Vec3d(-Math.sin(yawRad), 0.0, Math.cos(yawRad)).normalized();
        Vec3d rightVec = ViewportProjectionMath.rightFromYaw(targetYawDeg);
        Vec3d move = forwardVec.scale(flyForward)
            .add(rightVec.scale(flyStrafe))
            .add(new Vec3d(0.0, flyVertical, 0.0));
        double len = move.length();
        if (len < 1e-6) {
            return;
        }
        double baseSpeed = projectionMode == BuildSimState.ProjectionMode.ORTHOGRAPHIC
            ? Math.max(10.0, orthoHalfHeight * 1.45)
            : Math.max(10.8, Math.min(32.0, distance * 0.65));
        double speedMul = flyBoost ? 2.5 : (flySlow ? 0.35 : 1.0);
        double distStep = baseSpeed * speedMul * dt;
        Vec3d delta = move.scale(distStep / len);
        targetEyeX += delta.x();
        targetEyeY += delta.y();
        targetEyeZ += delta.z();
        targetFocusX += delta.x();
        targetFocusY += delta.y();
        targetFocusZ += delta.z();
    }
}

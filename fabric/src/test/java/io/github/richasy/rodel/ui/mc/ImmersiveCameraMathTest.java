package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraPhase;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraStyle;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveFallbackStrategy;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersivePoseSpec;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveTransitionSpeed;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveUiFraming;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraMath;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraMath.ComputedCameraPose;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraMath.Eligibility;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraMath.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java deterministic unit tests verifying {@link ImmersiveCameraMath} state transitions,
 * spherical orbit geometry, multi-candidate wall fallback, hysteresis, hurt-interrupt abort,
 * hard reset, reduced-motion snap, and interaction micro-pulses.
 */
final class ImmersiveCameraMathTest {
    private static final ImmersiveCameraMath.ClearanceProbe WIDE_OPEN = (az, pitch, desired) -> desired;
    private static final ImmersiveCameraMath.ClearanceProbe ALL_BLOCKED = (az, pitch, desired) -> 0.40f;

    private static void stepFrames(
        ImmersiveCameraMath math,
        int frames,
        float dt,
        ImmersiveSceneProfile profile,
        boolean open,
        float playerYaw,
        Eligibility eligibility,
        ImmersiveCameraStyle style,
        ImmersiveTransitionSpeed speed,
        ImmersiveFallbackStrategy fallback,
        boolean poseEnabled,
        boolean reducedMotion,
        ImmersiveCameraMath.ClearanceProbe probe
    ) {
        for (int i = 0; i < frames; i++) {
            math.step(
                dt,
                profile,
                open,
                playerYaw,
                1.0f,
                eligibility,
                style,
                speed,
                fallback,
                poseEnabled,
                reducedMotion,
                probe
            );
        }
    }

    @Test
    void fullLifecycleTransitionsCleanlyFromIdleThroughActiveAndBackToZeroResidualIdle() {
        ImmersiveCameraMath math = new ImmersiveCameraMath();
        assertEquals(ImmersiveCameraPhase.IDLE, math.phase());
        assertFalse(math.isCameraOverrideActive());

        // Mid-transition ENTERING.
        stepFrames(
            math,
            14,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.ENTERING, math.phase());
        assertTrue(math.cameraProgress() > 0.2f && math.cameraProgress() < 0.8f);
        assertTrue(math.isThirdPersonActive());
        assertTrue(math.shouldSuppressFirstPersonHands());
        assertTrue(math.shouldSuppressBlockOutline());

        // Settle into ACTIVE.
        stepFrames(
            math,
            45,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.ACTIVE, math.phase());
        assertEquals(1.0f, math.cameraProgress(), 1e-3f);
        assertEquals(1.0f, math.poseBlend(), 1e-3f);

        // Player facing South (yaw=0 -> +Z): INVENTORY front three-quarter (+148 deg) puts camera in front (+Z).
        Vec3d eye = new Vec3d(0.0, 1.62, 0.0);
        Vec3d anchor = new Vec3d(0.0, 1.07, 0.0);
        ComputedCameraPose activePose = math.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, false);
        assertTrue(activePose.overrideActive());
        assertTrue(activePose.detached());
        assertTrue(activePose.suppressFirstPersonHands());
        assertTrue(activePose.position().z() > 1.0, "Inventory front-3/4 camera must sit in front (+Z) of South-facing player");
        assertTrue(activePose.fovDeltaDeg() < -5.0f);

        // Close screen -> EXITING -> IDLE with zero residual state.
        stepFrames(
            math,
            4,
            0.016f,
            ImmersiveSceneProfile.NONE,
            false,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.EXITING, math.phase());

        stepFrames(
            math,
            40,
            0.016f,
            ImmersiveSceneProfile.NONE,
            false,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.IDLE, math.phase());
        assertFalse(math.isCameraOverrideActive());
        assertEquals(0f, math.cameraProgress(), 1e-4f);
        assertEquals(0f, math.poseBlend(), 1e-4f);
        ComputedCameraPose restored = math.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, false);
        assertFalse(restored.overrideActive());
        assertFalse(restored.detached());
        assertEquals(0f, restored.fovDeltaDeg(), 1e-4f);
    }

    @Test
    void workstationOverShoulderFramesRearRightAndSwitchesCandidateWhenPrimaryWallBlocked() {
        ImmersiveCameraMath math = new ImmersiveCameraMath();
        // Primary azimuth (-34 deg) blocked by wall, opposite shoulder (+34 deg) clear.
        ImmersiveCameraMath.ClearanceProbe wallOnRight = (az, pitch, desired) -> az < 0f ? 0.55f : desired;

        stepFrames(
            math,
            30,
            0.016f,
            ImmersiveSceneProfile.WORKSTATION,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            wallOnRight
        );
        assertEquals(ImmersiveCameraPhase.ACTIVE, math.phase());
        assertEquals(34f, math.selectedAzimuthOffsetDeg(), 0.5f, "Should switch to unobstructed opposite shoulder");

        Vec3d eye = new Vec3d(0.0, 1.62, 0.0);
        Vec3d anchor = new Vec3d(0.0, 1.26, 0.0);
        Vec3d bench = new Vec3d(0.0, 0.5, 1.5);
        ComputedCameraPose pose = math.computeCameraPose(eye, 0f, 10f, false, anchor, bench, 70f, 16f / 9f, false);
        assertTrue(pose.overrideActive() && pose.detached());
        assertTrue(pose.position().z() < -0.8, "Over-the-shoulder workstation camera must stay behind South-facing player (-Z)");
    }

    @Test
    void boxedTightSpaceDegradesCleanlyAndAppliesHysteresisBeforeRecovering() {
        ImmersiveCameraMath math = new ImmersiveCameraMath();
        AtomicReference<Float> clearance = new AtomicReference<>(0.40f);
        ImmersiveCameraMath.ClearanceProbe dynamicProbe = (az, pitch, desired) -> clearance.get();

        stepFrames(
            math,
            25,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            dynamicProbe
        );
        assertEquals(ImmersiveCameraPhase.DEGRADED, math.phase());
        assertFalse(math.isThirdPersonActive());
        ImmersiveUiFraming degradedFraming = math.uiFramingSnapshot(false);
        assertTrue(degradedFraming.degraded());
        assertFalse(degradedFraming.thirdPersonActive());

        ComputedCameraPose pushPose = math.computeCameraPose(
            new Vec3d(0, 1.62, 0), 0f, 0f, false, new Vec3d(0, 1.1, 0), null, 70f, 16f / 9f, false
        );
        assertFalse(pushPose.detached(), "Degraded mode must stay in first person");
        assertTrue(pushPose.fovDeltaDeg() < -2.0f, "LIGHT_PUSH_IN should apply gentle focal pull-in");

        // Slightly above minClearance (1.25 + 0.15 = 1.40 < 1.25 + 0.45) stays DEGRADED due to hysteresis.
        clearance.set(1.40f);
        stepFrames(
            math,
            10,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.KEEP_VIEW,
            true,
            false,
            dynamicProbe
        );
        assertEquals(ImmersiveCameraPhase.DEGRADED, math.phase(), "Hysteresis margin must prevent flicker near wall edge");
        ComputedCameraPose keepViewPose = math.computeCameraPose(
            new Vec3d(0, 1.62, 0), 0f, 0f, false, new Vec3d(0, 1.1, 0), null, 70f, 16f / 9f, false
        );
        assertEquals(0f, keepViewPose.fovDeltaDeg(), 1e-4f, "KEEP_VIEW must leave FOV untouched");

        // Opening up well beyond hysteresis margin (2.2 > 1.70) recovers smoothly to third person.
        clearance.set(2.20f);
        stepFrames(
            math,
            45,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            dynamicProbe
        );
        assertEquals(ImmersiveCameraPhase.ACTIVE, math.phase());
        assertTrue(math.isThirdPersonActive());
    }

    @Test
    void hurtInterruptAbortsRapidlyAndHardResetClearsImmediatelyOnDeathOrCameraSwap() {
        ImmersiveCameraMath math = new ImmersiveCameraMath();
        stepFrames(
            math,
            45,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.ACTIVE, math.phase());

        Eligibility hurt = new Eligibility(true, true, false, false, false, false, false, false, true, false);
        math.step(
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            1.0f,
            hurt,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.ABORTING, math.phase());

        // Fast abort settles back to IDLE within ~100ms even while screen remains open, and stays suppressed.
        stepFrames(
            math,
            12,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.IDLE, math.phase());

        // Closing and reopening starts a clean new session, then death hard-resets in 1 frame.
        stepFrames(
            math,
            2,
            0.016f,
            ImmersiveSceneProfile.NONE,
            false,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        stepFrames(
            math,
            45,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.ACTIVE, math.phase());

        Eligibility dead = new Eligibility(false, false, false, false, false, false, false, false, true, false);
        math.step(
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            1.0f,
            dead,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.IDLE, math.phase());
        assertEquals(0f, math.cameraProgress(), 1e-4f);
    }

    @Test
    void reducedMotionSnapsWithoutBreathingParallaxAndSubtleZoomNeverDetaches() {
        ImmersiveCameraMath math = new ImmersiveCameraMath();
        math.updatePointerNormalized(0.9f, -0.7f, 0.5f);
        math.step(
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            1.0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            true,
            WIDE_OPEN
        );
        assertEquals(ImmersiveCameraPhase.ACTIVE, math.phase());
        assertEquals(1.0f, math.cameraProgress(), 1e-4f);
        assertEquals(1.0f, math.uiFramingSnapshot(true).popProgress(), 1e-4f);

        Vec3d eye = new Vec3d(0, 1.62, 0);
        Vec3d anchor = new Vec3d(0, 1.07, 0);
        ComputedCameraPose first = math.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, true);
        math.updatePointerNormalized(-0.8f, 0.6f, 0.5f);
        stepFrames(
            math,
            20,
            0.03f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            true,
            WIDE_OPEN
        );
        ComputedCameraPose later = math.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, true);
        assertEquals(first.yRotDeg(), later.yRotDeg(), 1e-4f, "Reduced motion must disable camera parallax/breathing");
        assertEquals(first.xRotDeg(), later.xRotDeg(), 1e-4f);
        assertEquals(first.position().y(), later.position().y(), 1e-5);

        // Interaction pulse rises and decays cleanly.
        math.pulseInteraction();
        stepFrames(
            math,
            5,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertTrue(math.interactionPulse() > 0.5f);
        stepFrames(
            math,
            35,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.HERO_SIDE,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
            true,
            false,
            WIDE_OPEN
        );
        assertEquals(0f, math.interactionPulse(), 1e-3f);

        // SUBTLE_ZOOM never detaches even in wide-open space.
        ImmersiveCameraMath zoomMath = new ImmersiveCameraMath();
        stepFrames(
            zoomMath,
            25,
            0.016f,
            ImmersiveSceneProfile.INVENTORY,
            true,
            0f,
            Eligibility.CLEAR,
            ImmersiveCameraStyle.SUBTLE_ZOOM,
            ImmersiveTransitionSpeed.STANDARD,
            ImmersiveFallbackStrategy.KEEP_VIEW,
            true,
            false,
            ALL_BLOCKED
        );
        assertFalse(zoomMath.isThirdPersonActive());
        ComputedCameraPose zoomPose = zoomMath.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, false);
        assertFalse(zoomPose.detached());
        assertTrue(zoomPose.fovDeltaDeg() < -4.0f);
    }

    @Test
    void frontThreeQuarterArcSweepsMonotonicallyAroundShoulderWithoutBackwardJumpOrExitSlam() {
        ImmersiveCameraMath math = new ImmersiveCameraMath();
        Vec3d eye = new Vec3d(0.0, 1.62, 0.0);
        Vec3d anchor = new Vec3d(0.0, 1.07, 0.0);

        float prevYaw = 0f;
        float firstStepDeg = 0f;
        float maxStepDeg = 0f;
        double minZ = Double.POSITIVE_INFINITY;

        for (int i = 0; i < 40; i++) {
            math.step(
                0.016f,
                ImmersiveSceneProfile.INVENTORY,
                true,
                0f,
                1.0f,
                Eligibility.CLEAR,
                ImmersiveCameraStyle.HERO_SIDE,
                ImmersiveTransitionSpeed.STANDARD,
                ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
                true,
                false,
                WIDE_OPEN
            );
            ComputedCameraPose pose = math.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, true);
            if (!pose.overrideActive()) {
                continue;
            }
            float delta = ImmersiveCameraMath.shortestAngleDelta(prevYaw, pose.yRotDeg());
            assertTrue(delta <= 0.05f, "Inventory yaw sweep must stay monotonic without wrong-way counter-rotation, got delta=" + delta);
            if (i == 0) {
                firstStepDeg = Math.abs(delta);
            }
            maxStepDeg = Math.max(maxStepDeg, Math.abs(delta));
            minZ = Math.min(minZ, pose.position().z());
            prevYaw = pose.yRotDeg();
        }
        assertTrue(firstStepDeg < 1.5f, "Launch angular velocity must ease in smoothly, got firstStepDeg=" + firstStepDeg);
        assertTrue(maxStepDeg < 7.5f, "Mid-sweep angular step at 60Hz must remain cinematic without whip, got maxStepDeg=" + maxStepDeg);
        assertTrue(minZ >= -0.05, "Front-3/4 inventory rail must glide laterally forward instead of backing behind head, minZ=" + minZ);

        // Verify exit eases softly all the way into first-person eyes (no final-frame slam).
        float lastNonZeroExitStep = 0f;
        for (int i = 0; i < 35; i++) {
            math.step(
                0.016f,
                ImmersiveSceneProfile.NONE,
                false,
                0f,
                1.0f,
                Eligibility.CLEAR,
                ImmersiveCameraStyle.HERO_SIDE,
                ImmersiveTransitionSpeed.STANDARD,
                ImmersiveFallbackStrategy.LIGHT_PUSH_IN,
                true,
                false,
                WIDE_OPEN
            );
            ComputedCameraPose pose = math.computeCameraPose(eye, 0f, 0f, false, anchor, null, 70f, 16f / 9f, true);
            float curYaw = pose.overrideActive() ? pose.yRotDeg() : 0f;
            float step = Math.abs(ImmersiveCameraMath.shortestAngleDelta(prevYaw, curYaw));
            if (step > 0.001f) {
                lastNonZeroExitStep = step;
            }
            prevYaw = curYaw;
            if (math.phase() == ImmersiveCameraPhase.IDLE) {
                break;
            }
        }
        assertEquals(ImmersiveCameraPhase.IDLE, math.phase());
        assertTrue(lastNonZeroExitStep < 2.5f, "Exit landing into first-person must decelerate softly, got lastStep=" + lastNonZeroExitStep);
    }

    @Test
    void airbornePoseStripsGroundCrouchDropWhileKeepingUpperBodyGestures() {
        ImmersivePoseSpec craft = ImmersivePoseSpec.WORKSTATION_CRAFT;
        ImmersivePoseSpec airborne = craft.withoutGroundCrouch();
        assertTrue(airborne.isActive());
        assertEquals(0f, airborne.crouchGroundFactor(), 1e-5f);
        assertEquals(0f, airborne.bodyDropY(), 1e-5f);
        assertEquals(0f, airborne.headDropY(), 1e-5f);
        assertEquals(0f, airborne.armDropY(), 1e-5f);
        assertEquals(0f, airborne.rightLegOffsetZ(), 1e-5f);
        assertEquals(0f, airborne.leftLegOffsetZ(), 1e-5f);
        assertEquals(craft.headPitchRad(), airborne.headPitchRad(), 1e-5f);
        assertEquals(craft.rightArmPitchRad(), airborne.rightArmPitchRad(), 1e-5f);
        assertEquals(ImmersivePoseSpec.NONE, ImmersivePoseSpec.NONE.withoutGroundCrouch());
    }
}

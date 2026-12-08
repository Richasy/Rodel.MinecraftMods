package io.github.richasy.rodel.ui.mc.immersive;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraPhase;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraStyle;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveFallbackStrategy;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveTransitionSpeed;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveUiFraming;

/**
 * Pure-Java state machine, spherical orbit trigonometry, multi-candidate anti-clipping solver,
 * and animation cadence kernel for Rodel's 3A immersive camera system.
 *
 * <p>Kept strictly free of Minecraft world/GPU singletons so every transition, wall-degradation
 * branch, hysteresis threshold, and interrupt recovery path can be verified deterministically in
 * unit tests.
 */
public final class ImmersiveCameraMath {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final float RAD_TO_DEG = (float) (180.0 / Math.PI);
    private static final float DETACH_PROGRESS_THRESHOLD = 0.18f;
    private static final float DETACH_RADIUS_MIN = 0.38f;
    private static final float UI_STAGGER_SECONDS = 0.085f;
    private static final float WIDE_ORBIT_ENTER_MULTIPLIER = 1.38f;
    private static final float WIDE_ORBIT_EXIT_MULTIPLIER = 1.36f;
    private static final float ABORT_EXIT_SECONDS = 0.105f;
    private static final float DEGRADED_PUSH_FOV_DELTA = -5.0f;
    private static final float SUBTLE_ZOOM_FOV_DELTA = -5.5f;
    private static final float HYSTERESIS_RECOVERY_MARGIN = 0.45f;

    /** Pure 3D double vector matching Minecraft world coordinates (Y-up, +Z South, -X West). */
    public record Vec3d(double x, double y, double z) {
        public static final Vec3d ZERO = new Vec3d(0.0, 0.0, 0.0);

        public Vec3d add(double dx, double dy, double dz) {
            return new Vec3d(x + dx, y + dy, z + dz);
        }

        public Vec3d add(Vec3d other) {
            return new Vec3d(x + other.x, y + other.y, z + other.z);
        }

        public Vec3d subtract(Vec3d other) {
            return new Vec3d(x - other.x, y - other.y, z - other.z);
        }

        public Vec3d scale(double s) {
            return new Vec3d(x * s, y * s, z * s);
        }

        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        public static Vec3d lerp(Vec3d a, Vec3d b, double t) {
            return new Vec3d(
                a.x + (b.x - a.x) * t,
                a.y + (b.y - a.y) * t,
                a.z + (b.z - a.z) * t
            );
        }
    }

    /** Snapshot of player &amp; viewport eligibility evaluated every frame. */
    public record Eligibility(
        boolean alive,
        boolean hurt,
        boolean sleeping,
        boolean swimmingOrUnderwater,
        boolean fallFlying,
        boolean passenger,
        boolean spectator,
        boolean inWall,
        boolean cameraIsPlayer,
        boolean narrowViewport
    ) {
        public static final Eligibility CLEAR = new Eligibility(
            true, false, false, false, false, false, false, false, true, false
        );

        public boolean requiresHardReset() {
            return !alive || !cameraIsPlayer;
        }

        public boolean requiresFastAbort() {
            return hurt;
        }

        public boolean allowsThirdPersonOrbit() {
            return alive
                && !hurt
                && !sleeping
                && !swimmingOrUnderwater
                && !fallFlying
                && !passenger
                && !spectator
                && !inWall
                && cameraIsPlayer
                && !narrowViewport;
        }
    }

    /** Probe callback returning safe collision-clipped distance in blocks along a candidate ray. */
    @FunctionalInterface
    public interface ClearanceProbe {
        float probeSafeDistance(float azimuthOffsetDeg, float targetPitchDeg, float desiredDistanceBlocks);
    }

    /** Selected azimuth candidate and its verified safe clearance. */
    public record CandidateSelection(boolean valid, float azimuthOffsetDeg, float safeDistanceBlocks) {
        public static final CandidateSelection BLOCKED = new CandidateSelection(false, 0f, 0f);
    }

    /** Final computed camera pose for the current render frame. */
    public record ComputedCameraPose(
        boolean overrideActive,
        Vec3d position,
        float yRotDeg,
        float xRotDeg,
        boolean detached,
        boolean suppressFirstPersonHands,
        boolean suppressBlockOutline,
        float fovDeltaDeg
    ) {
        public static final ComputedCameraPose PASSTHROUGH = new ComputedCameraPose(
            false, Vec3d.ZERO, 0f, 0f, false, false, false, 0f
        );
    }

    private ImmersiveCameraPhase phase = ImmersiveCameraPhase.IDLE;
    private ImmersiveSceneProfile activeProfile = ImmersiveSceneProfile.NONE;
    private ImmersiveCameraStyle activeStyle = ImmersiveCameraStyle.HERO_SIDE;
    private ImmersiveFallbackStrategy activeFallback = ImmersiveFallbackStrategy.LIGHT_PUSH_IN;

    private float cameraProgress;
    private float degradedBlend;
    private float poseBlend;
    private float uiElapsedSeconds;
    private float uiPopProgress = 1f;
    private float activeElapsedSeconds;
    private float interactionPulse;
    private float interactionPulseTarget;

    private float lockedReferenceYawDeg;
    private float selectedAzimuthOffsetDeg;
    private float smoothedSafeDistance;
    private boolean hasLockedSession;
    private boolean hurtInterruptedThisScreen;
    private boolean screenSessionOpen;
    private float smoothCursorNormX;
    private float smoothCursorNormY;

    public ImmersiveCameraPhase phase() {
        return phase;
    }

    public ImmersiveSceneProfile activeProfile() {
        return activeProfile;
    }

    public float cameraProgress() {
        return cameraProgress;
    }

    public float poseBlend() {
        return poseBlend;
    }

    public float activeElapsedSeconds() {
        return activeElapsedSeconds;
    }

    public float interactionPulse() {
        return interactionPulse;
    }

    public float lockedReferenceYawDeg() {
        return lockedReferenceYawDeg;
    }

    public float selectedAzimuthOffsetDeg() {
        return selectedAzimuthOffsetDeg;
    }

    public boolean isThirdPersonActive() {
        return (phase == ImmersiveCameraPhase.ENTERING || phase == ImmersiveCameraPhase.ACTIVE)
            && activeProfile.useThirdPersonOrbit()
            && activeStyle != ImmersiveCameraStyle.SUBTLE_ZOOM;
    }

    public boolean isCameraOverrideActive() {
        return phase != ImmersiveCameraPhase.IDLE
            && (cameraProgress > 0.001f || degradedBlend > 0.001f);
    }

    public boolean shouldSuppressFirstPersonHands() {
        return isThirdPersonMotionActive() && cameraProgress >= DETACH_PROGRESS_THRESHOLD;
    }

    public boolean shouldSuppressBlockOutline() {
        return phase == ImmersiveCameraPhase.ENTERING
            || phase == ImmersiveCameraPhase.ACTIVE
            || phase == ImmersiveCameraPhase.DEGRADED;
    }

    private boolean isThirdPersonMotionActive() {
        return activeProfile.useThirdPersonOrbit()
            && activeStyle != ImmersiveCameraStyle.SUBTLE_ZOOM
            && phase != ImmersiveCameraPhase.DEGRADED
            && phase != ImmersiveCameraPhase.IDLE;
    }

    /** Instant deterministic reset for death, dimension switch, disconnect, or Camera.reset(). */
    public void resetImmediate() {
        phase = ImmersiveCameraPhase.IDLE;
        activeProfile = ImmersiveSceneProfile.NONE;
        cameraProgress = 0f;
        degradedBlend = 0f;
        poseBlend = 0f;
        uiElapsedSeconds = 0f;
        uiPopProgress = 1f;
        activeElapsedSeconds = 0f;
        interactionPulse = 0f;
        interactionPulseTarget = 0f;
        hasLockedSession = false;
        hurtInterruptedThisScreen = false;
        screenSessionOpen = false;
        smoothedSafeDistance = 0f;
    }

    /** Triggers a gentle hand-reach + head-nod visual pulse when the user interacts with slots. */
    public void pulseInteraction() {
        if (phase == ImmersiveCameraPhase.ACTIVE || phase == ImmersiveCameraPhase.ENTERING) {
            interactionPulseTarget = 1.0f;
        }
    }

    /** Updates normalized cursor parallax coordinates in {@code [-1..1]}. */
    public void updatePointerNormalized(float normX, float normY, float dt) {
        float clampedX = clamp(normX, -1f, 1f);
        float clampedY = clamp(normY, -1f, 1f);
        float alpha = clamp(dt * 5.0f, 0f, 1f);
        smoothCursorNormX += (clampedX - smoothCursorNormX) * alpha;
        smoothCursorNormY += (clampedY - smoothCursorNormY) * alpha;
    }

    /**
     * Advances the state machine by {@code dtSeconds} for the current screen, player eligibility,
     * user preferences, and world collision clearance probe.
     */
    public void step(
        float dtSeconds,
        ImmersiveSceneProfile requestedProfile,
        boolean screenOpen,
        float playerViewYawDeg,
        float entityScale,
        Eligibility eligibility,
        ImmersiveCameraStyle style,
        ImmersiveTransitionSpeed speed,
        ImmersiveFallbackStrategy fallback,
        boolean poseEnabled,
        boolean reducedMotion,
        ClearanceProbe probe
    ) {
        float dt = Math.max(0.0005f, Math.min(0.05f, dtSeconds));
        ImmersiveSceneProfile profile = requestedProfile != null ? requestedProfile : ImmersiveSceneProfile.NONE;
        this.activeStyle = style != null ? style : ImmersiveCameraStyle.HERO_SIDE;
        ImmersiveTransitionSpeed spd = speed != null ? speed : ImmersiveTransitionSpeed.STANDARD;
        this.activeFallback = fallback != null ? fallback : ImmersiveFallbackStrategy.LIGHT_PUSH_IN;

        if (!screenOpen) {
            hurtInterruptedThisScreen = false;
        }

        if (eligibility.requiresHardReset()) {
            resetImmediate();
            return;
        }

        // Hurt interruption immediately aborts camera orbit to keep combat response instantaneous.
        if (eligibility.requiresFastAbort() && phase != ImmersiveCameraPhase.IDLE) {
            hurtInterruptedThisScreen = true;
            phase = ImmersiveCameraPhase.ABORTING;
            if (reducedMotion) {
                resetImmediate();
                return;
            }
        }

        boolean wantsProfile = screenOpen && profile.isEnabledProfile() && !hurtInterruptedThisScreen;

        if (phase == ImmersiveCameraPhase.ABORTING) {
            cameraProgress = Math.max(0f, cameraProgress - dt / ABORT_EXIT_SECONDS);
            degradedBlend = Math.max(0f, degradedBlend - dt / ABORT_EXIT_SECONDS);
            poseBlend = Math.max(0f, poseBlend - dt / ABORT_EXIT_SECONDS);
            if (cameraProgress <= 0.002f && degradedBlend <= 0.002f) {
                resetImmediate();
                hurtInterruptedThisScreen = screenOpen;
            }
            return;
        }

        if (wantsProfile) {
            boolean newSession = !screenSessionOpen || !profile.id().equals(activeProfile.id());
            screenSessionOpen = true;
            activeProfile = profile;
            if (newSession) {
                uiElapsedSeconds = 0f;
                uiPopProgress = reducedMotion ? 1f : 0f;
                activeElapsedSeconds = 0f;
                interactionPulse = 0f;
                interactionPulseTarget = 0f;
                if (!hasLockedSession || phase == ImmersiveCameraPhase.IDLE || phase == ImmersiveCameraPhase.EXITING) {
                    lockedReferenceYawDeg = wrapDegrees(playerViewYawDeg);
                    hasLockedSession = true;
                }
            }

            boolean allowOrbit = profile.useThirdPersonOrbit()
                && this.activeStyle != ImmersiveCameraStyle.SUBTLE_ZOOM
                && eligibility.allowsThirdPersonOrbit();

            float desiredDist = effectiveDistance(profile, this.activeStyle) * Math.max(0.5f, entityScale);
            float minClearance = profile.minOrbitClearanceBlocks() * Math.max(0.5f, entityScale);

            if (allowOrbit) {
                CandidateSelection selection = selectCandidate(
                    profile,
                    this.activeStyle,
                    desiredDist,
                    minClearance,
                    phase == ImmersiveCameraPhase.DEGRADED,
                    newSession,
                    probe
                );
                if (selection.valid()) {
                    selectedAzimuthOffsetDeg = selection.azimuthOffsetDeg();
                    if (smoothedSafeDistance <= 0.01f || selection.safeDistanceBlocks() < smoothedSafeDistance) {
                        // Pull inward immediately on wall approach so camera never clips even 1 frame.
                        smoothedSafeDistance = selection.safeDistanceBlocks();
                    } else {
                        smoothedSafeDistance += (selection.safeDistanceBlocks() - smoothedSafeDistance)
                            * clamp(dt * 8.0f, 0f, 1f);
                    }
                    degradedBlend = Math.max(0f, degradedBlend - dt / 0.16f);
                    if (reducedMotion) {
                        cameraProgress = 1f;
                        phase = ImmersiveCameraPhase.ACTIVE;
                    } else {
                        float enterDur = effectiveEnterSeconds(profile, this.activeStyle, selectedAzimuthOffsetDeg, spd);
                        cameraProgress = Math.min(1f, cameraProgress + dt / enterDur);
                        phase = cameraProgress >= 0.999f
                            ? ImmersiveCameraPhase.ACTIVE
                            : ImmersiveCameraPhase.ENTERING;
                    }
                } else {
                    enterDegraded(dt, reducedMotion);
                }
            } else {
                enterDegraded(dt, reducedMotion);
            }

            // Advance staggered 2D UI pop-in progress.
            uiElapsedSeconds += dt;
            if (reducedMotion) {
                uiPopProgress = 1f;
            } else {
                float popT = (uiElapsedSeconds - UI_STAGGER_SECONDS) / spd.uiPopSeconds();
                uiPopProgress = clamp(popT, 0f, 1f);
            }

            // Advance living active clock, interaction micro-pulse, and pure-client pose blend.
            activeElapsedSeconds += dt;
            if (interactionPulseTarget > interactionPulse) {
                interactionPulse = Math.min(interactionPulseTarget, interactionPulse + dt / 0.08f);
                if (interactionPulse >= 0.98f) {
                    interactionPulseTarget = 0f;
                }
            } else if (interactionPulse > 0f) {
                interactionPulse = Math.max(0f, interactionPulse - dt / 0.28f);
            }

            boolean wantsPose = poseEnabled
                && isThirdPersonActive()
                && profile.poseSpec().isActive()
                && cameraProgress >= DETACH_PROGRESS_THRESHOLD;
            if (wantsPose) {
                poseBlend = reducedMotion ? 1f : Math.min(1f, poseBlend + dt / 0.38f);
            } else {
                poseBlend = reducedMotion ? 0f : Math.max(0f, poseBlend - dt / 0.24f);
            }
        } else {
            screenSessionOpen = false;
            uiPopProgress = 1f;
            interactionPulseTarget = 0f;
            interactionPulse = Math.max(0f, interactionPulse - dt / 0.14f);

            if (phase == ImmersiveCameraPhase.IDLE) {
                return;
            }
            phase = ImmersiveCameraPhase.EXITING;
            if (reducedMotion) {
                resetImmediate();
                return;
            }
            float exitDur = effectiveExitSeconds(activeProfile, this.activeStyle, selectedAzimuthOffsetDeg, spd);
            cameraProgress = Math.max(0f, cameraProgress - dt / exitDur);
            degradedBlend = Math.max(0f, degradedBlend - dt / spd.exitSeconds());
            poseBlend = Math.max(0f, poseBlend - dt / 0.24f);
            if (cameraProgress <= 0.002f && degradedBlend <= 0.002f && poseBlend <= 0.002f) {
                resetImmediate();
            }
        }
    }

    private void enterDegraded(float dt, boolean reducedMotion) {
        phase = ImmersiveCameraPhase.DEGRADED;
        if (reducedMotion) {
            cameraProgress = 0f;
            degradedBlend = 1f;
        } else {
            cameraProgress = Math.max(0f, cameraProgress - dt / 0.14f);
            degradedBlend = Math.min(1f, degradedBlend + dt / 0.20f);
        }
    }

    /**
     * Evaluates candidate azimuths in priority order with hysteresis so minor movement near a
     * wall edge never causes third-person / first-person flicker.
     */
    public CandidateSelection selectCandidate(
        ImmersiveSceneProfile profile,
        ImmersiveCameraStyle style,
        float desiredDistance,
        float minClearance,
        boolean currentlyDegraded,
        boolean newSession,
        ClearanceProbe probe
    ) {
        float required = currentlyDegraded ? (minClearance + HYSTERESIS_RECOVERY_MARGIN) : minClearance;
        float[] candidates = candidateAzimuths(profile, style);

        // Keep the current active side if still unobstructed to avoid sudden side-flips mid-session.
        if (!newSession && !currentlyDegraded && hasLockedSession && smoothedSafeDistance > 0.01f) {
            float currentSafe = probe.probeSafeDistance(
                selectedAzimuthOffsetDeg,
                profile.targetPitchDeg(),
                desiredDistance
            );
            if (currentSafe >= minClearance) {
                return new CandidateSelection(true, selectedAzimuthOffsetDeg, currentSafe);
            }
        }

        float bestAzimuth = 0f;
        float bestDist = -1f;
        for (float az : candidates) {
            float safe = probe.probeSafeDistance(az, profile.targetPitchDeg(), desiredDistance);
            if (safe >= required) {
                // Accept the first priority candidate that comfortably clears the wall (or offers >= 85% desired distance).
                if (safe >= desiredDistance * 0.85f) {
                    return new CandidateSelection(true, az, safe);
                }
                if (safe > bestDist) {
                    bestDist = safe;
                    bestAzimuth = az;
                }
            }
        }
        if (bestDist >= required) {
            return new CandidateSelection(true, bestAzimuth, bestDist);
        }
        return CandidateSelection.BLOCKED;
    }

    public static float[] candidateAzimuths(ImmersiveSceneProfile profile, ImmersiveCameraStyle style) {
        if (style == ImmersiveCameraStyle.OVER_SHOULDER) {
            return new float[] {-36f, 36f, -58f, 58f};
        }
        float primary = profile.primaryAzimuthOffsetDeg();
        if (Math.abs(primary) > 95f) {
            // Front three-quarter hero profile (Inventory): try both front sides, then rear over-the-shoulder.
            return new float[] {primary, -primary, -36f, 36f};
        }
        // Over-the-shoulder profile (Workstation / Container): try rear-right, rear-left, then wider side arcs.
        return new float[] {primary, -primary, primary * 1.55f, -primary * 1.55f};
    }

    public static float effectiveDistance(ImmersiveSceneProfile profile, ImmersiveCameraStyle style) {
        if (style == ImmersiveCameraStyle.OVER_SHOULDER) {
            return Math.min(profile.distanceBlocks(), 2.15f);
        }
        return profile.distanceBlocks();
    }

    private static boolean isWideFrontOrbit(
        ImmersiveSceneProfile profile,
        ImmersiveCameraStyle style,
        float selectedAzimuthOffsetDeg
    ) {
        if (style == ImmersiveCameraStyle.OVER_SHOULDER || !profile.useThirdPersonOrbit()) {
            return false;
        }
        float refAz = Math.abs(selectedAzimuthOffsetDeg) > 0.1f
            ? selectedAzimuthOffsetDeg
            : profile.primaryAzimuthOffsetDeg();
        return Math.abs(refAz) > 95f;
    }

    private static float effectiveEnterSeconds(
        ImmersiveSceneProfile profile,
        ImmersiveCameraStyle style,
        float selectedAzimuthOffsetDeg,
        ImmersiveTransitionSpeed spd
    ) {
        return isWideFrontOrbit(profile, style, selectedAzimuthOffsetDeg)
            ? spd.enterSeconds() * WIDE_ORBIT_ENTER_MULTIPLIER
            : spd.enterSeconds();
    }

    private static float effectiveExitSeconds(
        ImmersiveSceneProfile profile,
        ImmersiveCameraStyle style,
        float selectedAzimuthOffsetDeg,
        ImmersiveTransitionSpeed spd
    ) {
        return isWideFrontOrbit(profile, style, selectedAzimuthOffsetDeg)
            ? spd.exitSeconds() * WIDE_ORBIT_EXIT_MULTIPLIER
            : spd.exitSeconds();
    }

    /**
     * Computes the exact frame camera position, yaw, pitch, detach state, and FOV delta from the
     * live vanilla baseline pose.
     */
    public ComputedCameraPose computeCameraPose(
        Vec3d basePosition,
        float baseYawDeg,
        float basePitchDeg,
        boolean baseDetached,
        Vec3d playerAnchor,
        Vec3d optionalBlockFocus,
        float baseFovDeg,
        float aspectRatio,
        boolean reducedMotion
    ) {
        if (phase == ImmersiveCameraPhase.IDLE) {
            return ComputedCameraPose.PASSTHROUGH;
        }

        // Degraded or SUBTLE_ZOOM: never detach third person; apply optional light focal pull-in.
        if (phase == ImmersiveCameraPhase.DEGRADED
            || activeStyle == ImmersiveCameraStyle.SUBTLE_ZOOM
            || !activeProfile.useThirdPersonOrbit()
        ) {
            float fovDelta = 0f;
            if (activeStyle == ImmersiveCameraStyle.SUBTLE_ZOOM) {
                fovDelta = SUBTLE_ZOOM_FOV_DELTA * easeOutCubic(degradedBlend);
            } else if (activeFallback == ImmersiveFallbackStrategy.LIGHT_PUSH_IN) {
                fovDelta = DEGRADED_PUSH_FOV_DELTA * easeOutCubic(degradedBlend);
            }
            return new ComputedCameraPose(
                Math.abs(fovDelta) > 0.01f,
                basePosition,
                baseYawDeg,
                basePitchDeg,
                baseDetached,
                false,
                shouldSuppressBlockOutline(),
                fovDelta
            );
        }

        float s = easeInOutSmooth(cameraProgress);
        if (s <= 0.0005f) {
            return ComputedCameraPose.PASSTHROUGH;
        }

        float targetOrbitYaw = wrapDegrees(lockedReferenceYawDeg + selectedAzimuthOffsetDeg);
        float targetPitch = clamp(activeProfile.targetPitchDeg(), -35f, 45f);

        // Subtle living camera breathing & cursor parallax (strictly zero in reduced-motion mode).
        float breathY = 0f;
        float parallaxYaw = 0f;
        float parallaxPitch = 0f;
        if (!reducedMotion && s > 0.25f) {
            float settleWeight = easeInOutSmooth((s - 0.25f) / 0.75f);
            breathY = (float) Math.sin(activeElapsedSeconds * 1.75) * 0.014f * settleWeight;
            parallaxYaw = (float) Math.sin(activeElapsedSeconds * 0.95) * 0.25f * settleWeight
                + smoothCursorNormX * 1.55f * settleWeight;
            parallaxPitch = smoothCursorNormY * 0.85f * settleWeight;
        }

        // Compute screen-space framing pan so the character sits cleanly on the left third (~25% X).
        float safeAspect = Math.max(0.8f, Math.min(2.6f, aspectRatio));
        float effectiveFov = Math.max(40f, baseFovDeg + activeProfile.fovDeltaDeg() * s);
        double halfTanV = Math.tan(effectiveFov * 0.5 * DEG_TO_RAD);
        double halfTanH = halfTanV * safeAspect;
        float ndcShift = clamp(activeProfile.lateralNdcShift(), 0f, 0.55f);
        float panYawDeg = (float) (Math.atan(ndcShift * 0.72 * halfTanH) * RAD_TO_DEG);

        // Slightly shift focus toward the interacted workstation/chest block when available.
        Vec3d focusPoint = playerAnchor.add(0.0, breathY, 0.0);
        if (optionalBlockFocus != null && activeProfile.frameLookedAtBlock()) {
            focusPoint = Vec3d.lerp(focusPoint, optionalBlockFocus, 0.26);
        }

        float safeRadius = Math.max(0.55f, smoothedSafeDistance);
        Vec3d targetForward = forwardFromAngles(targetOrbitYaw, targetPitch);
        Vec3d targetRight = rightHorizontalFromYaw(targetOrbitYaw);
        float truck = activeProfile.lateralTruckBlocks() * clamp(safeRadius / 2.2f, 0.4f, 1.0f);
        Vec3d targetCamPos = focusPoint
            .subtract(targetForward.scale(safeRadius))
            .add(targetRight.scale(truck));
        float targetCamYaw = wrapDegrees(targetOrbitYaw + panYawDeg + parallaxYaw);
        float targetCamPitch = clamp(targetPitch + parallaxPitch, -65f, 65f);
        float yawDelta = shortestAngleDelta(baseYawDeg, targetCamYaw);
        if (Math.abs(selectedAzimuthOffsetDeg) > 95f
            && Math.abs(yawDelta) > 10f
            && Math.signum(yawDelta) != Math.signum(selectedAzimuthOffsetDeg)) {
            yawDelta += selectedAzimuthOffsetDeg > 0f ? 360f : -360f;
        }

        Vec3d finalPos;
        float finalYaw;
        float finalPitch;
        boolean detached;

        if (!baseDetached) {
            // Unified shoulder-clearing quadratic Bezier rail paired with one smooth monotonic
            // orientation curve so the lens glides out laterally around the player's shoulder on
            // both entry and exit without backing through the helmet or counter-rotating.
            Vec3d refFwd = forwardFromAngles(lockedReferenceYawDeg, 0f);
            Vec3d refRight = rightHorizontalFromYaw(lockedReferenceYawDeg);
            Vec3d toTarget = targetCamPos.subtract(basePosition);
            double sideProj = toTarget.x() * refRight.x() + toTarget.z() * refRight.z();
            double fwdProj = toTarget.x() * refFwd.x() + toTarget.z() * refFwd.z();
            double sideSign = Math.abs(sideProj) > 0.05
                ? Math.signum(sideProj)
                : (selectedAzimuthOffsetDeg <= 0f ? 1.0 : -1.0);

            Vec3d arcControl;
            if (fwdProj > 0.25) {
                double lateralClearance = Math.max(1.30, safeRadius * 0.72);
                double forwardLead = safeRadius * 0.10;
                arcControl = new Vec3d(
                    basePosition.x() + refRight.x() * (sideSign * lateralClearance) + refFwd.x() * forwardLead,
                    basePosition.y() + (targetCamPos.y() - basePosition.y()) * 0.45,
                    basePosition.z() + refRight.z() * (sideSign * lateralClearance) + refFwd.z() * forwardLead
                );
            } else {
                Vec3d midPos = Vec3d.lerp(basePosition, targetCamPos, 0.5);
                double shoulderBow = Math.min(0.68, safeRadius * 0.28);
                arcControl = new Vec3d(
                    midPos.x() + refRight.x() * (sideSign * shoulderBow),
                    basePosition.y() + (targetCamPos.y() - basePosition.y()) * 0.45,
                    midPos.z() + refRight.z() * (sideSign * shoulderBow)
                );
            }

            finalPos = evalQuadraticBezier(basePosition, arcControl, targetCamPos, s);
            finalYaw = wrapDegrees(baseYawDeg + yawDelta * s);
            finalPitch = clamp(basePitchDeg + (targetCamPitch - basePitchDeg) * s, -80f, 80f);
            double distFromEye = finalPos.subtract(basePosition).length();
            detached = distFromEye >= DETACH_RADIUS_MIN || cameraProgress >= DETACH_PROGRESS_THRESHOLD;
        } else {
            // Already starting from F5 third-person: smoothly arc between baseline and hero pose.
            finalPos = Vec3d.lerp(basePosition, targetCamPos, s);
            finalYaw = wrapDegrees(baseYawDeg + yawDelta * s);
            finalPitch = clamp(basePitchDeg + (targetCamPitch - basePitchDeg) * s, -80f, 80f);
            detached = true;
        }

        float fovDelta = activeProfile.fovDeltaDeg() * s;
        return new ComputedCameraPose(
            true,
            finalPos,
            finalYaw,
            finalPitch,
            detached,
            detached && !baseDetached,
            shouldSuppressBlockOutline(),
            fovDelta
        );
    }

    /** Builds the read-only UI composition snapshot for container screens and external mods. */
    public ImmersiveUiFraming uiFramingSnapshot(boolean reducedMotion) {
        if (phase == ImmersiveCameraPhase.IDLE || !screenSessionOpen) {
            return ImmersiveUiFraming.IDLE;
        }
        boolean thirdPerson = isThirdPersonActive();
        boolean degraded = phase == ImmersiveCameraPhase.DEGRADED
            || activeStyle == ImmersiveCameraStyle.SUBTLE_ZOOM;
        float pop = reducedMotion ? 1f : uiPopProgress;
        float veil = reducedMotion ? 1f : clamp(easeOutCubic(Math.max(pop, cameraProgress * 0.85f)), 0f, 1f);
        return new ImmersiveUiFraming(
            phase,
            activeProfile,
            thirdPerson,
            degraded,
            cameraProgress,
            pop,
            veil,
            thirdPerson ? 0.42f : 0f
        );
    }

    /** Minecraft camera forward unit vector matching {@code Camera.setRotation(yRot, xRot)}. */
    public static Vec3d forwardFromAngles(float yRotDeg, float xRotDeg) {
        double radY = yRotDeg * DEG_TO_RAD;
        double radX = xRotDeg * DEG_TO_RAD;
        double cosX = Math.cos(radX);
        return new Vec3d(
            -Math.sin(radY) * cosX,
            -Math.sin(radX),
            Math.cos(radY) * cosX
        );
    }

    /** Minecraft horizontal camera-right unit vector matching {@code -Camera.leftVector()}. */
    public static Vec3d rightHorizontalFromYaw(float yRotDeg) {
        double radY = yRotDeg * DEG_TO_RAD;
        return new Vec3d(-Math.cos(radY), 0.0, -Math.sin(radY));
    }

    public static float wrapDegrees(float deg) {
        float wrapped = deg % 360f;
        if (wrapped >= 180f) {
            wrapped -= 360f;
        }
        if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }

    public static float shortestAngleDelta(float fromDeg, float toDeg) {
        return wrapDegrees(toDeg - fromDeg);
    }

    /** Symmetric C1/C2 blended S-curve with zero start/end jerk and gentle mid-sweep velocity. */
    public static float easeInOutSmooth(float t) {
        float x = clamp(t, 0f, 1f);
        float cubic = x * x * (3f - 2f * x);
        float quintic = x * x * x * (x * (x * 6f - 15f) + 10f);
        return 0.55f * cubic + 0.45f * quintic;
    }

    public static Vec3d evalQuadraticBezier(Vec3d p0, Vec3d p1, Vec3d p2, double t) {
        double u = 1.0 - t;
        double w0 = u * u;
        double w1 = 2.0 * u * t;
        double w2 = t * t;
        return new Vec3d(
            w0 * p0.x() + w1 * p1.x() + w2 * p2.x(),
            w0 * p0.y() + w1 * p1.y() + w2 * p2.y(),
            w0 * p0.z() + w1 * p1.z() + w2 * p2.z()
        );
    }

    public static float easeOutCubic(float t) {
        float x = clamp(t, 0f, 1f);
        float inv = 1f - x;
        return 1f - inv * inv * inv;
    }

    public static float easeOutQuart(float t) {
        float x = clamp(t, 0f, 1f);
        float inv = 1f - x;
        return 1f - inv * inv * inv * inv;
    }

    public static float easeInOutCubic(float t) {
        float x = clamp(t, 0f, 1f);
        return x < 0.5f
            ? 4f * x * x * x
            : 1f - (float) Math.pow(-2f * x + 2f, 3) * 0.5f;
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}

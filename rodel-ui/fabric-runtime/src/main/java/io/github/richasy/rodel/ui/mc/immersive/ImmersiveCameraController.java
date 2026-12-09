package io.github.richasy.rodel.ui.mc.immersive;

import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraPhase;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersivePoseSpec;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveUiFraming;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Client-side singleton orchestrating Minecraft 26.3 camera orbit transitions, multi-ray world
 * collision probing, pure client-side player interaction pose blending, and deterministic
 * abnormal-teardown recovery across both vanilla overhauls and external {@code :fabric-runtime}
 * mods.
 */
public final class ImmersiveCameraController {
    private static final ImmersiveCameraController INSTANCE = new ImmersiveCameraController();
    private static final float RAY_BOX_HALF_EXTENT = 0.14f;
    private static final float RAY_WALL_MARGIN = 0.08f;
    private static final float NARROW_LOGICAL_WIDTH = 820f;

    private final ImmersiveCameraMath math = new ImmersiveCameraMath();
    private long lastUpdateNanos = System.nanoTime();
    private @Nullable ClientLevel lastLevel;
    private @Nullable LocalPlayer lastPlayer;
    private @Nullable Screen lastScreen;
    private float lastPlayerHealth = -1f;
    private @Nullable Vec3 lockedBlockFocus;
    private boolean reducedMotionActive;
    private ImmersiveCameraMath.ComputedCameraPose lastComputedPose = ImmersiveCameraMath.ComputedCameraPose.PASSTHROUGH;
    private @Nullable Entity extractingWorldEntity;

    private ImmersiveCameraController() {}

    public static ImmersiveCameraController get() {
        return INSTANCE;
    }

    public ImmersiveCameraPhase phase() {
        return math.phase();
    }

    public float cameraProgress() {
        return math.cameraProgress();
    }

    public float poseBlend() {
        return math.poseBlend();
    }

    public boolean isCameraOverrideActive() {
        return math.isCameraOverrideActive();
    }

    public boolean shouldSuppressFirstPersonHands() {
        return math.shouldSuppressFirstPersonHands();
    }

    public boolean shouldSuppressBlockOutline() {
        return math.shouldSuppressBlockOutline();
    }

    public boolean isDetachedByImmersive() {
        return lastComputedPose.overrideActive() && lastComputedPose.detached();
    }

    public float activeFovDeltaDeg() {
        return lastComputedPose.overrideActive() ? lastComputedPose.fovDeltaDeg() : 0f;
    }

    public ImmersiveUiFraming uiFraming() {
        return math.uiFramingSnapshot(reducedMotionActive);
    }

    public void pulseInteraction() {
        math.pulseInteraction();
    }

    public void resetImmediate() {
        math.resetImmediate();
        lastComputedPose = ImmersiveCameraMath.ComputedCameraPose.PASSTHROUGH;
        lockedBlockFocus = null;
        lastScreen = null;
        lastPlayerHealth = -1f;
        extractingWorldEntity = null;
    }

    public void onDisconnect() {
        lastLevel = null;
        lastPlayer = null;
        resetImmediate();
    }

    public void beginWorldEntityExtraction(@Nullable Entity entity) {
        this.extractingWorldEntity = entity;
    }

    public void endWorldEntityExtraction() {
        this.extractingWorldEntity = null;
    }

    public boolean isExtractingLocalPlayerInWorld(@Nullable Entity entity) {
        if (entity == null || entity != extractingWorldEntity) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && entity == mc.player;
    }

    public ImmersivePoseSpec activePoseSpec() {
        return math.activeProfile().poseSpec();
    }

    public float activePoseElapsedSeconds() {
        return math.activeElapsedSeconds();
    }

    public float activeInteractionPulse() {
        return math.interactionPulse();
    }

    public float lockedReferenceYawDeg() {
        return math.lockedReferenceYawDeg();
    }

    public boolean isReducedMotionActive() {
        return reducedMotionActive;
    }

    /**
     * Invoked once per render frame at {@code GameRenderer.update(DeltaTracker)} head to advance
     * the state machine, evaluate live player/world eligibility, and guard against abnormal resets.
     */
    public void updateFrame(Minecraft mc) {
        if (mc == null) {
            return;
        }
        long now = System.nanoTime();
        float dt = Math.max(0.001f, Math.min(0.05f, (now - lastUpdateNanos) / 1_000_000_000f));
        lastUpdateNanos = now;

        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || level != lastLevel || player != lastPlayer) {
            lastLevel = level;
            lastPlayer = player;
            resetImmediate();
            if (level == null || player == null) {
                return;
            }
        }

        boolean reduced = RodelScreenHost.isHighContrast(mc)
            || Boolean.TRUE.equals(TokenHotReloader.poll().reducedMotion());
        this.reducedMotionActive = reduced;

        Screen currentScreen = mc.gui != null ? mc.gui.screen() : null;
        if (currentScreen != lastScreen) {
            lastScreen = currentScreen;
            lockedBlockFocus = captureLookedAtBlockFocus(mc, player);
        }

        // Update gentle mouse parallax when a screen is open.
        if (currentScreen != null && mc.mouseHandler != null && mc.getWindow() != null) {
            double winW = Math.max(1.0, mc.getWindow().getGuiScaledWidth());
            double winH = Math.max(1.0, mc.getWindow().getGuiScaledHeight());
            float nx = (float) ((mc.mouseHandler.getScaledXPos(mc.getWindow()) / winW) * 2.0 - 1.0);
            float ny = (float) ((mc.mouseHandler.getScaledYPos(mc.getWindow()) / winH) * 2.0 - 1.0);
            math.updatePointerNormalized(nx, ny, dt);
        }

        float currentHealth = player.getHealth();
        boolean healthDropped = lastPlayerHealth >= 0f && currentHealth + 0.05f < lastPlayerHealth;
        lastPlayerHealth = currentHealth;
        boolean hurt = player.hurtTime > 0 || healthDropped;

        float logicalW = mc.getWindow() != null
            ? mc.getWindow().getGuiScaledWidth() / RodelScreenHost.DESIGN_SCALE
            : 1280f;
        boolean narrow = logicalW < NARROW_LOGICAL_WIDTH;

        ImmersiveCameraMath.Eligibility eligibility = new ImmersiveCameraMath.Eligibility(
            !player.isDeadOrDying() && player.isAlive(),
            hurt,
            player.isSleeping(),
            player.isVisuallySwimming() || player.isSwimming() || player.isUnderWater(),
            player.isFallFlying(),
            player.isPassenger(),
            player.isSpectator(),
            player.isInWall(),
            mc.getCameraEntity() == null || mc.getCameraEntity() == player,
            narrow
        );

        RodelUiConfig cfg = RodelUiConfig.get();
        ImmersiveSceneProfile rawProfile = currentScreen != null
            ? RodelUiExtensions.resolveImmersiveProfile(currentScreen)
            : ImmersiveSceneProfile.NONE;
        ImmersiveSceneProfile gatedProfile = cfg.isImmersiveCategoryEnabled(rawProfile.category())
            ? rawProfile
            : ImmersiveSceneProfile.NONE;

        Vec3 anchor = computeAnchorPoint(player, 1.0f, gatedProfile);
        ImmersiveCameraMath.ClearanceProbe probe = (azimuthOffsetDeg, targetPitchDeg, desiredDist) ->
            probeRayClearance(
                level,
                player,
                anchor,
                math.lockedReferenceYawDeg() + azimuthOffsetDeg,
                targetPitchDeg,
                desiredDist
            );

        math.step(
            dt,
            gatedProfile,
            currentScreen != null,
            player.getViewYRot(1.0f),
            player.getScale(),
            eligibility,
            cfg.immersiveCameraStyle(),
            cfg.immersiveTransitionSpeed(),
            cfg.immersiveFallbackStrategy(),
            cfg.immersivePlayerPoseEnabled(),
            reduced,
            probe
        );
    }

    /**
     * Invoked at {@code Camera.alignWithEntity(float)} tail to compute the smooth orbit pose from
     * vanilla's current-frame baseline camera without ever mutating {@code options.cameraType}.
     */
    public ImmersiveCameraMath.ComputedCameraPose computeFrameCameraPose(
        Minecraft mc,
        @Nullable Level level,
        @Nullable Entity entity,
        Vec3 basePosition,
        float baseYawDeg,
        float basePitchDeg,
        boolean baseDetached,
        float partialTick
    ) {
        if (!math.isCameraOverrideActive() || level == null || !(entity instanceof LocalPlayer player)) {
            lastComputedPose = ImmersiveCameraMath.ComputedCameraPose.PASSTHROUGH;
            return lastComputedPose;
        }

        Vec3 anchor = computeAnchorPoint(player, partialTick, math.activeProfile());
        float baseFov = mc != null && mc.options != null ? mc.options.fov().get() : 70f;
        float aspect = (mc != null && mc.getWindow() != null && mc.getWindow().getHeight() > 0)
            ? (float) mc.getWindow().getWidth() / (float) mc.getWindow().getHeight()
            : (16f / 9f);

        ImmersiveCameraMath.Vec3d blockFocus = lockedBlockFocus != null
            ? new ImmersiveCameraMath.Vec3d(lockedBlockFocus.x, lockedBlockFocus.y, lockedBlockFocus.z)
            : null;

        ImmersiveCameraMath.ComputedCameraPose computed = math.computeCameraPose(
            new ImmersiveCameraMath.Vec3d(basePosition.x, basePosition.y, basePosition.z),
            baseYawDeg,
            basePitchDeg,
            baseDetached,
            new ImmersiveCameraMath.Vec3d(anchor.x, anchor.y, anchor.z),
            blockFocus,
            baseFov,
            aspect,
            reducedMotionActive
        );

        if (computed.overrideActive() && computed.detached()) {
            // Final live safety clip on the exact interpolated position (including lateral truck)
            // so the camera near-plane never intersects any world block at any frame of the arc.
            Vec3 targetVec = new Vec3(computed.position().x(), computed.position().y(), computed.position().z());
            Vec3 clipped = clipPointFromAnchor(level, player, anchor, targetVec);
            computed = new ImmersiveCameraMath.ComputedCameraPose(
                true,
                new ImmersiveCameraMath.Vec3d(clipped.x, clipped.y, clipped.z),
                computed.yRotDeg(),
                computed.xRotDeg(),
                true,
                computed.suppressFirstPersonHands(),
                computed.suppressBlockOutline(),
                computed.fovDeltaDeg()
            );
        }
        lastComputedPose = computed;
        return computed;
    }

    private static @Nullable Vec3 captureLookedAtBlockFocus(Minecraft mc, LocalPlayer player) {
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            Vec3 center = Vec3.atCenterOf(blockHit.getBlockPos());
            if (center.distanceToSqr(player.position()) <= 36.0) {
                return center;
            }
        }
        return null;
    }

    private static Vec3 computeAnchorPoint(LocalPlayer player, float partialTick, ImmersiveSceneProfile profile) {
        double px = Mth.lerp(partialTick, player.xo, player.getX());
        double py = Mth.lerp(partialTick, player.yo, player.getY());
        double pz = Mth.lerp(partialTick, player.zo, player.getZ());
        float eyeH = player.getEyeHeight();
        float ratio = profile.isEnabledProfile() ? profile.lookHeightRatio() : 0.72f;
        return new Vec3(px, py + eyeH * ratio, pz);
    }

    /**
     * Sweeps an 8-corner box ({@code ±0.14} blocks) from {@code anchor} along the opposite of the
     * candidate camera forward vector, mirroring and tightening vanilla {@code Camera.getMaxZoom}.
     */
    private static float probeRayClearance(
        Level level,
        Entity entity,
        Vec3 anchor,
        float yawDeg,
        float pitchDeg,
        float maxDist
    ) {
        ImmersiveCameraMath.Vec3d fwd = ImmersiveCameraMath.forwardFromAngles(yawDeg, pitchDeg);
        Vec3 dirBack = new Vec3(-fwd.x(), -fwd.y(), -fwd.z());
        float safe = maxDist;
        for (int i = 0; i < 8; i++) {
            double ox = ((i & 1) * 2 - 1) * RAY_BOX_HALF_EXTENT;
            double oy = (((i >> 1) & 1) * 2 - 1) * RAY_BOX_HALF_EXTENT;
            double oz = (((i >> 2) & 1) * 2 - 1) * RAY_BOX_HALF_EXTENT;
            Vec3 start = anchor.add(ox, oy, oz);
            Vec3 end = start.add(dirBack.scale(safe));
            BlockHitResult hit = level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                entity
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                float dist = (float) hit.getLocation().distanceTo(start) - RAY_WALL_MARGIN;
                if (dist < safe) {
                    safe = Math.max(0f, dist);
                }
            }
        }
        return safe;
    }

    private static Vec3 clipPointFromAnchor(Level level, Entity entity, Vec3 anchor, Vec3 desired) {
        Vec3 delta = desired.subtract(anchor);
        double fullDist = delta.length();
        if (fullDist < 0.05) {
            return desired;
        }
        Vec3 dir = delta.scale(1.0 / fullDist);
        double safeDist = fullDist;
        for (int i = 0; i < 8; i++) {
            double ox = ((i & 1) * 2 - 1) * RAY_BOX_HALF_EXTENT;
            double oy = (((i >> 1) & 1) * 2 - 1) * RAY_BOX_HALF_EXTENT;
            double oz = (((i >> 2) & 1) * 2 - 1) * RAY_BOX_HALF_EXTENT;
            Vec3 start = anchor.add(ox, oy, oz);
            Vec3 end = start.add(dir.scale(safeDist));
            BlockHitResult hit = level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                entity
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                double hitDist = Math.max(0.0, hit.getLocation().distanceTo(start) - RAY_WALL_MARGIN);
                if (hitDist < safeDist) {
                    safeDist = hitDist;
                }
            }
        }
        return anchor.add(dir.scale(safeDist));
    }
}

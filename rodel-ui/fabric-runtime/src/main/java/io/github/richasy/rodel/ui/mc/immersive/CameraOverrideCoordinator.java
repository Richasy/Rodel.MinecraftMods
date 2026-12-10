package io.github.richasy.rodel.ui.mc.immersive;

import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.camera.CameraFrameInput;
import io.github.richasy.rodel.ui.mc.api.camera.CameraLease;
import io.github.richasy.rodel.ui.mc.api.camera.CameraProjection;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraExtension;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraFrame;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Single-source coordinator arbitrating exclusive external {@link ViewportCameraExtension} leases
 * and built-in {@link ImmersiveCameraController} camera overrides per render frame.
 */
public final class CameraOverrideCoordinator {
    private static final CameraOverrideCoordinator INSTANCE = new CameraOverrideCoordinator();
    private static final float ORTHO_CULL_MARGIN_BLOCKS = 16f;

    private final Object leaseLock = new Object();
    private final AtomicLong leaseCounter = new AtomicLong();
    private volatile @Nullable ActiveLease activeLease;
    private volatile @Nullable ViewportCameraFrame activeFrame;
    private volatile long lastProjectionSignature;

    private long lastUpdateNanos = System.nanoTime();
    private float frameDeltaSeconds = 0.016f;
    private boolean reducedMotionActive;
    private @Nullable ClientLevel lastLevel;
    private @Nullable LocalPlayer lastPlayer;

    private CameraOverrideCoordinator() {}

    public static CameraOverrideCoordinator get() {
        return INSTANCE;
    }

    public CameraLease acquire(String ownerId, ViewportCameraExtension extension) {
        Objects.requireNonNull(ownerId, "ownerId");
        if (ownerId.isBlank()) {
            throw new IllegalArgumentException("Camera lease ownerId must not be blank");
        }
        Objects.requireNonNull(extension, "extension");
        long token = leaseCounter.incrementAndGet();
        ActiveLease lease = new ActiveLease(token, ownerId, extension);
        synchronized (leaseLock) {
            activeLease = lease;
            activeFrame = null;
            lastProjectionSignature = 0L;
        }
        ImmersiveCameraController.get().resetImmediate();
        return lease;
    }

    public boolean hasActiveLease() {
        return activeLease != null;
    }

    public Optional<String> activeOwnerId() {
        ActiveLease lease = activeLease;
        return lease != null ? Optional.of(lease.ownerId) : Optional.empty();
    }

    public @Nullable ViewportCameraFrame activeFrame() {
        return activeFrame;
    }

    public boolean isExternalOverrideActive() {
        return activeFrame != null;
    }

    public boolean isOrthographicActive() {
        ViewportCameraFrame frame = activeFrame;
        return frame != null && frame.projection() instanceof CameraProjection.CenteredOrthographic;
    }

    public boolean shouldSuppressFirstPersonHands() {
        ViewportCameraFrame frame = activeFrame;
        if (frame != null) {
            return frame.suppressHands();
        }
        return ImmersiveCameraController.get().shouldSuppressFirstPersonHands();
    }

    public boolean shouldSuppressBlockOutline() {
        ViewportCameraFrame frame = activeFrame;
        if (frame != null) {
            return frame.suppressOutline();
        }
        return ImmersiveCameraController.get().shouldSuppressBlockOutline();
    }

    public boolean shouldSuppressViewEffects() {
        ViewportCameraFrame frame = activeFrame;
        return frame != null && frame.suppressViewEffects();
    }

    public boolean shouldSuppressInWorldHud() {
        ViewportCameraFrame frame = activeFrame;
        return frame != null && frame.suppressHud();
    }

    public long projectionSignature() {
        return lastProjectionSignature;
    }

    /**
     * Called at {@code GameRenderer.update(DeltaTracker)} head.
     */
    public void updateFrame(@Nullable Minecraft mc) {
        long now = System.nanoTime();
        frameDeltaSeconds = Math.max(0.001f, Math.min(0.05f, (now - lastUpdateNanos) / 1_000_000_000f));
        lastUpdateNanos = now;

        if (mc == null || mc.level == null || mc.player == null) {
            lastLevel = null;
            lastPlayer = null;
            synchronized (leaseLock) {
                activeFrame = null;
                lastProjectionSignature = 0L;
            }
            ImmersiveCameraController.get().onDisconnect();
            return;
        }

        if (mc.level != lastLevel || mc.player != lastPlayer) {
            lastLevel = mc.level;
            lastPlayer = mc.player;
            synchronized (leaseLock) {
                activeFrame = null;
                lastProjectionSignature = 0L;
            }
        }

        reducedMotionActive = RodelScreenHost.isHighContrast(mc)
            || Boolean.TRUE.equals(TokenHotReloader.poll().reducedMotion());

        if (activeLease != null) {
            if (ImmersiveCameraController.get().isCameraOverrideActive()) {
                ImmersiveCameraController.get().resetImmediate();
            }
        } else {
            synchronized (leaseLock) {
                activeFrame = null;
                lastProjectionSignature = 0L;
            }
            ImmersiveCameraController.get().updateFrame(mc);
        }
    }

    /**
     * Called once per frame at {@code Camera.alignWithEntity(float)} tail to resolve the active
     * external camera extension if one holds a lease.
     */
    public @Nullable ViewportCameraFrame resolveFrameForCamera(
        @Nullable Minecraft mc,
        double baseX,
        double baseY,
        double baseZ,
        float baseYawDeg,
        float basePitchDeg,
        boolean baseDetached,
        float depthFar,
        float partialTick
    ) {
        ActiveLease lease = activeLease;
        if (lease == null || mc == null || mc.level == null || mc.player == null) {
            synchronized (leaseLock) {
                activeFrame = null;
                lastProjectionSignature = 0L;
            }
            return null;
        }
        int viewportW = mc.getWindow() != null ? Math.max(1, mc.getWindow().getWidth()) : 1280;
        int viewportH = mc.getWindow() != null ? Math.max(1, mc.getWindow().getHeight()) : 720;
        float baseFov = mc.options != null ? mc.options.fov().get() : 70f;
        CameraFrameInput input = new CameraFrameInput(
            baseX,
            baseY,
            baseZ,
            baseYawDeg,
            basePitchDeg,
            baseDetached,
            baseFov,
            viewportW,
            viewportH,
            Math.max(64f, depthFar),
            partialTick,
            frameDeltaSeconds,
            reducedMotionActive
        );
        Optional<ViewportCameraFrame> resolved = lease.extension.resolve(input);
        ViewportCameraFrame frame = resolved != null ? resolved.orElse(null) : null;
        long signature = computeProjectionSignature(frame, viewportW, viewportH);
        // Re-verify lease identity after callback so self-closing or superseding leases never publish stale frames.
        synchronized (leaseLock) {
            if (activeLease != lease) {
                return null;
            }
            activeFrame = frame;
            lastProjectionSignature = signature;
            return frame;
        }
    }

    /**
     * Builds the CPU frustum culling projection matrix matching vanilla's standard (near, far) depth
     * convention while conservatively expanding lateral bounds so boundary chunks never pop.
     */
    public static Matrix4f buildOrthographicCullingMatrix(
        CameraProjection.CenteredOrthographic ortho,
        boolean zZeroToOne
    ) {
        float hw = ortho.halfWidth() + ORTHO_CULL_MARGIN_BLOCKS;
        float hh = ortho.halfHeight() + ORTHO_CULL_MARGIN_BLOCKS;
        // Include negative near plane so the camera's own section cube sits cleanly inside the frustum.
        float cullNear = -Math.max(32f, Math.max(hw, hh));
        float cullFar = Math.max(ortho.zFar(), 256f);
        return new Matrix4f().setOrtho(-hw, hw, -hh, hh, cullNear, cullFar, zZeroToOne);
    }

    /**
     * Builds the GPU rendering projection matrix obeying Minecraft 26.3's reversed-Z convention
     * ({@code zFar, zNear}) and device Z-range.
     */
    public static Matrix4f buildOrthographicRenderMatrix(
        CameraProjection.CenteredOrthographic ortho,
        boolean zZeroToOne
    ) {
        return new Matrix4f().setOrtho(
            -ortho.halfWidth(),
            ortho.halfWidth(),
            -ortho.halfHeight(),
            ortho.halfHeight(),
            ortho.zFar(),
            ortho.zNear(),
            zZeroToOne
        );
    }

    public void onWorldReset() {
        synchronized (leaseLock) {
            activeLease = null;
            activeFrame = null;
            lastProjectionSignature = 0L;
        }
        lastLevel = null;
        lastPlayer = null;
        ImmersiveCameraController.get().onDisconnect();
    }

    private static long computeProjectionSignature(
        @Nullable ViewportCameraFrame frame,
        int viewportW,
        int viewportH
    ) {
        if (frame == null) {
            return 0L;
        }
        long sig = 17L;
        sig = sig * 31L + viewportW;
        sig = sig * 31L + viewportH;
        CameraProjection proj = frame.projection();
        if (proj instanceof CameraProjection.CenteredOrthographic ortho) {
            sig = sig * 31L + 2L;
            sig = sig * 31L + Math.round(ortho.halfWidth() * 20f);
            sig = sig * 31L + Math.round(ortho.halfHeight() * 20f);
        } else if (proj instanceof CameraProjection.Perspective persp) {
            sig = sig * 31L + 1L;
            sig = sig * 31L + Math.round(persp.fovDeg() * 10f);
        }
        sig = sig * 31L + (frame.smartCull() ? 1L : 0L);
        return sig;
    }

    private final class ActiveLease implements CameraLease {
        private final long token;
        private final String ownerId;
        private final ViewportCameraExtension extension;

        private ActiveLease(long token, String ownerId, ViewportCameraExtension extension) {
            this.token = token;
            this.ownerId = ownerId;
            this.extension = extension;
        }

        @Override
        public String ownerId() {
            return ownerId;
        }

        @Override
        public boolean isActive() {
            ActiveLease current = activeLease;
            return current != null && current.token == token;
        }

        @Override
        public void close() {
            synchronized (leaseLock) {
                ActiveLease current = activeLease;
                if (current != null && current.token == token) {
                    activeLease = null;
                    activeFrame = null;
                    lastProjectionSignature = 0L;
                }
            }
        }
    }
}

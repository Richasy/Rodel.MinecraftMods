package io.github.richasy.rodel.ui.mc.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.richasy.rodel.ui.mc.api.camera.CameraProjection;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraFrame;
import io.github.richasy.rodel.ui.mc.immersive.CameraOverrideCoordinator;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraMath;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Engine-level {@link Camera} hook applying Rodel's smooth third-person orbit, external viewport
 * camera leases, portrait FOV tightening, and render-state detachment flag without ever mutating
 * {@code options.cameraType}.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Level level;

    @Shadow
    private Entity entity;

    @Shadow
    private Vec3 position;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    private boolean detached;

    @Shadow
    private float depthFar;

    @Shadow
    @Final
    private Matrix4f cachedViewRotMatrix;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract Matrix4f getViewRotationMatrix(Matrix4f out);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void rodelRuntime$applyImmersiveCamera(float partialTick, CallbackInfo ci) {
        ViewportCameraFrame external = CameraOverrideCoordinator.get().resolveFrameForCamera(
            this.minecraft,
            this.position.x,
            this.position.y,
            this.position.z,
            this.yRot,
            this.xRot,
            this.detached,
            this.depthFar,
            partialTick
        );
        if (external != null) {
            this.detached = external.detached();
            setRotation(external.pose().yawDeg(), external.pose().pitchDeg());
            setPosition(new Vec3(external.pose().x(), external.pose().y(), external.pose().z()));
            return;
        }
        ImmersiveCameraMath.ComputedCameraPose pose = ImmersiveCameraController.get().computeFrameCameraPose(
            this.minecraft,
            this.level,
            this.entity,
            this.position,
            this.yRot,
            this.xRot,
            this.detached,
            partialTick
        );
        if (!pose.overrideActive()) {
            return;
        }
        this.detached = pose.detached();
        setRotation(pose.yRotDeg(), pose.xRotDeg());
        setPosition(new Vec3(pose.position().x(), pose.position().y(), pose.position().z()));
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void rodelRuntime$applyImmersiveFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        ViewportCameraFrame external = CameraOverrideCoordinator.get().activeFrame();
        if (external != null) {
            if (external.projection() instanceof CameraProjection.Perspective persp) {
                cir.setReturnValue(persp.fovDeg());
            }
            return;
        }
        float delta = ImmersiveCameraController.get().activeFovDeltaDeg();
        if (Math.abs(delta) > 0.01f) {
            float base = cir.getReturnValueF();
            cir.setReturnValue(Math.max(30f, Math.min(115f, base + delta)));
        }
    }

    @Inject(method = "createCullFrustum", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$applyExternalCullingFrustum(CallbackInfoReturnable<Frustum> cir) {
        ViewportCameraFrame external = CameraOverrideCoordinator.get().activeFrame();
        if (external != null && external.projection() instanceof CameraProjection.CenteredOrthographic ortho) {
            Matrix4f viewRot = getViewRotationMatrix(this.cachedViewRotMatrix);
            Matrix4f cullProj = CameraOverrideCoordinator.buildOrthographicCullingMatrix(ortho, false);
            Frustum frustum = new Frustum(viewRot, cullProj);
            frustum.prepare(this.position.x(), this.position.y(), this.position.z());
            cir.setReturnValue(frustum);
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void rodelRuntime$syncCameraRenderState(
        CameraRenderState renderState,
        DeltaTracker deltaTracker,
        CallbackInfo ci
    ) {
        ViewportCameraFrame external = CameraOverrideCoordinator.get().activeFrame();
        if (external != null) {
            renderState.isFirstPerson = !external.detached();
            renderState.smartCull = external.smartCull();
            if (external.projection() instanceof CameraProjection.CenteredOrthographic ortho) {
                boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
                renderState.projectionMatrix.set(
                    CameraOverrideCoordinator.buildOrthographicRenderMatrix(ortho, zZeroToOne)
                );
            }
            return;
        }
        if (ImmersiveCameraController.get().isDetachedByImmersive()) {
            renderState.isFirstPerson = false;
        }
    }

    @Inject(method = "reset", at = @At("TAIL"))
    private void rodelRuntime$onCameraReset(CallbackInfo ci) {
        CameraOverrideCoordinator.get().onWorldReset();
    }
}

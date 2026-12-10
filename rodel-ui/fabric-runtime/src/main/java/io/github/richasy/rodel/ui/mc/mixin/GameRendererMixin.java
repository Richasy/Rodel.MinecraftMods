package io.github.richasy.rodel.ui.mc.mixin;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.mc.immersive.CameraOverrideCoordinator;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Engine-level {@link GameRenderer} hook driving per-frame immersive camera state machine updates,
 * external viewport camera leases, suppressing first-person floating hands when detached, hiding
 * block wireframes during staging, and resetting state cleanly on world teardown.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "update", at = @At("HEAD"))
    private void rodelRuntime$updateImmersiveCamera(DeltaTracker deltaTracker, CallbackInfo ci) {
        CameraOverrideCoordinator.get().updateFrame(this.minecraft);
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressBobHurt(CameraRenderState cameraRenderState, PoseStack poseStack, CallbackInfo ci) {
        if (CameraOverrideCoordinator.get().shouldSuppressViewEffects()) {
            ci.cancel();
        }
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressBobView(CameraRenderState cameraRenderState, PoseStack poseStack, CallbackInfo ci) {
        if (CameraOverrideCoordinator.get().shouldSuppressViewEffects()) {
            ci.cancel();
        }
    }

    @Redirect(
        method = "renderLevel",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setProjectionMatrix(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/ProjectionType;)V"
        )
    )
    private void rodelRuntime$applyLevelProjectionType(GpuBufferSlice slice, ProjectionType projectionType) {
        ProjectionType effective = CameraOverrideCoordinator.get().isOrthographicActive()
            ? ProjectionType.ORTHOGRAPHIC
            : projectionType;
        RenderSystem.setProjectionMatrix(slice, effective);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressHandsWhileDetached(
        CameraRenderState cameraRenderState,
        PlayerRenderState playerRenderState,
        GpuTextureView depthView,
        CallbackInfo ci
    ) {
        if (CameraOverrideCoordinator.get().shouldSuppressFirstPersonHands()) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressBlockOutlineDuringImmersive(CallbackInfoReturnable<Boolean> cir) {
        if (CameraOverrideCoordinator.get().shouldSuppressBlockOutline()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "resetData", at = @At("TAIL"))
    private void rodelRuntime$resetImmersiveOnTeardown(CallbackInfo ci) {
        CameraOverrideCoordinator.get().onWorldReset();
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Engine-level {@link GameRenderer} hook driving per-frame immersive camera state machine updates,
 * suppressing first-person floating hands when detached, hiding block wireframes during immersive
 * staging, and resetting state cleanly on world teardown.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "update", at = @At("HEAD"))
    private void rodelRuntime$updateImmersiveCamera(DeltaTracker deltaTracker, CallbackInfo ci) {
        ImmersiveCameraController.get().updateFrame(this.minecraft);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressHandsWhileDetached(
        CameraRenderState cameraRenderState,
        PlayerRenderState playerRenderState,
        GpuTextureView depthView,
        CallbackInfo ci
    ) {
        if (ImmersiveCameraController.get().shouldSuppressFirstPersonHands()) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressBlockOutlineDuringImmersive(CallbackInfoReturnable<Boolean> cir) {
        if (ImmersiveCameraController.get().shouldSuppressBlockOutline()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "resetData", at = @At("TAIL"))
    private void rodelRuntime$resetImmersiveOnTeardown(CallbackInfo ci) {
        ImmersiveCameraController.get().onDisconnect();
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.immersive.CameraOverrideCoordinator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses the vanilla in-world HUD (crosshair, hotbar, overlays) while an external
 * {@link io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraExtension} lease requests HUD
 * suppression. Restores immediately once the lease closes.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$suppressHudDuringExternalCamera(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (CameraOverrideCoordinator.get().shouldSuppressInWorldHud()) {
            ci.cancel();
        }
    }
}

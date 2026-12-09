package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.hud.RodelHudBatch2Controller;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts {@link ToastManager#extractRenderState} to render Minecraft 26.3's 6 built-in toast
 * families with Rodel's frosted architectural cards while keeping {@code ToastManager.update()}
 * and third-party modded {@code Toast} subclasses untouched.
 */
@Mixin(ToastManager.class)
public abstract class ToastManagerMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractToasts(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (RodelHudBatch2Controller.get().renderToasts((ToastManager) (Object) this, graphics)) {
            ci.cancel();
        }
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.hud.RodelDebugHudController;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts Minecraft 26.3's {@link DebugScreenOverlay#extractRenderState} pass (which runs inside
 * {@code Gui.extractRenderState} outside {@code VanillaHudElements}) to render Rodel's grouped
 * architectural F3 cards, compact {@code ALWAYS_ON} MiniHUD strip, 5 real-time performance charts,
 * and {@code F3+4} Lightmap telemetry card.
 */
@Mixin(value = DebugScreenOverlay.class, priority = 900)
public abstract class DebugScreenOverlayMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractDebugOverlay(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (RodelDebugHudController.get().renderDebugOverlay((DebugScreenOverlay) (Object) this, graphics)) {
            ci.cancel();
        }
    }
}

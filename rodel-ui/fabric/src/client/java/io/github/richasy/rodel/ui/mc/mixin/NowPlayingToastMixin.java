package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.hud.RodelHudBatch2Controller;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes static PauseScreen {@link NowPlayingToast#extractToast} rendering through Rodel's frosted
 * Now Playing pill so PauseScreen and live gameplay stay visually unified.
 */
@Mixin(NowPlayingToast.class)
public abstract class NowPlayingToastMixin {
    @Inject(method = "extractToast", at = @At("HEAD"), cancellable = true)
    private static void rodelUi$extractPauseNowPlaying(
        GuiGraphicsExtractor graphics,
        Font font,
        CallbackInfo ci
    ) {
        if (RodelHudBatch2Controller.get().renderPauseNowPlayingToast(graphics)) {
            ci.cancel();
        }
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Panorama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla's dirt/oak panorama globally across all menu sub-screens and exit progress
 * screens when our 4K stylized backdrop is enabled, preventing any vanilla panorama flash on exit
 * or when navigating into Worlds / Multiplayer / Options / Mods.
 */
@Mixin(Panorama.class)
public abstract class PanoramaMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void rodelUi$replacePanoramaWithStylizedBackdrop(
        GuiGraphicsExtractor graphics,
        int width,
        int height,
        CallbackInfo ci
    ) {
        Minecraft mc = Minecraft.getInstance();
        boolean highContrast = mc != null && mc.options != null && mc.options.highContrast().get();
        if (!highContrast && RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
            StylizedBackdropRenderer.requestFramePreserveMotion();
            ci.cancel();
        }
    }
}

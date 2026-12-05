package io.github.richasy.seemore.fabric.mixin;

import io.github.richasy.seemore.fabric.SeeMoreClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Appends a concise single-line SeeMore Vulkan telemetry readout to Minecraft's F3 debug overlay.
 */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    @Inject(method = "extractLines", at = @At("HEAD"))
    private void seemore$appendDebugTelemetry(
            GuiGraphicsExtractor graphics, List<String> lines, boolean left, int screenWidth, CallbackInfo ci) {
        if (left && !lines.isEmpty()) {
            String summary = SeeMoreClient.formatDebugSummary();
            if (summary != null) {
                lines.add(summary);
            }
        }
    }
}

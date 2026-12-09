package io.github.richasy.seemore.fabric.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.richasy.seemore.fabric.SeeMoreClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Appends a concise single-line SeeMore Vulkan telemetry readout to Minecraft's F3 debug overlay.
 */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    @Inject(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;",
                    ordinal = 0))
    private void seemore$appendDebugTelemetry(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci,
            @Local DebugScreenDisplayer displayer) {
        String summary = SeeMoreClient.formatDebugSummary();
        if (summary != null) {
            displayer.addToGroup(DebugGroups.CHUNK_RENDERING, summary);
        }
    }
}

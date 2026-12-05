package io.github.richasy.seemore.fabric.mixin;

import io.github.richasy.seemore.fabric.SeeMoreClient;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends Minecraft's vanilla chunk-border render-distance fog out to SeeMore's active LOD horizon
 * while preserving all environmental fog (water, lava, blindness, cave darkness, rain, Nether).
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void seemore$extendRenderDistanceFog(
            Camera camera,
            int renderDistanceChunks,
            DeltaTracker deltaTracker,
            float darkenWorldAmount,
            ClientLevel level,
            CallbackInfoReturnable<FogData> cir) {
        if (!SeeMoreClient.isRenderingActive() || SeeMoreVulkanBridge.activeGpuSectionCount() <= 0) {
            return;
        }
        FogData fogData = cir.getReturnValue();
        if (fogData == null) {
            return;
        }
        float lodDist = SeeMoreClient.config().lodRenderDistanceBlocks();
        fogData.renderDistanceStart = Math.max(fogData.renderDistanceStart, lodDist * 0.65f);
        fogData.renderDistanceEnd = Math.max(fogData.renderDistanceEnd, lodDist * 0.98f);
    }
}

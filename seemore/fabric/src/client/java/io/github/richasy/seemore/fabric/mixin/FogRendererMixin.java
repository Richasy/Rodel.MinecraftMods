package io.github.richasy.seemore.fabric.mixin;

import io.github.richasy.seemore.fabric.SeeMoreClient;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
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
            boolean improvedFog,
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

        // Align clear-air overworld atmospheric fog with SeeMore's distant horizon so vanilla
        // terrain does not turn hazy at RD=12 right in front of crisp LOD terrain, while still
        // preserving water, lava, powder snow, blindness, boss, Nether, and dense rain fog.
        FogType fluid = camera.getFogType();
        boolean clearAir = fluid == FogType.NONE || fluid == FogType.ATMOSPHERIC;
        if (clearAir && fogData.environmentalEnd >= 120.0f && level != null && level.dimensionType().hasSkyLight()) {
            fogData.environmentalStart = Math.max(fogData.environmentalStart, lodDist * 0.55f);
            fogData.environmentalEnd = Math.max(fogData.environmentalEnd, lodDist * 0.98f);
        }
    }
}

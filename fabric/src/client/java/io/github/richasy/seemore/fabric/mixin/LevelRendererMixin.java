package io.github.richasy.seemore.fabric.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.fabric.SeeMoreClient;
import io.github.richasy.seemore.fabric.config.SeeMoreConfig;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import io.github.richasy.seemore.vulkan.render.FrameRenderParams;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Injects SeeMore's pure-Vulkan Dynamic Rendering LOD pass into Minecraft 26.3's main level pass
 * strictly after vanilla solid terrain ({@code executeSolid}) and strictly before classic
 * transparency (clouds, translucent water, weather, particles) or OIT compositing.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    @Final
    private LevelTargetBundle targets;

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Shadow
    @Final
    private OptionsRenderState optionsRenderState;

    @Shadow
    protected abstract void executeClassicTransparency(
            ChunkSectionsToRender chunks, FeatureRenderDispatcher.PreparedFrame preparedFrame, RenderPass pass);

    @Unique
    private boolean seemore$renderedLodInMainPass;

    @Inject(method = "lambda$addMainPass$0", at = @At("HEAD"))
    private void seemore$resetMainPassFlag(CallbackInfo ci) {
        this.seemore$renderedLodInMainPass = false;
    }

    @Redirect(
            method = "lambda$addMainPass$0",
            at = @At(
                    value = "INVOKE",
                    target =
                            "Lnet/minecraft/client/renderer/LevelRenderer;executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void seemore$renderLodBeforeClassicTransparency(
            LevelRenderer instance,
            ChunkSectionsToRender chunks,
            FeatureRenderDispatcher.PreparedFrame preparedFrame,
            RenderPass solidPass) {
        if (!SeeMoreClient.isRenderingActive()) {
            this.executeClassicTransparency(chunks, preparedFrame, solidPass);
            return;
        }
        // Close solid pass so MainTarget color+depth are finalized before SeeMore composites LODs.
        // FrontendRenderPass.close() is idempotent when the enclosing try-with-resources exits.
        solidPass.close();
        this.seemore$renderedLodInMainPass = true;
        this.seemore$renderLodPass();

        RenderTarget mainTarget = this.targets.main != null ? this.targets.main.get() : null;
        if (mainTarget == null) {
            return;
        }
        try (RenderPass transPass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(
                        () -> "SeeMore-ClassicTransparency",
                        mainTarget.getColorTextureView(),
                        Optional.empty(),
                        mainTarget.getDepthTextureView(),
                        OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(transPass);
            this.executeClassicTransparency(chunks, preparedFrame, transPass);
        }
    }

    @Inject(
            method = "lambda$addMainPass$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/renderpearl/api/commands/RenderPass;close()V",
                    ordinal = 0,
                    shift = At.Shift.AFTER))
    private void seemore$afterMainRenderPass(CallbackInfo ci) {
        if (!this.seemore$renderedLodInMainPass) {
            this.seemore$renderLodPass();
        }
    }

    @Unique
    private void seemore$renderLodPass() {
        if (!SeeMoreClient.isRenderingActive()) {
            return;
        }
        MaterialPalette palette = SeeMoreClient.ingestion().activePalette();
        if (palette == null || this.targets.main == null) {
            return;
        }
        RenderTarget mainTarget = this.targets.main.get();
        if (mainTarget == null) {
            return;
        }
        GpuTextureView colorViewRaw = mainTarget.getColorTextureView();
        GpuTextureView depthViewRaw = mainTarget.getDepthTextureView();
        if (!(colorViewRaw instanceof VulkanGpuTextureView colorView)
                || !(depthViewRaw instanceof VulkanGpuTextureView depthView)) {
            return;
        }
        CameraRenderState cam = this.levelRenderState.cameraRenderState;
        if (cam == null || !cam.initialized || cam.pos == null || cam.viewRotationMatrix == null) {
            return;
        }

        SeeMoreConfig cfg = SeeMoreClient.config();
        float m11 = cam.projectionMatrix != null ? cam.projectionMatrix.m11() : 0.0f;
        float fovYRadians =
                m11 > 1.0e-4f ? (float) (2.0 * Math.atan(1.0 / m11)) : (float) Math.toRadians(70.0);
        float vanillaNear = 0.05f;
        float vanillaFar = Math.max(32.0f, cam.depthFar);

        int effectiveRdChunks = Math.max(2, this.optionsRenderState.renderDistance);
        float vanillaRdBlocks = effectiveRdChunks * 16.0f;

        float fadeStart;
        float fadeEnd;
        if (cfg.overrideVanillaFadeEndBlocks() >= 0.0f && cfg.overrideVanillaFadeStartBlocks() >= 0.0f) {
            fadeStart = cfg.overrideVanillaFadeStartBlocks();
            fadeEnd = cfg.overrideVanillaFadeEndBlocks();
        } else {
            fadeEnd = Math.max(16.0f, vanillaRdBlocks - 10.0f);
            fadeStart = Math.max(8.0f, fadeEnd - Math.min(cfg.fadeMarginBlocks(), vanillaRdBlocks * 0.4f));
        }

        FogData fog = cam.fogData;
        Vector4f fogCol = fog != null && fog.color != null ? fog.color : new Vector4f(0.75f, 0.85f, 1.0f, 1.0f);
        float envStart = fog != null ? fog.environmentalStart : 64.0f;
        float envEnd = fog != null ? fog.environmentalEnd : 2048.0f;
        float rdStart = fog != null ? fog.renderDistanceStart : vanillaRdBlocks * 0.8f;
        float rdEnd = fog != null ? fog.renderDistanceEnd : vanillaRdBlocks;

        float skyBrightness = resolveSkyBrightness(cam.pos);
        float timeSeconds = (this.levelRenderState.gameTime + this.levelRenderState.worldPartialTicks) * 0.05f;
        var localPlayer = Minecraft.getInstance().player;
        double vanillaCenterX = localPlayer != null ? localPlayer.getX() : cam.pos.x;
        double vanillaCenterZ = localPlayer != null ? localPlayer.getZ() : cam.pos.z;

        FrameRenderParams params = new FrameRenderParams(
                colorView.texture().vkImage(),
                colorView.vkImageView(),
                depthView.texture().vkImage(),
                depthView.vkImageView(),
                mainTarget.width,
                mainTarget.height,
                cam.pos.x,
                cam.pos.y,
                cam.pos.z,
                vanillaCenterX,
                vanillaCenterZ,
                cam.viewRotationMatrix,
                fovYRadians,
                vanillaNear,
                vanillaFar,
                fadeStart,
                fadeEnd,
                cfg.lodRenderDistanceBlocks(),
                cfg.baseLodSplitDistanceBlocks(),
                fogCol.x,
                fogCol.y,
                fogCol.z,
                fogCol.w,
                envStart,
                envEnd,
                rdStart,
                rdEnd,
                skyBrightness,
                timeSeconds,
                cfg.hizOcclusionEnabled(),
                cfg.meshShaderEnabled());

        SeeMoreVulkanBridge.renderLodPass(params, palette);
    }

    private static float resolveSkyBrightness(Vec3 camPos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return 1.0f;
        }
        try {
            Float factor = level.environmentAttributes().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, camPos);
            return factor != null ? Math.max(0.15f, Math.min(1.0f, factor)) : 1.0f;
        } catch (Throwable ignored) {
            return 1.0f;
        }
    }
}

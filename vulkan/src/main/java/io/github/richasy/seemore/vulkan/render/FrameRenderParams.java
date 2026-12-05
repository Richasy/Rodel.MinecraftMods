package io.github.richasy.seemore.vulkan.render;

import org.joml.Matrix4fc;

/**
 * Per-frame camera, render-target, and atmospheric fog parameters passed from Minecraft 26.3 into
 * {@link SeeMoreVulkanRenderer}.
 */
public record FrameRenderParams(
        long mainColorImage,
        long mainColorView,
        long mainDepthImage,
        long mainDepthView,
        int viewportWidth,
        int viewportHeight,
        double cameraX,
        double cameraY,
        double cameraZ,
        double vanillaCenterX,
        double vanillaCenterZ,
        Matrix4fc viewRotationMatrix,
        float fovYRadians,
        float vanillaNear,
        float vanillaFar,
        float vanillaFadeStartBlocks,
        float vanillaFadeEndBlocks,
        float maxLodDistanceBlocks,
        float baseLodSplitDistanceBlocks,
        float fogR,
        float fogG,
        float fogB,
        float fogA,
        float fogEnvStart,
        float fogEnvEnd,
        float fogRdStart,
        float fogRdEnd,
        float skyBrightness,
        float timeSeconds,
        float sunDirX,
        float sunDirY,
        float sunDirZ,
        boolean shaderPackActive,
        boolean hizOcclusionEnabled,
        boolean meshShaderEnabled) {
}

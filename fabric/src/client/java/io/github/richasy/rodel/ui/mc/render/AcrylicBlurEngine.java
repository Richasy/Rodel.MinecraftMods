package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.Optional;

/**
 * RenderPearl Vulkan Dual-Kawase offscreen backdrop blur engine.
 * Captures the live 3D Panorama/world after {@code CubeMap.render} and before 2D GUI draws,
 * producing a silky frosted-glass backdrop texture sampled exclusively by Acrylic panels.
 */
public final class AcrylicBlurEngine {
    private static volatile boolean requestedThisFrame;
    private static int cachedWidth;
    private static int cachedHeight;

    private static GpuTexture halfTexA;
    private static GpuTextureView halfViewA;
    private static GpuTexture quarterTex;
    private static GpuTextureView quarterView;
    private static GpuTexture halfTexB;
    private static GpuTextureView halfViewB;

    private AcrylicBlurEngine() {}

    public static void markRequestedThisFrame() {
        requestedThisFrame = true;
    }

    public static GpuTextureView blurredBackdropView() {
        return (halfViewB != null && !halfViewB.isClosed()) ? halfViewB : null;
    }

    public static int sourceWidth() {
        return cachedWidth;
    }

    public static int sourceHeight() {
        return cachedHeight;
    }

    /**
     * Executed from {@code GuiRendererMixin} immediately after Panorama rendering and before 2D GUI draws.
     */
    public static void captureAndBlurBackdrop() {
        if (!requestedThisFrame) {
            return;
        }
        requestedThisFrame = false;
        if (!RodelPipelines.blurAvailable()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        var mainTarget = mc.gameRenderer != null ? mc.gameRenderer.mainRenderTarget() : null;
        if (mainTarget == null) {
            return;
        }
        GpuTexture srcTex = mainTarget.getColorTexture();
        GpuTextureView srcView = mainTarget.getColorTextureView();
        if (srcTex == null || srcView == null || srcTex.isClosed()) {
            return;
        }
        int w = srcTex.getWidth(0);
        int h = srcTex.getHeight(0);
        if (w < 8 || h < 8) {
            return;
        }

        ensureTargets(w, h);
        if (halfViewB == null || quarterView == null || halfViewA == null) {
            return;
        }

        CompiledRenderPipeline kawase = RenderSystem.getCompiledPipelineNullable(RodelPipelines.KAWASE_BLUR);
        if (kawase == null) {
            return;
        }

        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        int hw = Math.max(2, w / 2);
        int hh = Math.max(2, h / 2);
        int qw = Math.max(2, w / 4);
        int qh = Math.max(2, h / 4);

        // Pass 1: Downsample Full -> 1/2
        runKawasePass(encoder, kawase, srcView, linear, halfViewA, w, h, 1.5f, 0f);
        // Pass 2: Downsample 1/2 -> 1/4
        runKawasePass(encoder, kawase, halfViewA, linear, quarterView, hw, hh, 2.25f, 0f);
        // Pass 3: Upsample 1/4 -> 1/2 (silky Dual-Kawase frosted glass output)
        runKawasePass(encoder, kawase, quarterView, linear, halfViewB, qw, qh, 2.0f, 1f);
    }

    private static void runKawasePass(
        CommandEncoder encoder,
        CompiledRenderPipeline pipeline,
        GpuTextureView inputView,
        GpuSampler sampler,
        GpuTextureView outputView,
        int srcW,
        int srcH,
        float offset,
        float mode
    ) {
        GpuBufferSlice ubo;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer buf = stack.malloc(16);
            buf.putFloat(1f / srcW);
            buf.putFloat(1f / srcH);
            buf.putFloat(offset);
            buf.putFloat(mode);
            buf.flip();
            ubo = encoder.transientMemory().uploadStaging(buf, 256L, GpuBuffer.USAGE_UNIFORM);
        }
        try (RenderPass pass = encoder.createRenderPass(() -> "rodel_kawase_blur", outputView, Optional.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("InSampler", inputView, sampler);
            pass.setUniform("KawaseParams", ubo);
            pass.draw(3, 1, 0, 0);
        }
    }

    private static void ensureTargets(int w, int h) {
        if (w == cachedWidth && h == cachedHeight && halfViewB != null && !halfViewB.isClosed()) {
            return;
        }
        releaseTargets();
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }
        int hw = Math.max(2, w / 2);
        int hh = Math.max(2, h / 2);
        int qw = Math.max(2, w / 4);
        int qh = Math.max(2, h / 4);
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;

        halfTexA = device.createTexture("rodel_blur_half_a", usage, GpuFormat.RGBA8_UNORM, hw, hh, 1, 1);
        halfViewA = device.createTextureView(halfTexA);
        quarterTex = device.createTexture("rodel_blur_quarter", usage, GpuFormat.RGBA8_UNORM, qw, qh, 1, 1);
        quarterView = device.createTextureView(quarterTex);
        halfTexB = device.createTexture("rodel_blur_half_b", usage, GpuFormat.RGBA8_UNORM, hw, hh, 1, 1);
        halfViewB = device.createTextureView(halfTexB);

        cachedWidth = w;
        cachedHeight = h;
    }

    public static void releaseTargets() {
        closeQuietly(halfViewA);
        closeQuietly(halfTexA);
        closeQuietly(quarterView);
        closeQuietly(quarterTex);
        closeQuietly(halfViewB);
        closeQuietly(halfTexB);
        halfViewA = null;
        halfTexA = null;
        quarterView = null;
        quarterTex = null;
        halfViewB = null;
        halfTexB = null;
        cachedWidth = 0;
        cachedHeight = 0;
    }

    private static void closeQuietly(AutoCloseable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Exception ignored) {
                // Safe cleanup.
            }
        }
    }
}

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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * RenderPearl Vulkan Dual-Kawase offscreen backdrop blur engine.
 * Captures the live 3D Panorama/world after {@code CubeMap.render} and before 2D GUI draws,
 * producing a silky frosted-glass backdrop texture sampled exclusively by Acrylic panels.
 */
public final class AcrylicBlurEngine {
    private static volatile boolean requestedThisFrame;
    private static volatile boolean progressiveRequested;
    private static float reqStyleMode = 1f;
    private static float reqCurtainProgress = 1f;
    private static boolean reqLightTheme;
    private static float reqTime;
    private static int reqTintArgb = 0x7A090F17;

    private static int cachedWidth;
    private static int cachedHeight;

    private static GpuTexture halfTexA;
    private static GpuTextureView halfViewA;
    private static GpuTexture quarterTexA;
    private static GpuTextureView quarterViewA;
    private static GpuTexture eighthTex;
    private static GpuTextureView eighthView;
    private static GpuTexture quarterTexB;
    private static GpuTextureView quarterViewB;
    private static GpuTexture halfTexB;
    private static GpuTextureView halfViewB;
    private static GpuTexture progressiveTex;
    private static GpuTextureView progressiveView;

    /**
     * Targets retired on resize are kept alive through the active frame so any already-queued
     * {@link AcrylicRenderState} or {@link ProgressiveVeilRenderState} draws remain valid,
     * then deterministically closed at the start of the next frame (and unconditionally on shutdown).
     */
    private static final List<GpuTextureView> retiredViews = new ArrayList<>();
    private static final List<GpuTexture> retiredTextures = new ArrayList<>();

    private static volatile boolean registeredInGpuRegistry;

    private AcrylicBlurEngine() {}

    private static void ensureRegistered() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_acrylic_blur", 20, AcrylicBlurEngine::captureAndBlurBackdrop);
            GpuResourceRegistry.registerCloseable(AcrylicBlurEngine::close);
        }
    }

    public static void markRequestedThisFrame() {
        ensureRegistered();
        requestedThisFrame = true;
    }

    public static void requestProgressiveVeil(
        float styleMode,
        float curtainProgress,
        boolean lightTheme,
        float timeSeconds,
        int tintArgb
    ) {
        ensureRegistered();
        reqStyleMode = styleMode;
        reqCurtainProgress = curtainProgress;
        reqLightTheme = lightTheme;
        reqTime = timeSeconds;
        reqTintArgb = tintArgb;
        progressiveRequested = true;
        requestedThisFrame = true;
    }

    public static GpuTextureView blurredBackdropView() {
        return (halfViewB != null && !halfViewB.isClosed()) ? halfViewB : null;
    }

    public static GpuTextureView progressiveVeilView() {
        return (progressiveView != null && !progressiveView.isClosed()) ? progressiveView : null;
    }

    public static int sourceWidth() {
        return cachedWidth;
    }

    public static int sourceHeight() {
        return cachedHeight;
    }

    /**
     * Executed from {@code GuiRendererMixin} immediately after Panorama/StylizedBackdrop rendering
     * and before 2D GUI draws. Builds a 4-level Dual-Kawase blur pyramid (0px -> 4px -> 12px -> 30px)
     * and optionally composites the progressive variable-radius side blur veil at full resolution.
     */
    public static void captureAndBlurBackdrop() {
        // Drain targets retired during a previous frame's resize before evaluating this frame's work.
        drainRetiredTargets();
        if (!requestedThisFrame) {
            return;
        }
        boolean runProgressive = progressiveRequested;
        requestedThisFrame = false;
        progressiveRequested = false;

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
        if (halfViewB == null || quarterViewA == null || halfViewA == null || eighthView == null || quarterViewB == null) {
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
        int ew = Math.max(2, w / 8);
        int eh = Math.max(2, h / 8);

        // Level 1 (~4px): Downsample Full -> 1/2
        runKawasePass(encoder, kawase, srcView, linear, halfViewA, w, h, 1.4f, 0f);
        // Level 2 (~12px): Downsample 1/2 -> 1/4
        runKawasePass(encoder, kawase, halfViewA, linear, quarterViewA, hw, hh, 2.0f, 0f);
        // Level 3 (~30px deep frost): Downsample 1/4 -> 1/8, then smooth tent upsample 1/8 -> 1/4 -> 1/2
        runKawasePass(encoder, kawase, quarterViewA, linear, eighthView, qw, qh, 2.25f, 0f);
        runKawasePass(encoder, kawase, eighthView, linear, quarterViewB, ew, eh, 2.0f, 1f);
        runKawasePass(encoder, kawase, quarterViewB, linear, halfViewB, qw, qh, 1.8f, 1f);

        if (runProgressive && progressiveView != null && RodelPipelines.progressiveBlurAvailable()) {
            CompiledRenderPipeline progPipe = RenderSystem.getCompiledPipelineNullable(RodelPipelines.PROGRESSIVE_BLUR);
            if (progPipe != null) {
                runProgressivePass(encoder, progPipe, srcView, halfViewA, quarterViewA, halfViewB, linear, progressiveView);
            }
        }
    }

    private static void runProgressivePass(
        CommandEncoder encoder,
        CompiledRenderPipeline pipeline,
        GpuTextureView blur0,
        GpuTextureView blur1,
        GpuTextureView blur2,
        GpuTextureView blur3,
        GpuSampler sampler,
        GpuTextureView outputView
    ) {
        float tr = ((reqTintArgb >>> 16) & 0xFF) / 255f;
        float tg = ((reqTintArgb >>> 8) & 0xFF) / 255f;
        float tb = (reqTintArgb & 0xFF) / 255f;
        float maxTint = Math.min(0.68f, (((reqTintArgb >>> 24) & 0xFF) / 255f) * 0.72f);

        GpuBufferSlice ubo;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer buf = stack.malloc(32); // 2 x vec4
            buf.putFloat(reqStyleMode);
            buf.putFloat(reqCurtainProgress);
            buf.putFloat(reqLightTheme ? 1f : 0f);
            buf.putFloat(reqTime);
            buf.putFloat(tr);
            buf.putFloat(tg);
            buf.putFloat(tb);
            buf.putFloat(maxTint);
            buf.flip();
            ubo = encoder.transientMemory().uploadStaging(buf, 256L, GpuBuffer.USAGE_UNIFORM);
        }

        try (RenderPass pass = encoder.createRenderPass(() -> "rodel_progressive_blur", outputView, Optional.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("Blur0", blur0, sampler);
            pass.setUniform("Blur1", blur1, sampler);
            pass.setUniform("Blur2", blur2, sampler);
            pass.setUniform("Blur3", blur3, sampler);
            pass.setUniform("ProgressiveParams", ubo);
            pass.draw(3, 1, 0, 0);
        }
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
        retireActiveTargets();
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }
        int hw = Math.max(2, w / 2);
        int hh = Math.max(2, h / 2);
        int qw = Math.max(2, w / 4);
        int qh = Math.max(2, h / 4);
        int ew = Math.max(2, w / 8);
        int eh = Math.max(2, h / 8);
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;

        halfTexA = device.createTexture("rodel_blur_half_a", usage, GpuFormat.RGBA8_UNORM, hw, hh, 1, 1);
        halfViewA = device.createTextureView(halfTexA);
        quarterTexA = device.createTexture("rodel_blur_quarter_a", usage, GpuFormat.RGBA8_UNORM, qw, qh, 1, 1);
        quarterViewA = device.createTextureView(quarterTexA);
        eighthTex = device.createTexture("rodel_blur_eighth", usage, GpuFormat.RGBA8_UNORM, ew, eh, 1, 1);
        eighthView = device.createTextureView(eighthTex);
        quarterTexB = device.createTexture("rodel_blur_quarter_b", usage, GpuFormat.RGBA8_UNORM, qw, qh, 1, 1);
        quarterViewB = device.createTextureView(quarterTexB);
        halfTexB = device.createTexture("rodel_blur_half_b", usage, GpuFormat.RGBA8_UNORM, hw, hh, 1, 1);
        halfViewB = device.createTextureView(halfTexB);
        progressiveTex = device.createTexture("rodel_progressive_veil", usage, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        progressiveView = device.createTextureView(progressiveTex);

        cachedWidth = w;
        cachedHeight = h;
    }

    private static void retireActiveTargets() {
        retire(progressiveView, progressiveTex);
        retire(halfViewA, halfTexA);
        retire(quarterViewA, quarterTexA);
        retire(eighthView, eighthTex);
        retire(quarterViewB, quarterTexB);
        retire(halfViewB, halfTexB);
        progressiveView = null;
        progressiveTex = null;
        halfViewA = null;
        halfTexA = null;
        quarterViewA = null;
        quarterTexA = null;
        eighthView = null;
        eighthTex = null;
        quarterViewB = null;
        quarterTexB = null;
        halfViewB = null;
        halfTexB = null;
        cachedWidth = 0;
        cachedHeight = 0;
    }

    private static void retire(GpuTextureView view, GpuTexture tex) {
        if (view != null) {
            retiredViews.add(view);
        }
        if (tex != null) {
            retiredTextures.add(tex);
        }
    }

    private static void drainRetiredTargets() {
        if (retiredViews.isEmpty() && retiredTextures.isEmpty()) {
            return;
        }
        for (GpuTextureView view : retiredViews) {
            if (!view.isClosed()) {
                closeQuietly(view);
            }
        }
        retiredViews.clear();
        for (GpuTexture tex : retiredTextures) {
            if (!tex.isClosed()) {
                closeQuietly(tex);
            }
        }
        retiredTextures.clear();
    }

    public static void close() {
        releaseTargets();
    }

    public static void releaseTargets() {
        retireActiveTargets();
        drainRetiredTargets();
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

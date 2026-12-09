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
import net.minecraft.client.renderer.RenderPassLayouts;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * RenderPearl Vulkan Dual-Kawase offscreen backdrop blur engine.
 * Captures the live 3D Panorama/world after {@code CubeMap.render} and before 2D GUI draws,
 * lazily allocating and running only the blur pyramid tier requested on the current frame:
 * <ul>
 *   <li>{@code NONE}: 0 passes, 0 allocations</li>
 *   <li>{@code HUD_LOCAL}: 2 downsample passes ({@code halfA} ~4px + {@code quarterA} ~12px)</li>
 *   <li>{@code ACRYLIC}: 5 Dual-Kawase passes (+ {@code eighth}, {@code quarterB}, {@code halfB} ~30px)</li>
 *   <li>{@code PROGRESSIVE}: 5 Dual-Kawase passes + full-resolution progressive veil composite</li>
 * </ul>
 */
public final class AcrylicBlurEngine {
    private enum Tier {
        NONE(0),
        HUD_LOCAL(1),
        ACRYLIC(2),
        PROGRESSIVE(3);

        final int level;

        Tier(int level) {
            this.level = level;
        }

        boolean atLeast(Tier other) {
            return this.level >= other.level;
        }

        static Tier max(Tier a, Tier b) {
            return a.level >= b.level ? a : b;
        }
    }

    private static volatile Tier frameRequestedTier = Tier.NONE;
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
     * Two-stage deferred retirement keeps targets retired during the active frame's extraction
     * alive through that frame's {@code GuiRenderer.draw()}, then deterministically closes every
     * {@link GpuTextureView} before its backing {@link GpuTexture} at the start of the next frame
     * (and unconditionally on shutdown).
     */
    private static final List<GpuTextureView> pendingRetireViews = new ArrayList<>();
    private static final List<GpuTexture> pendingRetireTextures = new ArrayList<>();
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
        frameRequestedTier = Tier.max(frameRequestedTier, Tier.ACRYLIC);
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
        frameRequestedTier = Tier.PROGRESSIVE;
    }

    /**
     * Two-phase resource reservation invoked during HUD extraction before
     * {@link HudLocalBlurRenderState} binds {@link #blurLevel1View()} and {@link #blurLevel2View()}.
     * Synchronously ensures at least Tier {@code HUD_LOCAL} targets exist for the current main
     * framebuffer dimensions without disturbing active same-frame views.
     */
    public static boolean prepareHudLocalBlurTargets() {
        ensureRegistered();
        if (!RodelPipelines.hudLocalBlurAvailable()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null) {
            return false;
        }
        // Use the current frame's WindowRenderState physical dimensions because GameRenderer.render()
        // resizes mainRenderTarget to match WindowRenderState AFTER GUI/HUD extraction runs.
        var ws = mc.gameRenderer.gameRenderState().windowRenderState;
        int w = ws != null ? ws.width : 0;
        int h = ws != null ? ws.height : 0;
        if (w < 8 || h < 8) {
            var mainTarget = mc.gameRenderer.mainRenderTarget();
            GpuTexture srcTex = mainTarget != null ? mainTarget.getColorTexture() : null;
            if (srcTex == null || srcTex.isClosed()) {
                return false;
            }
            w = srcTex.getWidth(0);
            h = srcTex.getHeight(0);
        }
        if (w < 8 || h < 8) {
            return false;
        }

        ensureTargetsForTier(w, h, Tier.HUD_LOCAL);
        boolean ready = halfViewA != null && !halfViewA.isClosed()
            && quarterViewA != null && !quarterViewA.isClosed();
        if (ready) {
            frameRequestedTier = Tier.max(frameRequestedTier, Tier.HUD_LOCAL);
        }
        return ready;
    }

    public static GpuTextureView blurLevel1View() {
        return (halfViewA != null && !halfViewA.isClosed()) ? halfViewA : null;
    }

    public static GpuTextureView blurLevel2View() {
        return (quarterViewA != null && !quarterViewA.isClosed()) ? quarterViewA : null;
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
     * and before 2D GUI draws. Runs only the Dual-Kawase passes required by the highest tier
     * requested on this frame (2 passes for {@code HUD_LOCAL}, 5 for {@code ACRYLIC}, and
     * 5 + progressive composite for {@code PROGRESSIVE}).
     */
    public static void captureAndBlurBackdrop() {
        // Close targets retired in earlier frames and promote current-frame retirements to next frame.
        advanceRetiredTargets();

        Tier requested = frameRequestedTier;
        frameRequestedTier = Tier.NONE;
        if (requested == Tier.NONE) {
            return;
        }

        Tier runTier = resolveAvailableTier(requested);
        if (runTier == Tier.NONE) {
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

        ensureTargetsForTier(w, h, runTier);
        if (halfViewA == null || halfViewA.isClosed() || quarterViewA == null || quarterViewA.isClosed()) {
            return;
        }

        CompiledRenderPipeline kawase = RenderSystem.getCompiledPipelineNullable(
            RodelPipelines.KAWASE_BLUR,
            RenderPassLayouts.COLOR_ONLY.subpass(0)
        );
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

        // Tier 1 (HUD_LOCAL): Level 1 (~4px) Full -> 1/2, Level 2 (~12px) 1/2 -> 1/4.
        runKawasePass(encoder, kawase, srcView, linear, halfViewA, w, h, 1.4f, 0f);
        runKawasePass(encoder, kawase, halfViewA, linear, quarterViewA, hw, hh, 2.0f, 0f);

        if (runTier.atLeast(Tier.ACRYLIC)
            && eighthView != null && !eighthView.isClosed()
            && quarterViewB != null && !quarterViewB.isClosed()
            && halfViewB != null && !halfViewB.isClosed()
        ) {
            // Tier 2 (ACRYLIC): Level 3 (~30px deep frost) 1/4 -> 1/8 -> 1/4 -> 1/2.
            runKawasePass(encoder, kawase, quarterViewA, linear, eighthView, qw, qh, 2.25f, 0f);
            runKawasePass(encoder, kawase, eighthView, linear, quarterViewB, ew, eh, 2.0f, 1f);
            runKawasePass(encoder, kawase, quarterViewB, linear, halfViewB, qw, qh, 1.8f, 1f);

            if (runTier == Tier.PROGRESSIVE
                && progressiveView != null && !progressiveView.isClosed()
                && RodelPipelines.progressiveBlurAvailable()
            ) {
                // Tier 3 (PROGRESSIVE): Full-resolution 4-level variable-radius veil.
                CompiledRenderPipeline progPipe = RenderSystem.getCompiledPipelineNullable(
                    RodelPipelines.PROGRESSIVE_BLUR,
                    RenderPassLayouts.COLOR_ONLY.subpass(0)
                );
                if (progPipe != null) {
                    runProgressivePass(encoder, progPipe, srcView, halfViewA, quarterViewA, halfViewB, linear, progressiveView);
                }
            }
        }
    }

    private static Tier resolveAvailableTier(Tier requested) {
        if (requested == Tier.PROGRESSIVE) {
            if (RodelPipelines.progressiveBlurAvailable()) {
                return Tier.PROGRESSIVE;
            }
            if (RodelPipelines.blurAvailable()) {
                return Tier.ACRYLIC;
            }
            return RodelPipelines.hudLocalBlurAvailable() ? Tier.HUD_LOCAL : Tier.NONE;
        }
        if (requested == Tier.ACRYLIC) {
            if (RodelPipelines.blurAvailable()) {
                return Tier.ACRYLIC;
            }
            return RodelPipelines.hudLocalBlurAvailable() ? Tier.HUD_LOCAL : Tier.NONE;
        }
        if (requested == Tier.HUD_LOCAL) {
            return RodelPipelines.hudLocalBlurAvailable() ? Tier.HUD_LOCAL : Tier.NONE;
        }
        return Tier.NONE;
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

        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_progressive_blur",
            RenderPassLayouts.COLOR_ONLY,
            outputView,
            Optional.empty()
        )) {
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
        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_kawase_blur",
            RenderPassLayouts.COLOR_ONLY,
            outputView,
            Optional.empty()
        )) {
            pass.setPipeline(pipeline);
            pass.setUniform("InSampler", inputView, sampler);
            pass.setUniform("KawaseParams", ubo);
            pass.draw(3, 1, 0, 0);
        }
    }

    private static void ensureTargetsForTier(int w, int h, Tier requiredTier) {
        if (requiredTier == Tier.NONE) {
            return;
        }
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }
        if (w != cachedWidth || h != cachedHeight) {
            retireActiveTargets();
            cachedWidth = w;
            cachedHeight = h;
        }

        int hw = Math.max(2, w / 2);
        int hh = Math.max(2, h / 2);
        int qw = Math.max(2, w / 4);
        int qh = Math.max(2, h / 4);
        int ew = Math.max(2, w / 8);
        int eh = Math.max(2, h / 8);
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;

        // Tier 1 (HUD_LOCAL): allocate halfA + quarterA only when missing or closed.
        if (isInvalid(halfTexA, halfViewA)) {
            retire(halfViewA, halfTexA);
            halfViewA = null;
            halfTexA = null;
            TargetPair pair = createTarget(device, "rodel_blur_half_a", usage, hw, hh);
            halfTexA = pair.texture;
            halfViewA = pair.view;
        }
        if (isInvalid(quarterTexA, quarterViewA)) {
            retire(quarterViewA, quarterTexA);
            quarterViewA = null;
            quarterTexA = null;
            TargetPair pair = createTarget(device, "rodel_blur_quarter_a", usage, qw, qh);
            quarterTexA = pair.texture;
            quarterViewA = pair.view;
        }

        // Tier 2 (ACRYLIC): lazily add eighth + quarterB + halfB while preserving halfA/quarterA.
        if (requiredTier.atLeast(Tier.ACRYLIC)) {
            if (isInvalid(eighthTex, eighthView)) {
                retire(eighthView, eighthTex);
                eighthView = null;
                eighthTex = null;
                TargetPair pair = createTarget(device, "rodel_blur_eighth", usage, ew, eh);
                eighthTex = pair.texture;
                eighthView = pair.view;
            }
            if (isInvalid(quarterTexB, quarterViewB)) {
                retire(quarterViewB, quarterTexB);
                quarterViewB = null;
                quarterTexB = null;
                TargetPair pair = createTarget(device, "rodel_blur_quarter_b", usage, qw, qh);
                quarterTexB = pair.texture;
                quarterViewB = pair.view;
            }
            if (isInvalid(halfTexB, halfViewB)) {
                retire(halfViewB, halfTexB);
                halfViewB = null;
                halfTexB = null;
                TargetPair pair = createTarget(device, "rodel_blur_half_b", usage, hw, hh);
                halfTexB = pair.texture;
                halfViewB = pair.view;
            }
        }

        // Tier 3 (PROGRESSIVE): lazily add full-resolution progressive veil target.
        if (requiredTier.atLeast(Tier.PROGRESSIVE) && isInvalid(progressiveTex, progressiveView)) {
            retire(progressiveView, progressiveTex);
            progressiveView = null;
            progressiveTex = null;
            TargetPair pair = createTarget(device, "rodel_progressive_veil", usage, w, h);
            progressiveTex = pair.texture;
            progressiveView = pair.view;
        }
    }

    private record TargetPair(GpuTexture texture, GpuTextureView view) {}

    private static TargetPair createTarget(GpuDevice device, String label, int usage, int w, int h) {
        GpuTexture tex = null;
        GpuTextureView view = null;
        try {
            tex = device.createTexture(label, usage, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
            view = device.createTextureView(tex);
            return new TargetPair(tex, view);
        } catch (Throwable t) {
            closeQuietly(view);
            closeQuietly(tex);
            throw t;
        }
    }

    private static boolean isInvalid(GpuTexture tex, GpuTextureView view) {
        return tex == null || view == null || tex.isClosed() || view.isClosed();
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
            pendingRetireViews.add(view);
        }
        if (tex != null) {
            pendingRetireTextures.add(tex);
        }
    }

    private static void advanceRetiredTargets() {
        closeAndClearViews(retiredViews);
        closeAndClearTextures(retiredTextures);
        if (!pendingRetireViews.isEmpty()) {
            retiredViews.addAll(pendingRetireViews);
            pendingRetireViews.clear();
        }
        if (!pendingRetireTextures.isEmpty()) {
            retiredTextures.addAll(pendingRetireTextures);
            pendingRetireTextures.clear();
        }
    }

    private static void closeAndClearViews(List<GpuTextureView> views) {
        for (GpuTextureView view : views) {
            if (!view.isClosed()) {
                closeQuietly(view);
            }
        }
        views.clear();
    }

    private static void closeAndClearTextures(List<GpuTexture> textures) {
        for (GpuTexture tex : textures) {
            if (!tex.isClosed()) {
                closeQuietly(tex);
            }
        }
        textures.clear();
    }

    public static void close() {
        releaseTargets();
    }

    public static void releaseTargets() {
        frameRequestedTier = Tier.NONE;
        retireActiveTargets();
        // Close all views (retired + pending) before any backing texture is closed.
        closeAndClearViews(retiredViews);
        closeAndClearViews(pendingRetireViews);
        closeAndClearTextures(retiredTextures);
        closeAndClearTextures(pendingRetireTextures);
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

package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.platform.NativeImage;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

/**
 * Renders the curated stylized Minecraft alpine-fjord key-art vista directly onto the
 * RenderPearl main framebuffer with aspect-cover framing, gentle living Ken-Burns breathing,
 * and 2.5D cursor parallax — immediately before {@link AcrylicBlurEngine} builds the
 * progressive variable-radius side blur pyramid.
 */
public final class StylizedBackdropRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Backdrop");
    private static final String RESOURCE_PATH = "/assets/rodel_ui/textures/backdrop/alpine_fjord.png";

    private static volatile boolean requestedThisFrame;
    private static float reqTime;
    private static float reqParallaxX;
    private static float reqParallaxY;
    private static boolean reqLightTheme;

    private static GpuTexture vistaTexture;
    private static GpuTextureView vistaView;
    private static int imageWidth;
    private static int imageHeight;
    private static boolean loadAttempted;

    private static volatile boolean registeredInGpuRegistry;

    private StylizedBackdropRenderer() {}

    public static void requestFrame(float timeSeconds, float parallaxX, float parallaxY, boolean lightTheme) {
        ensureRegistered();
        reqTime = timeSeconds;
        reqParallaxX = parallaxX;
        reqParallaxY = parallaxY;
        reqLightTheme = lightTheme;
        requestedThisFrame = true;
    }

    public static void requestFramePreserveMotion() {
        ensureRegistered();
        requestedThisFrame = true;
    }

    private static void ensureRegistered() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_stylized_backdrop", 10, StylizedBackdropRenderer::renderToMainTargetIfRequested);
            GpuResourceRegistry.registerCloseable(StylizedBackdropRenderer::close);
        }
    }

    public static boolean isAvailable() {
        return TitlePipelines.backdropAvailable() && (vistaView != null || !loadAttempted);
    }

    /**
     * Executed at the start of {@code GuiRendererMixin.prepareOffscreenPasses}, right before
     * {@link AcrylicBlurEngine#captureAndBlurBackdrop()}.
     */
    public static void renderToMainTargetIfRequested() {
        if (!requestedThisFrame) {
            return;
        }
        requestedThisFrame = false;
        if (!TitlePipelines.backdropAvailable()) {
            return;
        }
        ensureTextureLoaded();
        if (vistaView == null || vistaView.isClosed()) {
            return;
        }
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(
            TitlePipelines.BACKDROP_VISTA,
            RenderPassLayouts.COLOR_ONLY.subpass(0)
        );
        if (pipeline == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        var mainTarget = mc.gameRenderer != null ? mc.gameRenderer.mainRenderTarget() : null;
        if (mainTarget == null) {
            return;
        }
        GpuTexture mainTex = mainTarget.getColorTexture();
        GpuTextureView mainView = mainTarget.getColorTextureView();
        if (mainTex == null || mainView == null || mainTex.isClosed()) {
            return;
        }
        int screenW = Math.max(1, mainTex.getWidth(0));
        int screenH = Math.max(1, mainTex.getHeight(0));
        float screenAspect = (float) screenW / (float) screenH;
        float imageAspect = (float) Math.max(1, imageWidth) / (float) Math.max(1, imageHeight);

        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        GpuBufferSlice ubo;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer buf = stack.malloc(32); // 2 x vec4
            buf.putFloat(screenAspect);
            buf.putFloat(imageAspect);
            buf.putFloat(reqTime);
            buf.putFloat(reqLightTheme ? 1f : 0f);
            buf.putFloat(reqParallaxX);
            buf.putFloat(reqParallaxY);
            buf.putFloat(1.068f); // Subtle breathing zoom headroom for parallax & Ken-Burns
            buf.putFloat(0f);
            buf.flip();
            ubo = encoder.transientMemory().uploadStaging(buf, 256L, GpuBuffer.USAGE_UNIFORM);
        }

        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_stylized_backdrop",
            RenderPassLayouts.COLOR_ONLY,
            mainView,
            Optional.empty()
        )) {
            pass.setPipeline(pipeline);
            pass.setUniform("VistaSampler", vistaView, linear);
            pass.setUniform("BackdropParams", ubo);
            pass.draw(3, 1, 0, 0);
        }
    }

    private static void ensureTextureLoaded() {
        if (vistaView != null && !vistaView.isClosed()) {
            return;
        }
        if (loadAttempted) {
            return;
        }
        loadAttempted = true;
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            loadAttempted = false;
            return;
        }
        try (InputStream in = StylizedBackdropRenderer.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                LOGGER.warn("Stylized backdrop resource missing: {}", RESOURCE_PATH);
                return;
            }
            try (NativeImage img = NativeImage.read(in)) {
                imageWidth = img.getWidth();
                imageHeight = img.getHeight();
                int[] pixelsAbgr = img.getPixelsABGR();
                ByteBuffer rgba = ByteBuffer.allocateDirect(imageWidth * imageHeight * 4)
                    .order(ByteOrder.LITTLE_ENDIAN);
                for (int px : pixelsAbgr) {
                    rgba.putInt(px);
                }
                rgba.flip();

                int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
                vistaTexture = device.createTexture("rodel_stylized_vista", usage, GpuFormat.RGBA8_UNORM, imageWidth, imageHeight, 1, 1);
                vistaView = device.createTextureView(vistaTexture);
                device.createCommandEncoder().writeToTexture(vistaTexture, rgba, 0, 0, 0, 0, imageWidth, imageHeight);
                LOGGER.info("Loaded stylized alpine-fjord Vulkan backdrop ({}x{})", imageWidth, imageHeight);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load stylized backdrop texture", e);
            close();
        }
    }

    public static void close() {
        closeQuietly(vistaView);
        closeQuietly(vistaTexture);
        vistaView = null;
        vistaTexture = null;
        loadAttempted = false;
        imageWidth = 0;
        imageHeight = 0;
    }

    private static void closeQuietly(AutoCloseable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Exception ignored) {
                // Safe shutdown cleanup.
            }
        }
    }
}

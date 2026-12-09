package io.github.richasy.rodel.ui.mc.render.title3d;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.mc.render.GpuResourceRegistry;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Renders the real-time procedural 3D sculpted stone {@code MINECRAFT} promotional poster title
 * into a 2x supersampled offscreen Vulkan texture with a real {@code D32_FLOAT} depth buffer,
 * dynamic directional sunlight, golden specular sweep, and smooth cursor parallax tilt.
 */
public final class PosterTitle3DRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Poster3D");
    public static final int TARGET_WIDTH = 2880;
    public static final int TARGET_HEIGHT = 840;
    private static final Vector4f CLEAR_TRANSPARENT = new Vector4f(0f, 0f, 0f, 0f);

    private static volatile PosterTitle3DRenderer instance;

    private GpuBuffer vertexBuffer;
    private int vertexCount;
    private GpuTexture colorTexture;
    private GpuTextureView colorView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;

    private boolean requestedThisFrame;
    private float reqParallaxX;
    private float reqParallaxY;
    private float reqTime;
    private float reqEntrance = 1f;
    private boolean reqLightTheme;
    private boolean reqHighContrast;

    private boolean registeredInGpuRegistry;

    private PosterTitle3DRenderer() {}

    public static PosterTitle3DRenderer get() {
        if (instance == null) {
            synchronized (PosterTitle3DRenderer.class) {
                if (instance == null) {
                    instance = new PosterTitle3DRenderer();
                }
            }
        }
        return instance;
    }

    public void requestFrame(
        float parallaxX,
        float parallaxY,
        float timeSeconds,
        float entranceProgress,
        boolean lightTheme,
        boolean highContrast
    ) {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_poster_3d", 30, this::renderOffscreenIfRequested);
            GpuResourceRegistry.registerCloseable(this::close);
        }
        this.reqParallaxX = parallaxX;
        this.reqParallaxY = parallaxY;
        this.reqTime = timeSeconds;
        this.reqEntrance = Math.max(0f, Math.min(1f, entranceProgress));
        this.reqLightTheme = lightTheme;
        this.reqHighContrast = highContrast;
        this.requestedThisFrame = true;
    }

    public GpuTextureView renderedView() {
        return (colorView != null && !colorView.isClosed()) ? colorView : null;
    }

    public void renderOffscreenIfRequested() {
        if (!requestedThisFrame) {
            return;
        }
        requestedThisFrame = false;
        if (!TitlePipelines.poster3dAvailable()) {
            return;
        }
        ensureResources();
        if (vertexBuffer == null || colorView == null || depthView == null) {
            return;
        }
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(
            TitlePipelines.POSTER_3D,
            RenderPassLayouts.COLOR_DEPTH.subpass(0)
        );
        if (pipeline == null) {
            return;
        }

        GpuDevice device = RenderSystem.getDevice();
        boolean zZeroToOne = device.getDeviceInfo() != null && device.getDeviceInfo().isZZeroToOne();

        // Exact low-angle upward hero perspective matching reference Minecraft key art:
        // positive X pitch tilts the top slightly back and reveals the dramatic 3D extruded undersides
        // sweeping downward and inward toward the vanishing point!
        float aspect = (float) TARGET_WIDTH / (float) TARGET_HEIGHT;
        // RenderPearl normalizes RenderPass NDC to Y-up (V=1 top, V=0 bottom) on both Vulkan and OpenGL.
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(30.0), aspect, 1.0f, 180.0f, zZeroToOne);

        // Rock-steady monumental stone posture (zero idle bobbing!); responds gently to pointer tilt only.
        float yaw = reqHighContrast ? 0f : reqParallaxX * 0.055f;
        float enterPitchOffset = reqHighContrast ? 0f : (1f - reqEntrance) * -0.19f;
        float enterZOffset = reqHighContrast ? 0f : (1f - reqEntrance) * -4.2f;
        float pitch = reqHighContrast ? -0.22f : (-0.25f + enterPitchOffset + reqParallaxY * 0.03f);

        Matrix4f modelView = new Matrix4f()
            .translate(0f, 0.72f, -30.2f + enterZOffset)
            .rotateX(pitch)
            .rotateY(yaw);

        Matrix4f mvp = new Matrix4f(proj).mul(modelView);

        // Periodic diagonal golden-hour sunlight shimmer sweep across the beveled stone every ~7 seconds.
        float cycle = reqTime % 7.0f;
        float sweepPos = -2.2f + (cycle / 2.2f) * 4.4f;
        float sweepIntensity = (reqHighContrast || cycle > 2.2f) ? 0f : 1.0f;

        CommandEncoder encoder = device.createCommandEncoder();
        GpuBufferSlice uboSlice;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(128); // mat4 (64B) + 4 x vec4 (64B)
            mvp.get(0, ubo);
            ubo.position(64);
            // LightDir (xyz) + ambientBoost (w)
            ubo.putFloat(-0.32f).putFloat(0.68f).putFloat(0.66f).putFloat(reqLightTheme ? 0.56f : 0.42f);
            // KeyColor (rgb) + lightTheme (w)
            if (reqLightTheme) {
                ubo.putFloat(1.00f).putFloat(0.95f).putFloat(0.84f).putFloat(1f);
            } else {
                ubo.putFloat(1.00f).putFloat(0.92f).putFloat(0.76f).putFloat(0f);
            }
            // RimColor (rgb) + highContrast (w)
            if (reqLightTheme) {
                ubo.putFloat(0.66f).putFloat(0.84f).putFloat(1.00f).putFloat(reqHighContrast ? 1f : 0f);
            } else {
                ubo.putFloat(0.45f).putFloat(0.76f).putFloat(0.92f).putFloat(reqHighContrast ? 1f : 0f);
            }
            // SweepParams
            ubo.putFloat(sweepPos).putFloat(reqTime).putFloat(sweepIntensity).putFloat(0f);
            ubo.flip();
            uboSlice = encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }

        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_poster_title_3d",
            RenderPassLayouts.COLOR_DEPTH,
            colorView,
            Optional.of(CLEAR_TRANSPARENT),
            depthView,
            OptionalDouble.of(1.0)
        )) {
            pass.setPipeline(pipeline);
            pass.setUniform("PosterUniforms", uboSlice);
            pass.setVertexBuffer(0, vertexBuffer.slice());
            pass.draw(vertexCount, 1, 0, 0);
        }
    }

    private void ensureResources() {
        if (vertexBuffer != null && !vertexBuffer.isClosed() && colorView != null && !colorView.isClosed()) {
            return;
        }
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }
        PosterTitleMesh.BuiltMesh mesh = PosterTitleMesh.build();
        vertexCount = mesh.vertexCount();
        vertexBuffer = device.createBuffer(() -> "rodel_poster3d_vbo", GpuBuffer.USAGE_VERTEX, mesh.vertexData());

        int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        colorTexture = device.createTexture("rodel_poster3d_color", colorUsage, GpuFormat.RGBA8_UNORM, TARGET_WIDTH, TARGET_HEIGHT, 1, 1);
        colorView = device.createTextureView(colorTexture);

        depthTexture = device.createTexture("rodel_poster3d_depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, TARGET_WIDTH, TARGET_HEIGHT, 1, 1);
        depthView = device.createTextureView(depthTexture);

        LOGGER.info("Initialized procedural 3D stone MINECRAFT poster title ({} vertices, {}x{} 2x SSAA Vulkan target)",
            vertexCount, TARGET_WIDTH, TARGET_HEIGHT);
    }

    public void close() {
        closeQuietly(depthView);
        closeQuietly(depthTexture);
        closeQuietly(colorView);
        closeQuietly(colorTexture);
        closeQuietly(vertexBuffer);
        depthView = null;
        depthTexture = null;
        colorView = null;
        colorTexture = null;
        vertexBuffer = null;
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

package io.github.richasy.rodel.ui.mc.hud.vitals;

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
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.render.GpuResourceRegistry;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaPipelines;
import io.github.richasy.rodel.ui.screens.hud.HudVitalSprite;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Lazily bakes all {@link HudVitalSprite} 3D micro-relief voxel miniatures ONCE per
 * {@link ThemeMode} into a single {@code 512x256} premultiplied-alpha {@code RGBA8_UNORM} GPU
 * atlas during pre-GUI pass order {@value #PRE_GUI_PASS_ORDER} (between Diorama 32 and
 * OffscreenUiLayer 40).
 *
 * <p>Uses two-phase Frame-0 reservation so {@link HudVitalsAtlasBlitState} can bind the atlas view
 * immediately on Frame 0 while the GPU populates every cell cleanly before {@code OffscreenUiLayer}
 * rasterizes the HUD foreground. Steady-state per-frame 3D cost is strictly zero.
 */
public final class HudVitalsAtlasRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-HudVitals");
    private static final int PRE_GUI_PASS_ORDER = 35;
    private static final int SCRATCH_SIZE = 256;
    private static final Vector4f CLEAR_TRANSPARENT = new Vector4f(0f, 0f, 0f, 0f);

    private static volatile HudVitalsAtlasRenderer instance;

    private static final class AtlasEntry {
        GpuTexture texture;
        GpuTextureView view;
        boolean baked;

        void close() {
            closeQuietly(view);
            closeQuietly(texture);
            view = null;
            texture = null;
            baked = false;
        }
    }

    private final Map<ThemeMode, AtlasEntry> atlases = new EnumMap<>(ThemeMode.class);
    private final Set<ThemeMode> pendingThemes = EnumSet.noneOf(ThemeMode.class);

    private GpuTexture scratchColorTexture;
    private GpuTextureView scratchColorView;
    private GpuTexture scratchDepthTexture;
    private GpuTextureView scratchDepthView;

    private boolean registeredInGpuRegistry;
    private long bakeCount;

    private HudVitalsAtlasRenderer() {}

    public static HudVitalsAtlasRenderer get() {
        if (instance == null) {
            synchronized (HudVitalsAtlasRenderer.class) {
                if (instance == null) {
                    instance = new HudVitalsAtlasRenderer();
                }
            }
        }
        return instance;
    }

    private void ensureRegistered() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_hud_vitals_atlas", PRE_GUI_PASS_ORDER, this::runPreGuiPass);
            GpuResourceRegistry.registerCloseable(this::close);
        }
    }

    public long bakeCount() {
        return bakeCount;
    }

    /**
     * Phase 1 reservation called during HUD extraction. Synchronously ensures a live
     * {@code 512x256} atlas target exists for {@code themeMode} and schedules a one-time bake
     * during pre-GUI pass order 35 if not yet baked.
     */
    public GpuTextureView prepareAtlas(ThemeMode themeMode) {
        ThemeMode mode = themeMode != null ? themeMode : ThemeMode.DARK;
        ensureRegistered();
        if (!HudVitalsPipelines.available()) {
            return null;
        }
        AtlasEntry entry = atlases.get(mode);
        if (entry != null && entry.view != null && !entry.view.isClosed()
            && entry.texture != null && !entry.texture.isClosed()
        ) {
            if (!entry.baked) {
                pendingThemes.add(mode);
            }
            return entry.view;
        }

        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return null;
        }
        if (entry != null) {
            entry.close();
        }
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        GpuTexture tex = null;
        GpuTextureView view = null;
        try {
            tex = device.createTexture(
                "rodel_hud_vitals_atlas_" + mode.name().toLowerCase(java.util.Locale.ROOT),
                usage,
                GpuFormat.RGBA8_UNORM,
                HudVitalSprite.ATLAS_WIDTH_PX,
                HudVitalSprite.ATLAS_HEIGHT_PX,
                1,
                1
            );
            view = device.createTextureView(tex);
        } catch (Throwable t) {
            closeQuietly(view);
            closeQuietly(tex);
            throw t;
        }
        AtlasEntry created = new AtlasEntry();
        created.texture = tex;
        created.view = view;
        created.baked = false;
        atlases.put(mode, created);
        pendingThemes.add(mode);
        return view;
    }

    public boolean isAtlasBaked(ThemeMode mode) {
        AtlasEntry entry = atlases.get(mode != null ? mode : ThemeMode.DARK);
        return entry != null && entry.baked && entry.view != null && !entry.view.isClosed();
    }

    private void runPreGuiPass() {
        if (pendingThemes.isEmpty()) {
            return;
        }
        if (!HudVitalsPipelines.available()) {
            pendingThemes.clear();
            return;
        }
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }
        CompiledRenderPipeline opaquePipe = RenderSystem.getCompiledPipelineNullable(
            DioramaPipelines.DIORAMA_3D_OPAQUE,
            RenderPassLayouts.COLOR_DEPTH.subpass(0)
        );
        CompiledRenderPipeline transPipe = DioramaPipelines.translucentAvailable()
            ? RenderSystem.getCompiledPipelineNullable(
                DioramaPipelines.DIORAMA_3D_TRANSLUCENT,
                RenderPassLayouts.COLOR_DEPTH.subpass(0)
            )
            : null;
        CompiledRenderPipeline bakePipe = RenderSystem.getCompiledPipelineNullable(
            HudVitalsPipelines.VITALS_BAKE,
            RenderPassLayouts.COLOR_ONLY.subpass(0)
        );
        if (opaquePipe == null || bakePipe == null) {
            return;
        }

        ensureScratchTargets(device);
        if (scratchColorView == null || scratchDepthView == null) {
            return;
        }

        boolean zZeroToOne = device.getDeviceInfo() != null && device.getDeviceInfo().isZZeroToOne();
        CommandEncoder encoder = device.createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        for (ThemeMode mode : Set.copyOf(pendingThemes)) {
            AtlasEntry entry = atlases.get(mode);
            if (entry == null || entry.view == null || entry.view.isClosed()) {
                pendingThemes.remove(mode);
                continue;
            }
            bakeThemeAtlas(encoder, opaquePipe, transPipe, bakePipe, linear, zZeroToOne, mode, entry);
            entry.baked = true;
            bakeCount++;
            pendingThemes.remove(mode);
            LOGGER.info(
                "Baked 3D micro-relief HUD vitals atlas for theme {} ({} sprites into {}x{} PMA RGBA8)",
                mode,
                HudVitalSprite.values().length,
                HudVitalSprite.ATLAS_WIDTH_PX,
                HudVitalSprite.ATLAS_HEIGHT_PX
            );
        }
    }

    private void bakeThemeAtlas(
        CommandEncoder encoder,
        CompiledRenderPipeline opaquePipe,
        CompiledRenderPipeline transPipe,
        CompiledRenderPipeline bakePipe,
        GpuSampler linear,
        boolean zZeroToOne,
        ThemeMode mode,
        AtlasEntry entry
    ) {
        boolean lightTheme = mode == ThemeMode.LIGHT;
        boolean highContrast = mode == ThemeMode.HIGH_CONTRAST;

        // 1. Clear the entire 512x256 atlas to transparent black once before filling cells.
        RenderPass clearPass = encoder.createRenderPass(
            () -> "rodel_hud_vitals_atlas_clear",
            RenderPassLayouts.COLOR_ONLY,
            entry.view,
            Optional.of(CLEAR_TRANSPARENT)
        );
        clearPass.close();

        // 2. Crisp 3/4 Voxel Figurine Camera (22 deg FOV, -22 deg yaw, +19.5 deg pitch)
        // framing the 11x11x7 voxel sculptures cleanly in 256x256 supersampled space for smooth SDF-AA contour.
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(22.0), 1.0f, 1.0f, 100.0f, zZeroToOne);
        Matrix4f modelView = new Matrix4f()
            .translate(0f, 0.05f, -34.2f)
            .rotateX((float) Math.toRadians(19.5))
            .rotateY((float) Math.toRadians(-22.0));
        Matrix4f mvp = new Matrix4f(proj).mul(modelView);

        GpuBufferSlice dioramaUbo = uploadDioramaUbo(encoder, mvp, lightTheme, highContrast);
        GpuBufferSlice bakeParamsUbo = uploadBakeParamsUbo(encoder, lightTheme, highContrast);

        for (HudVitalSprite sprite : HudVitalSprite.values()) {
            HudVitalsVoxelSculptor.BuiltVitalMesh mesh = HudVitalsVoxelSculptor.build(sprite, mode);
            if (mesh.opaqueVertexCount() <= 0 && mesh.translucentVertexCount() <= 0) {
                continue;
            }

            GpuBufferSlice opaqueSlice = mesh.opaqueVertexCount() > 0
                ? encoder.transientMemory().uploadStaging(mesh.opaqueData(), 16L, GpuBuffer.USAGE_VERTEX)
                : null;
            GpuBufferSlice transSlice = mesh.translucentVertexCount() > 0
                ? encoder.transientMemory().uploadStaging(mesh.translucentData(), 16L, GpuBuffer.USAGE_VERTEX)
                : null;

            // Pass A: Render 3D micro-relief voxel sculpture into 192x192 scratch target.
            try (RenderPass pass3d = encoder.createRenderPass(
                () -> "rodel_hud_vital_3d_" + sprite.name().toLowerCase(java.util.Locale.ROOT),
                RenderPassLayouts.COLOR_DEPTH,
                scratchColorView,
                Optional.of(CLEAR_TRANSPARENT),
                scratchDepthView,
                OptionalDouble.of(1.0)
            )) {
                if (opaqueSlice != null) {
                    pass3d.setPipeline(opaquePipe);
                    pass3d.setUniform("DioramaUniforms", dioramaUbo);
                    pass3d.setVertexBuffer(0, opaqueSlice);
                    pass3d.draw(mesh.opaqueVertexCount(), 1, 0, 0);
                }
                if (transPipe != null && transSlice != null) {
                    pass3d.setPipeline(transPipe);
                    pass3d.setUniform("DioramaUniforms", dioramaUbo);
                    pass3d.setVertexBuffer(0, transSlice);
                    pass3d.draw(mesh.translucentVertexCount(), 1, 0, 0);
                }
            }

            // Pass B: Bake 16-tap RGSS + crisp outline + soft studio shadow into exact 64x64 PMA atlas cell.
            GpuBufferSlice cellQuad = uploadCellQuad(encoder, sprite.col(), sprite.row());
            try (RenderPass bakePass = encoder.createRenderPass(
                () -> "rodel_hud_vital_bake_" + sprite.name().toLowerCase(java.util.Locale.ROOT),
                RenderPassLayouts.COLOR_ONLY,
                entry.view,
                Optional.empty()
            )) {
                bakePass.setPipeline(bakePipe);
                bakePass.setUniform("Sampler0", scratchColorView, linear);
                bakePass.setUniform("VitalsBakeParams", bakeParamsUbo);
                bakePass.setVertexBuffer(0, cellQuad);
                bakePass.draw(6, 1, 0, 0);
            }
        }
    }

    private static GpuBufferSlice uploadDioramaUbo(
        CommandEncoder encoder,
        Matrix4f mvp,
        boolean lightTheme,
        boolean highContrast
    ) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(128);
            mvp.get(0, ubo);
            ubo.position(64);
            // LightDir + ambientBoost
            ubo.putFloat(-0.38f).putFloat(0.84f).putFloat(0.40f).putFloat(lightTheme ? 0.65f : 0.56f);
            // KeyColor + lightTheme
            if (lightTheme) {
                ubo.putFloat(1.00f).putFloat(0.98f).putFloat(0.92f).putFloat(1f);
            } else {
                ubo.putFloat(1.00f).putFloat(0.95f).putFloat(0.86f).putFloat(0f);
            }
            // RimColor + highContrast
            if (lightTheme) {
                ubo.putFloat(0.78f).putFloat(0.89f).putFloat(1.00f).putFloat(highContrast ? 1f : 0f);
            } else {
                ubo.putFloat(0.68f).putFloat(0.86f).putFloat(1.00f).putFloat(highContrast ? 1f : 0f);
            }
            // ExtraParams (no shimmer sweep inside static baked atlas)
            ubo.putFloat(-2.5f).putFloat(0f).putFloat(0f).putFloat(0f);
            ubo.flip();
            return encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }
    }

    private static GpuBufferSlice uploadBakeParamsUbo(
        CommandEncoder encoder,
        boolean lightTheme,
        boolean highContrast
    ) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(16);
            // Sleek, smooth SDF anti-aliased graphic ink contour (0.048 UV -> ~1.6-2.0 physical px)
            ubo.putFloat(highContrast ? 0.056f : 0.048f);
            ubo.putFloat(highContrast ? 0.0f : (lightTheme ? 0.16f : 0.22f));
            ubo.putFloat(highContrast ? 1.0f : 0.0f);
            ubo.putFloat(1.0f);
            ubo.flip();
            return encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }
    }

    private static GpuBufferSlice uploadCellQuad(CommandEncoder encoder, int col, int row) {
        float u0 = (float) col / (float) HudVitalSprite.ATLAS_COLS;
        float u1 = (float) (col + 1) / (float) HudVitalSprite.ATLAS_COLS;
        float vBottom = (float) row / (float) HudVitalSprite.ATLAS_ROWS;
        float vTop = (float) (row + 1) / (float) HudVitalSprite.ATLAS_ROWS;

        float x0 = u0 * 2f - 1f;
        float x1 = u1 * 2f - 1f;
        float y0 = vBottom * 2f - 1f;
        float y1 = vTop * 2f - 1f;

        // 6 vertices * 24 bytes (TEXT_VERTEX_FORMAT: Position 12B + Color 4B + UV0 8B).
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer buf = stack.malloc(6 * 24);
            putQuadVertex(buf, x0, y0, 0f, 0f);
            putQuadVertex(buf, x1, y0, 1f, 0f);
            putQuadVertex(buf, x1, y1, 1f, 1f);
            putQuadVertex(buf, x0, y0, 0f, 0f);
            putQuadVertex(buf, x1, y1, 1f, 1f);
            putQuadVertex(buf, x0, y1, 0f, 1f);
            buf.flip();
            return encoder.transientMemory().uploadStaging(buf, 16L, GpuBuffer.USAGE_VERTEX);
        }
    }

    private static void putQuadVertex(ByteBuffer buf, float x, float y, float u, float v) {
        buf.putFloat(x);
        buf.putFloat(y);
        buf.putFloat(0f);
        buf.put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF);
        buf.putFloat(u);
        buf.putFloat(v);
    }

    private void ensureScratchTargets(GpuDevice device) {
        if (scratchColorView != null && !scratchColorView.isClosed()
            && scratchDepthView != null && !scratchDepthView.isClosed()
        ) {
            return;
        }
        closeScratchTargets();
        int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        scratchColorTexture = device.createTexture(
            "rodel_hud_vitals_scratch_color",
            colorUsage,
            GpuFormat.RGBA8_UNORM,
            SCRATCH_SIZE,
            SCRATCH_SIZE,
            1,
            1
        );
        scratchColorView = device.createTextureView(scratchColorTexture);
        scratchDepthTexture = device.createTexture(
            "rodel_hud_vitals_scratch_depth",
            GpuTexture.USAGE_RENDER_ATTACHMENT,
            GpuFormat.D32_FLOAT,
            SCRATCH_SIZE,
            SCRATCH_SIZE,
            1,
            1
        );
        scratchDepthView = device.createTextureView(scratchDepthTexture);
    }

    private void closeScratchTargets() {
        closeQuietly(scratchDepthView);
        closeQuietly(scratchDepthTexture);
        closeQuietly(scratchColorView);
        closeQuietly(scratchColorTexture);
        scratchDepthView = null;
        scratchDepthTexture = null;
        scratchColorView = null;
        scratchColorTexture = null;
    }

    public void close() {
        pendingThemes.clear();
        for (AtlasEntry entry : atlases.values()) {
            entry.close();
        }
        atlases.clear();
        closeScratchTargets();
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // Safe deterministic GPU shutdown.
            }
        }
    }
}

package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Reusable RenderPearl offscreen GUI layer cache that captures standard {@link GuiElementRenderState}
 * and {@link net.minecraft.client.renderer.state.gui.GuiTextRenderState} emissions into a private
 * {@code RGBA8_UNORM} premultiplied-alpha texture during pre-GUI pass order 40, then allows the
 * live HUD or screen to composite the cached layer onto the main target in a single quad via
 * {@link OffscreenLayerBlitState}.
 */
public final class OffscreenUiLayer implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Offscreen");
    private static final int INITIAL_STAGING_CAPACITY = 65536;
    private static final int PRE_GUI_PASS_ORDER = 40;

    private static final Comparator<ScreenRectangle> SCISSOR_COMPARATOR = Comparator.nullsFirst(
        Comparator.comparing(ScreenRectangle::top)
            .thenComparing(ScreenRectangle::bottom)
            .thenComparing(ScreenRectangle::left)
            .thenComparing(ScreenRectangle::right)
    );
    private static final Comparator<TextureSetup> TEXTURE_COMPARATOR = Comparator.nullsFirst(
        Comparator.comparing(TextureSetup::getSortKey)
    );
    private static final Comparator<GuiElementRenderState> ELEMENT_SORT_COMPARATOR = Comparator
        .comparing(GuiElementRenderState::scissorArea, SCISSOR_COMPARATOR)
        .thenComparing(GuiElementRenderState::pipeline, Comparator.comparing(GuiPipeline::getSortKey))
        .thenComparing(GuiElementRenderState::textureSetup, TEXTURE_COMPARATOR);

    private static final Object REGISTRY_LOCK = new Object();
    private static final Set<OffscreenUiLayer> ACTIVE_LAYERS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final List<GpuTextureView> ORPHAN_PENDING_VIEWS = new ArrayList<>();
    private static final List<GpuTexture> ORPHAN_PENDING_TEXTURES = new ArrayList<>();
    private static final List<GpuTextureView> ORPHAN_RETIRED_VIEWS = new ArrayList<>();
    private static final List<GpuTexture> ORPHAN_RETIRED_TEXTURES = new ArrayList<>();
    private static volatile boolean coordinatorRegistered;

    private record DrawBatch(
        StagedVertexBuffer.Draw draw,
        RenderPipeline pipeline,
        TextureSetup textureSetup,
        ScreenRectangle scissorArea
    ) {}

    private final String label;
    private final GuiRenderState renderState = new GuiRenderState();
    private final List<DrawBatch> draws = new ArrayList<>();
    private final Projection guiProjection = new Projection();

    private StagedVertexBuffer vertexBuffer;
    private ProjectionMatrixBuffer projectionMatrixBuffer;

    private GpuTexture targetTexture;
    private GpuTextureView targetView;
    private int targetWidth;
    private int targetHeight;
    private float captureOrthoWidth = 1f;
    private float captureOrthoHeight = 1f;
    private int captureGuiScale = 1;
    private boolean rebuildPending;
    private boolean needsInitialClear;
    private long generation;

    private ScreenRectangle previousScissorArea;
    private RenderPipeline previousPipeline;
    private TextureSetup previousTextureSetup;
    private StagedVertexBuffer.Draw previousDraw;

    private final List<GpuTextureView> pendingRetireViews = new ArrayList<>();
    private final List<GpuTexture> pendingRetireTextures = new ArrayList<>();
    private final List<GpuTextureView> retiredViews = new ArrayList<>();
    private final List<GpuTexture> retiredTextures = new ArrayList<>();

    public OffscreenUiLayer(String label) {
        this.label = (label == null || label.isBlank()) ? "layer" : label;
    }

    private static void registerLayer(OffscreenUiLayer layer) {
        synchronized (REGISTRY_LOCK) {
            if (!coordinatorRegistered) {
                coordinatorRegistered = true;
                GpuResourceRegistry.registerPreGuiPass(
                    "rodel_offscreen_ui_layers",
                    PRE_GUI_PASS_ORDER,
                    OffscreenUiLayer::runAllPreGuiPasses
                );
                GpuResourceRegistry.registerCloseable(OffscreenUiLayer::closeAll);
            }
            ACTIVE_LAYERS.add(layer);
        }
    }

    private static void unregisterLayer(OffscreenUiLayer layer) {
        synchronized (REGISTRY_LOCK) {
            ACTIVE_LAYERS.remove(layer);
        }
    }

    private static void runAllPreGuiPasses() {
        advanceOrphanRetiredTargets();
        List<OffscreenUiLayer> snapshot;
        synchronized (REGISTRY_LOCK) {
            if (ACTIVE_LAYERS.isEmpty()) {
                return;
            }
            snapshot = List.copyOf(ACTIVE_LAYERS);
        }
        for (int i = 0, size = snapshot.size(); i < size; i++) {
            snapshot.get(i).runPreGuiPass();
        }
    }

    private static void closeAll() {
        List<OffscreenUiLayer> snapshot;
        synchronized (REGISTRY_LOCK) {
            snapshot = ACTIVE_LAYERS.isEmpty() ? List.of() : List.copyOf(ACTIVE_LAYERS);
            ACTIVE_LAYERS.clear();
        }
        for (int i = 0, size = snapshot.size(); i < size; i++) {
            snapshot.get(i).closeImmediate();
        }
        forceCloseOrphanTargets();
    }

    private static void enqueueOrphanTargets(
        List<GpuTextureView> views,
        List<GpuTexture> textures
    ) {
        synchronized (REGISTRY_LOCK) {
            if (!coordinatorRegistered) {
                coordinatorRegistered = true;
                GpuResourceRegistry.registerPreGuiPass(
                    "rodel_offscreen_ui_layers",
                    PRE_GUI_PASS_ORDER,
                    OffscreenUiLayer::runAllPreGuiPasses
                );
                GpuResourceRegistry.registerCloseable(OffscreenUiLayer::closeAll);
            }
            ORPHAN_PENDING_VIEWS.addAll(views);
            ORPHAN_PENDING_TEXTURES.addAll(textures);
        }
    }

    private static void advanceOrphanRetiredTargets() {
        List<GpuTextureView> viewsToClose;
        List<GpuTexture> texturesToClose;
        synchronized (REGISTRY_LOCK) {
            if (ORPHAN_RETIRED_VIEWS.isEmpty()
                && ORPHAN_RETIRED_TEXTURES.isEmpty()
                && ORPHAN_PENDING_VIEWS.isEmpty()
                && ORPHAN_PENDING_TEXTURES.isEmpty()
            ) {
                return;
            }
            viewsToClose = List.copyOf(ORPHAN_RETIRED_VIEWS);
            texturesToClose = List.copyOf(ORPHAN_RETIRED_TEXTURES);
            ORPHAN_RETIRED_VIEWS.clear();
            ORPHAN_RETIRED_TEXTURES.clear();
            ORPHAN_RETIRED_VIEWS.addAll(ORPHAN_PENDING_VIEWS);
            ORPHAN_RETIRED_TEXTURES.addAll(ORPHAN_PENDING_TEXTURES);
            ORPHAN_PENDING_VIEWS.clear();
            ORPHAN_PENDING_TEXTURES.clear();
        }
        closeViews(viewsToClose);
        closeTextures(texturesToClose);
    }

    private static void forceCloseOrphanTargets() {
        List<GpuTextureView> allViews = new ArrayList<>();
        List<GpuTexture> allTextures = new ArrayList<>();
        synchronized (REGISTRY_LOCK) {
            allViews.addAll(ORPHAN_RETIRED_VIEWS);
            allViews.addAll(ORPHAN_PENDING_VIEWS);
            allTextures.addAll(ORPHAN_RETIRED_TEXTURES);
            allTextures.addAll(ORPHAN_PENDING_TEXTURES);
            ORPHAN_RETIRED_VIEWS.clear();
            ORPHAN_PENDING_VIEWS.clear();
            ORPHAN_RETIRED_TEXTURES.clear();
            ORPHAN_PENDING_TEXTURES.clear();
        }
        closeViews(allViews);
        closeTextures(allTextures);
    }

    /**
     * Phase 1 resource reservation called during extraction before binding this layer's texture view
     * to {@link OffscreenLayerBlitState}. Ensures an {@code RGBA8_UNORM} color target exists at
     * {@code (physW, physH)} and defers retirement of any resized target until the next pre-GUI pass.
     */
    public GpuTextureView prepareTarget(int physW, int physH) {
        if (physW < 1 || physH < 1) {
            return null;
        }
        registerLayer(this);

        if (targetTexture != null && !targetTexture.isClosed()
            && targetView != null && !targetView.isClosed()
            && targetWidth == physW
            && targetHeight == physH
        ) {
            return targetView;
        }

        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return null;
        }

        retireActiveTarget();

        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        GpuTexture tex = null;
        GpuTextureView view = null;
        try {
            tex = device.createTexture("rodel_offscreen_ui_" + label, usage, GpuFormat.RGBA8_UNORM, physW, physH, 1, 1);
            view = device.createTextureView(tex);
        } catch (Throwable t) {
            closeQuietly(view);
            closeQuietly(tex);
            throw t;
        }

        targetTexture = tex;
        targetView = view;
        targetWidth = physW;
        targetHeight = physH;
        needsInitialClear = true;
        generation++;
        return targetView;
    }

    public GpuTextureView targetView() {
        return (targetView != null && !targetView.isClosed()) ? targetView : null;
    }

    public int targetWidth() {
        return targetWidth;
    }

    public int targetHeight() {
        return targetHeight;
    }

    public long generation() {
        return generation;
    }

    public boolean isRebuildPending() {
        return rebuildPending;
    }

    /**
     * Resets the private {@link GuiRenderState}, marks a pending rebuild for the pre-GUI pass
     * (order 40), and returns a fresh {@link GuiGraphicsExtractor} for emitting cached UI commands.
     */
    public GuiGraphicsExtractor beginCapture(Minecraft mc, int guiWidth, int guiHeight) {
        int scale = (mc != null && mc.getWindow() != null) ? Math.max(1, mc.getWindow().getGuiScale()) : 1;
        float orthoW = targetWidth > 0 ? (float) targetWidth / (float) scale : Math.max(1f, guiWidth);
        float orthoH = targetHeight > 0 ? (float) targetHeight / (float) scale : Math.max(1f, guiHeight);
        return beginCapture(mc, orthoW, orthoH, scale);
    }

    /**
     * Resets the private {@link GuiRenderState}, marks a pending rebuild for the pre-GUI pass
     * (order 40), and records the exact vanilla orthographic projection extents
     * ({@code physicalWidth / guiScale}, {@code physicalHeight / guiScale}) and integer GUI scale
     * so non-divisible resolutions preserve 1:1 physical-pixel alignment.
     */
    public GuiGraphicsExtractor beginCapture(
        Minecraft mc,
        float orthoWidth,
        float orthoHeight,
        int guiScale
    ) {
        Objects.requireNonNull(mc, "mc");
        registerLayer(this);
        renderState.reset();
        captureOrthoWidth = Math.max(1f, orthoWidth);
        captureOrthoHeight = Math.max(1f, orthoHeight);
        captureGuiScale = Math.max(1, guiScale);
        rebuildPending = true;
        return new GuiGraphicsExtractor(mc, renderState, -1, -1);
    }

    private void runPreGuiPass() {
        advanceRetiredTargets();
        if (rebuildPending) {
            executePendingRebuild();
        } else if (needsInitialClear && targetView != null && !targetView.isClosed()) {
            GpuDevice device = RenderSystem.tryGetDevice();
            if (device != null) {
                // Load-op clear initializes the newly allocated target to transparent black.
                RenderPass clearPass = device.createCommandEncoder().createRenderPass(
                    () -> "rodel_offscreen_ui_clear_" + label,
                    RenderPassLayouts.COLOR_ONLY,
                    targetView,
                    Optional.of(GuiRenderer.CLEAR_COLOR)
                );
                clearPass.close();
                needsInitialClear = false;
            }
        }
    }

    /**
     * Executes the queued offscreen UI rebuild on the GPU when {@link #isRebuildPending()} is true
     * and a live target view is available. Always clears the target to transparent black so empty
     * captures erase stale pixels, and always cleans up render state and staging buffers on exit.
     */
    public void executePendingRebuild() {
        if (!rebuildPending) {
            return;
        }
        GpuTextureView view = targetView;
        if (view == null || view.isClosed() || targetWidth < 1 || targetHeight < 1) {
            renderState.reset();
            draws.clear();
            rebuildPending = false;
            return;
        }

        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            renderState.reset();
            draws.clear();
            rebuildPending = false;
            return;
        }

        ensureRendererResources();
        boolean uploaded = false;
        boolean projectionBackedUp = false;
        try {
            prepareText();
            renderState.sortElements(ELEMENT_SORT_COMPARATOR);
            batchElements();

            for (int i = 0, size = draws.size(); i < size; i++) {
                vertexBuffer.requestIndexCount(draws.get(i).draw());
            }

            if (!draws.isEmpty()) {
                vertexBuffer.upload();
                uploaded = true;
                RenderSystem.resizeAllAutoStorageIndexBuffers();
            }

            RenderSystem.backupProjectionMatrix();
            projectionBackedUp = true;

            guiProjection.setupOrtho(1000f, 11000f, captureOrthoWidth, captureOrthoHeight, true);
            GpuBufferSlice projectionSlice = projectionMatrixBuffer.getBuffer(guiProjection);
            RenderSystem.setProjectionMatrix(projectionSlice, ProjectionType.ORTHOGRAPHIC);

            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms().writeTransform(
                new Matrix4f().setTranslation(0f, 0f, -11000f)
            );

            CommandEncoder encoder = device.createCommandEncoder();
            try (RenderPass pass = encoder.createRenderPass(
                () -> "rodel_offscreen_ui_" + label,
                RenderPassLayouts.COLOR_ONLY,
                view,
                Optional.of(GuiRenderer.CLEAR_COLOR)
            )) {
                if (!draws.isEmpty()) {
                    RenderSystem.bindDefaultUniforms(pass);
                    pass.setUniform("DynamicTransforms", dynamicTransforms);
                    for (int i = 0, size = draws.size(); i < size; i++) {
                        executeDraw(draws.get(i), pass);
                    }
                }
            }

            needsInitialClear = false;
            generation++;
        } finally {
            if (projectionBackedUp) {
                RenderSystem.restoreProjectionMatrix();
            }
            if (vertexBuffer != null) {
                if (!uploaded && !draws.isEmpty()) {
                    // If vertex building failed before upload(), drop and recreate the staging buffer
                    // on the next rebuild so no unfinished BufferBuilder remains wedged.
                    closeQuietly(vertexBuffer);
                    vertexBuffer = null;
                } else {
                    try {
                        vertexBuffer.endDraw();
                        vertexBuffer.endFrame();
                    } catch (RuntimeException e) {
                        LOGGER.warn("Error finishing StagedVertexBuffer frame for offscreen UI layer '{}'", label, e);
                    }
                }
            }
            draws.clear();
            previousScissorArea = null;
            previousPipeline = null;
            previousTextureSetup = null;
            previousDraw = null;
            renderState.reset();
            rebuildPending = false;
        }
    }

    private void ensureRendererResources() {
        if (vertexBuffer == null) {
            vertexBuffer = new StagedVertexBuffer(() -> "Rodel Offscreen UI (" + label + ")", INITIAL_STAGING_CAPACITY);
        }
        if (projectionMatrixBuffer == null) {
            projectionMatrixBuffer = new ProjectionMatrixBuffer("rodel_offscreen_ui_" + label);
        }
    }

    private void prepareText() {
        renderState.forEachText(textState -> {
            Matrix3x2fc pose = textState.pose;
            ScreenRectangle scissor = textState.scissor;
            textState.ensurePrepared().visit(new Font.GlyphVisitor() {
                @Override
                public void acceptRenderable(TextRenderable renderable) {
                    renderState.addGlyphToCurrentLayer(new GlyphRenderState(pose, renderable, scissor));
                }
            });
        });
    }

    private void batchElements() {
        draws.clear();
        previousScissorArea = null;
        previousPipeline = null;
        previousTextureSetup = null;
        previousDraw = null;
        renderState.forEachElement(this::addElementToMesh, GuiRenderState.TraverseRange.ALL);
    }

    private void addElementToMesh(GuiElementRenderState element) {
        RenderPipeline pipeline = element.pipeline().pipeline();
        TextureSetup textureSetup = element.textureSetup();
        ScreenRectangle scissorArea = element.scissorArea();
        if (previousDraw == null
            || pipeline != previousPipeline
            || scissorChanged(scissorArea, previousScissorArea)
            || !Objects.equals(textureSetup, previousTextureSetup)
        ) {
            previousPipeline = pipeline;
            previousTextureSetup = textureSetup;
            previousScissorArea = scissorArea;
            previousDraw = vertexBuffer.appendDraw(
                pipeline.getVertexFormatBinding(0),
                pipeline.getPrimitiveTopology()
            );
            draws.add(new DrawBatch(previousDraw, pipeline, textureSetup, scissorArea));
        }
        element.buildVertices(vertexBuffer.getVertexBuilder(previousDraw));
    }

    private void executeDraw(DrawBatch batch, RenderPass pass) {
        StagedVertexBuffer.ExecuteInfo info = vertexBuffer.getExecuteInfo(batch.draw());
        if (info == null || info.indexCount() <= 0) {
            return;
        }
        CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(batch.pipeline(), pass.activeSubpass());
        if (compiled == null) {
            return;
        }

        ScreenRectangle scissor = batch.scissorArea();
        if (scissor != null) {
            int scale = Math.max(1, captureGuiScale);
            int left = Math.max(0, Math.min(targetWidth, scissor.left() * scale));
            int right = Math.max(0, Math.min(targetWidth, scissor.right() * scale));
            int top = Math.max(0, Math.min(targetHeight, scissor.top() * scale));
            int bottom = Math.max(0, Math.min(targetHeight, scissor.bottom() * scale));
            int scissorW = right - left;
            int scissorH = bottom - top;
            if (scissorW <= 0 || scissorH <= 0) {
                return;
            }
            int scissorY = targetHeight - bottom;
            pass.enableScissor(left, scissorY, scissorW, scissorH);
        } else {
            pass.disableScissor();
        }

        pass.setPipeline(compiled);
        pass.setVertexBuffer(0, info.vertexBuffer().slice());

        TextureSetup ts = batch.textureSetup();
        if (ts != null) {
            if (ts.texure0() != null) {
                pass.setUniform("Sampler0", ts.texure0(), ts.sampler0());
            }
            if (ts.texure1() != null) {
                pass.setUniform("Sampler1", ts.texure1(), ts.sampler1());
            }
            if (ts.texure2() != null) {
                pass.setUniform("Sampler2", ts.texure2(), ts.sampler2());
            }
        }

        pass.setIndexBuffer(info.indexBuffer(), info.indexType());
        pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
    }

    private static boolean scissorChanged(ScreenRectangle current, ScreenRectangle previous) {
        if (current == previous) {
            return false;
        }
        return current == null || !current.equals(previous);
    }

    private void retireActiveTarget() {
        if (targetView != null) {
            pendingRetireViews.add(targetView);
            targetView = null;
        }
        if (targetTexture != null) {
            pendingRetireTextures.add(targetTexture);
            targetTexture = null;
        }
        targetWidth = 0;
        targetHeight = 0;
        needsInitialClear = false;
    }

    private void advanceRetiredTargets() {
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
        closeViews(views);
        views.clear();
    }

    private static void closeViews(List<GpuTextureView> views) {
        for (int i = 0, size = views.size(); i < size; i++) {
            GpuTextureView view = views.get(i);
            if (!view.isClosed()) {
                closeQuietly(view);
            }
        }
    }

    private static void closeAndClearTextures(List<GpuTexture> textures) {
        closeTextures(textures);
        textures.clear();
    }

    private static void closeTextures(List<GpuTexture> textures) {
        for (int i = 0, size = textures.size(); i < size; i++) {
            GpuTexture tex = textures.get(i);
            if (!tex.isClosed()) {
                closeQuietly(tex);
            }
        }
    }

    @Override
    public void close() {
        unregisterLayer(this);
        rebuildPending = false;
        draws.clear();
        renderState.reset();
        retireActiveTarget();
        // Defer target view/texture destruction through the static orphan queue so any
        // OffscreenLayerBlitState already queued on the current frame finishes safely before release.
        List<GpuTextureView> viewsToDefer = new ArrayList<>(retiredViews.size() + pendingRetireViews.size());
        viewsToDefer.addAll(retiredViews);
        viewsToDefer.addAll(pendingRetireViews);
        retiredViews.clear();
        pendingRetireViews.clear();
        List<GpuTexture> texturesToDefer = new ArrayList<>(retiredTextures.size() + pendingRetireTextures.size());
        texturesToDefer.addAll(retiredTextures);
        texturesToDefer.addAll(pendingRetireTextures);
        retiredTextures.clear();
        pendingRetireTextures.clear();
        if (!viewsToDefer.isEmpty() || !texturesToDefer.isEmpty()) {
            enqueueOrphanTargets(viewsToDefer, texturesToDefer);
        }
        closeQuietly(vertexBuffer);
        vertexBuffer = null;
        closeQuietly(projectionMatrixBuffer);
        projectionMatrixBuffer = null;
    }

    private void closeImmediate() {
        unregisterLayer(this);
        rebuildPending = false;
        draws.clear();
        renderState.reset();
        retireActiveTarget();
        // Close every view before closing any backing texture.
        closeAndClearViews(retiredViews);
        closeAndClearViews(pendingRetireViews);
        closeAndClearTextures(retiredTextures);
        closeAndClearTextures(pendingRetireTextures);
        closeQuietly(vertexBuffer);
        vertexBuffer = null;
        closeQuietly(projectionMatrixBuffer);
        projectionMatrixBuffer = null;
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

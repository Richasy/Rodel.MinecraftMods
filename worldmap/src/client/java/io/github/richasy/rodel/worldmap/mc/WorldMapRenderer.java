package io.github.richasy.rodel.worldmap.mc;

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
import io.github.richasy.rodel.worldmap.ui.WorldMapElevationMath;
import io.github.richasy.rodel.worldmap.ui.WorldMapState;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 real-time multi-chunk 3D miniature world-map renderer.
 *
 * <p>Serves two synchronized offscreen views from one shared chunk VBO cache:
 * <ul>
 *   <li><strong>Fullscreen 3D World Map</strong>: viewport-sized interactive terrain spanning
 *       explored chunks across LOD0/LOD1/LOD2 with smooth orbit, pan, zoom, and Y-slice cutaway.</li>
 *   <li><strong>Live Miniature HUD Medallion</strong>: {@code 320x320} sculpted floating tabletop
 *       island around the player updating in real time as blocks change or the player moves.</li>
 * </ul>
 *
 * <p>All Vulkan textures, views, depth targets, and chunk VBOs use deferred 1-frame retirement and
 * deterministic {@link GpuResourceRegistry#registerCloseable(AutoCloseable)} cleanup for 0 leaks.
 */
public final class WorldMapRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-WorldMap");

    public static final int MINIMAP_TARGET_SIZE = 320;
    private static final int MAX_FULLSCREEN_W = 1600;
    private static final int MAX_FULLSCREEN_H = 1000;
    private static final int MAX_GPU_CHUNKS = 384;
    private static final int MAX_UPLOADS_PER_FRAME = 18;
    private static final float MINIMAP_CLIP_RADIUS = 16.5f;
    private static final Vector4f CLEAR_TRANSPARENT = new Vector4f(0f, 0f, 0f, 0f);

    private static volatile WorldMapRenderer instance;

    private record ChunkMeshKey(int cx, int cz, int lod, boolean cutaway, int sliceY) {}

    private static final class GpuChunkMesh {
        GpuBuffer opaqueVbo;
        int opaqueCount;
        GpuBuffer translucentVbo;
        int translucentCount;
        long contentHash;

        void retireInto(List<GpuBuffer> retireList) {
            if (opaqueVbo != null) {
                retireList.add(opaqueVbo);
                opaqueVbo = null;
            }
            if (translucentVbo != null) {
                retireList.add(translucentVbo);
                translucentVbo = null;
            }
            opaqueCount = 0;
            translucentCount = 0;
        }
    }

    private record FullscreenRequest(
        int targetW,
        int targetH,
        double focusX,
        double focusY,
        double focusZ,
        float yawDeg,
        float pitchDeg,
        float zoomBlocks,
        boolean cutaway,
        int sliceY,
        boolean drainWater,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast,
        double playerX,
        double playerY,
        double playerZ,
        float playerYawDeg,
        byte dimensionKind,
        List<WorldMapState.WaypointEntry> waypoints
    ) {}

    private record MinimapRequest(
        double playerX,
        double playerY,
        double playerZ,
        float playerYawDeg,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast,
        byte dimensionKind,
        boolean cutaway,
        int sliceY
    ) {}

    private final Map<ChunkMeshKey, WorldMapChunkMesher.BuiltChunkMesh> readyMeshes = new ConcurrentHashMap<>();
    private final Set<ChunkMeshKey> inFlightMeshes = ConcurrentHashMap.newKeySet();
    private final Map<ChunkMeshKey, GpuChunkMesh> gpuChunks = new LinkedHashMap<>(128, 0.75f, true);

    // Deferred GPU retirement queues (views closed before textures; buffers retired 1 frame late).
    private final List<GpuTextureView> pendingRetireViews = new ArrayList<>();
    private final List<GpuTexture> pendingRetireTextures = new ArrayList<>();
    private final List<GpuBuffer> pendingRetireBuffers = new ArrayList<>();
    private final List<GpuTextureView> retiredViews = new ArrayList<>();
    private final List<GpuTexture> retiredTextures = new ArrayList<>();
    private final List<GpuBuffer> retiredBuffers = new ArrayList<>();

    // Fullscreen offscreen target
    private GpuTexture fsColorTexture;
    private GpuTextureView fsColorView;
    private GpuTexture fsDepthTexture;
    private GpuTextureView fsDepthView;
    private int fsWidth;
    private int fsHeight;
    private boolean fsRenderedOnce;
    private volatile String activeLodSummary = "LOD0";
    private volatile List<WorldMapState.ProjectedPin> lastProjectedPins = List.of();

    // Live corner miniature HUD target (320x320)
    private GpuTexture miniColorTexture;
    private GpuTextureView miniColorView;
    private GpuTexture miniDepthTexture;
    private GpuTextureView miniDepthView;
    private boolean miniRenderedOnce;

    // Smoothed terrain-anchored vertical focus so flying high in Creative mode never drops
    // terrain below the medallion plinth or out of the fullscreen 3D camera frustum.
    private double smoothedMinimapAnchorY;
    private boolean minimapAnchorInitialized;
    private boolean lastMinimapCutaway;
    private float lastMinimapTimeSeconds;
    private double smoothedFullscreenFocusY;
    private boolean fullscreenFocusInitialized;
    private boolean lastFullscreenCutaway;
    private float lastFullscreenTimeSeconds;

    private @Nullable FullscreenRequest pendingFullscreen;
    private @Nullable MinimapRequest pendingMinimap;
    private boolean registeredInGpuRegistry;

    private WorldMapRenderer() {}

    public static WorldMapRenderer get() {
        if (instance == null) {
            synchronized (WorldMapRenderer.class) {
                if (instance == null) {
                    instance = new WorldMapRenderer();
                }
            }
        }
        return instance;
    }

    private void ensureRegistered() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_world_map_3d", 34, this::runPreGuiPass);
            GpuResourceRegistry.registerCloseable(this::close);
        }
    }

    public String activeLodSummary() {
        return activeLodSummary;
    }

    public List<WorldMapState.ProjectedPin> lastProjectedPins() {
        return lastProjectedPins;
    }

    public double lastMinimapAnchorY() {
        return smoothedMinimapAnchorY;
    }

    public double lastFullscreenFocusY() {
        return smoothedFullscreenFocusY;
    }

    public void invalidateAllChunks() {
        readyMeshes.clear();
        inFlightMeshes.clear();
        for (GpuChunkMesh mesh : gpuChunks.values()) {
            mesh.retireInto(pendingRetireBuffers);
        }
        gpuChunks.clear();
        minimapAnchorInitialized = false;
        fullscreenFocusInitialized = false;
    }

    public @Nullable GpuTextureView requestFullscreenFrame(
        int physW,
        int physH,
        double focusX,
        double focusY,
        double focusZ,
        float yawDeg,
        float pitchDeg,
        float zoomBlocks,
        boolean cutaway,
        int sliceY,
        boolean drainWater,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast,
        double playerX,
        double playerY,
        double playerZ,
        float playerYawDeg,
        byte dimensionKind,
        List<WorldMapState.WaypointEntry> waypoints
    ) {
        ensureRegistered();
        int clampedW = Math.max(64, Math.min(MAX_FULLSCREEN_W, physW));
        int clampedH = Math.max(64, Math.min(MAX_FULLSCREEN_H, physH));
        this.pendingFullscreen = new FullscreenRequest(
            clampedW, clampedH,
            focusX, focusY, focusZ,
            yawDeg, pitchDeg, zoomBlocks,
            cutaway, sliceY, drainWater, timeSeconds,
            lightTheme, highContrast,
            playerX, playerY, playerZ, playerYawDeg,
            dimensionKind,
            waypoints != null ? List.copyOf(waypoints) : List.of()
        );
        if (fsRenderedOnce && fsColorView != null && !fsColorView.isClosed()) {
            return fsColorView;
        }
        return null;
    }

    public @Nullable GpuTextureView requestMinimapFrame(
        double playerX,
        double playerY,
        double playerZ,
        float playerYawDeg,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast,
        byte dimensionKind,
        boolean cutaway,
        int sliceY
    ) {
        ensureRegistered();
        this.pendingMinimap = new MinimapRequest(
            playerX, playerY, playerZ, playerYawDeg,
            timeSeconds, lightTheme, highContrast,
            dimensionKind, cutaway, sliceY
        );
        if (miniRenderedOnce && miniColorView != null && !miniColorView.isClosed()) {
            return miniColorView;
        }
        return null;
    }

    private void runPreGuiPass() {
        advanceRetiredResources();

        FullscreenRequest fsReq = pendingFullscreen;
        MinimapRequest miniReq = pendingMinimap;
        pendingFullscreen = null;
        pendingMinimap = null;

        if (fsReq == null && miniReq == null && readyMeshes.isEmpty()) {
            return;
        }
        if (!WorldMapPipelines.available()) {
            return;
        }
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }

        uploadReadyMeshes(device);

        CompiledRenderPipeline opaquePipe = RenderSystem.getCompiledPipelineNullable(
            WorldMapPipelines.WORLDMAP_3D_OPAQUE,
            RenderPassLayouts.COLOR_DEPTH.subpass(0)
        );
        CompiledRenderPipeline transPipe = WorldMapPipelines.translucentAvailable()
            ? RenderSystem.getCompiledPipelineNullable(
                WorldMapPipelines.WORLDMAP_3D_TRANSLUCENT,
                RenderPassLayouts.COLOR_DEPTH.subpass(0)
            )
            : null;
        if (opaquePipe == null) {
            return;
        }

        boolean zZeroToOne = device.getDeviceInfo() != null && device.getDeviceInfo().isZZeroToOne();
        CommandEncoder encoder = device.createCommandEncoder();

        if (fsReq != null) {
            renderFullscreenPass(device, encoder, opaquePipe, transPipe, zZeroToOne, fsReq);
        }
        if (miniReq != null) {
            renderMinimapPass(device, encoder, opaquePipe, transPipe, zZeroToOne, miniReq);
        }
    }

    private void renderFullscreenPass(
        GpuDevice device,
        CommandEncoder encoder,
        CompiledRenderPipeline opaquePipe,
        @Nullable CompiledRenderPipeline transPipe,
        boolean zZeroToOne,
        FullscreenRequest req
    ) {
        ensureFullscreenTargets(device, req.targetW(), req.targetH());
        if (fsColorView == null || fsDepthView == null) {
            return;
        }

        float aspect = (float) fsWidth / (float) Math.max(1, fsHeight);
        float pitchT = Math.max(0f, Math.min(1f, (req.pitchDeg() - 25f) / 60f));
        float fovDeg = 28.0f - pitchT * 10.0f;
        float fovRad = (float) Math.toRadians(fovDeg);
        float dist = Math.max(24f, req.zoomBlocks() / (float) Math.tan(fovRad * 0.5f));
        float nearPlane = Math.max(1.5f, dist * 0.04f);
        float farPlane = Math.max(600f, dist + req.zoomBlocks() * 4.5f + 220f);

        float pitchRad = (float) Math.toRadians(req.pitchDeg());
        float yawRad = (float) Math.toRadians(req.yawDeg());
        Matrix4f proj = new Matrix4f().perspective(fovRad, aspect, nearPlane, farPlane, zZeroToOne);
        Matrix4f view = new Matrix4f()
            .translate(0f, 0f, -dist)
            .rotateX(pitchRad)
            .rotateY(-yawRad);
        Matrix4f mvp = new Matrix4f(proj).mul(view);

        float camX = (float) (dist * Math.cos(pitchRad) * Math.sin(yawRad));
        float camY = (float) (dist * Math.sin(pitchRad));
        float camZ = (float) (dist * Math.cos(pitchRad) * Math.cos(yawRad));

        int focusCx = ((int) Math.floor(req.focusX())) >> 4;
        int focusCz = ((int) Math.floor(req.focusZ())) >> 4;
        int visibleRadiusChunks = Math.max(3, Math.min(18, (int) Math.ceil((req.zoomBlocks() * Math.max(1.1f, aspect)) / 16.0) + 2));

        WorldMapService service = WorldMapService.get();
        double targetFocusY = service.estimateFocusTerrainY(
            req.focusX(), req.focusZ(), req.cutaway(), req.sliceY(), req.focusY()
        );
        float fsDt = fullscreenFocusInitialized
            ? Math.max(0f, req.timeSeconds() - lastFullscreenTimeSeconds)
            : 0f;
        boolean fsSnap = req.highContrast() || (fullscreenFocusInitialized && lastFullscreenCutaway != req.cutaway());
        double effectiveFocusY = WorldMapElevationMath.smoothAnchorY(
            smoothedFullscreenFocusY,
            targetFocusY,
            fsDt,
            fullscreenFocusInitialized,
            fsSnap
        );
        smoothedFullscreenFocusY = effectiveFocusY;
        fullscreenFocusInitialized = true;
        lastFullscreenCutaway = req.cutaway();
        lastFullscreenTimeSeconds = req.timeSeconds();

        List<ChunkDrawItem> drawList = new ArrayList<>();
        boolean usedLod0 = false;
        boolean usedLod1 = false;
        boolean usedLod2 = false;

        for (int dz = -visibleRadiusChunks; dz <= visibleRadiusChunks; dz++) {
            for (int dx = -visibleRadiusChunks; dx <= visibleRadiusChunks; dx++) {
                int cx = focusCx + dx;
                int cz = focusCz + dz;
                WorldMapChunkSnapshot snap = req.cutaway()
                    ? service.cutawayChunk(cx, cz)
                    : service.surfaceChunk(cx, cz);
                if (snap == null) {
                    continue;
                }
                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                int lod = chooseLod(cheb, req.zoomBlocks(), req.cutaway());
                if (lod == 0) usedLod0 = true;
                else if (lod == 1) usedLod1 = true;
                else usedLod2 = true;

                GpuChunkMesh gpu = requestOrGetChunkMesh(snap, lod);
                if (gpu != null && (gpu.opaqueCount > 0 || gpu.translucentCount > 0)) {
                    float offX = (float) ((cx << 4) - req.focusX());
                    float offY = (float) (-effectiveFocusY);
                    float offZ = (float) ((cz << 4) - req.focusZ());
                    float lodStep = lod == 2 ? 4f : (lod == 1 ? 2f : 1f);
                    drawList.add(new ChunkDrawItem(gpu, offX, offY, offZ, lodStep));
                }
            }
        }
        activeLodSummary = formatLodSummary(usedLod0, usedLod1, usedLod2);

        // Build dynamic overlay batch (live player figurine + 3D waypoint beacons) in focus-relative space.
        WorldMapChunkMesher.VertexWriter dynWriter = new WorldMapChunkMesher.VertexWriter(512);
        WorldMapService.ColumnElevation fsPlayerCol = service.sampleColumnElevation(
            req.playerX(), req.playerZ(), req.cutaway()
        );
        WorldMapElevationMath.PlayerVerticalPose fsPlayerPose = WorldMapElevationMath.computeFullscreenPlayerDisplay(
            req.playerY(),
            fsPlayerCol.surfaceTopY(),
            fsPlayerCol.valid(),
            effectiveFocusY,
            req.zoomBlocks()
        );
        float fsPlayerRelX = (float) (req.playerX() - req.focusX());
        float fsPlayerRelZ = (float) (req.playerZ() - req.focusZ());
        float fsPlayerScale = Math.max(1.35f, Math.min(3.2f, req.zoomBlocks() / 42f));
        if (fsPlayerPose.showTether()) {
            emitAltitudeTether(
                dynWriter,
                fsPlayerRelX,
                fsPlayerPose.groundRelY(),
                fsPlayerPose.figureRelY(),
                fsPlayerRelZ,
                Math.max(1.0f, fsPlayerScale * 0.8f)
            );
        }
        emitPlayerMinifigure(
            dynWriter,
            fsPlayerRelX,
            fsPlayerPose.figureRelY(),
            fsPlayerRelZ,
            req.playerYawDeg(),
            fsPlayerScale
        );

        List<WorldMapState.ProjectedPin> projected = new ArrayList<>(req.waypoints().size() + 1);
        float beaconScale = Math.max(1.0f, Math.min(3.2f, req.zoomBlocks() / 52f));
        for (WorldMapState.WaypointEntry wp : req.waypoints()) {
            if (!wp.visible()) {
                continue;
            }
            int surfaceY = service.estimateTerrainHeight(wp.x(), wp.z(), wp.y());
            int pinY = req.cutaway() ? Math.min(req.sliceY(), wp.y()) : Math.max(wp.y(), surfaceY);
            float rx = (float) (wp.x() + 0.5 - req.focusX());
            float ry = (float) (pinY - effectiveFocusY);
            float rz = (float) (wp.z() + 0.5 - req.focusZ());
            emitWaypointBeacon(dynWriter, rx, ry, rz, wp.colorRgb(), beaconScale);

            Vector4f clip = new Vector4f(rx, ry + 4.5f * beaconScale, rz, 1.0f).mul(mvp);
            if (clip.w > 0.05f) {
                float nx = (clip.x / clip.w) * 0.5f + 0.5f;
                float ny = 0.5f - (clip.y / clip.w) * 0.5f;
                projected.add(new WorldMapState.ProjectedPin(
                    wp.id(), wp.name(), wp.x(), pinY, wp.z(), wp.colorRgb(), nx, ny, true, false
                ));
            }
        }
        lastProjectedPins = projected;

        GpuBufferSlice dynSlice = dynWriter.vertexCount() > 0
            ? encoder.transientMemory().uploadStaging(dynWriter.toDirectByteBuffer(), 16L, GpuBuffer.USAGE_VERTEX)
            : null;

        float fogRadius = Math.max(48f, visibleRadiusChunks * 16f);
        GpuBufferSlice frameUbo = uploadFrameUniforms(
            encoder, mvp, camX, camY, camZ,
            req.dimensionKind(), fogRadius, 0f, req.timeSeconds(),
            req.cutaway(), req.drainWater(), req.lightTheme(), req.highContrast()
        );
        GpuBufferSlice zeroChunkUbo = uploadChunkUniforms(encoder, 0f, 0f, 0f, 1f);
        GpuBufferSlice[] chunkUbos = new GpuBufferSlice[drawList.size()];
        for (int i = 0; i < drawList.size(); i++) {
            ChunkDrawItem item = drawList.get(i);
            chunkUbos[i] = uploadChunkUniforms(encoder, item.offX, item.offY, item.offZ, item.lodStep);
        }

        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_worldmap_fullscreen_3d",
            RenderPassLayouts.COLOR_DEPTH,
            fsColorView,
            Optional.of(CLEAR_TRANSPARENT),
            fsDepthView,
            OptionalDouble.of(1.0)
        )) {
            // Pass 1: Opaque terrain chunks
            pass.setPipeline(opaquePipe);
            pass.setUniform("WorldMapFrameUniforms", frameUbo);
            for (int i = 0; i < drawList.size(); i++) {
                ChunkDrawItem item = drawList.get(i);
                if (item.mesh.opaqueVbo != null && item.mesh.opaqueCount > 0 && !item.mesh.opaqueVbo.isClosed()) {
                    pass.setUniform("WorldMapChunkUniforms", chunkUbos[i]);
                    pass.setVertexBuffer(0, item.mesh.opaqueVbo.slice());
                    pass.draw(item.mesh.opaqueCount, 1, 0, 0);
                }
            }

            // Dynamic player figurine + 3D waypoint beacons
            if (dynSlice != null && dynWriter.vertexCount() > 0) {
                pass.setUniform("WorldMapChunkUniforms", zeroChunkUbo);
                pass.setVertexBuffer(0, dynSlice);
                pass.draw(dynWriter.vertexCount(), 1, 0, 0);
            }

            // Pass 2: Premultiplied translucent water & glass (shader discards water when drainWater is active)
            if (transPipe != null) {
                pass.setPipeline(transPipe);
                pass.setUniform("WorldMapFrameUniforms", frameUbo);
                for (int i = 0; i < drawList.size(); i++) {
                    ChunkDrawItem item = drawList.get(i);
                    if (item.mesh.translucentVbo != null && item.mesh.translucentCount > 0 && !item.mesh.translucentVbo.isClosed()) {
                        pass.setUniform("WorldMapChunkUniforms", chunkUbos[i]);
                        pass.setVertexBuffer(0, item.mesh.translucentVbo.slice());
                        pass.draw(item.mesh.translucentCount, 1, 0, 0);
                    }
                }
            }
        }
        fsRenderedOnce = true;
    }

    private void renderMinimapPass(
        GpuDevice device,
        CommandEncoder encoder,
        CompiledRenderPipeline opaquePipe,
        @Nullable CompiledRenderPipeline transPipe,
        boolean zZeroToOne,
        MinimapRequest req
    ) {
        ensureMinimapTargets(device);
        if (miniColorView == null || miniDepthView == null) {
            return;
        }

        float fovRad = (float) Math.toRadians(26.5);
        float pitchRad = (float) Math.toRadians(35.0);
        // Classic architectural 3/4 isometric turntable angle matching the World Hub figurine.
        float yawRad = (float) Math.toRadians(-38.0);
        float dist = 104.0f;

        Matrix4f proj = new Matrix4f().perspective(fovRad, 1.0f, 4.0f, 260.0f, zZeroToOne);
        Matrix4f view = new Matrix4f()
            .translate(0f, -1.2f, -dist)
            .rotateX(pitchRad)
            .rotateY(-yawRad);
        Matrix4f mvp = new Matrix4f(proj).mul(view);

        float camX = (float) (dist * Math.cos(pitchRad) * Math.sin(yawRad));
        float camY = (float) (dist * Math.sin(pitchRad));
        float camZ = (float) (dist * Math.cos(pitchRad) * Math.cos(yawRad));

        int centerCx = ((int) Math.floor(req.playerX())) >> 4;
        int centerCz = ((int) Math.floor(req.playerZ())) >> 4;
        WorldMapService service = WorldMapService.get();
        WorldMapService.MedallionElevationSample elev = service.sampleMedallionElevation(
            req.playerX(),
            req.playerZ(),
            MINIMAP_CLIP_RADIUS - 1.0,
            req.cutaway(),
            req.sliceY(),
            req.playerY()
        );
        float miniDt = minimapAnchorInitialized
            ? Math.max(0f, req.timeSeconds() - lastMinimapTimeSeconds)
            : 0f;
        boolean miniSnap = req.highContrast() || (minimapAnchorInitialized && lastMinimapCutaway != req.cutaway());
        double anchorY = WorldMapElevationMath.smoothAnchorY(
            smoothedMinimapAnchorY,
            elev.targetAnchorY(),
            miniDt,
            minimapAnchorInitialized,
            miniSnap
        );
        smoothedMinimapAnchorY = anchorY;
        minimapAnchorInitialized = true;
        lastMinimapCutaway = req.cutaway();
        lastMinimapTimeSeconds = req.timeSeconds();

        List<ChunkDrawItem> drawList = new ArrayList<>(25);

        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                int cx = centerCx + dx;
                int cz = centerCz + dz;
                WorldMapChunkSnapshot snap = req.cutaway()
                    ? service.cutawayChunk(cx, cz)
                    : service.surfaceChunk(cx, cz);
                if (snap == null) {
                    continue;
                }
                GpuChunkMesh gpu = requestOrGetChunkMesh(snap, 0);
                if (gpu != null && (gpu.opaqueCount > 0 || gpu.translucentCount > 0)) {
                    float offX = (float) ((cx << 4) - req.playerX());
                    float offY = (float) (-anchorY);
                    float offZ = (float) ((cz << 4) - req.playerZ());
                    drawList.add(new ChunkDrawItem(gpu, offX, offY, offZ, 1f));
                }
            }
        }

        WorldMapChunkMesher.VertexWriter dynWriter = new WorldMapChunkMesher.VertexWriter(768);
        emitMedallionPlinth(dynWriter, MINIMAP_CLIP_RADIUS + 0.65f, -5.5f, req.dimensionKind());
        WorldMapElevationMath.PlayerVerticalPose miniPose = WorldMapElevationMath.computeMinimapPlayerDisplay(
            req.playerY(),
            elev.playerGroundTopY(),
            elev.playerVisualTopY(),
            elev.hasPlayerGround(),
            anchorY
        );
        if (miniPose.showTether()) {
            emitAltitudeTether(dynWriter, 0f, miniPose.groundRelY(), miniPose.figureRelY(), 0f, 1.15f);
        }
        emitPlayerMinifigure(dynWriter, 0f, miniPose.figureRelY(), 0f, req.playerYawDeg(), 1.55f);

        GpuBufferSlice dynSlice = encoder.transientMemory().uploadStaging(dynWriter.toDirectByteBuffer(), 16L, GpuBuffer.USAGE_VERTEX);
        GpuBufferSlice frameUbo = uploadFrameUniforms(
            encoder, mvp, camX, camY, camZ,
            req.dimensionKind(), MINIMAP_CLIP_RADIUS, 1.0f, req.timeSeconds(),
            req.cutaway(), false, req.lightTheme(), req.highContrast()
        );
        GpuBufferSlice zeroChunkUbo = uploadChunkUniforms(encoder, 0f, 0f, 0f, 1f);
        GpuBufferSlice[] chunkUbos = new GpuBufferSlice[drawList.size()];
        for (int i = 0; i < drawList.size(); i++) {
            ChunkDrawItem item = drawList.get(i);
            chunkUbos[i] = uploadChunkUniforms(encoder, item.offX, item.offY, item.offZ, item.lodStep);
        }

        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_worldmap_minimap_3d",
            RenderPassLayouts.COLOR_DEPTH,
            miniColorView,
            Optional.of(CLEAR_TRANSPARENT),
            miniDepthView,
            OptionalDouble.of(1.0)
        )) {
            pass.setPipeline(opaquePipe);
            pass.setUniform("WorldMapFrameUniforms", frameUbo);
            for (int i = 0; i < drawList.size(); i++) {
                ChunkDrawItem item = drawList.get(i);
                if (item.mesh.opaqueVbo != null && item.mesh.opaqueCount > 0 && !item.mesh.opaqueVbo.isClosed()) {
                    pass.setUniform("WorldMapChunkUniforms", chunkUbos[i]);
                    pass.setVertexBuffer(0, item.mesh.opaqueVbo.slice());
                    pass.draw(item.mesh.opaqueCount, 1, 0, 0);
                }
            }

            pass.setUniform("WorldMapChunkUniforms", zeroChunkUbo);
            pass.setVertexBuffer(0, dynSlice);
            pass.draw(dynWriter.vertexCount(), 1, 0, 0);

            if (transPipe != null) {
                pass.setPipeline(transPipe);
                pass.setUniform("WorldMapFrameUniforms", frameUbo);
                for (int i = 0; i < drawList.size(); i++) {
                    ChunkDrawItem item = drawList.get(i);
                    if (item.mesh.translucentVbo != null && item.mesh.translucentCount > 0 && !item.mesh.translucentVbo.isClosed()) {
                        pass.setUniform("WorldMapChunkUniforms", chunkUbos[i]);
                        pass.setVertexBuffer(0, item.mesh.translucentVbo.slice());
                        pass.draw(item.mesh.translucentCount, 1, 0, 0);
                    }
                }
            }
        }
        miniRenderedOnce = true;
    }

    private record ChunkDrawItem(GpuChunkMesh mesh, float offX, float offY, float offZ, float lodStep) {}

    private @Nullable GpuChunkMesh requestOrGetChunkMesh(WorldMapChunkSnapshot snap, int lod) {
        ChunkMeshKey key = new ChunkMeshKey(snap.chunkX(), snap.chunkZ(), lod, snap.cutaway(), snap.sliceY());
        GpuChunkMesh existing = gpuChunks.get(key);
        if (existing != null && existing.contentHash == snap.contentHash()) {
            return existing;
        }
        if (inFlightMeshes.add(key)) {
            CompletableFuture.runAsync(() -> {
                try {
                    WorldMapChunkMesher.BuiltChunkMesh built = WorldMapChunkMesher.build(snap, lod);
                    readyMeshes.put(key, built);
                } catch (Exception e) {
                    LOGGER.debug("Failed meshing worldmap chunk ({},{}) lod={}: {}", snap.chunkX(), snap.chunkZ(), lod, e.getMessage());
                } finally {
                    inFlightMeshes.remove(key);
                }
            }, Util.backgroundExecutor());
        }
        return existing;
    }

    private void uploadReadyMeshes(GpuDevice device) {
        if (readyMeshes.isEmpty()) {
            return;
        }
        int uploaded = 0;
        Iterator<Map.Entry<ChunkMeshKey, WorldMapChunkMesher.BuiltChunkMesh>> it = readyMeshes.entrySet().iterator();
        while (it.hasNext() && uploaded < MAX_UPLOADS_PER_FRAME) {
            Map.Entry<ChunkMeshKey, WorldMapChunkMesher.BuiltChunkMesh> entry = it.next();
            ChunkMeshKey key = entry.getKey();
            WorldMapChunkMesher.BuiltChunkMesh built = entry.getValue();
            it.remove();

            GpuChunkMesh old = gpuChunks.remove(key);
            if (old != null) {
                old.retireInto(pendingRetireBuffers);
            }
            evictExcessGpuChunks();

            GpuChunkMesh next = new GpuChunkMesh();
            next.contentHash = built.contentHash();
            if (built.opaqueVertexCount() > 0) {
                next.opaqueVbo = device.createBuffer(
                    () -> "rodel_wm_op_" + key.cx() + "_" + key.cz() + "_l" + key.lod(),
                    GpuBuffer.USAGE_VERTEX,
                    built.opaqueData()
                );
                next.opaqueCount = built.opaqueVertexCount();
            }
            if (built.translucentVertexCount() > 0) {
                next.translucentVbo = device.createBuffer(
                    () -> "rodel_wm_tr_" + key.cx() + "_" + key.cz() + "_l" + key.lod(),
                    GpuBuffer.USAGE_VERTEX,
                    built.translucentData()
                );
                next.translucentCount = built.translucentVertexCount();
            }
            gpuChunks.put(key, next);
            uploaded++;
        }
    }

    private void evictExcessGpuChunks() {
        if (gpuChunks.size() < MAX_GPU_CHUNKS) {
            return;
        }
        Iterator<Map.Entry<ChunkMeshKey, GpuChunkMesh>> it = gpuChunks.entrySet().iterator();
        while (it.hasNext() && gpuChunks.size() >= MAX_GPU_CHUNKS) {
            Map.Entry<ChunkMeshKey, GpuChunkMesh> oldest = it.next();
            oldest.getValue().retireInto(pendingRetireBuffers);
            it.remove();
        }
    }

    private static GpuBufferSlice uploadFrameUniforms(
        CommandEncoder encoder,
        Matrix4f mvp,
        float camX,
        float camY,
        float camZ,
        byte dimensionKind,
        float clipRadius,
        float clipMode,
        float timeSeconds,
        boolean cutaway,
        boolean drainWater,
        boolean lightTheme,
        boolean highContrast
    ) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(176);
            mvp.get(0, ubo);
            ubo.position(64);
            // LightDir + ambientBoost
            ubo.putFloat(-0.38f).putFloat(0.84f).putFloat(0.40f).putFloat(lightTheme ? 0.62f : 0.50f);
            // KeyColor + lightTheme
            if (lightTheme) {
                ubo.putFloat(1.00f).putFloat(0.97f).putFloat(0.88f).putFloat(1f);
                ubo.putFloat(0.76f).putFloat(0.88f).putFloat(1.00f).putFloat(highContrast ? 1f : 0f);
            } else {
                ubo.putFloat(1.00f).putFloat(0.94f).putFloat(0.82f).putFloat(0f);
                ubo.putFloat(0.62f).putFloat(0.84f).putFloat(1.00f).putFloat(highContrast ? 1f : 0f);
            }
            // CameraPos + dimensionKind
            ubo.putFloat(camX).putFloat(camY).putFloat(camZ).putFloat((float) dimensionKind);
            // ExtraParams (clipRadius, clipMode, timeSeconds, renderFlags: bit0=cutaway, bit1=drainWater)
            float renderFlags = (cutaway ? 1f : 0f) + (drainWater ? 2f : 0f);
            ubo.putFloat(clipRadius).putFloat(clipMode).putFloat(timeSeconds).putFloat(renderFlags);
            // FogColor + fogStrength
            if (dimensionKind == WorldMapMaterials.DIM_NETHER) {
                ubo.putFloat(0.22f).putFloat(0.11f).putFloat(0.12f).putFloat(0.72f);
            } else if (dimensionKind == WorldMapMaterials.DIM_END) {
                ubo.putFloat(0.08f).putFloat(0.07f).putFloat(0.14f).putFloat(0.76f);
            } else if (lightTheme) {
                ubo.putFloat(0.86f).putFloat(0.90f).putFloat(0.95f).putFloat(0.62f);
            } else {
                ubo.putFloat(0.09f).putFloat(0.12f).putFloat(0.17f).putFloat(0.68f);
            }
            ubo.flip();
            return encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }
    }

    private static GpuBufferSlice uploadChunkUniforms(
        CommandEncoder encoder,
        float offX,
        float offY,
        float offZ,
        float lodStep
    ) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(16);
            ubo.putFloat(offX).putFloat(offY).putFloat(offZ).putFloat(lodStep);
            ubo.flip();
            return encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }
    }

    private static void emitPlayerMinifigure(
        WorldMapChunkMesher.VertexWriter w,
        float cx,
        float cy,
        float cz,
        float yawDeg,
        float scale
    ) {
        double rad = Math.toRadians(-yawDeg);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);

        // Grounded directional chevron ring around player feet
        emitRotatedBox(w, cx, cy + 0.08f, cz, cos, sin, -0.55f * scale, 0f, -0.55f * scale, 0.55f * scale, 0.14f * scale, 0.55f * scale, 0xE6E0D4, 1.0f, WorldMapMaterials.MAT_METAL);
        // Forward heading pointer nose (+Z in MC yaw=0 facing South)
        emitRotatedBox(w, cx, cy + 0.12f, cz, cos, sin, -0.22f * scale, 0f, 0.45f * scale, 0.22f * scale, 0.22f * scale, 0.92f * scale, 0xE85D4A, 1.0f, WorldMapMaterials.MAT_EMISSIVE);
        // Legs
        emitRotatedBox(w, cx, cy + 0.14f, cz, cos, sin, -0.28f * scale, 0f, -0.18f * scale, 0.28f * scale, 0.68f * scale, 0.18f * scale, 0x3558A8, 1.0f, WorldMapMaterials.MAT_PLAYER);
        // Torso
        emitRotatedBox(w, cx, cy + 0.14f, cz, cos, sin, -0.32f * scale, 0.68f * scale, -0.20f * scale, 0.32f * scale, 1.42f * scale, 0.20f * scale, 0x32B8C6, 1.0f, WorldMapMaterials.MAT_PLAYER);
        // Head
        emitRotatedBox(w, cx, cy + 0.14f, cz, cos, sin, -0.28f * scale, 1.44f * scale, -0.28f * scale, 0.28f * scale, 2.02f * scale, 0.28f * scale, 0xF0C090, 1.0f, WorldMapMaterials.MAT_PLAYER);
        // Hair crown
        emitRotatedBox(w, cx, cy + 0.14f, cz, cos, sin, -0.30f * scale, 1.94f * scale, -0.30f * scale, 0.30f * scale, 2.12f * scale, 0.30f * scale, 0x4E3622, 1.0f, WorldMapMaterials.MAT_PLAYER);
    }

    private static void emitAltitudeTether(
        WorldMapChunkMesher.VertexWriter w,
        float cx,
        float groundY,
        float figureY,
        float cz,
        float scale
    ) {
        if (figureY <= groundY + 0.6f) {
            return;
        }
        // Ground footprint anchor plate directly beneath the airborne player.
        float padR = 0.56f * scale;
        w.box(
            cx - padR, groundY + 0.04f, cz - padR,
            cx + padR, groundY + 0.16f * scale, cz + padR,
            0xE6E0D4, 0.96f, 1.0f, WorldMapMaterials.MAT_METAL, 0.12f, 1f
        );
        // Slim vertical architectural plumb-line linking the hovering avatar to the ground below.
        float mastR = 0.10f * scale;
        w.box(
            cx - mastR, groundY + 0.14f * scale, cz - mastR,
            cx + mastR, figureY + 0.08f, cz + mastR,
            0xE6E0D4, 0.96f, 1.0f, WorldMapMaterials.MAT_METAL, 0.22f, 1f
        );
    }

    private static void emitWaypointBeacon(
        WorldMapChunkMesher.VertexWriter w,
        float cx,
        float cy,
        float cz,
        int colorRgb,
        float scale
    ) {
        // Dark architectural pedestal
        w.box(cx - 0.55f * scale, cy, cz - 0.55f * scale, cx + 0.55f * scale, cy + 0.45f * scale, cz + 0.55f * scale, 0x262B34, 0.98f, 1.0f, WorldMapMaterials.MAT_PLINTH, 0f, 2f);
        // Tall slender beacon mast
        w.box(cx - 0.16f * scale, cy + 0.45f * scale, cz - 0.16f * scale, cx + 0.16f * scale, cy + 3.4f * scale, cz + 0.16f * scale, 0xE6E0D4, 1.0f, 1.0f, WorldMapMaterials.MAT_METAL, 0.2f, 1f);
        // Glowing colored crown diamond block
        w.box(cx - 0.48f * scale, cy + 3.1f * scale, cz - 0.48f * scale, cx + 0.48f * scale, cy + 4.05f * scale, cz + 0.48f * scale, colorRgb & 0xFFFFFF, 1.0f, 1.0f, WorldMapChunkSnapshot.MAT_WAYPOINT_BEACON, 0.9f, 1f);
    }

    private static void emitMedallionPlinth(
        WorldMapChunkMesher.VertexWriter w,
        float radius,
        float baseY,
        byte dimensionKind
    ) {
        int trayMain = dimensionKind == WorldMapMaterials.DIM_NETHER ? 0x35252C : 0x262B34;
        int trayRim = dimensionKind == WorldMapMaterials.DIM_NETHER ? 0x46313A : 0x353D49;
        int segments = 24;
        float innerR = radius - 0.7f;
        float topY = baseY + 0.4f;
        float botY = baseY - 2.4f;
        float rimTopY = baseY + 1.15f;

        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos((a0 + a1) * 0.5);
            float nz = (float) Math.sin((a0 + a1) * 0.5);

            // Outer cylindrical plinth skirt wall
            w.quad(
                c0 * radius, botY, s0 * radius, 0.88f,
                c1 * radius, botY, s1 * radius, 0.88f,
                c1 * radius, rimTopY, s1 * radius, 0.98f,
                c0 * radius, rimTopY, s0 * radius, 0.98f,
                nx, 0f, nz, trayRim, WorldMapMaterials.MAT_PLINTH, 0.92f, 0f, 2f
            );
            // Top architectural rim lip
            w.quad(
                c0 * innerR, rimTopY, s0 * innerR, 0.98f,
                c0 * radius, rimTopY, s0 * radius, 1.0f,
                c1 * radius, rimTopY, s1 * radius, 1.0f,
                c1 * innerR, rimTopY, s1 * innerR, 0.98f,
                0f, 1f, 0f, trayRim, WorldMapMaterials.MAT_PLINTH, 1.0f, 0f, 2f
            );
            // Solid floor slab inside medallion tray (prevents holes if caves/cliffs drop below baseY)
            w.quad(
                0f, topY, 0f, 0.86f,
                c0 * innerR, topY, s0 * innerR, 0.86f,
                c1 * innerR, topY, s1 * innerR, 0.86f,
                0f, topY, 0f, 0.86f,
                0f, 1f, 0f, trayMain, WorldMapMaterials.MAT_PLINTH, 0.80f, 0f, 2f
            );
        }
    }

    private static void emitRotatedBox(
        WorldMapChunkMesher.VertexWriter w,
        float cx, float cy, float cz,
        float cosYaw, float sinYaw,
        float lx0, float ly0, float lz0,
        float lx1, float ly1, float lz1,
        int rgb24, float ao, byte matClass
    ) {
        float[][] p = new float[8][3];
        float[] xs = {lx0, lx1};
        float[] ys = {ly0, ly1};
        float[] zs = {lz0, lz1};
        int k = 0;
        for (int iy = 0; iy < 2; iy++) {
            for (int iz = 0; iz < 2; iz++) {
                for (int ix = 0; ix < 2; ix++) {
                    float rx = xs[ix] * cosYaw + zs[iz] * sinYaw;
                    float rz = -xs[ix] * sinYaw + zs[iz] * cosYaw;
                    p[k][0] = cx + rx;
                    p[k][1] = cy + ys[iy];
                    p[k][2] = cz + rz;
                    k++;
                }
            }
        }
        emitFace(w, p[6], p[7], p[5], p[4], 0f, 1f, 0f, rgb24, ao, matClass);
        emitFace(w, p[0], p[1], p[3], p[2], 0f, -1f, 0f, rgb24, ao * 0.8f, matClass);
        emitFace(w, p[3], p[1], p[5], p[7], cosYaw, 0f, -sinYaw, rgb24, ao * 0.92f, matClass);
        emitFace(w, p[0], p[2], p[6], p[4], -cosYaw, 0f, sinYaw, rgb24, ao * 0.92f, matClass);
        emitFace(w, p[2], p[3], p[7], p[6], sinYaw, 0f, cosYaw, rgb24, ao * 0.95f, matClass);
        emitFace(w, p[1], p[0], p[4], p[5], -sinYaw, 0f, -cosYaw, rgb24, ao * 0.90f, matClass);
    }

    private static void emitFace(
        WorldMapChunkMesher.VertexWriter w,
        float[] a, float[] b, float[] c, float[] d,
        float nx, float ny, float nz,
        int rgb24, float ao, byte matClass
    ) {
        w.quad(
            a[0], a[1], a[2], ao,
            b[0], b[1], b[2], ao,
            c[0], c[1], c[2], ao,
            d[0], d[1], d[2], ao,
            nx, ny, nz, rgb24, matClass, 1.0f, 0.08f, 1f
        );
    }

    private static int chooseLod(int chebDistChunks, float zoomBlocks, boolean cutaway) {
        if (cutaway) {
            return chebDistChunks <= 4 ? 0 : 1;
        }
        if (zoomBlocks <= 56f) {
            return chebDistChunks <= 4 ? 0 : (chebDistChunks <= 9 ? 1 : 2);
        }
        if (zoomBlocks <= 145f) {
            return chebDistChunks <= 5 ? 0 : (chebDistChunks <= 10 ? 1 : 2);
        }
        return chebDistChunks <= 6 ? 1 : 2;
    }

    private static String formatLodSummary(boolean l0, boolean l1, boolean l2) {
        StringBuilder sb = new StringBuilder();
        if (l0) sb.append("LOD0");
        if (l1) {
            if (!sb.isEmpty()) sb.append('/');
            sb.append("LOD1");
        }
        if (l2) {
            if (!sb.isEmpty()) sb.append('/');
            sb.append("LOD2");
        }
        return sb.isEmpty() ? "LOD0" : sb.toString();
    }

    private void ensureFullscreenTargets(GpuDevice device, int w, int h) {
        if (fsColorView != null && !fsColorView.isClosed()
            && fsDepthView != null && !fsDepthView.isClosed()
            && fsWidth == w && fsHeight == h) {
            return;
        }
        retireFullscreenTargets();
        int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        fsColorTexture = device.createTexture("rodel_worldmap_fs_color", colorUsage, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        fsColorView = device.createTextureView(fsColorTexture);
        fsDepthTexture = device.createTexture("rodel_worldmap_fs_depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, w, h, 1, 1);
        fsDepthView = device.createTextureView(fsDepthTexture);
        fsWidth = w;
        fsHeight = h;
    }

    private void ensureMinimapTargets(GpuDevice device) {
        if (miniColorView != null && !miniColorView.isClosed()
            && miniDepthView != null && !miniDepthView.isClosed()) {
            return;
        }
        int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        miniColorTexture = device.createTexture("rodel_worldmap_mini_color", colorUsage, GpuFormat.RGBA8_UNORM, MINIMAP_TARGET_SIZE, MINIMAP_TARGET_SIZE, 1, 1);
        miniColorView = device.createTextureView(miniColorTexture);
        miniDepthTexture = device.createTexture("rodel_worldmap_mini_depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, MINIMAP_TARGET_SIZE, MINIMAP_TARGET_SIZE, 1, 1);
        miniDepthView = device.createTextureView(miniDepthTexture);
    }

    private void retireFullscreenTargets() {
        if (fsColorView != null) {
            pendingRetireViews.add(fsColorView);
            fsColorView = null;
        }
        if (fsDepthView != null) {
            pendingRetireViews.add(fsDepthView);
            fsDepthView = null;
        }
        if (fsColorTexture != null) {
            pendingRetireTextures.add(fsColorTexture);
            fsColorTexture = null;
        }
        if (fsDepthTexture != null) {
            pendingRetireTextures.add(fsDepthTexture);
            fsDepthTexture = null;
        }
        fsWidth = 0;
        fsHeight = 0;
    }

    private void advanceRetiredResources() {
        closeAllQuietly(retiredViews);
        closeAllQuietly(retiredTextures);
        closeAllQuietly(retiredBuffers);
        if (!pendingRetireViews.isEmpty()) {
            retiredViews.addAll(pendingRetireViews);
            pendingRetireViews.clear();
        }
        if (!pendingRetireTextures.isEmpty()) {
            retiredTextures.addAll(pendingRetireTextures);
            pendingRetireTextures.clear();
        }
        if (!pendingRetireBuffers.isEmpty()) {
            retiredBuffers.addAll(pendingRetireBuffers);
            pendingRetireBuffers.clear();
        }
    }

    public void close() {
        pendingFullscreen = null;
        pendingMinimap = null;
        fsRenderedOnce = false;
        miniRenderedOnce = false;
        minimapAnchorInitialized = false;
        fullscreenFocusInitialized = false;
        readyMeshes.clear();
        inFlightMeshes.clear();
        for (GpuChunkMesh mesh : gpuChunks.values()) {
            mesh.retireInto(pendingRetireBuffers);
        }
        gpuChunks.clear();
        retireFullscreenTargets();
        if (miniColorView != null) {
            pendingRetireViews.add(miniColorView);
            miniColorView = null;
        }
        if (miniDepthView != null) {
            pendingRetireViews.add(miniDepthView);
            miniDepthView = null;
        }
        if (miniColorTexture != null) {
            pendingRetireTextures.add(miniColorTexture);
            miniColorTexture = null;
        }
        if (miniDepthTexture != null) {
            pendingRetireTextures.add(miniDepthTexture);
            miniDepthTexture = null;
        }
        closeAllQuietly(retiredViews);
        closeAllQuietly(pendingRetireViews);
        closeAllQuietly(retiredTextures);
        closeAllQuietly(pendingRetireTextures);
        closeAllQuietly(retiredBuffers);
        closeAllQuietly(pendingRetireBuffers);
    }

    private static <T extends AutoCloseable> void closeAllQuietly(List<T> items) {
        for (int i = 0, size = items.size(); i < size; i++) {
            T item = items.get(i);
            if (item != null) {
                try {
                    item.close();
                } catch (Exception ignored) {
                    // Deterministic Vulkan cleanup.
                }
            }
        }
        items.clear();
    }
}

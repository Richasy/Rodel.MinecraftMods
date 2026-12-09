package io.github.richasy.rodel.ui.mc.render.diorama;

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
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RenderPearl Vulkan 1.4 & OpenGL 3.3 3D miniature diorama engine for the Singleplayer World Hub.
 *
 * <p>Implements Option A architecture:
 * <ul>
 *   <li><strong>Hero Spotlight Card</strong>: live real-time {@code 512x512} 2x SSAA offscreen 3D
 *       figurine reacting smoothly to cursor parallax, hover elevation, and sunlit shimmer.</li>
 *   <li><strong>Grid World Cards</strong>: each world's real player-location diorama is extracted
 *       asynchronously on background threads, then baked ONCE on GPU into a crisp {@code 256x256}
 *       2x SSAA transparent-background texture (zero per-frame 3D cost while scrolling).</li>
 * </ul>
 *
 * <p>All Vulkan textures, views, depth buffers, and VBOs are deterministically released on
 * {@link #releaseSessionResources()} and {@link GpuResourceRegistry#closeAll()} for 0 shutdown leaks.
 */
public final class WorldDioramaRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Diorama");

    public static final int HERO_TARGET_SIZE = 512;
    public static final int CARD_BAKE_SIZE = 256;
    private static final int MAX_BAKES_PER_FRAME = 6;
    private static final int MAX_BAKED_CARDS = 48;
    private static final Vector4f CLEAR_TRANSPARENT = new Vector4f(0f, 0f, 0f, 0f);

    private static volatile WorldDioramaRenderer instance;

    private record WorldDescriptor(
        String levelId,
        Path worldDir,
        long lastPlayedEpochMs,
        String gameModeId,
        boolean hardcore,
        UUID clientUuid
    ) {}

    private record BakeKey(String levelId, boolean lightTheme, boolean highContrast) {}

    private static final class GpuMesh {
        GpuBuffer opaqueVbo;
        int opaqueCount;
        GpuBuffer translucentVbo;
        int translucentCount;
        byte dimensionKind;

        void close() {
            closeQuietly(opaqueVbo);
            closeQuietly(translucentVbo);
            opaqueVbo = null;
            translucentVbo = null;
            opaqueCount = 0;
            translucentCount = 0;
        }
    }

    private static final class BakedCardTexture {
        GpuTexture colorTexture;
        GpuTextureView colorView;

        void close() {
            closeQuietly(colorView);
            closeQuietly(colorTexture);
            colorView = null;
            colorTexture = null;
        }
    }

    private final Map<String, WorldDescriptor> descriptors = new ConcurrentHashMap<>();
    private final Map<String, DioramaMeshBuilder.BuiltMesh> readyCpuMeshes = new ConcurrentHashMap<>();
    private final Set<String> inFlightExtractions = ConcurrentHashMap.newKeySet();
    private final Map<String, GpuMesh> uploadedMeshes = new LinkedHashMap<>();
    private final Map<BakeKey, BakedCardTexture> bakedCards = new LinkedHashMap<>(32, 0.75f, true);
    private final Set<BakeKey> pendingBakes = new LinkedHashSet<>();

    // Live Hero 512x512 target
    private GpuTexture heroColorTexture;
    private GpuTextureView heroColorView;
    private GpuTexture heroDepthTexture;
    private GpuTextureView heroDepthView;

    // Shared 256x256 scratch depth target for one-shot card bakes
    private GpuTexture cardDepthTexture;
    private GpuTextureView cardDepthView;

    private boolean heroRequestedThisFrame;
    private String heroLevelId = "";
    private String heroGameModeId = "survival";
    private boolean heroHardcore;
    private float heroParallaxX;
    private float heroParallaxY;
    private float heroHover;
    private float heroTime;
    private boolean heroLightTheme;
    private boolean heroHighContrast;
    private String lastRenderedHeroId = "";

    private boolean registeredInGpuRegistry;

    private WorldDioramaRenderer() {}

    public static WorldDioramaRenderer get() {
        if (instance == null) {
            synchronized (WorldDioramaRenderer.class) {
                if (instance == null) {
                    instance = new WorldDioramaRenderer();
                }
            }
        }
        return instance;
    }

    private void ensureRegistered() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_world_diorama_3d", 32, this::runPreGuiPass);
            GpuResourceRegistry.registerCloseable(this::close);
        }
    }

    /**
     * Registers a loaded world's disk location and kicks off async background extraction & meshing
     * immediately so dioramas are warm by the time the gallery finishes its entrance animation.
     */
    public void registerWorld(
        String levelId,
        Path worldDir,
        long lastPlayedEpochMs,
        String gameModeId,
        boolean hardcore,
        UUID clientUuid
    ) {
        if (levelId == null || levelId.isEmpty()) {
            return;
        }
        ensureRegistered();
        WorldDescriptor next = new WorldDescriptor(levelId, worldDir, lastPlayedEpochMs, gameModeId, hardcore, clientUuid);
        WorldDescriptor prev = descriptors.put(levelId, next);
        if (prev == null || prev.lastPlayedEpochMs() != lastPlayedEpochMs || !java.util.Objects.equals(prev.worldDir(), worldDir)) {
            invalidateWorld(levelId);
        }
        ensureExtractionStarted(levelId, gameModeId, hardcore);
    }

    public void invalidateWorld(String levelId) {
        if (levelId == null || levelId.isEmpty()) {
            return;
        }
        readyCpuMeshes.remove(levelId);
        inFlightExtractions.remove(levelId);
        GpuMesh oldMesh = uploadedMeshes.remove(levelId);
        if (oldMesh != null) {
            oldMesh.close();
        }
        Iterator<Map.Entry<BakeKey, BakedCardTexture>> it = bakedCards.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BakeKey, BakedCardTexture> e = it.next();
            if (e.getKey().levelId().equals(levelId)) {
                e.getValue().close();
                it.remove();
            }
        }
        pendingBakes.removeIf(k -> k.levelId().equals(levelId));
        if (levelId.equals(lastRenderedHeroId)) {
            lastRenderedHeroId = "";
        }
    }

    public boolean isAnyPendingWork() {
        return !inFlightExtractions.isEmpty() || !readyCpuMeshes.isEmpty() || !pendingBakes.isEmpty();
    }

    /**
     * Requests a real-time 512x512 2x SSAA Hero figurine render and returns the current view.
     */
    public GpuTextureView requestHeroFrame(
        String levelId,
        String gameModeId,
        boolean hardcore,
        float parallaxX,
        float parallaxY,
        float hoverProgress,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast
    ) {
        ensureRegistered();
        String id = levelId != null ? levelId : "";
        ensureExtractionStarted(id, gameModeId, hardcore);
        this.heroLevelId = id;
        this.heroGameModeId = gameModeId != null ? gameModeId : "survival";
        this.heroHardcore = hardcore;
        this.heroParallaxX = parallaxX;
        this.heroParallaxY = parallaxY;
        this.heroHover = hoverProgress;
        this.heroTime = timeSeconds;
        this.heroLightTheme = lightTheme;
        this.heroHighContrast = highContrast;
        this.heroRequestedThisFrame = true;
        if (heroColorView != null && !heroColorView.isClosed() && id.equals(lastRenderedHeroId)) {
            return heroColorView;
        }
        return null;
    }

    /**
     * Requests a pre-baked 256x256 2x SSAA Grid card figurine texture; queues a one-shot bake if
     * not yet cached, and returns the cached {@link GpuTextureView} once ready (0 per-frame 3D cost).
     */
    public GpuTextureView requestCardTexture(
        String levelId,
        String gameModeId,
        boolean hardcore,
        boolean lightTheme,
        boolean highContrast
    ) {
        ensureRegistered();
        String id = levelId != null ? levelId : "";
        ensureExtractionStarted(id, gameModeId, hardcore);
        BakeKey key = new BakeKey(id, lightTheme, highContrast);
        BakedCardTexture baked = bakedCards.get(key);
        if (baked != null && baked.colorView != null && !baked.colorView.isClosed()) {
            return baked.colorView;
        }
        pendingBakes.add(key);
        return null;
    }

    private void ensureExtractionStarted(String levelId, String gameModeId, boolean hardcore) {
        if (levelId.isEmpty() || uploadedMeshes.containsKey(levelId) || readyCpuMeshes.containsKey(levelId)) {
            return;
        }
        if (!inFlightExtractions.add(levelId)) {
            return;
        }
        WorldDescriptor desc = descriptors.get(levelId);
        CompletableFuture.runAsync(() -> {
            try {
                WorldDioramaData data = desc != null
                    ? WorldDioramaExtractor.extractOrFallback(
                        desc.worldDir(),
                        desc.lastPlayedEpochMs(),
                        desc.gameModeId(),
                        desc.hardcore(),
                        desc.clientUuid()
                    )
                    : WorldDioramaData.fallbackForMode(gameModeId, hardcore);
                DioramaMeshBuilder.BuiltMesh mesh = DioramaMeshBuilder.build(data);
                readyCpuMeshes.put(levelId, mesh);
            } catch (Exception e) {
                LOGGER.warn("Failed building 3D diorama mesh for world {}", levelId, e);
                WorldDioramaData fb = WorldDioramaData.fallbackForMode(gameModeId, hardcore);
                readyCpuMeshes.put(levelId, DioramaMeshBuilder.build(fb));
            } finally {
                inFlightExtractions.remove(levelId);
            }
        }, Util.backgroundExecutor());
    }

    private void runPreGuiPass() {
        if (!heroRequestedThisFrame && pendingBakes.isEmpty() && readyCpuMeshes.isEmpty()) {
            return;
        }
        if (!DioramaPipelines.available()) {
            heroRequestedThisFrame = false;
            return;
        }
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            heroRequestedThisFrame = false;
            return;
        }

        // 1. Upload any newly completed background CPU meshes to GPU VBOs.
        if (!readyCpuMeshes.isEmpty()) {
            var it = readyCpuMeshes.entrySet().iterator();
            while (it.hasNext()) {
                var entry = it.next();
                String id = entry.getKey();
                DioramaMeshBuilder.BuiltMesh built = entry.getValue();
                it.remove();
                uploadMesh(device, id, built);
            }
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
        if (opaquePipe == null) {
            heroRequestedThisFrame = false;
            return;
        }

        boolean zZeroToOne = device.getDeviceInfo() != null && device.getDeviceInfo().isZZeroToOne();
        CommandEncoder encoder = device.createCommandEncoder();

        // 2. Render live interactive 512x512 Hero figurine if requested this frame.
        if (heroRequestedThisFrame) {
            heroRequestedThisFrame = false;
            GpuMesh heroMesh = uploadedMeshes.get(heroLevelId);
            if (heroMesh != null && heroMesh.opaqueVbo != null && !heroMesh.opaqueVbo.isClosed()) {
                ensureHeroTargets(device);
                if (heroColorView != null && heroDepthView != null) {
                    renderDioramaInto(
                        encoder,
                        opaquePipe,
                        transPipe,
                        heroMesh,
                        heroColorView,
                        heroDepthView,
                        zZeroToOne,
                        heroParallaxX,
                        heroParallaxY,
                        heroHover,
                        heroTime,
                        true,
                        heroLightTheme,
                        heroHighContrast,
                        "rodel_diorama_hero_3d"
                    );
                    lastRenderedHeroId = heroLevelId;
                }
            }
        }

        // 3. Process up to MAX_BAKES_PER_FRAME one-shot 256x256 Grid card bakes!
        if (!pendingBakes.isEmpty()) {
            ensureCardDepthTarget(device);
            if (cardDepthView != null) {
                int bakedThisFrame = 0;
                Iterator<BakeKey> it = pendingBakes.iterator();
                while (it.hasNext() && bakedThisFrame < MAX_BAKES_PER_FRAME) {
                    BakeKey key = it.next();
                    if (bakedCards.containsKey(key)) {
                        it.remove();
                        continue;
                    }
                    GpuMesh mesh = uploadedMeshes.get(key.levelId());
                    if (mesh == null || mesh.opaqueVbo == null || mesh.opaqueVbo.isClosed()) {
                        continue; // Wait for background extraction to finish!
                    }
                    it.remove();
                    evictExcessBakedCards();

                    int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
                    GpuTexture tex = device.createTexture(
                        "rodel_diorama_card_" + sanitizeName(key.levelId()),
                        colorUsage,
                        GpuFormat.RGBA8_UNORM,
                        CARD_BAKE_SIZE,
                        CARD_BAKE_SIZE,
                        1,
                        1
                    );
                    GpuTextureView view = device.createTextureView(tex);
                    renderDioramaInto(
                        encoder,
                        opaquePipe,
                        transPipe,
                        mesh,
                        view,
                        cardDepthView,
                        zZeroToOne,
                        0f,
                        0f,
                        0f,
                        0f,
                        false,
                        key.lightTheme(),
                        key.highContrast(),
                        "rodel_diorama_card_bake"
                    );
                    BakedCardTexture entry = new BakedCardTexture();
                    entry.colorTexture = tex;
                    entry.colorView = view;
                    bakedCards.put(key, entry);
                    bakedThisFrame++;
                }
            }
        }
    }

    private void renderDioramaInto(
        CommandEncoder encoder,
        CompiledRenderPipeline opaquePipe,
        CompiledRenderPipeline transPipe,
        GpuMesh mesh,
        GpuTextureView colorTarget,
        GpuTextureView depthTarget,
        boolean zZeroToOne,
        float parallaxX,
        float parallaxY,
        float hoverProgress,
        float timeSeconds,
        boolean interactive,
        boolean lightTheme,
        boolean highContrast,
        String passLabel
    ) {
        // Crisp architectural 3/4 isometric framing (27 deg FOV minimizes perspective distortion).
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(27.0), 1.0f, 1.0f, 120.0f, zZeroToOne);

        float baseYaw = (float) Math.toRadians(-40.0);
        float basePitch = (float) Math.toRadians(27.5);
        float yaw = highContrast ? baseYaw : (baseYaw + parallaxX * 0.22f);
        float pitch = highContrast ? basePitch : (basePitch + parallaxY * 0.085f - hoverProgress * 0.03f);
        // Exact frustum framing keeping all 4 diamond base corners + tallest bamboo + bold ink outline + drop shadow strictly inside [-0.84..+0.84] NDC.
        float dist = highContrast ? 43.0f : (43.0f - hoverProgress * 1.60f);

        Matrix4f modelView = new Matrix4f()
            .translate(0f, 1.05f + hoverProgress * 0.12f, -dist)
            .rotateX(pitch)
            .rotateY(yaw)
            .translate(0f, -3.20f, 0f);
        Matrix4f mvp = new Matrix4f(proj).mul(modelView);

        float cycle = timeSeconds % 7.5f;
        float sweepPos = -2.2f + (cycle / 2.2f) * 4.4f;
        float sweepIntensity = (!interactive || highContrast || cycle > 2.2f) ? 0f : 1.0f;

        GpuBufferSlice uboSlice;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(128);
            mvp.get(0, ubo);
            ubo.position(64);
            // LightDir (xyz warm studio key sun upper-left-front, matching CPU shadow raymarch & Title Screen) + ambientBoost (w)
            ubo.putFloat(-0.38f).putFloat(0.84f).putFloat(0.40f).putFloat(lightTheme ? 0.62f : 0.50f);
            // KeyColor (rgb) + lightTheme (w)
            if (lightTheme) {
                ubo.putFloat(1.00f).putFloat(0.97f).putFloat(0.88f).putFloat(1f);
            } else {
                ubo.putFloat(1.00f).putFloat(0.94f).putFloat(0.82f).putFloat(0f);
            }
            // RimColor (rgb alpine sky fill) + highContrast (w)
            if (lightTheme) {
                ubo.putFloat(0.76f).putFloat(0.88f).putFloat(1.00f).putFloat(highContrast ? 1f : 0f);
            } else {
                ubo.putFloat(0.62f).putFloat(0.84f).putFloat(1.00f).putFloat(highContrast ? 1f : 0f);
            }
            // ExtraParams (sweepPos, time, sweepIntensity, dimensionKind)
            ubo.putFloat(sweepPos).putFloat(timeSeconds).putFloat(sweepIntensity).putFloat((float) mesh.dimensionKind);
            ubo.flip();
            uboSlice = encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }

        try (RenderPass pass = encoder.createRenderPass(
            () -> passLabel,
            RenderPassLayouts.COLOR_DEPTH,
            colorTarget,
            Optional.of(CLEAR_TRANSPARENT),
            depthTarget,
            OptionalDouble.of(1.0)
        )) {
            // Opaque terrain, plinth, and miniature player figurine
            pass.setPipeline(opaquePipe);
            pass.setUniform("DioramaUniforms", uboSlice);
            pass.setVertexBuffer(0, mesh.opaqueVbo.slice());
            pass.draw(mesh.opaqueCount, 1, 0, 0);

            // Premultiplied translucent water, architectural glass, and grounded floor shadow
            if (transPipe != null && mesh.translucentVbo != null && mesh.translucentCount > 0 && !mesh.translucentVbo.isClosed()) {
                pass.setPipeline(transPipe);
                pass.setUniform("DioramaUniforms", uboSlice);
                pass.setVertexBuffer(0, mesh.translucentVbo.slice());
                pass.draw(mesh.translucentCount, 1, 0, 0);
            }
        }
    }

    private void uploadMesh(GpuDevice device, String levelId, DioramaMeshBuilder.BuiltMesh built) {
        GpuMesh old = uploadedMeshes.remove(levelId);
        if (old != null) {
            old.close();
        }
        if (built == null || built.opaqueVertexCount() <= 0) {
            return;
        }
        GpuMesh gm = new GpuMesh();
        gm.dimensionKind = built.dimensionKind();
        gm.opaqueCount = built.opaqueVertexCount();
        gm.opaqueVbo = device.createBuffer(() -> "rodel_diorama_opaque_" + sanitizeName(levelId), GpuBuffer.USAGE_VERTEX, built.opaqueData());
        if (built.translucentVertexCount() > 0) {
            gm.translucentCount = built.translucentVertexCount();
            gm.translucentVbo = device.createBuffer(() -> "rodel_diorama_trans_" + sanitizeName(levelId), GpuBuffer.USAGE_VERTEX, built.translucentData());
        }
        uploadedMeshes.put(levelId, gm);
    }

    private void ensureHeroTargets(GpuDevice device) {
        if (heroColorView != null && !heroColorView.isClosed() && heroDepthView != null && !heroDepthView.isClosed()) {
            return;
        }
        closeQuietly(heroDepthView);
        closeQuietly(heroDepthTexture);
        closeQuietly(heroColorView);
        closeQuietly(heroColorTexture);
        int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        heroColorTexture = device.createTexture("rodel_diorama_hero_color", colorUsage, GpuFormat.RGBA8_UNORM, HERO_TARGET_SIZE, HERO_TARGET_SIZE, 1, 1);
        heroColorView = device.createTextureView(heroColorTexture);
        heroDepthTexture = device.createTexture("rodel_diorama_hero_depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, HERO_TARGET_SIZE, HERO_TARGET_SIZE, 1, 1);
        heroDepthView = device.createTextureView(heroDepthTexture);
    }

    private void ensureCardDepthTarget(GpuDevice device) {
        if (cardDepthView != null && !cardDepthView.isClosed()) {
            return;
        }
        closeQuietly(cardDepthView);
        closeQuietly(cardDepthTexture);
        cardDepthTexture = device.createTexture("rodel_diorama_card_depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, CARD_BAKE_SIZE, CARD_BAKE_SIZE, 1, 1);
        cardDepthView = device.createTextureView(cardDepthTexture);
    }

    private void evictExcessBakedCards() {
        while (bakedCards.size() >= MAX_BAKED_CARDS) {
            Iterator<Map.Entry<BakeKey, BakedCardTexture>> it = bakedCards.entrySet().iterator();
            if (!it.hasNext()) {
                break;
            }
            Map.Entry<BakeKey, BakedCardTexture> oldest = it.next();
            oldest.getValue().close();
            it.remove();
        }
    }

    /**
     * Releases all per-world VBOs and baked card textures when leaving {@code RodelSelectWorldScreen}
     * so VRAM stays minimal when playing in-world while keeping zero Vulkan leaks.
     */
    public void releaseSessionResources() {
        heroRequestedThisFrame = false;
        lastRenderedHeroId = "";
        pendingBakes.clear();
        readyCpuMeshes.clear();
        for (BakedCardTexture b : bakedCards.values()) {
            b.close();
        }
        bakedCards.clear();
        for (GpuMesh m : uploadedMeshes.values()) {
            m.close();
        }
        uploadedMeshes.clear();
    }

    public void close() {
        releaseSessionResources();
        descriptors.clear();
        inFlightExtractions.clear();
        closeQuietly(heroDepthView);
        closeQuietly(heroDepthTexture);
        closeQuietly(heroColorView);
        closeQuietly(heroColorTexture);
        closeQuietly(cardDepthView);
        closeQuietly(cardDepthTexture);
        heroDepthView = null;
        heroDepthTexture = null;
        heroColorView = null;
        heroColorTexture = null;
        cardDepthView = null;
        cardDepthTexture = null;
    }

    private static String sanitizeName(String s) {
        if (s == null || s.isEmpty()) {
            return "world";
        }
        StringBuilder sb = new StringBuilder(Math.min(24, s.length()));
        for (int i = 0; i < s.length() && sb.length() < 24; i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    private static void closeQuietly(AutoCloseable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Exception ignored) {
                // Safe Vulkan shutdown cleanup.
            }
        }
    }
}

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
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.ChunkGridSnapshot;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.DimensionStyle;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 real-time 3D progressive world-construction diorama
 * renderer for {@code RodelLevelLoadingScreen}.
 *
 * <p>Reuses {@link DioramaPipelines} and {@link WorldDioramaBlitState} so the loading figurine
 * shares the Singleplayer World Hub's glossy LEGO ABS lighting, raytraced sun shadows, bold outer
 * ink silhouette, and 16-tap RGSS supersampling resolve, while assembling the sculpted 11x9x11
 * Overworld, Nether, or End island brick-by-brick in real time.
 */
public final class LoadingDioramaRenderer {
    public static final int TARGET_SIZE = 512;
    private static final int BYTES_PER_VERTEX = DioramaMeshBuilder.BYTES_PER_VERTEX;
    private static final float HALF_X = WorldDioramaData.SIZE_X * 0.5f;
    private static final float HALF_Z = WorldDioramaData.SIZE_Z * 0.5f;
    private static final int DIRT_SIDE_RGB = 0x9A6A42;
    private static final int NETHER_SIDE_RGB = 0x7A393D;

    private static final float SUN_LEN = (float) Math.sqrt(0.38 * 0.38 + 0.84 * 0.84 + 0.40 * 0.40);
    private static final float SUN_X = -0.38f / SUN_LEN;
    private static final float SUN_Y = 0.84f / SUN_LEN;
    private static final float SUN_Z = 0.40f / SUN_LEN;

    private static final float PART_BRICK = 0f;
    private static final float PART_SMOOTH = 1f;
    private static final float PART_BASE_TRIM = 2f;

    private static final Vector4f CLEAR_TRANSPARENT = new Vector4f(0f, 0f, 0f, 0f);

    private static volatile LoadingDioramaRenderer instance;

    private static final class PreparedTemplate {
        final WorldDioramaData data;
        final float[] glowField;
        final float[] baseOrder;
        final float[] topSun;
        final float[] xpSun;
        final float[] xmSun;
        final float[] zpSun;
        final float[] zmSun;

        private PreparedTemplate(WorldDioramaData data) {
            this.data = data;
            this.glowField = computeEmissiveField(data);
            this.baseOrder = new float[WorldDioramaData.VOLUME];
            this.topSun = new float[WorldDioramaData.VOLUME];
            this.xpSun = new float[WorldDioramaData.VOLUME];
            this.xmSun = new float[WorldDioramaData.VOLUME];
            this.zpSun = new float[WorldDioramaData.VOLUME];
            this.zmSun = new float[WorldDioramaData.VOLUME];

            int[] nonAirIndices = new int[WorldDioramaData.VOLUME];
            float[] rawScores = new float[WorldDioramaData.VOLUME];
            int nonAirCount = 0;

            for (int y = 0; y < WorldDioramaData.SIZE_Y; y++) {
                for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
                    for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                        int idx = WorldDioramaData.index(x, y, z);
                        byte sh = data.shape(x, y, z);
                        if (sh == WorldDioramaData.SHAPE_AIR) {
                            continue;
                        }
                        float wx = x - HALF_X;
                        float wy = y;
                        float wz = z - HALF_Z;
                        topSun[idx] = computeSunVisibility(data, wx + 0.5f, wy + 1.05f, wz + 0.5f, 0f, 1f, 0f);
                        xpSun[idx] = computeSunVisibility(data, wx + 1.06f, wy + 0.55f, wz + 0.5f, 1f, 0f, 0f);
                        xmSun[idx] = computeSunVisibility(data, wx - 0.06f, wy + 0.55f, wz + 0.5f, -1f, 0f, 0f);
                        zpSun[idx] = computeSunVisibility(data, wx + 0.5f, wy + 0.55f, wz + 1.06f, 0f, 0f, 1f);
                        zmSun[idx] = computeSunVisibility(data, wx + 0.5f, wy + 0.55f, wz - 0.06f, 0f, 0f, -1f);

                        float dx = x - 5.0f;
                        float dz = z - 5.0f;
                        float rNorm = (float) Math.hypot(dx, dz) / 7.071f;
                        int h = ((x * 73856093) ^ (y * 19349663) ^ (z * 83492791)) & 0xFF;
                        float jitter = (h / 255.0f) * 0.85f;

                        float detailBonus = 0f;
                        if (sh == WorldDioramaData.SHAPE_WATER) {
                            detailBonus = 1.6f;
                        } else if (sh == WorldDioramaData.SHAPE_FOLIAGE) {
                            detailBonus = 1.2f;
                        } else if (sh == WorldDioramaData.SHAPE_PLANT
                            || sh == WorldDioramaData.SHAPE_STALK
                            || sh == WorldDioramaData.SHAPE_POST) {
                            detailBonus = 2.6f;
                        } else if (sh == WorldDioramaData.SHAPE_TORCH) {
                            detailBonus = 3.4f;
                        }

                        rawScores[idx] = y * 1.35f + rNorm * 2.15f + jitter + detailBonus;
                        nonAirIndices[nonAirCount++] = idx;
                    }
                }
            }

            // Rank-normalize all non-air voxels evenly across [0.05 .. 0.86] so 0% -> 100% progress
            // drops bricks steadily across the entire bar with zero early plateau and 100% completion at 100%.
            Integer[] sorted = new Integer[nonAirCount];
            for (int i = 0; i < nonAirCount; i++) {
                sorted[i] = nonAirIndices[i];
            }
            Arrays.sort(sorted, (a, b) -> Float.compare(rawScores[a], rawScores[b]));
            float denom = Math.max(1f, nonAirCount - 1f);
            for (int rank = 0; rank < nonAirCount; rank++) {
                baseOrder[sorted[rank]] = 0.05f + (rank / denom) * 0.81f;
            }
        }
    }

    private static final class DirectVertexWriter {
        private ByteBuffer buf;
        private int vertexCount;

        private DirectVertexWriter(int initialVertices) {
            this.buf = ByteBuffer.allocateDirect(Math.max(1024, initialVertices) * BYTES_PER_VERTEX)
                .order(ByteOrder.nativeOrder());
        }

        private void reset() {
            buf.clear();
            vertexCount = 0;
        }

        private void ensureCapacity(int additionalVertices) {
            int needed = buf.position() + additionalVertices * BYTES_PER_VERTEX;
            if (needed <= buf.capacity()) {
                return;
            }
            int nextCap = buf.capacity();
            while (nextCap < needed) {
                nextCap <<= 1;
            }
            ByteBuffer grown = ByteBuffer.allocateDirect(nextCap).order(ByteOrder.nativeOrder());
            buf.flip();
            grown.put(buf);
            buf = grown;
        }

        private void vertex(
            float x, float y, float z,
            float nx, float ny, float nz,
            int rgb24, float alphaOrAo,
            float matClass, float sunVis,
            float localGlow, float brickPart
        ) {
            ensureCapacity(1);
            buf.putFloat(x);
            buf.putFloat(y);
            buf.putFloat(z);
            buf.putFloat(nx);
            buf.putFloat(ny);
            buf.putFloat(nz);
            buf.put((byte) ((rgb24 >>> 16) & 0xFF));
            buf.put((byte) ((rgb24 >>> 8) & 0xFF));
            buf.put((byte) (rgb24 & 0xFF));
            buf.put((byte) Math.max(0, Math.min(255, Math.round(alphaOrAo * 255f))));
            buf.putFloat(matClass);
            buf.putFloat(sunVis);
            buf.putFloat(localGlow);
            buf.putFloat(brickPart);
            vertexCount++;
        }

        private void quad(
            float x0, float y0, float z0, float a0,
            float x1, float y1, float z1, float a1,
            float x2, float y2, float z2, float a2,
            float x3, float y3, float z3, float a3,
            float nx, float ny, float nz,
            int rgb24, float matClass, float sunVis, float glow, float brickPart
        ) {
            ensureCapacity(6);
            if (a0 + a2 < a1 + a3) {
                vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, sunVis, glow, brickPart);
                vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, sunVis, glow, brickPart);
                vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, sunVis, glow, brickPart);
                vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, sunVis, glow, brickPart);
                vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, sunVis, glow, brickPart);
                vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, sunVis, glow, brickPart);
            } else {
                vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, sunVis, glow, brickPart);
                vertex(x1, y1, z1, nx, ny, nz, rgb24, a1, matClass, sunVis, glow, brickPart);
                vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, sunVis, glow, brickPart);
                vertex(x0, y0, z0, nx, ny, nz, rgb24, a0, matClass, sunVis, glow, brickPart);
                vertex(x2, y2, z2, nx, ny, nz, rgb24, a2, matClass, sunVis, glow, brickPart);
                vertex(x3, y3, z3, nx, ny, nz, rgb24, a3, matClass, sunVis, glow, brickPart);
            }
        }

        private void box(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int rgb24, float alphaOrAo, float sunVis,
            float matClass, float glow, float brickPart
        ) {
            quad(x0, y1, z1, alphaOrAo, x1, y1, z1, alphaOrAo, x1, y1, z0, alphaOrAo, x0, y1, z0, alphaOrAo, 0f, 1f, 0f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x0, y0, z0, alphaOrAo, x1, y0, z0, alphaOrAo, x1, y0, z1, alphaOrAo, x0, y0, z1, alphaOrAo, 0f, -1f, 0f, rgb24, matClass, sunVis * 0.45f, glow, brickPart);
            quad(x1, y0, z1, alphaOrAo, x1, y0, z0, alphaOrAo, x1, y1, z0, alphaOrAo, x1, y1, z1, alphaOrAo, 1f, 0f, 0f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x0, y0, z0, alphaOrAo, x0, y0, z1, alphaOrAo, x0, y1, z1, alphaOrAo, x0, y1, z0, alphaOrAo, -1f, 0f, 0f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x0, y0, z1, alphaOrAo, x1, y0, z1, alphaOrAo, x1, y1, z1, alphaOrAo, x0, y1, z1, alphaOrAo, 0f, 0f, 1f, rgb24, matClass, sunVis, glow, brickPart);
            quad(x1, y0, z0, alphaOrAo, x0, y0, z0, alphaOrAo, x0, y1, z0, alphaOrAo, x1, y1, z0, alphaOrAo, 0f, 0f, -1f, rgb24, matClass, sunVis, glow, brickPart);
        }

        private void grassSplitBox(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int topRgb, int dirtRgb, float ao, float sunVis,
            float matTop, float glow, float brickPart
        ) {
            float splitY = y0 + (y1 - y0) * 0.66f;
            quad(x0, y1, z1, ao, x1, y1, z1, ao, x1, y1, z0, ao, x0, y1, z0, ao, 0f, 1f, 0f, topRgb, matTop, sunVis, glow, brickPart);
            quad(x0, y0, z0, ao * 0.85f, x1, y0, z0, ao * 0.85f, x1, y0, z1, ao * 0.85f, x0, y0, z1, ao * 0.85f, 0f, -1f, 0f, dirtRgb, WorldDioramaData.MAT_STONE, sunVis * 0.35f, glow, brickPart);
            emitSideBand(x1, y0, z1, x1, y0, z0, splitY, y1, 1f, 0f, 0f, topRgb, dirtRgb, ao, sunVis, matTop, glow, brickPart);
            emitSideBand(x0, y0, z0, x0, y0, z1, splitY, y1, -1f, 0f, 0f, topRgb, dirtRgb, ao, sunVis, matTop, glow, brickPart);
            emitSideBand(x0, y0, z1, x1, y0, z1, splitY, y1, 0f, 0f, 1f, topRgb, dirtRgb, ao, sunVis, matTop, glow, brickPart);
            emitSideBand(x1, y0, z0, x0, y0, z0, splitY, y1, 0f, 0f, -1f, topRgb, dirtRgb, ao, sunVis, matTop, glow, brickPart);
        }

        private void emitSideBand(
            float ax, float y0, float az,
            float bx, float y0Ignored, float bz,
            float splitY, float y1,
            float nx, float ny, float nz,
            int topRgb, int dirtRgb, float ao, float sunVis,
            float matTop, float glow, float brickPart
        ) {
            quad(ax, y0, az, ao * 0.92f, bx, y0, bz, ao * 0.92f, bx, splitY, bz, ao, ax, splitY, az, ao,
                nx, ny, nz, dirtRgb, WorldDioramaData.MAT_STONE, sunVis, glow, brickPart);
            quad(ax, splitY, az, ao, bx, splitY, bz, ao, bx, y1, bz, ao, ax, y1, az, ao,
                nx, ny, nz, topRgb, matTop, sunVis, glow, brickPart);
        }

        private ByteBuffer sliceView() {
            buf.flip();
            return buf;
        }
    }

    private final Map<DimensionStyle, PreparedTemplate> templates = new EnumMap<>(DimensionStyle.class);
    private final DirectVertexWriter opaqueWriter = new DirectVertexWriter(9000);
    private final DirectVertexWriter translucentWriter = new DirectVertexWriter(1200);
    private final float[] animStateScratch = new float[WorldDioramaData.VOLUME];
    private final boolean[] settledSolidScratch = new boolean[WorldDioramaData.VOLUME];

    private GpuTexture colorTexture;
    private GpuTextureView colorView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;

    private boolean registeredInGpuRegistry;
    private boolean frameRequested;
    private boolean hasRenderedFrame;
    private volatile int renderedFrames;
    private DimensionStyle reqStyle = DimensionStyle.STANDARD;
    private float reqBuildProgress;
    private boolean reqIndeterminate;
    private float reqTimeSeconds;
    private boolean reqLightTheme;
    private boolean reqHighContrast;
    private @Nullable ChunkGridSnapshot reqChunkGrid;

    private LoadingDioramaRenderer() {}

    public static LoadingDioramaRenderer get() {
        if (instance == null) {
            synchronized (LoadingDioramaRenderer.class) {
                if (instance == null) {
                    instance = new LoadingDioramaRenderer();
                }
            }
        }
        return instance;
    }

    public int renderedFrames() {
        return renderedFrames;
    }

    public void resetRenderedFrames() {
        renderedFrames = 0;
    }

    private void ensureRegistered() {
        if (!registeredInGpuRegistry) {
            registeredInGpuRegistry = true;
            GpuResourceRegistry.registerPreGuiPass("rodel_loading_diorama_3d", 33, this::runPreGuiPass);
            GpuResourceRegistry.registerCloseable(this::close);
        }
    }

    public @Nullable GpuTextureView requestFrame(
        DimensionStyle style,
        float buildProgress,
        boolean indeterminate,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast,
        @Nullable ChunkGridSnapshot chunkGrid
    ) {
        ensureRegistered();
        this.reqStyle = style != null ? style : DimensionStyle.STANDARD;
        this.reqBuildProgress = Math.max(0f, Math.min(1f, buildProgress));
        this.reqIndeterminate = indeterminate;
        this.reqTimeSeconds = timeSeconds;
        this.reqLightTheme = lightTheme;
        this.reqHighContrast = highContrast;
        this.reqChunkGrid = chunkGrid;
        this.frameRequested = true;
        if (hasRenderedFrame && colorView != null && !colorView.isClosed()) {
            return colorView;
        }
        return null;
    }

    private PreparedTemplate templateFor(DimensionStyle style) {
        return templates.computeIfAbsent(style, s -> switch (s) {
            case NETHER_PORTAL -> new PreparedTemplate(buildNetherDiorama());
            case END_PORTAL -> new PreparedTemplate(buildEndDiorama());
            case STANDARD -> new PreparedTemplate(buildOverworldDiorama());
        });
    }

    private void runPreGuiPass() {
        if (!frameRequested) {
            return;
        }
        frameRequested = false;

        if (!DioramaPipelines.available()) {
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
        if (opaquePipe == null) {
            return;
        }

        ensureTargets(device);
        if (colorView == null || depthView == null) {
            return;
        }

        PreparedTemplate template = templateFor(reqStyle);
        float frontier = computeFrontier(reqStyle, reqBuildProgress, reqIndeterminate, reqTimeSeconds, reqHighContrast);
        assembleFrameGeometry(template, frontier, reqChunkGrid);

        if (opaqueWriter.vertexCount <= 0) {
            return;
        }

        boolean zZeroToOne = device.getDeviceInfo() != null && device.getDeviceInfo().isZZeroToOne();
        CommandEncoder encoder = device.createCommandEncoder();

        GpuBufferSlice opaqueSlice = encoder.transientMemory()
            .uploadStaging(opaqueWriter.sliceView(), 16L, GpuBuffer.USAGE_VERTEX);
        GpuBufferSlice transSlice = (transPipe != null && translucentWriter.vertexCount > 0)
            ? encoder.transientMemory().uploadStaging(translucentWriter.sliceView(), 16L, GpuBuffer.USAGE_VERTEX)
            : null;

        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(27.0), 1.0f, 1.0f, 120.0f, zZeroToOne);
        float baseYaw = (float) Math.toRadians(-40.0);
        float basePitch = (float) Math.toRadians(27.5);
        float yaw = reqHighContrast ? baseYaw : (baseYaw + (float) Math.sin(reqTimeSeconds * 0.55f) * 0.20f);
        float pitch = reqHighContrast ? basePitch : (basePitch + (float) Math.cos(reqTimeSeconds * 0.38f) * 0.028f);
        float dist = 41.8f;

        Matrix4f modelView = new Matrix4f()
            .translate(0f, 0.55f, -dist)
            .rotateX(pitch)
            .rotateY(yaw)
            .translate(0f, -3.35f, 0f);
        Matrix4f mvp = new Matrix4f(proj).mul(modelView);

        float cycle = reqTimeSeconds % 6.8f;
        float sweepPos = -2.2f + (cycle / 2.2f) * 4.4f;
        float sweepIntensity = (reqHighContrast || cycle > 2.2f) ? 0f : 0.95f;

        GpuBufferSlice uboSlice;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer ubo = stack.malloc(128);
            mvp.get(0, ubo);
            ubo.position(64);
            ubo.putFloat(-0.38f).putFloat(0.84f).putFloat(0.40f).putFloat(reqLightTheme ? 0.62f : 0.50f);
            if (reqLightTheme) {
                ubo.putFloat(1.00f).putFloat(0.97f).putFloat(0.88f).putFloat(1f);
                ubo.putFloat(0.76f).putFloat(0.88f).putFloat(1.00f).putFloat(reqHighContrast ? 1f : 0f);
            } else {
                ubo.putFloat(1.00f).putFloat(0.94f).putFloat(0.82f).putFloat(0f);
                ubo.putFloat(0.62f).putFloat(0.84f).putFloat(1.00f).putFloat(reqHighContrast ? 1f : 0f);
            }
            ubo.putFloat(sweepPos).putFloat(reqTimeSeconds).putFloat(sweepIntensity).putFloat((float) template.data.dimensionKind());
            ubo.flip();
            uboSlice = encoder.transientMemory().uploadStaging(ubo, 256L, GpuBuffer.USAGE_UNIFORM);
        }

        try (RenderPass pass = encoder.createRenderPass(
            () -> "rodel_loading_diorama_3d",
            RenderPassLayouts.COLOR_DEPTH,
            colorView,
            Optional.of(CLEAR_TRANSPARENT),
            depthView,
            OptionalDouble.of(1.0)
        )) {
            pass.setPipeline(opaquePipe);
            pass.setUniform("DioramaUniforms", uboSlice);
            pass.setVertexBuffer(0, opaqueSlice);
            pass.draw(opaqueWriter.vertexCount, 1, 0, 0);

            if (transPipe != null && transSlice != null && translucentWriter.vertexCount > 0) {
                pass.setPipeline(transPipe);
                pass.setUniform("DioramaUniforms", uboSlice);
                pass.setVertexBuffer(0, transSlice);
                pass.draw(translucentWriter.vertexCount, 1, 0, 0);
            }
        }
        hasRenderedFrame = true;
        renderedFrames++;
    }

    private static float computeFrontier(
        DimensionStyle style,
        float buildProgress,
        boolean indeterminate,
        float timeSeconds,
        boolean highContrast
    ) {
        if (highContrast) {
            return indeterminate ? 1.02f : (0.04f + buildProgress * 0.98f);
        }
        if (indeterminate) {
            // During initial singleplayer world startup before LOAD_INITIAL_CHUNKS begins, rise only the
            // display tray smoothly so switching to determinate 0% -> 100% never jumps backward.
            if (style == DimensionStyle.STANDARD && timeSeconds < 1.2f) {
                return Math.min(0.04f, 0.01f + timeSeconds * 0.08f);
            }
            float loopTime = style == DimensionStyle.STANDARD ? Math.max(0f, timeSeconds - 1.2f) : timeSeconds;
            float cycle = (loopTime * 0.22f) % 1.0f;
            if (cycle < 0.72f) {
                float u = cycle / 0.72f;
                return 0.04f + easeInOutSine(u) * 0.98f;
            }
            if (cycle < 0.88f) {
                return 1.02f;
            }
            float rewind = (cycle - 0.88f) / 0.12f;
            return 1.02f - easeInOutSine(rewind) * 0.98f;
        }
        float p = Math.max(0f, Math.min(1f, buildProgress));
        return 0.04f + p * 0.98f;
    }

    private void assembleFrameGeometry(
        PreparedTemplate template,
        float frontier,
        @Nullable ChunkGridSnapshot chunkGrid
    ) {
        opaqueWriter.reset();
        translucentWriter.reset();

        WorldDioramaData d = template.data;
        boolean useChunkGrid = chunkGrid != null && !chunkGrid.isEmpty();
        int gridSize = useChunkGrid ? chunkGrid.size() : 0;

        // 1. Sleek LEGO Architecture Display Tray rises cleanly first (frontier 0.00 -> 0.04) so 0% shows an empty baseplate.
        float trayRaw = Math.max(0f, Math.min(1f, frontier / 0.04f));
        float trayScale = trayRaw >= 1f ? 1f : (0.72f + 0.28f * easeOutBack(trayRaw));
        float trayDy = trayRaw >= 1f ? 0f : -(1f - easeOutCubic(trayRaw)) * 1.10f;
        emitDisplayTray(opaqueWriter, d, trayScale, trayDy);

        // 2. First pass: compute per-voxel animation progress [0..1] and mark settled occluders.
        final float span = 0.14f;
        float gridInfluence = Math.max(0f, Math.min(1f, (0.96f - frontier) / 0.20f)) * 0.045f;
        for (int y = 0; y < WorldDioramaData.SIZE_Y; y++) {
            for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
                int gz = useChunkGrid ? Math.min(gridSize - 1, (z * gridSize) / WorldDioramaData.SIZE_Z) : 0;
                for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                    int idx = WorldDioramaData.index(x, y, z);
                    byte sh = d.shape(x, y, z);
                    if (sh == WorldDioramaData.SHAPE_AIR) {
                        animStateScratch[idx] = 0f;
                        settledSolidScratch[idx] = false;
                        continue;
                    }
                    float order = template.baseOrder[idx];
                    if (useChunkGrid && gridInfluence > 0.001f) {
                        int gx = Math.min(gridSize - 1, (x * gridSize) / WorldDioramaData.SIZE_X);
                        float stageNorm = chunkGrid.stageAt(gx, gz) / 10.0f;
                        order = Math.max(0.05f, Math.min(0.86f, order - (stageNorm - 0.5f) * gridInfluence));
                    }
                    float raw = (frontier - order) / span;
                    float anim = raw <= 0f ? 0f : (raw >= 1f ? 1f : raw);
                    animStateScratch[idx] = anim;
                    settledSolidScratch[idx] = anim >= 0.999f
                        && (sh == WorldDioramaData.SHAPE_FULL || sh == WorldDioramaData.SHAPE_EMISSIVE_FULL);
                }
            }
        }

        // 3. Second pass: emit settled seamless bricks + actively descending mid-air LEGO bricks!
        for (int y = 0; y < WorldDioramaData.SIZE_Y; y++) {
            for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
                for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                    int idx = WorldDioramaData.index(x, y, z);
                    float anim = animStateScratch[idx];
                    if (anim <= 0.001f) {
                        continue;
                    }
                    byte sh = d.shape(x, y, z);
                    int rgb = d.rgb(x, y, z);
                    byte mat = d.material(x, y, z);
                    float glow = template.glowField[idx];
                    float wx = x - HALF_X;
                    float wy = y;
                    float wz = z - HALF_Z;

                    if (sh == WorldDioramaData.SHAPE_WATER) {
                        emitAnimatedWater(translucentWriter, template, x, y, z, idx, wx, wy, wz, rgb, anim);
                        continue;
                    }

                    if (anim < 0.999f) {
                        emitDescendingVoxel(opaqueWriter, d, template, idx, sh, wx, wy, wz, rgb, mat, glow, anim);
                    } else {
                        emitSettledVoxel(opaqueWriter, d, template, x, y, z, idx, sh, wx, wy, wz, rgb, mat, glow);
                    }
                }
            }
        }
    }

    private void emitSettledVoxel(
        DirectVertexWriter w,
        WorldDioramaData d,
        PreparedTemplate t,
        int x, int y, int z, int idx,
        byte sh,
        float wx, float wy, float wz,
        int rgb, byte mat, float glow
    ) {
        switch (sh) {
            case WorldDioramaData.SHAPE_FULL, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.SHAPE_FOLIAGE ->
                emitSettledFullBrick(w, d, t, x, y, z, idx, wx, wy, wz, rgb, mat, glow);
            case WorldDioramaData.SHAPE_SLAB_BOTTOM ->
                w.box(wx, wy, wz, wx + 1f, wy + 0.52f, wz + 1f, rgb, 0.94f, t.topSun[idx], mat, glow, PART_BRICK);
            case WorldDioramaData.SHAPE_POST -> {
                float s = t.topSun[idx];
                w.box(wx + 0.34f, wy, wz + 0.34f, wx + 0.66f, wy + 1f, wz + 0.66f, rgb, 0.94f, s, mat, glow, PART_SMOOTH);
            }
            case WorldDioramaData.SHAPE_STALK -> {
                float s = t.topSun[idx];
                w.box(wx + 0.38f, wy, wz + 0.38f, wx + 0.62f, wy + 1f, wz + 0.62f, rgb, 0.96f, s, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
                w.box(wx + 0.30f, wy + 0.70f, wz + 0.30f, wx + 0.70f, wy + 0.84f, wz + 0.70f, rgb, 0.98f, s, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
            }
            case WorldDioramaData.SHAPE_PLANT -> {
                float s = t.topSun[idx];
                w.box(wx + 0.43f, wy, wz + 0.43f, wx + 0.57f, wy + 0.34f, wz + 0.57f, 0x4E8E3E, 0.95f, s, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
                w.box(wx + 0.28f, wy + 0.34f, wz + 0.28f, wx + 0.72f, wy + 0.66f, wz + 0.72f, rgb, 1.0f, s, WorldDioramaData.MAT_FOLIAGE, glow, PART_SMOOTH);
            }
            case WorldDioramaData.SHAPE_TORCH -> {
                w.box(wx + 0.36f, wy, wz + 0.36f, wx + 0.64f, wy + 0.14f, wz + 0.64f, 0x2F3540, 0.92f, 0.90f, WorldDioramaData.MAT_PLINTH, 0.25f, PART_SMOOTH);
                w.box(wx + 0.34f, wy + 0.14f, wz + 0.34f, wx + 0.66f, wy + 0.66f, wz + 0.66f, rgb, 1.0f, 1.0f, WorldDioramaData.MAT_EMISSIVE, 1.0f, PART_SMOOTH);
                w.box(wx + 0.30f, wy + 0.66f, wz + 0.30f, wx + 0.70f, wy + 0.80f, wz + 0.70f, 0x2F3540, 0.96f, 1.0f, WorldDioramaData.MAT_PLINTH, 0.20f, PART_SMOOTH);
            }
            default -> emitSettledFullBrick(w, d, t, x, y, z, idx, wx, wy, wz, rgb, mat, glow);
        }
    }

    private void emitSettledFullBrick(
        DirectVertexWriter w,
        WorldDioramaData d,
        PreparedTemplate t,
        int x, int y, int z, int idx,
        float wx, float wy, float wz,
        int rgb, byte mat, float glow
    ) {
        boolean grassSplit = (mat == WorldDioramaData.MAT_GRASS_EARTH);
        int sideDirtRgb = (d.dimensionKind() == WorldDioramaData.DIM_NETHER) ? NETHER_SIDE_RGB : DIRT_SIDE_RGB;
        float matF = mat;

        if (!isSettledSolid(x, y + 1, z)) {
            float a0 = vertexAo(x, y + 1, z, -1, 0, 0, 0, 0, 1);
            float a1 = vertexAo(x, y + 1, z, 1, 0, 0, 0, 0, 1);
            float a2 = vertexAo(x, y + 1, z, 1, 0, 0, 0, 0, -1);
            float a3 = vertexAo(x, y + 1, z, -1, 0, 0, 0, 0, -1);
            w.quad(
                wx, wy + 1f, wz + 1f, a0,
                wx + 1f, wy + 1f, wz + 1f, a1,
                wx + 1f, wy + 1f, wz, a2,
                wx, wy + 1f, wz, a3,
                0f, 1f, 0f, rgb, matF, t.topSun[idx], glow, PART_BRICK
            );
        }
        if (y > 0 && !isSettledSolid(x, y - 1, z)) {
            int botRgb = grassSplit ? sideDirtRgb : rgb;
            w.quad(
                wx, wy, wz, 0.72f,
                wx + 1f, wy, wz, 0.72f,
                wx + 1f, wy, wz + 1f, 0.72f,
                wx, wy, wz + 1f, 0.72f,
                0f, -1f, 0f, botRgb, grassSplit ? WorldDioramaData.MAT_STONE : matF, 0.25f, glow, PART_BRICK
            );
        }
        if (!isSettledSolid(x + 1, y, z)) {
            float a0 = vertexAo(x + 1, y, z, 0, -1, 0, 0, 0, 1);
            float a1 = vertexAo(x + 1, y, z, 0, -1, 0, 0, 0, -1);
            float a2 = vertexAo(x + 1, y, z, 0, 1, 0, 0, 0, -1);
            float a3 = vertexAo(x + 1, y, z, 0, 1, 0, 0, 0, 1);
            emitSideFace(w, wx + 1f, wy, wz + 1f, wx + 1f, wy, wz, wx + 1f, wy + 1f, wz, wx + 1f, wy + 1f, wz + 1f,
                a0, a1, a2, a3, t.xpSun[idx], 1f, 0f, 0f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
        if (!isSettledSolid(x - 1, y, z)) {
            float a0 = vertexAo(x - 1, y, z, 0, -1, 0, 0, 0, -1);
            float a1 = vertexAo(x - 1, y, z, 0, -1, 0, 0, 0, 1);
            float a2 = vertexAo(x - 1, y, z, 0, 1, 0, 0, 0, 1);
            float a3 = vertexAo(x - 1, y, z, 0, 1, 0, 0, 0, -1);
            emitSideFace(w, wx, wy, wz, wx, wy, wz + 1f, wx, wy + 1f, wz + 1f, wx, wy + 1f, wz,
                a0, a1, a2, a3, t.xmSun[idx], -1f, 0f, 0f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
        if (!isSettledSolid(x, y, z + 1)) {
            float a0 = vertexAo(x, y, z + 1, -1, 0, 0, 0, -1, 0);
            float a1 = vertexAo(x, y, z + 1, 1, 0, 0, 0, -1, 0);
            float a2 = vertexAo(x, y, z + 1, 1, 0, 0, 0, 1, 0);
            float a3 = vertexAo(x, y, z + 1, -1, 0, 0, 0, 1, 0);
            emitSideFace(w, wx, wy, wz + 1f, wx + 1f, wy, wz + 1f, wx + 1f, wy + 1f, wz + 1f, wx, wy + 1f, wz + 1f,
                a0, a1, a2, a3, t.zpSun[idx], 0f, 0f, 1f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
        if (!isSettledSolid(x, y, z - 1)) {
            float a0 = vertexAo(x, y, z - 1, 1, 0, 0, 0, -1, 0);
            float a1 = vertexAo(x, y, z - 1, -1, 0, 0, 0, -1, 0);
            float a2 = vertexAo(x, y, z - 1, -1, 0, 0, 0, 1, 0);
            float a3 = vertexAo(x, y, z - 1, 1, 0, 0, 0, 1, 0);
            emitSideFace(w, wx + 1f, wy, wz, wx, wy, wz, wx, wy + 1f, wz, wx + 1f, wy + 1f, wz,
                a0, a1, a2, a3, t.zmSun[idx], 0f, 0f, -1f, rgb, sideDirtRgb, grassSplit, matF, glow);
        }
    }

    private static void emitSideFace(
        DirectVertexWriter w,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float a0, float a1, float a2, float a3,
        float sunVis,
        float nx, float ny, float nz,
        int topRgb, int dirtRgb, boolean grassSplit, float matF, float glow
    ) {
        if (!grassSplit) {
            w.quad(x0, y0, z0, a0, x1, y1, z1, a1, x2, y2, z2, a2, x3, y3, z3, a3,
                nx, ny, nz, topRgb, matF, sunVis, glow, PART_BRICK);
            return;
        }
        float splitY = y0 + (y2 - y0) * 0.66f;
        float midA0 = a0 + (a3 - a0) * 0.66f;
        float midA1 = a1 + (a2 - a1) * 0.66f;
        w.quad(x0, y0, z0, a0, x1, y1, z1, a1, x1, splitY, z1, midA1, x0, splitY, z0, midA0,
            nx, ny, nz, dirtRgb, WorldDioramaData.MAT_STONE, sunVis, glow, PART_BRICK);
        w.quad(x0, splitY, z0, midA0, x1, splitY, z1, midA1, x2, y2, z2, a2, x3, y3, z3, a3,
            nx, ny, nz, topRgb, matF, sunVis, glow, PART_BRICK);
    }

    private static void emitDescendingVoxel(
        DirectVertexWriter w,
        WorldDioramaData d,
        PreparedTemplate t,
        int idx,
        byte sh,
        float wx, float wy, float wz,
        int rgb, byte mat, float glow,
        float anim
    ) {
        float ease = easeOutCubic(anim);
        float scale = Math.max(0.56f, Math.min(1.05f, 0.56f + 0.44f * easeOutBack(anim)));
        float dy = (1f - ease) * 2.25f;

        float halfW = switch (sh) {
            case WorldDioramaData.SHAPE_POST, WorldDioramaData.SHAPE_TORCH -> 0.17f * scale;
            case WorldDioramaData.SHAPE_STALK -> 0.14f * scale;
            case WorldDioramaData.SHAPE_PLANT -> 0.22f * scale;
            default -> 0.50f * scale;
        };
        float halfH = switch (sh) {
            case WorldDioramaData.SHAPE_SLAB_BOTTOM -> 0.26f * scale;
            case WorldDioramaData.SHAPE_PLANT -> 0.28f * scale;
            case WorldDioramaData.SHAPE_TORCH -> 0.36f * scale;
            default -> 0.50f * scale;
        };

        float cx = wx + 0.5f;
        float cy = wy + halfH + dy;
        float cz = wz + 0.5f;
        float sun = Math.max(0.75f, t.topSun[idx]);

        if (mat == WorldDioramaData.MAT_GRASS_EARTH && sh == WorldDioramaData.SHAPE_FULL) {
            int sideDirtRgb = (d.dimensionKind() == WorldDioramaData.DIM_NETHER) ? NETHER_SIDE_RGB : DIRT_SIDE_RGB;
            w.grassSplitBox(
                cx - halfW, cy - halfH, cz - halfW,
                cx + halfW, cy + halfH, cz + halfW,
                rgb, sideDirtRgb, 0.98f, sun, mat, glow, PART_SMOOTH
            );
        } else {
            w.box(
                cx - halfW, cy - halfH, cz - halfW,
                cx + halfW, cy + halfH, cz + halfW,
                rgb, 0.98f, sun, mat, glow, PART_SMOOTH
            );
        }
    }

    private void emitAnimatedWater(
        DirectVertexWriter w,
        PreparedTemplate t,
        int x, int y, int z, int idx,
        float wx, float wy, float wz,
        int rgb,
        float anim
    ) {
        float ease = easeOutCubic(anim);
        float topY = wy + 0.88f * ease;
        if (topY <= wy + 0.05f) {
            return;
        }
        float alpha = 0.78f * Math.min(1f, anim * 1.4f);
        float sun = t.topSun[idx];
        float part = anim >= 0.999f ? PART_BRICK : PART_SMOOTH;

        w.quad(
            wx, topY, wz + 1f, alpha,
            wx + 1f, topY, wz + 1f, alpha,
            wx + 1f, topY, wz, alpha,
            wx, topY, wz, alpha,
            0f, 1f, 0f, rgb, WorldDioramaData.MAT_WATER, sun, 0f, part
        );
        if (x == WorldDioramaData.SIZE_X - 1 || t.data.shape(x + 1, y, z) == WorldDioramaData.SHAPE_AIR) {
            w.quad(wx + 1f, wy, wz + 1f, alpha, wx + 1f, wy, wz, alpha, wx + 1f, topY, wz, alpha, wx + 1f, topY, wz + 1f, alpha,
                1f, 0f, 0f, rgb, WorldDioramaData.MAT_WATER, t.xpSun[idx], 0f, part);
        }
        if (z == WorldDioramaData.SIZE_Z - 1 || t.data.shape(x, y, z + 1) == WorldDioramaData.SHAPE_AIR) {
            w.quad(wx, wy, wz + 1f, alpha, wx + 1f, wy, wz + 1f, alpha, wx + 1f, topY, wz + 1f, alpha, wx, topY, wz + 1f, alpha,
                0f, 0f, 1f, rgb, WorldDioramaData.MAT_WATER, t.zpSun[idx], 0f, part);
        }
    }

    private static void emitDisplayTray(DirectVertexWriter w, WorldDioramaData d, float scale, float dy) {
        int trayMain = d.dimensionKind() == WorldDioramaData.DIM_NETHER
            ? 0x35252C
            : (d.dimensionKind() == WorldDioramaData.DIM_END ? 0x2B2538 : 0x262B34);
        int trayRim = d.dimensionKind() == WorldDioramaData.DIM_NETHER
            ? 0x46313A
            : (d.dimensionKind() == WorldDioramaData.DIM_END ? 0x3D3452 : 0x343B46);
        int trayFoot = d.dimensionKind() == WorldDioramaData.DIM_NETHER
            ? 0x22171C
            : (d.dimensionKind() == WorldDioramaData.DIM_END ? 0x1D1827 : 0x1A1E25);

        float outer = (HALF_X + 0.44f) * scale;
        float inner = HALF_X * scale;
        float rimTopY = 0.44f * scale + dy;

        w.box(-outer, -0.58f * scale + dy, -outer, outer, 0.02f * scale + dy, outer, trayMain, 0.98f, 1.0f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(-inner - 0.08f * scale, -1.08f * scale + dy, -inner - 0.08f * scale, inner + 0.08f * scale, -0.58f * scale + dy, inner + 0.08f * scale, trayFoot, 0.90f, 0.85f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);

        w.box(-outer, 0.02f * scale + dy, inner, outer, rimTopY, outer, trayRim, 0.98f, 1.0f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(-outer, 0.02f * scale + dy, -outer, outer, rimTopY, -inner, trayRim, 0.96f, 0.92f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(inner, 0.02f * scale + dy, -inner, outer, rimTopY, inner, trayRim, 0.96f, 0.85f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);
        w.box(-outer, 0.02f * scale + dy, -inner, -inner, rimTopY, inner, trayRim, 0.98f, 1.0f, WorldDioramaData.MAT_PLINTH, 0f, PART_BASE_TRIM);

        // Burnished gold collector's plaque matching World Hub & Title Screen motif.
        float plaqueW = 1.35f * scale;
        w.box(-plaqueW, -0.34f * scale + dy, outer - 0.02f, plaqueW, 0.08f * scale + dy, outer + 0.14f * scale, 0xEBC152, 1.0f, 1.0f, WorldDioramaData.MAT_METAL, 0.08f, PART_BASE_TRIM);
    }

    private boolean isSettledSolid(int x, int y, int z) {
        if (!WorldDioramaData.inBounds(x, y, z)) {
            return false;
        }
        return settledSolidScratch[WorldDioramaData.index(x, y, z)];
    }

    private float vertexAo(
        int ox, int oy, int oz,
        int sx1, int sy1, int sz1,
        int sx2, int sy2, int sz2
    ) {
        boolean s1 = isSettledSolid(ox + sx1, oy + sy1, oz + sz1);
        boolean s2 = isSettledSolid(ox + sx2, oy + sy2, oz + sz2);
        boolean c = isSettledSolid(ox + sx1 + sx2, oy + sy1 + sy2, oz + sz1 + sz2);
        int occ = (s1 && s2) ? 3 : ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0));
        return switch (occ) {
            case 0 -> 1.00f;
            case 1 -> 0.82f;
            case 2 -> 0.65f;
            default -> 0.48f;
        };
    }

    private static float computeSunVisibility(
        WorldDioramaData d,
        float worldX, float worldY, float worldZ,
        float nx, float ny, float nz
    ) {
        float ndl = nx * SUN_X + ny * SUN_Y + nz * SUN_Z;
        if (ndl <= -0.05f) {
            return 0.25f;
        }
        float gx = worldX + HALF_X + nx * 0.08f;
        float gy = worldY + ny * 0.08f;
        float gz = worldZ + HALF_Z + nz * 0.08f;
        float vis = 1.0f;
        for (int step = 1; step <= 14; step++) {
            float t = step * 0.42f;
            int vx = (int) Math.floor(gx + SUN_X * t);
            int vy = (int) Math.floor(gy + SUN_Y * t);
            int vz = (int) Math.floor(gz + SUN_Z * t);
            if (vy >= WorldDioramaData.SIZE_Y || vx < 0 || vx >= WorldDioramaData.SIZE_X || vz < 0 || vz >= WorldDioramaData.SIZE_Z) {
                break;
            }
            if (vy < 0) {
                continue;
            }
            byte sh = d.shape(vx, vy, vz);
            if (sh == WorldDioramaData.SHAPE_FULL || sh == WorldDioramaData.SHAPE_SLAB_BOTTOM) {
                return 0.18f;
            }
            if (sh == WorldDioramaData.SHAPE_FOLIAGE) {
                vis *= 0.48f;
                if (vis <= 0.24f) {
                    return 0.22f;
                }
            }
        }
        return Math.max(0.20f, vis);
    }

    private static float[] computeEmissiveField(WorldDioramaData d) {
        float[] field = new float[WorldDioramaData.VOLUME];
        for (int y = 0; y < WorldDioramaData.SIZE_Y; y++) {
            for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
                for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                    if (!d.isEmissive(x, y, z)) {
                        continue;
                    }
                    int r = 3;
                    for (int dy = -r; dy <= r; dy++) {
                        int ny = y + dy;
                        if (ny < 0 || ny >= WorldDioramaData.SIZE_Y) continue;
                        for (int dz = -r; dz <= r; dz++) {
                            int nz = z + dz;
                            if (nz < 0 || nz >= WorldDioramaData.SIZE_Z) continue;
                            for (int dx = -r; dx <= r; dx++) {
                                int nx = x + dx;
                                if (nx < 0 || nx >= WorldDioramaData.SIZE_X) continue;
                                float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                                if (dist < 3.4f) {
                                    float t = 1.0f - (dist / 3.4f);
                                    float contrib = t * t * 0.90f;
                                    int idx = WorldDioramaData.index(nx, ny, nz);
                                    if (contrib > field[idx]) {
                                        field[idx] = contrib;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return field;
    }

    private static WorldDioramaData buildOverworldDiorama() {
        WorldDioramaData d = new WorldDioramaData();
        d.setDimensionKind(WorldDioramaData.DIM_OVERWORLD);
        d.setFromRealWorld(false);

        int stone = 0x828A93;
        int stoneDark = 0x717A84;
        int cobble = 0x9AA2AB;
        int dirt = 0x8E6542;
        int grass = 0x67A64B;
        int grassHi = 0x74B453;
        int sand = 0xDFCD9D;
        int water = 0x3892D6;
        int oakLog = 0x735032;
        int birchLog = 0xE3DDD0;
        int oakLeaves = 0x4B8B3D;
        int oakLeavesHi = 0x5B9F48;
        int birchLeaves = 0x6EB350;

        for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
            for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                boolean cove = (x >= 6 && z >= 6) || (x >= 7 && z >= 5) || (x >= 5 && z >= 7);
                boolean hill = (x <= 5 && z <= 4) || (x <= 4 && z <= 5);
                boolean upperKnoll = (x >= 1 && x <= 3 && z >= 1 && z <= 3);
                d.setVoxel(x, 0, z, ((x + z) & 1) == 0 ? stone : stoneDark, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);

                if (cove) {
                    d.setVoxel(x, 1, z, sand, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                    d.setVoxel(x, 2, z, water, WorldDioramaData.SHAPE_WATER, WorldDioramaData.MAT_WATER);
                } else {
                    d.setVoxel(x, 1, z, dirt, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                    if (hill) {
                        d.setVoxel(x, 2, z, dirt, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                        if (upperKnoll) {
                            d.setVoxel(x, 3, z, dirt, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                            d.setVoxel(x, 4, z, grassHi, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_GRASS_EARTH);
                        } else {
                            d.setVoxel(x, 3, z, grass, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_GRASS_EARTH);
                        }
                    } else {
                        boolean path = (x == 5 && z == 5) || (x == 4 && z == 6) || (x == 3 && z == 7) || (x == 4 && z == 7);
                        if (path) {
                            d.setVoxel(x, 2, z, cobble, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                        } else {
                            d.setVoxel(x, 2, z, ((x + z) % 3 == 0) ? grassHi : grass, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_GRASS_EARTH);
                        }
                    }
                }
            }
        }

        // Rocky outcrop accents on the alpine terrace.
        d.setVoxel(1, 4, 2, stone, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
        d.setVoxel(1, 3, 4, cobble, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);

        // Iconic sculpted oak tree crowning the upper knoll.
        d.setVoxel(2, 5, 2, oakLog, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_WOOD);
        d.setVoxel(2, 6, 2, oakLog, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_WOOD);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                d.setVoxel(2 + dx, 7, 2 + dz, ((dx + dz) & 1) == 0 ? oakLeaves : oakLeavesHi, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
            }
        }
        d.setVoxel(2, 8, 2, oakLeavesHi, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(1, 8, 2, oakLeaves, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(3, 8, 2, oakLeaves, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(2, 8, 1, oakLeaves, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(2, 8, 3, oakLeavesHi, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);

        // Secondary birch tree balancing the back-right meadow.
        d.setVoxel(8, 3, 2, birchLog, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_WOOD);
        d.setVoxel(8, 4, 2, birchLog, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_WOOD);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                    continue;
                }
                d.setVoxel(8 + dx, 5, 2 + dz, birchLeaves, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
            }
        }
        d.setVoxel(8, 6, 2, birchLeaves, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);

        // Timber pier post, warm glowing camp lantern, reeds, and meadow wildflowers.
        d.setVoxel(6, 3, 5, oakLog, WorldDioramaData.SHAPE_POST, WorldDioramaData.MAT_WOOD);
        d.setVoxel(5, 4, 4, 0xFFCF5E, WorldDioramaData.SHAPE_TORCH, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(4, 3, 8, 0xE35664, WorldDioramaData.SHAPE_PLANT, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(2, 3, 6, 0xF2C238, WorldDioramaData.SHAPE_PLANT, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(6, 3, 2, 0x5E9AE8, WorldDioramaData.SHAPE_PLANT, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(9, 3, 4, 0x7DB84E, WorldDioramaData.SHAPE_STALK, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(9, 4, 4, 0x7DB84E, WorldDioramaData.SHAPE_STALK, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(5, 3, 9, 0x7DB84E, WorldDioramaData.SHAPE_STALK, WorldDioramaData.MAT_FOLIAGE);
        return d;
    }

    private static WorldDioramaData buildNetherDiorama() {
        WorldDioramaData d = new WorldDioramaData();
        d.setDimensionKind(WorldDioramaData.DIM_NETHER);
        d.setFromRealWorld(false);

        int blackstone = 0x2D2C36;
        int basalt = 0x454752;
        int netherrack = 0x783538;
        int crimsonNylium = 0xA93244;
        int magma = 0xF77224;
        int obsidian = 0x261B38;
        int portalGlow = 0xC66BFF;
        int crimsonStem = 0x83293A;
        int crimsonCap = 0xC5374B;
        int shroomlight = 0xFFBD4F;

        for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
            for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                boolean lavaRiver = Math.abs(x - z) <= 1 && x >= 4 && x <= 9;
                boolean ridge = (x <= 4 && z <= 5);
                d.setVoxel(x, 0, z, blackstone, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                if (lavaRiver) {
                    d.setVoxel(x, 1, z, magma, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);
                } else {
                    d.setVoxel(x, 1, z, ((x + z) % 3 == 0) ? netherrack : basalt, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                    if (ridge) {
                        d.setVoxel(x, 2, z, crimsonNylium, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_GRASS_EARTH);
                    }
                }
            }
        }

        // Sculpted obsidian portal arch ruin with radiant violet core.
        for (int y = 2; y <= 6; y++) {
            d.setVoxel(7, y, 2, obsidian, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
            d.setVoxel(9, y, 2, obsidian, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
        }
        d.setVoxel(8, 2, 2, obsidian, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
        d.setVoxel(8, 6, 2, obsidian, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
        d.setVoxel(8, 3, 2, portalGlow, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(8, 4, 2, portalGlow, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(8, 5, 2, portalGlow, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);

        // Giant crimson fungus with glowing shroomlights.
        d.setVoxel(2, 3, 3, crimsonStem, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_WOOD);
        d.setVoxel(2, 4, 3, crimsonStem, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_WOOD);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                d.setVoxel(2 + dx, 5, 3 + dz, crimsonCap, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
            }
        }
        d.setVoxel(2, 6, 3, crimsonCap, WorldDioramaData.SHAPE_FOLIAGE, WorldDioramaData.MAT_FOLIAGE);
        d.setVoxel(3, 5, 4, shroomlight, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(4, 3, 4, 0xFFAC44, WorldDioramaData.SHAPE_TORCH, WorldDioramaData.MAT_EMISSIVE);
        return d;
    }

    private static WorldDioramaData buildEndDiorama() {
        WorldDioramaData d = new WorldDioramaData();
        d.setDimensionKind(WorldDioramaData.DIM_END);
        d.setFromRealWorld(false);

        int endStone = 0xE2DCAA;
        int endStoneShade = 0xCFC792;
        int purpur = 0xA876B6;
        int purpurLight = 0xC192CE;
        int obsidian = 0x221B31;
        int obsidianEdge = 0x33274A;
        int crystal = 0xF398FF;
        int endRod = 0xFFF4D8;

        for (int z = 0; z < WorldDioramaData.SIZE_Z; z++) {
            for (int x = 0; x < WorldDioramaData.SIZE_X; x++) {
                boolean cornerCut = (x == 0 || x == 10) && (z == 0 || z == 10);
                if (cornerCut) {
                    continue;
                }
                d.setVoxel(x, 0, z, endStoneShade, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                boolean courtyard = x >= 4 && x <= 7 && z >= 4 && z <= 7;
                if (courtyard) {
                    d.setVoxel(x, 1, z, ((x + z) & 1) == 0 ? purpur : purpurLight, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                } else {
                    d.setVoxel(x, 1, z, ((x + z) & 1) == 0 ? endStone : endStoneShade, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
                }
            }
        }

        // Sculpted obsidian tower crowned with radiant End Crystal beacon.
        for (int y = 2; y <= 6; y++) {
            d.setVoxel(2, y, 2, obsidian, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
            d.setVoxel(3, y, 2, obsidianEdge, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
            d.setVoxel(2, y, 3, obsidianEdge, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
            d.setVoxel(3, y, 3, obsidian, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
        }
        d.setVoxel(2, 7, 2, crystal, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(3, 7, 3, crystal, WorldDioramaData.SHAPE_EMISSIVE_FULL, WorldDioramaData.MAT_EMISSIVE);

        // Purpur pedestal & glowing End Rods.
        d.setVoxel(7, 2, 7, purpur, WorldDioramaData.SHAPE_FULL, WorldDioramaData.MAT_STONE);
        d.setVoxel(7, 3, 7, endRod, WorldDioramaData.SHAPE_TORCH, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(8, 2, 3, endRod, WorldDioramaData.SHAPE_TORCH, WorldDioramaData.MAT_EMISSIVE);
        d.setVoxel(3, 2, 8, endRod, WorldDioramaData.SHAPE_TORCH, WorldDioramaData.MAT_EMISSIVE);
        return d;
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - Math.max(0f, Math.min(1f, t));
        return 1f - inv * inv * inv;
    }

    private static float easeOutBack(float t) {
        float x = Math.max(0f, Math.min(1f, t)) - 1f;
        float c1 = 1.45f;
        float c3 = c1 + 1f;
        return 1f + c3 * x * x * x + c1 * x * x;
    }

    private static float easeInOutSine(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        return 0.5f * (1f - (float) Math.cos(Math.PI * x));
    }

    private void ensureTargets(GpuDevice device) {
        if (colorView != null && !colorView.isClosed() && depthView != null && !depthView.isClosed()) {
            return;
        }
        closeQuietly(depthView);
        closeQuietly(depthTexture);
        closeQuietly(colorView);
        closeQuietly(colorTexture);
        int colorUsage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        colorTexture = device.createTexture("rodel_loading_diorama_color", colorUsage, GpuFormat.RGBA8_UNORM, TARGET_SIZE, TARGET_SIZE, 1, 1);
        colorView = device.createTextureView(colorTexture);
        depthTexture = device.createTexture("rodel_loading_diorama_depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, TARGET_SIZE, TARGET_SIZE, 1, 1);
        depthView = device.createTextureView(depthTexture);
    }

    public void close() {
        frameRequested = false;
        hasRenderedFrame = false;
        reqChunkGrid = null;
        closeQuietly(depthView);
        closeQuietly(depthTexture);
        closeQuietly(colorView);
        closeQuietly(colorTexture);
        depthView = null;
        depthTexture = null;
        colorView = null;
        colorTexture = null;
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

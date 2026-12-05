package io.github.richasy.seemore.vulkan.render;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.mesh.PackedQuad;
import io.github.richasy.seemore.core.mesh.SectionMeshData;
import io.github.richasy.seemore.core.metrics.EngineMetrics;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.vulkan.VulkanContext;
import io.github.richasy.seemore.vulkan.memory.ArenaSubAllocator;
import io.github.richasy.seemore.vulkan.memory.StagingRingBuffer;
import io.github.richasy.seemore.vulkan.shader.SeeMoreShaders;
import io.github.richasy.seemore.vulkan.shader.ShaderCompiler;
import io.github.richasy.seemore.vulkan.shader.ShaderStage;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import org.joml.Matrix4f;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.lwjgl.util.vma.VmaVulkanFunctions;
import org.lwjgl.vulkan.EXTMeshShader;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkClearValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkComputePipelineCreateInfo;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.lwjgl.vulkan.VkMemoryBarrier2;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRenderingCreateInfoKHR;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkPushConstantRange;
import org.lwjgl.vulkan.VkQueryPoolCreateInfo;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkSamplerCreateInfo;
import org.lwjgl.vulkan.VkSamplerReductionModeCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkViewport;
import org.lwjgl.vulkan.VkWriteDescriptorSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 100% pure-Vulkan GPU-driven LOD rendering engine running directly inside Minecraft 26.3's
 * RenderPearl Vulkan 1.2 device.
 *
 * <p>Per-frame execution inside one transient {@link VkCommandBuffer}:
 * <ol>
 *   <li>Drain staged section meshes &amp; material updates via persistent-mapped {@link StagingRingBuffer}.</li>
 *   <li>Compute cull ({@code seemore_cull.comp}): watertight LOD selection + 6-plane frustum + 6-face backface culling.</li>
 *   <li>Opaque LOD Dynamic Rendering ({@code VK12.vkCmdDrawIndexedIndirectCount}) into MC's color + SeeMore's Infinite Reverse-Z {@code D32_FLOAT} depth.</li>
 *   <li>Translucent Water/Ice LOD Dynamic Rendering ({@code VK12.vkCmdDrawIndexedIndirectCount}) with alpha blend.</li>
 *   <li>Sync2 barrier &amp; GPU timestamp telemetry capture.</li>
 * </ol>
 */
public final class SeeMoreVulkanRenderer implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-Renderer");

    public static final int FRAMES_IN_FLIGHT = 3;
    public static final int QUAD_ARENA_CAPACITY = 32 * 1024 * 1024; // 32M quads = 256 MiB VRAM
    public static final int MAX_SECTIONS = 65_536; // 65,536 * 64B = 4 MiB
    public static final int MAX_MATERIALS = 262_144; // 262,144 * 16B = 4 MiB
    public static final int MAX_OPAQUE_DRAWS = 131_072; // 131K * 20B = 2.5 MiB
    public static final int MAX_TRANSLUCENT_DRAWS = 65_536;
    public static final int MAX_QUADS_PER_BUCKET = 32_768; // 32K * 6 * 4B = 768 KiB static index buffer
    private static final int SECTION_HEADER_BYTES = 64;
    private static final int DRAW_CMD_BYTES = 20;
    private static final int DRAW_META_BYTES = 16;
    private static final int DRAW_COUNT_BYTES = 48;
    private static final int FRAME_UBO_BYTES = 400;
    private static final long STAGING_SLICE_BYTES = 16L * 1024L * 1024L; // 16 MiB per frame in flight
    private static final int MAX_UPLOADS_PER_FRAME = 256;

    private final VulkanContext context;
    private final long vmaAllocator;
    private final StagingRingBuffer stagingRing;
    private final ArenaSubAllocator quadAllocator;

    // Device-local SSBOs & UBOs
    private final GpuBufferAlloc quadArenaBuffer;
    private final GpuBufferAlloc sectionTableBuffer;
    private final GpuBufferAlloc materialPaletteBuffer;
    private final GpuBufferAlloc opaqueIndirectBuffer;
    private final GpuBufferAlloc opaqueMetaBuffer;
    private final GpuBufferAlloc translucentIndirectBuffer;
    private final GpuBufferAlloc translucentMetaBuffer;
    private final GpuBufferAlloc drawCountBuffer;
    private final GpuBufferAlloc drawCountReadbackBuffer;
    private final long drawCountReadbackMapped;
    private final GpuBufferAlloc frameUboBuffer;
    private final GpuBufferAlloc quadIndexBuffer;

    // Descriptors, sampler, pipelines & queries
    private final long nearestSampler;
    private final long hizSampler;
    private final boolean meshShaderSupported;
    private final long set0Layout;
    private final long pushSet1Layout;
    private final long cullPushSet1Layout;
    private final long hizInitPushLayout;
    private final long hizDownPushLayout;
    private final long descriptorPool;
    private final long set0DescriptorSet;
    private final long computePipelineLayout;
    private final long computePipeline;
    private final long graphicsPipelineLayout;
    private final long opaquePipeline;
    private final long translucentPipeline;
    private final long opaqueMeshPipeline;
    private final long translucentMeshPipeline;
    private final long hizInitPipelineLayout;
    private final long hizInitPipeline;
    private final long hizDownPipelineLayout;
    private final long hizDownPipeline;
    private final long timestampQueryPool;

    // Dedicated SeeMore Infinite Reverse-Z D32_FLOAT depth target (resized on viewport change)
    private long lodDepthImage = VK10.VK_NULL_HANDLE;
    private long lodDepthAllocation = MemoryUtil.NULL;
    private long lodDepthView = VK10.VK_NULL_HANDLE;
    private int lodDepthWidth;
    private int lodDepthHeight;

    // Unified Reverse-Z R32_SFLOAT Hi-Z occlusion pyramid (rebuilt after opaque pass)
    private long hizImage = VK10.VK_NULL_HANDLE;
    private long hizAllocation = MemoryUtil.NULL;
    private long hizSampledView = VK10.VK_NULL_HANDLE;
    private long[] hizMipViews = new long[0];
    private int hizWidth;
    private int hizHeight;
    private int hizMipLevels;
    private boolean hizValid;
    private boolean hizNeedsInitialTransition;

    // CPU-side section slot management & hierarchy tracking
    private final ConcurrentLinkedQueue<SectionMeshData> pendingMeshes = new ConcurrentLinkedQueue<>();
    private final Long2IntOpenHashMap keyToSlot = new Long2IntOpenHashMap(4096);
    private final IntArrayList freeSectionSlots = new IntArrayList();
    private final SectionSlot[] sectionSlots = new SectionSlot[MAX_SECTIONS];
    private final Long2IntOpenHashMap childMeshCountByParent = new Long2IntOpenHashMap(2048);
    private final IntOpenHashSet dirtyHeaderSlots = new IntOpenHashSet(256);
    private int highWaterSectionSlot;
    private int activeSectionCount;
    private long evictedSectionCount;
    private int uploadedMaterialCount;
    private int lastCamBlockX;
    private int lastCamBlockZ;
    private long frameIndex;
    private boolean indexBufferInitialized;
    private boolean closed;

    // Cached external Iris G-Buffer pass state for post-opaque Hi-Z construction
    private boolean lastExternalHizEnabled;
    private long lastExternalMainDepthView;
    private long lastExternalDhDepthView;
    private int lastExternalWidth;
    private int lastExternalHeight;
    private float lastExternalVanillaNear;
    private float lastExternalVanillaFar;
    private float lastExternalDhNear;
    private float lastExternalDhFar;

    // Reused math scratch (zero per-frame heap allocations)
    private final Matrix4f infReverseZProj = new Matrix4f();
    private final Matrix4f viewProj = new Matrix4f();
    private final Matrix4f prevViewProj = new Matrix4f();
    private int prevCamBlockX;
    private int prevCamBlockY;
    private int prevCamBlockZ;
    private float prevCamFracX;
    private float prevCamFracY;
    private float prevCamFracZ;
    private boolean hasPrevCamera;
    private volatile boolean lastFrameUsedMeshShader;
    private volatile boolean lastFrameUsedHiz;
    private final float[] frustumPlanes = new float[24];
    private final List<PendingCopy> frameCopies = new ArrayList<>(256);
    private volatile EngineMetrics latestMetrics = EngineMetrics.EMPTY;

    public SeeMoreVulkanRenderer(VulkanContext context) {
        this.context = context;
        this.keyToSlot.defaultReturnValue(-1);
        this.childMeshCountByParent.defaultReturnValue(0);
        this.vmaAllocator = createDedicatedVma(context);
        this.quadAllocator = new ArenaSubAllocator(QUAD_ARENA_CAPACITY);
        this.stagingRing = new StagingRingBuffer(vmaAllocator, FRAMES_IN_FLIGHT, STAGING_SLICE_BYTES);

        this.quadArenaBuffer = createDeviceBuffer(
                (long) QUAD_ARENA_CAPACITY * PackedQuad.BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT);
        this.sectionTableBuffer = createDeviceBuffer(
                (long) MAX_SECTIONS * SECTION_HEADER_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT);
        this.materialPaletteBuffer = createDeviceBuffer(
                (long) MAX_MATERIALS * MaterialPalette.GPU_MATERIAL_STRIDE_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT);
        this.opaqueIndirectBuffer = createDeviceBuffer(
                (long) MAX_OPAQUE_DRAWS * DRAW_CMD_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK10.VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT);
        this.opaqueMetaBuffer = createDeviceBuffer(
                (long) MAX_OPAQUE_DRAWS * DRAW_META_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT);
        this.translucentIndirectBuffer = createDeviceBuffer(
                (long) MAX_TRANSLUCENT_DRAWS * DRAW_CMD_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK10.VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT);
        this.translucentMetaBuffer = createDeviceBuffer(
                (long) MAX_TRANSLUCENT_DRAWS * DRAW_META_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT);
        this.drawCountBuffer = createDeviceBuffer(
                DRAW_COUNT_BYTES,
                VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT
                        | VK10.VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT
                        | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT
                        | VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT);
        MappedBufferAlloc readback = createHostMappedBuffer(
                (long) DRAW_COUNT_BYTES * FRAMES_IN_FLIGHT,
                VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT,
                Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_RANDOM_BIT);
        this.drawCountReadbackBuffer = readback.alloc;
        this.drawCountReadbackMapped = readback.mappedAddr;
        this.frameUboBuffer = createDeviceBuffer(
                FRAME_UBO_BYTES,
                VK10.VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT);
        this.quadIndexBuffer = createDeviceBuffer(
                (long) MAX_QUADS_PER_BUCKET * 6L * Integer.BYTES,
                VK10.VK_BUFFER_USAGE_INDEX_BUFFER_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT);

        VkDevice dev = context.device();
        this.meshShaderSupported = context.capabilities().meshShaderExt();
        this.nearestSampler = createNearestSampler(dev);
        this.hizSampler = createHizSampler(context);
        this.set0Layout = createSet0Layout(dev, meshShaderSupported);
        this.pushSet1Layout = createPushSet1Layout(dev);
        this.cullPushSet1Layout = createCullPushSet1Layout(dev);
        this.hizInitPushLayout = createHizInitPushLayout(dev);
        this.hizDownPushLayout = createHizDownPushLayout(dev);
        this.descriptorPool = createDescriptorPool(dev);
        this.set0DescriptorSet = allocateAndWriteSet0(dev);
        this.timestampQueryPool = createTimestampQueryPool(dev, FRAMES_IN_FLIGHT * 2);

        try (ShaderCompiler compiler = new ShaderCompiler()) {
            byte[] cullSpv = compiler.compileToSpirv("seemore_cull.comp", SeeMoreShaders.CULL_COMPUTE_GLSL, ShaderStage.COMPUTE);
            byte[] hizInitSpv = compiler.compileToSpirv(
                    "seemore_hiz_init.comp", SeeMoreShaders.HIZ_INIT_COMPUTE_GLSL, ShaderStage.COMPUTE);
            byte[] hizDownSpv = compiler.compileToSpirv(
                    "seemore_hiz_down.comp", SeeMoreShaders.HIZ_DOWNSAMPLE_COMPUTE_GLSL, ShaderStage.COMPUTE);
            byte[] opaqueVertSpv = compiler.compileToSpirv("seemore_lod.vert", SeeMoreShaders.LOD_VERTEX_GLSL, ShaderStage.VERTEX);
            byte[] transVertSpv = compiler.compileToSpirv(
                    "seemore_lod_trans.vert", SeeMoreShaders.LOD_TRANSLUCENT_VERTEX_GLSL, ShaderStage.VERTEX);
            byte[] fragSpv = compiler.compileToSpirv("seemore_lod.frag", SeeMoreShaders.LOD_FRAGMENT_GLSL, ShaderStage.FRAGMENT);

            this.computePipelineLayout = createPipelineLayout(dev, new long[]{set0Layout, cullPushSet1Layout}, 0, 0);
            this.computePipeline = createComputePipeline(dev, computePipelineLayout, cullSpv);
            this.hizInitPipelineLayout = createPipelineLayout(
                    dev, new long[]{hizInitPushLayout}, VK10.VK_SHADER_STAGE_COMPUTE_BIT, 32);
            this.hizInitPipeline = createComputePipeline(dev, hizInitPipelineLayout, hizInitSpv);
            this.hizDownPipelineLayout = createPipelineLayout(
                    dev, new long[]{hizDownPushLayout}, VK10.VK_SHADER_STAGE_COMPUTE_BIT, 16);
            this.hizDownPipeline = createComputePipeline(dev, hizDownPipelineLayout, hizDownSpv);

            this.graphicsPipelineLayout = createPipelineLayout(dev, new long[]{set0Layout, pushSet1Layout}, 0, 0);
            this.opaquePipeline = createGraphicsPipeline(dev, graphicsPipelineLayout, opaqueVertSpv, fragSpv, false);
            this.translucentPipeline = createGraphicsPipeline(dev, graphicsPipelineLayout, transVertSpv, fragSpv, true);

            if (meshShaderSupported) {
                byte[] opaqueMeshSpv = compiler.compileToSpirv(
                        "seemore_lod.mesh", SeeMoreShaders.LOD_MESH_GLSL, ShaderStage.MESH);
                byte[] transMeshSpv = compiler.compileToSpirv(
                        "seemore_lod_trans.mesh", SeeMoreShaders.LOD_TRANSLUCENT_MESH_GLSL, ShaderStage.MESH);
                this.opaqueMeshPipeline =
                        createMeshGraphicsPipeline(dev, graphicsPipelineLayout, opaqueMeshSpv, fragSpv, false);
                this.translucentMeshPipeline =
                        createMeshGraphicsPipeline(dev, graphicsPipelineLayout, transMeshSpv, fragSpv, true);
            } else {
                this.opaqueMeshPipeline = VK10.VK_NULL_HANDLE;
                this.translucentMeshPipeline = VK10.VK_NULL_HANDLE;
            }
        }

        LOGGER.info(
                "Initialized SeeMoreVulkanRenderer: quadArena={} MiB, maxSections={}, drawIndirectCount={}, meshShaderEXT={}, hizMinmax={}",
                (QUAD_ARENA_CAPACITY * (long) PackedQuad.BYTES) / (1024L * 1024L),
                MAX_SECTIONS,
                context.capabilities().drawIndirectCount(),
                meshShaderSupported,
                context.capabilities().samplerFilterMinmax());
    }

    /**
     * Thread-safe ingestion of a completed section mesh from background meshing workers.
     */
    public void enqueueSectionMesh(SectionMeshData mesh) {
        if (!closed) {
            pendingMeshes.add(mesh);
        }
    }

    /**
     * Clears all resident GPU sections (e.g., on world unload / dimension change).
     */
    public void clearAllSections() {
        pendingMeshes.clear();
        long retireFrame = frameIndex + FRAMES_IN_FLIGHT;
        for (int i = 0; i < highWaterSectionSlot; i++) {
            SectionSlot slot = sectionSlots[i];
            if (slot != null && slot.active) {
                if (slot.quadCount > 0) {
                    quadAllocator.freeDeferred(slot.quadOffset, slot.quadCount, retireFrame);
                }
                slot.active = false;
                slot.quadCount = 0;
                freeSectionSlots.add(i);
            }
        }
        keyToSlot.clear();
        childMeshCountByParent.clear();
        dirtyHeaderSlots.clear();
        activeSectionCount = 0;
        highWaterSectionSlot = 0;
        freeSectionSlots.clear();
        uploadedMaterialCount = 0;
        hizValid = false;
        hasPrevCamera = false;
    }

    /**
     * Records and enqueues SeeMore's complete pure-Vulkan LOD frame into RenderPearl's active command stream.
     */
    public void renderFrame(FrameRenderParams params, MaterialPalette palette) {
        if (closed || params.viewportWidth() <= 0 || params.viewportHeight() <= 0) {
            return;
        }
        frameIndex++;
        stagingRing.beginFrame(frameIndex);
        quadAllocator.reclaimUpTo(frameIndex);
        frameCopies.clear();
        lastCamBlockX = (int) Math.floor(params.cameraX());
        lastCamBlockZ = (int) Math.floor(params.cameraZ());
        evictIfUnderVramPressure();

        ensureLodDepthTarget(params.viewportWidth(), params.viewportHeight());
        readBackPreviousFrameTelemetry();

        boolean useMeshShader = meshShaderSupported && params.meshShaderEnabled();
        boolean useHiz = hizValid && params.hizOcclusionEnabled() && hasPrevCamera;
        lastFrameUsedMeshShader = useMeshShader;
        lastFrameUsedHiz = useHiz;

        if (!indexBufferInitialized) {
            stageStaticQuadIndexBuffer();
        }
        stageMaterialPaletteDelta(palette);
        drainPendingSectionUploads();
        stageDirtySectionHeaders();
        stageFrameUniforms(params, useHiz, useMeshShader);
        stageDrawCountReset();
        stagingRing.flushActiveSlice();

        VkCommandBuffer cmd = context.beginTransientGraphicsCommandBuffer();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int queryBase = Math.floorMod(frameIndex, FRAMES_IN_FLIGHT) * 2;
            VK10.vkCmdResetQueryPool(cmd, timestampQueryPool, queryBase, 2);
            VK10.vkCmdWriteTimestamp(cmd, VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, timestampQueryPool, queryBase);

            // 1. Upload copies from persistent staging ring into device-local SSBOs/UBO/IndexBuffer
            if (!frameCopies.isEmpty()) {
                VkBufferCopy.Buffer region = VkBufferCopy.calloc(1, stack);
                for (PendingCopy copy : frameCopies) {
                    region.get(0).srcOffset(copy.srcOffset).dstOffset(copy.dstOffset).size(copy.size);
                    VK10.vkCmdCopyBuffer(cmd, copy.srcBuffer, copy.dstBuffer, region);
                }
            }

            // Barrier: transfer writes + prior RenderPearl solid/shader pass color/depth -> Compute + Fragment
            VkMemoryBarrier2.Buffer preComputeBarrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COPY_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_TRANSFER_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_COLOR_ATTACHMENT_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_INDEX_INPUT_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_VERTEX_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_UNIFORM_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_INDEX_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_COLOR_ATTACHMENT_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_COLOR_ATTACHMENT_WRITE_BIT_KHR);

            // Transition SeeMore LodDepth from UNDEFINED -> DEPTH_ATTACHMENT_OPTIMAL for LOAD_OP_CLEAR
            int imgBarrierCount = hizNeedsInitialTransition ? 2 : 1;
            VkImageMemoryBarrier2.Buffer imgBarriers = VkImageMemoryBarrier2.calloc(imgBarrierCount, stack);
            imgBarriers.get(0)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_EARLY_FRAGMENT_TESTS_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT_KHR)
                    .oldLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED)
                    .newLayout(VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(lodDepthImage);
            imgBarriers.get(0).subresourceRange()
                    .aspectMask(VK10.VK_IMAGE_ASPECT_DEPTH_BIT)
                    .baseMipLevel(0)
                    .levelCount(1)
                    .baseArrayLayer(0)
                    .layerCount(1);

            if (hizNeedsInitialTransition) {
                imgBarriers.get(1)
                        .sType$Default()
                        .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_TOP_OF_PIPE_BIT_KHR)
                        .srcAccessMask(0L)
                        .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                        .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                        .oldLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                        .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .image(hizImage);
                imgBarriers.get(1).subresourceRange()
                        .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                        .baseMipLevel(0)
                        .levelCount(hizMipLevels)
                        .baseArrayLayer(0)
                        .layerCount(1);
                hizNeedsInitialTransition = false;
            }

            VkDependencyInfo dep1 = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(preComputeBarrier)
                    .pImageMemoryBarriers(imgBarriers);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, dep1);

            // 2. GPU Compute Frustum + LOD + Previous-Frame Reverse-Z Hi-Z + Face-Bucket Culling
            if (highWaterSectionSlot > 0) {
                VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, computePipeline);
                LongBuffer sets = stack.longs(set0DescriptorSet);
                VK10.vkCmdBindDescriptorSets(
                        cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, computePipelineLayout, 0, sets, null);

                VkDescriptorImageInfo.Buffer hizInfo = VkDescriptorImageInfo.calloc(1, stack)
                        .sampler(hizSampler)
                        .imageView(hizSampledView)
                        .imageLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
                VkWriteDescriptorSet.Buffer hizPush = VkWriteDescriptorSet.calloc(1, stack)
                        .sType$Default()
                        .dstSet(VK10.VK_NULL_HANDLE)
                        .dstBinding(0)
                        .descriptorCount(1)
                        .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                        .pImageInfo(hizInfo);
                KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                        cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, computePipelineLayout, 1, hizPush);

                int groups = (highWaterSectionSlot + 63) / 64;
                VK10.vkCmdDispatch(cmd, groups, 1, 1);
            }

            // Barrier: Compute SSBO writes -> DrawIndirect + Vertex Shader + Telemetry Readback Copy
            long postCullDstStages = KHRSynchronization2.VK_PIPELINE_STAGE_2_DRAW_INDIRECT_BIT_KHR
                    | KHRSynchronization2.VK_PIPELINE_STAGE_2_VERTEX_SHADER_BIT_KHR
                    | KHRSynchronization2.VK_PIPELINE_STAGE_2_COPY_BIT_KHR;
            if (useMeshShader) {
                postCullDstStages |= EXTMeshShader.VK_PIPELINE_STAGE_MESH_SHADER_BIT_EXT;
            }
            VkMemoryBarrier2.Buffer postCullBarrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                    .dstStageMask(postCullDstStages)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_INDIRECT_COMMAND_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_TRANSFER_READ_BIT_KHR);
            VkDependencyInfo dep2 = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(postCullBarrier);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, dep2);

            // Copy GPU draw/cull telemetry counters to host-visible readback slice
            int readbackSlot = Math.floorMod(frameIndex, FRAMES_IN_FLIGHT);
            VkBufferCopy.Buffer statCopy = VkBufferCopy.calloc(1, stack)
                    .srcOffset(0L)
                    .dstOffset((long) readbackSlot * DRAW_COUNT_BYTES)
                    .size(DRAW_COUNT_BYTES);
            VK10.vkCmdCopyBuffer(cmd, drawCountBuffer.buffer, drawCountReadbackBuffer.buffer, statCopy);

            // 3. Opaque + Translucent Dynamic Rendering passes (if any sections exist)
            if (highWaterSectionSlot > 0) {
                recordDynamicLodPasses(cmd, stack, params, useMeshShader);
                if (params.hizOcclusionEnabled()) {
                    recordHizPyramidBuild(cmd, stack, params);
                    hizValid = true;
                } else {
                    hizValid = false;
                }
            } else {
                hizValid = false;
            }

            // Store current frame's camera + viewProj for next frame's Reverse-Z Hi-Z reprojection
            prevViewProj.set(viewProj);
            prevCamBlockX = (int) Math.floor(params.cameraX());
            prevCamBlockY = (int) Math.floor(params.cameraY());
            prevCamBlockZ = (int) Math.floor(params.cameraZ());
            prevCamFracX = (float) (params.cameraX() - prevCamBlockX);
            prevCamFracY = (float) (params.cameraY() - prevCamBlockY);
            prevCamFracZ = (float) (params.cameraZ() - prevCamBlockZ);
            hasPrevCamera = true;

            // Final Sync2 barrier so RenderPearl / Iris color-space / OIT / UI passes see SeeMore's color writes
            VkMemoryBarrier2.Buffer postRenderBarrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_COLOR_ATTACHMENT_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_GRAPHICS_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_MEMORY_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR);
            VkDependencyInfo dep3 = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(postRenderBarrier);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, dep3);

            VK10.vkCmdWriteTimestamp(cmd, VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, timestampQueryPool, queryBase + 1);
            checkVk(VK10.vkEndCommandBuffer(cmd), "vkEndCommandBuffer");
            context.enqueueGraphicsCommandBuffer(cmd);
        }
    }

    /**
     * Exposes SeeMore's Set 0 descriptor set layout so Iris-Vulkan can bind SeeMore's SSBOs and
     * frame UBO directly as Set 2 in native {@code dh_terrain} / {@code dh_water} graphics pipelines.
     */
    public long set0DescriptorSetLayout() {
        return set0Layout;
    }

    /**
     * Runs SeeMore's staging uploads and GPU compute culler (frustum + watertight LOD + Hi-Z +
     * 6-face bucket culling) in MDI mode so Iris-Vulkan can draw SeeMore's opaque and translucent
     * geometry directly inside the shaderpack's native {@code dh_terrain} / {@code dh_water} passes.
     */
    public boolean prepareExternalLodFrame(
            FrameRenderParams params,
            MaterialPalette palette,
            long dhDepthView,
            float dhNear,
            float dhFar,
            long[] outDrawState) {
        if (closed || params.viewportWidth() <= 0 || params.viewportHeight() <= 0) {
            outDrawState[0] = 0L;
            return false;
        }
        frameIndex++;
        stagingRing.beginFrame(frameIndex);
        quadAllocator.reclaimUpTo(frameIndex);
        frameCopies.clear();
        lastCamBlockX = (int) Math.floor(params.cameraX());
        lastCamBlockZ = (int) Math.floor(params.cameraZ());
        evictIfUnderVramPressure();

        ensureLodDepthTarget(params.viewportWidth(), params.viewportHeight());
        readBackPreviousFrameTelemetry();

        boolean useHiz = hizValid && params.hizOcclusionEnabled() && hasPrevCamera;
        lastFrameUsedMeshShader = false;
        lastFrameUsedHiz = useHiz;

        if (!indexBufferInitialized) {
            stageStaticQuadIndexBuffer();
        }
        stageMaterialPaletteDelta(palette);
        drainPendingSectionUploads();
        stageDirtySectionHeaders();
        stageFrameUniforms(params, useHiz, false);
        stageDrawCountReset();
        stagingRing.flushActiveSlice();

        VkCommandBuffer cmd = context.beginTransientGraphicsCommandBuffer();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int queryBase = Math.floorMod(frameIndex, FRAMES_IN_FLIGHT) * 2;
            VK10.vkCmdResetQueryPool(cmd, timestampQueryPool, queryBase, 2);
            VK10.vkCmdWriteTimestamp(cmd, VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, timestampQueryPool, queryBase);

            if (!frameCopies.isEmpty()) {
                VkBufferCopy.Buffer region = VkBufferCopy.calloc(1, stack);
                for (PendingCopy copy : frameCopies) {
                    region.get(0).srcOffset(copy.srcOffset).dstOffset(copy.dstOffset).size(copy.size);
                    VK10.vkCmdCopyBuffer(cmd, copy.srcBuffer, copy.dstBuffer, region);
                }
            }

            VkMemoryBarrier2.Buffer preComputeBarrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COPY_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_TRANSFER_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_INDEX_INPUT_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_VERTEX_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_DRAW_INDIRECT_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_UNIFORM_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_INDEX_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_INDIRECT_COMMAND_READ_BIT_KHR);

            VkDependencyInfo dep1 = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(preComputeBarrier);
            if (hizNeedsInitialTransition) {
                VkImageMemoryBarrier2.Buffer hizInitBar = VkImageMemoryBarrier2.calloc(1, stack)
                        .sType$Default()
                        .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_TOP_OF_PIPE_BIT_KHR)
                        .srcAccessMask(0L)
                        .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                        .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                        .oldLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED)
                        .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                        .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                        .image(hizImage);
                hizInitBar.subresourceRange()
                        .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                        .baseMipLevel(0)
                        .levelCount(hizMipLevels)
                        .baseArrayLayer(0)
                        .layerCount(1);
                dep1.pImageMemoryBarriers(hizInitBar);
                hizNeedsInitialTransition = false;
            }
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, dep1);

            if (highWaterSectionSlot > 0) {
                VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, computePipeline);
                LongBuffer sets = stack.longs(set0DescriptorSet);
                VK10.vkCmdBindDescriptorSets(
                        cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, computePipelineLayout, 0, sets, null);

                VkDescriptorImageInfo.Buffer hizInfo = VkDescriptorImageInfo.calloc(1, stack)
                        .sampler(hizSampler)
                        .imageView(hizSampledView)
                        .imageLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
                VkWriteDescriptorSet.Buffer hizPush = VkWriteDescriptorSet.calloc(1, stack)
                        .sType$Default()
                        .dstSet(VK10.VK_NULL_HANDLE)
                        .dstBinding(0)
                        .descriptorCount(1)
                        .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                        .pImageInfo(hizInfo);
                KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                        cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, computePipelineLayout, 1, hizPush);

                int groups = (highWaterSectionSlot + 63) / 64;
                VK10.vkCmdDispatch(cmd, groups, 1, 1);
            }

            VkMemoryBarrier2.Buffer postCullBarrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_DRAW_INDIRECT_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_VERTEX_SHADER_BIT_KHR
                            | KHRSynchronization2.VK_PIPELINE_STAGE_2_COPY_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_INDIRECT_COMMAND_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR
                            | KHRSynchronization2.VK_ACCESS_2_TRANSFER_READ_BIT_KHR);
            VkDependencyInfo dep2 = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(postCullBarrier);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, dep2);

            int readbackSlot = Math.floorMod(frameIndex, FRAMES_IN_FLIGHT);
            VkBufferCopy.Buffer statCopy = VkBufferCopy.calloc(1, stack)
                    .srcOffset(0L)
                    .dstOffset((long) readbackSlot * DRAW_COUNT_BYTES)
                    .size(DRAW_COUNT_BYTES);
            VK10.vkCmdCopyBuffer(cmd, drawCountBuffer.buffer, drawCountReadbackBuffer.buffer, statCopy);

            VK10.vkCmdWriteTimestamp(cmd, VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, timestampQueryPool, queryBase + 1);
            checkVk(VK10.vkEndCommandBuffer(cmd), "vkEndCommandBuffer(externalCull)");
            context.enqueueGraphicsCommandBuffer(cmd);
        }

        prevViewProj.set(viewProj);
        prevCamBlockX = (int) Math.floor(params.cameraX());
        prevCamBlockY = (int) Math.floor(params.cameraY());
        prevCamBlockZ = (int) Math.floor(params.cameraZ());
        prevCamFracX = (float) (params.cameraX() - prevCamBlockX);
        prevCamFracY = (float) (params.cameraY() - prevCamBlockY);
        prevCamFracZ = (float) (params.cameraZ() - prevCamBlockZ);
        hasPrevCamera = true;

        lastExternalHizEnabled = params.hizOcclusionEnabled();
        lastExternalMainDepthView = params.mainDepthView();
        lastExternalDhDepthView = dhDepthView;
        lastExternalWidth = params.viewportWidth();
        lastExternalHeight = params.viewportHeight();
        lastExternalVanillaNear = params.vanillaNear();
        lastExternalVanillaFar = params.vanillaFar();
        lastExternalDhNear = dhNear;
        lastExternalDhFar = dhFar;

        boolean active = highWaterSectionSlot > 0;
        outDrawState[0] = active ? 1L : 0L;
        outDrawState[1] = set0DescriptorSet;
        outDrawState[2] = quadIndexBuffer.buffer;
        outDrawState[3] = opaqueIndirectBuffer.buffer;
        outDrawState[4] = drawCountBuffer.buffer;
        outDrawState[5] = 0L;
        outDrawState[6] = MAX_OPAQUE_DRAWS;
        outDrawState[7] = DRAW_CMD_BYTES;
        outDrawState[8] = context.capabilities().drawIndirectCount() ? 1L : 0L;
        outDrawState[9] = Math.min(activeSectionCount * 6, MAX_OPAQUE_DRAWS);
        return active;
    }

    /**
     * Populates Iris-Vulkan's indirect draw descriptor for the translucent {@code dh_water} pass
     * reusing the indirect buffers already generated during this frame's opaque prepare step.
     */
    public void fillExternalTranslucentDrawState(long[] outDrawState) {
        boolean active = !closed && highWaterSectionSlot > 0;
        outDrawState[0] = active ? 1L : 0L;
        outDrawState[1] = set0DescriptorSet;
        outDrawState[2] = quadIndexBuffer.buffer;
        outDrawState[3] = translucentIndirectBuffer.buffer;
        outDrawState[4] = drawCountBuffer.buffer;
        outDrawState[5] = 4L;
        outDrawState[6] = MAX_TRANSLUCENT_DRAWS;
        outDrawState[7] = DRAW_CMD_BYTES;
        outDrawState[8] = context.capabilities().drawIndirectCount() ? 1L : 0L;
        outDrawState[9] = Math.min(activeSectionCount, MAX_TRANSLUCENT_DRAWS);
    }

    /**
     * Builds next frame's unified Reverse-Z Hi-Z pyramid by fusing Minecraft's {@code MainTarget}
     * depth and Iris-Vulkan's {@code dhDepthTex1} (both in {@code VK_IMAGE_LAYOUT_GENERAL}).
     */
    public void buildExternalHiz() {
        if (closed
                || !lastExternalHizEnabled
                || highWaterSectionSlot <= 0
                || hizImage == VK10.VK_NULL_HANDLE
                || lastExternalMainDepthView == VK10.VK_NULL_HANDLE
                || lastExternalDhDepthView == VK10.VK_NULL_HANDLE) {
            hizValid = false;
            return;
        }
        VkCommandBuffer cmd = context.beginTransientGraphicsCommandBuffer();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageMemoryBarrier2.Buffer preHiz = VkImageMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                    .oldLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                    .newLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(hizImage);
            preHiz.subresourceRange()
                    .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                    .baseMipLevel(0)
                    .levelCount(hizMipLevels)
                    .baseArrayLayer(0)
                    .layerCount(1);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(
                    cmd, VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(preHiz));

            VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizInitPipeline);
            VkDescriptorImageInfo.Buffer vanillaImg = VkDescriptorImageInfo.calloc(1, stack)
                    .sampler(nearestSampler)
                    .imageView(lastExternalMainDepthView)
                    .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
            VkDescriptorImageInfo.Buffer dhImg = VkDescriptorImageInfo.calloc(1, stack)
                    .sampler(nearestSampler)
                    .imageView(lastExternalDhDepthView)
                    .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
            VkDescriptorImageInfo.Buffer mip0Img = VkDescriptorImageInfo.calloc(1, stack)
                    .imageView(hizMipViews[0])
                    .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
            VkWriteDescriptorSet.Buffer initWrites = VkWriteDescriptorSet.calloc(3, stack);
            initWrites.get(0)
                    .sType$Default()
                    .dstBinding(0)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .pImageInfo(vanillaImg);
            initWrites.get(1)
                    .sType$Default()
                    .dstBinding(1)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .pImageInfo(dhImg);
            initWrites.get(2)
                    .sType$Default()
                    .dstBinding(2)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                    .pImageInfo(mip0Img);
            KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                    cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizInitPipelineLayout, 0, initWrites);

            ByteBuffer initPc = stack.calloc(32);
            initPc.putInt(0, lastExternalWidth);
            initPc.putInt(4, lastExternalHeight);
            initPc.putInt(8, hizWidth);
            initPc.putInt(12, hizHeight);
            initPc.putFloat(16, lastExternalVanillaNear);
            initPc.putFloat(20, lastExternalVanillaFar);
            initPc.putFloat(24, lastExternalDhNear);
            initPc.putFloat(28, lastExternalDhFar);
            VK10.vkCmdPushConstants(cmd, hizInitPipelineLayout, VK10.VK_SHADER_STAGE_COMPUTE_BIT, 0, initPc);
            VK10.vkCmdDispatch(cmd, (hizWidth + 7) / 8, (hizHeight + 7) / 8, 1);

            VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizDownPipeline);
            VkMemoryBarrier2.Buffer mipBarrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR);
            VkDependencyInfo depMip = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(mipBarrier);

            VkDescriptorImageInfo.Buffer srcInfo = VkDescriptorImageInfo.calloc(1, stack)
                    .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
            VkDescriptorImageInfo.Buffer dstInfo = VkDescriptorImageInfo.calloc(1, stack)
                    .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
            VkWriteDescriptorSet.Buffer downWrites = VkWriteDescriptorSet.calloc(2, stack);
            downWrites.get(0)
                    .sType$Default()
                    .dstBinding(0)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                    .pImageInfo(srcInfo);
            downWrites.get(1)
                    .sType$Default()
                    .dstBinding(1)
                    .descriptorCount(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                    .pImageInfo(dstInfo);
            ByteBuffer downPc = stack.calloc(16);

            int prevW = hizWidth;
            int prevH = hizHeight;
            for (int m = 1; m < hizMipLevels; m++) {
                KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, depMip);
                int dstW = Math.max(1, prevW >> 1);
                int dstH = Math.max(1, prevH >> 1);
                srcInfo.get(0).imageView(hizMipViews[m - 1]);
                dstInfo.get(0).imageView(hizMipViews[m]);
                KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                        cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizDownPipelineLayout, 0, downWrites);
                downPc.putInt(0, prevW);
                downPc.putInt(4, prevH);
                downPc.putInt(8, dstW);
                downPc.putInt(12, dstH);
                VK10.vkCmdPushConstants(cmd, hizDownPipelineLayout, VK10.VK_SHADER_STAGE_COMPUTE_BIT, 0, downPc);
                VK10.vkCmdDispatch(cmd, (dstW + 7) / 8, (dstH + 7) / 8, 1);
                prevW = dstW;
                prevH = dstH;
            }

            VkImageMemoryBarrier2.Buffer postHiz = VkImageMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                    .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                    .oldLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                    .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                    .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                    .image(hizImage);
            postHiz.subresourceRange()
                    .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                    .baseMipLevel(0)
                    .levelCount(hizMipLevels)
                    .baseArrayLayer(0)
                    .layerCount(1);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(
                    cmd, VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(postHiz));

            checkVk(VK10.vkEndCommandBuffer(cmd), "vkEndCommandBuffer(externalHiz)");
            context.enqueueGraphicsCommandBuffer(cmd);
            hizValid = true;
        }
    }

    public EngineMetrics latestMetrics() {
        return latestMetrics;
    }

    public int activeSectionCount() {
        return activeSectionCount;
    }

    public long evictedSectionCount() {
        return evictedSectionCount;
    }

    public int pendingUploadCount() {
        return pendingMeshes.size();
    }

    public boolean isMeshShaderSupported() {
        return meshShaderSupported;
    }

    public boolean lastFrameUsedMeshShader() {
        return lastFrameUsedMeshShader;
    }

    public boolean lastFrameUsedHiz() {
        return lastFrameUsedHiz;
    }

    public long estimatedVramBytes() {
        long buffers = quadArenaBuffer.size
                + sectionTableBuffer.size
                + materialPaletteBuffer.size
                + opaqueIndirectBuffer.size
                + opaqueMetaBuffer.size
                + translucentIndirectBuffer.size
                + translucentMetaBuffer.size
                + drawCountBuffer.size
                + drawCountReadbackBuffer.size
                + frameUboBuffer.size
                + quadIndexBuffer.size
                + stagingRing.totalBytes();
        long depthBytes = (long) lodDepthWidth * lodDepthHeight * 4L;
        long hizBytes = ((long) hizWidth * hizHeight * 4L * 4L) / 3L;
        return buffers + depthBytes + hizBytes;
    }

    private void recordDynamicLodPasses(
            VkCommandBuffer cmd, MemoryStack stack, FrameRenderParams params, boolean useMeshShader) {
        VkViewport.Buffer viewport = VkViewport.calloc(1, stack)
                .x(0f)
                .y(0f)
                .width(params.viewportWidth())
                .height(params.viewportHeight())
                .minDepth(0f)
                .maxDepth(1f);
        VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack);
        scissor.offset().set(0, 0);
        scissor.extent().set(params.viewportWidth(), params.viewportHeight());

        // Push Set 1 descriptor for Minecraft's live MainTarget D32_FLOAT depth view (layout GENERAL)
        VkDescriptorImageInfo.Buffer depthImgInfo = VkDescriptorImageInfo.calloc(1, stack)
                .sampler(nearestSampler)
                .imageView(params.mainDepthView())
                .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
        VkWriteDescriptorSet.Buffer pushWrite = VkWriteDescriptorSet.calloc(1, stack)
                .sType$Default()
                .dstSet(VK10.VK_NULL_HANDLE)
                .dstBinding(0)
                .descriptorCount(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .pImageInfo(depthImgInfo);

        // Single combined Dynamic Rendering pass: clear LodDepth to 0.0 (Reverse-Z far), preserve MainTarget color
        VkRenderingAttachmentInfo.Buffer colorAttachment = VkRenderingAttachmentInfo.calloc(1, stack)
                .sType$Default()
                .imageView(params.mainColorView())
                .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                .loadOp(VK10.VK_ATTACHMENT_LOAD_OP_LOAD)
                .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);

        VkClearValue depthClear = VkClearValue.calloc(stack);
        depthClear.depthStencil().depth(0.0f).stencil(0);

        VkRenderingAttachmentInfo depthAttachment = VkRenderingAttachmentInfo.calloc(stack)
                .sType$Default()
                .imageView(lodDepthView)
                .imageLayout(VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL)
                .loadOp(VK10.VK_ATTACHMENT_LOAD_OP_CLEAR)
                .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE)
                .clearValue(depthClear);

        VkRenderingInfo renderingInfo = VkRenderingInfo.calloc(stack)
                .sType$Default()
                .pColorAttachments(colorAttachment)
                .pDepthAttachment(depthAttachment)
                .layerCount(1);
        renderingInfo.renderArea().offset().set(0, 0);
        renderingInfo.renderArea().extent().set(params.viewportWidth(), params.viewportHeight());

        KHRDynamicRendering.vkCmdBeginRenderingKHR(cmd, renderingInfo);
        VK10.vkCmdSetViewport(cmd, 0, viewport);
        VK10.vkCmdSetScissor(cmd, 0, scissor);

        LongBuffer set0 = stack.longs(set0DescriptorSet);
        VK10.vkCmdBindDescriptorSets(
                cmd, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, graphicsPipelineLayout, 0, set0, null);
        KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                cmd, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, graphicsPipelineLayout, 1, pushWrite);

        if (useMeshShader) {
            // Pass 3A (EXT_mesh_shader): Opaque LODs (zero index buffer, 32-quad hardware meshlets)
            VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, opaqueMeshPipeline);
            if (context.capabilities().drawIndirectCount()) {
                EXTMeshShader.vkCmdDrawMeshTasksIndirectCountEXT(
                        cmd,
                        opaqueIndirectBuffer.buffer,
                        0L,
                        drawCountBuffer.buffer,
                        0L,
                        MAX_OPAQUE_DRAWS,
                        DRAW_CMD_BYTES);
            } else {
                EXTMeshShader.vkCmdDrawMeshTasksIndirectEXT(
                        cmd,
                        opaqueIndirectBuffer.buffer,
                        0L,
                        Math.min(activeSectionCount * 6, MAX_OPAQUE_DRAWS),
                        DRAW_CMD_BYTES);
            }

            // Pass 3B (EXT_mesh_shader): Translucent Water/Ice LODs
            VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, translucentMeshPipeline);
            if (context.capabilities().drawIndirectCount()) {
                EXTMeshShader.vkCmdDrawMeshTasksIndirectCountEXT(
                        cmd,
                        translucentIndirectBuffer.buffer,
                        0L,
                        drawCountBuffer.buffer,
                        4L,
                        MAX_TRANSLUCENT_DRAWS,
                        DRAW_CMD_BYTES);
            } else {
                EXTMeshShader.vkCmdDrawMeshTasksIndirectEXT(
                        cmd,
                        translucentIndirectBuffer.buffer,
                        0L,
                        Math.min(activeSectionCount, MAX_TRANSLUCENT_DRAWS),
                        DRAW_CMD_BYTES);
            }
        } else {
            VK10.vkCmdBindIndexBuffer(cmd, quadIndexBuffer.buffer, 0L, VK10.VK_INDEX_TYPE_UINT32);

            // Pass 3A (Universal MDI): Opaque LODs (1 indirect call)
            VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, opaquePipeline);
            if (context.capabilities().drawIndirectCount()) {
                VK12.vkCmdDrawIndexedIndirectCount(
                        cmd,
                        opaqueIndirectBuffer.buffer,
                        0L,
                        drawCountBuffer.buffer,
                        0L,
                        MAX_OPAQUE_DRAWS,
                        DRAW_CMD_BYTES);
            } else {
                VK10.vkCmdDrawIndexedIndirect(
                        cmd,
                        opaqueIndirectBuffer.buffer,
                        0L,
                        Math.min(activeSectionCount * 6, MAX_OPAQUE_DRAWS),
                        DRAW_CMD_BYTES);
            }

            // Pass 3B (Universal MDI): Translucent Water/Ice LODs
            VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, translucentPipeline);
            if (context.capabilities().drawIndirectCount()) {
                VK12.vkCmdDrawIndexedIndirectCount(
                        cmd,
                        translucentIndirectBuffer.buffer,
                        0L,
                        drawCountBuffer.buffer,
                        4L,
                        MAX_TRANSLUCENT_DRAWS,
                        DRAW_CMD_BYTES);
            } else {
                VK10.vkCmdDrawIndexedIndirect(
                        cmd,
                        translucentIndirectBuffer.buffer,
                        0L,
                        Math.min(activeSectionCount, MAX_TRANSLUCENT_DRAWS),
                        DRAW_CMD_BYTES);
            }
        }

        KHRDynamicRendering.vkCmdEndRenderingKHR(cmd);
    }

    /**
     * Pass 4: Builds the unified Reverse-Z Hi-Z min-depth pyramid from both Minecraft's vanilla
     * {@code MainTarget} depth and SeeMore's opaque {@code LodDepth} for next-frame occlusion culling.
     */
    private void recordHizPyramidBuild(VkCommandBuffer cmd, MemoryStack stack, FrameRenderParams params) {
        VkImageMemoryBarrier2.Buffer preHiz = VkImageMemoryBarrier2.calloc(2, stack);
        preHiz.get(0)
                .sType$Default()
                .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT_KHR)
                .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT_KHR)
                .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                .oldLayout(VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL)
                .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .image(lodDepthImage);
        preHiz.get(0).subresourceRange()
                .aspectMask(VK10.VK_IMAGE_ASPECT_DEPTH_BIT)
                .baseMipLevel(0)
                .levelCount(1)
                .baseArrayLayer(0)
                .layerCount(1);

        preHiz.get(1)
                .sType$Default()
                .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                .oldLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                .newLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .image(hizImage);
        preHiz.get(1).subresourceRange()
                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                .baseMipLevel(0)
                .levelCount(hizMipLevels)
                .baseArrayLayer(0)
                .layerCount(1);

        VkDependencyInfo depPre = VkDependencyInfo.calloc(stack)
                .sType$Default()
                .pImageMemoryBarriers(preHiz);
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, depPre);

        // Pass 4A: Fuse vanillaDepth + lodDepth into Mip 0
        VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizInitPipeline);
        VkDescriptorImageInfo.Buffer vanillaImg = VkDescriptorImageInfo.calloc(1, stack)
                .sampler(nearestSampler)
                .imageView(params.mainDepthView())
                .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
        VkDescriptorImageInfo.Buffer lodImg = VkDescriptorImageInfo.calloc(1, stack)
                .sampler(nearestSampler)
                .imageView(lodDepthView)
                .imageLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
        VkDescriptorImageInfo.Buffer mip0Img = VkDescriptorImageInfo.calloc(1, stack)
                .imageView(hizMipViews[0])
                .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
        VkWriteDescriptorSet.Buffer initWrites = VkWriteDescriptorSet.calloc(3, stack);
        initWrites.get(0)
                .sType$Default()
                .dstBinding(0)
                .descriptorCount(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .pImageInfo(vanillaImg);
        initWrites.get(1)
                .sType$Default()
                .dstBinding(1)
                .descriptorCount(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                .pImageInfo(lodImg);
        initWrites.get(2)
                .sType$Default()
                .dstBinding(2)
                .descriptorCount(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                .pImageInfo(mip0Img);
        KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizInitPipelineLayout, 0, initWrites);

        ByteBuffer initPc = stack.calloc(32);
        initPc.putInt(0, params.viewportWidth());
        initPc.putInt(4, params.viewportHeight());
        initPc.putInt(8, hizWidth);
        initPc.putInt(12, hizHeight);
        initPc.putFloat(16, params.vanillaNear());
        initPc.putFloat(20, params.vanillaFar());
        initPc.putFloat(24, 0.0f);
        initPc.putFloat(28, 0.0f);
        VK10.vkCmdPushConstants(cmd, hizInitPipelineLayout, VK10.VK_SHADER_STAGE_COMPUTE_BIT, 0, initPc);
        VK10.vkCmdDispatch(cmd, (hizWidth + 7) / 8, (hizHeight + 7) / 8, 1);

        // Pass 4B: Iterative 2x2 MIN downsample for mips 1..hizMipLevels-1
        VK10.vkCmdBindPipeline(cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizDownPipeline);
        VkMemoryBarrier2.Buffer mipBarrier = VkMemoryBarrier2.calloc(1, stack)
                .sType$Default()
                .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR);
        VkDependencyInfo depMip = VkDependencyInfo.calloc(stack)
                .sType$Default()
                .pMemoryBarriers(mipBarrier);

        VkDescriptorImageInfo.Buffer srcInfo = VkDescriptorImageInfo.calloc(1, stack)
                .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
        VkDescriptorImageInfo.Buffer dstInfo = VkDescriptorImageInfo.calloc(1, stack)
                .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL);
        VkWriteDescriptorSet.Buffer downWrites = VkWriteDescriptorSet.calloc(2, stack);
        downWrites.get(0)
                .sType$Default()
                .dstBinding(0)
                .descriptorCount(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                .pImageInfo(srcInfo);
        downWrites.get(1)
                .sType$Default()
                .dstBinding(1)
                .descriptorCount(1)
                .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                .pImageInfo(dstInfo);
        ByteBuffer downPc = stack.calloc(16);

        int prevW = hizWidth;
        int prevH = hizHeight;
        for (int m = 1; m < hizMipLevels; m++) {
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, depMip);
            int dstW = Math.max(1, prevW >> 1);
            int dstH = Math.max(1, prevH >> 1);
            srcInfo.get(0).imageView(hizMipViews[m - 1]);
            dstInfo.get(0).imageView(hizMipViews[m]);
            KHRPushDescriptor.vkCmdPushDescriptorSetKHR(
                    cmd, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, hizDownPipelineLayout, 0, downWrites);
            downPc.putInt(0, prevW);
            downPc.putInt(4, prevH);
            downPc.putInt(8, dstW);
            downPc.putInt(12, dstH);
            VK10.vkCmdPushConstants(cmd, hizDownPipelineLayout, VK10.VK_SHADER_STAGE_COMPUTE_BIT, 0, downPc);
            VK10.vkCmdDispatch(cmd, (dstW + 7) / 8, (dstH + 7) / 8, 1);
            prevW = dstW;
            prevH = dstH;
        }

        // Transition entire Hi-Z pyramid GENERAL -> SHADER_READ_ONLY_OPTIMAL for next frame's culler
        VkImageMemoryBarrier2.Buffer postHiz = VkImageMemoryBarrier2.calloc(1, stack)
                .sType$Default()
                .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_WRITE_BIT_KHR)
                .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR)
                .dstAccessMask(KHRSynchronization2.VK_ACCESS_2_SHADER_READ_BIT_KHR)
                .oldLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                .newLayout(VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL)
                .srcQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(VK10.VK_QUEUE_FAMILY_IGNORED)
                .image(hizImage);
        postHiz.subresourceRange()
                .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                .baseMipLevel(0)
                .levelCount(hizMipLevels)
                .baseArrayLayer(0)
                .layerCount(1);
        VkDependencyInfo depPost = VkDependencyInfo.calloc(stack)
                .sType$Default()
                .pImageMemoryBarriers(postHiz);
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, depPost);
    }

    private void stageStaticQuadIndexBuffer() {
        long bytes = (long) MAX_QUADS_PER_BUCKET * 6L * Integer.BYTES;
        StagingRingBuffer.Allocation alloc = stagingRing.allocate(bytes, 4L);
        if (alloc == null) {
            return;
        }
        long addr = alloc.hostAddress();
        for (int q = 0; q < MAX_QUADS_PER_BUCKET; q++) {
            int vBase = q << 2;
            long off = addr + (long) q * 24L;
            MemoryUtil.memPutInt(off, vBase);
            MemoryUtil.memPutInt(off + 4L, vBase + 1);
            MemoryUtil.memPutInt(off + 8L, vBase + 2);
            MemoryUtil.memPutInt(off + 12L, vBase + 2);
            MemoryUtil.memPutInt(off + 16L, vBase + 1);
            MemoryUtil.memPutInt(off + 20L, vBase + 3);
        }
        frameCopies.add(new PendingCopy(alloc.vkBuffer(), alloc.bufferOffset(), quadIndexBuffer.buffer, 0L, bytes));
        indexBufferInitialized = true;
    }

    private void stageMaterialPaletteDelta(MaterialPalette palette) {
        int total = Math.min(palette.gpuMaterialCount(), MAX_MATERIALS);
        if (total <= uploadedMaterialCount) {
            return;
        }
        int delta = total - uploadedMaterialCount;
        long bytes = (long) delta * MaterialPalette.GPU_MATERIAL_STRIDE_BYTES;
        StagingRingBuffer.Allocation alloc = stagingRing.allocate(bytes, 16L);
        if (alloc == null) {
            return;
        }
        ByteBuffer dst = MemoryUtil.memByteBuffer(alloc.hostAddress(), (int) bytes);
        int written = palette.writeGpuMaterials(uploadedMaterialCount, dst);
        if (written > 0) {
            long writtenBytes = (long) written * MaterialPalette.GPU_MATERIAL_STRIDE_BYTES;
            frameCopies.add(new PendingCopy(
                    alloc.vkBuffer(),
                    alloc.bufferOffset(),
                    materialPaletteBuffer.buffer,
                    (long) uploadedMaterialCount * MaterialPalette.GPU_MATERIAL_STRIDE_BYTES,
                    writtenBytes));
            uploadedMaterialCount += written;
        }
    }

    private void drainPendingSectionUploads() {
        int processed = 0;
        while (processed < MAX_UPLOADS_PER_FRAME) {
            SectionMeshData mesh = pendingMeshes.peek();
            if (mesh == null) {
                break;
            }
            int totalQuads = mesh.totalQuadCount();
            long quadBytes = (long) totalQuads * PackedQuad.BYTES;
            StagingRingBuffer.Allocation quadAlloc = null;
            if (quadBytes > 0L) {
                quadAlloc = stagingRing.allocate(quadBytes, 8L);
                if (quadAlloc == null) {
                    break; // Staging ring full this frame; seamlessly resume next frame
                }
            }
            pendingMeshes.poll();
            processed++;
            applySectionMesh(mesh, quadAlloc);
        }
    }

    private void applySectionMesh(SectionMeshData mesh, StagingRingBuffer.@org.jspecify.annotations.Nullable Allocation quadStaging) {
        long key = mesh.sectionKey();
        int slotIdx = keyToSlot.get(key);
        boolean wasPresent = slotIdx >= 0 && sectionSlots[slotIdx] != null && sectionSlots[slotIdx].active;

        if (mesh.isEmpty()) {
            if (wasPresent) {
                SectionSlot slot = sectionSlots[slotIdx];
                if (slot.quadCount > 0) {
                    quadAllocator.freeDeferred(slot.quadOffset, slot.quadCount, frameIndex + FRAMES_IN_FLIGHT);
                }
                slot.active = false;
                slot.quadCount = 0;
                activeSectionCount--;
                dirtyHeaderSlots.add(slotIdx);
                updateParentChildCount(key, -1);
                if (LodSectionKey.lodLevel(key) > 0) {
                    markDirectChildrenDirty(key);
                }
            }
            return;
        }

        int totalQuads = mesh.totalQuadCount();
        int arenaOffset = quadAllocator.allocate(totalQuads);
        if (arenaOffset < 0) {
            evictFarthestSections(Math.max(totalQuads * 4, 262_144), 256, key);
            LOGGER.warn("SeeMore QuadArenaSSBO full (used={}/{}); skipping section {}", quadAllocator.usedSlots(), quadAllocator.capacitySlots(), LodSectionKey.format(key));
            return;
        }

        if (slotIdx < 0) {
            if (freeSectionSlots.isEmpty() && highWaterSectionSlot >= MAX_SECTIONS) {
                evictFarthestSections(0, 256, key);
            }
            if (!freeSectionSlots.isEmpty()) {
                slotIdx = freeSectionSlots.removeInt(freeSectionSlots.size() - 1);
            } else if (highWaterSectionSlot < MAX_SECTIONS) {
                slotIdx = highWaterSectionSlot++;
            } else {
                quadAllocator.freeDeferred(arenaOffset, totalQuads, frameIndex);
                return;
            }
            keyToSlot.put(key, slotIdx);
            if (sectionSlots[slotIdx] == null) {
                sectionSlots[slotIdx] = new SectionSlot(key);
            }
        }

        SectionSlot slot = sectionSlots[slotIdx];
        if (slot.active && slot.quadCount > 0) {
            quadAllocator.freeDeferred(slot.quadOffset, slot.quadCount, frameIndex + FRAMES_IN_FLIGHT);
        }
        if (!slot.active) {
            activeSectionCount++;
            updateParentChildCount(key, +1);
        }

        slot.key = key;
        slot.active = true;
        slot.quadOffset = arenaOffset;
        slot.quadCount = totalQuads;
        slot.minX = mesh.minX();
        slot.minY = mesh.minY();
        slot.minZ = mesh.minZ();
        slot.maxX = mesh.maxX();
        slot.maxY = mesh.maxY();
        slot.maxZ = mesh.maxZ();
        for (int b = 0; b < SectionMeshData.BUCKET_COUNT; b++) {
            slot.bucketCounts[b] = mesh.bucketCount(b);
        }

        if (quadStaging != null && totalQuads > 0) {
            long[] quads = mesh.quads();
            long dstAddr = quadStaging.hostAddress();
            for (int i = 0; i < totalQuads; i++) {
                MemoryUtil.memPutLong(dstAddr + ((long) i << 3), quads[i]);
            }
            frameCopies.add(new PendingCopy(
                    quadStaging.vkBuffer(),
                    quadStaging.bufferOffset(),
                    quadArenaBuffer.buffer,
                    (long) arenaOffset * PackedQuad.BYTES,
                    (long) totalQuads * PackedQuad.BYTES));
        }

        dirtyHeaderSlots.add(slotIdx);
        // Notify direct children if this section is a newly active parent
        int lod = LodSectionKey.lodLevel(key);
        if (lod > 0 && !wasPresent) {
            markDirectChildrenDirty(key);
        }
    }

    private void updateParentChildCount(long childKey, int delta) {
        int lod = LodSectionKey.lodLevel(childKey);
        if (lod >= LodSectionKey.MAX_LOD) {
            return;
        }
        long parentKey = LodSectionKey.parentKey(childKey);
        int prev = childMeshCountByParent.get(parentKey);
        int next = Math.max(0, prev + delta);
        if (next == 0) {
            childMeshCountByParent.remove(parentKey);
        } else {
            childMeshCountByParent.put(parentKey, next);
        }
        if ((prev == 0) != (next == 0) && keyToSlot.get(parentKey) >= 0) {
            dirtyHeaderSlots.add(keyToSlot.get(parentKey));
        }
    }

    private void markDirectChildrenDirty(long parentKey) {
        int childLod = LodSectionKey.lodLevel(parentKey) - 1;
        int bx = LodSectionKey.sectionX(parentKey) << 1;
        int by = LodSectionKey.sectionY(parentKey) << 1;
        int bz = LodSectionKey.sectionZ(parentKey) << 1;
        for (int dy = 0; dy < 2; dy++) {
            for (int dz = 0; dz < 2; dz++) {
                for (int dx = 0; dx < 2; dx++) {
                    long ck = LodSectionKey.pack(childLod, bx + dx, by + dy, bz + dz);
                    int cSlot = keyToSlot.get(ck);
                    if (cSlot >= 0) {
                        dirtyHeaderSlots.add(cSlot);
                    }
                }
            }
        }
    }

    /**
     * Computes distance-over-scale eviction priority relative to the active render camera.
     * Far fine-LOD sections (L0/L1 outside their detail ring) evict first while nearby L0 sections
     * and distant coarse L3..L5 horizon shells stay resident.
     */
    public static double computeEvictionScore(long sectionKey, int camBlockX, int camBlockZ) {
        int lod = LodSectionKey.lodLevel(sectionKey);
        int span = LodSectionKey.sectionSpanBlocks(lod);
        double cx = LodSectionKey.sectionToBlockOrigin(lod, LodSectionKey.sectionX(sectionKey)) + span * 0.5;
        double cz = LodSectionKey.sectionToBlockOrigin(lod, LodSectionKey.sectionZ(sectionKey)) + span * 0.5;
        double dx = cx - camBlockX;
        double dz = cz - camBlockZ;
        return Math.hypot(dx, dz) / (double) (1 << (lod * 2));
    }

    private void evictIfUnderVramPressure() {
        int quadHighWater = (int) (QUAD_ARENA_CAPACITY * 0.90);
        int quadLowWater = (int) (QUAD_ARENA_CAPACITY * 0.80);
        boolean quadPressure = quadAllocator.usedSlots() > quadHighWater;
        boolean slotPressure = activeSectionCount > (MAX_SECTIONS - 512);
        if (!quadPressure && !slotPressure) {
            return;
        }
        int targetFreeQuads = quadPressure ? (quadAllocator.usedSlots() - quadLowWater) : 0;
        int targetFreeSlots = slotPressure ? 1024 : 256;
        evictFarthestSections(targetFreeQuads, targetFreeSlots, Long.MIN_VALUE);
    }

    private void evictFarthestSections(int targetFreeQuads, int targetFreeSlots, long protectKey) {
        int maxEvict = Math.max(64, targetFreeSlots);
        int[] topSlots = new int[maxEvict];
        double[] topScores = new double[maxEvict];
        int count = 0;
        int minIdx = 0;
        double minScore = Double.POSITIVE_INFINITY;

        for (int i = 0; i < highWaterSectionSlot; i++) {
            SectionSlot slot = sectionSlots[i];
            if (slot == null || !slot.active || slot.key == protectKey) {
                continue;
            }
            double score = computeEvictionScore(slot.key, lastCamBlockX, lastCamBlockZ);
            if (count < maxEvict) {
                topSlots[count] = i;
                topScores[count] = score;
                if (score < minScore) {
                    minScore = score;
                    minIdx = count;
                }
                count++;
            } else if (score > minScore) {
                topSlots[minIdx] = i;
                topScores[minIdx] = score;
                minScore = topScores[0];
                minIdx = 0;
                for (int k = 1; k < count; k++) {
                    if (topScores[k] < minScore) {
                        minScore = topScores[k];
                        minIdx = k;
                    }
                }
            }
        }
        if (count == 0) {
            return;
        }

        long retireFrame = frameIndex + FRAMES_IN_FLIGHT;
        int freedQuads = 0;
        int evictedNow = 0;
        for (int k = 0; k < count; k++) {
            int slotIdx = topSlots[k];
            SectionSlot slot = sectionSlots[slotIdx];
            if (slot == null || !slot.active) {
                continue;
            }
            long evictedKey = slot.key;
            if (slot.quadCount > 0) {
                quadAllocator.freeDeferred(slot.quadOffset, slot.quadCount, retireFrame);
                freedQuads += slot.quadCount;
            }
            slot.active = false;
            slot.quadCount = 0;
            activeSectionCount--;
            evictedSectionCount++;
            evictedNow++;
            keyToSlot.remove(evictedKey);
            freeSectionSlots.add(slotIdx);
            dirtyHeaderSlots.add(slotIdx);
            updateParentChildCount(evictedKey, -1);
            if (LodSectionKey.lodLevel(evictedKey) > 0) {
                markDirectChildrenDirty(evictedKey);
            }
            if (evictedNow >= targetFreeSlots && freedQuads >= targetFreeQuads) {
                break;
            }
        }
        if (evictedNow > 0) {
            LOGGER.info(
                    "Evicted {} distant GPU sections ({} quads deferred) to keep VRAM within budget (active={}, quadUsed={}/{})",
                    evictedNow,
                    freedQuads,
                    activeSectionCount,
                    quadAllocator.usedSlots(),
                    quadAllocator.capacitySlots());
        }
    }

    private void stageDirtySectionHeaders() {
        if (dirtyHeaderSlots.isEmpty()) {
            return;
        }
        int[] slots = dirtyHeaderSlots.toIntArray();
        dirtyHeaderSlots.clear();
        for (int i = 0; i < slots.length; i++) {
            int slotIdx = slots[i];
            if (slotIdx < 0 || slotIdx >= MAX_SECTIONS) {
                continue;
            }
            SectionSlot slot = sectionSlots[slotIdx];
            if (slot == null) {
                continue;
            }
            StagingRingBuffer.Allocation alloc = stagingRing.allocate(SECTION_HEADER_BYTES, 16L);
            if (alloc == null) {
                for (int j = i; j < slots.length; j++) {
                    dirtyHeaderSlots.add(slots[j]);
                }
                break;
            }
            writeSectionHeader(slot, alloc.hostAddress());
            frameCopies.add(new PendingCopy(
                    alloc.vkBuffer(),
                    alloc.bufferOffset(),
                    sectionTableBuffer.buffer,
                    (long) slotIdx * SECTION_HEADER_BYTES,
                    SECTION_HEADER_BYTES));
        }
    }

    private void writeSectionHeader(SectionSlot slot, long addr) {
        int lod = LodSectionKey.lodLevel(slot.key);
        int originX = LodSectionKey.sectionToBlockOrigin(lod, LodSectionKey.sectionX(slot.key));
        int originY = LodSectionKey.sectionToBlockOrigin(lod, LodSectionKey.sectionY(slot.key));
        int originZ = LodSectionKey.sectionToBlockOrigin(lod, LodSectionKey.sectionZ(slot.key));

        boolean hasParent = false;
        if (lod < LodSectionKey.MAX_LOD) {
            int pSlot = keyToSlot.get(LodSectionKey.parentKey(slot.key));
            hasParent = pSlot >= 0 && sectionSlots[pSlot] != null && sectionSlots[pSlot].active;
        }
        boolean hasChildren = lod > 0 && childMeshCountByParent.get(slot.key) > 0;
        int flags = lod
                | (slot.active ? 256 : 0)
                | (hasParent ? 512 : 0)
                | (hasChildren ? 1024 : 0);

        // ivec4 originAndLod
        MemoryUtil.memPutInt(addr, originX);
        MemoryUtil.memPutInt(addr + 4L, originY);
        MemoryUtil.memPutInt(addr + 8L, originZ);
        MemoryUtil.memPutInt(addr + 12L, flags);

        // uvec4 aabbAndBase
        int p0 = (slot.minX & 0xFF)
                | ((slot.minY & 0xFF) << 8)
                | ((slot.minZ & 0xFF) << 16)
                | ((slot.maxX & 0xFF) << 24);
        int p1 = (slot.maxY & 0xFF) | ((slot.maxZ & 0xFF) << 8);
        MemoryUtil.memPutInt(addr + 16L, p0);
        MemoryUtil.memPutInt(addr + 20L, p1);
        MemoryUtil.memPutInt(addr + 24L, slot.quadOffset);
        MemoryUtil.memPutInt(addr + 28L, slot.bucketCounts[SectionMeshData.BUCKET_TRANSLUCENT]);

        // uvec4 opaqueCounts0 (+Y, -Y, +Z, -Z)
        MemoryUtil.memPutInt(addr + 32L, slot.bucketCounts[0]);
        MemoryUtil.memPutInt(addr + 36L, slot.bucketCounts[1]);
        MemoryUtil.memPutInt(addr + 40L, slot.bucketCounts[2]);
        MemoryUtil.memPutInt(addr + 44L, slot.bucketCounts[3]);

        // uvec4 opaqueCounts1 (+X, -X, 0, 0)
        MemoryUtil.memPutInt(addr + 48L, slot.bucketCounts[4]);
        MemoryUtil.memPutInt(addr + 52L, slot.bucketCounts[5]);
        MemoryUtil.memPutInt(addr + 56L, 0);
        MemoryUtil.memPutInt(addr + 60L, 0);
    }

    private void stageFrameUniforms(FrameRenderParams params, boolean useHiz, boolean useMeshShader) {
        StagingRingBuffer.Allocation alloc = stagingRing.allocate(FRAME_UBO_BYTES, 256L);
        if (alloc == null) {
            return;
        }
        float aspect = (float) params.viewportWidth() / Math.max(1f, (float) params.viewportHeight());
        buildInfiniteReverseZPerspective(params.fovYRadians(), aspect, params.vanillaNear(), infReverseZProj);
        infReverseZProj.mul(params.viewRotationMatrix(), viewProj);
        extractReverseZFrustumPlanes(viewProj, frustumPlanes);

        long addr = alloc.hostAddress();
        viewProj.getToAddress(addr);
        (hasPrevCamera ? prevViewProj : viewProj).getToAddress(addr + 64L);
        long cursor = addr + 128L;
        for (int i = 0; i < 24; i++) {
            MemoryUtil.memPutFloat(cursor, frustumPlanes[i]);
            cursor += 4L;
        }

        int camBlockX = (int) Math.floor(params.cameraX());
        int camBlockY = (int) Math.floor(params.cameraY());
        int camBlockZ = (int) Math.floor(params.cameraZ());
        float camFracX = (float) (params.cameraX() - camBlockX);
        float camFracY = (float) (params.cameraY() - camBlockY);
        float camFracZ = (float) (params.cameraZ() - camBlockZ);

        // ivec4 camOriginAndCount
        MemoryUtil.memPutInt(cursor, camBlockX);
        MemoryUtil.memPutInt(cursor + 4L, camBlockY);
        MemoryUtil.memPutInt(cursor + 8L, camBlockZ);
        MemoryUtil.memPutInt(cursor + 12L, highWaterSectionSlot);
        cursor += 16L;

        // vec4 camFracAndNear
        MemoryUtil.memPutFloat(cursor, camFracX);
        MemoryUtil.memPutFloat(cursor + 4L, camFracY);
        MemoryUtil.memPutFloat(cursor + 8L, camFracZ);
        MemoryUtil.memPutFloat(cursor + 12L, params.vanillaNear());
        cursor += 16L;

        // ivec4 prevCamOriginAndFlags
        int flags = (useHiz ? 1 : 0) | (useMeshShader ? 2 : 0) | (params.shaderPackActive() ? 4 : 0);
        MemoryUtil.memPutInt(cursor, hasPrevCamera ? prevCamBlockX : camBlockX);
        MemoryUtil.memPutInt(cursor + 4L, hasPrevCamera ? prevCamBlockY : camBlockY);
        MemoryUtil.memPutInt(cursor + 8L, hasPrevCamera ? prevCamBlockZ : camBlockZ);
        MemoryUtil.memPutInt(cursor + 12L, flags);
        cursor += 16L;

        // vec4 prevCamFracAndHiz
        MemoryUtil.memPutFloat(cursor, hasPrevCamera ? prevCamFracX : camFracX);
        MemoryUtil.memPutFloat(cursor + 4L, hasPrevCamera ? prevCamFracY : camFracY);
        MemoryUtil.memPutFloat(cursor + 8L, hasPrevCamera ? prevCamFracZ : camFracZ);
        MemoryUtil.memPutFloat(cursor + 12L, (float) hizMipLevels);
        cursor += 16L;

        // vec4 hizSizeAndVanilla
        MemoryUtil.memPutFloat(cursor, (float) hizWidth);
        MemoryUtil.memPutFloat(cursor + 4L, (float) hizHeight);
        MemoryUtil.memPutFloat(cursor + 8L, (float) params.viewportWidth());
        MemoryUtil.memPutFloat(cursor + 12L, (float) params.viewportHeight());
        cursor += 16L;

        // vec4 vanillaRangeAndLodDist
        MemoryUtil.memPutFloat(cursor, params.vanillaFar());
        MemoryUtil.memPutFloat(cursor + 4L, params.vanillaFadeStartBlocks());
        MemoryUtil.memPutFloat(cursor + 8L, params.vanillaFadeEndBlocks());
        MemoryUtil.memPutFloat(cursor + 12L, params.maxLodDistanceBlocks());
        cursor += 16L;

        // vec4 fogColor
        MemoryUtil.memPutFloat(cursor, params.fogR());
        MemoryUtil.memPutFloat(cursor + 4L, params.fogG());
        MemoryUtil.memPutFloat(cursor + 8L, params.fogB());
        MemoryUtil.memPutFloat(cursor + 12L, params.fogA());
        cursor += 16L;

        // vec4 fogParams
        MemoryUtil.memPutFloat(cursor, params.fogEnvStart());
        MemoryUtil.memPutFloat(cursor + 4L, params.fogEnvEnd());
        MemoryUtil.memPutFloat(cursor + 8L, params.fogRdStart());
        MemoryUtil.memPutFloat(cursor + 12L, params.fogRdEnd());
        cursor += 16L;

        // vec4 lightingAndSplit
        MemoryUtil.memPutFloat(cursor, Math.max(0.12f, params.skyBrightness()));
        MemoryUtil.memPutFloat(cursor + 4L, 0.08f);
        MemoryUtil.memPutFloat(cursor + 8L, params.baseLodSplitDistanceBlocks());
        MemoryUtil.memPutFloat(cursor + 12L, params.timeSeconds());
        cursor += 16L;

        // vec4 vanillaCenterRelCam (xy = vanilla chunk center minus render camera XZ)
        MemoryUtil.memPutFloat(cursor, (float) (params.vanillaCenterX() - params.cameraX()));
        MemoryUtil.memPutFloat(cursor + 4L, (float) (params.vanillaCenterZ() - params.cameraZ()));
        MemoryUtil.memPutFloat(cursor + 8L, 0.0f);
        MemoryUtil.memPutFloat(cursor + 12L, 0.0f);
        cursor += 16L;

        // vec4 sunDirAndParams (xyz = normalized world sun direction, w = clamped daylight elevation)
        float sunLen = (float) Math.sqrt(
                params.sunDirX() * params.sunDirX()
                        + params.sunDirY() * params.sunDirY()
                        + params.sunDirZ() * params.sunDirZ());
        float sx = sunLen > 1.0e-4f ? params.sunDirX() / sunLen : 0.35f;
        float sy = sunLen > 1.0e-4f ? params.sunDirY() / sunLen : 0.86f;
        float sz = sunLen > 1.0e-4f ? params.sunDirZ() / sunLen : 0.37f;
        MemoryUtil.memPutFloat(cursor, sx);
        MemoryUtil.memPutFloat(cursor + 4L, sy);
        MemoryUtil.memPutFloat(cursor + 8L, sz);
        MemoryUtil.memPutFloat(cursor + 12L, Math.max(0.0f, Math.min(1.0f, sy)));

        frameCopies.add(new PendingCopy(alloc.vkBuffer(), alloc.bufferOffset(), frameUboBuffer.buffer, 0L, FRAME_UBO_BYTES));
    }

    private void stageDrawCountReset() {
        StagingRingBuffer.Allocation alloc = stagingRing.allocate(DRAW_COUNT_BYTES, 16L);
        if (alloc == null) {
            return;
        }
        long addr = alloc.hostAddress();
        MemoryUtil.memPutInt(addr, 0);
        MemoryUtil.memPutInt(addr + 4L, 0);
        MemoryUtil.memPutInt(addr + 8L, 0);
        MemoryUtil.memPutInt(addr + 12L, 0);
        MemoryUtil.memPutInt(addr + 16L, 0);
        MemoryUtil.memPutInt(addr + 20L, MAX_OPAQUE_DRAWS);
        MemoryUtil.memPutInt(addr + 24L, MAX_TRANSLUCENT_DRAWS);
        MemoryUtil.memPutInt(addr + 28L, 0);
        MemoryUtil.memPutInt(addr + 32L, 0);
        MemoryUtil.memPutInt(addr + 36L, 0);
        MemoryUtil.memPutInt(addr + 40L, 0);
        MemoryUtil.memPutInt(addr + 44L, 0);
        frameCopies.add(new PendingCopy(alloc.vkBuffer(), alloc.bufferOffset(), drawCountBuffer.buffer, 0L, DRAW_COUNT_BYTES));
    }

    private void readBackPreviousFrameTelemetry() {
        if (frameIndex <= FRAMES_IN_FLIGHT) {
            return;
        }
        long completedFrame = frameIndex - FRAMES_IN_FLIGHT;
        int slot = Math.floorMod(completedFrame, FRAMES_IN_FLIGHT);
        double gpuMs = latestMetrics.gpuPassMillis();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer timestamps = stack.callocLong(2);
            int res = VK10.vkGetQueryPoolResults(
                    context.device(),
                    timestampQueryPool,
                    slot * 2,
                    2,
                    timestamps,
                    Long.BYTES,
                    VK10.VK_QUERY_RESULT_64_BIT);
            if (res == VK10.VK_SUCCESS) {
                long deltaTicks = timestamps.get(1) - timestamps.get(0);
                if (deltaTicks >= 0L) {
                    gpuMs = (deltaTicks * (double) context.capabilities().timestampPeriodNs()) * 1e-6;
                }
            }
        }

        Vma.vmaInvalidateAllocation(vmaAllocator, drawCountReadbackBuffer.allocation, (long) slot * DRAW_COUNT_BYTES, DRAW_COUNT_BYTES);
        long base = drawCountReadbackMapped + (long) slot * DRAW_COUNT_BYTES;
        int visibleSections = MemoryUtil.memGetInt(base + 8L);
        int frustumCulled = MemoryUtil.memGetInt(base + 12L);
        long visibleQuads = Integer.toUnsignedLong(MemoryUtil.memGetInt(base + 16L));
        int hizCulled = MemoryUtil.memGetInt(base + 32L);

        latestMetrics = new EngineMetrics(
                completedFrame,
                gpuMs,
                gpuMs,
                gpuMs,
                activeSectionCount,
                visibleSections,
                frustumCulled,
                hizCulled,
                visibleQuads,
                estimatedVramBytes(),
                0L,
                0,
                pendingMeshes.size());
    }

    private void ensureLodDepthTarget(int width, int height) {
        if (lodDepthImage != VK10.VK_NULL_HANDLE
                && hizImage != VK10.VK_NULL_HANDLE
                && lodDepthWidth == width
                && lodDepthHeight == height) {
            return;
        }
        if (lodDepthImage != VK10.VK_NULL_HANDLE) {
            long oldImg = lodDepthImage;
            long oldAlloc = lodDepthAllocation;
            long oldView = lodDepthView;
            VkDevice dev = context.device();
            context.deferDestroy(() -> {
                if (oldView != VK10.VK_NULL_HANDLE) {
                    VK10.vkDestroyImageView(dev, oldView, null);
                }
                if (oldImg != VK10.VK_NULL_HANDLE && oldAlloc != MemoryUtil.NULL) {
                    Vma.vmaDestroyImage(vmaAllocator, oldImg, oldAlloc);
                }
            });
            lodDepthImage = VK10.VK_NULL_HANDLE;
            lodDepthAllocation = MemoryUtil.NULL;
            lodDepthView = VK10.VK_NULL_HANDLE;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo imgInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .imageType(VK10.VK_IMAGE_TYPE_2D)
                    .format(VK10.VK_FORMAT_D32_SFLOAT)
                    .mipLevels(1)
                    .arrayLayers(1)
                    .samples(VK10.VK_SAMPLE_COUNT_1_BIT)
                    .tiling(VK10.VK_IMAGE_TILING_OPTIMAL)
                    .usage(VK10.VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT | VK10.VK_IMAGE_USAGE_SAMPLED_BIT)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE)
                    .initialLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED);
            imgInfo.extent().set(width, height, 1);

            VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack)
                    .usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
            LongBuffer outImg = stack.callocLong(1);
            PointerBuffer outAlloc = stack.callocPointer(1);
            checkVk(Vma.vmaCreateImage(vmaAllocator, imgInfo, allocInfo, outImg, outAlloc, null), "vmaCreateImage(lodDepth)");
            lodDepthImage = outImg.get(0);
            lodDepthAllocation = outAlloc.get(0);

            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(lodDepthImage)
                    .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D)
                    .format(VK10.VK_FORMAT_D32_SFLOAT);
            viewInfo.subresourceRange()
                    .aspectMask(VK10.VK_IMAGE_ASPECT_DEPTH_BIT)
                    .baseMipLevel(0)
                    .levelCount(1)
                    .baseArrayLayer(0)
                    .layerCount(1);
            LongBuffer outView = stack.callocLong(1);
            checkVk(VK10.vkCreateImageView(context.device(), viewInfo, null, outView), "vkCreateImageView(lodDepth)");
            lodDepthView = outView.get(0);
            lodDepthWidth = width;
            lodDepthHeight = height;
        }

        // Rebuild Reverse-Z Hi-Z R32_SFLOAT pyramid sized to power-of-two <= viewport (capped at 1024)
        if (hizImage != VK10.VK_NULL_HANDLE) {
            long oldImg = hizImage;
            long oldAlloc = hizAllocation;
            long oldSampled = hizSampledView;
            long[] oldMips = hizMipViews;
            VkDevice dev = context.device();
            context.deferDestroy(() -> {
                for (long mv : oldMips) {
                    if (mv != VK10.VK_NULL_HANDLE) {
                        VK10.vkDestroyImageView(dev, mv, null);
                    }
                }
                if (oldSampled != VK10.VK_NULL_HANDLE) {
                    VK10.vkDestroyImageView(dev, oldSampled, null);
                }
                if (oldImg != VK10.VK_NULL_HANDLE && oldAlloc != MemoryUtil.NULL) {
                    Vma.vmaDestroyImage(vmaAllocator, oldImg, oldAlloc);
                }
            });
            hizImage = VK10.VK_NULL_HANDLE;
            hizAllocation = MemoryUtil.NULL;
            hizSampledView = VK10.VK_NULL_HANDLE;
            hizMipViews = new long[0];
        }

        int targetW = Math.max(1, Integer.highestOneBit(Math.min(Math.max(1, width), 1024)));
        int targetH = Math.max(1, Integer.highestOneBit(Math.min(Math.max(1, height), 1024)));
        int mips = 1 + (31 - Integer.numberOfLeadingZeros(Math.max(targetW, targetH)));

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo hizInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .imageType(VK10.VK_IMAGE_TYPE_2D)
                    .format(VK10.VK_FORMAT_R32_SFLOAT)
                    .mipLevels(mips)
                    .arrayLayers(1)
                    .samples(VK10.VK_SAMPLE_COUNT_1_BIT)
                    .tiling(VK10.VK_IMAGE_TILING_OPTIMAL)
                    .usage(VK10.VK_IMAGE_USAGE_STORAGE_BIT | VK10.VK_IMAGE_USAGE_SAMPLED_BIT)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE)
                    .initialLayout(VK10.VK_IMAGE_LAYOUT_UNDEFINED);
            hizInfo.extent().set(targetW, targetH, 1);

            VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack)
                    .usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
            LongBuffer outImg = stack.callocLong(1);
            PointerBuffer outAlloc = stack.callocPointer(1);
            checkVk(Vma.vmaCreateImage(vmaAllocator, hizInfo, allocInfo, outImg, outAlloc, null), "vmaCreateImage(hiz)");
            hizImage = outImg.get(0);
            hizAllocation = outAlloc.get(0);

            VkImageViewCreateInfo fullViewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(hizImage)
                    .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D)
                    .format(VK10.VK_FORMAT_R32_SFLOAT);
            fullViewInfo.subresourceRange()
                    .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                    .baseMipLevel(0)
                    .levelCount(mips)
                    .baseArrayLayer(0)
                    .layerCount(1);
            LongBuffer outView = stack.callocLong(1);
            checkVk(VK10.vkCreateImageView(context.device(), fullViewInfo, null, outView), "vkCreateImageView(hizFull)");
            hizSampledView = outView.get(0);

            hizMipViews = new long[mips];
            for (int m = 0; m < mips; m++) {
                VkImageViewCreateInfo mipViewInfo = VkImageViewCreateInfo.calloc(stack)
                        .sType$Default()
                        .image(hizImage)
                        .viewType(VK10.VK_IMAGE_VIEW_TYPE_2D)
                        .format(VK10.VK_FORMAT_R32_SFLOAT);
                mipViewInfo.subresourceRange()
                        .aspectMask(VK10.VK_IMAGE_ASPECT_COLOR_BIT)
                        .baseMipLevel(m)
                        .levelCount(1)
                        .baseArrayLayer(0)
                        .layerCount(1);
                checkVk(VK10.vkCreateImageView(context.device(), mipViewInfo, null, outView), "vkCreateImageView(hizMip)");
                hizMipViews[m] = outView.get(0);
            }

            hizWidth = targetW;
            hizHeight = targetH;
            hizMipLevels = mips;
            hizValid = false;
            hizNeedsInitialTransition = true;
        }
    }

    /**
     * Builds a right-handed Infinite Reverse-Z perspective matrix matching Minecraft 26.3's
     * positive-viewport clockwise projection ({@code ndc.z = zNear / viewZ}).
     */
    public static void buildInfiniteReverseZPerspective(float fovYRadians, float aspect, float zNear, Matrix4f dst) {
        float f = (float) (1.0 / Math.tan(fovYRadians * 0.5));
        dst.zero();
        dst.m00(f / aspect);
        dst.m11(f);
        dst.m22(0.0f);
        dst.m23(-1.0f);
        dst.m32(zNear);
        dst.m33(0.0f);
    }

    /**
     * Extracts 6 normalized Reverse-Z clip-space frustum planes from {@code viewProj}.
     */
    public static void extractReverseZFrustumPlanes(Matrix4f m, float[] out24) {
        // Left: row3 + row0
        writeNormalizedPlane(out24, 0, m.m03() + m.m00(), m.m13() + m.m10(), m.m23() + m.m20(), m.m33() + m.m30());
        // Right: row3 - row0
        writeNormalizedPlane(out24, 4, m.m03() - m.m00(), m.m13() - m.m10(), m.m23() - m.m20(), m.m33() - m.m30());
        // Bottom: row3 + row1
        writeNormalizedPlane(out24, 8, m.m03() + m.m01(), m.m13() + m.m11(), m.m23() + m.m21(), m.m33() + m.m31());
        // Top: row3 - row1
        writeNormalizedPlane(out24, 12, m.m03() - m.m01(), m.m13() - m.m11(), m.m23() - m.m21(), m.m33() - m.m31());
        // Near (Reverse-Z: z <= w -> row3 - row2 >= 0)
        writeNormalizedPlane(out24, 16, m.m03() - m.m02(), m.m13() - m.m12(), m.m23() - m.m22(), m.m33() - m.m32());
        // Far (Reverse-Z: z >= 0 -> row2 >= 0)
        writeNormalizedPlane(out24, 20, m.m02(), m.m12(), m.m22(), m.m32());
    }

    private static void writeNormalizedPlane(float[] dst, int off, float a, float b, float c, float d) {
        float len = (float) Math.sqrt(a * a + b * b + c * c);
        if (len > 1e-6f) {
            float inv = 1.0f / len;
            dst[off] = a * inv;
            dst[off + 1] = b * inv;
            dst[off + 2] = c * inv;
            dst[off + 3] = d * inv;
        } else {
            dst[off] = 0f;
            dst[off + 1] = 0f;
            dst[off + 2] = 0f;
            dst[off + 3] = 1f;
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        VkDevice dev = context.device();
        VK10.vkDeviceWaitIdle(dev);

        if (translucentPipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, translucentPipeline, null);
        if (opaquePipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, opaquePipeline, null);
        if (translucentMeshPipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, translucentMeshPipeline, null);
        if (opaqueMeshPipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, opaqueMeshPipeline, null);
        if (graphicsPipelineLayout != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipelineLayout(dev, graphicsPipelineLayout, null);
        if (hizDownPipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, hizDownPipeline, null);
        if (hizDownPipelineLayout != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipelineLayout(dev, hizDownPipelineLayout, null);
        if (hizInitPipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, hizInitPipeline, null);
        if (hizInitPipelineLayout != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipelineLayout(dev, hizInitPipelineLayout, null);
        if (computePipeline != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipeline(dev, computePipeline, null);
        if (computePipelineLayout != VK10.VK_NULL_HANDLE) VK10.vkDestroyPipelineLayout(dev, computePipelineLayout, null);
        if (timestampQueryPool != VK10.VK_NULL_HANDLE) VK10.vkDestroyQueryPool(dev, timestampQueryPool, null);
        if (descriptorPool != VK10.VK_NULL_HANDLE) VK10.vkDestroyDescriptorPool(dev, descriptorPool, null);
        if (hizDownPushLayout != VK10.VK_NULL_HANDLE) VK10.vkDestroyDescriptorSetLayout(dev, hizDownPushLayout, null);
        if (hizInitPushLayout != VK10.VK_NULL_HANDLE) VK10.vkDestroyDescriptorSetLayout(dev, hizInitPushLayout, null);
        if (cullPushSet1Layout != VK10.VK_NULL_HANDLE) VK10.vkDestroyDescriptorSetLayout(dev, cullPushSet1Layout, null);
        if (pushSet1Layout != VK10.VK_NULL_HANDLE) VK10.vkDestroyDescriptorSetLayout(dev, pushSet1Layout, null);
        if (set0Layout != VK10.VK_NULL_HANDLE) VK10.vkDestroyDescriptorSetLayout(dev, set0Layout, null);
        if (hizSampler != VK10.VK_NULL_HANDLE) VK10.vkDestroySampler(dev, hizSampler, null);
        if (nearestSampler != VK10.VK_NULL_HANDLE) VK10.vkDestroySampler(dev, nearestSampler, null);

        for (long mv : hizMipViews) {
            if (mv != VK10.VK_NULL_HANDLE) VK10.vkDestroyImageView(dev, mv, null);
        }
        hizMipViews = new long[0];
        if (hizSampledView != VK10.VK_NULL_HANDLE) VK10.vkDestroyImageView(dev, hizSampledView, null);
        if (hizImage != VK10.VK_NULL_HANDLE && hizAllocation != MemoryUtil.NULL) {
            Vma.vmaDestroyImage(vmaAllocator, hizImage, hizAllocation);
        }
        if (lodDepthView != VK10.VK_NULL_HANDLE) VK10.vkDestroyImageView(dev, lodDepthView, null);
        if (lodDepthImage != VK10.VK_NULL_HANDLE && lodDepthAllocation != MemoryUtil.NULL) {
            Vma.vmaDestroyImage(vmaAllocator, lodDepthImage, lodDepthAllocation);
        }

        destroyBuffer(quadIndexBuffer);
        destroyBuffer(frameUboBuffer);
        destroyBuffer(drawCountReadbackBuffer);
        destroyBuffer(drawCountBuffer);
        destroyBuffer(translucentMetaBuffer);
        destroyBuffer(translucentIndirectBuffer);
        destroyBuffer(opaqueMetaBuffer);
        destroyBuffer(opaqueIndirectBuffer);
        destroyBuffer(materialPaletteBuffer);
        destroyBuffer(sectionTableBuffer);
        destroyBuffer(quadArenaBuffer);
        stagingRing.close();

        if (vmaAllocator != MemoryUtil.NULL) {
            Vma.vmaDestroyAllocator(vmaAllocator);
        }
        LOGGER.info("Cleanly destroyed SeeMoreVulkanRenderer after {} frames", frameIndex);
    }

    private void destroyBuffer(GpuBufferAlloc alloc) {
        if (alloc.buffer != VK10.VK_NULL_HANDLE && alloc.allocation != MemoryUtil.NULL) {
            Vma.vmaDestroyBuffer(vmaAllocator, alloc.buffer, alloc.allocation);
        }
    }

    private GpuBufferAlloc createDeviceBuffer(long size, int usage) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo info = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(size)
                    .usage(usage)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack)
                    .usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
            LongBuffer outBuf = stack.callocLong(1);
            PointerBuffer outAlloc = stack.callocPointer(1);
            checkVk(Vma.vmaCreateBuffer(vmaAllocator, info, allocInfo, outBuf, outAlloc, null), "vmaCreateBuffer(device)");
            return new GpuBufferAlloc(outBuf.get(0), outAlloc.get(0), size);
        }
    }

    private MappedBufferAlloc createHostMappedBuffer(long size, int usage, int hostFlag) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo info = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(size)
                    .usage(usage)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack)
                    .usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_HOST)
                    .flags(hostFlag | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT);
            LongBuffer outBuf = stack.callocLong(1);
            PointerBuffer outAlloc = stack.callocPointer(1);
            VmaAllocationInfo outInfo = VmaAllocationInfo.calloc(stack);
            checkVk(Vma.vmaCreateBuffer(vmaAllocator, info, allocInfo, outBuf, outAlloc, outInfo), "vmaCreateBuffer(host)");
            return new MappedBufferAlloc(new GpuBufferAlloc(outBuf.get(0), outAlloc.get(0), size), outInfo.pMappedData());
        }
    }

    private static long createDedicatedVma(VulkanContext context) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VmaVulkanFunctions functions = VmaVulkanFunctions.calloc(stack)
                    .set(context.instance(), context.device());
            VmaAllocatorCreateInfo createInfo = VmaAllocatorCreateInfo.calloc(stack)
                    .vulkanApiVersion(VK12.VK_API_VERSION_1_2)
                    .instance(context.instance())
                    .physicalDevice(context.physicalDevice())
                    .device(context.device())
                    .pVulkanFunctions(functions);
            PointerBuffer outAllocator = stack.callocPointer(1);
            checkVk(Vma.vmaCreateAllocator(createInfo, outAllocator), "vmaCreateAllocator");
            return outAllocator.get(0);
        }
    }

    private static long createNearestSampler(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSamplerCreateInfo info = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .magFilter(VK10.VK_FILTER_NEAREST)
                    .minFilter(VK10.VK_FILTER_NEAREST)
                    .mipmapMode(VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .addressModeV(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .addressModeW(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .maxLod(1.0f);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateSampler(dev, info, null, out), "vkCreateSampler");
            return out.get(0);
        }
    }

    private static long createHizSampler(VulkanContext ctx) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            boolean useMinReduction = false;
            if (ctx.capabilities().samplerFilterMinmax()) {
                VkFormatProperties props = VkFormatProperties.calloc(stack);
                VK10.vkGetPhysicalDeviceFormatProperties(ctx.physicalDevice(), VK10.VK_FORMAT_R32_SFLOAT, props);
                useMinReduction = (props.optimalTilingFeatures() & VK12.VK_FORMAT_FEATURE_SAMPLED_IMAGE_FILTER_MINMAX_BIT) != 0;
            }
            int filter = useMinReduction ? VK10.VK_FILTER_LINEAR : VK10.VK_FILTER_NEAREST;
            VkSamplerCreateInfo info = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .magFilter(filter)
                    .minFilter(filter)
                    .mipmapMode(VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .addressModeV(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .addressModeW(VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .minLod(0.0f)
                    .maxLod(16.0f);
            if (useMinReduction) {
                VkSamplerReductionModeCreateInfo reduction = VkSamplerReductionModeCreateInfo.calloc(stack)
                        .sType$Default()
                        .reductionMode(VK12.VK_SAMPLER_REDUCTION_MODE_MIN);
                info.pNext(reduction);
            }
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateSampler(ctx.device(), info, null, out), "vkCreateSampler(hiz)");
            return out.get(0);
        }
    }

    private static long createSet0Layout(VkDevice dev, boolean meshShaderSupported) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc(9, stack);
            int allStages = VK10.VK_SHADER_STAGE_COMPUTE_BIT
                    | VK10.VK_SHADER_STAGE_VERTEX_BIT
                    | VK10.VK_SHADER_STAGE_FRAGMENT_BIT
                    | (meshShaderSupported ? EXTMeshShader.VK_SHADER_STAGE_MESH_BIT_EXT : 0);
            for (int b = 0; b < 8; b++) {
                bindings.get(b)
                        .binding(b)
                        .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER)
                        .descriptorCount(1)
                        .stageFlags(allStages);
            }
            bindings.get(8)
                    .binding(8)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                    .descriptorCount(1)
                    .stageFlags(allStages);
            VkDescriptorSetLayoutCreateInfo info = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .pBindings(bindings);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateDescriptorSetLayout(dev, info, null, out), "vkCreateDescriptorSetLayout(set0)");
            return out.get(0);
        }
    }

    private static long createPushSet1Layout(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer binding = VkDescriptorSetLayoutBinding.calloc(1, stack)
                    .binding(0)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_FRAGMENT_BIT);
            VkDescriptorSetLayoutCreateInfo info = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR)
                    .pBindings(binding);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateDescriptorSetLayout(dev, info, null, out), "vkCreateDescriptorSetLayout(pushSet1)");
            return out.get(0);
        }
    }

    private static long createCullPushSet1Layout(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer binding = VkDescriptorSetLayoutBinding.calloc(1, stack)
                    .binding(0)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_COMPUTE_BIT);
            VkDescriptorSetLayoutCreateInfo info = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR)
                    .pBindings(binding);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateDescriptorSetLayout(dev, info, null, out), "vkCreateDescriptorSetLayout(cullPushSet1)");
            return out.get(0);
        }
    }

    private static long createHizInitPushLayout(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc(3, stack);
            bindings.get(0)
                    .binding(0)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_COMPUTE_BIT);
            bindings.get(1)
                    .binding(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_COMPUTE_BIT);
            bindings.get(2)
                    .binding(2)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_COMPUTE_BIT);
            VkDescriptorSetLayoutCreateInfo info = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR)
                    .pBindings(bindings);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateDescriptorSetLayout(dev, info, null, out), "vkCreateDescriptorSetLayout(hizInitPush)");
            return out.get(0);
        }
    }

    private static long createHizDownPushLayout(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc(2, stack);
            bindings.get(0)
                    .binding(0)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_COMPUTE_BIT);
            bindings.get(1)
                    .binding(1)
                    .descriptorType(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE)
                    .descriptorCount(1)
                    .stageFlags(VK10.VK_SHADER_STAGE_COMPUTE_BIT);
            VkDescriptorSetLayoutCreateInfo info = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR)
                    .pBindings(bindings);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateDescriptorSetLayout(dev, info, null, out), "vkCreateDescriptorSetLayout(hizDownPush)");
            return out.get(0);
        }
    }

    private static long createDescriptorPool(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc(2, stack);
            sizes.get(0).type(VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(8);
            sizes.get(1).type(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1);
            VkDescriptorPoolCreateInfo info = VkDescriptorPoolCreateInfo.calloc(stack)
                    .sType$Default()
                    .maxSets(1)
                    .pPoolSizes(sizes);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateDescriptorPool(dev, info, null, out), "vkCreateDescriptorPool");
            return out.get(0);
        }
    }

    private long allocateAndWriteSet0(VkDevice dev) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetAllocateInfo allocInfo = VkDescriptorSetAllocateInfo.calloc(stack)
                    .sType$Default()
                    .descriptorPool(descriptorPool)
                    .pSetLayouts(stack.longs(set0Layout));
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkAllocateDescriptorSets(dev, allocInfo, out), "vkAllocateDescriptorSets");
            long set = out.get(0);

            GpuBufferAlloc[] bufs = {
                quadArenaBuffer,
                sectionTableBuffer,
                materialPaletteBuffer,
                opaqueIndirectBuffer,
                opaqueMetaBuffer,
                translucentIndirectBuffer,
                translucentMetaBuffer,
                drawCountBuffer,
                frameUboBuffer
            };
            VkWriteDescriptorSet.Buffer writes = VkWriteDescriptorSet.calloc(bufs.length, stack);
            for (int i = 0; i < bufs.length; i++) {
                VkDescriptorBufferInfo.Buffer bi = VkDescriptorBufferInfo.calloc(1, stack)
                        .buffer(bufs[i].buffer)
                        .offset(0L)
                        .range(bufs[i].size);
                writes.get(i)
                        .sType$Default()
                        .dstSet(set)
                        .dstBinding(i)
                        .descriptorCount(1)
                        .descriptorType(i == 8 ? VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER : VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER)
                        .pBufferInfo(bi);
            }
            VK10.vkUpdateDescriptorSets(dev, writes, null);
            return set;
        }
    }

    private static long createPipelineLayout(VkDevice dev, long[] layouts, int pushStageFlags, int pushSizeBytes) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineLayoutCreateInfo info = VkPipelineLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .pSetLayouts(stack.longs(layouts));
            if (pushSizeBytes > 0) {
                VkPushConstantRange.Buffer range = VkPushConstantRange.calloc(1, stack)
                        .stageFlags(pushStageFlags)
                        .offset(0)
                        .size(pushSizeBytes);
                info.pPushConstantRanges(range);
            }
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreatePipelineLayout(dev, info, null, out), "vkCreatePipelineLayout");
            return out.get(0);
        }
    }

    private static long createShaderModule(VkDevice dev, byte[] spirv) {
        ByteBuffer direct = MemoryUtil.memAlloc(spirv.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            direct.put(spirv).flip();
            VkShaderModuleCreateInfo info = VkShaderModuleCreateInfo.calloc(stack)
                    .sType$Default()
                    .pCode(direct);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateShaderModule(dev, info, null, out), "vkCreateShaderModule");
            return out.get(0);
        } finally {
            MemoryUtil.memFree(direct);
        }
    }

    private static long createComputePipeline(VkDevice dev, long layout, byte[] spirv) {
        long module = createShaderModule(dev, spirv);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkComputePipelineCreateInfo.Buffer info = VkComputePipelineCreateInfo.calloc(1, stack)
                    .sType$Default()
                    .layout(layout);
            info.stage()
                    .sType$Default()
                    .stage(VK10.VK_SHADER_STAGE_COMPUTE_BIT)
                    .module(module)
                    .pName(stack.UTF8("main"));
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateComputePipelines(dev, VK10.VK_NULL_HANDLE, info, null, out), "vkCreateComputePipelines");
            return out.get(0);
        } finally {
            VK10.vkDestroyShaderModule(dev, module, null);
        }
    }

    private static long createGraphicsPipeline(VkDevice dev, long layout, byte[] vertSpv, byte[] fragSpv, boolean translucent) {
        long vertMod = createShaderModule(dev, vertSpv);
        long fragMod = createShaderModule(dev, fragSpv);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
            stages.get(0)
                    .sType$Default()
                    .stage(VK10.VK_SHADER_STAGE_VERTEX_BIT)
                    .module(vertMod)
                    .pName(stack.UTF8("main"));
            stages.get(1)
                    .sType$Default()
                    .stage(VK10.VK_SHADER_STAGE_FRAGMENT_BIT)
                    .module(fragMod)
                    .pName(stack.UTF8("main"));

            VkPipelineVertexInputStateCreateInfo vertexInput = VkPipelineVertexInputStateCreateInfo.calloc(stack)
                    .sType$Default();
            VkPipelineInputAssemblyStateCreateInfo inputAssembly = VkPipelineInputAssemblyStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .topology(VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST);
            VkPipelineViewportStateCreateInfo viewportState = VkPipelineViewportStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .viewportCount(1)
                    .scissorCount(1);
            VkPipelineRasterizationStateCreateInfo raster = VkPipelineRasterizationStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .polygonMode(VK10.VK_POLYGON_MODE_FILL)
                    .cullMode(VK10.VK_CULL_MODE_BACK_BIT)
                    .frontFace(VK10.VK_FRONT_FACE_CLOCKWISE)
                    .lineWidth(1.0f);
            VkPipelineMultisampleStateCreateInfo msaa = VkPipelineMultisampleStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT);
            VkPipelineDepthStencilStateCreateInfo depthStencil = VkPipelineDepthStencilStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .depthTestEnable(true)
                    .depthWriteEnable(!translucent)
                    .depthCompareOp(VK10.VK_COMPARE_OP_GREATER_OR_EQUAL);

            VkPipelineColorBlendAttachmentState.Buffer blendAttachment = VkPipelineColorBlendAttachmentState.calloc(1, stack)
                    .colorWriteMask(VK10.VK_COLOR_COMPONENT_R_BIT
                            | VK10.VK_COLOR_COMPONENT_G_BIT
                            | VK10.VK_COLOR_COMPONENT_B_BIT
                            | VK10.VK_COLOR_COMPONENT_A_BIT)
                    .blendEnable(true)
                    .srcColorBlendFactor(VK10.VK_BLEND_FACTOR_SRC_ALPHA)
                    .dstColorBlendFactor(VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                    .colorBlendOp(VK10.VK_BLEND_OP_ADD)
                    .srcAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE)
                    .dstAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                    .alphaBlendOp(VK10.VK_BLEND_OP_ADD);
            VkPipelineColorBlendStateCreateInfo colorBlend = VkPipelineColorBlendStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .pAttachments(blendAttachment);

            IntBuffer dynStates = stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR);
            VkPipelineDynamicStateCreateInfo dynamicState = VkPipelineDynamicStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .pDynamicStates(dynStates);

            VkPipelineRenderingCreateInfoKHR renderingInfo = VkPipelineRenderingCreateInfoKHR.calloc(stack)
                    .sType$Default()
                    .pColorAttachmentFormats(stack.ints(VK10.VK_FORMAT_R8G8B8A8_UNORM))
                    .depthAttachmentFormat(VK10.VK_FORMAT_D32_SFLOAT);

            VkGraphicsPipelineCreateInfo.Buffer gpInfo = VkGraphicsPipelineCreateInfo.calloc(1, stack)
                    .sType$Default()
                    .pNext(renderingInfo)
                    .pStages(stages)
                    .pVertexInputState(vertexInput)
                    .pInputAssemblyState(inputAssembly)
                    .pViewportState(viewportState)
                    .pRasterizationState(raster)
                    .pMultisampleState(msaa)
                    .pDepthStencilState(depthStencil)
                    .pColorBlendState(colorBlend)
                    .pDynamicState(dynamicState)
                    .layout(layout);

            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateGraphicsPipelines(dev, VK10.VK_NULL_HANDLE, gpInfo, null, out), "vkCreateGraphicsPipelines");
            return out.get(0);
        } finally {
            VK10.vkDestroyShaderModule(dev, vertMod, null);
            VK10.vkDestroyShaderModule(dev, fragMod, null);
        }
    }

    private static long createMeshGraphicsPipeline(
            VkDevice dev, long layout, byte[] meshSpv, byte[] fragSpv, boolean translucent) {
        long meshMod = createShaderModule(dev, meshSpv);
        long fragMod = createShaderModule(dev, fragSpv);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
            stages.get(0)
                    .sType$Default()
                    .stage(EXTMeshShader.VK_SHADER_STAGE_MESH_BIT_EXT)
                    .module(meshMod)
                    .pName(stack.UTF8("main"));
            stages.get(1)
                    .sType$Default()
                    .stage(VK10.VK_SHADER_STAGE_FRAGMENT_BIT)
                    .module(fragMod)
                    .pName(stack.UTF8("main"));

            VkPipelineViewportStateCreateInfo viewportState = VkPipelineViewportStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .viewportCount(1)
                    .scissorCount(1);
            VkPipelineRasterizationStateCreateInfo raster = VkPipelineRasterizationStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .polygonMode(VK10.VK_POLYGON_MODE_FILL)
                    .cullMode(VK10.VK_CULL_MODE_BACK_BIT)
                    .frontFace(VK10.VK_FRONT_FACE_CLOCKWISE)
                    .lineWidth(1.0f);
            VkPipelineMultisampleStateCreateInfo msaa = VkPipelineMultisampleStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT);
            VkPipelineDepthStencilStateCreateInfo depthStencil = VkPipelineDepthStencilStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .depthTestEnable(true)
                    .depthWriteEnable(!translucent)
                    .depthCompareOp(VK10.VK_COMPARE_OP_GREATER_OR_EQUAL);

            VkPipelineColorBlendAttachmentState.Buffer blendAttachment = VkPipelineColorBlendAttachmentState.calloc(1, stack)
                    .colorWriteMask(VK10.VK_COLOR_COMPONENT_R_BIT
                            | VK10.VK_COLOR_COMPONENT_G_BIT
                            | VK10.VK_COLOR_COMPONENT_B_BIT
                            | VK10.VK_COLOR_COMPONENT_A_BIT)
                    .blendEnable(true)
                    .srcColorBlendFactor(VK10.VK_BLEND_FACTOR_SRC_ALPHA)
                    .dstColorBlendFactor(VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                    .colorBlendOp(VK10.VK_BLEND_OP_ADD)
                    .srcAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE)
                    .dstAlphaBlendFactor(VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                    .alphaBlendOp(VK10.VK_BLEND_OP_ADD);
            VkPipelineColorBlendStateCreateInfo colorBlend = VkPipelineColorBlendStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .pAttachments(blendAttachment);

            IntBuffer dynStates = stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR);
            VkPipelineDynamicStateCreateInfo dynamicState = VkPipelineDynamicStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .pDynamicStates(dynStates);

            VkPipelineRenderingCreateInfoKHR renderingInfo = VkPipelineRenderingCreateInfoKHR.calloc(stack)
                    .sType$Default()
                    .pColorAttachmentFormats(stack.ints(VK10.VK_FORMAT_R8G8B8A8_UNORM))
                    .depthAttachmentFormat(VK10.VK_FORMAT_D32_SFLOAT);

            VkGraphicsPipelineCreateInfo.Buffer gpInfo = VkGraphicsPipelineCreateInfo.calloc(1, stack)
                    .sType$Default()
                    .pNext(renderingInfo)
                    .pStages(stages)
                    .pViewportState(viewportState)
                    .pRasterizationState(raster)
                    .pMultisampleState(msaa)
                    .pDepthStencilState(depthStencil)
                    .pColorBlendState(colorBlend)
                    .pDynamicState(dynamicState)
                    .layout(layout);

            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateGraphicsPipelines(dev, VK10.VK_NULL_HANDLE, gpInfo, null, out), "vkCreateGraphicsPipelines(mesh)");
            return out.get(0);
        } finally {
            VK10.vkDestroyShaderModule(dev, meshMod, null);
            VK10.vkDestroyShaderModule(dev, fragMod, null);
        }
    }
    private static long createTimestampQueryPool(VkDevice dev, int count) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkQueryPoolCreateInfo info = VkQueryPoolCreateInfo.calloc(stack)
                    .sType$Default()
                    .queryType(VK10.VK_QUERY_TYPE_TIMESTAMP)
                    .queryCount(count);
            LongBuffer out = stack.callocLong(1);
            checkVk(VK10.vkCreateQueryPool(dev, info, null, out), "vkCreateQueryPool");
            return out.get(0);
        }
    }

    private static void checkVk(int res, String op) {
        if (res != VK10.VK_SUCCESS) {
            throw new IllegalStateException("Vulkan error in " + op + ": VkResult=" + res);
        }
    }

    private record GpuBufferAlloc(long buffer, long allocation, long size) {
    }

    private record MappedBufferAlloc(GpuBufferAlloc alloc, long mappedAddr) {
    }

    private record PendingCopy(long srcBuffer, long srcOffset, long dstBuffer, long dstOffset, long size) {
    }

    private static final class SectionSlot {
        long key;
        boolean active;
        int quadOffset;
        int quadCount;
        int minX;
        int minY;
        int minZ;
        int maxX;
        int maxY;
        int maxZ;
        final int[] bucketCounts = new int[SectionMeshData.BUCKET_COUNT];

        SectionSlot(long key) {
            this.key = key;
        }
    }
}

package io.github.richasy.seemore.fabric.vulkan;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import io.github.richasy.seemore.core.mesh.SectionMeshData;
import io.github.richasy.seemore.core.metrics.EngineMetrics;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.fabric.mixin.FrontendGpuDeviceAccessor;
import io.github.richasy.seemore.fabric.mixin.VulkanDeviceAccessor;
import io.github.richasy.seemore.vulkan.VulkanCapabilities;
import io.github.richasy.seemore.vulkan.VulkanContext;
import io.github.richasy.seemore.vulkan.VulkanSmokeHarness;
import io.github.richasy.seemore.vulkan.render.FrameRenderParams;
import io.github.richasy.seemore.vulkan.render.SeeMoreVulkanRenderer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages attachment and deterministic teardown between Minecraft 26.3's RenderPearl Vulkan device
 * and SeeMore's pure-Vulkan rendering core.
 */
public final class SeeMoreVulkanBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore");

    private static boolean attemptedInit;
    private static boolean active;
    private static RenderPearlVulkanContext context;
    private static VulkanSmokeHarness smokeHarness;
    private static SeeMoreVulkanRenderer renderer;

    private SeeMoreVulkanBridge() {
    }

    /**
     * Ensures the Vulkan bridge is attached to Minecraft's active RenderPearl device.
     * Must be invoked on the render thread after {@link RenderSystem#getDevice()} is ready.
     */
    public static boolean ensureInitialized() {
        if (attemptedInit) {
            return active;
        }
        attemptedInit = true;

        GpuDevice device = RenderSystem.getDevice();
        if (!(device instanceof FrontendGpuDevice frontend)) {
            LOGGER.warn("SeeMore requires RenderPearl FrontendGpuDevice; found {}. Disabling SeeMore.", device.getClass().getName());
            return false;
        }
        GpuDeviceBackend backend = ((FrontendGpuDeviceAccessor) frontend).seemore$getBackend();
        if (!(backend instanceof VulkanDevice vulkanDevice)) {
            LOGGER.warn(
                    "SeeMore is 100% pure Vulkan and does not support the active {} backend. Launch Minecraft with --graphicsBackend vulkan to enable SeeMore.",
                    device.getDeviceInfo().backendName());
            return false;
        }

        VulkanCapabilities caps = probeCapabilities(vulkanDevice);
        context = new RenderPearlVulkanContext(vulkanDevice, caps);
        smokeHarness = new VulkanSmokeHarness(context);
        renderer = new SeeMoreVulkanRenderer(context);
        active = true;

        LOGGER.info(
                "SeeMore attached to RenderPearl Vulkan: gpu='{}', api={}, queues=[gfx={}, cmp={} (ded={}), xfer={} (ded={})], "
                        + "features=[mdi={}, drawIndirectCount={}, minmax={}, int64={}, meshShaderEXT={}, calibratedTs={}], "
                        + "maxDrawIndirectCount={}, tsPeriodNs={}",
                caps.deviceName(),
                caps.apiVersionString(),
                caps.graphicsQueueFamily(),
                caps.computeQueueFamily(),
                caps.hasDedicatedComputeQueue(),
                caps.transferQueueFamily(),
                caps.hasDedicatedTransferQueue(),
                caps.multiDrawIndirect(),
                caps.drawIndirectCount(),
                caps.samplerFilterMinmax(),
                caps.shaderInt64(),
                caps.meshShaderExt(),
                caps.calibratedTimestamps(),
                caps.maxDrawIndirectCount(),
                caps.timestampPeriodNs());
        return true;
    }

    public static boolean isActive() {
        return active;
    }

    public static VulkanContext context() {
        if (!active || context == null) {
            throw new IllegalStateException("SeeMore Vulkan bridge is not active");
        }
        return context;
    }

    public static VulkanCapabilities capabilities() {
        return context().capabilities();
    }

    /**
     * Executes one validation-clean raw Vulkan command buffer submission through RenderPearl's queue.
     */
    public static int runSmokeSubmission() {
        if (!ensureInitialized() || smokeHarness == null) {
            throw new IllegalStateException("Cannot run SeeMore Vulkan smoke submission: Vulkan bridge inactive");
        }
        smokeHarness.recordAndEnqueueSmokeCopy();
        return smokeHarness.executedSubmissions();
    }

    public static void enqueueSectionMesh(SectionMeshData mesh) {
        SeeMoreVulkanRenderer r = renderer;
        if (active && r != null) {
            r.enqueueSectionMesh(mesh);
        }
    }

    public static void clearRendererSections() {
        SeeMoreVulkanRenderer r = renderer;
        if (active && r != null) {
            r.clearAllSections();
        }
    }

    public static void renderLodPass(FrameRenderParams params, MaterialPalette palette) {
        SeeMoreVulkanRenderer r = renderer;
        if (active && r != null && palette != null) {
            r.renderFrame(params, palette);
        }
    }

    public static EngineMetrics latestMetrics() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null ? r.latestMetrics() : EngineMetrics.EMPTY;
    }

    public static int activeGpuSectionCount() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null ? r.activeSectionCount() : 0;
    }

    public static long evictedSectionCount() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null ? r.evictedSectionCount() : 0L;
    }

    public static int pendingGpuUploadCount() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null ? r.pendingUploadCount() : 0;
    }

    public static long estimatedVramBytes() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null ? r.estimatedVramBytes() : 0L;
    }

    public static boolean isMeshShaderActive() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null && r.lastFrameUsedMeshShader();
    }

    public static boolean isHizActive() {
        SeeMoreVulkanRenderer r = renderer;
        return r != null && r.lastFrameUsedHiz();
    }

    public static void shutdown() {
        if (renderer != null) {
            try {
                renderer.close();
            } finally {
                renderer = null;
            }
        }
        if (smokeHarness != null) {
            try {
                smokeHarness.close();
            } finally {
                smokeHarness = null;
            }
        }
        context = null;
        active = false;
        attemptedInit = false;
    }

    private static VulkanCapabilities probeCapabilities(VulkanDevice vulkanDevice) {
        VkPhysicalDevice phys = vulkanDevice.vkDevice().getPhysicalDevice();
        FeatureSet enabled = ((VulkanDeviceAccessor) vulkanDevice).seemore$getEnabledFeatures();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPhysicalDeviceProperties props = VkPhysicalDeviceProperties.calloc(stack);
            VK10.vkGetPhysicalDeviceProperties(phys, props);
            int apiVersion = props.apiVersion();
            return new VulkanCapabilities(
                    props.deviceNameString(),
                    props.vendorID(),
                    VK10.VK_API_VERSION_MAJOR(apiVersion),
                    VK10.VK_API_VERSION_MINOR(apiVersion),
                    VK10.VK_API_VERSION_PATCH(apiVersion),
                    vulkanDevice.graphicsQueue().queueFamilyIndex(),
                    vulkanDevice.computeQueue().queueFamilyIndex(),
                    vulkanDevice.transferQueue().queueFamilyIndex(),
                    props.limits().timestampPeriod(),
                    Integer.toUnsignedLong(props.limits().maxDrawIndirectCount()),
                    true,
                    enabled.contains(SeeMoreVulkanFeatureSets.DRAW_INDIRECT_COUNT),
                    enabled.contains(SeeMoreVulkanFeatureSets.SAMPLER_FILTER_MINMAX),
                    enabled.contains(SeeMoreVulkanFeatureSets.SHADER_INT64),
                    enabled.contains(SeeMoreVulkanFeatureSets.MESH_SHADER),
                    enabled.contains(VulkanFeatureSets.CALIBRATED_TIMESTAMP_FEATURESET));
        }
    }
}

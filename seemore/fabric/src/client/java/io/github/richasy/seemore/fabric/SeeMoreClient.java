package io.github.richasy.seemore.fabric;

import io.github.richasy.seemore.core.metrics.EngineMetrics;
import io.github.richasy.seemore.fabric.command.SeeMoreCommands;
import io.github.richasy.seemore.fabric.compat.IrisShaderCompat;
import io.github.richasy.seemore.fabric.config.SeeMoreConfig;
import io.github.richasy.seemore.fabric.ingest.ChunkIngestionService;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Fabric client entrypoint for SeeMore (Minecraft 26.3+ pure-Vulkan LOD engine).
 */
public final class SeeMoreClient implements ClientModInitializer {
    public static final String MOD_ID = "seemore";
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore");

    private static SeeMoreConfig config;
    private static ChunkIngestionService ingestionService;

    @Override
    public void onInitializeClient() {
        LOGGER.info("Registering SeeMore client lifecycle hooks (pure Vulkan target)");
        config = SeeMoreConfig.loadOrCreate(FabricLoader.getInstance().getConfigDir());
        ingestionService = new ChunkIngestionService(config);
        SeeMoreCommands.register();
        IrisShaderCompat.registerNativeLodBridge(
                () -> config != null && config.enabled(),
                () -> Math.round(config().lodRenderDistanceBlocks()),
                () -> {
                    Minecraft mc = Minecraft.getInstance();
                    int rd = mc != null && mc.options != null ? Math.max(2, mc.options.getEffectiveRenderDistance()) : 12;
                    return Math.max(1.0, Math.min(16.0, (rd * 16.0 - 40.0) * 0.25));
                },
                () -> (config().lodRenderDistanceBlocks() + 512.0) * Math.sqrt(2.0),
                SeeMoreVulkanBridge::set0DescriptorSetLayout,
                SeeMoreVulkanBridge::handleIrisExternalLodPass,
                SeeMoreVulkanBridge::handleIrisAfterOpaquePass);

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> SeeMoreVulkanBridge.ensureInitialized());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (ingestionService != null) {
                ingestionService.close();
            }
            SeeMoreVulkanBridge.shutdown();
        });
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            if (ingestionService != null) {
                ingestionService.onChunkLoaded(level, chunk);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (ingestionService != null) {
                ingestionService.onClientTick(client);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (ingestionService != null) {
                ingestionService.onDisconnect();
            }
        });
    }

    public static SeeMoreConfig config() {
        if (config == null) {
            config = new SeeMoreConfig();
        }
        return config;
    }

    public static ChunkIngestionService ingestion() {
        if (ingestionService == null) {
            ingestionService = new ChunkIngestionService(config());
        }
        return ingestionService;
    }

    public static boolean isRenderingActive() {
        return SeeMoreVulkanBridge.isActive() && config != null && config.enabled() && ingestionService != null;
    }

    public static void onBlockChanged(BlockPos pos) {
        if (ingestionService != null) {
            ingestionService.onBlockChanged(pos);
        }
    }

    public static String formatDebugSummary() {
        if (!SeeMoreVulkanBridge.isActive()) {
            return "SeeMore (Vulkan): inactive";
        }
        EngineMetrics m = SeeMoreVulkanBridge.latestMetrics();
        double vramMiB = SeeMoreVulkanBridge.estimatedVramBytes() / (1024.0 * 1024.0);
        double offHeapMiB = ingestion().offHeapAllocatedBytes() / (1024.0 * 1024.0);
        String path = IrisShaderCompat.isNativeGbufferLodActive()
                ? "IrisGBuf"
                : (SeeMoreVulkanBridge.isMeshShaderActive() ? "MeshEXT" : "MDI");
        return String.format(
                Locale.ROOT,
                "SeeMore (Vulkan/%s): %.2fms | sec=%d/%d (frust=%d hiz=%d) | quads=%d | VRAM=%.0fM RAM=%.0fM | Q=%d/%d",
                path,
                m.gpuPassMillis(),
                m.renderedSections(),
                SeeMoreVulkanBridge.activeGpuSectionCount(),
                m.frustumCulledSections(),
                m.hizCulledSections(),
                m.visibleQuads(),
                vramMiB,
                offHeapMiB,
                ingestion().pendingIngestJobs(),
                ingestion().pendingMeshJobs());
    }
}

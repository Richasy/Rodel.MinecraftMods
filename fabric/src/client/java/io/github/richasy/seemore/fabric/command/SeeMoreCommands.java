package io.github.richasy.seemore.fabric.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.richasy.seemore.core.metrics.EngineMetrics;
import io.github.richasy.seemore.fabric.SeeMoreClient;
import io.github.richasy.seemore.fabric.compat.IrisShaderCompat;
import io.github.richasy.seemore.fabric.config.SeeMoreConfig;
import io.github.richasy.seemore.fabric.ingest.AnvilWorldImporter;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Registers the {@code /seemore} client command suite for runtime control, diagnostics, and
 * read-only Anvil {@code .mca} region imports.
 */
public final class SeeMoreCommands {
    private SeeMoreCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess) -> registerCommands(dispatcher));
    }

    private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("seemore")
                .executes(ctx -> sendStats(ctx.getSource()))
                .then(ClientCommands.literal("stats").executes(ctx -> sendStats(ctx.getSource())))
                .then(ClientCommands.literal("toggle").executes(ctx -> {
                    SeeMoreConfig cfg = SeeMoreClient.config();
                    boolean next = !cfg.enabled();
                    cfg.setEnabled(next);
                    cfg.saveIfConfigured();
                    IrisShaderCompat.notifyExternalLodStateChanged();
                    ctx.getSource()
                            .sendFeedback(Component.literal("[SeeMore] LOD rendering " + (next ? "ENABLED" : "DISABLED")));
                    return 1;
                }))
                .then(ClientCommands.literal("distance")
                        .then(ClientCommands.argument("chunks", IntegerArgumentType.integer(16, 512))
                                .executes(ctx -> {
                                    int chunks = IntegerArgumentType.getInteger(ctx, "chunks");
                                    SeeMoreConfig cfg = SeeMoreClient.config();
                                    cfg.setLodRenderDistanceChunks(chunks);
                                    cfg.saveIfConfigured();
                                    ctx.getSource()
                                            .sendFeedback(Component.literal(
                                                    "[SeeMore] LOD render distance set to " + chunks + " chunks ("
                                                            + (chunks * 16) + " blocks)"));
                                    return 1;
                                })))
                .then(ClientCommands.literal("hiz")
                        .then(ClientCommands.literal("on").executes(ctx -> setHiz(ctx.getSource(), true)))
                        .then(ClientCommands.literal("off").executes(ctx -> setHiz(ctx.getSource(), false))))
                .then(ClientCommands.literal("meshshader")
                        .then(ClientCommands.literal("on").executes(ctx -> setMeshShader(ctx.getSource(), true)))
                        .then(ClientCommands.literal("off").executes(ctx -> setMeshShader(ctx.getSource(), false))))
                .then(ClientCommands.literal("flush").executes(ctx -> {
                    SeeMoreClient.ingestion().flushActiveSessionNow();
                    ctx.getSource().sendFeedback(Component.literal("[SeeMore] Flushed dirty L0..L5 .smr cache to disk."));
                    return 1;
                }))
                .then(ClientCommands.literal("import")
                        .executes(ctx -> runImport(ctx.getSource(), SeeMoreClient.config().lodRenderDistanceChunks()))
                        .then(ClientCommands.argument("radiusChunks", IntegerArgumentType.integer(4, 512))
                                .executes(ctx -> runImport(
                                        ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "radiusChunks"))))));
    }

    private static int sendStats(FabricClientCommandSource source) {
        if (!SeeMoreVulkanBridge.isActive()) {
            source.sendError(Component.literal(
                    "[SeeMore] Inactive (pure Vulkan backend required; launch with --graphicsBackend vulkan)."));
            return 0;
        }
        SeeMoreConfig cfg = SeeMoreClient.config();
        EngineMetrics m = SeeMoreVulkanBridge.latestMetrics();
        String path = IrisShaderCompat.isNativeGbufferLodActive()
                ? "Iris-Vulkan G-Buffer (dh_terrain/dh_water + Compute/MDI)"
                : (SeeMoreVulkanBridge.isMeshShaderActive() ? "VK_EXT_mesh_shader" : "Universal Compute+MDI");
        double vramMiB = SeeMoreVulkanBridge.estimatedVramBytes() / (1024.0 * 1024.0);
        double ramMiB = SeeMoreClient.ingestion().offHeapAllocatedBytes() / (1024.0 * 1024.0);
        String msg = String.format(
                Locale.ROOT,
                "[SeeMore] %s | path=%s | gpu=%.2fms | sec=%d/%d (frust=%d hiz=%d evict=%d) | quads=%d | "
                        + "dist=%dch (L0..L%d) | chunks=%d hydrated=%d | VRAM=%.0fMiB OffHeap=%.0fMiB",
                cfg.enabled() ? "ON" : "OFF",
                path,
                m.gpuPassMillis(),
                m.renderedSections(),
                SeeMoreVulkanBridge.activeGpuSectionCount(),
                m.frustumCulledSections(),
                m.hizCulledSections(),
                SeeMoreVulkanBridge.evictedSectionCount(),
                m.visibleQuads(),
                cfg.lodRenderDistanceChunks(),
                cfg.maxLodLevel(),
                SeeMoreClient.ingestion().ingestedChunkCount(),
                SeeMoreClient.ingestion().hydratedSectionCount(),
                vramMiB,
                ramMiB);
        source.sendFeedback(Component.literal(msg));
        return 1;
    }

    private static int setHiz(FabricClientCommandSource source, boolean enabled) {
        SeeMoreConfig cfg = SeeMoreClient.config();
        cfg.setHizOcclusionEnabled(enabled);
        cfg.saveIfConfigured();
        source.sendFeedback(Component.literal(
                "[SeeMore] Reverse-Z Hi-Z occlusion culling " + (enabled ? "ENABLED" : "DISABLED")));
        return 1;
    }

    private static int setMeshShader(FabricClientCommandSource source, boolean enabled) {
        SeeMoreConfig cfg = SeeMoreClient.config();
        cfg.setMeshShaderEnabled(enabled);
        cfg.saveIfConfigured();
        boolean supported = SeeMoreVulkanBridge.isActive() && SeeMoreVulkanBridge.capabilities().meshShaderExt();
        if (enabled && !supported) {
            source.sendFeedback(Component.literal(
                    "[SeeMore] Mesh shader preference ENABLED (GPU lacks VK_EXT_mesh_shader; using Universal MDI)."));
        } else {
            source.sendFeedback(Component.literal(
                    "[SeeMore] VK_EXT_mesh_shader path " + (enabled ? "ENABLED" : "DISABLED (Universal MDI)")));
        }
        return 1;
    }

    private static int runImport(FabricClientCommandSource source, int radiusChunks) {
        Minecraft mc = source.getClient();
        if (mc.getSingleplayerServer() == null || mc.level == null) {
            source.sendError(Component.literal("[SeeMore] Anvil .mca import is only available in singleplayer worlds."));
            return 0;
        }
        if (SeeMoreClient.ingestion().isImportingAnvil()) {
            source.sendError(Component.literal("[SeeMore] An Anvil .mca import is already running."));
            return 0;
        }
        source.sendFeedback(Component.literal(
                "[SeeMore] Starting read-only Anvil .mca import (radius=" + radiusChunks + " chunks around camera)..."));
        CompletableFuture<AnvilWorldImporter.ImportResult> future =
                SeeMoreClient.ingestion().importActiveWorldAnvilAsync(mc, mc.level, radiusChunks);
        future.whenComplete((res, err) -> mc.execute(() -> {
            if (err != null) {
                source.sendError(Component.literal("[SeeMore] Anvil import failed: " + err.getMessage()));
            } else if (res != null) {
                source.sendFeedback(Component.literal(String.format(
                        Locale.ROOT,
                        "[SeeMore] Anvil import complete: %d/%d regions, %d chunks, %d L0 sections in %dms.",
                        res.regionsScanned(),
                        res.totalRegions(),
                        res.chunksImported(),
                        res.sectionsModified(),
                        res.elapsedMillis())));
            }
        }));
        return 1;
    }
}

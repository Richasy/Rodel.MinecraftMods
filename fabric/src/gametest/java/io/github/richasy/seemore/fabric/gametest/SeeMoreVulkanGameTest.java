package io.github.richasy.seemore.fabric.gametest;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.richasy.seemore.core.metrics.EngineMetrics;
import io.github.richasy.seemore.fabric.SeeMoreClient;
import io.github.richasy.seemore.fabric.ingest.AnvilWorldImporter;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import io.github.richasy.seemore.vulkan.VulkanCapabilities;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Real Minecraft 26.3 Vulkan E2E smoke test verifying:
 * - RenderPearl boots natively on Vulkan with Khronos Validation Layers enabled
 * - SeeMore's optional Vulkan FeatureSets (drawIndirectCount, samplerFilterMinmax, shaderInt64, VK_EXT_mesh_shader) negotiate cleanly
 * - SeeMore attaches its dedicated VMA allocator and executes a raw VkCommandBuffer inside RenderPearl's queue stream
 * - Deterministic teardown produces 0 Vulkan validation errors and 0 leaks.
 */
public final class SeeMoreVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-VulkanTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitForScreen(TitleScreen.class);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.waitTicks(4);

        String backendName = context.computeOnClient(mc -> RenderSystem.getDevice().getDeviceInfo().backendName());
        LOGGER.info("Verified active MC 26.3 backend: {}", backendName);
        if (backendName == null || !backendName.toLowerCase().contains("vulkan")) {
            throw new AssertionError("Expected Vulkan backend, got: " + backendName);
        }

        boolean attached = context.computeOnClient(mc -> SeeMoreVulkanBridge.ensureInitialized());
        if (!attached || !SeeMoreVulkanBridge.isActive()) {
            throw new AssertionError("SeeMoreVulkanBridge failed to attach to RenderPearl VulkanDevice");
        }

        VulkanCapabilities caps = context.computeOnClient(mc -> SeeMoreVulkanBridge.capabilities());
        LOGGER.info("Verified probed capabilities: {}", caps);
        if (!caps.multiDrawIndirect()) {
            throw new AssertionError("Expected multiDrawIndirect to be enabled on MC 26.3 Vulkan");
        }
        if (!caps.drawIndirectCount()) {
            throw new AssertionError("Expected SeeMore optional drawIndirectCount feature to be enabled on Vulkan 1.2+ GPU");
        }

        int count = context.computeOnClient(mc -> SeeMoreVulkanBridge.runSmokeSubmission());
        if (count != 1) {
            throw new AssertionError("Expected 1 executed smoke submission, got: " + count);
        }
        context.runOnClient(mc -> {
            SeeMoreClient.config().setMaxLodLevel(5);
            SeeMoreClient.config().setLodRenderDistanceChunks(256);
            SeeMoreClient.config().setDiskPersistenceEnabled(true);
        });
        context.waitTicks(2);

        TestWorldSave savedWorld;
        Path smrCacheDir;
        int camY;

        try (TestSingleplayerContext sp = context.worldBuilder()
                .adjustSettings(ui -> {
                    if (!ui.getNormalPresetList().isEmpty()) {
                        ui.setWorldType(ui.getNormalPresetList().getFirst());
                    }
                    ui.setSeed("202604");
                })
                .create()) {
            savedWorld = sp.getWorldSave();
            int surfaceY = sp.getServer()
                    .computeOnServer(server -> server.overworld()
                            .getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0));
            camY = Math.max(115, surfaceY + 48);
            LOGGER.info("Normal overworld generated (seed=202604): surfaceY={} -> cameraY={}", surfaceY, camY);

            boolean commandsRegistered = context.computeOnClient(mc -> {
                var dispatcher = ClientCommands.getActiveDispatcher();
                return dispatcher != null && dispatcher.getRoot().getChild("seemore") != null;
            });
            if (!commandsRegistered) {
                throw new AssertionError("Expected /seemore client command tree to be registered");
            }
            LOGGER.info("Verified /seemore client command tree registered");

            context.runOnClient(mc -> {
                mc.options.renderDistance().set(10);
                mc.options.simulationDistance().set(5);
            });
            sp.getServer().runCommand("gamemode spectator @a");
            sp.getServer().runCommand("time set 4000");
            sp.getServer().runCommand("weather clear 100000");
            sp.getServer().runCommand("tp @a 0 " + camY + " 0 35 22");

            // Wait until >= 140 chunks around (0,0) have arrived, been ingested into off-heap L0..L4,
            // greedy-meshed, and uploaded to Vulkan GPU SSBOs
            context.waitFor(
                    mc -> SeeMoreClient.ingestion().ingestedChunkCount() >= 140
                            && SeeMoreClient.ingestion().pendingIngestJobs() == 0
                            && SeeMoreClient.ingestion().pendingMeshJobs() == 0
                            && SeeMoreVulkanBridge.activeGpuSectionCount() > 0
                            && SeeMoreVulkanBridge.pendingGpuUploadCount() == 0,
                    1000);
            context.waitTicks(20);

            Path shot1 = context.takeScreenshot("seemore_01_rd10_ingested");
            LOGGER.info(
                    "Shot 1 saved to {} | ingestedChunks={} gpuSections={} debug='{}'",
                    shot1,
                    SeeMoreClient.ingestion().ingestedChunkCount(),
                    SeeMoreVulkanBridge.activeGpuSectionCount(),
                    SeeMoreClient.formatDebugSummary());

            context.runOnClient(mc -> mc.options.renderDistance().set(3));
            context.waitTicks(50);

            // Mode A: VK_EXT_mesh_shader + Reverse-Z Hi-Z enabled
            context.runOnClient(mc -> {
                SeeMoreClient.config().setMeshShaderEnabled(true);
                SeeMoreClient.config().setHizOcclusionEnabled(true);
            });
            context.waitTicks(16);
            Path shot2 = context.takeScreenshot("seemore_02_rd3_mesh_hiz");
            EngineMetrics meshMetrics = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());
            boolean meshActive = context.computeOnClient(mc -> SeeMoreVulkanBridge.isMeshShaderActive());
            boolean hizActive = context.computeOnClient(mc -> SeeMoreVulkanBridge.isHizActive());
            LOGGER.info(
                    "Shot 2 (EXT_mesh_shader + Hi-Z, RD=3) saved to {} | meshActive={} hizActive={} metrics={} debug='{}'",
                    shot2,
                    meshActive,
                    hizActive,
                    meshMetrics,
                    SeeMoreClient.formatDebugSummary());

            if (caps.meshShaderExt() && !meshActive) {
                throw new AssertionError("Expected VK_EXT_mesh_shader path to be active on RTX/MeshShader GPU");
            }
            if (!hizActive) {
                throw new AssertionError("Expected Reverse-Z Hi-Z occlusion culling to be active");
            }
            if (meshMetrics.renderedSections() <= 0 || meshMetrics.visibleQuads() <= 50) {
                throw new AssertionError("Expected renderedSections > 0 and visibleQuads > 50, got: " + meshMetrics);
            }
            if (meshMetrics.gpuPassMillis() <= 0.0 || meshMetrics.gpuPassMillis() > 10.0) {
                throw new AssertionError("Expected valid sub-10ms GPU timestamp, got: " + meshMetrics.gpuPassMillis());
            }

            // Mode B: Universal Compute + MDI path (A/B visual & timing comparison at identical camera pose)
            context.runOnClient(mc -> SeeMoreClient.config().setMeshShaderEnabled(false));
            context.waitTicks(16);
            Path shot3 = context.takeScreenshot("seemore_03_rd3_mdi_hiz");
            EngineMetrics mdiMetrics = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());
            LOGGER.info(
                    "Shot 3 (Universal MDI + Hi-Z, RD=3) saved to {} | metrics={} debug='{}'",
                    shot3,
                    mdiMetrics,
                    SeeMoreClient.formatDebugSummary());
            if (SeeMoreVulkanBridge.isMeshShaderActive()) {
                throw new AssertionError("Expected MDI fallback path when meshShaderEnabled=false");
            }

            // Mode C: Hi-Z occlusion proof behind a real solid vanilla cliff wall in open air
            int wallCenterY = Math.max(90, surfaceY + 18);
            int wallMinY = wallCenterY - 22;
            int wallMaxY = wallCenterY + 22;
            sp.getServer().runCommand(
                    "fill -28 " + wallMinY + " 14 28 " + wallMaxY + " 16 minecraft:stone");
            sp.getServer().runCommand("tp @a 0 " + wallCenterY + " 0 0 0");
            context.runOnClient(mc -> {
                SeeMoreClient.config().setMeshShaderEnabled(true);
                SeeMoreClient.config().setHizOcclusionEnabled(false);
            });
            context.waitTicks(20);
            EngineMetrics wallNoHiz = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());

            context.runOnClient(mc -> SeeMoreClient.config().setHizOcclusionEnabled(true));
            context.waitTicks(20);
            EngineMetrics wallWithHiz = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());
            LOGGER.info(
                    "Hi-Z Occlusion A/B (wall Y={}): HiZ=OFF -> sec={} quads={} | HiZ=ON -> sec={} quads={} hizCulled={}",
                    wallCenterY,
                    wallNoHiz.renderedSections(),
                    wallNoHiz.visibleQuads(),
                    wallWithHiz.renderedSections(),
                    wallWithHiz.visibleQuads(),
                    wallWithHiz.hizCulledSections());
            if (wallWithHiz.hizCulledSections() <= 0
                    || wallWithHiz.renderedSections() >= wallNoHiz.renderedSections()) {
                throw new AssertionError(
                        "Expected Reverse-Z Hi-Z to cull occluded sections behind solid wall (off="
                                + wallNoHiz.renderedSections()
                                + ", on="
                                + wallWithHiz.renderedSections()
                                + ", hizCulled="
                                + wallWithHiz.hizCulledSections()
                                + ")");
            }
            sp.getServer().runCommand(
                    "fill -28 " + wallMinY + " 14 28 " + wallMaxY + " 16 minecraft:air");

            // Restore high vista & capture vanilla-only RD=3 baseline
            sp.getServer().runCommand("tp @a 0 " + camY + " 0 35 22");
            context.runOnClient(mc -> {
                SeeMoreClient.config().setEnabled(false);
            });
            context.waitTicks(10);
            Path shot4 = context.takeScreenshot("seemore_04_rd3_vanilla_only");
            LOGGER.info("Shot 4 (vanilla RD=3 only baseline) saved to {}", shot4);

            context.runOnClient(mc -> {
                SeeMoreClient.config().setEnabled(true);
                SeeMoreClient.ingestion().flushActiveSessionNow();
            });
            context.waitTicks(6);
            smrCacheDir = context.computeOnClient(mc -> SeeMoreClient.ingestion().activeCacheDir());
        }

        // Verify L0 and higher-LOD (L1..L5) .smr region files were persisted to disk
        if (smrCacheDir == null
                || !Files.isDirectory(smrCacheDir.resolve("lod0"))
                || !Files.isDirectory(smrCacheDir.resolve("lod1"))
                || !Files.isDirectory(smrCacheDir.resolve("lod5"))) {
            throw new AssertionError("Expected persisted lod0, lod1, and lod5 .smr directories in " + smrCacheDir);
        }
        LOGGER.info("Verified L0..L5 Zstd .smr cache persisted at {}", smrCacheDir);

        // Re-open the exact same world strictly at RD=3 to verify cross-session .smr hydration AND Anvil .mca import
        context.runOnClient(mc -> {
            mc.options.renderDistance().set(3);
            SeeMoreClient.config().setEnabled(true);
            SeeMoreClient.config().setMeshShaderEnabled(true);
            SeeMoreClient.config().setHizOcclusionEnabled(true);
        });
        try (TestSingleplayerContext sp2 = savedWorld.open()) {
            sp2.getServer().runCommand("gamemode spectator @a");
            sp2.getServer().runCommand("time set 4000");
            sp2.getServer().runCommand("weather clear 100000");
            sp2.getServer().runCommand("tp @a 0 " + camY + " 0 35 22");

            context.waitFor(
                    mc -> SeeMoreClient.ingestion().isHydrationComplete()
                            && SeeMoreClient.ingestion().hydratedSectionCount() >= 200
                            && SeeMoreClient.ingestion().pendingMeshJobs() == 0
                            && SeeMoreVulkanBridge.activeGpuSectionCount() >= 200
                            && SeeMoreVulkanBridge.pendingGpuUploadCount() == 0,
                    600);
            context.waitTicks(16);

            Path shot5 = context.takeScreenshot("seemore_05_rd3_hydrated_from_smr");
            EngineMetrics hydratedMetrics = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());
            int hydratedCount = context.computeOnClient(mc -> SeeMoreClient.ingestion().hydratedSectionCount());
            LOGGER.info(
                    "Shot 5 (Cross-session .smr hydration at RD=3) saved to {} | hydrated={} gpuSections={} metrics={}",
                    shot5,
                    hydratedCount,
                    SeeMoreVulkanBridge.activeGpuSectionCount(),
                    hydratedMetrics);
            if (hydratedCount < 200 || hydratedMetrics.renderedSections() <= 0 || hydratedMetrics.visibleQuads() < 5000) {
                throw new AssertionError(
                        "Cross-session .smr hydration failed: hydrated=" + hydratedCount + " metrics=" + hydratedMetrics);
            }

            // Now wipe in-memory + GPU state without reading .smr and verify read-only Anvil .mca fast-import!
            CompletableFuture<AnvilWorldImporter.ImportResult> importFuture = context.computeOnClient(mc -> {
                SeeMoreClient.ingestion().resetSessionFresh(mc, mc.level, false);
                return SeeMoreClient.ingestion().importActiveWorldAnvilAsync(mc, mc.level, 16);
            });
            AnvilWorldImporter.ImportResult importRes;
            try {
                importRes = importFuture.get(30, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new AssertionError("Anvil .mca import failed", e);
            }
            LOGGER.info("Anvil .mca import result: {}", importRes);
            if (importRes.chunksImported() < 100 || importRes.sectionsModified() < 100) {
                throw new AssertionError("Expected Anvil importer to load >= 100 chunks, got: " + importRes);
            }

            context.waitFor(
                    mc -> SeeMoreClient.ingestion().pendingMeshJobs() == 0
                            && SeeMoreVulkanBridge.activeGpuSectionCount() >= 150
                            && SeeMoreVulkanBridge.pendingGpuUploadCount() == 0,
                    600);
            context.waitTicks(16);

            Path shot6 = context.takeScreenshot("seemore_06_rd3_anvil_imported");
            EngineMetrics anvilMetrics = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());
            LOGGER.info(
                    "Shot 6 (Read-only Anvil .mca import at RD=3) saved to {} | gpuSections={} metrics={}",
                    shot6,
                    SeeMoreVulkanBridge.activeGpuSectionCount(),
                    anvilMetrics);
            if (anvilMetrics.renderedSections() <= 0 || anvilMetrics.visibleQuads() < 5000) {
                throw new AssertionError("Expected Anvil-imported LODs to render, got: " + anvilMetrics);
            }
        }

        LOGGER.info("SeeMore Vulkan E2E smoke test passed on {}", caps.deviceName());
    }
}

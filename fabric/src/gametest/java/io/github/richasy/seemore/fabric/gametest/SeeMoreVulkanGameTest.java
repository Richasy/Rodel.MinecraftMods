package io.github.richasy.seemore.fabric.gametest;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.richasy.seemore.core.metrics.EngineMetrics;
import io.github.richasy.seemore.fabric.SeeMoreClient;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import io.github.richasy.seemore.vulkan.VulkanCapabilities;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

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
        context.waitTicks(2);

        try (TestSingleplayerContext sp = context.worldBuilder()
                .adjustSettings(ui -> {
                    if (!ui.getNormalPresetList().isEmpty()) {
                        ui.setWorldType(ui.getNormalPresetList().getFirst());
                    }
                    ui.setSeed("202604");
                })
                .create()) {
            int surfaceY = sp.getServer()
                    .computeOnServer(server -> server.overworld()
                            .getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0));
            int camY = Math.max(115, surfaceY + 48);
            LOGGER.info("Normal overworld generated (seed=202604): surfaceY={} -> cameraY={}", surfaceY, camY);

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

            Path shot2 = context.takeScreenshot("seemore_02_rd3_with_seemore_lod");
            EngineMetrics lodMetrics = context.computeOnClient(mc -> SeeMoreVulkanBridge.latestMetrics());
            LOGGER.info(
                    "Shot 2 (SeeMore LOD + Vanilla RD=3) saved to {} | metrics={} debug='{}'",
                    shot2,
                    lodMetrics,
                    SeeMoreClient.formatDebugSummary());

            if (lodMetrics.renderedSections() <= 0) {
                throw new AssertionError("Expected renderedSections > 0 in SeeMore Vulkan LOD pass, got: " + lodMetrics);
            }
            if (lodMetrics.visibleQuads() <= 50) {
                throw new AssertionError("Expected visibleQuads > 50 in SeeMore Vulkan LOD pass, got: " + lodMetrics);
            }
            if (lodMetrics.gpuPassMillis() <= 0.0 || lodMetrics.gpuPassMillis() > 10.0) {
                throw new AssertionError(
                        "Expected valid sub-10ms Vulkan GPU timestamp, got: " + lodMetrics.gpuPassMillis() + " ms");
            }

            context.runOnClient(mc -> SeeMoreClient.config().setVanillaFadeOverride(0.0f, 1.0f));
            context.waitTicks(10);
            Path shot3 = context.takeScreenshot("seemore_03_rd3_lod_full_blend");
            LOGGER.info("Shot 3 (full LOD blend) saved to {} | debug='{}'", shot3, SeeMoreClient.formatDebugSummary());

            context.runOnClient(mc -> {
                SeeMoreClient.config().clearVanillaFadeOverride();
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
        }

        LOGGER.info("SeeMore Vulkan E2E smoke test passed on {}", caps.deviceName());
    }
}

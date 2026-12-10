package io.github.richasy.rodel.buildsim.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.buildsim.client.BuildSimWorldRenderer;
import io.github.richasy.rodel.buildsim.client.ModelingCameraController;
import io.github.richasy.rodel.buildsim.client.RodelBuildSimScreen;
import io.github.richasy.rodel.buildsim.core.format.AbpProjectCodec;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.RoofParams;
import io.github.richasy.rodel.buildsim.core.model.BlockCategory;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.SymmetryMode;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import io.github.richasy.rodel.buildsim.core.ui.BuildSimState;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.camera.ViewportCameraRegistry;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Real Minecraft 26.3 Vulkan 1.4 &amp; OpenGL 3.3 E2E verification for the complete Rodel BuildSim
 * architectural building mod: 9-tool studio rail, searchable live registry Block Picker, Column Grid
 * + Parametric Roof Builder, WorldEdit Selection Fill / Smart Property-Preserving Replace / Stack /
 * Server Snapshot Copy / 90-degree Rotated Paste, Symmetry Mirroring + Sphere Brush, Undo/Redo,
 * 7-Domain Scene Layers, ABP v3-over-/2 JCS export, Dark/Light/High-Contrast themes, and seamless
 * First-Person Walk walkthrough.
 */
public final class RodelBuildSimVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelBuildSim-VulkanTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(2);
            mc.options.highContrast().set(false);
            mc.getLanguageManager().setSelected("zh_cn");
            mc.options.languageCode = "zh_cn";
            mc.reloadResourcePacks();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(10);

        String backend = context.computeOnClient(mc -> RodelPipelines.backendName());
        LOGGER.info("Standalone Rodel BuildSim active RenderPearl backend: {}", backend);
        String expectedBackend = System.getProperty("rodel.gametest.backend", "vulkan").toLowerCase();
        if (backend == null || !backend.toLowerCase().contains(expectedBackend)) {
            throw new AssertionError("Expected " + expectedBackend + " backend, got: " + backend);
        }

        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            Objects.requireNonNull(sp, "singleplayer context");
            context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);

            // Prepare a flat cleared 36x36 terrace + one conflict obstacle block for Phase 1 regression check.
            int[] anchor = context.computeOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null) {
                    return new int[]{0, 64, 0};
                }
                int px = mc.player.getBlockX();
                int py = Math.max(64, mc.player.getBlockY());
                int pz = mc.player.getBlockZ();
                server.execute(() -> {
                    var lvl = server.overworld();
                    var spPlayer = server.getPlayerList().getPlayers().getFirst();
                    spPlayer.setGameMode(GameType.CREATIVE);
                    var pos = new BlockPos.MutableBlockPos();
                    for (int dx = -18; dx <= 18; dx++) {
                        for (int dz = -18; dz <= 18; dz++) {
                            lvl.setBlock(pos.set(px + dx, py - 2, pz + dz), Blocks.STONE.defaultBlockState(), 2);
                            lvl.setBlock(pos.set(px + dx, py - 1, pz + dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                            for (int dy = 0; dy <= 18; dy++) {
                                lvl.setBlock(pos.set(px + dx, py + dy, pz + dz), Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                    }
                    lvl.setBlock(new BlockPos(px - 4, py + 1, pz - 4), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
                    spPlayer.teleportTo(px + 0.5, py, pz + 11.5);
                });
                return new int[]{px, py, pz};
            });
            context.waitTicks(20);

            // 1. Enter Modeling Viewport via real F7 key in Dark theme.
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitForScreen(RodelBuildSimScreen.class);
            context.waitTicks(18);

            // Verify clean preset-free initial open: PLACE tool, FREE camera, zero unsolicited ghosts.
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen == null || screen.state() == null) {
                    throw new AssertionError("Expected active RodelBuildSimScreen");
                }
                if (screen.state().activeTool().get() != BuildTool.PLACE) {
                    throw new AssertionError("BuildSim must open on PLACE tool, got " + screen.state().activeTool().get());
                }
                if (screen.state().cameraMode().get() != BuildSimState.CameraMode.FREE) {
                    throw new AssertionError("BuildSim must default to FREE camera mode");
                }
                if (screen.state().placeMode().get() != BuildTool.PlaceMode.MC_STANDARD) {
                    throw new AssertionError("BuildSim must default to MC_STANDARD (LMB break / RMB place), got " + screen.state().placeMode().get());
                }
                if (BuildSimWorldRenderer.lastRenderedGhostCells() != 0) {
                    throw new AssertionError("Initial PLACE entry must not spawn unsolicited ghosts, got " + BuildSimWorldRenderer.lastRenderedGhostCells());
                }
                ColumnGridParams initGrid = screen.state().columnGridParams().get();
                if (initGrid.includePlinth() || initGrid.includePerimeterBeams() || initGrid.includeCrossBeams() || initGrid.foundationDepth() != 0) {
                    throw new AssertionError("ColumnGrid must not pre-enable plinth/beams/foundation presets");
                }
            });

            // 1a. Verify standard Minecraft Creative flight controls:
            // freeLook rotates around eye; W translates strictly horizontally (no pitch dive!),
            // Space ascends (+Y), and Shift descends (-Y)!
            double[] eyeBeforeLook = context.computeOnClient(mc -> {
                var e = ModelingCameraController.get().currentEye();
                return new double[]{e.x(), e.y(), e.z()};
            });
            context.runOnClient(mc -> ModelingCameraController.get().freeLook(60.0, -15.0));
            context.waitTicks(10);
            double[] eyeAfterLook = context.computeOnClient(mc -> {
                var e = ModelingCameraController.get().currentEye();
                return new double[]{e.x(), e.y(), e.z()};
            });
            double lookDrift = Math.hypot(
                Math.hypot(eyeAfterLook[0] - eyeBeforeLook[0], eyeAfterLook[1] - eyeBeforeLook[1]),
                eyeAfterLook[2] - eyeBeforeLook[2]
            );
            if (lookDrift > 0.15) {
                throw new AssertionError("Free-Look must rotate around camera eye without fixed-axis orbit translation, drift=" + lookDrift);
            }
            context.getInput().holdKey(InputConstants.KEY_W);
            context.waitTicks(8);
            context.getInput().releaseKey(InputConstants.KEY_W);
            context.waitTicks(5);
            double[] eyeAfterW = context.computeOnClient(mc -> {
                var e = ModelingCameraController.get().currentEye();
                return new double[]{e.x(), e.y(), e.z()};
            });
            double wHoriz = Math.hypot(eyeAfterW[0] - eyeAfterLook[0], eyeAfterW[2] - eyeAfterLook[2]);
            double wVert = Math.abs(eyeAfterW[1] - eyeAfterLook[1]);
            if (wHoriz < 1.0 || wVert > 0.05) {
                throw new AssertionError("Holding W must fly strictly horizontally without changing Y, horiz=" + wHoriz + ", vertDrift=" + wVert);
            }
            context.getInput().holdKey(InputConstants.KEY_SPACE);
            context.waitTicks(8);
            context.getInput().releaseKey(InputConstants.KEY_SPACE);
            context.waitTicks(5);
            double[] eyeAfterSpace = context.computeOnClient(mc -> {
                var e = ModelingCameraController.get().currentEye();
                return new double[]{e.x(), e.y(), e.z()};
            });
            if (eyeAfterSpace[1] <= eyeAfterW[1] + 0.5) {
                throw new AssertionError("Holding Space must ascend camera (+Y), beforeY=" + eyeAfterW[1] + ", afterY=" + eyeAfterSpace[1]);
            }
            context.getInput().holdKey(InputConstants.KEY_LSHIFT);
            context.waitTicks(8);
            context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
            context.waitTicks(5);
            double[] eyeAfterShift = context.computeOnClient(mc -> {
                var e = ModelingCameraController.get().currentEye();
                return new double[]{e.x(), e.y(), e.z()};
            });
            if (eyeAfterShift[1] >= eyeAfterSpace[1] - 0.5) {
                throw new AssertionError("Holding Shift must descend camera (-Y), beforeY=" + eyeAfterSpace[1] + ", afterY=" + eyeAfterShift[1]);
            }
            LOGGER.info("Verified Minecraft-standard flight (freeLook drift={}, W horiz={} vert={}, Space +Y={}, Shift -Y={})",
                lookDrift, wHoriz, wVert, eyeAfterSpace[1] - eyeAfterW[1], eyeAfterShift[1] - eyeAfterSpace[1]);

            // 1a-2. Verify placing solid blocks over the player's body automatically lifts them (never buries player!).
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().setBoxFillStyle(BuildTool.FillStyle.SOLID);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:cobbled_deepslate"));
                screen.state().selectHotbarSlot(0);
                screen.executeBoxBetween(
                    new BlockPos3i(anchor[0] - 1, anchor[1], anchor[2] + 10),
                    new BlockPos3i(anchor[0] + 1, anchor[1] + 2, anchor[2] + 12)
                );
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(new BlockPos(anchor[0], anchor[1] + 2, anchor[2] + 11)).is(Blocks.COBBLED_DEEPSLATE)
                && mc.player != null
                && mc.player.getY() >= anchor[1] + 2.9, 100);
            context.runOnClient(mc -> ((RodelBuildSimScreen) mc.gui.screen()).state().invokeUndo());
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(new BlockPos(anchor[0], anchor[1] + 2, anchor[2] + 11)).isAir(), 100);
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> server.getPlayerList().getPlayers().getFirst().teleportTo(anchor[0] + 0.5, anchor[1], anchor[2] + 11.5));
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:stone_bricks"));
                screen.state().setBoxFillStyle(BuildTool.FillStyle.HOLLOW);
            });
            context.waitTicks(6);
            LOGGER.info("Verified server anti-burying protection lifted player safely above newly placed solid blocks");

            // 1a-3. Verify Issue #1 (MC-standard default: RMB places, LMB breaks, RMB drag rotates camera
            // without placing stray blocks) AND CAD_SWAP guarded flat drag (strictly locked Y, 0 Y-stacking,
            // single merged Undo)!
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().selectTool(BuildTool.PLACE);
                screen.state().setPlaceMode(BuildTool.PlaceMode.MC_STANDARD);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:bricks"));
                screen.state().selectHotbarSlot(0);
                ModelingCameraController.get().setPose(
                    anchor[0] + 0.5, anchor[1] + 0.5, anchor[2] + 0.5,
                    180f, 72f, 16.0, 10.5f, true
                );
            });
            context.waitTicks(8);
            double[] dragPts = context.computeOnClient(mc -> {
                double w = mc.getWindow().getScreenWidth();
                double h = mc.getWindow().getScreenHeight();
                return new double[]{w * 0.40, h * 0.50, w * 0.60, h * 0.50};
            });
            // Short RMB click in default MC_STANDARD must place exactly 1 brick block!
            context.getInput().setCursorPos((dragPts[0] + dragPts[2]) * 0.5, dragPts[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            int placedByRmb = context.computeOnClient(mc -> {
                int count = 0;
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        if (mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz)).is(Blocks.BRICKS)) {
                            count++;
                        }
                    }
                }
                return count;
            });
            if (placedByRmb != 1) {
                throw new AssertionError("Default MC_STANDARD short RMB click must place 1 brick block, got " + placedByRmb);
            }

            // RMB drag (>6px) must rotate Free-Look camera WITHOUT placing any stray block!
            float yawBeforeRmbDrag = context.computeOnClient(mc -> ModelingCameraController.get().yawDeg());
            context.getInput().setCursorPos(dragPts[0], dragPts[1]);
            context.waitTicks(2);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(2);
            context.getInput().setCursorPos(dragPts[0] + 64.0, dragPts[1] - 12.0);
            context.waitTicks(3);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(6);
            float yawAfterRmbDrag = context.computeOnClient(mc -> ModelingCameraController.get().yawDeg());
            int countAfterRmbDrag = context.computeOnClient(mc -> {
                int count = 0;
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        if (mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz)).is(Blocks.BRICKS)) {
                            count++;
                        }
                    }
                }
                return count;
            });
            if (Math.abs(yawAfterRmbDrag - yawBeforeRmbDrag) < 2.0f || countAfterRmbDrag != 1) {
                throw new AssertionError("RMB drag must rotate camera without placing blocks: yawDelta="
                    + (yawAfterRmbDrag - yawBeforeRmbDrag) + ", bricks=" + countAfterRmbDrag);
            }

            // Short LMB click in default MC_STANDARD must break that placed brick block immediately!
            context.runOnClient(mc -> ModelingCameraController.get().setPose(
                anchor[0] + 0.5, anchor[1] + 0.5, anchor[2] + 0.5,
                180f, 72f, 16.0, 10.5f, true
            ));
            context.waitTicks(4);
            context.getInput().setCursorPos((dragPts[0] + dragPts[2]) * 0.5, dragPts[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(8);
            int afterLmbBreak = context.computeOnClient(mc -> {
                int count = 0;
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        if (mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz)).is(Blocks.BRICKS)) {
                            count++;
                        }
                    }
                }
                return count;
            });
            if (afterLmbBreak != 0) {
                throw new AssertionError("Default MC_STANDARD LMB click must break the placed brick block, remaining=" + afterLmbBreak);
            }
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().invokeUndo();
                // Switch to CAD_SWAP to verify deliberate steep LMB drag flat-painting + single merged Undo!
                screen.state().setPlaceMode(BuildTool.PlaceMode.CAD_SWAP);
            });
            context.waitTicks(6);
            context.getInput().setCursorPos(dragPts[0], dragPts[1]);
            context.waitTicks(3);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
            for (int step = 1; step <= 8; step++) {
                double t = step / 8.0;
                context.getInput().setCursorPos(dragPts[0] + (dragPts[2] - dragPts[0]) * t, dragPts[1]);
                context.waitTicks(2);
            }
            // Sweep back over newly placed blocks while still holding LMB — must NEVER stack on Y+1!
            for (int step = 7; step >= 1; step--) {
                double t = step / 8.0;
                context.getInput().setCursorPos(dragPts[0] + (dragPts[2] - dragPts[0]) * t, dragPts[1]);
                context.waitTicks(2);
            }
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(8);

            int[] flatCounts = context.computeOnClient(mc -> {
                int onLayer = 0;
                int stackedAbove = 0;
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        if (mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz)).is(Blocks.BRICKS)) {
                            onLayer++;
                        }
                        if (mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1] + 1, anchor[2] + dz)).is(Blocks.BRICKS)) {
                            stackedAbove++;
                        }
                    }
                }
                return new int[]{onLayer, stackedAbove};
            });
            if (flatCounts[0] < 3 || flatCounts[1] != 0) {
                throw new AssertionError("CAD_SWAP deliberate LMB drag must place >=3 blocks on Y=" + anchor[1]
                    + " with ZERO stacked on Y+1, got onLayer=" + flatCounts[0] + ", stackedAbove=" + flatCounts[1]);
            }

            // Verify ONE single Undo removes the ENTIRE continuous drag stroke, then restore MC_STANDARD!
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().setPlaceMode(BuildTool.PlaceMode.MC_STANDARD);
            });
            context.waitFor(mc -> {
                if (mc.level == null) return false;
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        if (mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz)).is(Blocks.BRICKS)) {
                            return false;
                        }
                    }
                }
                return true;
            }, 100);
            context.runOnClient(mc -> ((RodelBuildSimScreen) mc.gui.screen()).state().setHotbarSlot(0, BlockStateSpec.of("minecraft:stone_bricks")));
            LOGGER.info("Verified MC_STANDARD (RMB place, LMB break, RMB drag Free-Look) and CAD_SWAP guarded flat drag ({} blocks, 0 stacked, 1-step Undo)", flatCounts[0]);

            // 1a-3b. Verify Issue #4: Level-with-roof eave view (pitch=4 deg) light click (even in CAD_SWAP
            // with slight hand jitter!) places STRICTLY 1 block—never spraying multiple blocks along the eave!
            BlockPos eaveAnchor = new BlockPos(anchor[0] + 4, anchor[1] + 2, anchor[2]);
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> server.overworld().setBlock(eaveAnchor, Blocks.SPRUCE_PLANKS.defaultBlockState(), 3));
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().selectTool(BuildTool.PLACE);
                screen.state().setPlaceMode(BuildTool.PlaceMode.CAD_SWAP);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:oak_planks"));
                screen.state().selectHotbarSlot(0);
                ModelingCameraController.get().setPose(
                    eaveAnchor.getX() + 0.5, eaveAnchor.getY() + 0.25, eaveAnchor.getZ() + 1.0,
                    180f, 4.0f, 6.0, 6.0f, true
                );
            });
            context.waitTicks(8);
            double[] eaveCenter = context.computeOnClient(mc -> new double[]{
                mc.getWindow().getScreenWidth() * 0.50,
                mc.getWindow().getScreenHeight() * 0.50
            });
            context.getInput().setCursorPos(eaveCenter[0], eaveCenter[1]);
            context.waitTicks(3);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            context.getInput().setCursorPos(eaveCenter[0] + 5.0, eaveCenter[1] - 3.0);
            context.waitTicks(2);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(8);
            int eavePlanksPlaced = context.computeOnClient(mc -> {
                int count = 0;
                for (int dx = -8; dx <= 8; dx++) {
                    for (int dz = -8; dz <= 8; dz++) {
                        if (mc.level.getBlockState(new BlockPos(eaveAnchor.getX() + dx, eaveAnchor.getY(), eaveAnchor.getZ() + dz)).is(Blocks.OAK_PLANKS)) {
                            count++;
                        }
                    }
                }
                return count;
            });
            if (eavePlanksPlaced != 1) {
                throw new AssertionError("Level-view roof eave light click must place strictly 1 block, got " + eavePlanksPlaced);
            }
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().setPlaceMode(BuildTool.PlaceMode.MC_STANDARD);
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> server.overworld().setBlock(eaveAnchor, Blocks.AIR.defaultBlockState(), 3));
                }
            });
            context.waitTicks(6);
            LOGGER.info("Verified roof-eave level-view anti-oversensitivity guard placed strictly 1 block");

            // 1a-3c. Verify Issue #2 (Trapdoor open/closed via [X] + Shift+RMB in-place toggle) AND
            // Issue #3 (Vanilla view-based AUTO placement: Chest faces viewer, Piston faces viewer 3D,
            // Observer looks with viewer 3D)!
            BlockPos wallBlock = new BlockPos(anchor[0] + 6, anchor[1], anchor[2] - 1);
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> server.overworld().setBlock(wallBlock, Blocks.STONE_BRICKS.defaultBlockState(), 3));
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().selectTool(BuildTool.PLACE);
                screen.state().setPlaceMode(BuildTool.PlaceMode.MC_STANDARD);
                screen.state().setPlaceFacing(BuildTool.PlaceFacing.AUTO);
                screen.state().setPlaceHalf(BuildTool.PlaceHalf.AUTO);
                screen.state().setPlaceOpen(BuildTool.PlaceOpen.CLOSED);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:spruce_trapdoor"));
                screen.state().selectHotbarSlot(0);
                ModelingCameraController.get().setPose(
                    wallBlock.getX() + 0.5, wallBlock.getY() + 0.72, wallBlock.getZ() + 1.0,
                    180f, 10f, 4.5, 6.0f, true
                );
            });
            context.waitTicks(6);
            context.getInput().pressKey(InputConstants.KEY_X);
            context.waitTicks(3);
            context.getInput().setCursorPos(eaveCenter[0], eaveCenter[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            BlockPos trapdoorPos = wallBlock.south();
            context.runOnClient(mc -> {
                BlockState td = mc.level.getBlockState(trapdoorPos);
                if (!td.is(Blocks.SPRUCE_TRAPDOOR)
                    || !td.getValue(TrapDoorBlock.OPEN)
                    || td.getValue(TrapDoorBlock.FACING) != Direction.SOUTH
                    || td.getValue(TrapDoorBlock.HALF) != Half.TOP) {
                    throw new AssertionError("Expected open spruce_trapdoor[facing=south,half=top,open=true], got " + td);
                }
            });
            // Short Alt+RMB (zero camera drift) toggles the placed trapdoor closed in place!
            context.getInput().holdKey(InputConstants.KEY_LALT);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(2);
            context.getInput().releaseKey(InputConstants.KEY_LALT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                BlockState td = mc.level.getBlockState(trapdoorPos);
                if (!td.is(Blocks.SPRUCE_TRAPDOOR) || td.getValue(TrapDoorBlock.OPEN)) {
                    throw new AssertionError("Short Alt+RMB must toggle placed trapdoor closed in place, got " + td);
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().invokeUndo();
                screen.state().setPlaceOpen(BuildTool.PlaceOpen.CLOSED);
            });
            context.waitTicks(6);

            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().setPlaceFacing(BuildTool.PlaceFacing.AUTO);
                screen.state().setPlaceHalf(BuildTool.PlaceHalf.AUTO);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:chest"));
                ModelingCameraController.get().setPose(
                    anchor[0] + 0.5, anchor[1] + 0.0, anchor[2] + 0.5,
                    180f, 30f, 8.0, 6.0f, true
                );
            });
            context.waitTicks(6);
            context.getInput().setCursorPos(eaveCenter[0], eaveCenter[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                BlockState st = mc.level.getBlockState(new BlockPos(anchor[0], anchor[1], anchor[2]));
                if (!st.is(Blocks.CHEST) || st.getValue(ChestBlock.FACING) != Direction.SOUTH) {
                    throw new AssertionError("AUTO chest when camera looks NORTH must face SOUTH (toward viewer), got " + st);
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:piston"));
                ModelingCameraController.get().setPose(
                    anchor[0] + 0.5, anchor[1] + 0.0, anchor[2] + 0.5,
                    180f, 70f, 8.0, 6.0f, true
                );
            });
            context.waitTicks(6);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                BlockState st = mc.level.getBlockState(new BlockPos(anchor[0], anchor[1], anchor[2]));
                if (!st.is(Blocks.PISTON) || st.getValue(PistonBaseBlock.FACING) != Direction.UP) {
                    throw new AssertionError("AUTO piston when camera looks steeply DOWN must face UP (toward viewer), got " + st);
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:observer"));
            });
            context.waitTicks(6);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                BlockState st = mc.level.getBlockState(new BlockPos(anchor[0], anchor[1], anchor[2]));
                if (!st.is(Blocks.OBSERVER) || st.getValue(ObserverBlock.FACING) != Direction.DOWN) {
                    throw new AssertionError("AUTO observer when camera looks steeply DOWN must face DOWN, got " + st);
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
            });
            context.waitTicks(6);
            LOGGER.info("Verified Trapdoor open/closed [X] + Alt+RMB toggle and vanilla view-based AUTO placement (Chest/Piston/Observer)");

            // 1a-3d. Verify Issue #5: 山-shaped small structure with a front bottom slab blocking the recess!
            // Enter Crosshair Precision Aim via [Tab], aim straight through the open upper half [0.5..1.0]
            // of the front bottom slab into the recessed inner wall, place a bottom slab inside the recess,
            // then merge it to a double slab by clicking its top face, and exit Crosshair via [Esc]!
            int sx = anchor[0] + 6;
            int sy = anchor[1];
            int sz = anchor[2];
            BlockPos recessCell = new BlockPos(sx, sy, sz);
            BlockPos frontSlabPos = new BlockPos(sx, sy, sz + 1);
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> {
                        var lvl = server.overworld();
                        lvl.setBlock(new BlockPos(sx, sy, sz - 1), Blocks.STONE_BRICKS.defaultBlockState(), 3);
                        lvl.setBlock(new BlockPos(sx, sy + 1, sz - 1), Blocks.STONE_BRICKS.defaultBlockState(), 3);
                        lvl.setBlock(new BlockPos(sx - 1, sy, sz), Blocks.STONE_BRICKS.defaultBlockState(), 3);
                        lvl.setBlock(new BlockPos(sx + 1, sy, sz), Blocks.STONE_BRICKS.defaultBlockState(), 3);
                        lvl.setBlock(frontSlabPos, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 3);
                        lvl.setBlock(recessCell, Blocks.AIR.defaultBlockState(), 3);
                    });
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().selectTool(BuildTool.PLACE);
                screen.state().setPlaceMode(BuildTool.PlaceMode.MC_STANDARD);
                screen.state().setPlaceFacing(BuildTool.PlaceFacing.AUTO);
                screen.state().setPlaceHalf(BuildTool.PlaceHalf.AUTO);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:oak_slab"));
                screen.state().selectHotbarSlot(0);
                double dx = 0.0;
                double dy = (sy + 0.28) - (sy + 1.25);
                double dz = sz - (sz + 3.5);
                float pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                ModelingCameraController.get().setPose(
                    sx + 0.5, sy + 0.28, sz,
                    180f, pitch, dist, 6.0f, true
                );
            });
            context.waitTicks(8);
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().aimMode().get() != BuildSimState.AimMode.CROSSHAIR) {
                    throw new AssertionError("Pressing Tab must enter CROSSHAIR precision aim mode");
                }
                BlockPos3i hovered = screen.state().hoveredBlockPos().get().orElse(null);
                if (!new BlockPos3i(sx, sy, sz - 1).equals(hovered)) {
                    throw new AssertionError("VoxelShape ray must pass over front bottom slab and hit back inner wall ("
                        + sx + "," + sy + "," + (sz - 1) + "), got " + hovered);
                }
            });
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_09_crosshair_shan_recess"));
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                BlockState placed = mc.level.getBlockState(recessCell);
                if (!placed.is(Blocks.OAK_SLAB) || placed.getValue(SlabBlock.TYPE) != SlabType.BOTTOM) {
                    throw new AssertionError("Crosshair RMB over front bottom slab must place oak_slab[type=bottom] inside recess, got " + placed);
                }
            });
            context.runOnClient(mc -> {
                double dy2 = (sy + 0.5) - (sy + 1.35);
                double dz2 = (sz + 0.5) - (sz + 3.5);
                float pitch2 = (float) Math.toDegrees(Math.atan2(-dy2, Math.abs(dz2)));
                double dist2 = Math.hypot(dy2, dz2);
                ModelingCameraController.get().setPose(
                    sx + 0.5, sy + 0.5, sz + 0.5,
                    180f, pitch2, dist2, 6.0f, true
                );
            });
            context.waitTicks(6);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                BlockState merged = mc.level.getBlockState(recessCell);
                if (!merged.is(Blocks.OAK_SLAB) || merged.getValue(SlabBlock.TYPE) != SlabType.DOUBLE) {
                    throw new AssertionError("Clicking top face of recessed bottom slab must merge into DOUBLE, got " + merged);
                }
            });
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(4);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof RodelBuildSimScreen screen) || screen.state() == null) {
                    throw new AssertionError("Pressing Esc in Crosshair mode must unlock cursor without closing BuildSim");
                }
                if (screen.state().aimMode().get() != BuildSimState.AimMode.CURSOR) {
                    throw new AssertionError("Pressing Esc in Crosshair mode must return to CURSOR mode");
                }
                screen.state().invokeUndo();
                screen.state().invokeUndo();
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> {
                        var lvl = server.overworld();
                        lvl.setBlock(new BlockPos(sx, sy, sz - 1), Blocks.AIR.defaultBlockState(), 3);
                        lvl.setBlock(new BlockPos(sx, sy + 1, sz - 1), Blocks.AIR.defaultBlockState(), 3);
                        lvl.setBlock(new BlockPos(sx - 1, sy, sz), Blocks.AIR.defaultBlockState(), 3);
                        lvl.setBlock(new BlockPos(sx + 1, sy, sz), Blocks.AIR.defaultBlockState(), 3);
                        lvl.setBlock(frontSlabPos, Blocks.AIR.defaultBlockState(), 3);
                        lvl.setBlock(recessCell, Blocks.AIR.defaultBlockState(), 3);
                    });
                }
            });
            context.waitTicks(6);
            LOGGER.info("Verified 山-shaped slab recess VoxelShape raycast, Crosshair [Tab] placement, double-slab merge, and [Esc] unlock");

            // 1a-4. Verify block placement orientation (R rotates facing, Q flips top/bottom half, E sets axis)
            // AND capture elevated cobblestone terrace screenshot to verify zero cross-layer grid overlap!
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().selectTool(BuildTool.PLACE);
                screen.state().setPlaceMode(BuildTool.PlaceMode.MC_STANDARD);
                screen.state().setPlaceFacing(BuildTool.PlaceFacing.NORTH);
                screen.state().setPlaceHalf(BuildTool.PlaceHalf.BOTTOM);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:oak_stairs"));
                screen.state().selectHotbarSlot(0);
                ModelingCameraController.get().setPose(
                    anchor[0] + 0.5, anchor[1] + 0.5, anchor[2] + 0.5,
                    180f, 70f, 14.0, 10.5f, true
                );
            });
            context.waitTicks(6);
            // Press R (NORTH -> EAST) and Q (BOTTOM -> TOP) via real keyboard events!
            context.getInput().pressKey(InputConstants.KEY_R);
            context.getInput().pressKey(InputConstants.KEY_Q);
            context.waitTicks(4);
            double[] centerPt = context.computeOnClient(mc -> new double[]{
                mc.getWindow().getScreenWidth() * 0.50,
                mc.getWindow().getScreenHeight() * 0.50
            });
            context.getInput().setCursorPos(centerPt[0], centerPt[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                boolean foundOrientedStair = false;
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockState st = mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz));
                        if (st.is(Blocks.OAK_STAIRS)
                            && st.getValue(StairBlock.FACING) == Direction.EAST
                            && st.getValue(StairBlock.HALF) == Half.TOP) {
                            foundOrientedStair = true;
                        }
                    }
                }
                if (!foundOrientedStair) {
                    throw new AssertionError("Pressing R+Q before placing oak_stairs must place facing=EAST, half=TOP");
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                // Also verify log axis orientation with EAST -> axis=X!
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:oak_log"));
                screen.state().setPlaceFacing(BuildTool.PlaceFacing.EAST);
                screen.state().setPlaceHalf(BuildTool.PlaceHalf.AUTO);
            });
            context.waitTicks(6);
            context.getInput().setCursorPos(centerPt[0], centerPt[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                boolean foundAxisXLog = false;
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockState st = mc.level.getBlockState(new BlockPos(anchor[0] + dx, anchor[1], anchor[2] + dz));
                        if (st.is(Blocks.OAK_LOG) && st.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X) {
                            foundAxisXLog = true;
                        }
                    }
                }
                if (!foundAxisXLog) {
                    throw new AssertionError("Placing oak_log with PlaceFacing.EAST must orient axis=X");
                }
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().setPlaceFacing(BuildTool.PlaceFacing.AUTO);
                screen.state().setPlaceHalf(BuildTool.PlaceHalf.AUTO);
                // Build a temporary 6x6 cobblestone terrace and hover its corner for clean surface-grid visual verification!
                screen.state().setBoxFillStyle(BuildTool.FillStyle.SOLID);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:cobblestone"));
                screen.executeBoxBetween(
                    new BlockPos3i(anchor[0] - 5, anchor[1], anchor[2] - 5),
                    new BlockPos3i(anchor[0], anchor[1], anchor[2])
                );
                ModelingCameraController.get().setPose(
                    anchor[0] + 0.5, anchor[1] + 0.8, anchor[2] + 0.5,
                    135f, 48f, 11.5, 10.5f, true
                );
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(new BlockPos(anchor[0], anchor[1], anchor[2])).is(Blocks.COBBLESTONE), 80);
            context.getInput().setCursorPos(centerPt[0], centerPt[1]);
            context.waitTicks(8);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_08_terrace_grid_clean"));
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeUndo();
                screen.state().setBoxFillStyle(BuildTool.FillStyle.HOLLOW);
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:stone_bricks"));
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(new BlockPos(anchor[0], anchor[1], anchor[2])).isAir(), 80);
            LOGGER.info("Verified R/Q/E block orientation (stairs EAST+TOP, log axis=X) and clean surface-conforming terrace grid");

            // Switch explicitly to Column Grid to test full parametric frame + conflict detection.
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    BlockPos3i gridOrigin = new BlockPos3i(anchor[0] - 4, anchor[1], anchor[2] - 4);
                    screen.state().selectTool(BuildTool.COLUMN_GRID);
                    screen.state().updateColumnGridParams(ColumnGridParams.defaultsAt(gridOrigin));
                    screen.state().updateRoofParams(RoofParams.defaultsAt(gridOrigin.offset(0, 5, 0)));
                    screen.state().alignRoofToColumnGrid();
                    ModelingCameraController.get().setPose(
                        anchor[0] + 0.5, anchor[1] + 3.0, anchor[2] + 0.5,
                        138f, 28f, 22.0, 10.5f, true
                    );
                }
            });
            context.waitTicks(16);

            int ghostsBefore = context.computeOnClient(mc -> BuildSimWorldRenderer.lastRenderedGhostCells());
            int conflictsBefore = context.computeOnClient(mc -> BuildSimWorldRenderer.lastConflictCount());
            int catalogSize = context.computeOnClient(mc ->
                mc.gui.screen() instanceof RodelBuildSimScreen s && s.state() != null ? s.state().blockCatalog().get().size() : 0
            );
            if (ghostsBefore < 40 || conflictsBefore != 1) {
                throw new AssertionError("Expected ghosts>=40 and conflicts==1, got ghosts=" + ghostsBefore + ", conflicts=" + conflictsBefore);
            }
            if (catalogSize < 1000) {
                throw new AssertionError("Expected unfiltered live MC block catalog >= 1000 entries, got " + catalogSize);
            }
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    for (String mustExist : java.util.List.of(
                        "minecraft:sand",
                        "minecraft:white_concrete_powder",
                        "minecraft:barrel",
                        "minecraft:chest",
                        "minecraft:water"
                    )) {
                        if (screen.state().lookupCatalogEntry(mustExist) == null) {
                            throw new AssertionError("Catalog must not filter out block: " + mustExist);
                        }
                    }
                    var oakSapling = screen.state().lookupCatalogEntry("minecraft:oak_sapling");
                    var lava = screen.state().lookupCatalogEntry("minecraft:lava");
                    if (oakSapling == null || oakSapling.category() != BlockCategory.NATURE) {
                        throw new AssertionError("oak_sapling must classify into NATURE, got " + oakSapling);
                    }
                    if (lava == null || lava.category() != BlockCategory.NATURE) {
                        throw new AssertionError("lava must classify into NATURE (not STONE), got " + lava);
                    }
                }
            });
            LOGGER.info("Studio active: catalog={}, ghosts={}, conflicts={}", catalogSize, ghostsBefore, conflictsBefore);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_01_studio_perspective_dark"));

            // 1b. Verify REAL mouse clicks on left Tool Rail & bottom Hotbar Slots, AND verify
            // non-conflicting hotkeys (1-9 for bottom hotbar blocks, letters for left tools)!
            clickNode(context, "buildsim-tool-place");
            context.waitTicks(4);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().activeTool().get() != BuildTool.PLACE) {
                    throw new AssertionError("Clicking left tool rail 'Place' must switch tool, got " + screen.state().activeTool().get());
                }
            });
            clickNode(context, "buildsim-hotbar-slot-3");
            context.waitTicks(4);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().activeHotbarSlot().get() != 2) {
                    throw new AssertionError("Clicking bottom hotbar slot #3 must select index 2, got " + screen.state().activeHotbarSlot().get());
                }
            });
            context.getInput().pressKey(InputConstants.KEY_2);
            context.waitTicks(4);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().activeHotbarSlot().get() != 1 || screen.state().activeTool().get() != BuildTool.PLACE) {
                    throw new AssertionError("Key 2 must switch bottom hotbar slot #2 without altering active tool");
                }
            });
            clickNode(context, "buildsim-tool-column_grid");
            context.waitTicks(4);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().activeTool().get() != BuildTool.COLUMN_GRID) {
                    throw new AssertionError("Clicking left tool rail 'Column Grid' must switch tool");
                }
                screen.state().selectHotbarSlot(0);
            });
            LOGGER.info("Verified real mouse clicks on Tool Rail, Hotbar Slots, and conflict-free 1-9 block keys");

            // 2. Open Block Picker modal via real G key, inspect full 3D-thumbnail catalog, then filter & pick!
            context.getInput().pressKey(InputConstants.KEY_G);
            context.waitTicks(10);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    if (!screen.state().blockPickerOpen().get()) {
                        throw new AssertionError("Pressing G must open Block Picker modal");
                    }
                    screen.state().setPickerCategory(BlockCategory.ALL);
                    screen.state().setPickerSearchQuery("");
                }
            });
            context.waitTicks(10);
            // Verify Block Picker really scrolls via mouse wheel!
            double[] scrollPt = context.computeOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                ScrollArea pickerScroll = (ScrollArea) screen.uiRoot().findById("buildsim-picker-scroll");
                if (pickerScroll == null || pickerScroll.maxScrollY() < 200f) {
                    throw new AssertionError("Block Picker ScrollArea must have overflow > 200px, got "
                        + (pickerScroll != null ? pickerScroll.maxScrollY() : -1f));
                }
                double scrollScaleX = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
                double scrollScaleY = (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
                return new double[]{
                    (pickerScroll.bounds().x() + pickerScroll.bounds().width() * 0.45) * RodelScreenHost.DESIGN_SCALE * scrollScaleX,
                    (pickerScroll.bounds().y() + pickerScroll.bounds().height() * 0.5) * RodelScreenHost.DESIGN_SCALE * scrollScaleY
                };
            });
            context.getInput().setCursorPos(scrollPt[0], scrollPt[1]);
            context.waitTicks(2);
            context.getInput().scroll(0.0, -3.0);
            context.waitTicks(12);
            float scrolledPickerY = context.computeOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                ScrollArea pickerScroll = (ScrollArea) screen.uiRoot().findById("buildsim-picker-scroll");
                return pickerScroll != null ? pickerScroll.scrollY() : 0f;
            });
            if (scrolledPickerY <= 20f) {
                throw new AssertionError("Scrolling mouse wheel in Block Picker must advance scrollY, got " + scrolledPickerY);
            }
            LOGGER.info("Verified real Block Picker wheel scrolling (scrollY={})", scrolledPickerY);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_02_block_picker_modal"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().setPickerCategory(BlockCategory.ROOF);
                    screen.state().setPickerSearchQuery("deepslate");
                }
            });
            context.waitTicks(8);

            // Real drag-and-drop from Block Picker card onto Hotbar Slot #4, then real click to equip Slot #1!
            String expectedFirstDeepslate = context.computeOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                var matches = screen.state().filteredCatalog();
                if (matches.isEmpty()) {
                    throw new AssertionError("Expected deepslate roof matches in Block Picker");
                }
                return matches.getFirst().blockId();
            });
            dragPickerFirstCardToHotbarSlot(context, 4);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (!screen.state().blockPickerOpen().get()) {
                    throw new AssertionError("Dragging card to hotbar slot must keep picker open");
                }
                if (!expectedFirstDeepslate.equals(screen.state().hotbarSlots().get().get(3).blockId())) {
                    throw new AssertionError("Drag-drop must assign " + expectedFirstDeepslate + " to slot #4");
                }
            });
            // Click hotbar slot #1 while picker is open (stays open, switches target to slot #1),
            // left-click card to equip slot #1 (MUST stay open!), right-click card to equip & advance to slot #2, then Esc to close!
            clickNode(context, "buildsim-hotbar-slot-1");
            context.waitTicks(4);
            clickPickerFirstCard(context);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (!screen.state().blockPickerOpen().get()) {
                    throw new AssertionError("Left-clicking a block card in ACTIVE_SLOT mode must keep picker open");
                }
                if (!expectedFirstDeepslate.equals(screen.state().activeBlockState().blockId())) {
                    throw new AssertionError("Clicking card must assign " + expectedFirstDeepslate + " to active slot #1");
                }
            });
            rightClickPickerFirstCard(context);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (!screen.state().blockPickerOpen().get() || screen.state().activeHotbarSlot().get() != 1) {
                    throw new AssertionError("Right-clicking card must keep picker open and advance to slot #2, got open="
                        + screen.state().blockPickerOpen().get() + ", slot=" + screen.state().activeHotbarSlot().get());
                }
            });
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().blockPickerOpen().get()) {
                    throw new AssertionError("Pressing Escape must close Block Picker");
                }
                screen.state().selectHotbarSlot(0);
            });
            LOGGER.info("Verified Block Picker scroll, persistent left-click, right-click slot advance, drag-drop, and Esc close");
            context.waitTicks(6);

            // 3. Switch to Centered Orthographic mode + tight zoom stress test, then Commit Column Grid AND Gable Roof!
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().setProjectionMode(BuildSimState.ProjectionMode.ORTHOGRAPHIC);
                    screen.state().applyCameraPreset(BuildSimState.CameraPreset.TOP_PLAN);
                    ModelingCameraController.get().setPose(
                        anchor[0] + 0.5, anchor[1] + 2.5, anchor[2] + 0.5,
                        180f, 89.0f, 46.0, 2.5f, true
                    );
                }
            });
            context.waitTicks(10);

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().applyCameraPreset(BuildSimState.CameraPreset.ISO_THREE_QUARTER);
                    ModelingCameraController.get().setPose(
                        anchor[0] + 0.5, anchor[1] + 4.0, anchor[2] + 0.5,
                        136f, 30f, 46.0, 11.5f, true
                    );
                    screen.state().invokeCommitPreview();
                }
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(new BlockPos(anchor[0] - 4, anchor[1], anchor[2] - 4)).is(Blocks.STRIPPED_SPRUCE_LOG), 120);

            // Press real 'O' key to switch to Roof Builder, align over grid, and commit parametric Gable roof!
            context.getInput().pressKey(InputConstants.KEY_O);
            context.waitTicks(8);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    if (screen.state().activeTool().get() != BuildTool.ROOF) {
                        throw new AssertionError("Pressing key O must activate ROOF tool");
                    }
                    BlockPos3i gridOrigin = screen.state().columnGridParams().get().origin();
                    screen.state().updateRoofParams(RoofParams.defaultsAt(gridOrigin.offset(0, 5, 0)));
                    screen.state().alignRoofToColumnGrid();
                    screen.state().invokeCommitPreview();
                }
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(new BlockPos(anchor[0] - 5, anchor[1] + 5, anchor[2] - 5)).is(Blocks.DEEPSLATE_TILE_STAIRS), 120);
            context.waitTicks(14);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_03_roofed_pavilion_ortho"));

            // 4. WorldEdit Selection (V), Fill (F), Property-Preserving Replace (H), Flatten (K), Stack, Server Copy (Ctrl+C) + 90-deg Rotated Paste (R)!
            context.getInput().pressKey(InputConstants.KEY_V);
            context.waitTicks(6);
            BlockPos stairPos = new BlockPos(anchor[0] + 7, anchor[1], anchor[2] - 2);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    if (screen.state().activeTool().get() != BuildTool.SELECT) {
                        throw new AssertionError("Pressing key V must activate SELECT tool");
                    }
                    screen.state().setSelectionPos1(new BlockPos3i(anchor[0] + 7, anchor[1], anchor[2] - 2));
                    screen.state().setSelectionPos2(new BlockPos3i(anchor[0] + 8, anchor[1], anchor[2] - 1));
                    screen.state().setHotbarSlot(0, new BlockStateSpec("minecraft:oak_stairs", java.util.Map.of("facing", "east", "half", "bottom")));
                    screen.state().selectHotbarSlot(0);
                    screen.state().setSelectionFillStyle(BuildTool.FillStyle.SOLID);
                }
            });
            context.waitTicks(4);
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitFor(mc -> mc.level != null && mc.level.getBlockState(stairPos).is(Blocks.OAK_STAIRS), 120);

            // Smart Replace: oak_stairs[facing=east] -> spruce_stairs preserving facing=east!
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().setReplaceFilterBlockId("minecraft:oak_stairs");
                    screen.state().setReplacePreserveProperties(true);
                    screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:spruce_stairs"));
                }
            });
            context.getInput().pressKey(InputConstants.KEY_H);
            context.waitFor(mc -> {
                if (mc.level == null) return false;
                BlockState st = mc.level.getBlockState(stairPos);
                return st.is(Blocks.SPRUCE_STAIRS) && st.getValue(StairBlock.FACING) == Direction.EAST;
            }, 120);
            LOGGER.info("Verified smart //replace preserved stair facing=EAST");

            // Server-authoritative Copy -> Rotate 90° CW (R -> facing=SOUTH!) -> Paste!
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().invokeSelectionCopy();
                }
            });
            context.waitFor(mc -> mc.gui.screen() instanceof RodelBuildSimScreen s
                && s.state() != null
                && s.state().clipboard().get().isPresent(), 120);

            BlockPos pasteAnchor = new BlockPos(anchor[0] + 7, anchor[1], anchor[2] + 3);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().selectTool(BuildTool.PASTE);
                    screen.state().rotatePasteClockwise(); // 90 deg CW: EAST -> SOUTH
                    screen.executePasteAt(new BlockPos3i(pasteAnchor.getX(), pasteAnchor.getY(), pasteAnchor.getZ()));
                }
            });
            context.waitFor(mc -> {
                if (mc.level == null) return false;
                BlockState st = mc.level.getBlockState(pasteAnchor);
                return st.is(Blocks.SPRUCE_STAIRS) && st.getValue(StairBlock.FACING) == Direction.SOUTH;
            }, 120);
            LOGGER.info("Verified server-snapshot Copy + 90-deg Rotated Paste preserved facing=SOUTH");

            // Verify placing & undoing previously filtered blocks (BlockEntity barrel + FallingBlock sand) works cleanly!
            BlockPos barrelPos = new BlockPos(anchor[0] + 6, anchor[1], anchor[2] + 5);
            BlockPos sandPos = new BlockPos(anchor[0] + 6, anchor[1], anchor[2] + 6);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().setHotbarSlot(2, BlockStateSpec.of("minecraft:barrel"));
                    screen.state().selectHotbarSlot(2);
                    screen.executeBoxBetween(
                        new BlockPos3i(barrelPos.getX(), barrelPos.getY(), barrelPos.getZ()),
                        new BlockPos3i(barrelPos.getX(), barrelPos.getY(), barrelPos.getZ())
                    );
                    screen.state().setHotbarSlot(3, BlockStateSpec.of("minecraft:sand"));
                    screen.state().selectHotbarSlot(3);
                    screen.executeBoxBetween(
                        new BlockPos3i(sandPos.getX(), sandPos.getY(), sandPos.getZ()),
                        new BlockPos3i(sandPos.getX(), sandPos.getY(), sandPos.getZ())
                    );
                }
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(barrelPos).is(Blocks.BARREL)
                && mc.level.getBlockState(sandPos).is(Blocks.SAND), 120);
            // Undo sand and barrel cleanly to prove lossless Undo on FallingBlock & BlockEntity!
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().invokeUndo();
                    screen.state().invokeUndo();
                }
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(barrelPos).isAir()
                && mc.level.getBlockState(sandPos).isAir(), 120);
            LOGGER.info("Verified placing and undoing BlockEntity (barrel) and FallingBlock (sand) on ServerLevel");

            // 5. Symmetry Mirroring (M -> MIRROR_X) + Wall & Sphere Brush (LANDSCAPE domain) + Undo/Redo verification!
            context.getInput().pressKey(InputConstants.KEY_M);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    if (screen.state().symmetryMode().get() != SymmetryMode.MIRROR_X) {
                        throw new AssertionError("Pressing M must enable MIRROR_X symmetry");
                    }
                    // Align symmetry X axis on pavilion center anchor[0] (doubled = 2 * anchor[0]).
                    screen.state().setSymmetryAxes(anchor[0] * 2, anchor[2] * 2);
                    screen.state().selectDomain(SceneDomain.LANDSCAPE);
                    screen.state().selectTool(BuildTool.BRUSH);
                    screen.state().setBrushShape(BuildTool.BrushShape.SPHERE);
                    screen.state().setBrushAction(BuildTool.BrushAction.ADD);
                    screen.state().setBrushRadius(2);
                    screen.state().setHotbarSlot(1, BlockStateSpec.of("minecraft:oak_leaves"));
                    screen.state().selectHotbarSlot(1);
                    // Brush one side (anchor[0] - 9) -> symmetry must simultaneously place mirror at anchor[0] + 9!
                    screen.executeBrushAt(new BlockPos3i(anchor[0] - 9, anchor[1] + 1, anchor[2] + 6));
                }
            });
            BlockPos leftBush = new BlockPos(anchor[0] - 9, anchor[1] + 1, anchor[2] + 6);
            BlockPos rightBush = new BlockPos(anchor[0] + 9, anchor[1] + 1, anchor[2] + 6);
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(leftBush).is(Blocks.OAK_LEAVES)
                && mc.level.getBlockState(rightBush).is(Blocks.OAK_LEAVES), 120);
            LOGGER.info("Verified MIRROR_X symmetry + Sphere Brush materialized oak leaves symmetrically on both sides");

            // Verify Undo removes BOTH mirrored spheres and Redo restores BOTH!
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().invokeUndo();
                }
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(leftBush).isAir()
                && mc.level.getBlockState(rightBush).isAir(), 120);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().invokeRedo();
                }
            });
            context.waitFor(mc -> mc.level != null
                && mc.level.getBlockState(leftBush).is(Blocks.OAK_LEAVES)
                && mc.level.getBlockState(rightBush).is(Blocks.OAK_LEAVES), 120);

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().setProjectionMode(BuildSimState.ProjectionMode.PERSPECTIVE);
                    ModelingCameraController.get().setPose(
                        anchor[0] + 0.5, anchor[1] + 3.5, anchor[2] + 1.0,
                        148f, 26f, 24.5, 11.5f, true
                    );
                }
            });
            context.waitTicks(14);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_04_symmetry_brush_selection"));

            // 6. Save server-authoritative ABP archive and verify JCS canonical revision + multi-domain cells!
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().invokeSaveAbp();
                }
            });
            context.waitFor(
                mc -> mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.lastSavedAbpPath() != null,
                120
            );
            Path savedPath = context.computeOnClient(mc ->
                mc.gui.screen() instanceof RodelBuildSimScreen screen ? screen.lastSavedAbpPath() : null
            );
            if (savedPath == null || !Files.isRegularFile(savedPath)) {
                throw new AssertionError("Expected saved .abp file on disk, got: " + savedPath);
            }
            try {
                byte[] savedBytes = Files.readAllBytes(savedPath);
                AbpProjectCodec.ReadResult readBack = AbpProjectCodec.read(savedBytes);
                if (!readBack.revisionVerified() || readBack.document().cells().size() < 150) {
                    throw new AssertionError("Saved ABP failed verification or cell count check: " + readBack.document().cells().size());
                }
                if (readBack.document().components().size() < 2) {
                    throw new AssertionError("Expected multi-domain ABP components >= 2, got " + readBack.document().components().size());
                }
                LOGGER.info("Verified saved multi-domain ABP: {} cells, {} components, rev={}",
                    readBack.document().cells().size(), readBack.document().components().size(), readBack.revisionId());
            } catch (Exception ex) {
                throw new AssertionError("Failed reading back saved ABP archive", ex);
            }

            // 7. Light theme (showing Scene Layers 7-Domain Outliner tab) & High-Contrast theme screenshots!
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().setInspectorTab(BuildSimState.InspectorTab.SCENE_LAYERS);
                    screen.state().setSymmetryMode(SymmetryMode.OFF);
                    ModelingCameraController.get().setPose(
                        anchor[0] + 0.5, anchor[1] + 4.0, anchor[2] + 0.5,
                        132f, 24f, 22.5, 10.5f, true
                    );
                    screen.uiRoot().setTheme(RodelThemes.LIGHT);
                }
            });
            context.waitTicks(14);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_05_scene_layers_light"));

            context.runOnClient(mc -> mc.options.highContrast().set(true));
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelBuildSimScreen screen && screen.state() != null) {
                    screen.state().selectTool(BuildTool.SELECT);
                    screen.uiRoot().setTheme(RodelThemes.HIGH_CONTRAST);
                }
            });
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_06_high_contrast_select"));

            // 8. Seamless return to First-Person Walk + verify session & studio cache survive reopen!
            context.runOnClient(mc -> {
                mc.options.highContrast().set(false);
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            });
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitFor(mc -> mc.gui.screen() == null, 60);
            context.waitTicks(10);

            boolean leaseActiveAfterExit = context.computeOnClient(mc -> ViewportCameraRegistry.hasActiveLease());
            if (leaseActiveAfterExit) {
                throw new AssertionError("CameraLease must be released after returning to First-Person Walk");
            }

            // Reopen Modeling Viewport and confirm server session + client clipboard persisted.
            // First fly up and sideways in Creative mode to verify camera auto-refocuses on the
            // resumed Site Box instead of staring at empty sky.
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> {
                        var spPlayer = server.getPlayerList().getPlayers().getFirst();
                        spPlayer.getAbilities().flying = true;
                        spPlayer.onUpdateAbilities();
                        spPlayer.teleportTo(anchor[0] + 22.5, anchor[1] + 42.0, anchor[2] + 18.5);
                    });
                }
            });
            context.waitTicks(12);

            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitForScreen(RodelBuildSimScreen.class);
            context.waitFor(
                mc -> mc.gui.screen() instanceof RodelBuildSimScreen screen
                    && screen.state() != null
                    && screen.state().committedCellCount().get() >= 150
                    && screen.state().clipboard().get().isPresent(),
                100
            );
            context.waitTicks(8);

            // Verify initial Site Box is 32x32x32, camera refocused onto resumed ground box, and
            // live in-place expansion (Up +16, Out +16 -> 48x48x48) preserves Undo/Redo history
            // and permits placing & undoing blocks above the previous 32-block ceiling.
            int undoBeforeResize = context.computeOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                SiteBox box = screen.state().siteBox().get();
                if (box.sizeX() != 32 || box.sizeY() != 32 || box.sizeZ() != 32) {
                    throw new AssertionError("Expected default 32x32x32 Site Box, got " + box.sizeX() + "x" + box.sizeY() + "x" + box.sizeZ());
                }
                var eye = ModelingCameraController.get().currentEye();
                double dx = eye.x() - box.centerX();
                double dy = eye.y() - box.centerY();
                double dz = eye.z() - box.centerZ();
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist > 60.0) {
                    throw new AssertionError("Camera failed to refocus on resumed Site Box after creative flying reopen; eye distance=" + dist);
                }
                return screen.state().undoCount().get();
            });

            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeExpandSiteUp();
            });
            context.waitFor(
                mc -> mc.gui.screen() instanceof RodelBuildSimScreen screen
                    && screen.state() != null
                    && screen.state().siteBox().get().sizeY() == 48,
                80
            );
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().invokeExpandSiteOutward();
            });
            context.waitFor(
                mc -> mc.gui.screen() instanceof RodelBuildSimScreen screen
                    && screen.state() != null
                    && screen.state().siteBox().get().sizeX() == 48
                    && screen.state().siteBox().get().sizeZ() == 48,
                80
            );

            int highY = context.computeOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                if (screen.state().undoCount().get() != undoBeforeResize) {
                    throw new AssertionError("In-place Site Box resize must preserve Undo history");
                }
                SiteBox expanded = screen.state().siteBox().get();
                int targetY = expanded.min().y() + 38;
                screen.state().selectTool(BuildTool.SELECT);
                screen.state().setSelectionPos1(new BlockPos3i(anchor[0], targetY, anchor[2]));
                screen.state().setSelectionPos2(new BlockPos3i(anchor[0], targetY, anchor[2]));
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:stone_bricks"));
                screen.state().selectHotbarSlot(0);
                screen.state().invokeSelectionFill();
                return targetY;
            });
            context.waitFor(
                mc -> mc.level != null && mc.level.getBlockState(new BlockPos(anchor[0], highY, anchor[2])).is(Blocks.STONE_BRICKS),
                80
            );
            context.runOnClient(mc -> ((RodelBuildSimScreen) mc.gui.screen()).state().invokeUndo());
            context.waitFor(
                mc -> mc.level != null && mc.level.getBlockState(new BlockPos(anchor[0], highY, anchor[2])).isAir(),
                80
            );
            LOGGER.info("Verified dynamic 48x48x48 Site Box expansion, high-altitude placement/undo, and flying-reopen refocus");

            // Verify Selection Flatten (K) clears bumps/flowers above targetY and fills pits below targetY, then Undo restores!
            BlockPos flatBump = new BlockPos(anchor[0] - 11, anchor[1], anchor[2] - 11);
            BlockPos flatPit = new BlockPos(anchor[0] - 10, anchor[1] - 1, anchor[2] - 11);
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> {
                        var lvl = server.overworld();
                        lvl.setBlock(flatBump, Blocks.DIRT.defaultBlockState(), 3);
                        lvl.setBlock(flatBump.above(), Blocks.DANDELION.defaultBlockState(), 3);
                        lvl.setBlock(flatPit, Blocks.AIR.defaultBlockState(), 3);
                    });
                }
            });
            context.waitTicks(8);
            context.runOnClient(mc -> {
                RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
                screen.state().selectTool(BuildTool.SELECT);
                screen.state().setSelectionPos1(new BlockPos3i(anchor[0] - 11, anchor[1] - 1, anchor[2] - 11));
                screen.state().setSelectionPos2(new BlockPos3i(anchor[0] - 10, anchor[1] - 1, anchor[2] - 11));
                screen.state().setHotbarSlot(0, BlockStateSpec.of("minecraft:grass_block"));
                screen.state().selectHotbarSlot(0);
            });
            context.getInput().pressKey(InputConstants.KEY_K);
            context.waitFor(
                mc -> mc.level != null
                    && mc.level.getBlockState(flatBump).isAir()
                    && mc.level.getBlockState(flatBump.above()).isAir()
                    && mc.level.getBlockState(flatPit).is(Blocks.GRASS_BLOCK),
                100
            );
            context.runOnClient(mc -> ((RodelBuildSimScreen) mc.gui.screen()).state().invokeUndo());
            context.waitFor(
                mc -> mc.level != null
                    && mc.level.getBlockState(flatBump).is(Blocks.DIRT)
                    && mc.level.getBlockState(flatPit).isAir(),
                100
            );
            LOGGER.info("Verified Selection Flatten [K] cleared bump+flower, filled pit, and undid cleanly");

            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitFor(mc -> mc.gui.screen() == null, 60);
            context.waitTicks(10);

            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> {
                        var spPlayer = server.getPlayerList().getPlayers().getFirst();
                        spPlayer.getAbilities().flying = false;
                        spPlayer.onUpdateAbilities();
                        spPlayer.teleportTo(anchor[0] + 0.5, anchor[1], anchor[2] + 11.5);
                    });
                }
            });
            context.waitTicks(10);

            context.runOnClient(mc -> {
                if (mc.player != null) {
                    mc.player.setYRot(180f);
                    mc.player.setXRot(-10f);
                }
            });
            context.waitTicks(10);
            LOGGER.info("Captured: {}", context.takeScreenshot("bs_07_first_person_pavilion"));

            // 9. Verify flying near world build ceiling (Y=315) + Relocate Here preserves full
            // 32-block height (Y=288..319) and Snap Ground drops cleanly onto terrain below.
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null) {
                    server.execute(() -> {
                        var spPlayer = server.getPlayerList().getPlayers().getFirst();
                        spPlayer.getAbilities().flying = true;
                        spPlayer.onUpdateAbilities();
                        spPlayer.teleportTo(anchor[0] + 0.5, 315.0, anchor[2] + 0.5);
                    });
                }
            });
            context.waitTicks(12);
            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitForScreen(RodelBuildSimScreen.class);
            context.waitTicks(12);
            context.runOnClient(mc -> ((RodelBuildSimScreen) mc.gui.screen()).state().invokeRelocateSiteToPlayer());
            context.waitFor(
                mc -> mc.gui.screen() instanceof RodelBuildSimScreen screen
                    && screen.state() != null
                    && screen.state().siteBox().get().sizeY() == 32
                    && screen.state().siteBox().get().max().y() == 319
                    && screen.state().siteBox().get().min().y() == 288,
                80
            );
            context.runOnClient(mc -> ((RodelBuildSimScreen) mc.gui.screen()).state().invokeSnapSiteToGround());
            context.waitFor(
                mc -> mc.gui.screen() instanceof RodelBuildSimScreen screen
                    && screen.state() != null
                    && screen.state().siteBox().get().sizeY() == 32
                    && screen.state().siteBox().get().min().y() <= anchor[1] + 10,
                80
            );
            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitFor(mc -> mc.gui.screen() == null, 60);
            LOGGER.info("Verified near-ceiling Relocate Here (Y=288..319) and Snap Ground E2E");
        }
        LOGGER.info("Standalone Rodel BuildSim Full Building Mod E2E passed on backend={}!", backend);
    }

    private static void clickNode(ClientGameTestContext context, String nodeId) {
        double[] pt = context.computeOnClient(mc -> {
            RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
            var node = screen.uiRoot().findById(nodeId);
            if (node == null || node.bounds().isEmpty()) {
                throw new AssertionError("Expected visible UI node with id=" + nodeId);
            }
            double sx = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            double sy = (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
            return new double[]{
                (node.bounds().x() + node.bounds().width() * 0.5) * RodelScreenHost.DESIGN_SCALE * sx,
                (node.bounds().y() + node.bounds().height() * 0.5) * RodelScreenHost.DESIGN_SCALE * sy
            };
        });
        context.getInput().setCursorPos(pt[0], pt[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void rightClickPickerFirstCard(ClientGameTestContext context) {
        double[] pt = context.computeOnClient(mc -> {
            RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
            var grid = screen.uiRoot().findById("buildsim-picker-results");
            if (grid == null || grid.bounds().isEmpty()) {
                throw new AssertionError("Expected visible buildsim-picker-results");
            }
            double sx = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            double sy = (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
            return new double[]{
                (grid.bounds().x() + 28.0) * RodelScreenHost.DESIGN_SCALE * sx,
                (grid.bounds().y() + 18.0) * RodelScreenHost.DESIGN_SCALE * sy
            };
        });
        context.getInput().setCursorPos(pt[0], pt[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
    }

    private static void clickPickerFirstCard(ClientGameTestContext context) {
        double[] pt = context.computeOnClient(mc -> {
            RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
            var grid = screen.uiRoot().findById("buildsim-picker-results");
            if (grid == null || grid.bounds().isEmpty()) {
                throw new AssertionError("Expected visible buildsim-picker-results");
            }
            double sx = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            double sy = (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
            return new double[]{
                (grid.bounds().x() + 28.0) * RodelScreenHost.DESIGN_SCALE * sx,
                (grid.bounds().y() + 18.0) * RodelScreenHost.DESIGN_SCALE * sy
            };
        });
        context.getInput().setCursorPos(pt[0], pt[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void dragPickerFirstCardToHotbarSlot(ClientGameTestContext context, int slotNumber) {
        double[] pts = context.computeOnClient(mc -> {
            RodelBuildSimScreen screen = (RodelBuildSimScreen) mc.gui.screen();
            var grid = screen.uiRoot().findById("buildsim-picker-results");
            var slot = screen.uiRoot().findById("buildsim-hotbar-slot-" + slotNumber);
            if (grid == null || slot == null || grid.bounds().isEmpty() || slot.bounds().isEmpty()) {
                throw new AssertionError("Expected visible picker grid and hotbar slot #" + slotNumber);
            }
            double sx = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            double sy = (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight();
            return new double[]{
                (grid.bounds().x() + 28.0) * RodelScreenHost.DESIGN_SCALE * sx,
                (grid.bounds().y() + 18.0) * RodelScreenHost.DESIGN_SCALE * sy,
                (slot.bounds().x() + slot.bounds().width() * 0.5) * RodelScreenHost.DESIGN_SCALE * sx,
                (slot.bounds().y() + slot.bounds().height() * 0.5) * RodelScreenHost.DESIGN_SCALE * sy
            };
        });
        context.getInput().setCursorPos(pts[0], pts[1]);
        context.waitTicks(2);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().setCursorPos((pts[0] + pts[2]) * 0.5, (pts[1] + pts[3]) * 0.5);
        context.waitTicks(2);
        context.getInput().setCursorPos(pts[2], pts[3]);
        context.waitTicks(2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }
}

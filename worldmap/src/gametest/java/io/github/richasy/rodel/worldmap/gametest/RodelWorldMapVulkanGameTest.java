package io.github.richasy.rodel.worldmap.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.worldmap.mc.RodelWorldMapScreen;
import io.github.richasy.rodel.worldmap.mc.SeeMoreWorldMapBridge;
import io.github.richasy.rodel.worldmap.mc.WorldMapBlockPalette;
import io.github.richasy.rodel.worldmap.mc.WorldMapMaterials;
import io.github.richasy.rodel.worldmap.mc.WorldMapPipelines;
import io.github.richasy.rodel.worldmap.mc.WorldMapRenderer;
import io.github.richasy.rodel.worldmap.mc.WorldMapService;
import io.github.richasy.rodel.worldmap.ui.WorldMapState;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Set;

/**
 * Standalone Minecraft 26.3 Vulkan 1.4 E2E verification for {@code rodel_worldmap} running
 * independently with only {@code rodel_ui_runtime} (zero {@code rodel_ui} screen overhaul mod).
 */
public final class RodelWorldMapVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelWorldMap-VulkanTest");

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
        LOGGER.info("Standalone Rodel WorldMap active RenderPearl backend: {}", backend);
        String expectedBackend = System.getProperty("rodel.gametest.backend", "vulkan").toLowerCase();
        if (backend == null || !backend.toLowerCase().contains(expectedBackend)) {
            throw new AssertionError("Expected " + expectedBackend + " backend, got: " + backend);
        }

        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            Objects.requireNonNull(sp, "singleplayer context");
            context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                WorldMapService.get().setMinimapHudEnabled(true);
                WorldMapService.get().warmAroundPlayer(mc, 5);
            });
            context.waitFor(
                mc -> mc.player != null
                    && WorldMapService.get().hasNeighborhood(mc.player.getBlockX() >> 4, mc.player.getBlockZ() >> 4, 2),
                300
            );
            context.waitTicks(24);

            boolean pipelinesOk = context.computeOnClient(mc ->
                WorldMapPipelines.available()
                    && WorldMapPipelines.translucentAvailable()
                    && WorldMapPipelines.resolveAvailable()
                    && WorldMapPipelines.medallionResolveAvailable()
            );
            if (!pipelinesOk) {
                throw new AssertionError("Standalone WorldMap 3D RenderPearl pipelines failed to compile");
            }
            int exploredBefore = context.computeOnClient(mc -> WorldMapService.get().exploredChunkCount());
            LOGGER.info("Standalone WorldMap sampled {} live chunks around spawn", exploredBefore);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_01_live_hud_diorama"));

            long revBefore = context.computeOnClient(mc -> WorldMapService.get().surfaceRevision());
            context.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server != null && mc.player != null) {
                    BlockPos base = mc.player.blockPosition().offset(3, 0, 3);
                    server.execute(() -> {
                        var lvl = server.overworld();
                        int topY = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING, base.getX(), base.getZ());
                        for (int dy = 0; dy < 4; dy++) {
                            lvl.setBlockAndUpdate(new BlockPos(base.getX(), topY + dy, base.getZ()), Blocks.GOLD_BLOCK.defaultBlockState());
                        }
                        lvl.setBlockAndUpdate(new BlockPos(base.getX(), topY + 4, base.getZ()), Blocks.LANTERN.defaultBlockState());
                    });
                }
            });
            context.waitFor(mc -> WorldMapService.get().surfaceRevision() > revBefore, 120);
            context.waitTicks(10);

            context.getInput().pressKey(InputConstants.KEY_M);
            context.waitForScreen(RodelWorldMapScreen.class);
            context.waitTicks(20);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_02_map_diorama_dark"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().applyViewMode(WorldMapState.ViewMode.ISOMETRIC);
                    wm.state().updateCamera(
                        wm.state().focusX().get(),
                        wm.state().focusY().get(),
                        wm.state().focusZ().get(),
                        135f,
                        48f,
                        108f,
                        true
                    );
                }
            });
            context.waitTicks(18);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_03_map_orbit_iso"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().applyViewMode(WorldMapState.ViewMode.TOP_DOWN);
                }
            });
            context.waitTicks(18);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_04_map_topdown_plan"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().applyViewMode(WorldMapState.ViewMode.DIORAMA);
                    wm.state().setLayerMode(WorldMapState.LayerMode.CUTAWAY);
                    wm.state().setSliceY((int) Math.floor(wm.state().playerY()) + 3);
                }
            });
            context.waitTicks(22);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_05_map_cutaway_slice"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null && mc.player != null) {
                    wm.state().setLayerMode(WorldMapState.LayerMode.SURFACE);
                    int px = mc.player.getBlockX();
                    int py = mc.player.getBlockY();
                    int pz = mc.player.getBlockZ();
                    WorldMapService svc = WorldMapService.get();
                    svc.addWaypoint("Spawn Beacon", px + 8, svc.estimateTerrainHeight(px + 8, pz + 6, py), pz + 6);
                    svc.addWaypoint("North Ridge", px - 14, svc.estimateTerrainHeight(px - 14, pz - 18, py), pz - 18);
                    wm.state().setWaypoints(svc.waypoints());
                    wm.state().setWaypointsDrawerOpen(true);
                }
            });
            context.waitTicks(20);
            int projectedPinCount = context.computeOnClient(mc -> WorldMapRenderer.get().lastProjectedPins().size());
            if (projectedPinCount < 2) {
                throw new AssertionError("Expected at least 2 projected 3D waypoint pins, got " + projectedPinCount);
            }
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_06_map_waypoints_drawer"));

            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm) {
                    wm.uiRoot().setTheme(RodelThemes.LIGHT);
                    if (wm.state() != null) {
                        wm.state().setWaypointsDrawerOpen(false);
                    }
                }
            });
            context.waitTicks(18);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_07_map_diorama_light"));

            context.runOnClient(mc -> {
                var limestone = WorldMapBlockPalette.resolve("terravista:limestone", "", "terravista:karst_highlands");
                if (limestone.rgb() != 0xCFC8B2) {
                    throw new AssertionError("Expected TerraVista limestone color 0xCFC8B2, got " + Integer.toHexString(limestone.rgb()));
                }
                var diamondOre = WorldMapBlockPalette.resolve("minecraft:diamond_ore", "", "minecraft:dripstone_caves");
                if (diamondOre.rgb() != 0x5BE0DC) {
                    throw new AssertionError("Expected diamond_ore color 0x5BE0DC, got " + Integer.toHexString(diamondOre.rgb()));
                }
                var brainCoral = WorldMapBlockPalette.resolve("minecraft:brain_coral_block", "", "minecraft:warm_ocean");
                if (brainCoral.rgb() != 0xE36DA8) {
                    throw new AssertionError("Expected brain_coral_block color 0xE36DA8, got " + Integer.toHexString(brainCoral.rgb()));
                }
                var seaPickle = WorldMapBlockPalette.resolve("minecraft:sea_pickle", "", "minecraft:warm_ocean");
                if (seaPickle.material() != WorldMapMaterials.MAT_EMISSIVE) {
                    throw new AssertionError("Expected sea_pickle to resolve as emissive accent");
                }
                if (SeeMoreWorldMapBridge.isConnected()) {
                    throw new AssertionError("Expected SeeMoreWorldMapBridge inactive when SeeMore mod is not loaded");
                }
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm) {
                    wm.uiRoot().setTheme(RodelThemes.DARK);
                }
            });

            int[] caveCoords = context.computeOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null) {
                    return new int[]{0, 56, 0, 62};
                }
                int cx = mc.player.getBlockX() + 14;
                int cz = mc.player.getBlockZ() - 12;
                int surfY = mc.level != null
                    ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz)
                    : Math.max(66, mc.player.getBlockY());
                int roofTopY = Math.max(surfY, 68);
                int ceilingY = roofTopY - 4;
                int floorY = ceilingY - 10;
                int sliceY = ceilingY - 1;
                server.execute(() -> {
                    var lvl = server.overworld();
                    var pos = new BlockPos.MutableBlockPos();
                    for (int dz = -13; dz <= 13; dz++) {
                        for (int dx = -13; dx <= 13; dx++) {
                            int wx = cx + dx;
                            int wz = cz + dz;
                            boolean inChamber = (dx * dx + dz * dz <= 78) || (dx <= -5 && dx >= -11 && Math.abs(dz) <= 3);
                            for (int y = floorY - 2; y <= roofTopY; y++) {
                                pos.set(wx, y, wz);
                                if (inChamber && y > floorY && y <= ceilingY) {
                                    lvl.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                                } else if (y == roofTopY) {
                                    lvl.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                                } else if (y < floorY + 2) {
                                    lvl.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), 2);
                                } else {
                                    lvl.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                                }
                            }
                            if (inChamber) {
                                int distSq = dx * dx + dz * dz;
                                int localFloor = distSq > 44 ? floorY + 2 : (distSq > 26 ? floorY + 1 : floorY);
                                for (int y = floorY; y <= localFloor; y++) {
                                    var floorState = (y < floorY + 1)
                                        ? Blocks.DEEPSLATE.defaultBlockState()
                                        : Blocks.DRIPSTONE_BLOCK.defaultBlockState();
                                    lvl.setBlock(pos.set(wx, y, wz), floorState, 2);
                                }
                                if (dx >= -3 && dx <= 0 && dz >= -2 && dz <= 1) {
                                    lvl.setBlock(pos.set(wx, floorY, wz), Blocks.LAVA.defaultBlockState(), 2);
                                } else if (dx >= 2 && dx <= 4 && dz >= 1 && dz <= 3) {
                                    lvl.setBlock(pos.set(wx, floorY + 1, wz), Blocks.AIR.defaultBlockState(), 2);
                                    lvl.setBlock(pos.set(wx, floorY, wz), Blocks.WATER.defaultBlockState(), 2);
                                    lvl.setBlock(pos.set(wx, floorY - 1, wz), Blocks.PRISMARINE.defaultBlockState(), 2);
                                } else if ((dx == -5 && Math.abs(dz) <= 1) || (dx == -4 && dz == 3)) {
                                    lvl.setBlock(pos.set(wx, localFloor, wz), Blocks.DIAMOND_ORE.defaultBlockState(), 2);
                                } else if ((dx == 4 && dz <= -2 && dz >= -4) || (dx == 3 && dz == -3)) {
                                    lvl.setBlock(pos.set(wx, localFloor, wz), Blocks.GOLD_ORE.defaultBlockState(), 2);
                                } else if (dx == 1 && dz == -5) {
                                    lvl.setBlock(pos.set(wx, localFloor, wz), Blocks.REDSTONE_ORE.defaultBlockState(), 2);
                                } else if (dx == -2 && dz == 5) {
                                    lvl.setBlock(pos.set(wx, localFloor, wz), Blocks.EMERALD_ORE.defaultBlockState(), 2);
                                } else if (dx == 6 && dz == -1) {
                                    lvl.setBlock(pos.set(wx, localFloor, wz), Blocks.LAPIS_ORE.defaultBlockState(), 2);
                                }
                                if ((dx == -1 && dz == -4) || (dx == 5 && dz == -3) || (dx == -6 && dz == 2)) {
                                    lvl.setBlock(pos.set(wx, localFloor + 1, wz), Blocks.LANTERN.defaultBlockState(), 2);
                                } else if ((dx == 1 && dz == -2) || (dx == -4 && dz == -3)) {
                                    lvl.setBlock(pos.set(wx, localFloor + 1, wz), Blocks.AMETHYST_CLUSTER.defaultBlockState(), 2);
                                } else if ((dx == -5 && dz == -4) || (dx == 6 && dz == 2)) {
                                    lvl.setBlock(pos.set(wx, localFloor + 1, wz), Blocks.POINTED_DRIPSTONE.defaultBlockState(), 2);
                                }
                            }
                        }
                    }
                    for (int dz = -13; dz <= 13; dz += 4) {
                        for (int dx = -13; dx <= 13; dx += 4) {
                            BlockPos p = new BlockPos(cx + dx, roofTopY, cz + dz);
                            lvl.sendBlockUpdated(p, lvl.getBlockState(p), lvl.getBlockState(p), 3);
                        }
                    }
                });
                return new int[]{cx, floorY + 2, cz, sliceY};
            });
            context.waitTicks(16);
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().applyViewMode(WorldMapState.ViewMode.DIORAMA);
                    wm.state().setLayerMode(WorldMapState.LayerMode.CUTAWAY);
                    wm.state().setSliceY(caveCoords[3]);
                    wm.state().updateCamera(caveCoords[0], caveCoords[1], caveCoords[2], -38f, 42f, 32f, false);
                }
            });
            context.waitTicks(32);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_08_deep_cave_cutaway"));

            int[] reefCoords = context.computeOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null) {
                    return new int[]{0, 62, 0};
                }
                int rx = mc.player.getBlockX() - 18;
                int rz = mc.player.getBlockZ() + 16;
                int surfY = mc.level != null
                    ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz)
                    : Math.max(64, mc.player.getBlockY());
                int waterTopY = Math.max(64, surfY + 1);
                int deepFloorY = waterTopY - 12;
                server.execute(() -> {
                    var lvl = server.overworld();
                    var pos = new BlockPos.MutableBlockPos();
                    for (int dz = -12; dz <= 12; dz++) {
                        for (int dx = -12; dx <= 12; dx++) {
                            int wx = rx + dx;
                            int wz = rz + dz;
                            int edgeDist = Math.max(Math.abs(dx), Math.abs(dz));
                            for (int y = waterTopY + 1; y <= waterTopY + 42; y++) {
                                lvl.setBlock(pos.set(wx, y, wz), Blocks.AIR.defaultBlockState(), 2);
                            }
                            if (edgeDist >= 11) {
                                for (int y = deepFloorY; y <= waterTopY + 1; y++) {
                                    lvl.setBlock(pos.set(wx, y, wz), Blocks.SAND.defaultBlockState(), 2);
                                }
                                continue;
                            }
                            int shelfDrop = edgeDist >= 9 ? 5 : (edgeDist >= 7 ? 8 : 12);
                            int floorY = waterTopY - shelfDrop;
                            for (int y = deepFloorY - 1; y <= floorY; y++) {
                                var base = (edgeDist <= 6 && dx >= 5)
                                    ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                    : Blocks.SAND.defaultBlockState();
                                lvl.setBlock(pos.set(wx, y, wz), base, 2);
                            }
                            for (int y = floorY + 1; y <= waterTopY; y++) {
                                lvl.setBlock(pos.set(wx, y, wz), Blocks.WATER.defaultBlockState(), 2);
                            }
                            if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
                                int shrineH = (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? 4 : 2;
                                for (int dy = 1; dy <= shrineH; dy++) {
                                    var st = (Math.abs(dx) == 3 || Math.abs(dz) == 3)
                                        ? Blocks.DARK_PRISMARINE.defaultBlockState()
                                        : Blocks.PRISMARINE_BRICKS.defaultBlockState();
                                    lvl.setBlock(pos.set(wx, floorY + dy, wz), st, 2);
                                }
                                if (dx == 0 && dz == 0) {
                                    lvl.setBlock(pos.set(wx, floorY + 5, wz), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
                                } else if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                                    lvl.setBlock(pos.set(wx, floorY + 3, wz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
                                }
                            }
                            if (dx >= -8 && dx <= -5 && dz >= -7 && dz <= -4) {
                                lvl.setBlock(pos.set(wx, floorY + 1, wz), Blocks.BRAIN_CORAL_BLOCK.defaultBlockState(), 2);
                                if (dx == -6 && dz == -5) {
                                    lvl.setBlock(pos.set(wx, floorY + 2, wz), Blocks.SEA_PICKLE.defaultBlockState(), 2);
                                }
                            } else if (dx >= -8 && dx <= -5 && dz >= 4 && dz <= 7) {
                                lvl.setBlock(pos.set(wx, floorY + 1, wz), Blocks.TUBE_CORAL_BLOCK.defaultBlockState(), 2);
                            } else if (dx >= 4 && dx <= 7 && dz >= -8 && dz <= -5) {
                                lvl.setBlock(pos.set(wx, floorY + 1, wz), Blocks.FIRE_CORAL_BLOCK.defaultBlockState(), 2);
                            } else if (dx >= 4 && dx <= 7 && dz >= 5 && dz <= 8) {
                                lvl.setBlock(pos.set(wx, floorY + 1, wz), Blocks.HORN_CORAL_BLOCK.defaultBlockState(), 2);
                                if (dx == 5 && dz == 6) {
                                    lvl.setBlock(pos.set(wx, floorY + 2, wz), Blocks.SEA_PICKLE.defaultBlockState(), 2);
                                }
                            } else if (dx >= -2 && dx <= 1 && dz >= -8 && dz <= -6) {
                                lvl.setBlock(pos.set(wx, floorY + 1, wz), Blocks.BUBBLE_CORAL_BLOCK.defaultBlockState(), 2);
                            }
                        }
                    }
                    for (int dz = -12; dz <= 12; dz += 4) {
                        for (int dx = -12; dx <= 12; dx += 4) {
                            BlockPos p = new BlockPos(rx + dx, waterTopY, rz + dz);
                            lvl.sendBlockUpdated(p, lvl.getBlockState(p), lvl.getBlockState(p), 3);
                        }
                    }
                });
                return new int[]{rx, waterTopY - 3, rz};
            });
            context.waitTicks(16);
            context.runOnClient(mc -> {
                WorldMapService.get().warmAroundPlayer(mc, 5);
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().setLayerMode(WorldMapState.LayerMode.SURFACE);
                    wm.state().setDrainWater(false);
                    wm.state().applyViewMode(WorldMapState.ViewMode.DIORAMA);
                    wm.state().updateCamera(reefCoords[0], reefCoords[1], reefCoords[2], -36f, 40f, 34f, false);
                }
            });
            context.waitTicks(28);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_09_ocean_translucent"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().setDrainWater(true);
                }
            });
            context.waitTicks(14);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_10_ocean_drained_seabed"));

            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().setDrainWater(false);
                    wm.state().recenterOnPlayer();
                }
            });
            context.waitTicks(6);
            context.getInput().pressKey(InputConstants.KEY_M);
            context.waitFor(mc -> mc.gui.screen() == null, 60);
            context.waitTicks(6);

            // Verify Creative-mode high-altitude flight keeps BOTH the top-right 3D minimap
            // medallion and the fullscreen 3D World Map solidly anchored to the terrain below.
            int flightGroundY = context.computeOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null || mc.level == null) {
                    return 64;
                }
                int px = mc.player.getBlockX();
                int pz = mc.player.getBlockZ();
                int surfY = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                double flyY = surfY + 55.0;
                server.execute(() -> {
                    var players = server.getPlayerList().getPlayers();
                    if (!players.isEmpty()) {
                        var serverPlayer = players.getFirst();
                        serverPlayer.setGameMode(GameType.CREATIVE);
                        serverPlayer.getAbilities().mayfly = true;
                        serverPlayer.getAbilities().flying = true;
                        serverPlayer.onUpdateAbilities();
                        serverPlayer.teleportTo(
                            serverPlayer.level(),
                            px + 0.5,
                            flyY,
                            pz + 0.5,
                            Set.of(),
                            serverPlayer.getYRot(),
                            25f,
                            true
                        );
                    }
                });
                return surfY;
            });
            context.waitFor(mc -> mc.player != null && mc.player.getY() >= flightGroundY + 40.0, 120);
            context.waitTicks(20);
            double minimapAnchor = context.computeOnClient(mc -> WorldMapRenderer.get().lastMinimapAnchorY());
            double flightPlayerY = context.computeOnClient(mc -> mc.player != null ? mc.player.getY() : 0.0);
            LOGGER.info(
                "Creative flight minimap check: playerY={}, groundY={}, minimapAnchorY={}",
                flightPlayerY,
                flightGroundY,
                minimapAnchor
            );
            if (Math.abs(minimapAnchor - flightGroundY) > 16.0) {
                throw new AssertionError(
                    "Minimap medallion drifted off ground during Creative flight: playerY="
                        + flightPlayerY + ", groundY=" + flightGroundY + ", anchorY=" + minimapAnchor
                );
            }
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_11_creative_flight_hud_minimap"));

            context.getInput().pressKey(InputConstants.KEY_M);
            context.waitForScreen(RodelWorldMapScreen.class);
            context.waitTicks(24);
            double fsFocusY = context.computeOnClient(mc -> WorldMapRenderer.get().lastFullscreenFocusY());
            LOGGER.info(
                "Creative flight fullscreen map check: playerY={}, groundY={}, fullscreenFocusY={}",
                flightPlayerY,
                flightGroundY,
                fsFocusY
            );
            if (Math.abs(fsFocusY - flightGroundY) > 16.0) {
                throw new AssertionError(
                    "Fullscreen WorldMap focus drifted into sky during Creative flight: playerY="
                        + flightPlayerY + ", groundY=" + flightGroundY + ", focusY=" + fsFocusY
                );
            }
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_12_creative_flight_worldmap_diorama"));

            // Also verify toggling Cutaway while flying high still renders terrain below cleanly.
            context.runOnClient(mc -> {
                if (mc.gui.screen() instanceof RodelWorldMapScreen wm && wm.state() != null) {
                    wm.state().setLayerMode(WorldMapState.LayerMode.CUTAWAY);
                }
            });
            context.waitTicks(20);
            LOGGER.info("Captured: {}", context.takeScreenshot("wm_13_creative_flight_worldmap_cutaway"));

            context.getInput().pressKey(InputConstants.KEY_M);
            context.waitFor(mc -> mc.gui.screen() == null, 60);
            context.waitTicks(6);
        }
        LOGGER.info("Standalone Rodel WorldMap Vulkan 1.4 E2E verification passed!");
    }
}

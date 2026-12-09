package io.github.richasy.hearthharvest.nativetest;

import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlock;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlockEntity;
import io.github.richasy.hearthharvest.content.agriculture.CornCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.FruitTreeLeavesBlock;
import io.github.richasy.hearthharvest.content.agriculture.PerennialBushCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.PlanterBoxBlock;
import io.github.richasy.hearthharvest.content.agriculture.ScarecrowBlock;
import io.github.richasy.hearthharvest.content.agriculture.WoodenTrellisBlock;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.CheeseWheelBlock;
import io.github.richasy.hearthharvest.content.culinary.PieBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.integration.ChefVillagerIntegration;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Automated HUD-less 1600x1000 shader photoshoot harness for Phase 3 website documentation screenshots.
 * Activated strictly when {@code -Dhearthharvest.photo.dir=<path>} is supplied.
 */
final class Phase3PhotoShooter {
    private static final int MAX_TICKS = 2400;
    private volatile BlockPos homeOrigin = new BlockPos(0, -60, 0);
    private volatile BlockPos banqOrigin = new BlockPos(128, -60, 0);

    private enum Stage {
        WAIT_TITLE,
        CREATING_WORLD,
        WAIT_WORLD,
        BUILD_SCENES,
        WAIT_HOME_SETTLE,
        SNAP_HOME,
        MOVE_BANQ,
        WAIT_BANQ_SETTLE,
        SNAP_BANQ,
        DONE
    }

    private Stage stage = Stage.WAIT_TITLE;
    private int ticks;
    private int settle;
    private final AtomicBoolean built = new AtomicBoolean(false);
    private final AtomicBoolean moved = new AtomicBoolean(false);

    void register(Path outDir) {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc, outDir));
    }

    private static void hideHudAndToasts(Minecraft mc) {
        if (!mc.gui.hud.isHidden()) {
            mc.gui.hud.toggle();
        }
        mc.gui.toastManager().clear();
    }

    private void tick(Minecraft mc, Path outDir) {
        if (stage == Stage.DONE) {
            return;
        }
        ticks++;
        if (ticks > MAX_TICKS) {
            stage = Stage.DONE;
            mc.execute(mc::stop);
            return;
        }
        try {
            switch (stage) {
                case WAIT_TITLE -> {
                    if (mc.gui.screen() instanceof TitleScreen) {
                        mc.options.pauseOnLostFocus = false;
                        hideHudAndToasts(mc);
                        mc.options.fov().set(65);
                        mc.options.renderDistance().set(12);
                        mc.getWindow().setWindowed(1600, 1000);
                        LevelSettings settings = new LevelSettings(
                            "hh_phase3_photo",
                            GameType.CREATIVE,
                            new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                            true,
                            WorldDataConfiguration.DEFAULT
                        );
                        stage = Stage.CREATING_WORLD;
                        mc.createWorldOpenFlows().createFreshLevel(
                            "hh_phase3_photo_" + System.currentTimeMillis(),
                            settings,
                            WorldOptions.testWorldWithRandomSeed(),
                            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET)
                                .getOrThrow(WorldPresets.FLAT)
                                .value()
                                .createWorldDimensions(),
                            null
                        );
                    }
                }
                case CREATING_WORLD -> {
                    if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) {
                        stage = Stage.WAIT_WORLD;
                    }
                }
                case WAIT_WORLD -> {
                    IntegratedServer server = mc.getSingleplayerServer();
                    if (server != null && !server.getPlayerList().getPlayers().isEmpty() && mc.gui.screen() == null) {
                        stage = Stage.BUILD_SCENES;
                        buildBothScenes(server);
                    }
                }
                case BUILD_SCENES -> {
                    if (built.get() && mc.player != null) {
                        hideHudAndToasts(mc);
                        lockCamera(mc, 175.0F, 21.0F);
                        settle = 0;
                        stage = Stage.WAIT_HOME_SETTLE;
                    }
                }
                case WAIT_HOME_SETTLE -> {
                    hideHudAndToasts(mc);
                    lockCamera(mc, 175.0F, 21.0F);
                    settle++;
                    if (settle >= 95) {
                        stage = Stage.SNAP_HOME;
                        Files.createDirectories(outDir);
                        File root = outDir.toFile();
                        Screenshot.grab(root, "phase3-homestead.png", mc.gameRenderer.mainRenderTarget(), 1, msg ->
                            mc.execute(() -> {
                                stage = Stage.MOVE_BANQ;
                                moveToBanquet(mc.getSingleplayerServer());
                            })
                        );
                    }
                }
                case MOVE_BANQ -> {
                    if (moved.get() && mc.player != null) {
                        hideHudAndToasts(mc);
                        lockCamera(mc, 180.0F, 15.0F);
                        settle = 0;
                        stage = Stage.WAIT_BANQ_SETTLE;
                    }
                }
                case WAIT_BANQ_SETTLE -> {
                    hideHudAndToasts(mc);
                    lockCamera(mc, 180.0F, 15.0F);
                    settle++;
                    if (settle >= 95) {
                        stage = Stage.SNAP_BANQ;
                        File root = outDir.toFile();
                        Screenshot.grab(root, "phase3-banquet.png", mc.gameRenderer.mainRenderTarget(), 1, msg ->
                            mc.execute(() -> {
                                stage = Stage.DONE;
                                mc.stop();
                            })
                        );
                    }
                }
                case SNAP_HOME, SNAP_BANQ, DONE -> {}
            }
        } catch (Throwable t) {
            t.printStackTrace();
            stage = Stage.DONE;
            mc.execute(mc::stop);
        }
    }

    private static void lockCamera(Minecraft mc, float yaw, float pitch) {
        if (mc.player != null) {
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.player.yHeadRot = yaw;
            mc.player.yBodyRot = yaw;
            mc.player.setDeltaMovement(0, 0, 0);
        }
    }

    private void buildBothScenes(IntegratedServer server) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            int surfaceY = Math.max(level.getMinY() + 3, level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0));
            homeOrigin = new BlockPos(0, surfaceY, 0);
            banqOrigin = new BlockPos(128, surfaceY, 0);

            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "gamerule doWeatherCycle false");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1500");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");

            buildHomestead(level, homeOrigin);
            buildBanquetPavilion(level, banqOrigin);

            player.getInventory().clearContent();
            player.removeAllEffects();
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(homeOrigin.getX() - 1.0, homeOrigin.getY() + 4.5, homeOrigin.getZ() + 11.8);
            player.setYRot(175.0F);
            player.setXRot(21.0F);
            built.set(true);
        });
    }

    private void moveToBanquet(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1400");
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(banqOrigin.getX() + 0.5, banqOrigin.getY() + 2.35, banqOrigin.getZ() + 5.85);
            player.setYRot(180.0F);
            player.setXRot(15.0F);
            moved.set(true);
        });
    }

    private static void buildScenicBackdrop(ServerLevel level, BlockPos o, int lakeStartZ, int lakeEndZ, int halfWidth) {
        for (int x = -halfWidth; x <= halfWidth; x++) {
            for (int z = lakeEndZ - 20; z <= 18; z++) {
                int shoreWave = (int) Math.round(Math.sin(x * 0.14) * 2.5 + Math.cos(x * 0.07) * 1.5);
                int sideCurve = (int) Math.round(Math.pow(Math.abs(x) / (double) halfWidth, 2.2) * 16.0);
                int farShore = lakeEndZ + shoreWave + sideCurve;
                boolean lake = z <= lakeStartZ && z >= farShore;
                for (int y = 0; y <= 16; y++) {
                    level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                if (lake) {
                    level.setBlock(o.offset(x, -3, z), Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(o.offset(x, -2, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(o.offset(x, -1, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                } else {
                    level.setBlock(o.offset(x, -2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    if (z < farShore) {
                        int dist = farShore - z;
                        int ridge = (int) Math.round(Math.sin(x * 0.09 + 0.7) * 2.2 + Math.cos(x * 0.17) * 1.3);
                        int hill = Math.max(1, Math.min(8, (dist / 2) + ridge));
                        for (int hy = 0; hy < hill; hy++) {
                            level.setBlock(o.offset(x, hy, z), (hy == hill - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }
        int x = -halfWidth + 5;
        int idx = 0;
        while (x <= halfWidth - 5) {
            int shoreWave = (int) Math.round(Math.sin(x * 0.14) * 2.5 + Math.cos(x * 0.07) * 1.5);
            int sideCurve = (int) Math.round(Math.pow(Math.abs(x) / (double) halfWidth, 2.2) * 16.0);
            int farShore = lakeEndZ + shoreWave + sideCurve;
            int depthOffset = 3 + ((idx * 5 + 2) % 11);
            int tz = farShore - depthOffset;
            int ridge = (int) Math.round(Math.sin(x * 0.09 + 0.7) * 2.2 + Math.cos(x * 0.17) * 1.3);
            int hill = Math.max(1, Math.min(8, (depthOffset / 2) + ridge));
            Block leaves = (idx % 5 == 0) ? HearthBlocks.LEMON_LEAVES : ((idx % 5 == 2) ? HearthBlocks.PEACH_LEAVES : Blocks.OAK_LEAVES);
            int trunk = 3 + (idx % 3);
            placeFruitTree(level, o.offset(x, hill, tz), leaves, trunk);
            x += 5 + ((idx * 3) % 5);
            idx++;
        }
    }

    private static void buildHomestead(ServerLevel level, BlockPos o) {
        buildScenicBackdrop(level, o, -10, -44, 72);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (Math.abs(x) == 5 || Math.abs(z) == 5) {
                    level.setBlock(o.offset(x, -1, z), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (x == 0 && z == 0) {
                    level.setBlock(o.offset(0, -1, 0), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(o.offset(0, 0, 0), HearthBlocks.COPPER_SPRINKLER.defaultBlockState().setValue(CopperSprinklerBlock.ACTIVE, true), Block.UPDATE_ALL);
                } else {
                    level.setBlock(o.offset(x, -1, z), HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7), Block.UPDATE_ALL);
                }
            }
        }
        CopperSprinklerBlockEntity.hydrateFarmland(level, o, 4);

        for (int x = -4; x <= -1; x++) {
            for (int z = -4; z <= -1; z++) {
                Block crop = (x <= -3) ? HearthBlocks.SOYBEAN_CROP : HearthBlocks.BELL_PEPPER_CROP;
                level.setBlock(o.offset(x, 0, z), crop.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
            }
            for (int z = 1; z <= 4; z++) {
                Block crop = (x <= -3) ? HearthBlocks.CUCUMBER_CROP : HearthBlocks.SWEET_POTATO_CROP;
                level.setBlock(o.offset(x, 0, z), crop.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
            }
        }
        for (int x = 1; x <= 4; x++) {
            for (int z = -4; z <= -1; z++) {
                level.setBlock(o.offset(x, 0, z), HearthBlocks.CORN_CROP.defaultBlockState().setValue(CornCropBlock.HALF, DoubleBlockHalf.LOWER).setValue(CornCropBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(o.offset(x, 1, z), HearthBlocks.CORN_CROP.defaultBlockState().setValue(CornCropBlock.HALF, DoubleBlockHalf.UPPER).setValue(CornCropBlock.AGE, 3), Block.UPDATE_ALL);
            }
            for (int z = 1; z <= 4; z++) {
                Block crop = (x >= 3) ? HearthBlocks.GARLIC_CROP : HearthBlocks.BELL_PEPPER_CROP;
                level.setBlock(o.offset(x, 0, z), crop.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
            }
        }
        for (int i = -4; i <= 4; i++) {
            if (i != 0) {
                level.setBlock(o.offset(0, -1, i), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(o.offset(i, -1, 0), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (int y = 0; y <= 2; y++) {
            level.setBlock(o.offset(-3, y, -6), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.POST)
                .setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.GRAPES)
                .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
            level.setBlock(o.offset(3, y, -6), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.POST)
                .setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.TOMATO)
                .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
        }
        for (int x = -3; x <= 3; x++) {
            WoodenTrellisBlock.TrellisVine vine = (x == 0)
                ? WoodenTrellisBlock.TrellisVine.GLOW_BERRIES
                : (x < 0 ? WoodenTrellisBlock.TrellisVine.GRAPES : WoodenTrellisBlock.TrellisVine.TOMATO);
            level.setBlock(o.offset(x, 3, -6), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.CANOPY)
                .setValue(WoodenTrellisBlock.VINE, vine)
                .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
        }

        for (int z = -2; z <= 3; z++) {
            level.setBlock(o.offset(-7, 0, z), HearthBlocks.PLANTER_BOX.defaultBlockState()
                .setValue(PlanterBoxBlock.NORTH, z > -2)
                .setValue(PlanterBoxBlock.SOUTH, z < 3), Block.UPDATE_ALL);
            if (z <= -1) {
                level.setBlock(o.offset(-7, 1, z), HearthBlocks.STRAWBERRY_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);
            } else if (z <= 1) {
                level.setBlock(o.offset(-7, 1, z), HearthBlocks.COFFEE_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);
            } else {
                level.setBlock(o.offset(-7, 1, z), Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7), Block.UPDATE_ALL);
            }
        }

        level.setBlock(o.offset(6, 0, 0), HearthBlocks.SCARECROW.defaultBlockState()
            .setValue(ScarecrowBlock.FACING, Direction.WEST)
            .setValue(ScarecrowBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        level.setBlock(o.offset(6, 1, 0), HearthBlocks.SCARECROW.defaultBlockState()
            .setValue(ScarecrowBlock.FACING, Direction.WEST)
            .setValue(ScarecrowBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);

        for (int x : new int[]{-6, -5, 5, 6}) {
            level.setBlock(o.offset(x, 0, 5), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(o.offset(-5, 0, -5), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-5, 1, -5), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(5, 0, -5), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(5, 1, -5), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);

        level.setBlock(o.offset(-7, 0, 5), HearthBlocks.STRAWBERRY_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-6, 0, 6), HearthBlocks.LEMON_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-7, 1, 5), HearthBlocks.COFFEE_BEAN_BAG.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(7, 0, 4), HearthBlocks.CORN_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(7, 0, 5), HearthBlocks.GRAPE_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(7, 1, 5), HearthBlocks.PEACH_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(6, 0, 6), HearthBlocks.SOYBEAN_BAG.defaultBlockState(), Block.UPDATE_ALL);

        for (int x = -2; x <= 2; x++) {
            for (int z = -12; z <= -9; z++) {
                level.setBlock(o.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(o.offset(-2, 0, -12), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-2, 1, -12), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(2, 0, -12), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(2, 1, -12), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(1, 0, -11), HearthBlocks.LEMON_CRATE.defaultBlockState(), Block.UPDATE_ALL);

        placeFruitTree(level, o.offset(-9, 0, -6), HearthBlocks.LEMON_LEAVES, 3);
        placeFruitTree(level, o.offset(9, 0, -6), HearthBlocks.PEACH_LEAVES, 3);
        placeFruitTree(level, o.offset(14, 0, -1), HearthBlocks.LEMON_LEAVES, 4);

        for (int x = -18; x <= 18; x++) {
            for (int z = -8; z <= 12; z++) {
                if (Math.abs(x) <= 8 && z >= -7 && z <= 7) continue;
                BlockPos p = o.offset(x, 0, z);
                if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
                    int h = Math.abs(x * 31 + z * 17) % 13;
                    if (h < 4) {
                        level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_ALL);
                    } else if (h == 5) {
                        level.setBlock(p, Blocks.DANDELION.defaultBlockState(), Block.UPDATE_ALL);
                    } else if (h == 8) {
                        level.setBlock(p, Blocks.OXEYE_DAISY.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static void buildBanquetPavilion(ServerLevel level, BlockPos o) {
        buildScenicBackdrop(level, o, -6, -42, 64);
        for (int x = -7; x <= 7; x++) {
            for (int z = -4; z <= 6; z++) {
                boolean tatami = Math.abs(x) <= 4 && z >= -1 && z <= 3;
                level.setBlock(o.offset(x, -1, z), (tatami ? HearthBlocks.TATAMI : Blocks.OAK_PLANKS).defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int[] col : new int[][]{{-6, -4}, {-2, -4}, {2, -4}, {6, -4}, {-6, 0}, {6, 0}, {-6, 4}, {6, 4}}) {
            for (int y = 0; y <= 4; y++) {
                level.setBlock(o.offset(col[0], y, col[1]), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int x = -7; x <= 7; x++) {
            for (int z = -5; z <= 5; z++) {
                boolean beam = z == -4 || z == -2 || z == 4 || x == -6 || x == 6;
                level.setBlock(o.offset(x, 5, z), (beam ? Blocks.OAK_PLANKS : Blocks.OAK_SLAB).defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int x : new int[]{-5, 5}) {
            level.setBlock(o.offset(x, 4, -2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_ALL);
        }
        for (int x : new int[]{-4, 4}) {
            level.setBlock(o.offset(x, 4, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_ALL);
        }
        placeCeilingSign(level, o.offset(-3, 4, -2), CanvasSignColor.RED, "丰收果园宴", "麻婆豆腐", DyeColor.WHITE, true);
        placeCeilingSign(level, o.offset(0, 4, -2), CanvasSignColor.YELLOW, "鲜果甜品坊", "草莓奶油派", DyeColor.BLACK, false);
        placeCeilingSign(level, o.offset(3, 4, -2), CanvasSignColor.GREEN, "田园佳酿吧", "桃桃乌龙茶", DyeColor.WHITE, true);

        level.setBlock(o.offset(-5, 0, -3), HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-4, 0, -3), HearthBlocks.SPRUCE_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-4, 1, -3), HearthBlocks.FLAXEN_CHEESE_WHEEL.defaultBlockState().setValue(CheeseWheelBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-3, 0, -3), HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
        level.setBlock(o.offset(-3, 1, -3), HearthBlocks.COOKING_POT.defaultBlockState().setValue(CookingPotBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-1, 0, -3), HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
        level.setBlock(o.offset(-1, 1, -3), HearthBlocks.SKILLET.defaultBlockState().setValue(SkilletBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(0, 0, -3), HearthBlocks.NETHER_STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
        level.setBlock(o.offset(0, 1, -3), HearthBlocks.KETTLE.defaultBlockState().setValue(KettleBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(1, 0, -3), HearthBlocks.OAK_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(3, 0, -3), HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(4, 0, -3), HearthBlocks.LEMON_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(5, 0, -3), HearthBlocks.PEACH_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(5, 1, -3), HearthBlocks.GRAPE_CRATE.defaultBlockState(), Block.UPDATE_ALL);

        Villager chef = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (chef != null) {
            chef.setNoAi(true);
            chef.snapTo(o.getX() - 4.3, o.getY(), o.getZ() - 1.4, -18.0F, 0.0F);
            chef.setVillagerData(chef.getVillagerData().withProfession(level.registryAccess(), ChefVillagerIntegration.CHEF_PROFESSION_KEY));
            level.addFreshEntity(chef);
        }

        Block[] baseRow = {
            HearthBlocks.STRAWBERRY_CRATE,
            HearthBlocks.SWEET_POTATO_CRATE,
            HearthBlocks.OAK_CABINET,
            HearthBlocks.OAK_CABINET,
            HearthBlocks.OAK_CABINET,
            HearthBlocks.OAK_CABINET,
            HearthBlocks.OAK_CABINET,
            HearthBlocks.GRAPE_CRATE,
            HearthBlocks.CORN_CRATE
        };
        for (int i = 0; i < baseRow.length; i++) {
            Block b = baseRow[i];
            var st = b.defaultBlockState();
            if (b instanceof CabinetBlock) {
                st = st.setValue(CabinetBlock.FACING, Direction.SOUTH);
            }
            level.setBlock(o.offset(-4 + i, 0, 1), st, Block.UPDATE_ALL);
        }
        level.setBlock(o.offset(-4, 1, 1), HearthBlocks.STRAWBERRY_CREAM_PIE.defaultBlockState().setValue(PieBlock.BITES, 1), Block.UPDATE_ALL);
        level.setBlock(o.offset(-3, 1, 1), HearthBlocks.SWEET_POTATO_PIE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-2, 1, 1), HearthBlocks.ORCHARD_HARVEST_FEAST_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        placeDish(level, o.offset(-1, 1, 1), PlatingForm.BOWL, new ItemStack(HearthItems.MAPO_TOFU), 1);
        placeDish(level, o.offset(0, 1, 1), PlatingForm.PLATE, new ItemStack(HearthItems.TERIYAKI_TOFU_RICE), 1);
        placeDish(level, o.offset(1, 1, 1), PlatingForm.HANDHELD, new ItemStack(HearthItems.CORN_TACO), 2);
        placeDish(level, o.offset(2, 1, 1), PlatingForm.BOTTLE, new ItemStack(HearthItems.RED_WINE), 2);
        placeDish(level, o.offset(3, 1, 1), PlatingForm.BOTTLE, new ItemStack(HearthItems.PEACH_OOLONG_TEA), 2);
        placeDish(level, o.offset(4, 1, 1), PlatingForm.CUP, new ItemStack(HearthItems.WARM_SOY_MILK), 2);

        level.setBlock(o.offset(-6, 0, 0), HearthBlocks.SOYBEAN_BAG.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-6, 0, 1), HearthBlocks.COFFEE_BEAN_BAG.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(6, 0, 0), HearthBlocks.GARLIC_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(6, 0, 1), HearthBlocks.BELL_PEPPER_CRATE.defaultBlockState(), Block.UPDATE_ALL);
        placeFruitTree(level, o.offset(-10, 0, -3), HearthBlocks.LEMON_LEAVES, 3);
        placeFruitTree(level, o.offset(10, 0, -3), HearthBlocks.PEACH_LEAVES, 3);
    }

    private static void placeCeilingSign(ServerLevel level, BlockPos pos, CanvasSignColor color, String line1, String line2, DyeColor ink, boolean glowing) {
        level.setBlock(pos, HearthBlocks.HANGING_CANVAS_SIGNS.get(color).defaultBlockState()
            .setValue(CeilingHangingSignBlock.ROTATION, 0)
            .setValue(CeilingHangingSignBlock.ATTACHED, false), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof HangingCanvasSignBlockEntity be) {
            be.updateText(t -> makeText(line1, line2, ink, glowing), SignTextSlot.FRONT);
        }
    }

    private static void placeFruitTree(ServerLevel level, BlockPos base, Block leavesBlock, int trunkHeight) {
        for (int y = 0; y <= trunkHeight; y++) {
            level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = trunkHeight - 1; dy <= trunkHeight + 1; dy++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if (dy == trunkHeight + 1 && (Math.abs(dx) > 1 || Math.abs(dz) > 1)) continue;
                    BlockPos p = base.offset(dx, dy, dz);
                    if (level.getBlockState(p).isAir()) {
                        var st = leavesBlock.defaultBlockState();
                        if (st.hasProperty(FruitTreeLeavesBlock.STAGE)) {
                            int stage = Math.abs(dx * 3 + dz * 5 + dy) % 3;
                            st = st.setValue(FruitTreeLeavesBlock.STAGE, stage);
                        }
                        level.setBlock(p, st, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static void placeDish(ServerLevel level, BlockPos pos, PlatingForm form, ItemStack stack, int count) {
        level.setBlock(
            pos,
            HearthBlocks.PLATED_DISH.defaultBlockState()
                .setValue(PlatedDishBlock.FACING, Direction.SOUTH)
                .setValue(PlatedDishBlock.FORM, form),
            Block.UPDATE_ALL
        );
        if (level.getBlockEntity(pos) instanceof PlatedDishBlockEntity dish) {
            dish.setInitialFood(stack.copyWithCount(1));
            for (int i = 1; i < count; i++) {
                dish.tryAddMatchingPortion(stack.copyWithCount(1), false);
            }
        }
    }

    private static SignText makeText(String line1, String line2, DyeColor ink, boolean glowing) {
        List<Component> lines = List.of(Component.empty(), Component.literal(line1), Component.literal(line2), Component.empty());
        return new SignText(lines, lines, ink, glowing);
    }
}


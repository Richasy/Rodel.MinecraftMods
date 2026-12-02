package io.github.richasy.hearthharvest.nativetest;

import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.client.screen.AnglerJournalScreen;
import io.github.richasy.hearthharvest.client.screen.CookingPotScreen;
import io.github.richasy.hearthharvest.client.screen.CrabTrapScreen;
import io.github.richasy.hearthharvest.client.screen.KegScreen;
import io.github.richasy.hearthharvest.client.screen.KettleScreen;
import io.github.richasy.hearthharvest.client.screen.PondCoreScreen;
import io.github.richasy.hearthharvest.client.screen.TackleBoxScreen;
import io.github.richasy.hearthharvest.client.screen.TasteJournalScreen;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageBlock;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.AquariumTankBlock;
import io.github.richasy.hearthharvest.content.aquaculture.AquariumTankBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlock;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlock;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreBlock;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.SunkenCrateBlock;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlock;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlockEntity;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import io.github.richasy.hearthharvest.content.fishing.FishingShoalManager;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KegBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlockEntity;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Automated 1600x1000 shader + Chinese gameplay photoshoot harness for v0.5.0
 * ("Fishing, Aquaculture & Private Fishery") website documentation screenshots.
 * Activated strictly when {@code -Dhearthharvest.v05photo.dir=<path>} is supplied.
 */
final class V05PhotoShooter {
    private static final int MAX_TICKS = 3600;
    private volatile BlockPos fisheryOrigin = new BlockPos(0, -60, 0);
    private volatile BlockPos galleryOrigin = new BlockPos(128, -60, 0);
    private volatile BlockPos tackleBoxPos = new BlockPos(-5, -60, -2);
    private volatile BlockPos coldPondPos = new BlockPos(-5, -61, 1);
    private volatile BlockPos potPos = new BlockPos(-2, -59, -4);
    private volatile BlockPos kegPos = new BlockPos(-1, -60, -4);
    private volatile BlockPos kettlePos = new BlockPos(0, -59, -4);
    private volatile BlockPos crabTrapPos = new BlockPos(2, -61, -8);
    private final boolean allGuisMode = Boolean.parseBoolean(System.getProperty("hearthharvest.v05photo.allGuis", "false"));

    private enum Stage {
        WAIT_TITLE,
        CREATING_WORLD,
        WAIT_WORLD,
        BUILD_SCENES,
        WAIT_FISHERY_SETTLE,
        SNAP_FISHERY,
        MOVE_GALLERY,
        WAIT_GALLERY_SETTLE,
        SNAP_GALLERY,
        MOVE_PIER_FOR_GUIS,
        WAIT_PIER_SETTLE,
        OPEN_TACKLE_GUI,
        WAIT_TACKLE_GUI,
        SNAP_TACKLE_GUI,
        OPEN_POND_GUI,
        WAIT_POND_GUI,
        SNAP_POND_GUI,
        OPEN_JOURNAL_GUI,
        WAIT_JOURNAL_GUI,
        SNAP_JOURNAL_GUI,
        OPEN_TASTE_GUI,
        WAIT_TASTE_GUI,
        SNAP_TASTE_GUI,
        OPEN_POT_GUI,
        WAIT_POT_GUI,
        SNAP_POT_GUI,
        OPEN_KEG_GUI,
        WAIT_KEG_GUI,
        SNAP_KEG_GUI,
        OPEN_KETTLE_GUI,
        WAIT_KETTLE_GUI,
        SNAP_KETTLE_GUI,
        OPEN_CRAB_GUI,
        WAIT_CRAB_GUI,
        SNAP_CRAB_GUI,
        SETUP_FISHING_HUD,
        WAIT_FISHING_HUD,
        SNAP_FISHING_HUD,
        DONE
    }

    private Stage stage = Stage.WAIT_TITLE;
    private int ticks;
    private int settle;
    private final AtomicBoolean built = new AtomicBoolean(false);
    private final AtomicBoolean galleryReady = new AtomicBoolean(false);
    private final AtomicBoolean pierReady = new AtomicBoolean(false);
    private final AtomicBoolean hudReady = new AtomicBoolean(false);
    private final AtomicBoolean tackleOpened = new AtomicBoolean(false);
    private final AtomicBoolean pondOpened = new AtomicBoolean(false);
    private final AtomicBoolean potOpened = new AtomicBoolean(false);
    private final AtomicBoolean kegOpened = new AtomicBoolean(false);
    private final AtomicBoolean kettleOpened = new AtomicBoolean(false);
    private final AtomicBoolean crabOpened = new AtomicBoolean(false);

    void register(Path outDir) {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc, outDir));
    }

    private static void setHudHidden(Minecraft mc, boolean hidden) {
        if (mc.gui.hud.isHidden() != hidden) {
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
            writeStatus(outDir, "timeout at stage " + stage);
            stage = Stage.DONE;
            mc.execute(mc::stop);
            return;
        }
        try {
            switch (stage) {
                case WAIT_TITLE -> {
                    if (mc.gui.screen() instanceof TitleScreen) {
                        mc.options.pauseOnLostFocus = false;
                        mc.options.fov().set(65);
                        mc.options.renderDistance().set(12);
                        mc.options.guiScale().set(3);
                        mc.getWindow().setWindowed(1600, 1000);
                        setHudHidden(mc, true);
                        LevelSettings settings = new LevelSettings(
                            "hh_v05_photo",
                            GameType.CREATIVE,
                            new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                            true,
                            WorldDataConfiguration.DEFAULT
                        );
                        stage = Stage.CREATING_WORLD;
                        mc.createWorldOpenFlows().createFreshLevel(
                            "hh_v05_photo_" + System.currentTimeMillis(),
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
                        buildAllScenes(server);
                    }
                }
                case BUILD_SCENES -> {
                    if (built.get() && mc.player != null) {
                        if (allGuisMode) {
                            stage = Stage.MOVE_PIER_FOR_GUIS;
                            moveToPierForGuis(mc.getSingleplayerServer());
                        } else {
                            setHudHidden(mc, true);
                            lockCamera(mc, 174.0F, 22.0F);
                            settle = 0;
                            stage = Stage.WAIT_FISHERY_SETTLE;
                        }
                    }
                }
                case WAIT_FISHERY_SETTLE -> {
                    setHudHidden(mc, true);
                    lockCamera(mc, 174.0F, 22.0F);
                    settle++;
                    if (settle >= 95) {
                        stage = Stage.SNAP_FISHERY;
                        Files.createDirectories(outDir);
                        grabScreenshot(mc, outDir, "v05-harbor-fishery.png", () -> {
                            stage = Stage.MOVE_GALLERY;
                            moveToGallery(mc.getSingleplayerServer());
                        });
                    }
                }
                case MOVE_GALLERY -> {
                    if (galleryReady.get() && mc.player != null) {
                        setHudHidden(mc, true);
                        lockCamera(mc, 180.0F, 13.0F);
                        settle = 0;
                        stage = Stage.WAIT_GALLERY_SETTLE;
                    }
                }
                case WAIT_GALLERY_SETTLE -> {
                    setHudHidden(mc, true);
                    lockCamera(mc, 180.0F, 13.0F);
                    settle++;
                    if (settle >= 95) {
                        stage = Stage.SNAP_GALLERY;
                        grabScreenshot(mc, outDir, "v05-aquarium-gallery.png", () -> {
                            stage = Stage.MOVE_PIER_FOR_GUIS;
                            moveToPierForGuis(mc.getSingleplayerServer());
                        });
                    }
                }
                case MOVE_PIER_FOR_GUIS -> {
                    if (pierReady.get() && mc.player != null) {
                        setHudHidden(mc, false);
                        lockCamera(mc, 180.0F, 18.0F);
                        settle = 0;
                        stage = Stage.WAIT_PIER_SETTLE;
                    }
                }
                case WAIT_PIER_SETTLE -> {
                    setHudHidden(mc, false);
                    lockCamera(mc, 180.0F, 18.0F);
                    settle++;
                    if (settle >= 30) {
                        stage = Stage.OPEN_TACKLE_GUI;
                        openTackleBoxOnServer(mc.getSingleplayerServer());
                    }
                }
                case OPEN_TACKLE_GUI -> {
                    if (tackleOpened.get() && mc.gui.screen() instanceof TackleBoxScreen) {
                        mc.gui.toastManager().clear();
                        settle = 0;
                        stage = Stage.WAIT_TACKLE_GUI;
                    }
                }
                case WAIT_TACKLE_GUI -> {
                    mc.gui.toastManager().clear();
                    settle++;
                    if (settle >= 18) {
                        stage = Stage.SNAP_TACKLE_GUI;
                        grabScreenshot(mc, outDir, "v05-tackle-box-gui.png", () -> {
                            if (mc.gui.screen() != null) {
                                mc.gui.screen().onClose();
                            }
                            stage = Stage.OPEN_POND_GUI;
                            openPondCoreOnServer(mc.getSingleplayerServer());
                        });
                    }
                }
                case OPEN_POND_GUI -> {
                    if (pondOpened.get() && mc.gui.screen() instanceof PondCoreScreen) {
                        mc.gui.toastManager().clear();
                        settle = 0;
                        stage = Stage.WAIT_POND_GUI;
                    }
                }
                case WAIT_POND_GUI -> {
                    mc.gui.toastManager().clear();
                    settle++;
                    if (settle >= 18) {
                        stage = Stage.SNAP_POND_GUI;
                        grabScreenshot(mc, outDir, "v05-pond-core-gui.png", () -> {
                            if (mc.gui.screen() != null) {
                                mc.gui.screen().onClose();
                            }
                            stage = Stage.OPEN_JOURNAL_GUI;
                            settle = 0;
                        });
                    }
                }
                case OPEN_JOURNAL_GUI -> {
                    settle++;
                    if (settle >= 8 && mc.player != null) {
                        mc.gui.toastManager().clear();
                        mc.gui.setScreen(new AnglerJournalScreen(mc.player));
                        settle = 0;
                        stage = Stage.WAIT_JOURNAL_GUI;
                    }
                }
                case WAIT_JOURNAL_GUI -> {
                    mc.gui.toastManager().clear();
                    if (mc.gui.screen() instanceof AnglerJournalScreen) {
                        settle++;
                        if (settle >= 18) {
                            stage = Stage.SNAP_JOURNAL_GUI;
                            grabScreenshot(mc, outDir, "v05-angler-journal-gui.png", () -> {
                                if (mc.gui.screen() != null) {
                                    mc.gui.screen().onClose();
                                }
                                if (allGuisMode) {
                                    settle = 0;
                                    stage = Stage.OPEN_TASTE_GUI;
                                } else {
                                    stage = Stage.SETUP_FISHING_HUD;
                                    setupFishingActionShot(mc.getSingleplayerServer());
                                }
                            });
                        }
                    }
                }
                case OPEN_TASTE_GUI -> {
                    settle++;
                    if (settle >= 8 && mc.player != null) {
                        mc.gui.toastManager().clear();
                        mc.gui.setScreen(new TasteJournalScreen(mc.player));
                        settle = 0;
                        stage = Stage.WAIT_TASTE_GUI;
                    }
                }
                case WAIT_TASTE_GUI -> {
                    mc.gui.toastManager().clear();
                    if (mc.gui.screen() instanceof TasteJournalScreen) {
                        settle++;
                        if (settle >= 18) {
                            stage = Stage.SNAP_TASTE_GUI;
                            grabScreenshot(mc, outDir, "taste-journal-gui.png", () -> {
                                if (mc.gui.screen() != null) {
                                    mc.gui.screen().onClose();
                                }
                                stage = Stage.OPEN_POT_GUI;
                                openExtraWorkstationOnServer(mc.getSingleplayerServer(), "pot");
                            });
                        }
                    }
                }
                case OPEN_POT_GUI -> {
                    if (potOpened.get() && mc.gui.screen() instanceof CookingPotScreen potScreen) {
                        mc.gui.toastManager().clear();
                        if (!potScreen.isRecipeGuideOpen()) {
                            potScreen.toggleRecipeGuide();
                        }
                        settle = 0;
                        stage = Stage.WAIT_POT_GUI;
                    }
                }
                case WAIT_POT_GUI -> {
                    mc.gui.toastManager().clear();
                    if (mc.gui.screen() instanceof CookingPotScreen) {
                        settle++;
                        if (settle >= 20) {
                            stage = Stage.SNAP_POT_GUI;
                            grabScreenshot(mc, outDir, "zh-cooking-pot-gui.png", () -> {
                                if (mc.gui.screen() != null) {
                                    mc.gui.screen().onClose();
                                }
                                stage = Stage.OPEN_KEG_GUI;
                                openExtraWorkstationOnServer(mc.getSingleplayerServer(), "keg");
                            });
                        }
                    }
                }
                case OPEN_KEG_GUI -> {
                    if (kegOpened.get() && mc.gui.screen() instanceof KegScreen) {
                        mc.gui.toastManager().clear();
                        settle = 0;
                        stage = Stage.WAIT_KEG_GUI;
                    }
                }
                case WAIT_KEG_GUI -> {
                    mc.gui.toastManager().clear();
                    if (mc.gui.screen() instanceof KegScreen) {
                        settle++;
                        if (settle >= 18) {
                            stage = Stage.SNAP_KEG_GUI;
                            grabScreenshot(mc, outDir, "keg-gui.png", () -> {
                                if (mc.gui.screen() != null) {
                                    mc.gui.screen().onClose();
                                }
                                stage = Stage.OPEN_KETTLE_GUI;
                                openExtraWorkstationOnServer(mc.getSingleplayerServer(), "kettle");
                            });
                        }
                    }
                }
                case OPEN_KETTLE_GUI -> {
                    if (kettleOpened.get() && mc.gui.screen() instanceof KettleScreen) {
                        mc.gui.toastManager().clear();
                        settle = 0;
                        stage = Stage.WAIT_KETTLE_GUI;
                    }
                }
                case WAIT_KETTLE_GUI -> {
                    mc.gui.toastManager().clear();
                    if (mc.gui.screen() instanceof KettleScreen) {
                        settle++;
                        if (settle >= 18) {
                            stage = Stage.SNAP_KETTLE_GUI;
                            grabScreenshot(mc, outDir, "kettle-gui.png", () -> {
                                if (mc.gui.screen() != null) {
                                    mc.gui.screen().onClose();
                                }
                                stage = Stage.OPEN_CRAB_GUI;
                                openExtraWorkstationOnServer(mc.getSingleplayerServer(), "crab");
                            });
                        }
                    }
                }
                case OPEN_CRAB_GUI -> {
                    if (crabOpened.get() && mc.gui.screen() instanceof CrabTrapScreen) {
                        mc.gui.toastManager().clear();
                        settle = 0;
                        stage = Stage.WAIT_CRAB_GUI;
                    }
                }
                case WAIT_CRAB_GUI -> {
                    mc.gui.toastManager().clear();
                    if (mc.gui.screen() instanceof CrabTrapScreen) {
                        settle++;
                        if (settle >= 18) {
                            stage = Stage.SNAP_CRAB_GUI;
                            grabScreenshot(mc, outDir, "crab-trap-gui.png", () -> {
                                if (mc.gui.screen() != null) {
                                    mc.gui.screen().onClose();
                                }
                                stage = Stage.SETUP_FISHING_HUD;
                                setupFishingActionShot(mc.getSingleplayerServer());
                            });
                        }
                    }
                }
                case SETUP_FISHING_HUD -> {
                    if (hudReady.get() && mc.player != null) {
                        setHudHidden(mc, false);
                        lockCamera(mc, 180.0F, 18.0F);
                        settle = 0;
                        stage = Stage.WAIT_FISHING_HUD;
                    }
                }
                case WAIT_FISHING_HUD -> {
                    setHudHidden(mc, false);
                    lockCamera(mc, 180.0F, 18.0F);
                    settle++;
                    if (settle == 28) {
                        triggerHudOverlayOnServer(mc.getSingleplayerServer());
                    }
                    if (settle >= 44) {
                        stage = Stage.SNAP_FISHING_HUD;
                        grabScreenshot(mc, outDir, "v05-fishing-hud.png", () -> {
                            writeStatus(outDir, "ok");
                            stage = Stage.DONE;
                            mc.stop();
                        });
                    }
                }
                case SNAP_FISHERY, SNAP_GALLERY, SNAP_FISHING_HUD, SNAP_TACKLE_GUI, SNAP_POND_GUI, SNAP_JOURNAL_GUI,
                    SNAP_TASTE_GUI, SNAP_POT_GUI, SNAP_KEG_GUI, SNAP_KETTLE_GUI, SNAP_CRAB_GUI, DONE -> {}
            }
        } catch (Throwable t) {
            t.printStackTrace();
            writeStatus(outDir, "error: " + t.getClass().getName() + ": " + t.getMessage());
            stage = Stage.DONE;
            mc.execute(mc::stop);
        }
    }

    private static void grabScreenshot(Minecraft mc, Path outDir, String fileName, Runnable next) {
        File root = outDir.toFile();
        Screenshot.grab(root, fileName, mc.gameRenderer.mainRenderTarget(), 1, msg -> mc.execute(next));
    }

    private static void writeStatus(Path outDir, String status) {
        try {
            Files.createDirectories(outDir);
            Files.writeString(outDir.resolve("status.txt"), status, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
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

    private void buildAllScenes(IntegratedServer server) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            int surfaceY = Math.max(level.getMinY() + 3, level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0));
            fisheryOrigin = new BlockPos(0, surfaceY, 0);
            galleryOrigin = new BlockPos(128, surfaceY, 0);

            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "gamerule doWeatherCycle false");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1400");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");

            buildHarborFishery(level, fisheryOrigin, player);
            if (!allGuisMode) {
                buildAquariumPavilion(level, galleryOrigin);
            } else {
                buildExtraGuiWorkstations(level, fisheryOrigin, player);
            }
            populateAnglerJournal(player);

            player.getInventory().clearContent();
            player.removeAllEffects();
            player.setGameMode(GameType.SPECTATOR);
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(fisheryOrigin.getX() - 0.8, fisheryOrigin.getY() + 4.8, fisheryOrigin.getZ() + 10.6);
            player.setYRot(174.0F);
            player.setXRot(22.0F);
            built.set(true);
        });
    }

    private void moveToGallery(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1800");
            player.setGameMode(GameType.SPECTATOR);
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(galleryOrigin.getX() + 0.5, galleryOrigin.getY() + 2.35, galleryOrigin.getZ() + 5.75);
            player.setYRot(180.0F);
            player.setXRot(13.0F);
            galleryReady.set(true);
        });
    }

    private void moveToPierForGuis(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1200");
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            ItemStack rod = new ItemStack(HearthItems.BAMBOO_COPPER_ROD);
            FishingItemHelper.setRodTackle(rod, new RodTackleSpec(
                RodTackleSpec.HOOK_LIVE_CATCH,
                RodTackleSpec.BOBBER_TROPHY,
                RodTackleSpec.BAIT_SHRIMP
            ));
            ItemStack keepnet = new ItemStack(HearthItems.WOVEN_KEEPNET);
            FishingItemHelper.tryAddToKeepnet(keepnet, FishRecord.createDefault("hearthharvest:koi", FishGrade.TROPHY, FishVariant.GOLDEN, 2L, "Richasy"));
            FishingItemHelper.tryAddToKeepnet(keepnet, FishRecord.createDefault("hearthharvest:bluefin_tuna", FishGrade.PLUMP, FishVariant.NORMAL, 2L, "Richasy"));
            player.getInventory().clearContent();
            player.getInventory().setItem(0, rod);
            player.getInventory().setItem(1, keepnet);
            player.getInventory().setItem(2, new ItemStack(HearthItems.ANGLER_JOURNAL));
            player.getInventory().setItem(3, new ItemStack(HearthItems.CHUM_BALL, 8));
            player.getInventory().setItem(4, new ItemStack(HearthItems.PEARL_OYSTER, 3));
            player.getInventory().setItem(5, new ItemStack(HearthItems.DRIFT_BOTTLE, 2));
            player.getInventory().setItem(6, new ItemStack(HearthItems.SUNKEN_CRATE));
            player.getInventory().setSelectedSlot(0);
            player.inventoryMenu.broadcastChanges();
            player.teleportTo(fisheryOrigin.getX() + 0.5, fisheryOrigin.getY() + 0.05, fisheryOrigin.getZ() - 7.5);
            player.setYRot(180.0F);
            player.setXRot(18.0F);
            pierReady.set(true);
        });
    }

    private void setupFishingActionShot(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1200");
            player.setGameMode(GameType.CREATIVE);
            player.getInventory().setSelectedSlot(0);
            player.inventoryMenu.broadcastChanges();

            // Position on the pier looking north over the sparkling lake & live Chum Shoal
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(fisheryOrigin.getX() + 0.5, fisheryOrigin.getY() + 0.05, fisheryOrigin.getZ() - 7.5);
            player.setYRot(180.0F);
            player.setXRot(18.0F);

            BlockPos shoalPos = fisheryOrigin.offset(0, -1, -13);
            FishingShoalManager.spawnChumShoal(level, shoalPos, FluidMedium.WATER);

            // Cast the actual fishing rod into the lake so the floating bobber & fishing line appear live!
            player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            hudReady.set(true);
        });
    }

    private void triggerHudOverlayOnServer(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            FishingNetworking.sendReelState(player, new FishingNetworking.ReelStatePayload(
                true,
                "hearthharvest:bluefin_tuna",
                0.60F,
                0.56F,
                0.28F,
                0.70F,
                true,
                0.78F,
                0.45F,
                false,
                false,
                0x2B9DE8
            ));
            FishingNetworking.sendRevealToast(
                player,
                "hearthharvest.fishing.reveal.trophy",
                "hearthharvest:bluefin_tuna",
                186,
                FishGrade.TROPHY,
                FishVariant.GOLDEN,
                BlindBoxRarity.LEGENDARY,
                true
            );
        });
    }

    private void openTackleBoxOnServer(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            // Dismiss active reel HUD before opening GUI
            FishingNetworking.sendReelState(player, FishingNetworking.ReelStatePayload.INACTIVE);
            if (level.getBlockEntity(tackleBoxPos) instanceof TackleBoxBlockEntity tb) {
                player.openMenu(tb);
                tackleOpened.set(true);
            }
        });
    }

    private void openPondCoreOnServer(IntegratedServer server) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            if (level.getBlockEntity(coldPondPos) instanceof PondCoreBlockEntity pond) {
                player.openMenu(pond);
                pondOpened.set(true);
            }
        });
    }

    private void openExtraWorkstationOnServer(IntegratedServer server, String kind) {
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            switch (kind) {
                case "pot" -> {
                    if (level.getBlockEntity(potPos) instanceof CookingPotBlockEntity pot) {
                        player.openMenu(pot);
                        potOpened.set(true);
                    }
                }
                case "keg" -> {
                    if (level.getBlockEntity(kegPos) instanceof KegBlockEntity keg) {
                        player.openMenu(keg);
                        kegOpened.set(true);
                    }
                }
                case "kettle" -> {
                    if (level.getBlockEntity(kettlePos) instanceof KettleBlockEntity kettle) {
                        player.openMenu(kettle);
                        kettleOpened.set(true);
                    }
                }
                case "crab" -> {
                    if (level.getBlockEntity(crabTrapPos) instanceof CrabTrapBlockEntity trap) {
                        player.openMenu(trap);
                        crabOpened.set(true);
                    }
                }
                default -> {}
            }
        });
    }

    private void buildExtraGuiWorkstations(ServerLevel level, BlockPos o, ServerPlayer player) {
        for (var item : List.of(
            HearthItems.BEEF_STEW,
            HearthItems.SEAFOOD_GUMBO,
            HearthItems.LEMON_BUTTER_SNAPPER,
            HearthItems.TUNA_SASHIMI_BOWL,
            HearthItems.UNAGI_DON,
            HearthItems.SEA_URCHIN_PASTA,
            HearthItems.AGED_CAVIAR,
            HearthItems.APPLE_CIDER,
            HearthItems.PEACH_OOLONG_TEA,
            HearthItems.GLACIAL_BERRY_FIZZ,
            HearthItems.STRAWBERRY_CREAM_PIE_SLICE,
            HearthItems.VOID_JELLY_PARFAIT,
            HearthItems.HAMBURGER,
            HearthItems.DUMPLINGS
        )) {
            TasteJournalService.recordFoodTasted(player, new ItemStack(item));
        }

        BlockPos stovePot = o.offset(-2, 0, -5);
        potPos = stovePot.above();
        level.setBlock(stovePot, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
        level.setBlock(potPos, HearthBlocks.COOKING_POT.defaultBlockState().setValue(CookingPotBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(potPos) instanceof CookingPotBlockEntity pot) {
            pot.setItem(0, new ItemStack(HearthItems.WHITE_FISH_FILLET, 4));
            pot.setItem(1, new ItemStack(HearthItems.ONION, 4));
            pot.setItem(2, new ItemStack(HearthItems.TOMATO, 4));
            pot.setItem(3, new ItemStack(HearthItems.GARLIC, 4));
            pot.setItem(CookingPotBlockEntity.CONTAINER_SLOT, new ItemStack(net.minecraft.world.item.Items.BOWL, 8));
        }

        kegPos = o.offset(0, 0, -5);
        level.setBlock(kegPos.below(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(kegPos, HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(kegPos) instanceof KegBlockEntity keg) {
            keg.setItem(0, new ItemStack(HearthItems.GRAPES, 6));
            keg.setItem(1, new ItemStack(HearthItems.GRAPES, 6));
            keg.setItem(2, new ItemStack(net.minecraft.world.item.Items.SUGAR, 6));
            keg.setItem(KegBlockEntity.FLUID_SLOT, new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
            keg.setItem(KegBlockEntity.CONTAINER_SLOT, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE, 8));
        }

        BlockPos stoveKettle = o.offset(2, 0, -5);
        kettlePos = stoveKettle.above();
        level.setBlock(stoveKettle, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
        level.setBlock(kettlePos, HearthBlocks.KETTLE.defaultBlockState().setValue(KettleBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(kettlePos) instanceof KettleBlockEntity kettle) {
            kettle.tryAddWater(3);
            kettle.setItem(0, new ItemStack(HearthItems.YELLOW_TEA_LEAVES, 6));
            kettle.setItem(1, new ItemStack(HearthItems.PEACH, 4));
            kettle.setItem(KettleBlockEntity.CONTAINER_SLOT, new ItemStack(HearthItems.COPPER_CUP, 4));
        }

        crabTrapPos = o.offset(2, -1, -9);
        level.setBlock(crabTrapPos, HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(crabTrapPos) instanceof CrabTrapBlockEntity trap) {
            trap.setItem(CrabTrapBlockEntity.BAIT_SLOT, new ItemStack(HearthItems.SHRIMP_BAIT, 8));
            trap.setItem(CrabTrapBlockEntity.OUTPUT_START, new ItemStack(HearthItems.CRAB, 3));
            trap.setItem(CrabTrapBlockEntity.OUTPUT_START + 1, new ItemStack(HearthItems.PEARL_OYSTER, 2));
            trap.setItem(CrabTrapBlockEntity.OUTPUT_START + 2, new ItemStack(HearthItems.SHRIMP, 4));
        }
    }

    private static void populateAnglerJournal(ServerPlayer player) {
        String[] caught = {
            "minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish",
            "hearthharvest:koi", "hearthharvest:river_trout", "hearthharvest:swamp_catfish",
            "hearthharvest:bluefin_tuna", "hearthharvest:red_snapper", "hearthharvest:coral_butterflyfish",
            "hearthharvest:frost_salmon", "hearthharvest:glacial_lanternfish", "hearthharvest:sea_urchin",
            "hearthharvest:magma_carp", "hearthharvest:chorus_koi", "hearthharvest:starlight_ray"
        };
        for (int i = 0; i < caught.length; i++) {
            FishGrade grade = (i % 3 == 0) ? FishGrade.TROPHY : (i % 2 == 0 ? FishGrade.PLUMP : FishGrade.STANDARD);
            FishVariant variant = (i % 4 == 0) ? FishVariant.GOLDEN : (i == 11 || i == 15 ? FishVariant.LUMINOUS : FishVariant.NORMAL);
            AnglerJournalService.recordCatch(player, FishRecord.createDefault(caught[i], grade, variant, 3L, "Richasy"));
            if (i == 4 || i == 10 || i == 13 || i == 14) {
                AnglerJournalService.recordHomeBred(player, caught[i]);
            }
        }
        AnglerJournalService.unlockClue(player, "hearthharvest:crystal_cavefish");
        AnglerJournalService.unlockClue(player, "hearthharvest:moss_eel");
        AnglerJournalService.unlockClue(player, "hearthharvest:basalt_eel");
        AnglerJournalService.unlockClue(player, "hearthharvest:void_jelly");

        String[] curios = {
            "hearthharvest:white_pearl",
            "hearthharvest:black_pearl",
            "hearthharvest:neptune_pearl",
            "hearthharvest:conch_shell",
            "hearthharvest:scallop_shell",
            "hearthharvest:brass_compass_relic",
            "hearthharvest:glass_fishing_float"
        };
        for (String curio : curios) {
            AnglerJournalService.recordCurio(player, curio);
        }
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
                    level.setBlock(o.offset(x, -4, z), Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(o.offset(x, -3, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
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
            placeTree(level, o.offset(x, hill, tz), leaves, trunk);
            x += 5 + ((idx * 3) % 5);
            idx++;
        }
    }

    private void buildHarborFishery(ServerLevel level, BlockPos o, ServerPlayer player) {
        buildScenicBackdrop(level, o, -6, -42, 68);

        // Main spruce & driftwood harbor terrace (x=-8..8, z=-5..6)
        for (int x = -8; x <= 8; x++) {
            for (int z = -5; z <= 6; z++) {
                boolean border = Math.abs(x) == 8 || z == -5 || z == 6;
                Block deck = border ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS;
                level.setBlock(o.offset(x, -2, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(o.offset(x, -1, z), deck.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        // Scenic fishing pier extending north into the lake (x=-2..2, z=-9..-6)
        for (int x = -2; x <= 2; x++) {
            for (int z = -9; z <= -6; z++) {
                level.setBlock(o.offset(x, -1, z), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int[] post : new int[][]{{-2, -9}, {2, -9}, {-8, -5}, {8, -5}}) {
            for (int y = -3; y <= 1; y++) {
                level.setBlock(o.offset(post[0], y, post[1]), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(o.offset(post[0], 2, post[1]), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int x = -7; x <= -3; x++) {
            level.setBlock(o.offset(x, 0, -5), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int x = 3; x <= 7; x++) {
            level.setBlock(o.offset(x, 0, -5), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int z = -8; z <= -6; z++) {
            level.setBlock(o.offset(-2, 0, z), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(o.offset(2, 0, z), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        }

        // Warm dock gantry arch with glowing Chinese Canvas Sign
        for (int y = 0; y <= 3; y++) {
            level.setBlock(o.offset(-2, y, -5), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(o.offset(2, y, -5), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int x = -2; x <= 2; x++) {
            level.setBlock(o.offset(x, 4, -5), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        }
        placeCeilingSign(level, o.offset(0, 3, -5), CanvasSignColor.BLUE, "垂钓者码头", "私家生态渔场", DyeColor.WHITE, true);
        // Decorative weathered Driftwood timber stack beside the pier crates
        level.setBlock(o.offset(-6, 0, -4), HearthBlocks.DRIFTWOOD_LOG.defaultBlockState(), Block.UPDATE_ALL);

        // 1. Cold-Water Ecology Pond (left foreground: x=-6..-4, z=0..2)
        BlockPos coldCenter = o.offset(-5, -1, 1);
        coldPondPos = coldCenter;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(coldCenter.offset(dx, -1, dz), Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(coldCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(coldCenter.offset(-2, 0, 0), Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(coldCenter, HearthBlocks.POND_CORE.defaultBlockState().setValue(PondCoreBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(coldCenter) instanceof PondCoreBlockEntity coldPond) {
            coldPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:frost_salmon", FishGrade.TROPHY, FishVariant.NORMAL, 2L, "Richasy"), player.getUUID());
            coldPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:frost_salmon", FishGrade.PLUMP, FishVariant.GOLDEN, 2L, "Richasy"), player.getUUID());
            coldPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:frost_salmon", FishGrade.STANDARD, FishVariant.NORMAL, 2L, "Richasy"), player.getUUID());
            coldPond.setItem(PondCoreBlockEntity.FEED_SLOT, new ItemStack(HearthItems.SHRIMP_FISH_FEED, 8));
            coldPond.forceCycleForTest(level);
        }

        // 2. Nether Lava Ecology Pond (center foreground: x=-1..1, z=0..2)
        BlockPos lavaCenter = o.offset(0, -1, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(lavaCenter.offset(dx, -1, dz), Blocks.BASALT.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(lavaCenter.offset(dx, 0, dz), Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(lavaCenter, HearthBlocks.POND_CORE.defaultBlockState().setValue(PondCoreBlock.WATERLOGGED, false), Block.UPDATE_ALL);
        if (level.getBlockEntity(lavaCenter) instanceof PondCoreBlockEntity lavaPond) {
            lavaPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:magma_carp", FishGrade.TROPHY, FishVariant.NORMAL, 2L, "Richasy"), player.getUUID());
            lavaPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:magma_carp", FishGrade.PLUMP, FishVariant.GOLDEN, 2L, "Richasy"), player.getUUID());
            lavaPond.setItem(PondCoreBlockEntity.FEED_SLOT, new ItemStack(HearthItems.MYSTIC_FISH_FEED, 8));
            lavaPond.forceCycleForTest(level);
        }

        // 3. Submerged Aquaculture Cage (right foreground: x=4..6, z=0..2)
        BlockPos cageCenter = o.offset(5, -1, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(cageCenter.offset(dx, -1, dz), Blocks.PRISMARINE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(cageCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(cageCenter, HearthBlocks.AQUACULTURE_CAGE.defaultBlockState().setValue(AquacultureCageBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(cageCenter) instanceof AquacultureCageBlockEntity cage) {
            cage.setItem(AquacultureCageBlockEntity.BROODSTOCK_SLOT, new ItemStack(HearthItems.KOI));
            cage.setItem(AquacultureCageBlockEntity.FEED_SLOT, new ItemStack(HearthItems.GRAIN_FISH_FEED, 8));
        }

        // 4. Tackle Box (stocked for GUI shot!) + Pearl Oyster Cutting Board + 3 Blind-Box Crates on left deck
        tackleBoxPos = o.offset(-5, 0, -3);
        level.setBlock(tackleBoxPos, HearthBlocks.TACKLE_BOX.defaultBlockState().setValue(TackleBoxBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(tackleBoxPos) instanceof TackleBoxBlockEntity tb) {
            ItemStack stockedRod = new ItemStack(HearthItems.BAMBOO_COPPER_ROD);
            tb.setItem(TackleBoxBlockEntity.ROD_SLOT, stockedRod);
            tb.setItem(TackleBoxBlockEntity.HOOK_SLOT, new ItemStack(HearthItems.OBSIDIAN_LAVA_HOOK));
            tb.setItem(TackleBoxBlockEntity.BOBBER_SLOT, new ItemStack(HearthItems.TROPHY_LURE_BOBBER));
            tb.setItem(TackleBoxBlockEntity.BAIT_SLOT, new ItemStack(HearthItems.SPICY_LAVA_BAIT, 16));
            tb.setItem(4, new ItemStack(HearthItems.LIVE_CATCH_HOOK));
            tb.setItem(5, new ItemStack(HearthItems.VOID_RESONANCE_HOOK));
            tb.setItem(6, new ItemStack(HearthItems.DREDGE_CLAW_HOOK));
            tb.setItem(7, new ItemStack(HearthItems.CORK_WIDE_BOBBER));
            tb.setItem(8, new ItemStack(HearthItems.LUMINOUS_JELLY_BOBBER));
            tb.setItem(9, new ItemStack(HearthItems.COPPER_BELL_BOBBER));
            tb.setItem(10, new ItemStack(HearthItems.SHRIMP_BAIT, 16));
            tb.setItem(11, new ItemStack(HearthItems.CHORUS_VOID_BAIT, 12));
            tb.setItem(12, new ItemStack(HearthItems.CHUM_BALL, 8));
        }

        BlockPos boardPos = o.offset(-4, 0, -3);
        level.setBlock(boardPos, HearthBlocks.CUTTING_BOARD.defaultBlockState().setValue(CuttingBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(boardPos) instanceof CuttingBoardBlockEntity board) {
            board.placeItem(new ItemStack(HearthItems.PEARL_OYSTER), false);
        }

        // Stacked Blind-Box crates on left corner
        level.setBlock(o.offset(-7, 0, -4), HearthBlocks.SUNKEN_CRATE.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-7, 0, -3), HearthBlocks.MAGMA_LOCKBOX.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-7, 1, -4), HearthBlocks.VOID_COFFER.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

        // Trophy & Curio mini-showcase on right deck
        level.setBlock(o.offset(6, 0, -4), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(6, 1, -4), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos dockPlaque = o.offset(6, 1, -3);
        level.setBlock(dockPlaque, HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState()
            .setValue(FishTrophyPlaqueBlock.FACING, Direction.SOUTH)
            .setValue(FishTrophyPlaqueBlock.WALL, true)
            .setValue(FishTrophyPlaqueBlock.GILDED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(dockPlaque) instanceof FishTrophyPlaqueBlockEntity pb) {
            pb.mountFish(FishRecord.createDefault("hearthharvest:bluefin_tuna", FishGrade.TROPHY, FishVariant.GOLDEN, 2L, "Richasy"));
        }
        level.setBlock(o.offset(5, 0, -3), HearthBlocks.SUNKEN_CRATE.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

        // Fisherman Villager standing on the dock!
        Villager fisher = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (fisher != null) {
            fisher.setNoAi(true);
            fisher.snapTo(o.getX() - 3.2, o.getY(), o.getZ() - 3.2, -16.0F, 0.0F);
            fisher.setVillagerData(fisher.getVillagerData().withProfession(level.registryAccess(), VillagerProfession.FISHERMAN));
            level.addFreshEntity(fisher);
        }

        // Coastal fruit & oak trees framing the left & right shores
        placeTree(level, o.offset(-12, 0, -2), HearthBlocks.LEMON_LEAVES, 3);
        placeTree(level, o.offset(12, 0, -2), HearthBlocks.PEACH_LEAVES, 3);
    }

    private static void buildAquariumPavilion(ServerLevel level, BlockPos o) {
        buildScenicBackdrop(level, o, -6, -42, 64);
        for (int x = -7; x <= 7; x++) {
            for (int z = -4; z <= 6; z++) {
                boolean tatami = Math.abs(x) <= 4 && z >= -1 && z <= 3;
                level.setBlock(o.offset(x, -1, z), (tatami ? HearthBlocks.TATAMI : Blocks.SPRUCE_PLANKS).defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        // Timber pillars + cozy roof
        for (int[] col : new int[][]{{-6, -4}, {-3, -4}, {3, -4}, {6, -4}, {-6, 0}, {6, 0}, {-6, 4}, {6, 4}}) {
            for (int y = 0; y <= 4; y++) {
                level.setBlock(o.offset(col[0], y, col[1]), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        // Back display walls flanking the central aquarium (leaving open lake view behind the glass!)
        for (int y = 0; y <= 3; y++) {
            for (int x : new int[]{-5, -4, 4, 5}) {
                level.setBlock(o.offset(x, y, -4), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int x = -7; x <= 7; x++) {
            for (int z = -5; z <= 5; z++) {
                boolean beam = z == -4 || z == -2 || z == 4 || x == -6 || x == 6;
                level.setBlock(o.offset(x, 5, z), (beam ? Blocks.SPRUCE_PLANKS : Blocks.SPRUCE_SLAB).defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int x : new int[]{-5, 5}) {
            level.setBlock(o.offset(x, 4, -2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_ALL);
        }
        for (int x : new int[]{-4, 4}) {
            level.setBlock(o.offset(x, 4, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_ALL);
        }

        placeCeilingSign(level, o.offset(-4, 4, -2), CanvasSignColor.PURPLE, "巨物鱼王墙", "海味珍品架", DyeColor.WHITE, true);
        placeCeilingSign(level, o.offset(0, 4, -2), CanvasSignColor.CYAN, "海港水族馆", "连通荧光鱼箱", DyeColor.WHITE, true);
        placeCeilingSign(level, o.offset(4, 4, -2), CanvasSignColor.ORANGE, "海港海鲜宴", "黄金鱼籽咸派", DyeColor.WHITE, true);

        // Centerpiece: 5x2 Seamless Connected Luminous Aquarium Tank on stone plinth!
        for (int x = -2; x <= 2; x++) {
            level.setBlock(o.offset(x, 0, -3), Blocks.DARK_OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos tankOrigin = o.offset(-2, 1, -3);
        for (int dx = 0; dx < 5; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                level.setBlock(tankOrigin.offset(dx, dy, 0), HearthBlocks.AQUARIUM_TANK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (level.getBlockEntity(tankOrigin) instanceof AquariumTankBlockEntity cell) {
            AquariumTankBlockEntity master = cell.resolveController(level);
            String[] subs = {"minecraft:tube_coral_fan", "minecraft:kelp", "minecraft:brain_coral_fan", "minecraft:kelp", "minecraft:bubble_coral_fan"};
            for (int dx = 0; dx < 5; dx++) {
                if (level.getBlockEntity(tankOrigin.offset(dx, 0, 0)) instanceof AquariumTankBlockEntity floorCell) {
                    floorCell.setSubstrateItemId(subs[dx]);
                }
            }
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:glacial_lanternfish", FishGrade.PLUMP, FishVariant.LUMINOUS, 3L, "Richasy"));
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:koi", FishGrade.TROPHY, FishVariant.GOLDEN, 3L, "Richasy"));
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:chorus_koi", FishGrade.PLUMP, FishVariant.NORMAL, 3L, "Richasy"));
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:coral_butterflyfish", FishGrade.STANDARD, FishVariant.NORMAL, 3L, "Richasy"));
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:bluefin_tuna", FishGrade.TROPHY, FishVariant.NORMAL, 3L, "Richasy"));
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:starlight_ray", FishGrade.TROPHY, FishVariant.LUMINOUS, 3L, "Richasy"));
            master.tryAddFish(level, FishRecord.createDefault("hearthharvest:red_snapper", FishGrade.PLUMP, FishVariant.NORMAL, 3L, "Richasy"));
        }

        // Left Wall: Gilded Starlight Ray Plaque + Curio Display Shelf
        BlockPos leftPlaque = o.offset(-4, 2, -3);
        level.setBlock(leftPlaque, HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState()
            .setValue(FishTrophyPlaqueBlock.FACING, Direction.SOUTH)
            .setValue(FishTrophyPlaqueBlock.WALL, true)
            .setValue(FishTrophyPlaqueBlock.GILDED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(leftPlaque) instanceof FishTrophyPlaqueBlockEntity pb) {
            pb.mountFish(FishRecord.createDefault("hearthharvest:starlight_ray", FishGrade.TROPHY, FishVariant.LUMINOUS, 5L, "Richasy"));
        }
        BlockPos leftShelf = o.offset(-5, 2, -3);
        level.setBlock(leftShelf, HearthBlocks.CURIO_SHELF.defaultBlockState().setValue(CurioShelfBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(leftShelf) instanceof CurioShelfBlockEntity shelf) {
            shelf.tryPlaceItem(new ItemStack(HearthItems.NEPTUNE_PEARL));
            shelf.tryPlaceItem(new ItemStack(HearthItems.DRIFT_BOTTLE));
            shelf.tryPlaceItem(new ItemStack(HearthItems.BRASS_COMPASS_RELIC));
        }
        level.setBlock(o.offset(-5, 0, -3), HearthBlocks.VOID_COFFER.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(-4, 0, -3), HearthBlocks.MAGMA_LOCKBOX.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

        // Right Wall: Gilded Bluefin Tuna Plaque + Curio Display Shelf + Tackle Box
        BlockPos rightPlaque = o.offset(4, 2, -3);
        level.setBlock(rightPlaque, HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState()
            .setValue(FishTrophyPlaqueBlock.FACING, Direction.SOUTH)
            .setValue(FishTrophyPlaqueBlock.WALL, true)
            .setValue(FishTrophyPlaqueBlock.GILDED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(rightPlaque) instanceof FishTrophyPlaqueBlockEntity pb) {
            pb.mountFish(FishRecord.createDefault("hearthharvest:bluefin_tuna", FishGrade.TROPHY, FishVariant.GOLDEN, 5L, "Richasy"));
        }
        BlockPos rightShelf = o.offset(5, 2, -3);
        level.setBlock(rightShelf, HearthBlocks.CURIO_SHELF.defaultBlockState().setValue(CurioShelfBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(rightShelf) instanceof CurioShelfBlockEntity shelf) {
            shelf.tryPlaceItem(new ItemStack(HearthItems.CONCH_SHELL));
            shelf.tryPlaceItem(new ItemStack(HearthItems.BLACK_PEARL));
            shelf.tryPlaceItem(new ItemStack(HearthItems.GLASS_FISHING_FLOAT));
        }
        level.setBlock(o.offset(4, 0, -3), HearthBlocks.TACKLE_BOX.defaultBlockState().setValue(TackleBoxBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(o.offset(5, 0, -3), HearthBlocks.SUNKEN_CRATE.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

        // Chef Villager hosting the seafood gallery!
        Villager chef = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (chef != null) {
            chef.setNoAi(true);
            chef.snapTo(o.getX() - 4.3, o.getY(), o.getZ() - 1.2, -20.0F, 0.0F);
            chef.setVillagerData(chef.getVillagerData().withProfession(level.registryAccess(), ChefVillagerIntegration.CHEF_PROFESSION_KEY));
            level.addFreshEntity(chef);
        }

        // Foreground Seafood Banquet Counter (x=-4..4, z=1)
        for (int x = -4; x <= 4; x++) {
            Block base = (Math.abs(x) == 4) ? HearthBlocks.LEMON_CRATE : HearthBlocks.SPRUCE_CABINET;
            var st = base.defaultBlockState();
            if (base instanceof CabinetBlock) {
                st = st.setValue(CabinetBlock.FACING, Direction.SOUTH);
            }
            level.setBlock(o.offset(x, 0, 1), st, Block.UPDATE_ALL);
        }
        placeDish(level, o.offset(-4, 1, 1), PlatingForm.PLATE, new ItemStack(HearthItems.LEMON_BUTTER_SNAPPER), 1);
        placeDish(level, o.offset(-3, 1, 1), PlatingForm.BOWL, new ItemStack(HearthItems.TUNA_SASHIMI_BOWL), 1);
        level.setBlock(o.offset(-2, 1, 1), HearthBlocks.GOLDEN_ROE_QUICHE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(o.offset(-1, 1, 1), HearthBlocks.HARBOR_SEAFOOD_PLATTER_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        placeDish(level, o.offset(0, 1, 1), PlatingForm.BOWL, new ItemStack(HearthItems.UNAGI_DON), 1);
        placeDish(level, o.offset(1, 1, 1), PlatingForm.BOWL, new ItemStack(HearthItems.SEA_URCHIN_PASTA), 1);
        placeDish(level, o.offset(2, 1, 1), PlatingForm.BOWL, new ItemStack(HearthItems.AGED_CAVIAR), 1);
        placeDish(level, o.offset(3, 1, 1), PlatingForm.CUP, new ItemStack(HearthItems.GLACIAL_BERRY_FIZZ), 2);
        placeDish(level, o.offset(4, 1, 1), PlatingForm.CUP, new ItemStack(HearthItems.VOID_JELLY_PARFAIT), 1);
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

    private static void placeCeilingSign(ServerLevel level, BlockPos pos, CanvasSignColor color, String l1, String l2, DyeColor textColor, boolean glowing) {
        Block sign = HearthBlocks.HANGING_CANVAS_SIGNS.get(color);
        level.setBlock(pos, sign.defaultBlockState().setValue(CeilingHangingSignBlock.ROTATION, 0).setValue(CeilingHangingSignBlock.ATTACHED, false), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof HangingCanvasSignBlockEntity be) {
            be.updateText(base -> new SignText(
                List.of(Component.empty(), Component.literal(l1), Component.literal(l2), Component.empty()),
                List.of(Component.empty(), Component.literal(l1), Component.literal(l2), Component.empty()),
                textColor,
                glowing
            ), SignTextSlot.FRONT);
        }
    }

    private static void placeTree(ServerLevel level, BlockPos base, Block leavesBlock, int trunkHeight) {
        for (int y = 0; y < trunkHeight; y++) {
            level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
        }
        int top = trunkHeight;
        for (int dy = -1; dy <= 2; dy++) {
            int r = (dy <= 0) ? 2 : 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dy == 2 && Math.abs(dx) == 1 && Math.abs(dz) == 1) continue;
                    if (dy <= 0 && Math.abs(dx) == 2 && Math.abs(dz) == 2 && ((dx + dz + base.getX()) & 1) == 0) continue;
                    BlockPos p = base.offset(dx, top + dy, dz);
                    if (level.getBlockState(p).isAir()) {
                        var st = leavesBlock.defaultBlockState();
                        if (leavesBlock instanceof io.github.richasy.hearthharvest.content.agriculture.FruitTreeLeavesBlock) {
                            int stage = Math.abs(dx * 3 + dz * 5 + dy + base.getX()) % 3;
                            st = st.setValue(io.github.richasy.hearthharvest.content.agriculture.FruitTreeLeavesBlock.STAGE, stage);
                        }
                        level.setBlock(p, st, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }
}

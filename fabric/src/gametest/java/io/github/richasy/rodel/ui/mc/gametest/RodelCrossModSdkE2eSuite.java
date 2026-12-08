package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPauseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldState;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Combined Vulkan 1.4 E2E verification suite loading Rodel UI, Rodel WorldMap, TerraVista,
 * and Hearth &amp; Harvest simultaneously to verify every cross-mod SDK contract and capture
 * Dark &amp; Light screenshots for visual QA.
 */
final class RodelCrossModSdkE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelCrossModSdkE2E");

    private RodelCrossModSdkE2eSuite() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void run(ClientGameTestContext context, double scaleX, double scaleY) {
        FabricLoader loader = FabricLoader.getInstance();
        check(loader.isModLoaded("rodel_ui_runtime"), "rodel_ui_runtime must be loaded");
        check(loader.isModLoaded("rodel_ui"), "rodel_ui must be loaded");
        check(loader.isModLoaded("rodel_worldmap"), "rodel_worldmap must be loaded");
        check(loader.isModLoaded("terravista"), "terravista must be loaded");
        check(loader.isModLoaded("hearthharvest"), "hearthharvest must be loaded");

        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            mc.options.highContrast().set(false);
            if (mc.gui.screen() instanceof RodelTitleScreen ts) {
                ts.setThemeMode(ThemeMode.DARK, true);
                ts.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            }
        });
        context.waitTicks(8);

        // Navigate Title -> Singleplayer -> Create World
        Rect spBounds = context.computeOnClient(mc ->
            ((RodelTitleScreen) mc.gui.screen()).uiRoot().findById("singleplayer").bounds()
        );
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(6);

        double curScaleX = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth()
        );
        double curScaleY = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight()
        );
        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);

        // =========================================================================
        // 1. TerraVista Preset Customizer Detection & RodelFullPresetEditorScreen
        // =========================================================================
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            List<CreateWorldState.WorldTypeOption> options = cw.state().worldTypes().get();
            CreateWorldState.WorldTypeOption tvOption = options.stream()
                .filter(o -> o.id().startsWith("terravista:"))
                .findFirst()
                .orElse(null);
            check(tvOption != null, "TerraVista preset option must appear in RodelCreateWorldScreen");
            check(tvOption.hasCustomizer(), "TerraVista preset must report hasCustomizer=true via RodelUiExtensions");
            cw.state().updateWorldTypeFromUser(tvOption.id());
        });
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            check(cw.state().hasPresetCustomizer().get(), "hasPresetCustomizer signal must be true for TerraVista");
            cw.state().invokeCustomizePreset();
        });
        context.waitFor(
            mc -> mc.gui.screen() != null
                && "dev.richasy.terravista.client.rodelui.RodelFullPresetEditorScreen".equals(mc.gui.screen().getClass().getName()),
            200
        );
        context.waitFor(mc -> invokeBoolean(mc.gui.screen(), "isPreviewReady"), 400);
        context.waitTicks(8);
        context.takeScreenshot("sdk_01_terravista_3d_dark");

        // Switch TerraVista editor to 2D + BIOMES + Light Theme
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            Screen editor = mc.gui.screen();
            try {
                Class<?> modeCls = Class.forName("dev.richasy.terravista.client.TerrainPreview$Mode");
                Object biomesMode = Enum.valueOf((Class<Enum>) modeCls, "BIOMES");
                editor.getClass().getMethod("setPerspective", boolean.class).invoke(editor, false);
                editor.getClass().getMethod("setPreviewMode", modeCls).invoke(editor, biomesMode);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        context.waitTicks(24);
        context.takeScreenshot("sdk_02_terravista_2d_biomes_light");

        // Return to Create World, switch back to Dark + Normal/Flat preset for fast world creation
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.screen().onClose();
        });
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 200);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            cw.state().worldTypes().get().stream()
                .filter(o -> o.id().contains("flat") || o.id().contains("normal"))
                .findFirst()
                .ifPresent(o -> cw.state().updateWorldTypeFromUser(o.id()));
        });
        context.waitTicks(4);

        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        ServerBossEvent[] testBoss = new ServerBossEvent[1];
        BlockPos[][] stationsRef = new BlockPos[1][];

        try {
            // =========================================================================
            // 2. HUD Coordination: Rodel HUD + WorldMap Minimap + Boss Bar + Fishing HUD
            // =========================================================================
            var hudSetup = context.computeOnClient(mc -> {
                IntegratedServer server = mc.getSingleplayerServer();
                return server.submit(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    ServerBossEvent boss = new ServerBossEvent(
                        UUID.randomUUID(),
                        Component.literal("Ancient Sea Serpent"),
                        BossEvent.BossBarColor.PURPLE,
                        BossEvent.BossBarOverlay.NOTCHED_10
                    );
                    boss.setProgress(0.74f);
                    boss.addPlayer(player);
                    testBoss[0] = boss;

                    sendFishingHudPackets(player, true);
                    stationsRef[0] = setupHearthWorkstationsAndJournals(player);
                });
            });
            context.waitFor(mc -> hudSetup.isDone(), 400);
            hudSetup.join();
            context.waitTicks(16);

            context.runOnClient(mc -> {
                mc.gui.toastManager().clear();
                check(RodelUiExtensions.isRodelHudActive(), "Rodel Survival HUD must report active");
                check(
                    RodelUiExtensions.hasActiveHudReservation(RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP, mc),
                    "WorldMap must register active TOP_RIGHT_MINIMAP reservation"
                );
                check(
                    RodelUiExtensions.hasActiveHudReservation(RodelUiExtensions.HudZone.TOP_CENTER_BANNER, mc),
                    "HearthAndHarvest reveal banner must register active TOP_CENTER_BANNER reservation"
                );
                check(
                    RodelUiExtensions.activeBossBarHeightGuiPx() > 0,
                    "Rodel HUD must publish non-zero activeBossBarHeightGuiPx while Boss Bar is visible"
                );
            });
            context.waitTicks(4);
            context.takeScreenshot("sdk_03_hud_coordination_boss_fishing_dark");

            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(10);
            context.runOnClient(mc -> mc.gui.toastManager().clear());
            context.takeScreenshot("sdk_04_hud_coordination_light");

            // Dismiss Boss Bar + active fishing reel before screen showcase
            var clearHud = context.computeOnClient(mc -> {
                IntegratedServer server = mc.getSingleplayerServer();
                return server.submit(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    if (testBoss[0] != null) {
                        testBoss[0].removeAllPlayers();
                    }
                    sendFishingHudPackets(player, false);
                });
            });
            context.waitFor(mc -> clearHud.isDone(), 400);
            clearHud.join();
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
            context.waitTicks(6);

            // =========================================================================
            // 3. Pause Menu WorldMap Extension -> RodelWorldMapScreen
            // =========================================================================
            context.runOnClient(mc -> mc.gui.setScreen(new PauseScreen(true)));
            context.waitForScreen(RodelPauseScreen.class);
            context.waitTicks(10);
            Rect wmBtn = context.computeOnClient(mc -> {
                RodelPauseScreen pause = (RodelPauseScreen) mc.gui.screen();
                UiNode<?> node = pause.uiRoot().findById("pause-ext-rodel-worldmap");
                check(node != null, "RodelPauseScreen must surface rodel-worldmap PauseMenuAction");
                return node.bounds();
            });
            context.getInput().setCursorPos(
                (wmBtn.x() + wmBtn.width() * 0.5) * RodelScreenHost.DESIGN_SCALE * curScaleX,
                (wmBtn.y() + wmBtn.height() * 0.5) * RodelScreenHost.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(
                mc -> mc.gui.screen() != null
                    && "io.github.richasy.rodel.worldmap.mc.RodelWorldMapScreen".equals(mc.gui.screen().getClass().getName()),
                200
            );
            context.waitTicks(12);
            context.takeScreenshot("sdk_05_worldmap_from_pause_dark");
            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.waitTicks(6);

            // =========================================================================
            // 4. Hearth & Harvest 7 Spatial Workstations + Recipe Guide + 2 Journals
            // =========================================================================
            BlockPos[] stations = stationsRef[0];
            context.runOnClient(mc -> mc.gui.toastManager().clear());

            // 4A. Cooking Pot + Recipe Guide Drawer (Dark & Light)
            openBlockMenu(context, stations[0], "io.github.richasy.hearthharvest.client.rodelui.RodelCookingPotScreen");
            context.runOnClient(mc -> invokeVoid(mc.gui.screen(), "toggleRecipeGuide"));
            context.waitTicks(10);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelCookingPotScreen");
            context.takeScreenshot("sdk_06_hh_cooking_pot_guide_dark");
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(10);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelCookingPotScreen");
            context.takeScreenshot("sdk_07_hh_cooking_pot_guide_light");
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.gui.setScreen(null);
            });
            context.waitTicks(6);

            // 4B. Fermentation Keg
            openBlockMenu(context, stations[1], "io.github.richasy.hearthharvest.client.rodelui.RodelKegScreen");
            context.waitTicks(8);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelKegScreen");
            context.takeScreenshot("sdk_08_hh_keg_dark");
            closeCurrentScreen(context);

            // 4C. Copper Kettle
            openBlockMenu(context, stations[2], "io.github.richasy.hearthharvest.client.rodelui.RodelKettleScreen");
            context.waitTicks(8);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelKettleScreen");
            context.takeScreenshot("sdk_09_hh_kettle_dark");
            closeCurrentScreen(context);

            // 4D. Ecology Pond Core
            openBlockMenu(context, stations[3], "io.github.richasy.hearthharvest.client.rodelui.RodelPondCoreScreen");
            context.waitTicks(8);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelPondCoreScreen");
            context.takeScreenshot("sdk_10_hh_pond_core_dark");
            closeCurrentScreen(context);

            // 4E. Tackle Box
            openBlockMenu(context, stations[4], "io.github.richasy.hearthharvest.client.rodelui.RodelTackleBoxScreen");
            context.waitTicks(8);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelTackleBoxScreen");
            context.takeScreenshot("sdk_11_hh_tackle_box_dark");
            closeCurrentScreen(context);

            // 4F. Crab Trap
            openBlockMenu(context, stations[5], "io.github.richasy.hearthharvest.client.rodelui.RodelCrabTrapScreen");
            context.waitTicks(8);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelCrabTrapScreen");
            context.takeScreenshot("sdk_12_hh_crab_trap_dark");
            closeCurrentScreen(context);

            // 4G. Aquaculture Cage
            openBlockMenu(context, stations[6], "io.github.richasy.hearthharvest.client.rodelui.RodelAquacultureCageScreen");
            context.waitTicks(8);
            assertCurrentScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelAquacultureCageScreen");
            context.takeScreenshot("sdk_13_hh_aquaculture_cage_dark");
            closeCurrentScreen(context);

            // 4H. Taste Journal (Dark & Light)
            openPlayerScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelTasteJournalScreen");
            context.waitTicks(10);
            context.takeScreenshot("sdk_14_hh_taste_journal_dark");
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(10);
            context.takeScreenshot("sdk_15_hh_taste_journal_light");
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.gui.setScreen(null);
            });
            context.waitTicks(6);

            // 4I. Angler Journal (Dark & Light)
            openPlayerScreen(context, "io.github.richasy.hearthharvest.client.rodelui.RodelAnglerJournalScreen");
            context.waitTicks(10);
            context.takeScreenshot("sdk_16_hh_angler_journal_dark");
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(10);
            context.takeScreenshot("sdk_17_hh_angler_journal_light");
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.gui.setScreen(null);
            });
            context.waitTicks(6);

            LOGGER.info("CROSS_MOD_SDK_V04_PASS: Rodel UI + WorldMap + TerraVista + HearthAndHarvest verified cleanly on Vulkan 1.4!");
        } finally {
            context.runOnClient(mc -> {
                if (mc.level != null) {
                    mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                }
            });
            context.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null, 600);
            context.waitTicks(6);
            context.runOnClient(mc -> mc.gui.setScreen(new TitleScreen()));
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(4);
        }
    }

    private static void openBlockMenu(ClientGameTestContext context, BlockPos pos, String expectedScreenClass) {
        var future = context.computeOnClient(mc -> {
            IntegratedServer server = mc.getSingleplayerServer();
            return server.submit(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                BlockEntity be = player.level().getBlockEntity(pos);
                check(be instanceof MenuProvider, "BlockEntity at " + pos + " must implement MenuProvider");
                player.openMenu((MenuProvider) be);
            });
        });
        context.waitFor(mc -> future.isDone(), 300);
        future.join();
        context.waitFor(
            mc -> mc.gui.screen() != null && expectedScreenClass.equals(mc.gui.screen().getClass().getName()),
            300
        );
    }

    private static void assertCurrentScreen(ClientGameTestContext context, String expectedScreenClass) {
        context.runOnClient(mc -> {
            String actual = mc.gui.screen() != null ? mc.gui.screen().getClass().getName() : "<null>";
            check(expectedScreenClass.equals(actual), "Expected screen " + expectedScreenClass + " to remain open, found " + actual);
        });
    }

    private static void openPlayerScreen(ClientGameTestContext context, String screenClassName) {
        context.runOnClient(mc -> {
            try {
                Class<?> cls = Class.forName(screenClassName);
                Constructor<?> ctor = cls.getConstructor(Player.class);
                Screen scr = (Screen) ctor.newInstance(mc.player);
                check(!scr.isPauseScreen(), screenClassName + " must remain non-pausing");
                mc.gui.setScreen(scr);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        context.waitFor(
            mc -> mc.gui.screen() != null && screenClassName.equals(mc.gui.screen().getClass().getName()),
            200
        );
    }

    private static void closeCurrentScreen(ClientGameTestContext context) {
        context.runOnClient(mc -> mc.gui.setScreen(null));
        context.waitTicks(6);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void sendFishingHudPackets(ServerPlayer player, boolean active) {
        try {
            Class<?> netCls = Class.forName("io.github.richasy.hearthharvest.content.fishing.FishingNetworking");
            Class<?> reelCls = Class.forName("io.github.richasy.hearthharvest.content.fishing.FishingNetworking$ReelStatePayload");
            Object payload;
            if (active) {
                Constructor<?> ctor = reelCls.getConstructor(
                    boolean.class, String.class, float.class, float.class, float.class, float.class,
                    boolean.class, float.class, float.class, boolean.class, boolean.class, int.class
                );
                payload = ctor.newInstance(
                    true, "hearthharvest:bluefin_tuna", 0.58f, 0.55f, 0.28f, 0.68f,
                    true, 0.78f, 0.45f, false, false, 0xF5D26B
                );
            } else {
                payload = reelCls.getField("INACTIVE").get(null);
            }
            netCls.getMethod("sendReelState", ServerPlayer.class, reelCls).invoke(null, player, payload);

            if (active) {
                Class<?> gradeCls = Class.forName("io.github.richasy.hearthharvest.api.fishing.FishGrade");
                Class<?> variantCls = Class.forName("io.github.richasy.hearthharvest.api.fishing.FishVariant");
                Class<?> rarityCls = Class.forName("io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity");
                Method sendReveal = netCls.getMethod(
                    "sendRevealToast",
                    ServerPlayer.class, String.class, String.class, int.class,
                    gradeCls, variantCls, rarityCls, boolean.class
                );
                sendReveal.invoke(
                    null,
                    player,
                    "",
                    "hearthharvest:bluefin_tuna",
                    112,
                    Enum.valueOf((Class<Enum>) gradeCls, "TROPHY"),
                    Enum.valueOf((Class<Enum>) variantCls, "LUMINOUS"),
                    Enum.valueOf((Class<Enum>) rarityCls, "LEGENDARY"),
                    true
                );
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed sending HearthAndHarvest fishing HUD packets", e);
        }
    }

    private static BlockPos[] setupHearthWorkstationsAndJournals(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos center = player.blockPosition();

        // Give player varied items so backpack occupancy & recipe craftability light up cleanly
        player.getInventory().setItem(0, new ItemStack(hhItem("beef_stew"), 2));
        player.getInventory().setItem(1, new ItemStack(hhItem("red_wine"), 4));
        player.getInventory().setItem(2, new ItemStack(hhItem("green_tea"), 3));
        player.getInventory().setItem(3, new ItemStack(Items.BOWL, 16));
        player.getInventory().setItem(4, new ItemStack(Items.GLASS_BOTTLE, 16));
        player.getInventory().setItem(5, new ItemStack(Items.BEEF, 8));
        player.getInventory().setItem(6, new ItemStack(Items.CARROT, 8));
        player.getInventory().setItem(7, new ItemStack(Items.POTATO, 8));
        player.getInventory().setItem(9, new ItemStack(hhItem("taste_journal")));
        player.getInventory().setItem(10, new ItemStack(hhItem("angler_journal")));
        player.inventoryMenu.broadcastChanges();

        // Keep all 7 stations within 2..3 blocks of player so AbstractContainerMenu#stillValid stays true.
        BlockPos potPos = center.offset(2, 1, -2);
        BlockPos kegPos = center.offset(2, 1, 0);
        BlockPos kettlePos = center.offset(2, 1, 2);
        BlockPos pondPos = center.offset(0, 0, 2);
        BlockPos tacklePos = center.offset(-2, 1, 2);
        BlockPos trapPos = center.offset(-2, 1, 0);
        BlockPos cagePos = center.offset(-2, 1, -2);

        // 1. Cooking Pot over lit Stove
        Block stove = hhBlock("stove");
        level.setBlock(potPos.below(), stove.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(potPos, hhBlock("cooking_pot").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity potBe = level.getBlockEntity(potPos);
        if (potBe instanceof net.minecraft.world.Container c) {
            c.setItem(0, new ItemStack(Items.BEEF, 3));
            c.setItem(1, new ItemStack(Items.CARROT, 3));
            c.setItem(2, new ItemStack(Items.POTATO, 3));
            c.setItem(6, new ItemStack(hhItem("beef_stew"), 2));
            c.setItem(7, new ItemStack(Items.BOWL, 4));
        }

        // 2. Keg over Packed Ice
        level.setBlock(kegPos.below(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(kegPos, hhBlock("keg").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity kegBe = level.getBlockEntity(kegPos);
        if (kegBe instanceof net.minecraft.world.Container c) {
            c.setItem(0, new ItemStack(Items.SWEET_BERRIES, 4));
            c.setItem(4, new ItemStack(Items.WATER_BUCKET));
            c.setItem(5, new ItemStack(hhItem("red_wine"), 2));
            c.setItem(6, new ItemStack(Items.GLASS_BOTTLE, 4));
        }

        // 3. Copper Kettle over lit Stove
        level.setBlock(kettlePos.below(), stove.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(kettlePos, hhBlock("kettle").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity kettleBe = level.getBlockEntity(kettlePos);
        if (kettleBe instanceof net.minecraft.world.Container c) {
            c.setItem(0, new ItemStack(Items.SUGAR, 4));
            c.setItem(2, new ItemStack(hhItem("green_tea"), 2));
            c.setItem(3, new ItemStack(Items.GLASS_BOTTLE, 4));
        }
        if (kettleBe != null) {
            try {
                kettleBe.getClass().getMethod("tryAddWater", int.class).invoke(kettleBe, 2);
            } catch (Exception ignored) {
            }
        }

        // 4. Ecology Pond Core
        level.setBlock(pondPos.below(), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pondPos, hhBlock("pond_core").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity pondBe = level.getBlockEntity(pondPos);
        if (pondBe instanceof net.minecraft.world.Container c) {
            c.setItem(1, new ItemStack(hhItem("koi"), 2));
            c.setItem(2, new ItemStack(hhItem("bluefin_tuna"), 1));
        }

        // 5. Tackle Box
        level.setBlock(tacklePos.below(), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(tacklePos, hhBlock("tackle_box").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity tackleBe = level.getBlockEntity(tacklePos);
        if (tackleBe instanceof net.minecraft.world.Container c) {
            c.setItem(0, new ItemStack(hhItem("bamboo_copper_rod")));
            c.setItem(1, new ItemStack(hhItem("barbed_steady_hook")));
            c.setItem(4, new ItemStack(hhItem("koi"), 3));
            c.setItem(5, new ItemStack(hhItem("bluefin_tuna"), 2));
        }

        // 6. Crab Trap
        level.setBlock(trapPos.below(), Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(trapPos, hhBlock("crab_trap").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity trapBe = level.getBlockEntity(trapPos);
        if (trapBe instanceof net.minecraft.world.Container c) {
            c.setItem(1, new ItemStack(Items.COD, 2));
            c.setItem(2, new ItemStack(hhItem("red_snapper"), 1));
        }

        // 7. Aquaculture Cage
        level.setBlock(cagePos.below(), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(cagePos, hhBlock("aquaculture_cage").defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity cageBe = level.getBlockEntity(cagePos);
        if (cageBe instanceof net.minecraft.world.Container c) {
            c.setItem(2, new ItemStack(hhItem("frost_salmon"), 2));
            c.setItem(3, new ItemStack(Items.SALMON, 3));
        }

        // Populate Taste Journal & Angler Journal data on the player for rich visual verification
        populateJournals(level, player);

        // Light stove blocks cleanly if LIT property exists
        try {
            var litProp = stove.getStateDefinition().getProperty("lit");
            if (litProp instanceof net.minecraft.world.level.block.state.properties.BooleanProperty bp) {
                level.setBlock(potPos.below(), stove.defaultBlockState().setValue(bp, true), Block.UPDATE_ALL);
                level.setBlock(kettlePos.below(), stove.defaultBlockState().setValue(bp, true), Block.UPDATE_ALL);
            }
        } catch (Exception ignored) {
        }
        return new BlockPos[] { potPos, kegPos, kettlePos, pondPos, tacklePos, trapPos, cagePos };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void populateJournals(ServerLevel level, ServerPlayer player) {
        try {
            Class<?> consumeCls = Class.forName("io.github.richasy.hearthharvest.content.culinary.CulinaryConsumptionService");
            Method handleFood = consumeCls.getMethod("handleFoodConsumed", Level.class, LivingEntity.class, ItemStack.class, boolean.class);
            String[] dishes = {
                "beef_stew", "corn_chowder", "bacon_sandwich", "green_tea",
                "apple_pie_slice", "red_wine", "mapo_tofu", "lemon_butter_snapper"
            };
            for (String dish : dishes) {
                Item item = hhItem(dish);
                if (item != Items.AIR) {
                    handleFood.invoke(null, level, player, new ItemStack(item), false);
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Optional taste journal seeding skipped: {}", e.getMessage());
        }
        try {
            Class<?> anglerCls = Class.forName("io.github.richasy.hearthharvest.content.fishing.AnglerJournalService");
            Class<?> recordCls = Class.forName("io.github.richasy.hearthharvest.api.fishing.FishRecord");
            Class<?> gradeCls = Class.forName("io.github.richasy.hearthharvest.api.fishing.FishGrade");
            Class<?> variantCls = Class.forName("io.github.richasy.hearthharvest.api.fishing.FishVariant");
            Method createDefault = recordCls.getMethod(
                "createDefault",
                String.class, gradeCls, variantCls, long.class, String.class
            );
            Method recordCatch = anglerCls.getMethod("recordCatch", ServerPlayer.class, recordCls);
            Method recordHomeBred = anglerCls.getMethod("recordHomeBred", ServerPlayer.class, String.class);
            Method unlockClue = anglerCls.getMethod("unlockClue", ServerPlayer.class, String.class);
            Method recordCurio = anglerCls.getMethod("recordCurio", ServerPlayer.class, String.class);

            Object trophy = Enum.valueOf((Class<Enum>) gradeCls, "TROPHY");
            Object plump = Enum.valueOf((Class<Enum>) gradeCls, "PLUMP");
            Object standard = Enum.valueOf((Class<Enum>) gradeCls, "STANDARD");
            Object normal = Enum.valueOf((Class<Enum>) variantCls, "NORMAL");
            Object golden = Enum.valueOf((Class<Enum>) variantCls, "GOLDEN");
            Object luminous = Enum.valueOf((Class<Enum>) variantCls, "LUMINOUS");
            Object aberrant = Enum.valueOf((Class<Enum>) variantCls, "ABERRANT");

            recordCatch.invoke(null, player, createDefault.invoke(null, "hearthharvest:koi", trophy, golden, 1L, "Player0"));
            recordHomeBred.invoke(null, player, "hearthharvest:koi");
            recordCatch.invoke(null, player, createDefault.invoke(null, "hearthharvest:bluefin_tuna", trophy, luminous, 1L, "Player0"));
            recordCatch.invoke(null, player, createDefault.invoke(null, "hearthharvest:frost_salmon", plump, normal, 1L, "Player0"));
            recordCatch.invoke(null, player, createDefault.invoke(null, "hearthharvest:abyssal_flounder", trophy, aberrant, 1L, "Player0"));
            recordCatch.invoke(null, player, createDefault.invoke(null, "hearthharvest:magma_carp", standard, normal, 1L, "Player0"));
            recordCatch.invoke(null, player, createDefault.invoke(null, "hearthharvest:chorus_koi", trophy, luminous, 1L, "Player0"));
            recordHomeBred.invoke(null, player, "hearthharvest:chorus_koi");

            unlockClue.invoke(null, player, "hearthharvest:river_trout");
            unlockClue.invoke(null, player, "hearthharvest:crystal_cavefish");
            recordCurio.invoke(null, player, "hearthharvest:white_pearl");
            recordCurio.invoke(null, player, "hearthharvest:black_pearl");
            recordCurio.invoke(null, player, "hearthharvest:neptune_pearl");
        } catch (Exception e) {
            LOGGER.warn("Optional angler journal seeding skipped: {}", e.getMessage());
        }
    }

    private static Block hhBlock(String path) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("hearthharvest", path))
            .orElseThrow(() -> new AssertionError("Missing HearthAndHarvest block: " + path));
    }

    private static Item hhItem(String path) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("hearthharvest", path))
            .orElse(Items.AIR);
    }

    private static boolean invokeBoolean(Object target, String methodName) {
        try {
            return Boolean.TRUE.equals(target.getClass().getMethod(methodName).invoke(target));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void invokeVoid(Object target, String methodName) {
        try {
            target.getClass().getMethod(methodName).invoke(target);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("RodelCrossModSdkE2eSuite failed: " + message);
        }
    }
}

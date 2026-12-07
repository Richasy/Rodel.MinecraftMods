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
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.hud.RodelChatScreen;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * End-to-end Vulkan 1.4 verification proving conditional Rodel UI adoption across
 * World Reroll, BetterTools, and Rodel AI when loaded alongside {@code rodel_ui}.
 */
final class RodelExternalModsCompatE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelExternalCompatE2E");

    private RodelExternalModsCompatE2eSuite() {}

    static void run(ClientGameTestContext context, double scaleX, double scaleY) {
        FabricLoader loader = FabricLoader.getInstance();
        check(loader.isModLoaded("rodel_ui_runtime"), "rodel_ui_runtime must be loaded");
        check(loader.isModLoaded("rodel_ui"), "rodel_ui must be loaded");
        check(loader.isModLoaded("worldreroll"), "worldreroll must be loaded in mods/ for compat suite");
        check(loader.isModLoaded("bettertools"), "bettertools must be loaded in mods/ for compat suite");
        check(loader.isModLoaded("rodel_ai"), "rodel_ai must be loaded in mods/ for compat suite");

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
        context.waitTicks(10);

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
        context.waitTicks(8);

        double curScaleX = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth()
        );
        double curScaleY = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight()
        );
        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);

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
        context.waitTicks(18);

        try {
            // Give the player a richly stocked BetterTools Tool Cube in hotbar slot 0 (inventory slot 36).
            var giveFuture = context.computeOnClient(mc -> {
                IntegratedServer server = mc.getSingleplayerServer();
                return server.submit(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    ItemStack cube = buildStockedToolCube();
                    player.getInventory().setItem(0, cube);
                    player.inventoryMenu.broadcastChanges();
                });
            });
            context.waitFor(mc -> giveFuture.isDone(), 400);
            giveFuture.join();
            context.waitTicks(8);

            // 1. Pause Menu Extensions (World Reroll + Rodel AI integrated natively into RodelPauseScreen)
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.gui.setScreen(new PauseScreen(true));
            });
            context.waitForScreen(RodelPauseScreen.class);
            context.waitTicks(12);
            context.runOnClient(mc -> {
                RodelPauseScreen pause = (RodelPauseScreen) mc.gui.screen();
                check(pause.uiRoot().findById("pause-ext-worldreroll-reroll") != null,
                    "Missing World Reroll extension in RodelPauseScreen");
                check(pause.uiRoot().findById("pause-ext-rodel-ai-assistant") != null,
                    "Missing Rodel AI extension in RodelPauseScreen");
                boolean hasVanillaButton = pause.children().stream().anyMatch(Button.class::isInstance);
                check(!hasVanillaButton, "RodelPauseScreen must not accumulate orphan vanilla buttons from adapted mods");
            });
            context.takeScreenshot("compat_01_pause_dark");

            context.runOnClient(mc -> ((RodelPauseScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(12);
            context.takeScreenshot("compat_02_pause_light");
            context.runOnClient(mc -> ((RodelPauseScreen) mc.gui.screen()).setThemeMode(ThemeMode.DARK));
            context.waitTicks(8);

            // 2. World Reroll Screens (Settings -> Confirm -> Progress -> Config)
            clickPauseExtension(context, "pause-ext-worldreroll-reroll", curScaleX, curScaleY);
            context.waitTicks(10);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "dev.richasy.worldreroll.rodelui.RodelRerollSettingsScreen"
            ));
            context.takeScreenshot("compat_03_wr_settings_dark");

            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(10);
            context.takeScreenshot("compat_04_wr_settings_light");
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
            context.waitTicks(6);

            // Click Continue on RodelRerollSettingsScreen -> RodelRerollConfirmScreen
            context.runOnClient(mc -> {
                try {
                    Method openConfirm = Class.forName("dev.richasy.worldreroll.RerollSettingsScreen")
                        .getDeclaredMethod("openConfirm");
                    openConfirm.setAccessible(true);
                    openConfirm.invoke(mc.gui.screen());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            context.waitTicks(10);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "dev.richasy.worldreroll.rodelui.RodelRerollConfirmScreen"
            ));
            context.takeScreenshot("compat_05_wr_confirm_dark");

            // Open RodelVillageProgressScreen (must keep isPauseScreen() == false)
            context.runOnClient(mc -> {
                try {
                    Class<?> cls = Class.forName("dev.richasy.worldreroll.VillageProgressScreen");
                    Method create = cls.getDeclaredMethod("create", Component.class, Runnable.class);
                    create.setAccessible(true);
                    Screen progress = (Screen) create.invoke(
                        null,
                        Component.translatable("worldreroll.locating"),
                        (Runnable) () -> mc.gui.setScreen(null)
                    );
                    check(!progress.isPauseScreen(), "RodelVillageProgressScreen must remain non-pausing");
                    mc.gui.setScreen(progress);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            context.waitTicks(10);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "dev.richasy.worldreroll.rodelui.RodelVillageProgressScreen"
            ));
            context.takeScreenshot("compat_06_wr_progress_dark");

            // Open World Reroll Config
            context.runOnClient(mc -> {
                try {
                    Method create = Class.forName("dev.richasy.worldreroll.RerollClientConfig")
                        .getMethod("create", Screen.class);
                    mc.gui.setScreen((Screen) create.invoke(null, new Object[]{null}));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            context.waitTicks(10);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "dev.richasy.worldreroll.rodelui.RodelRerollConfigScreen"
            ));
            context.takeScreenshot("compat_07_wr_config_dark");

            // 3. BetterTools Tool Cube Tooltip (Dark & Light) inside RodelInventoryScreen + CubeClientConfig
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.gui.setScreen(new InventoryScreen(mc.player));
            });
            context.waitForScreen(RodelInventoryScreen.class);
            context.waitTicks(10);
            Rect slotRect = context.computeOnClient(mc -> {
                RodelInventoryScreen inv = (RodelInventoryScreen) mc.gui.screen();
                return inv.spatialSlotRectGui(36);
            });
            check(slotRect != null && !slotRect.isEmpty(), "Missing spatial rect for hotbar slot 36");
            context.getInput().setCursorPos(
                (slotRect.x() + slotRect.width() * 0.5) * curScaleX,
                (slotRect.y() + slotRect.height() * 0.5) * curScaleY
            );
            context.waitTicks(6);
            // Scroll once over the Tool Cube slot to select slot 0 and surface the floating detail bubble.
            context.getInput().scroll(0.0, -1.0);
            context.waitTicks(10);
            context.takeScreenshot("compat_08_bt_tooltip_dark");

            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(12);
            context.takeScreenshot("compat_09_bt_tooltip_light");

            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                try {
                    Method create = Class.forName("io.github.richasy.bettertools.client.CubeClientConfig")
                        .getMethod("create", Screen.class);
                    mc.gui.setScreen((Screen) create.invoke(null, new Object[]{null}));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            context.waitTicks(10);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "io.github.richasy.bettertools.client.rodelui.RodelCubeConfigScreen"
            ));
            context.takeScreenshot("compat_10_bt_config_dark");

            // 4. Rodel AI Chat Keep-Open on RodelChatScreen + Right-Docked RodelAiChatScreen + Config
            context.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
            context.waitForScreen(RodelChatScreen.class);
            context.waitTicks(6);
            context.runOnClient(mc -> {
                RodelChatScreen chat = (RodelChatScreen) mc.gui.screen();
                chat.chatView().input().text("/rai 测试条件接入");
                chat.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
                check(mc.gui.screen() == chat, "Submitting /rai <msg> must keep RodelChatScreen open");
                check(chat.chatView().input().text().isEmpty(), "Submitted /rai command must clear chat input");
                // Bare /rai opens RodelAiChatScreen and must NOT be clobbered by RodelChatScreen closing.
                chat.chatView().input().text("/rai");
                chat.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
            });
            context.waitTicks(12);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "io.github.richasy.rodel.ai.RodelAiChatScreen"
            ));
            context.takeScreenshot("compat_11_ai_drawer_dark");

            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(12);
            context.takeScreenshot("compat_12_ai_drawer_light");

            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                try {
                    Method create = Class.forName("io.github.richasy.rodel.ai.AiClientConfig")
                        .getMethod("create", Screen.class);
                    mc.gui.setScreen((Screen) create.invoke(null, new Object[]{null}));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            context.waitTicks(10);
            context.runOnClient(mc -> checkScreenClass(
                mc.gui.screen(),
                "io.github.richasy.rodel.ai.RodelAiConfigScreen"
            ));
            context.takeScreenshot("compat_13_ai_config_dark");

            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.waitTicks(4);
            LOGGER.info("EXTERNAL_MODS_COMPAT_PASS: All 3 launcher mods rendered cleanly via Rodel UI on Vulkan 1.4!");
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

    private static void clickPauseExtension(ClientGameTestContext context, String nodeId, double scaleX, double scaleY) {
        Rect bounds = context.computeOnClient(mc -> {
            RodelPauseScreen pause = (RodelPauseScreen) mc.gui.screen();
            UiNode<?> node = pause.uiRoot().findById(nodeId);
            check(node != null, "Missing pause extension node: " + nodeId);
            return node.bounds();
        });
        context.getInput().setCursorPos(
            (bounds.x() + bounds.width() * 0.5) * RodelScreenHost.DESIGN_SCALE * scaleX,
            (bounds.y() + bounds.height() * 0.5) * RodelScreenHost.DESIGN_SCALE * scaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    @SuppressWarnings("unchecked")
    private static ItemStack buildStockedToolCube() {
        try {
            Class<?> btClass = Class.forName("io.github.richasy.bettertools.BetterTools");
            Class<?> stateClass = Class.forName("io.github.richasy.bettertools.CubeState");
            Item cubeItem = (Item) btClass.getField("CUBE").get(null);
            DataComponentType<Object> stateType = (DataComponentType<Object>) btClass.getField("STATE").get(null);

            ItemStack cube = new ItemStack(cubeItem);
            NonNullList<ItemStack> items = NonNullList.withSize(11, ItemStack.EMPTY);
            ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
            pick.setDamageValue(420);
            items.set(0, pick);
            items.set(1, new ItemStack(Items.DIAMOND_AXE));
            items.set(2, new ItemStack(Items.DIAMOND_SHOVEL));
            items.set(3, new ItemStack(Items.DIAMOND_SWORD));
            items.set(4, new ItemStack(Items.DIAMOND_HOE));
            items.set(5, new ItemStack(Items.IRON_PICKAXE));
            items.set(8, new ItemStack(Items.IRON_SWORD));
            items.set(10, new ItemStack(cubeItem));

            Constructor<?> ctor = stateClass.getConstructor(
                ItemContainerContents.class, int.class, int.class, int.class, UUID.class
            );
            Object state = ctor.newInstance(ItemContainerContents.fromItems(items), -1, -1, 0, UUID.randomUUID());
            cube.set(stateType, state);
            return cube;
        } catch (Exception e) {
            throw new RuntimeException("Failed to build stocked BetterTools Tool Cube", e);
        }
    }

    private static void checkScreenClass(Screen screen, String expectedName) {
        if (screen == null || !expectedName.equals(screen.getClass().getName())) {
            throw new AssertionError("Expected screen " + expectedName + " but got "
                + (screen == null ? "null" : screen.getClass().getName()));
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}

package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelCraftingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.render.RodelTooltipRenderer;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

/**
 * Real-GPU E2E verification suite for Rodel UI's native JEI Companion Dock and native two-pane
 * Recipe Studio powered by JEI Core ({@code jei-26.3-fabric}) across Survival Inventory, Search &amp;
 * Bookmarks tabs, Crafting &amp; Smelting Recipes, Workstation Transfer, and Dark / Light /
 * High-Contrast themes.
 */
final class RodelJeiOverhaulE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelJeiOverhaulE2E");

    private RodelJeiOverhaulE2eSuite() {}

    static void run(ClientGameTestContext context, double scaleX, double scaleY, String backendTag) {
        FabricLoader loader = FabricLoader.getInstance();
        check(loader.isModLoaded("rodel_ui"), "rodel_ui must be loaded");
        check(loader.isModLoaded("jei"), "JEI must be loaded via -Drodel.gametest.extraMods for jei_overhaul suite");
        check(RodelJeiBridge.isOverhaulActive(), "RodelJeiBridge.isOverhaulActive() must be true");

        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setImmersiveCameraEnabled(true);
            cfg.setImmersiveInventoryEnabled(true);
            cfg.setImmersiveWorkstationsEnabled(true);
            RodelOverhaulConfig.get().setJeiOverhaulEnabled(true);
            mc.options.highContrast().set(false);
            if (mc.gui.screen() instanceof RodelTitleScreen ts) {
                ts.setThemeMode(ThemeMode.DARK, true);
                ts.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            }
        });
        context.waitTicks(8);

        // Enter a fresh singleplayer world so JEI Core loads full vanilla recipes & ingredients.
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
        context.waitTicks(8);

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

        // Wait for JEI Core runtime to become available.
        context.waitFor(mc -> getJeiRuntime() != null, 600);
        context.waitTicks(12);

        final BlockPos[] tablePosHolder = new BlockPos[1];
        try {
            var setupFuture = context.computeOnClient(mc -> {
                IntegratedServer server = mc.getSingleplayerServer();
                return server.submit(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    ServerLevel level = player.level();
                    BlockPos base = player.blockPosition();
                    for (int dx = -4; dx <= 4; dx++) {
                        for (int dz = -4; dz <= 4; dz++) {
                            for (int dy = 0; dy <= 3; dy++) {
                                BlockPos p = base.offset(dx, dy, dz);
                                if (!level.getBlockState(p).isAir()) {
                                    level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                                }
                            }
                            BlockPos floor = base.offset(dx, -1, dz);
                            if (level.getBlockState(floor).isAir()) {
                                level.setBlockAndUpdate(floor, Blocks.GRASS_BLOCK.defaultBlockState());
                            }
                        }
                    }
                    BlockPos tablePos = base.offset(0, 0, -2);
                    level.setBlockAndUpdate(tablePos, Blocks.CRAFTING_TABLE.defaultBlockState());
                    tablePosHolder[0] = tablePos;

                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
                    player.getInventory().setItem(1, new ItemStack(Items.DIAMOND_SWORD));
                    player.getInventory().setItem(2, new ItemStack(Items.TORCH, 32));
                    player.getInventory().setItem(3, new ItemStack(Items.COOKED_BEEF, 16));
                    player.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 12));
                    player.getInventory().setItem(10, new ItemStack(Items.STICK, 24));
                    player.getInventory().setItem(11, new ItemStack(Items.RAW_IRON, 16));
                    player.getInventory().setItem(12, new ItemStack(Items.COAL, 32));
                    player.inventoryMenu.broadcastChanges();
                });
            });
            context.waitFor(mc -> setupFuture.isDone(), 400);
            setupFuture.join();
            context.waitTicks(10);

            // Seed JEI bookmarks cleanly via public IBookmarkManager API.
            context.runOnClient(mc -> {
                mc.gui.toastManager().clear();
                seedJeiBookmarks(List.of(
                    new ItemStack(Items.DIAMOND_PICKAXE),
                    new ItemStack(Items.FURNACE),
                    new ItemStack(Items.CRAFTING_TABLE),
                    new ItemStack(Items.ENCHANTING_TABLE),
                    new ItemStack(Items.BREWING_STAND),
                    new ItemStack(Items.ANVIL),
                    new ItemStack(Items.SMITHING_TABLE),
                    new ItemStack(Items.STONECUTTER)
                ));
            });

            // =====================================================================
            // 1. Survival Inventory + Native Rodel Companion Dock (Dark / Light / HC)
            // =====================================================================
            context.runOnClient(mc -> {
                mc.gui.toastManager().clear();
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.gui.setScreen(new InventoryScreen(mc.player));
            });
            context.waitForScreen(RodelInventoryScreen.class);
            context.waitTicks(24);

            context.runOnClient(mc -> {
                RodelInventoryScreen inv = (RodelInventoryScreen) mc.gui.screen();
                check(isNativeDockVisible(), "Native RodelJeiDockOverlay must be visible on RodelInventoryScreen");
                int rightGap = inv.width - (inv.leftPos + inv.imageWidth);
                LOGGER.info(
                    "RodelInventoryScreen geometry: width={}, leftPos={}, imageWidth={}, rightGap={}",
                    inv.width,
                    inv.leftPos,
                    inv.imageWidth,
                    rightGap
                );
                check(rightGap >= 110, "Expected >= 110 GUI px right gutter for Rodel JEI Dock, got " + rightGap);
            });

            // Hover over a carved slot inside our native right dock to verify Reveal + Rodel tooltip.
            double[] hoverDockPt = context.computeOnClient(mc -> {
                Screen scr = mc.gui.screen();
                return new double[] {
                    (scr.width - 70.0) * curScaleX,
                    118.0 * curScaleY
                };
            });
            context.getInput().setCursorPos(hoverDockPt[0], hoverDockPt[1]);
            context.waitTicks(8);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_01_" + backendTag + "_inv_dock_dark"));

            context.runOnClient(mc -> {
                mc.gui.toastManager().clear();
                RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            });
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_02_" + backendTag + "_inv_dock_light"));

            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.options.highContrast().set(true);
            });
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_03_" + backendTag + "_inv_dock_hc"));

            context.runOnClient(mc -> mc.options.highContrast().set(false));
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
            context.waitTicks(10);

            // =====================================================================
            // 2. Native Rodel Search Filter (FreeType MiSans) + Bookmarks Tab
            // =====================================================================
            context.runOnClient(mc -> {
                boolean zh = mc.getLanguageManager().getSelected().toLowerCase(java.util.Locale.ROOT).startsWith("zh");
                setJeiFilterText(zh ? "钻石" : "diamond");
                setNativeDockTab("CATALOG");
            });
            context.getInput().setCursorPos(320.0 * curScaleX, 14.0 * curScaleY);
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_04_" + backendTag + "_dock_search_dark"));

            // Switch to Bookmarks (收藏) tab in Light mode to showcase saved items!
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
                setJeiFilterText("");
                setNativeDockTab("BOOKMARKS");
            });
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_05_" + backendTag + "_dock_bookmarks_light"));

            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                setJeiFilterText("");
                setNativeDockTab("CATALOG");
            });
            context.waitTicks(8);

            // =====================================================================
            // 3. Native RodelRecipeStudioScreen — Crafting (Adaptive Height + Left Rail + Companion Dock)
            // =====================================================================
            context.runOnClient(mc -> showJeiRecipesFor(new ItemStack(Items.DIAMOND_PICKAXE)));
            context.waitFor(
                mc -> mc.gui.screen() != null
                    && "io.github.richasy.rodel.ui.mc.compat.jei.RodelRecipeStudioScreen"
                        .equals(mc.gui.screen().getClass().getName()),
                200
            );
            context.waitTicks(12);
            context.runOnClient(mc -> check(
                RodelTooltipRenderer.isScreenOptedIn(mc.gui.screen()),
                "RodelRecipeStudioScreen must be opted into RodelTooltipRenderer"
            ));
            context.getInput().setCursorPos(320.0 * curScaleX, 14.0 * curScaleY);
            context.waitTicks(6);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_06_" + backendTag + "_studio_crafting_dark"));

            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_07_" + backendTag + "_studio_crafting_light"));

            // =====================================================================
            // 4. Native RodelRecipeStudioScreen — Smelting (2-Column Cards + Flame + Arrow + MiSans XP/Time)
            // =====================================================================
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                showJeiRecipesFor(new ItemStack(Items.IRON_INGOT));
            });
            context.waitTicks(12);
            context.runOnClient(mc -> {
                boolean switched = selectNativeStudioCategory(mc.gui.screen(), "smelting");
                check(switched, "Expected to switch RodelRecipeStudioScreen to smelting category for Iron Ingot");
            });
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_08_" + backendTag + "_studio_smelting_dark"));

            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_09_" + backendTag + "_studio_smelting_light"));

            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                mc.options.highContrast().set(true);
            });
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
            context.waitTicks(10);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_10_" + backendTag + "_studio_smelting_hc"));

            context.runOnClient(mc -> mc.options.highContrast().set(false));
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
            context.waitTicks(8);

            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.waitTicks(8);

            // =====================================================================
            // 5. RodelCraftingScreen + Companion Dock + Recipe Transfer Readiness
            // =====================================================================
            context.runOnClient(mc -> {
                IntegratedServer server = mc.getSingleplayerServer();
                BlockPos tp = tablePosHolder[0];
                if (server != null && tp != null) {
                    server.execute(() -> {
                        ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
                        ServerLevel lvl = sp.level();
                        sp.openMenu(new SimpleMenuProvider(
                            (syncId, inv, p) -> new CraftingMenu(syncId, inv, ContainerLevelAccess.create(lvl, tp)),
                            Component.translatable("container.crafting")
                        ));
                    });
                }
            });
            context.waitForScreen(RodelCraftingScreen.class);
            context.waitTicks(24);
            context.runOnClient(mc -> {
                RodelCraftingScreen cs = (RodelCraftingScreen) mc.gui.screen();
                check(isNativeDockVisible(), "Native RodelJeiDockOverlay must be visible on RodelCraftingScreen");
                int rightGap = cs.width - (cs.leftPos + cs.imageWidth);
                check(rightGap >= 110, "Expected >= 110 GUI px right gutter on RodelCraftingScreen, got " + rightGap);
            });
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_11_" + backendTag + "_crafting_dock_dark"));

            // Open Recipe Studio from Crafting Table so the green + Transfer button is active!
            context.runOnClient(mc -> showJeiRecipesFor(new ItemStack(Items.DIAMOND_PICKAXE)));
            context.waitFor(
                mc -> mc.gui.screen() != null
                    && "io.github.richasy.rodel.ui.mc.compat.jei.RodelRecipeStudioScreen"
                        .equals(mc.gui.screen().getClass().getName()),
                200
            );
            context.waitTicks(12);
            LOGGER.info("Captured: {}", context.takeScreenshot("jei_12_" + backendTag + "_studio_transfer_ready_dark"));

            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.waitTicks(6);
            LOGGER.info("JEI_NATIVE_STUDIO_PASS ({}) — all native Rodel JEI Dock & Recipe Studio checks passed!", backendTag);
        } finally {
            context.runOnClient(mc -> {
                mc.options.highContrast().set(false);
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                if (mc.level != null) {
                    mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                }
            });
            context.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null, 600);
            context.waitTicks(6);
            context.runOnClient(mc -> mc.gui.setScreen(new TitleScreen()));
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(6);
        }
    }

    private static Object getJeiRuntime() {
        try {
            Class<?> hooks = Class.forName("io.github.richasy.rodel.ui.mc.compat.jei.JeiRuntimeHooks");
            return hooks.getMethod("runtime").invoke(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isNativeDockVisible() {
        try {
            Class<?> dockCls = Class.forName("io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiDockOverlay");
            Object dock = dockCls.getMethod("get").invoke(null);
            return Boolean.TRUE.equals(dockCls.getMethod("isVisible").invoke(dock));
        } catch (Throwable t) {
            throw new RuntimeException("Failed checking RodelJeiDockOverlay.isVisible()", t);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setNativeDockTab(String enumName) {
        try {
            Class<?> dockCls = Class.forName("io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiDockOverlay");
            Class<? extends Enum> tabCls = (Class<? extends Enum>) Class.forName(
                "io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiDockOverlay$DockTab"
            );
            Object dock = dockCls.getMethod("get").invoke(null);
            Object tab = Enum.valueOf(tabCls, enumName);
            dockCls.getMethod("setActiveTab", tabCls).invoke(dock, tab);
        } catch (Throwable t) {
            throw new RuntimeException("Failed setting dock tab to " + enumName, t);
        }
    }

    private static boolean selectNativeStudioCategory(Screen screen, String fragment) {
        try {
            Method m = screen.getClass().getMethod("selectCategoryByUidFragment", String.class);
            return Boolean.TRUE.equals(m.invoke(screen, fragment));
        } catch (Throwable t) {
            throw new RuntimeException("Failed selecting native studio category " + fragment, t);
        }
    }

    private static void setJeiFilterText(String text) {
        try {
            Object rt = getJeiRuntime();
            if (rt == null) {
                return;
            }
            Object filter = rt.getClass().getMethod("getIngredientFilter").invoke(rt);
            filter.getClass().getMethod("setFilterText", String.class).invoke(filter, text);
        } catch (Throwable t) {
            throw new RuntimeException("Failed setting JEI filter text", t);
        }
    }

    private static void seedJeiBookmarks(List<ItemStack> stacks) {
        try {
            Object rt = getJeiRuntime();
            if (rt == null) {
                return;
            }
            Object bookmarkManager = rt.getClass().getMethod("getBookmarkManager").invoke(rt);
            Object ingredientManager = rt.getClass().getMethod("getIngredientManager").invoke(rt);
            Class<?> vanillaTypes = Class.forName("mezz.jei.api.constants.VanillaTypes");
            Object itemStackType = vanillaTypes.getField("ITEM_STACK").get(null);
            Class<?> ingredientTypeIface = Class.forName("mezz.jei.api.ingredients.IIngredientType");
            Class<?> typedIface = Class.forName("mezz.jei.api.ingredients.ITypedIngredient");
            Method createTyped = ingredientManager.getClass().getMethod(
                "createTypedIngredient",
                ingredientTypeIface,
                Object.class
            );
            Method addBookmark = bookmarkManager.getClass().getMethod("add", typedIface);
            for (ItemStack stack : stacks) {
                Optional<?> typedOpt = (Optional<?>) createTyped.invoke(ingredientManager, itemStackType, stack);
                if (typedOpt.isPresent()) {
                    addBookmark.invoke(bookmarkManager, typedOpt.get());
                }
            }
        } catch (Throwable t) {
            throw new RuntimeException("Failed seeding JEI bookmarks via IBookmarkManager", t);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void showJeiRecipesFor(ItemStack stack) {
        try {
            Object rt = getJeiRuntime();
            check(rt != null, "JEI runtime unavailable when opening RodelRecipeStudioScreen");
            Object jeiHelpers = rt.getClass().getMethod("getJeiHelpers").invoke(rt);
            Object focusFactory = jeiHelpers.getClass().getMethod("getFocusFactory").invoke(jeiHelpers);
            Class<? extends Enum> recipeRole = (Class<? extends Enum>) Class.forName("mezz.jei.api.recipe.RecipeIngredientRole");
            Object outputRole = Enum.valueOf(recipeRole, "OUTPUT");
            Class<?> vanillaTypes = Class.forName("mezz.jei.api.constants.VanillaTypes");
            Object itemStackType = vanillaTypes.getField("ITEM_STACK").get(null);
            Class<?> ingredientTypeIface = Class.forName("mezz.jei.api.ingredients.IIngredientType");
            Method createFocus = focusFactory.getClass().getMethod(
                "createFocus",
                recipeRole,
                ingredientTypeIface,
                Object.class
            );
            Object focus = createFocus.invoke(focusFactory, outputRole, itemStackType, stack);
            Object recipesGui = rt.getClass().getMethod("getRecipesGui").invoke(rt);
            Class<?> iFocusIface = Class.forName("mezz.jei.api.recipe.IFocus");
            recipesGui.getClass().getMethod("show", iFocusIface).invoke(recipesGui, focus);
        } catch (Throwable t) {
            throw new RuntimeException("Failed opening RodelRecipeStudioScreen for " + stack, t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}

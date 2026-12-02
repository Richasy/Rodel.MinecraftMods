package io.github.richasy.hearthharvest.nativetest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.client.screen.ClientRecipeBookCache;
import io.github.richasy.hearthharvest.client.screen.CookingPotScreen;
import io.github.richasy.hearthharvest.content.building.CanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.CheeseWheelBlock;
import io.github.richasy.hearthharvest.content.culinary.FilledCopperCupItem;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.recipe.CopperCupPouringRecipe;
import io.github.richasy.hearthharvest.content.recipe.FoodServingRecipe;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.tool.BackstabbingEnchantment;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlock;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlockEntity;
import io.github.richasy.hearthharvest.content.agriculture.FruitTreeLeavesBlock;
import io.github.richasy.hearthharvest.content.agriculture.ScarecrowBlock;
import io.github.richasy.hearthharvest.content.agriculture.TeaBushBlock;
import io.github.richasy.hearthharvest.content.agriculture.WoodenTrellisBlock;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import io.github.richasy.hearthharvest.content.workstation.BasketBlock;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlockEntity;
import io.github.richasy.hearthharvest.integration.ChefVillagerIntegration;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Packaged-JAR acceptance harness launched through a real launcher (Rodel.MinecraftLauncher)
 * when {@code -Dhearthharvest.test.result=<path>} is supplied.
 */
public final class NativeAcceptanceClient implements ClientModInitializer {
    private static final int MAX_TICKS = 1800;

    private enum Phase {
        WAIT_TITLE,
        CREATING_WORLD,
        WAIT_WORLD,
        SETUP_SERVER,
        WAIT_RENDER,
        CAPTURING,
        OPEN_POT_GUI,
        WAIT_POT_GUI,
        CAPTURING_POT_GUI,
        DONE
    }

    private Phase phase = Phase.WAIT_TITLE;
    private int ticks;
    private int renderWaitTicks;
    private BlockPos cookingPotPos;
    private final JsonObject report = new JsonObject();
    private final AtomicBoolean serverReady = new AtomicBoolean(false);
    private volatile String serverError;

    @Override
    public void onInitializeClient() {
        String v05PhotoDir = System.getProperty("hearthharvest.v05photo.dir");
        if (v05PhotoDir != null && !v05PhotoDir.isBlank()) {
            new V05PhotoShooter().register(Path.of(v05PhotoDir));
            return;
        }
        String photoDirProp = System.getProperty("hearthharvest.photo.dir");
        if (photoDirProp != null && !photoDirProp.isBlank()) {
            new Phase3PhotoShooter().register(Path.of(photoDirProp));
            return;
        }
        String resultProp = System.getProperty("hearthharvest.test.result");
        if (resultProp == null || resultProp.isBlank()) {
            return;
        }
        Path resultPath = Path.of(resultProp);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc, resultPath));
    }

    private void tick(Minecraft mc, Path resultPath) {
        if (phase == Phase.DONE) {
            return;
        }
        ticks++;
        if (ticks > MAX_TICKS) {
            fail(mc, resultPath, "Timed out in phase " + phase);
            return;
        }
        try {
            switch (phase) {
                case WAIT_TITLE -> {
                    if (mc.gui.screen() instanceof TitleScreen) {
                        mc.options.pauseOnLostFocus = false;
                        mc.options.guiScale().set(3);
                        mc.getWindow().setWindowed(1280, 800);
                        LevelSettings settings = new LevelSettings(
                            "hh_native_e2e",
                            GameType.CREATIVE,
                            new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false),
                            true,
                            WorldDataConfiguration.DEFAULT
                        );
                        phase = Phase.CREATING_WORLD;
                        mc.createWorldOpenFlows().createFreshLevel(
                            "hh_native_e2e_" + System.currentTimeMillis(),
                            settings,
                            WorldOptions.testWorldWithRandomSeed(),
                            WorldPresets::createTestWorldDimensions,
                            null
                        );
                    }
                }
                case CREATING_WORLD -> {
                    if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) {
                        phase = Phase.WAIT_WORLD;
                    }
                }
                case WAIT_WORLD -> {
                    IntegratedServer server = mc.getSingleplayerServer();
                    if (server != null && !server.getPlayerList().getPlayers().isEmpty() && mc.gui.screen() == null) {
                        phase = Phase.SETUP_SERVER;
                        runServerVerification(server);
                    }
                }
                case SETUP_SERVER -> {
                    if (serverError != null) {
                        fail(mc, resultPath, serverError);
                        return;
                    }
                    if (serverReady.get() && mc.player != null) {
                        mc.player.setYRot(180.0F);
                        mc.player.setXRot(25.0F);
                        mc.player.yHeadRot = 180.0F;
                        phase = Phase.WAIT_RENDER;
                        renderWaitTicks = 0;
                    }
                }
                case WAIT_RENDER -> {
                    if (mc.player != null) {
                        mc.player.setYRot(180.0F);
                        mc.player.setXRot(25.0F);
                        mc.player.yHeadRot = 180.0F;
                    }
                    renderWaitTicks++;
                    if (renderWaitTicks >= 25) {
                        phase = Phase.CAPTURING;
                        String langCode = mc.getLanguageManager().getSelected();
                        String tabTitle = Component.translatable("itemGroup.hearthharvest").getString();
                        String potTitle = Component.translatable("block.hearthharvest.cooking_pot").getString();
                        String journalTitle = Component.translatable("item.hearthharvest.taste_journal").getString();
                        String platedTitle = Component.translatable("block.hearthharvest.plated_dish").getString();
                        String kegTitle = Component.translatable("block.hearthharvest.keg").getString();
                        String kettleTitle = Component.translatable("block.hearthharvest.kettle").getString();
                        String chefTitle = Component.translatable("entity.minecraft.villager.hearthharvest.chef").getString();
                        String paleCabinetTitle = Component.translatable("block.hearthharvest.pale_oak_cabinet").getString();
                        String backstabTitle = Component.translatable("enchantment.hearthharvest.backstabbing").getString();
                        String sprinklerTitle = Component.translatable("block.hearthharvest.copper_sprinkler").getString();
                        String trellisTitle = Component.translatable("block.hearthharvest.wooden_trellis").getString();
                        String scarecrowTitle = Component.translatable("block.hearthharvest.scarecrow").getString();
                        String scytheTitle = Component.translatable("item.hearthharvest.copper_scythe").getString();
                        String mapoTitle = Component.translatable("item.hearthharvest.mapo_tofu").getString();
                        String peachTeaTitle = Component.translatable("item.hearthharvest.peach_oolong_tea").getString();
                        report.addProperty("language", langCode);
                        report.addProperty("tabTitle", tabTitle);
                        report.addProperty("cookingPotName", potTitle);
                        report.addProperty("tasteJournalName", journalTitle);
                        report.addProperty("platedDishName", platedTitle);
                        report.addProperty("kegName", kegTitle);
                        report.addProperty("kettleName", kettleTitle);
                        report.addProperty("chefProfessionName", chefTitle);
                        report.addProperty("paleOakCabinetName", paleCabinetTitle);
                        report.addProperty("backstabbingName", backstabTitle);
                        report.addProperty("copperSprinklerName", sprinklerTitle);
                        report.addProperty("woodenTrellisName", trellisTitle);
                        report.addProperty("scarecrowName", scarecrowTitle);
                        report.addProperty("copperScytheName", scytheTitle);
                        report.addProperty("mapoTofuName", mapoTitle);
                        report.addProperty("peachOolongTeaName", peachTeaTitle);
                        report.addProperty("syncedRecipeCount", ClientRecipeBookCache.totalCount());
                        if ("zh_cn".equals(langCode) && !"炉灶与丰收".equals(tabTitle)) {
                            fail(mc, resultPath, "Expected Chinese tab title 炉灶与丰收, got " + tabTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"味蕾手账".equals(journalTitle)) {
                            fail(mc, resultPath, "Expected Chinese Taste Journal name 味蕾手账, got " + journalTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"酿造木桶".equals(kegTitle)) {
                            fail(mc, resultPath, "Expected Chinese Keg name 酿造木桶, got " + kegTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"主厨".equals(chefTitle)) {
                            fail(mc, resultPath, "Expected Chinese Chef name 主厨, got " + chefTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"苍白橡木橱柜".equals(paleCabinetTitle)) {
                            fail(mc, resultPath, "Expected Chinese Pale Oak Cabinet name 苍白橡木橱柜, got " + paleCabinetTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"背刺".equals(backstabTitle)) {
                            fail(mc, resultPath, "Expected Chinese Backstabbing name 背刺, got " + backstabTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"红铜洒水器".equals(sprinklerTitle)) {
                            fail(mc, resultPath, "Expected Chinese Sprinkler name 红铜洒水器, got " + sprinklerTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"木质棚架".equals(trellisTitle)) {
                            fail(mc, resultPath, "Expected Chinese Trellis name 木质棚架, got " + trellisTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"田间稻草人".equals(scarecrowTitle)) {
                            fail(mc, resultPath, "Expected Chinese Scarecrow name 田间稻草人, got " + scarecrowTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"红铜收获镰刀".equals(scytheTitle)) {
                            fail(mc, resultPath, "Expected Chinese Scythe name 红铜收获镰刀, got " + scytheTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"麻婆豆腐".equals(mapoTitle)) {
                            fail(mc, resultPath, "Expected Chinese Mapo Tofu name 麻婆豆腐, got " + mapoTitle);
                            return;
                        }
                        if ("zh_cn".equals(langCode) && !"桃桃乌龙茶".equals(peachTeaTitle)) {
                            fail(mc, resultPath, "Expected Chinese Peach Oolong Tea name 桃桃乌龙茶, got " + peachTeaTitle);
                            return;
                        }

                        File screenshotRoot = resultPath.toAbsolutePath().getParent().toFile();
                        Screenshot.grab(screenshotRoot, "native-acceptance.png", mc.gameRenderer.mainRenderTarget(), 1, msg -> {
                            Path png = screenshotRoot.toPath().resolve("screenshots").resolve("native-acceptance.png");
                            report.addProperty("screenshot", png.toString());
                            mc.execute(() -> {
                                renderWaitTicks = 0;
                                phase = Phase.OPEN_POT_GUI;
                            });
                        });
                    }
                }
                case OPEN_POT_GUI -> {
                    IntegratedServer server = mc.getSingleplayerServer();
                    if (server != null && cookingPotPos != null) {
                        phase = Phase.WAIT_POT_GUI;
                        renderWaitTicks = 0;
                        server.execute(() -> {
                            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                            if (player.level().getBlockEntity(cookingPotPos) instanceof CookingPotBlockEntity pot) {
                                player.openMenu(pot);
                            }
                        });
                    }
                }
                case WAIT_POT_GUI -> {
                    if (mc.gui.screen() instanceof CookingPotScreen potScreen) {
                        if (!potScreen.isRecipeGuideOpen()) {
                            potScreen.toggleRecipeGuide();
                        }
                        renderWaitTicks++;
                        if (renderWaitTicks >= 12) {
                            phase = Phase.CAPTURING_POT_GUI;
                            int syncedPot = ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COOKING_POT).size();
                            report.addProperty("syncedCookingPotRecipes", syncedPot);
                            if (syncedPot < 50) {
                                fail(mc, resultPath, "Expected >=50 synced Cooking Pot recipes, got " + syncedPot);
                                return;
                            }
                            File screenshotRoot = resultPath.toAbsolutePath().getParent().toFile();
                            Screenshot.grab(screenshotRoot, "zh-cooking-pot-gui.png", mc.gameRenderer.mainRenderTarget(), 1, msg -> {
                                Path png = screenshotRoot.toPath().resolve("screenshots").resolve("zh-cooking-pot-gui.png");
                                report.addProperty("cookingPotGuiScreenshot", png.toString());
                                report.addProperty("succeeded", true);
                                writeReport(resultPath);
                                phase = Phase.DONE;
                                mc.execute(mc::stop);
                            });
                        }
                    }
                }
                case CAPTURING, CAPTURING_POT_GUI, DONE -> {}
            }
        } catch (Throwable t) {
            fail(mc, resultPath, t.getClass().getName() + ": " + t.getMessage());
        }
    }

    private void runServerVerification(IntegratedServer server) {
        server.execute(() -> {
            try {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();

                long blocks = BuiltInRegistries.BLOCK.keySet().stream().filter(id -> id.getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                long items = BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                long advs = server.getAdvancements().getAllAdvancements().stream().filter(h -> h.id().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                long trades = server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE).listElementIds().filter(k -> k.identifier().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                long cookingRecipes = server.getRecipeManager().getRecipes().stream().filter(h -> h.value().getType() == HearthRecipes.COOKING_TYPE).count();
                long cuttingRecipes = server.getRecipeManager().getRecipes().stream().filter(h -> h.value().getType() == HearthRecipes.CUTTING_TYPE).count();
                long fermentingRecipes = server.getRecipeManager().getRecipes().stream().filter(h -> h.value().getType() == HearthRecipes.FERMENTING_TYPE).count();
                long kettleRecipes = server.getRecipeManager().getRecipes().stream().filter(h -> h.value().getType() == HearthRecipes.KETTLE_TYPE).count();
                long structures = server.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElementIds().filter(k -> k.identifier().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                long tradeSets = server.registryAccess().lookupOrThrow(Registries.TRADE_SET).listElementIds().filter(k -> k.identifier().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();

                assertTrue(blocks == 199, "Expected 199 blocks, found " + blocks);
                assertTrue(items == 434, "Expected 434 items, found " + items);
                assertTrue(server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(BackstabbingEnchantment.KEY).isPresent(),
                    "Missing Backstabbing enchantment in packaged JAR");
                assertTrue(new ItemStack(HearthItems.IRON_KNIFE).is(HearthTags.Conventional.KNIVES),
                    "Missing c:tools/knife conventional tag in packaged JAR");
                assertTrue(new ItemStack(HearthItems.COPPER_SCYTHE).is(HearthTags.Conventional.SCYTHES),
                    "Missing c:tools/scythe conventional tag in packaged JAR");
                assertTrue(new ItemStack(HearthItems.GRAPES).is(HearthTags.Conventional.FRUITS),
                    "Missing c:foods/fruit conventional tag in packaged JAR");
                assertTrue(new ItemStack(HearthItems.RED_WINE).is(HearthTags.Conventional.WINES),
                    "Missing c:drinks/wine conventional tag in packaged JAR");
                assertTrue(new ItemStack(HearthItems.PALE_OAK_CABINET).is(HearthTags.Conventional.WOODEN_BARRELS_ITEM),
                    "Missing Pale Oak Cabinet c:barrels/wooden tag in packaged JAR");
                assertTrue(advs == 40, "Expected 40 advancements, found " + advs);
                assertTrue(trades == 34, "Expected 34 villager trades, found " + trades);
                assertTrue(cookingRecipes >= 50, "Expected >=50 cooking recipes, found " + cookingRecipes);
                assertTrue(cuttingRecipes >= 48, "Expected >=48 cutting recipes, found " + cuttingRecipes);
                assertTrue(fermentingRecipes >= 14, "Expected >=14 fermenting recipes, found " + fermentingRecipes);
                assertTrue(kettleRecipes >= 10, "Expected >=10 kettle recipes, found " + kettleRecipes);
                assertTrue(structures == 3, "Expected 3 culinary structures, found " + structures);
                assertTrue(tradeSets == 5, "Expected 5 Chef trade sets, found " + tradeSets);

                // Verify packaged-JAR mixins & core mechanics
                ItemStack filledPot = new ItemStack(HearthItems.COOKING_POT);
                filledPot.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(HearthItems.BEEF_STEW, 2), new ItemStack(Items.BOWL))));
                CraftingInput serveIn = CraftingInput.of(2, 1, List.of(filledPot, new ItemStack(Items.BOWL)));
                assertTrue(FoodServingRecipe.INSTANCE.matches(serveIn, level), "FoodServingRecipe failed in packaged JAR");
                assertTrue(FoodServingRecipe.INSTANCE.assemble(serveIn).is(HearthItems.BEEF_STEW), "FoodServingRecipe assemble failed");
                assertTrue(CookingPotBlockEntity.getMealFromItem(FoodServingRecipe.INSTANCE.getRemainingItems(serveIn).get(0)).getCount() == 1, "CookingPot remainder failed");

                player.removeEffect(HearthEffects.NOURISHMENT);
                new ItemStack(Items.MUSHROOM_STEW).finishUsingItem(level, player);
                assertTrue(player.hasEffect(HearthEffects.NOURISHMENT), "VanillaSoupEffectMixin failed in packaged JAR");
                assertTrue(player.canEat(false), "PlayerExhaustionMixin.canEat failed in packaged JAR");

                // Verify Phase 1 Taste Journal + 5-dish permanent heart bonus in packaged JAR
                new ItemStack(HearthItems.BEEF_STEW).finishUsingItem(level, player);
                new ItemStack(HearthItems.HAMBURGER).finishUsingItem(level, player);
                new ItemStack(HearthItems.APPLE_CIDER).finishUsingItem(level, player);
                new ItemStack(HearthItems.GRILLED_SALMON).finishUsingItem(level, player);
                assertTrue(TasteJournalService.getData(player).uniqueCount() >= 5, "Taste Journal failed to track 5 dishes in packaged JAR");
                assertTrue(player.getMaxHealth() >= 22.0F, "Taste Journal bonus heart not applied in packaged JAR");

                player.igniteForSeconds(5.0F);
                new ItemStack(HearthItems.MELON_POPSICLE).finishUsingItem(level, player);
                assertTrue(!player.isOnFire(), "MelonPopsicle extinguish failed in packaged JAR");

                // Verify Phase 2 Copper Cup pouring, Tipsy + Tea sobering, and Caffeinated in packaged JAR
                CraftingInput cupIn = CraftingInput.of(2, 1, List.of(new ItemStack(HearthItems.COPPER_CUP), new ItemStack(HearthItems.BEEF_STEW)));
                assertTrue(CopperCupPouringRecipe.INSTANCE.matches(cupIn, level), "CopperCupPouringRecipe failed in packaged JAR");
                ItemStack filledCup = CopperCupPouringRecipe.INSTANCE.assemble(cupIn);
                assertTrue(FilledCopperCupItem.extractUnderlyingSoup(filledCup).is(HearthItems.BEEF_STEW), "Copper Cup soup identity failed");
                player.removeAllEffects();
                new ItemStack(HearthItems.STRONGROOT_ALE).finishUsingItem(level, player);
                assertTrue(player.hasEffect(HearthEffects.TIPSY), "Tipsy effect failed in packaged JAR");
                new ItemStack(HearthItems.GREEN_TEA).finishUsingItem(level, player);
                new ItemStack(HearthItems.COFFEE).finishUsingItem(level, player);
                assertTrue(player.hasEffect(HearthEffects.CAFFEINATED), "Caffeinated effect failed in packaged JAR");

                // Verify Phase 3 foods & beverages in packaged JAR
                player.removeAllEffects();
                new ItemStack(HearthItems.RED_WINE).finishUsingItem(level, player);
                assertTrue(player.hasEffect(HearthEffects.TIPSY), "Phase 3 Red Wine Tipsy effect failed in packaged JAR");
                new ItemStack(HearthItems.PEACH_OOLONG_TEA).finishUsingItem(level, player);
                assertTrue(player.hasEffect(MobEffects.HASTE), "Phase 3 Peach Oolong Tea Haste effect failed in packaged JAR");
                new ItemStack(HearthItems.MAPO_TOFU).finishUsingItem(level, player);
                assertTrue(player.hasEffect(HearthEffects.NOURISHMENT), "Phase 3 Mapo Tofu Nourishment effect failed in packaged JAR");
                player.removeAllEffects();

                // Build scenic Hearth & Harvest kitchen platform for screenshot verification
                BlockPos origin = new BlockPos(0, 120, 0);
                for (int x = -6; x <= 6; x++) {
                    for (int z = -6; z <= 6; z++) {
                        level.setBlock(origin.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                        for (int y = 0; y <= 5; y++) {
                            level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
                level.setBlock(origin.offset(-4, 0, 0), HearthBlocks.WOODEN_BASKET.defaultBlockState().setValue(BasketBlock.FACING, Direction.UP), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-3, 0, 0), HearthBlocks.OAK_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-3, 1, 0), HearthBlocks.GLEAMING_SALAD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-2, 0, 0), HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-1, 0, 0), HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-1, 1, 0), HearthBlocks.COOKING_POT.defaultBlockState().setValue(CookingPotBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(0, 0, 0), HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(origin.offset(0, 1, 0), HearthBlocks.SKILLET.defaultBlockState().setValue(SkilletBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(1, 0, 0), HearthBlocks.CHERRY_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(1, 1, 0), HearthBlocks.CUTTING_BOARD.defaultBlockState().setValue(CuttingBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(2, 0, 0), HearthBlocks.BAMBOO_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(2, 1, 0), HearthBlocks.APPLE_PIE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(3, 0, 0), HearthBlocks.SPRUCE_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(3, 1, 0), HearthBlocks.ROAST_CHICKEN_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-3, 0, 1), HearthBlocks.PALE_OAK_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                cookingPotPos = origin.offset(-1, 1, 0);
                level.setBlock(origin.offset(4, 0, 0), HearthBlocks.NETHER_STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 1, 0), HearthBlocks.KETTLE.defaultBlockState().setValue(KettleBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                assertTrue(ThermalRegistry.sampleForAppliance(level, origin.offset(4, 1, 0)).effectiveTier() == ThermalTier.SCORCHING, "Nether Stove SCORCHING check failed");
                level.setBlock(origin.offset(-4, 1, 0), HearthBlocks.FLAXEN_CHEESE_WHEEL.defaultBlockState().setValue(CheeseWheelBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 0, 0), HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 0, 1), HearthBlocks.RICH_SOIL.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 1, 1), HearthBlocks.TEA_BUSH.defaultBlockState().setValue(TeaBushBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 0, 1), HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

                // Phase 3 showcase wing: Copper Sprinkler + hydration mixin check, Trellis with grapes, Scarecrow, Planter Box, Fruit Leaves
                level.setBlock(origin.offset(-5, -1, 2), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 0, 2), HearthBlocks.COPPER_SPRINKLER.defaultBlockState().setValue(CopperSprinklerBlock.ACTIVE, true), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 0, 3), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                CopperSprinklerBlockEntity.hydrateFarmland(level, origin.offset(-5, 0, 2), 4);
                assertTrue(level.getBlockState(origin.offset(-5, 0, 3)).getValue(BlockStateProperties.MOISTURE) == 7,
                    "Phase 3 Copper Sprinkler hydration check failed in packaged JAR");
                level.setBlock(origin.offset(-5, 0, -1), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                    .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.POST)
                    .setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.GRAPES)
                    .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 1, -1), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                    .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.CANOPY)
                    .setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.GRAPES)
                    .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(origin.offset(5, 0, 1), HearthBlocks.SCARECROW.defaultBlockState()
                    .setValue(ScarecrowBlock.FACING, Direction.SOUTH)
                    .setValue(ScarecrowBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
                level.setBlock(origin.offset(5, 1, 1), HearthBlocks.SCARECROW.defaultBlockState()
                    .setValue(ScarecrowBlock.FACING, Direction.SOUTH)
                    .setValue(ScarecrowBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
                level.setBlock(origin.offset(5, 0, 2), HearthBlocks.PLANTER_BOX.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(5, 1, 2), HearthBlocks.STRAWBERRY_BUSH.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(5, 0, 0), HearthBlocks.LEMON_CRATE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(5, 1, 0), HearthBlocks.ORCHARD_HARVEST_FEAST_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-5, 2, -1), HearthBlocks.PEACH_LEAVES.defaultBlockState().setValue(FruitTreeLeavesBlock.STAGE, 2), Block.UPDATE_ALL);

                Villager chef = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
                if (chef != null) {
                    chef.setNoAi(true);
                    chef.snapTo(origin.getX() + 3.5, origin.getY(), origin.getZ() + 1.5, 0.0F, 0.0F);
                    chef.setVillagerData(chef.getVillagerData().withProfession(level.registryAccess(), ChefVillagerIntegration.CHEF_PROFESSION_KEY));
                    level.addFreshEntity(chef);
                    assertTrue(!chef.getOffers().isEmpty(), "Chef villager trade offers empty in packaged JAR");
                }

                level.setBlock(origin.offset(-4, 0, 2), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-3, 0, 2), HearthBlocks.ROPE_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-2, 0, 2), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
                BlockPos redSignPos = origin.offset(-2, 1, 2);
                level.setBlock(redSignPos, HearthBlocks.STANDING_CANVAS_SIGNS.get(CanvasSignColor.RED).defaultBlockState().setValue(StandingSignBlock.ROTATION, 0), Block.UPDATE_ALL);
                if (level.getBlockEntity(redSignPos) instanceof CanvasSignBlockEntity signBe) {
                    signBe.updateText(t -> makeText(t, "炉灶与丰收", "Hearth & Harvest"), SignTextSlot.FRONT);
                }
                level.setBlock(origin.offset(4, 0, -1), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 1, -1), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 2, -1), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                BlockPos hangPos = origin.offset(3, 2, -1);
                level.setBlock(hangPos, HearthBlocks.WALL_HANGING_CANVAS_SIGNS.get(CanvasSignColor.BLUE).defaultBlockState().setValue(WallHangingSignBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(hangPos) instanceof HangingCanvasSignBlockEntity hangBe) {
                    hangBe.updateText(t -> makeText(t, "今日特供", "26.3 Fabric"), SignTextSlot.FRONT);
                }
                if (level.getBlockEntity(origin.offset(-2, 0, 0)) instanceof StoveBlockEntity stove) {
                    stove.tryAddIngredient(new ItemStack(Items.BEEF), false);
                    stove.tryAddIngredient(new ItemStack(HearthItems.BACON), false);
                }
                if (level.getBlockEntity(origin.offset(0, 1, 0)) instanceof SkilletBlockEntity skillet) {
                    skillet.tryAddFood(new ItemStack(HearthItems.BACON, 2), false);
                }
                if (level.getBlockEntity(origin.offset(1, 1, 0)) instanceof CuttingBoardBlockEntity board) {
                    board.placeItem(new ItemStack(Items.BEEF), false);
                }
                if (level.getBlockEntity(origin.offset(-1, 1, 0)) instanceof CookingPotBlockEntity potBe) {
                    potBe.setItem(0, new ItemStack(Items.BEEF));
                    potBe.setItem(1, new ItemStack(Items.CARROT));
                    potBe.setItem(2, new ItemStack(Items.POTATO));
                    potBe.toggleInputSlotLock(0);
                    assertTrue(potBe.isInputSlotLocked(0), "Cooking Pot slot lock failed in packaged JAR");
                    assertTrue(!potBe.canPlaceItemThroughFace(0, new ItemStack(Items.CARROT), Direction.UP), "Slot lock filter failed in packaged JAR");
                    assertTrue(ThermalRegistry.sampleForAppliance(level, origin.offset(-1, 1, 0)).effectiveTier() == ThermalTier.WARM, "ThermalRegistry failed in packaged JAR");
                    assertTrue(potBe.tryStir(player), "In-world pot stir failed in packaged JAR");
                }

                // Place 3D plated dining counter in front of the kitchen for visual inspection
                for (int dx = -1; dx <= 3; dx++) {
                    level.setBlock(origin.offset(dx, 0, 2), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                }
                placeDish(level, origin.offset(-1, 1, 2), PlatingForm.BOWL, new ItemStack(HearthItems.BEEF_STEW), 1);
                placeDish(level, origin.offset(0, 1, 2), PlatingForm.PLATE, new ItemStack(HearthItems.STEAK_AND_POTATOES), 1);
                placeDish(level, origin.offset(1, 1, 2), PlatingForm.HANDHELD, new ItemStack(HearthItems.HAMBURGER), 2);
                placeDish(level, origin.offset(2, 1, 2), PlatingForm.BOTTLE, new ItemStack(HearthItems.APPLE_CIDER), 2);
                placeDish(level, origin.offset(3, 1, 2), PlatingForm.CUP, new ItemStack(HearthItems.GLOW_BERRY_CUSTARD), 2);

                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.IRON_KNIFE));
                player.getInventory().setItem(1, new ItemStack(HearthItems.COOKING_POT));
                player.getInventory().setItem(2, new ItemStack(HearthItems.SKILLET));
                player.getInventory().setItem(3, new ItemStack(HearthItems.GLEAMING_SALAD));
                player.getInventory().setItem(4, new ItemStack(HearthItems.BEEF_STEW));
                player.getInventory().setItem(5, new ItemStack(HearthItems.TASTE_JOURNAL));
                player.teleportTo(0.5, origin.getY() + 1.9, 4.9);
                player.setYRot(180.0F);
                player.setXRot(25.0F);
                player.inventoryMenu.broadcastChanges();

                report.addProperty("blocks", blocks);
                report.addProperty("items", items);
                report.addProperty("advancements", advs);
                report.addProperty("villagerTrades", trades);
                report.addProperty("cookingRecipes", cookingRecipes);
                report.addProperty("cuttingRecipes", cuttingRecipes);
                report.addProperty("fermentingRecipes", fermentingRecipes);
                report.addProperty("kettleRecipes", kettleRecipes);
                report.addProperty("structures", structures);
                report.addProperty("tradeSets", tradeSets);
                report.addProperty("tasteJournalDishes", TasteJournalService.getData(player).uniqueCount());
                report.addProperty("playerMaxHealth", player.getMaxHealth());
                serverReady.set(true);
            } catch (Throwable t) {
                serverError = t.getClass().getName() + ": " + t.getMessage();
            }
        });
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

    private static SignText makeText(SignText base, String line1, String line2) {
        List<Component> lines = List.of(Component.empty(), Component.literal(line1), Component.literal(line2), Component.empty());
        return new SignText(lines, lines, base.getColor(), true);
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new IllegalStateException(msg);
        }
    }

    private void fail(Minecraft mc, Path resultPath, String error) {
        report.addProperty("succeeded", false);
        report.addProperty("error", error);
        writeReport(resultPath);
        phase = Phase.DONE;
        mc.execute(mc::stop);
    }

    private void writeReport(Path resultPath) {
        try {
            Files.createDirectories(resultPath.toAbsolutePath().getParent());
            Files.writeString(resultPath, new GsonBuilder().setPrettyPrinting().create().toJson(report), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }
}

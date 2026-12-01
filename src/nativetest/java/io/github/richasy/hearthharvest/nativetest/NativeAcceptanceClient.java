package io.github.richasy.hearthharvest.nativetest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.building.CanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.recipe.FoodServingRecipe;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.workstation.BasketBlock;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlockEntity;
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
        DONE
    }

    private Phase phase = Phase.WAIT_TITLE;
    private int ticks;
    private int renderWaitTicks;
    private final JsonObject report = new JsonObject();
    private final AtomicBoolean serverReady = new AtomicBoolean(false);
    private volatile String serverError;

    @Override
    public void onInitializeClient() {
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
                        mc.player.setXRot(20.0F);
                        mc.player.yHeadRot = 180.0F;
                        phase = Phase.WAIT_RENDER;
                        renderWaitTicks = 0;
                    }
                }
                case WAIT_RENDER -> {
                    if (mc.player != null) {
                        mc.player.setYRot(180.0F);
                        mc.player.setXRot(20.0F);
                        mc.player.yHeadRot = 180.0F;
                    }
                    renderWaitTicks++;
                    if (renderWaitTicks >= 25) {
                        phase = Phase.CAPTURING;
                        String langCode = mc.getLanguageManager().getSelected();
                        String tabTitle = Component.translatable("itemGroup.hearthharvest").getString();
                        String potTitle = Component.translatable("block.hearthharvest.cooking_pot").getString();
                        report.addProperty("language", langCode);
                        report.addProperty("tabTitle", tabTitle);
                        report.addProperty("cookingPotName", potTitle);
                        if ("zh_cn".equals(langCode) && !"炉灶与丰收".equals(tabTitle)) {
                            fail(mc, resultPath, "Expected Chinese tab title 炉灶与丰收, got " + tabTitle);
                            return;
                        }

                        File screenshotRoot = resultPath.toAbsolutePath().getParent().toFile();
                        Screenshot.grab(screenshotRoot, "native-acceptance.png", mc.gameRenderer.mainRenderTarget(), 1, msg -> {
                            Path png = screenshotRoot.toPath().resolve("screenshots").resolve("native-acceptance.png");
                            report.addProperty("screenshot", png.toString());
                            report.addProperty("succeeded", true);
                            writeReport(resultPath);
                            phase = Phase.DONE;
                            mc.execute(mc::stop);
                        });
                    }
                }
                case CAPTURING, DONE -> {}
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

                assertTrue(blocks == 131, "Expected 131 blocks, found " + blocks);
                assertTrue(items == 184, "Expected 184 items, found " + items);
                assertTrue(advs == 21, "Expected 21 advancements, found " + advs);
                assertTrue(trades == 8, "Expected 8 villager trades, found " + trades);
                assertTrue(cookingRecipes >= 20, "Expected >=20 cooking recipes, found " + cookingRecipes);
                assertTrue(cuttingRecipes >= 30, "Expected >=30 cutting recipes, found " + cuttingRecipes);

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

                player.igniteForSeconds(5.0F);
                new ItemStack(HearthItems.MELON_POPSICLE).finishUsingItem(level, player);
                assertTrue(!player.isOnFire(), "MelonPopsicle extinguish failed in packaged JAR");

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
                level.setBlock(origin.offset(4, 0, 0), HearthBlocks.BASKET.defaultBlockState().setValue(BasketBlock.FACING, Direction.UP), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 0, 1), HearthBlocks.PUMPKIN_PIE.defaultBlockState(), Block.UPDATE_ALL);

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

                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.IRON_KNIFE));
                player.getInventory().setItem(1, new ItemStack(HearthItems.COOKING_POT));
                player.getInventory().setItem(2, new ItemStack(HearthItems.SKILLET));
                player.getInventory().setItem(3, new ItemStack(HearthItems.GLEAMING_SALAD));
                player.getInventory().setItem(4, new ItemStack(HearthItems.BEEF_STEW));
                player.teleportTo(0.5, origin.getY() + 1.5, 5.2);
                player.setYRot(180.0F);
                player.setXRot(20.0F);
                player.inventoryMenu.broadcastChanges();

                report.addProperty("blocks", blocks);
                report.addProperty("items", items);
                report.addProperty("advancements", advs);
                report.addProperty("villagerTrades", trades);
                report.addProperty("cookingRecipes", cookingRecipes);
                report.addProperty("cuttingRecipes", cuttingRecipes);
                serverReady.set(true);
            } catch (Throwable t) {
                serverError = t.getClass().getName() + ": " + t.getMessage();
            }
        });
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

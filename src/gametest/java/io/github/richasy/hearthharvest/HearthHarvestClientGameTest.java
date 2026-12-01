package io.github.richasy.hearthharvest;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.api.thermal.HeatLevel;
import io.github.richasy.hearthharvest.api.thermal.HeatSourceRegistry;
import io.github.richasy.hearthharvest.client.screen.CookingPotScreen;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.agriculture.OrganicCompostBlock;
import io.github.richasy.hearthharvest.content.agriculture.RiceCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.TomatoVineBlock;
import io.github.richasy.hearthharvest.content.building.CanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.RopeBlock;
import io.github.richasy.hearthharvest.content.culinary.FeastBlock;
import io.github.richasy.hearthharvest.content.culinary.PieBlock;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.recipe.FoodServingRecipe;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthCreativeTab;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.tool.RottenTomatoProjectile;
import io.github.richasy.hearthharvest.content.workstation.BasketBlock;
import io.github.richasy.hearthharvest.content.workstation.BasketBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlockEntity;
import io.github.richasy.hearthharvest.integration.WorldGenIntegration;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * End-to-end Minecraft 26.3 client + integrated-server GameTest exercising Hearth & Harvest registries,
 * data-pack recipes/worldgen, thermal & culinary APIs, workstations, GUI rendering, agriculture, feasts,
 * status effects, storage, building utilities, and 3D block/item rendering.
 */
public final class HearthHarvestClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        var world = context.worldBuilder().create();
        AtomicBoolean mealCookedFired = new AtomicBoolean(false);
        AtomicBoolean itemCutFired = new AtomicBoolean(false);
        AtomicBoolean feastServedFired = new AtomicBoolean(false);

        CulinaryEvents.MEAL_COOKED.register((level, pos, result) -> {
            if (result.is(HearthItems.BEEF_STEW)) {
                mealCookedFired.set(true);
            }
        });
        CulinaryEvents.ITEM_CUT.register((level, pos, input, tool, outputs, player) -> {
            if (input.is(Items.BEEF) && outputs.stream().anyMatch(s -> s.is(HearthItems.MINCED_BEEF))) {
                itemCutFired.set(true);
            }
        });
        CulinaryEvents.FEAST_SERVED.register((level, pos, player, portion, remaining) -> {
            if (portion.is(HearthItems.ROAST_CHICKEN) && remaining == 3) {
                feastServedFired.set(true);
            }
        });

        try {
            HearthConfigLoader.overrideForTest(new HearthConfig(true, true, true, true, 0.20F, 0.25F, 0.05F, 10.0F));

            context.runOnClient(m -> {
                m.options.pauseOnLostFocus = false;
                m.options.guiScale().set(3);
                m.getWindow().setWindowed(1280, 800);
            });
            context.waitTicks(5);

            final BlockPos origin = new BlockPos(0, 120, 0);

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();

                long hhBlocks = BuiltInRegistries.BLOCK.keySet().stream()
                    .filter(id -> id.getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                long hhItems = BuiltInRegistries.ITEM.keySet().stream()
                    .filter(id -> id.getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                check(hhBlocks == 131, "Expected 131 Hearth & Harvest blocks, found " + hhBlocks);
                check(hhItems == 184, "Expected 184 Hearth & Harvest items, found " + hhItems);
                check(HearthCreativeTab.MAIN_TAB != null, "Creative tab was not registered");
                check(new ItemStack(HearthItems.STRAW).has(DataComponents.COMPOSTABLE), "Straw must have 26.3 COMPOSTABLE component");
                check(new ItemStack(HearthItems.STRAW).has(DataComponents.COOKING_FUEL), "Straw must have 26.3 COOKING_FUEL component");
                check(new ItemStack(HearthItems.WOODEN_BASKET).has(DataComponents.COOKING_FUEL), "Wooden Basket must be furnace fuel");

                long hhAdvs = server.getAdvancements().getAllAdvancements().stream()
                    .filter(h -> h.id().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                check(hhAdvs == 21, "Expected 21 Hearth & Harvest advancements loaded, found " + hhAdvs);

                long hhTrades = server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE).listElementIds()
                    .filter(k -> k.identifier().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                check(hhTrades == 8, "Expected 8 Hearth & Harvest villager trades loaded, found " + hhTrades);

                var placedLookup = server.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
                for (var key : List.of(
                    WorldGenIntegration.PATCH_WILD_CABBAGES,
                    WorldGenIntegration.PATCH_WILD_ONIONS,
                    WorldGenIntegration.PATCH_WILD_TOMATOES,
                    WorldGenIntegration.PATCH_WILD_CARROTS,
                    WorldGenIntegration.PATCH_WILD_POTATOES,
                    WorldGenIntegration.PATCH_WILD_BEETROOTS,
                    WorldGenIntegration.PATCH_WILD_RICE
                )) {
                    check(placedLookup.get(key).isPresent(), "Missing placed_feature in 26.3 registry: " + key.identifier());
                }

                long cookingRecipes = server.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == HearthRecipes.COOKING_TYPE).count();
                long cuttingRecipes = server.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == HearthRecipes.CUTTING_TYPE).count();
                check(cookingRecipes >= 20, "Expected >=20 Cooking Pot recipes, loaded " + cookingRecipes);
                check(cuttingRecipes >= 30, "Expected >=30 Cutting Board recipes, loaded " + cuttingRecipes);

                for (int x = -8; x <= 8; x++) {
                    for (int z = -8; z <= 8; z++) {
                        level.setBlock(origin.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                        for (int y = 0; y <= 6; y++) {
                            level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }

                level.setBlock(origin.offset(-3, 0, 0), HearthBlocks.OAK_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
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
                level.setBlock(origin.offset(-4, 0, 0), HearthBlocks.WOODEN_BASKET.defaultBlockState().setValue(BasketBlock.FACING, Direction.UP), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-3, 1, 0), HearthBlocks.GLEAMING_SALAD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                check(level.getBlockState(origin.offset(-3, 1, 0)).getLightEmission() == 12, "Full Gleaming Salad must emit light level 12");
                level.setBlock(origin.offset(4, 0, 1), HearthBlocks.PUMPKIN_PIE.defaultBlockState(), Block.UPDATE_ALL);

                // Showcase Rope Fence, Rope Fence Gate, Canvas Signs & Hanging Canvas Signs in camera view
                level.setBlock(origin.offset(-4, 0, 2), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-3, 0, 2), HearthBlocks.ROPE_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-2, 0, 2), HearthBlocks.ROPE_FENCE.defaultBlockState(), Block.UPDATE_ALL);

                BlockPos plainSignPos = origin.offset(-4, 1, 2);
                level.setBlock(plainSignPos, HearthBlocks.STANDING_CANVAS_SIGNS.get(CanvasSignColor.PLAIN).defaultBlockState().setValue(StandingSignBlock.ROTATION, 0), Block.UPDATE_ALL);
                if (level.getBlockEntity(plainSignPos) instanceof CanvasSignBlockEntity signBe) {
                    signBe.updateText(t -> signText(t, "Hearth &", "Harvest"), SignTextSlot.FRONT);
                }
                BlockPos redSignPos = origin.offset(-2, 1, 2);
                level.setBlock(redSignPos, HearthBlocks.STANDING_CANVAS_SIGNS.get(CanvasSignColor.RED).defaultBlockState().setValue(StandingSignBlock.ROTATION, 0), Block.UPDATE_ALL);
                if (level.getBlockEntity(redSignPos) instanceof CanvasSignBlockEntity signBe) {
                    signBe.updateText(t -> signText(t, "Kitchen", "Specials"), SignTextSlot.FRONT);
                }

                // Hanging Canvas Sign on a spruce post next to the kitchen
                level.setBlock(origin.offset(4, 0, -1), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 1, -1), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(4, 2, -1), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                BlockPos hangSignPos = origin.offset(3, 2, -1);
                level.setBlock(hangSignPos, HearthBlocks.WALL_HANGING_CANVAS_SIGNS.get(CanvasSignColor.BLUE).defaultBlockState().setValue(WallHangingSignBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(hangSignPos) instanceof HangingCanvasSignBlockEntity hangBe) {
                    hangBe.updateText(t -> signText(t, "Open", "24/7"), SignTextSlot.FRONT);
                }

                level.setBlock(origin.offset(-2, 0, -2), HearthBlocks.ORGANIC_COMPOST.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-1, 0, -2), HearthBlocks.RICH_SOIL.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(-1, 1, -2), HearthBlocks.BROWN_MUSHROOM_COLONY.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(0, 0, -2), HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(0, 1, -2), HearthBlocks.CABBAGE_CROP.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(1, 0, -2), HearthBlocks.STRAW_BALE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(2, 0, -2), HearthBlocks.RICE_BALE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(origin.offset(3, 0, -2), HearthBlocks.TATAMI.defaultBlockState(), Block.UPDATE_ALL);

                if (level.getBlockEntity(origin.offset(-2, 0, 0)) instanceof StoveBlockEntity stove) {
                    check(stove.tryAddIngredient(new ItemStack(Items.BEEF), false), "Stove rejected raw beef");
                    check(stove.tryAddIngredient(new ItemStack(HearthItems.BACON), false), "Stove rejected raw bacon");
                }
                if (level.getBlockEntity(origin.offset(0, 1, 0)) instanceof SkilletBlockEntity skillet) {
                    check(skillet.tryAddFood(new ItemStack(HearthItems.BACON, 2), false), "Skillet rejected raw bacon");
                }
                if (level.getBlockEntity(origin.offset(1, 1, 0)) instanceof CuttingBoardBlockEntity board) {
                    board.placeItem(new ItemStack(Items.BEEF), false);
                }

                player.setGameMode(GameType.CREATIVE);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.IRON_KNIFE));
                player.getInventory().setItem(1, new ItemStack(HearthItems.COOKING_POT));
                player.getInventory().setItem(2, new ItemStack(HearthItems.SKILLET));
                player.getInventory().setItem(3, new ItemStack(HearthItems.BEEF_STEW));
                player.getInventory().setItem(4, new ItemStack(HearthItems.APPLE_CIDER));
                player.teleportTo(0.5, origin.getY() + 1.5, 5.2);
                player.setYRot(180.0F);
                player.setXRot(20.0F);
                player.inventoryMenu.broadcastChanges();
            });

            context.waitTicks(4);
            context.runOnClient(m -> {
                m.player.setYRot(180.0F);
                m.player.setXRot(20.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(12);
            context.takeScreenshot("hearthharvest-kitchen-scene");

            BlockPos potPos = origin.offset(-1, 1, 0);
            BlockPos stoveUnderPot = origin.offset(-1, 0, 0);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();

                check(HeatSourceRegistry.resolveForAppliance(level, potPos) == HeatLevel.HEATED, "Cooking Pot over lit stove must be HEATED");
                level.setBlock(stoveUnderPot, level.getBlockState(stoveUnderPot).setValue(StoveBlock.LIT, false), Block.UPDATE_ALL);
                check(HeatSourceRegistry.resolveForAppliance(level, potPos) == HeatLevel.COLD, "Cooking Pot over unlit stove must be COLD");
                level.setBlock(stoveUnderPot, level.getBlockState(stoveUnderPot).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);

                BlockPos condStove = origin.offset(-5, 0, -4);
                level.setBlock(condStove, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(condStove.above(), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_ALL);
                check(HeatSourceRegistry.isHeated(level, condStove.above(2)), "Hopper must conduct heat to appliance above");

                CookingPotBlockEntity pot = (CookingPotBlockEntity) level.getBlockEntity(potPos);
                check(pot != null, "Missing CookingPotBlockEntity");
                pot.setItem(0, new ItemStack(Items.BEEF));
                pot.setItem(1, new ItemStack(Items.CARROT));
                pot.setItem(2, new ItemStack(Items.POTATO));
                pot.setItem(CookingPotBlockEntity.CONTAINER_SLOT, new ItemStack(Items.BOWL));
                player.openMenu(pot);
            });

            context.waitFor(m -> m.gui.screen() instanceof CookingPotScreen);
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-cooking-pot-gui");

            context.waitTicks(30);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();
                CookingPotBlockEntity pot = (CookingPotBlockEntity) level.getBlockEntity(potPos);
                check(pot != null, "Pot vanished");
                check(pot.getItem(CookingPotBlockEntity.OUTPUT_SLOT).is(HearthItems.BEEF_STEW),
                    "Expected Beef Stew in Cooking Pot output slot, found: " + pot.getItem(CookingPotBlockEntity.OUTPUT_SLOT));
                check(pot.getItem(CookingPotBlockEntity.CONTAINER_SLOT).isEmpty(), "Expected bowl to be consumed during plating");
                check(mealCookedFired.get(), "CulinaryEvents.MEAL_COOKED did not fire");
            });

            context.runOnClient(m -> {
                if (m.gui.screen() != null) {
                    m.gui.screen().onClose();
                }
            });
            context.waitTicks(4);

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();

                BlockPos boardPos = origin.offset(1, 1, 0);
                CuttingBoardBlockEntity board = (CuttingBoardBlockEntity) level.getBlockEntity(boardPos);
                check(board != null && board.getStoredItem().is(Items.BEEF), "Cutting board did not hold beef");
                ItemStack knife = new ItemStack(HearthItems.IRON_KNIFE);
                player.setGameMode(GameType.SURVIVAL);
                check(board.processItemUsingTool(knife, player, InteractionHand.MAIN_HAND), "Cutting board failed to carve beef");
                check(board.isEmpty(), "Cutting board should be empty after carving");
                check(knife.getDamageValue() == 1, "Knife should take 1 durability damage when cutting");
                check(itemCutFired.get(), "CulinaryEvents.ITEM_CUT did not fire");

                List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(6));
                check(drops.stream().anyMatch(e -> e.getItem().is(HearthItems.MINCED_BEEF)), "Minced beef drop missing from cutting board");

                BlockPos compostPos = origin.offset(-2, 0, -2);
                OrganicCompostBlock compost = (OrganicCompostBlock) HearthBlocks.ORGANIC_COMPOST;
                for (int i = 0; i <= OrganicCompostBlock.MAX_COMPOSTING_STAGE; i++) {
                    compost.advanceStage(level, compostPos, level.getBlockState(compostPos));
                }
                check(level.getBlockState(compostPos).is(HearthBlocks.RICH_SOIL), "Organic Compost did not mature into Rich Soil");

                BlockPos vineBase = origin.offset(-4, 0, -2);
                level.setBlock(vineBase, HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(vineBase.above(), HearthBlocks.TOMATO_CROP.defaultBlockState().setValue(TomatoVineBlock.VINE_AGE, TomatoVineBlock.MAX_AGE), Block.UPDATE_ALL);
                level.setBlock(vineBase.above(2), HearthBlocks.ROPE.defaultBlockState(), Block.UPDATE_ALL);
                check(((TomatoVineBlock) HearthBlocks.TOMATO_CROP).attemptRopeClimb(level, vineBase.above()), "Tomato vine failed to climb rope");
                BlockState climbed = level.getBlockState(vineBase.above(2));
                check(climbed.is(HearthBlocks.TOMATO_CROP) && climbed.getValue(TomatoVineBlock.ROPELOGGED), "Climbed tomato vine must be ropelogged");

                BlockPos ricePos = origin.offset(-5, 0, -2);
                level.setBlock(ricePos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(ricePos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(ricePos, HearthBlocks.RICE_CROP.defaultBlockState(), Block.UPDATE_ALL);
                RiceCropBlock riceBlock = (RiceCropBlock) HearthBlocks.RICE_CROP;
                for (int i = 0; i < 6; i++) {
                    riceBlock.performBonemeal(level, level.getRandom(), ricePos, level.getBlockState(ricePos), BonemealSource.INTERACTION);
                }
                check(level.getBlockState(ricePos.above()).is(HearthBlocks.RICE_CROP_PANICLES), "Mature Rice Crop did not sprout Rice Panicles");

                BlockPos feastPos = origin.offset(3, 1, 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 2));
                BlockHitResult feastHit = new BlockHitResult(Vec3.atCenterOf(feastPos), Direction.UP, feastPos, false);
                level.getBlockState(feastPos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, feastHit);
                check(level.getBlockState(feastPos).getValue(FeastBlock.SERVINGS) == 3, "Roast Chicken feast servings did not decrement to 3");
                check(feastServedFired.get(), "CulinaryEvents.FEAST_SERVED did not fire");

                BlockPos piePos = origin.offset(2, 1, 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HearthItems.IRON_KNIFE));
                BlockHitResult pieHit = new BlockHitResult(Vec3.atCenterOf(piePos), Direction.UP, piePos, false);
                level.getBlockState(piePos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, pieHit);
                check(level.getBlockState(piePos).getValue(PieBlock.BITES) == 1, "Apple Pie bites did not increment to 1");

                player.getFoodData().setFoodLevel(20);
                player.getFoodData().setSaturation(5.0F);
                player.addEffect(new MobEffectInstance(HearthEffects.NOURISHMENT, 200, 0));
                player.causeFoodExhaustion(40.0F);
                check(player.getFoodData().getFoodLevel() == 20 && player.getFoodData().getSaturationLevel() == 5.0F,
                    "Nourishment failed to suppress food exhaustion");

                player.setHealth(12.0F);
                player.addEffect(new MobEffectInstance(HearthEffects.COMFORT, 200, 0));

                BlockPos topRope = origin.offset(5, 3, -2);
                level.setBlock(topRope, HearthBlocks.ROPE.defaultBlockState(), Block.UPDATE_ALL);
                ItemStack ropeStack = new ItemStack(HearthItems.ROPE, 2);
                check(RopeBlock.extendDownward(level, topRope, player, ropeStack), "Rope failed to extend downward");
                check(level.getBlockState(topRope.below()).is(HearthBlocks.ROPE), "Extended rope block missing below");
                check(ropeStack.getCount() == 1, "Rope stack count did not decrement");

                BlockPos basketPos = origin.offset(4, 0, 0);
                ItemEntity dropped = new ItemEntity(level, basketPos.getX() + 0.5, basketPos.getY() + 1.2, basketPos.getZ() + 0.5, new ItemStack(HearthItems.TOMATO, 3));
                dropped.setDeltaMovement(Vec3.ZERO);
                level.addFreshEntity(dropped);

                RottenTomatoProjectile proj = new RottenTomatoProjectile(level, player, new ItemStack(HearthItems.ROTTEN_TOMATO));
                level.addFreshEntity(proj);
                check(proj.isAlive(), "RottenTomatoProjectile failed to spawn");

                // Verify custom cutting board advancement triggered!
                var cutAdv = server.getAdvancements().get(HearthHarvestApi.id("main/use_cutting_board"));
                check(cutAdv != null && player.getAdvancements().getOrStartProgress(cutAdv).isDone(),
                    "CuttingBoardTrigger did not grant hearthharvest:main/use_cutting_board advancement");

                // Verify Nourishment allows eating while full (PlayerExhaustionMixin.canEat)
                check(player.canEat(false), "Nourishment should allow eating while full via canEat mixin");

                // Verify Melon Popsicle extinguishes fire
                player.igniteForSeconds(5.0F);
                check(player.isOnFire(), "Player should be on fire before eating Melon Popsicle");
                ItemStack popsicle = new ItemStack(HearthItems.MELON_POPSICLE);
                popsicle.finishUsingItem(level, player);
                check(!player.isOnFire(), "Melon Popsicle failed to extinguish fire");

                // Verify CampfireBaleMixin signal smoke over Straw Bale & Rice Bale
                BlockPos strawBalePos = origin.offset(1, 0, -2);
                BlockState campfireOverStraw = Blocks.CAMPFIRE.defaultBlockState();
                level.setBlock(strawBalePos.above(), campfireOverStraw, Block.UPDATE_ALL);
                BlockState placedCampfire = Blocks.CAMPFIRE.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(
                    player, InteractionHand.MAIN_HAND, new ItemStack(Items.CAMPFIRE),
                    new BlockHitResult(Vec3.atCenterOf(strawBalePos), Direction.UP, strawBalePos, false)));
                check(placedCampfire != null && placedCampfire.getValue(CampfireBlock.SIGNAL_FIRE),
                    "Campfire over Straw Bale must produce signal smoke via CampfireBaleMixin");

                // Verify CuttingBoardDispenserMixin automated cutting
                BlockPos dispPos = origin.offset(6, 0, 2);
                BlockPos dispBoardPos = origin.offset(5, 0, 2);
                level.setBlock(dispBoardPos, HearthBlocks.CUTTING_BOARD.defaultBlockState().setValue(CuttingBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(dispPos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
                if (level.getBlockEntity(dispBoardPos) instanceof CuttingBoardBlockEntity dispBoard) {
                    dispBoard.placeItem(new ItemStack(Items.BEEF), false);
                }
                if (level.getBlockEntity(dispPos) instanceof DispenserBlockEntity dispBe) {
                    dispBe.setItem(0, new ItemStack(HearthItems.IRON_KNIFE));
                }
                level.setBlock(dispPos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.getBlockState(dispPos).handleNeighborChanged(level, dispPos, Blocks.REDSTONE_BLOCK, null, false);

                // Verify CookingPotItem meal preservation + FoodServingRecipe
                ItemStack filledPot = new ItemStack(HearthItems.COOKING_POT);
                filledPot.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                    new ItemStack(HearthItems.BEEF_STEW, 2), new ItemStack(Items.BOWL)
                )));
                check(HearthItems.COOKING_POT.isBarVisible(filledPot), "Filled Cooking Pot item must display fullness bar");
                CraftingInput serveInput = CraftingInput.of(2, 1, List.of(filledPot, new ItemStack(Items.BOWL)));
                check(FoodServingRecipe.INSTANCE.matches(serveInput, level), "FoodServingRecipe must match filled Cooking Pot + Bowl");
                check(FoodServingRecipe.INSTANCE.assemble(serveInput).is(HearthItems.BEEF_STEW), "FoodServingRecipe must assemble Beef Stew");
                ItemStack remainingPot = FoodServingRecipe.INSTANCE.getRemainingItems(serveInput).get(0);
                check(CookingPotBlockEntity.getMealFromItem(remainingPot).getCount() == 1, "FoodServingRecipe must leave 1 serving in Cooking Pot");

                // Verify Rope Bell Ringing
                BlockPos bellPos = origin.offset(5, 4, -2);
                level.setBlock(bellPos.above(), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(bellPos, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING), Block.UPDATE_ALL);
                InteractionResult bellResult = level.getBlockState(topRope).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(topRope), Direction.NORTH, topRope, false));
                check(bellResult.consumesAction(), "Right-clicking rope beneath bell should ring it");
                check(level.getBlockEntity(bellPos) instanceof BellBlockEntity bellBe && bellBe.shaking, "Bell above rope did not start ringing");

                // Verify VanillaSoupEffectMixin grants Nourishment when finishing Mushroom Stew
                player.removeEffect(HearthEffects.NOURISHMENT);
                player.getFoodData().setFoodLevel(10);
                new ItemStack(Items.MUSHROOM_STEW).finishUsingItem(level, player);
                check(player.hasEffect(HearthEffects.NOURISHMENT), "Finishing vanilla Mushroom Stew must grant Nourishment via VanillaSoupEffectMixin");

                // Verify KeepRichSoilUntrampledMixin
                BlockPos farmlandPos = origin.offset(0, 0, -2);
                ((FarmlandBlock) HearthBlocks.RICH_SOIL_FARMLAND).turnToBaseBlock(player, level.getBlockState(farmlandPos), level, farmlandPos);
                check(level.getBlockState(farmlandPos).is(HearthBlocks.RICH_SOIL_FARMLAND), "Rich Soil Farmland was trampled despite KeepRichSoilUntrampledMixin");

                // Verify RopeFenceConnectionMixin (wooden fence stays disconnected from Rope Fence)
                BlockPos oakFencePos = origin.offset(-1, 0, 2);
                BlockState oakFenceState = Blocks.OAK_FENCE.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(
                    player, InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_FENCE),
                    new BlockHitResult(Vec3.atCenterOf(oakFencePos.below()), Direction.UP, oakFencePos.below(), false)));
                check(oakFenceState != null && !oakFenceState.getValue(FenceBlock.WEST), "Oak Fence must not connect to adjacent Rope Fence");

                // Verify PlacePumpkinPieMixin sneak placement
                BlockPos pieTargetBase = origin.offset(5, -1, 1);
                player.setShiftKeyDown(true);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PUMPKIN_PIE));
                InteractionResult piePlace = Items.PUMPKIN_PIE.useOn(new UseOnContext(
                    player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pieTargetBase), Direction.UP, pieTargetBase, false)));
                player.setShiftKeyDown(false);
                check(piePlace.consumesAction() && level.getBlockState(pieTargetBase.above()).is(HearthBlocks.PUMPKIN_PIE),
                    "Sneak-using vanilla Pumpkin Pie did not place sliceable HearthBlocks.PUMPKIN_PIE");
            });

            context.waitTicks(90);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();
                check(player.getHealth() > 12.0F, "Comfort status effect did not regenerate player health (health=" + player.getHealth() + ")");
                BasketBlockEntity basket = (BasketBlockEntity) level.getBlockEntity(origin.offset(4, 0, 0));
                check(basket != null && basket.countItem(HearthItems.TOMATO) == 3,
                    "Basket did not capture dropped tomatoes (count=" + (basket == null ? -1 : basket.countItem(HearthItems.TOMATO)) + ")");
                CuttingBoardBlockEntity dispBoard = (CuttingBoardBlockEntity) level.getBlockEntity(origin.offset(5, 0, 2));
                check(dispBoard != null && dispBoard.isEmpty(), "Dispenser failed to cut beef on facing Cutting Board via CuttingBoardDispenserMixin");
                DispenserBlockEntity dispBe = (DispenserBlockEntity) level.getBlockEntity(origin.offset(6, 0, 2));
                check(dispBe != null && dispBe.getItem(0).getDamageValue() == 1, "Dispenser knife should take 1 durability damage");
            });
            context.waitTicks(2);
        } finally {
            HearthConfigLoader.overrideForTest(HearthConfig.DEFAULTS);
            world.close();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("HearthHarvestClientGameTest failed: " + message);
        }
    }

    private static SignText signText(SignText base, String line1, String line2) {
        List<Component> lines = List.of(Component.empty(), Component.literal(line1), Component.literal(line2), Component.empty());
        return new SignText(lines, lines, base.getColor(), base.hasGlowingText());
    }
}

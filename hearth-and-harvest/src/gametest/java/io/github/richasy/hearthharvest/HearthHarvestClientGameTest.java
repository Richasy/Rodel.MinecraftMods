package io.github.richasy.hearthharvest;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.api.thermal.HeatLevel;
import io.github.richasy.hearthharvest.api.thermal.HeatSourceRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.client.screen.ClientRecipeBookCache;
import io.github.richasy.hearthharvest.client.screen.CookingPotScreen;
import io.github.richasy.hearthharvest.client.screen.CrabTrapScreen;
import io.github.richasy.hearthharvest.client.screen.KegScreen;
import io.github.richasy.hearthharvest.client.screen.KettleScreen;
import io.github.richasy.hearthharvest.client.screen.TasteJournalScreen;
import io.github.richasy.hearthharvest.client.tooltip.FoodTooltipHandler;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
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
import io.github.richasy.hearthharvest.content.aquaculture.SunkenCrateBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlock;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlockEntity;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.FishingSessionManager;
import io.github.richasy.hearthharvest.content.fishing.FishingShoalManager;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlock;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlockEntity;
import io.github.richasy.hearthharvest.content.agriculture.CornCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.FruitTreeLeavesBlock;
import io.github.richasy.hearthharvest.content.agriculture.OrganicCompostBlock;
import io.github.richasy.hearthharvest.content.agriculture.PerennialBushCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.PlanterBoxBlock;
import io.github.richasy.hearthharvest.content.agriculture.RiceCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.RightClickHarvestHandler;
import io.github.richasy.hearthharvest.content.agriculture.ScarecrowBlock;
import io.github.richasy.hearthharvest.content.agriculture.ScarecrowBlockEntity;
import io.github.richasy.hearthharvest.content.agriculture.TeaBushBlock;
import io.github.richasy.hearthharvest.content.agriculture.TomatoVineBlock;
import io.github.richasy.hearthharvest.content.agriculture.WoodenTrellisBlock;
import io.github.richasy.hearthharvest.content.building.CanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.RopeBlock;
import io.github.richasy.hearthharvest.content.culinary.CheeseWheelBlock;
import io.github.richasy.hearthharvest.content.culinary.CulinaryConsumptionService;
import io.github.richasy.hearthharvest.content.culinary.FeastBlock;
import io.github.richasy.hearthharvest.content.culinary.FilledCopperCupItem;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.content.culinary.PieBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishPlacementHandler;
import io.github.richasy.hearthharvest.content.culinary.TableBanquetService;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.content.culinary.UnripeCheeseWheelBlock;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.recipe.CopperCupPouringRecipe;
import io.github.richasy.hearthharvest.content.recipe.FoodSeasoningRecipe;
import io.github.richasy.hearthharvest.content.recipe.FoodServingRecipe;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthCreativeTab;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.tool.BackstabbingEnchantment;
import io.github.richasy.hearthharvest.content.tool.CopperWateringCanItem;
import io.github.richasy.hearthharvest.content.tool.RottenTomatoProjectile;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import io.github.richasy.hearthharvest.content.workstation.BasketBlock;
import io.github.richasy.hearthharvest.content.workstation.BasketBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CookingPotMenu;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KegBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlockEntity;
import io.github.richasy.hearthharvest.content.worldgen.HearthStructure;
import io.github.richasy.hearthharvest.content.worldgen.HearthStructurePiece;
import io.github.richasy.hearthharvest.integration.ChefVillagerIntegration;
import io.github.richasy.hearthharvest.integration.WorldGenIntegration;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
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
        AtomicBoolean potStirFired = new AtomicBoolean(false);
        AtomicBoolean boardChopFired = new AtomicBoolean(false);
        AtomicBoolean skilletFlipFired = new AtomicBoolean(false);
        AtomicBoolean tableEatFired = new AtomicBoolean(false);
        AtomicBoolean milestoneUnlockedFired = new AtomicBoolean(false);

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
        CulinaryEvents.WORKSTATION_INTERACTED.register((level, pos, player, action) -> {
            if (action == CulinaryEvents.WorkstationAction.POT_STIR) {
                potStirFired.set(true);
            } else if (action == CulinaryEvents.WorkstationAction.BOARD_CHOP) {
                boardChopFired.set(true);
            } else if (action == CulinaryEvents.WorkstationAction.SKILLET_FLIP) {
                skilletFlipFired.set(true);
            }
        });
        CulinaryEvents.FOOD_CONSUMED.register((level, player, food, fromTable) -> {
            if (fromTable && food.is(HearthItems.BEEF_STEW)) {
                tableEatFired.set(true);
            }
        });
        CulinaryEvents.FOOD_TASTED.register((player, foodId, totalUniqueCount, unlockedNewHeart) -> {
            if (unlockedNewHeart) {
                milestoneUnlockedFired.set(true);
            }
        });

        try {
            HearthConfigLoader.overrideForTest(
                HearthConfig.DEFAULTS
                    .withCookingSpeedMultiplier(10.0F)
                    .withBrewing(new HearthConfig.BrewingConfig(10.0F, 0.08F, true, 10.0F, true))
            );

            context.runOnClient(m -> {
                m.options.pauseOnLostFocus = false;
                m.options.guiScale().set(3);
                if (m.getWindow().getScreenWidth() != 1280 || m.getWindow().getScreenHeight() != 800) {
                    m.getWindow().setWindowed(1280, 800);
                }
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
                check(hhBlocks == 199, "Expected 199 Hearth & Harvest blocks, found " + hhBlocks);
                check(hhItems == 438, "Expected 438 Hearth & Harvest items, found " + hhItems);
                check(HearthCreativeTab.MAIN_TAB != null, "Creative tab was not registered");
                check(new ItemStack(HearthItems.STRAW).has(DataComponents.COMPOSTABLE), "Straw must have 26.3 COMPOSTABLE component");
                check(new ItemStack(HearthItems.STRAW).has(DataComponents.COOKING_FUEL), "Straw must have 26.3 COOKING_FUEL component");
                check(new ItemStack(HearthItems.WOODEN_BASKET).has(DataComponents.COOKING_FUEL), "Wooden Basket must be furnace fuel");

                // Verify Pale Oak Cabinet & Fabric Conventional Tags v2 bridge at runtime
                check(new ItemStack(HearthItems.IRON_KNIFE).is(HearthTags.Conventional.KNIVES), "Iron Knife must belong to c:tools/knife");
                check(new ItemStack(HearthItems.BEEF_STEW).is(HearthTags.Conventional.SOUPS), "Beef Stew must belong to c:foods/soup");
                check(new ItemStack(HearthItems.PALE_OAK_CABINET).is(HearthTags.Conventional.WOODEN_BARRELS_ITEM), "Pale Oak Cabinet must belong to c:barrels/wooden");
                check(HearthBlocks.PALE_OAK_CABINET.defaultBlockState().is(HearthTags.Conventional.WOODEN_BARRELS_BLOCK), "Pale Oak Cabinet block must belong to c:barrels/wooden");

                // Verify native 26.3 Backstabbing enchantment registry & rear-vs-front damage multiplier
                var enchLookup = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var backstabHolder = enchLookup.get(BackstabbingEnchantment.KEY).orElseThrow(() -> new AssertionError("Missing hearthharvest:backstabbing enchantment"));
                ItemStack backstabKnife = new ItemStack(HearthItems.IRON_KNIFE);
                backstabKnife.enchant(backstabHolder, 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, backstabKnife);
                Husk frontTarget = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
                Husk rearTarget = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
                check(frontTarget != null && rearTarget != null, "Failed to spawn Backstabbing test husks");
                frontTarget.setNoAi(true);
                rearTarget.setNoAi(true);
                frontTarget.snapTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 4.5, 0.0F, 0.0F);
                rearTarget.snapTo(origin.getX() + 2.5, origin.getY(), origin.getZ() + 4.5, 0.0F, 0.0F);
                level.addFreshEntity(frontTarget);
                level.addFreshEntity(rearTarget);
                player.snapTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 6.5, 180.0F, 0.0F);
                float frontBefore = frontTarget.getHealth();
                frontTarget.hurtServer(level, level.damageSources().playerAttack(player), 5.0F);
                float frontDealt = frontBefore - frontTarget.getHealth();
                player.snapTo(origin.getX() + 2.5, origin.getY(), origin.getZ() + 2.5, 0.0F, 0.0F);
                float rearBefore = rearTarget.getHealth();
                rearTarget.hurtServer(level, level.damageSources().playerAttack(player), 5.0F);
                float rearDealt = rearBefore - rearTarget.getHealth();
                check(rearDealt > frontDealt * 1.45F, "Backstabbing III rear damage (" + rearDealt + ") must significantly exceed front damage (" + frontDealt + ")");
                frontTarget.discard();
                rearTarget.discard();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

                long hhAdvs = server.getAdvancements().getAllAdvancements().stream()
                    .filter(h -> h.id().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                check(hhAdvs == 40, "Expected 40 Hearth & Harvest advancements loaded, found " + hhAdvs);

                long hhTrades = server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE).listElementIds()
                    .filter(k -> k.identifier().getNamespace().equals(HearthHarvestApi.MOD_ID)).count();
                check(hhTrades == 34, "Expected 34 Hearth & Harvest villager trades loaded, found " + hhTrades);

                var tradeSetLookup = server.registryAccess().lookupOrThrow(Registries.TRADE_SET);
                for (var ts : List.of(
                    ChefVillagerIntegration.CHEF_LEVEL_1,
                    ChefVillagerIntegration.CHEF_LEVEL_2,
                    ChefVillagerIntegration.CHEF_LEVEL_3,
                    ChefVillagerIntegration.CHEF_LEVEL_4,
                    ChefVillagerIntegration.CHEF_LEVEL_5
                )) {
                    check(tradeSetLookup.get(ts).isPresent(), "Missing Chef TradeSet in 26.3 registry: " + ts.identifier());
                }

                var structureLookup = server.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                for (String sName : List.of("farmstead_kitchen", "garden_waystation", "coastal_crab_shack", "angler_wharf")) {
                    var sKey = ResourceKey.create(Registries.STRUCTURE, HearthHarvestApi.id(sName));
                    check(structureLookup.get(sKey).isPresent(), "Missing worldgen structure: " + sName);
                }
                var structureSetLookup = server.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
                check(
                    structureSetLookup.get(ResourceKey.create(Registries.STRUCTURE_SET, HearthHarvestApi.id("hearth_structures"))).isPresent(),
                    "Missing worldgen structure_set hearth_structures"
                );

                var placedLookup = server.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
                for (var key : List.of(
                    WorldGenIntegration.PATCH_WILD_CABBAGES,
                    WorldGenIntegration.PATCH_WILD_ONIONS,
                    WorldGenIntegration.PATCH_WILD_TOMATOES,
                    WorldGenIntegration.PATCH_WILD_CARROTS,
                    WorldGenIntegration.PATCH_WILD_POTATOES,
                    WorldGenIntegration.PATCH_WILD_BEETROOTS,
                    WorldGenIntegration.PATCH_WILD_RICE,
                    WorldGenIntegration.PATCH_WILD_TEA_BUSH,
                    WorldGenIntegration.PATCH_WILD_CAVE_CARROTS,
                    WorldGenIntegration.PATCH_WILD_CHILI_BUSH,
                    WorldGenIntegration.PATCH_WILD_CORN,
                    WorldGenIntegration.PATCH_WILD_GRAPES,
                    WorldGenIntegration.PATCH_WILD_SOYBEANS,
                    WorldGenIntegration.PATCH_WILD_GARLIC,
                    WorldGenIntegration.PATCH_WILD_SWEET_POTATOES,
                    WorldGenIntegration.PATCH_WILD_CUCUMBERS,
                    WorldGenIntegration.PATCH_WILD_BELL_PEPPERS,
                    WorldGenIntegration.PATCH_WILD_STRAWBERRIES,
                    WorldGenIntegration.PATCH_WILD_COFFEE_BUSH,
                    WorldGenIntegration.TREES_LEMON,
                    WorldGenIntegration.TREES_PEACH
                )) {
                    check(placedLookup.get(key).isPresent(), "Missing placed_feature in 26.3 registry: " + key.identifier());
                }

                long cookingRecipes = server.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == HearthRecipes.COOKING_TYPE).count();
                long cuttingRecipes = server.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == HearthRecipes.CUTTING_TYPE).count();
                long fermentingRecipes = server.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == HearthRecipes.FERMENTING_TYPE).count();
                long kettleRecipes = server.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == HearthRecipes.KETTLE_TYPE).count();
                check(cookingRecipes >= 50, "Expected >=50 Cooking Pot recipes, loaded " + cookingRecipes);
                check(cuttingRecipes >= 48, "Expected >=48 Cutting Board recipes, loaded " + cuttingRecipes);
                check(fermentingRecipes >= 14, "Expected >=14 Fermenting Keg recipes, loaded " + fermentingRecipes);
                check(kettleRecipes >= 10, "Expected >=10 Kettle brewing recipes, loaded " + kettleRecipes);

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
                // Populate Cooking Pot with simmering ingredients so BER shows orbiting soup ingredients in kitchen screenshot
                if (level.getBlockEntity(origin.offset(-1, 1, 0)) instanceof CookingPotBlockEntity potBe) {
                    potBe.setItem(0, new ItemStack(Items.CARROT));
                    potBe.setItem(1, new ItemStack(Items.POTATO));
                    potBe.setItem(2, new ItemStack(HearthItems.ONION));
                }

                // Build a cozy dining counter in front showcasing all 5 universal 3D PlatingForms
                for (int dx = -1; dx <= 3; dx++) {
                    level.setBlock(origin.offset(dx, 0, 2), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                }
                placeShowcaseDish(level, origin.offset(-1, 1, 2), PlatingForm.BOWL, new ItemStack(HearthItems.BEEF_STEW), 1);
                placeShowcaseDish(level, origin.offset(0, 1, 2), PlatingForm.PLATE, new ItemStack(HearthItems.STEAK_AND_POTATOES), 1);
                placeShowcaseDish(level, origin.offset(1, 1, 2), PlatingForm.HANDHELD, new ItemStack(HearthItems.HAMBURGER), 2);
                placeShowcaseDish(level, origin.offset(2, 1, 2), PlatingForm.BOTTLE, new ItemStack(HearthItems.APPLE_CIDER), 2);
                placeShowcaseDish(level, origin.offset(3, 1, 2), PlatingForm.CUP, new ItemStack(HearthItems.GLOW_BERRY_CUSTARD), 2);

                player.setGameMode(GameType.CREATIVE);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.IRON_KNIFE));
                player.getInventory().setItem(1, new ItemStack(HearthItems.COOKING_POT));
                player.getInventory().setItem(2, new ItemStack(HearthItems.SKILLET));
                player.getInventory().setItem(3, new ItemStack(HearthItems.BEEF_STEW));
                player.getInventory().setItem(4, new ItemStack(HearthItems.APPLE_CIDER));
                player.getInventory().setItem(5, new ItemStack(HearthItems.TASTE_JOURNAL));
                player.teleportTo(0.5, origin.getY() + 1.9, 4.9);
                player.setYRot(180.0F);
                player.setXRot(25.0F);
                player.inventoryMenu.broadcastChanges();
            });

            context.waitTicks(4);
            context.runOnClient(m -> {
                m.player.setYRot(180.0F);
                m.player.setXRot(25.0F);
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
                check(ThermalRegistry.sampleForAppliance(level, potPos).effectiveTier() == ThermalTier.WARM, "Lit stove must resolve to ThermalTier.WARM");
                level.setBlock(stoveUnderPot, level.getBlockState(stoveUnderPot).setValue(StoveBlock.LIT, false), Block.UPDATE_ALL);
                check(HeatSourceRegistry.resolveForAppliance(level, potPos) == HeatLevel.COLD, "Cooking Pot over unlit stove must be COLD");
                check(ThermalRegistry.sampleForAppliance(level, potPos).effectiveTier() == ThermalTier.AMBIENT, "Unlit stove must resolve to ThermalTier.AMBIENT");
                level.setBlock(stoveUnderPot, level.getBlockState(stoveUnderPot).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);

                // Verify 5-tier bidirectional thermal sampling (SCORCHING + FRIGID + CHILLY + cancellation)
                BlockPos thermalProbe = origin.offset(-5, 1, -2);
                level.setBlock(thermalProbe.below(), Blocks.SOUL_CAMPFIRE.defaultBlockState(), Block.UPDATE_ALL);
                check(ThermalRegistry.sampleForAppliance(level, thermalProbe).effectiveTier() == ThermalTier.SCORCHING, "Soul campfire must resolve to SCORCHING");
                level.setBlock(thermalProbe.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(thermalProbe.east(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(thermalProbe.west(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                check(ThermalRegistry.sampleNeighborhood(level, thermalProbe).effectiveTier() == ThermalTier.FRIGID, "Two packed ice neighbors must chill probe to FRIGID");
                level.setBlock(thermalProbe.east(), Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(thermalProbe.west(), Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
                check(ThermalRegistry.sampleNeighborhood(level, thermalProbe).effectiveTier() == ThermalTier.CHILLY, "Two ice neighbors must chill probe to CHILLY");
                level.setBlock(thermalProbe.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(thermalProbe.west(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

                BlockPos condStove = origin.offset(-5, 0, -4);
                level.setBlock(condStove, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(condStove.above(), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_ALL);
                check(HeatSourceRegistry.isHeated(level, condStove.above(2)), "Hopper must conduct heat to appliance above");
                check(ThermalRegistry.sampleForAppliance(level, condStove.above(2)).conducted(), "ThermalSample must flag hopper conduction");

                CookingPotBlockEntity pot = (CookingPotBlockEntity) level.getBlockEntity(potPos);
                check(pot != null, "Missing CookingPotBlockEntity");
                pot.clearContent();
                pot.setItem(0, new ItemStack(Items.BEEF));
                pot.setItem(1, new ItemStack(Items.CARROT));
                pot.setItem(2, new ItemStack(Items.POTATO));
                pot.setItem(CookingPotBlockEntity.CONTAINER_SLOT, new ItemStack(Items.BOWL));

                // Verify slot locking + hopper filtering + ghost filter retention via CookingPotMenu
                pot.toggleInputSlotLock(0); // lock slot 0 to Beef
                pot.toggleInputSlotLock(3); // lock slot 3 empty (blocked)
                check(pot.isInputSlotLocked(0), "Slot 0 must be locked");
                check(pot.canPlaceItemThroughFace(0, new ItemStack(Items.BEEF), Direction.UP), "Locked beef slot must accept beef");
                check(!pot.canPlaceItemThroughFace(0, new ItemStack(Items.CARROT), Direction.UP), "Locked beef slot must reject carrot");
                check(!pot.canPlaceItemThroughFace(3, new ItemStack(Items.BEEF), Direction.UP), "Locked empty slot must block hoppers");

                // Verify in-world stirring accelerates cooking and emits WORKSTATION_INTERACTED(POT_STIR)
                check(pot.tryStir(player), "In-world Cooking Pot stirring failed");
                check(potStirFired.get(), "WORKSTATION_INTERACTED(POT_STIR) did not fire");
                check(pot.getCookTime() > 0 || !pot.getItem(CookingPotBlockEntity.MEAL_SLOT).isEmpty() || !pot.getItem(CookingPotBlockEntity.OUTPUT_SLOT).isEmpty(),
                    "Pot stir did not advance cooking progress");

                player.openMenu(pot);
            });

            context.waitFor(m -> m.gui.screen() instanceof CookingPotScreen);
            context.runOnClient(m -> {
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COOKING_POT).size() >= 37,
                    "Expected >=37 synced Cooking Pot recipes on client, got " + ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COOKING_POT).size());
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.FERMENTING_KEG).size() >= 10,
                    "Expected >=10 synced Keg recipes on client");
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COPPER_KETTLE).size() >= 6,
                    "Expected >=6 synced Kettle recipes on client");
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.CUTTING_BOARD).size() >= 36,
                    "Expected >=36 synced Cutting Board recipes on client");
                if (m.gui.screen() instanceof CookingPotScreen potScreen) {
                    potScreen.toggleRecipeGuide();
                    check(potScreen.isRecipeGuideOpen(), "Cooking Pot Recipe Book drawer did not open");
                    check(potScreen.recipeGuidePanel().filteredEntries().size() >= 37, "Recipe Book filtered list unexpectedly empty");
                }
            });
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
                // Even after beef is consumed, slot 0 must remember its ghost Beef filter and block Carrot
                check(pot.getItem(0).isEmpty() && pot.isInputSlotLocked(0), "Slot 0 must remain locked with ghost filter after drain");
                check(pot.canPlaceItemThroughFace(0, new ItemStack(Items.BEEF), Direction.UP), "Drained locked slot 0 must still accept beef");
                check(!pot.canPlaceItemThroughFace(0, new ItemStack(Items.CARROT), Direction.UP), "Drained locked slot 0 must still reject carrot");
                if (player.containerMenu instanceof CookingPotMenu potMenu) {
                    check(potMenu.clickMenuButton(player, CookingPotMenu.BUTTON_UNLOCK_ALL), "Menu unlock-all button failed");
                } else {
                    pot.unlockAllInputSlots();
                }
                check(!pot.isInputSlotLocked(0) && !pot.isInputSlotLocked(3), "Unlock-all failed to clear slot locks");
                pot.clearContent();
                player.getInventory().setItem(9, new ItemStack(Items.BEEF, 2));
                player.getInventory().setItem(10, new ItemStack(Items.CARROT, 2));
                player.getInventory().setItem(11, new ItemStack(Items.POTATO, 2));
                player.getInventory().setItem(12, new ItemStack(Items.BOWL, 2));
                player.containerMenu.broadcastChanges();
            });
            context.waitTicks(2);
            context.runOnClient(m -> {
                if (m.gui.screen() instanceof CookingPotScreen potScreen) {
                    var beefStewEntry = ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COOKING_POT).stream()
                        .filter(e -> e.recipeId().getPath().equals("cooking/beef_stew"))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("Missing cooking/beef_stew in client recipe cache"));
                    potScreen.recipeGuidePanel().requestFill(beefStewEntry, false);
                }
            });
            context.waitTicks(6);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                CookingPotBlockEntity pot = (CookingPotBlockEntity) player.level().getBlockEntity(potPos);
                check(pot != null, "Pot vanished after Recipe Book quick-fill");
                int filledInputs = 0;
                for (int i = 0; i < CookingPotBlockEntity.INPUT_SLOTS; i++) {
                    if (!pot.getItem(i).isEmpty()) {
                        filledInputs++;
                    }
                }
                check(filledInputs >= 3, "Recipe Book C2S quick-fill expected >=3 filled input slots, found " + filledInputs);
                check(pot.getItem(CookingPotBlockEntity.CONTAINER_SLOT).is(Items.BOWL), "Recipe Book C2S quick-fill did not place Bowl in container slot");
                pot.clearContent();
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
                // Default cuttingBoardChopsRequired = 2: first chop advances progress without destroying ingredient or knife durability
                check(board.processItemUsingTool(knife, player, InteractionHand.MAIN_HAND), "Cutting board first chop failed");
                check(!board.isEmpty() && board.getChopProgress() == 1, "Expected chopProgress == 1 after first chop");
                check(boardChopFired.get(), "WORKSTATION_INTERACTED(BOARD_CHOP) did not fire");
                check(knife.getDamageValue() == 0, "Intermediate chop should not double-charge durability");
                // Second chop finishes carving and drops Minced Beef
                check(board.processItemUsingTool(knife, player, InteractionHand.MAIN_HAND), "Cutting board final chop failed");
                check(board.isEmpty(), "Cutting board should be empty after carving");
                check(knife.getDamageValue() == 1, "Knife should take 1 durability damage when cutting");
                check(itemCutFired.get(), "CulinaryEvents.ITEM_CUT did not fire");

                // Verify Skillet in-world flip/toss mechanic
                BlockPos skilletPos = origin.offset(0, 1, 0);
                SkilletBlockEntity skillet = (SkilletBlockEntity) level.getBlockEntity(skilletPos);
                check(skillet != null, "Missing SkilletBlockEntity");
                if (skillet.getStoredStack().isEmpty()) {
                    skillet.tryAddFood(new ItemStack(HearthItems.BACON, 2), false);
                }
                check(skillet.tryFlip(player), "Skillet flip interaction failed");
                check(skillet.isFlipped() && skilletFlipFired.get(), "Skillet flip state or WORKSTATION_INTERACTED(SKILLET_FLIP) missing");

                List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(6));
                check(drops.stream().anyMatch(e -> e.getItem().is(HearthItems.MINCED_BEEF)), "Minced beef drop missing from cutting board");

                // Verify Universal 3D Table Plating (place, stack, pickup, direct sneak-eat)
                BlockPos bottleDishPos = origin.offset(2, 1, 2);
                PlatedDishBlockEntity bottleDish = (PlatedDishBlockEntity) level.getBlockEntity(bottleDishPos);
                check(bottleDish != null && bottleDish.getPortionCount() == 2, "Expected 2 stacked Apple Cider bottles on table");
                level.getBlockState(bottleDishPos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(bottleDishPos), Direction.UP, bottleDishPos, false));
                check(bottleDish.getPortionCount() == 1, "Empty-hand right-click should pick up 1 bottle from plated dish");

                // Direct table eating on plated Beef Stew (sneak + empty-hand)
                BlockPos stewDishPos = origin.offset(-1, 1, 2);
                player.removeEffect(HearthEffects.COMFORT);
                player.getFoodData().setFoodLevel(10);
                player.setShiftKeyDown(true);
                InteractionResult tableEat = level.getBlockState(stewDishPos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(stewDishPos), Direction.UP, stewDishPos, false));
                player.setShiftKeyDown(false);
                check(tableEat.consumesAction(), "Sneak-eating plated Beef Stew failed");
                check(level.getBlockState(stewDishPos).isAir(), "Plated Beef Stew block should clear after eating");
                check(player.hasEffect(HearthEffects.COMFORT), "Direct table eating must apply Comfort effect");
                check(tableEatFired.get(), "FOOD_CONSUMED(fromTable=true) did not fire");
                check(TasteJournalService.getData(player).hasTasted(BuiltInRegistries.ITEM.getKey(HearthItems.BEEF_STEW)),
                    "Direct table eating must record Beef Stew in Taste Journal");

                // Verify Taste Journal: untasted full-hunger eating + 5-dish +1 Heart permanent modifier
                player.removeEffect(HearthEffects.NOURISHMENT);
                player.getFoodData().setFoodLevel(20);
                player.getFoodData().setSaturation(5.0F);
                ItemStack friedEgg = new ItemStack(HearthItems.FRIED_EGG);
                Consumable eggConsumable = friedEgg.get(DataComponents.CONSUMABLE);
                check(eggConsumable != null && eggConsumable.canConsume(player, friedEgg),
                    "Untasted Fried Egg must be edible even at full hunger");
                friedEgg.finishUsingItem(level, player);
                check(!eggConsumable.canConsume(player, new ItemStack(HearthItems.FRIED_EGG)),
                    "Already-tasted Fried Egg must not bypass full-hunger check once tasted");

                // Taste 3 more distinct dishes (total 5 unique: beef_stew, fried_egg, hamburger, chicken_soup, grilled_salmon)
                new ItemStack(HearthItems.HAMBURGER).finishUsingItem(level, player);
                new ItemStack(HearthItems.CHICKEN_SOUP).finishUsingItem(level, player);
                new ItemStack(HearthItems.GRILLED_SALMON).finishUsingItem(level, player);
                check(TasteJournalService.getData(player).uniqueCount() >= 5, "Expected >=5 unique dishes tasted");
                check(milestoneUnlockedFired.get(), "FOOD_TASTED milestone flag did not fire at 5 dishes");
                check(player.getMaxHealth() >= 22.0F, "Expected permanent +1 heart (22.0 HP) from Taste Journal, got " + player.getMaxHealth());

                // Restore Beef Stew showcase plate and verify PlatedDishPlacementHandler directly
                ItemStack freshStew = new ItemStack(HearthItems.BEEF_STEW);
                check(PlatedDishPlacementHandler.tryPlaceDish(level, stewDishPos, player, freshStew, PlatingForm.BOWL).consumesAction(),
                    "PlatedDishPlacementHandler failed to re-plate Beef Stew");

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
                check(player.hasEffect(HearthEffects.NOURISHMENT), "Finishing vanilla Mushroom Stew must grant Nourishment via CulinaryConsumptionService");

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
            // Verify client native food tooltips & Taste Journal screen rendering
            context.runOnClient(m -> {
                List<Component> stewTip = new ArrayList<>();
                FoodTooltipHandler.appendTooltip(new ItemStack(HearthItems.BEEF_STEW), Item.TooltipContext.EMPTY, TooltipFlag.NORMAL, stewTip);
                check(stewTip.size() >= 3, "Expected effect + plating + journal tooltip lines on Beef Stew, got " + stewTip.size());

                List<Component> cocoaTip = new ArrayList<>();
                FoodTooltipHandler.appendTooltip(new ItemStack(HearthItems.HOT_COCOA), Item.TooltipContext.EMPTY, TooltipFlag.NORMAL, cocoaTip);
                check(cocoaTip.size() >= 2, "Expected special action + plating tooltip lines on Hot Cocoa, got " + cocoaTip.size());

                check(CulinaryRegistry.resolve(new ItemStack(HearthItems.APPLE_CIDER)).isPresent(), "Apple Cider must have culinary metadata");
                m.gui.setScreen(new TasteJournalScreen(m.player));
            });
            context.waitFor(m -> m.gui.screen() instanceof TasteJournalScreen);
            context.waitTicks(8);
            context.takeScreenshot("hearthharvest-taste-journal");
            context.runOnClient(m -> {
                if (m.gui.screen() != null) {
                    m.gui.screen().onClose();
                }
            });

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

            // ==================== PHASE 2 END-TO-END VERIFICATION ====================
            final BlockPos p2Origin = origin.offset(18, 0, 0);
            final BlockPos kegPos = p2Origin.offset(-2, 0, 0);
            final BlockPos kettlePos = p2Origin.offset(0, 1, 0);
            final BlockPos trapPos = p2Origin.offset(3, -1, 1);

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();

                for (int x = -6; x <= 6; x++) {
                    for (int z = -5; z <= 6; z++) {
                        level.setBlock(p2Origin.offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_ALL);
                        for (int y = 0; y <= 6; y++) {
                            level.setBlock(p2Origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }

                // Build Phase 2 culinary showcase: Keg, Nether Stove + Kettle, Cheeses, Tea Bushes, Crab Trap pool, Plated Cup & Chef Villager
                level.setBlock(kegPos, HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(-1, 0, 0), HearthBlocks.OAK_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(-1, 1, 0), HearthBlocks.FLAXEN_CHEESE_WHEEL.defaultBlockState().setValue(CheeseWheelBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(0, 0, 0), HearthBlocks.NETHER_STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                level.setBlock(kettlePos, HearthBlocks.KETTLE.defaultBlockState().setValue(KettleBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(1, 0, 0), HearthBlocks.CRIMSON_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(1, 1, 0), HearthBlocks.SCARLET_CHEESE_WHEEL.defaultBlockState().setValue(CheeseWheelBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

                // Verify Nether Stove emits ThermalTier.SCORCHING
                check(ThermalRegistry.sampleForAppliance(level, kettlePos).effectiveTier() == ThermalTier.SCORCHING,
                    "Lit Nether Stove must resolve to ThermalTier.SCORCHING");

                // Tea Bush trio (Green=2, Yellow=3, Black=4) + Cave Carrots + Chili Peppers on Rich Soil
                for (int i = 0; i < 3; i++) {
                    level.setBlock(p2Origin.offset(-3 + i, -1, -2), HearthBlocks.RICH_SOIL.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(p2Origin.offset(-3 + i, 0, -2), HearthBlocks.TEA_BUSH.defaultBlockState().setValue(TeaBushBlock.AGE, 2 + i), Block.UPDATE_ALL);
                }
                level.setBlock(p2Origin.offset(0, -1, -2), HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(0, 0, -2), HearthBlocks.CAVE_CARROT_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(1, -1, -2), HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p2Origin.offset(1, 0, -2), HearthBlocks.CHILI_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);

                // Sunken coastal tidal pool (contained cleanly at y=-1 so water stays inside the basin) + waterlogged Crab Trap
                for (int dx = 2; dx <= 4; dx++) {
                    for (int dz = 0; dz <= 2; dz++) {
                        level.setBlock(p2Origin.offset(dx, -2, dz), Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(p2Origin.offset(dx, -1, dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(trapPos, HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.FACING, Direction.SOUTH).setValue(CrabTrapBlock.WATERLOGGED, true), Block.UPDATE_ALL);
                if (level.getBlockEntity(trapPos) instanceof CrabTrapBlockEntity trap) {
                    trap.setItem(CrabTrapBlockEntity.BAIT_SLOT, new ItemStack(Items.COD, 2));
                    ItemStack caught = trap.performCatch(level, true);
                    check(!caught.isEmpty(), "Crab Trap failed to catch seafood when submerged with bait");
                    check(trap.getItem(CrabTrapBlockEntity.BAIT_SLOT).getCount() == 1, "Crab Trap did not consume 1 bait");
                }

                // Verify Miner's Copper Cup pouring, reverse pouring, Cooking Pot serving, drinking & 3D plating
                CraftingInput pourIn = CraftingInput.of(2, 1, List.of(new ItemStack(HearthItems.COPPER_CUP), new ItemStack(HearthItems.BEEF_STEW)));
                check(CopperCupPouringRecipe.INSTANCE.matches(pourIn, level), "CopperCupPouringRecipe failed to match Copper Cup + Beef Stew");
                ItemStack filledCup = CopperCupPouringRecipe.INSTANCE.assemble(pourIn);
                check(filledCup.is(HearthItems.FILLED_COPPER_CUP), "CopperCupPouringRecipe did not produce Filled Copper Cup");
                check(FilledCopperCupItem.extractUnderlyingSoup(filledCup).is(HearthItems.BEEF_STEW), "Filled Copper Cup lost underlying Beef Stew identity");
                check(CopperCupPouringRecipe.INSTANCE.getRemainingItems(pourIn).get(1).is(Items.BOWL), "Pouring into Copper Cup must return empty Bowl");

                CraftingInput pourBack = CraftingInput.of(2, 1, List.of(filledCup.copy(), new ItemStack(Items.BOWL)));
                check(CopperCupPouringRecipe.INSTANCE.matches(pourBack, level), "Reverse pouring Filled Copper Cup + Bowl failed");
                check(CopperCupPouringRecipe.INSTANCE.assemble(pourBack).is(HearthItems.BEEF_STEW), "Reverse pouring did not restore Beef Stew");
                check(CopperCupPouringRecipe.INSTANCE.getRemainingItems(pourBack).get(0).is(HearthItems.COPPER_CUP), "Reverse pouring did not return empty Copper Cup");

                // Dining table showcasing Copper Cup of Soup, Dragon Breath Stew, Beer & Green Tea
                for (int dx = -2; dx <= 1; dx++) {
                    level.setBlock(p2Origin.offset(dx, 0, 3), Blocks.SPRUCE_SLAB.defaultBlockState(), Block.UPDATE_ALL);
                }
                placeShowcaseDish(level, p2Origin.offset(-2, 1, 3), PlatingForm.CUP, filledCup.copy(), 2);
                placeShowcaseDish(level, p2Origin.offset(-1, 1, 3), PlatingForm.BOWL, new ItemStack(HearthItems.DRAGON_BREATH_STEW), 1);
                placeShowcaseDish(level, p2Origin.offset(0, 1, 3), PlatingForm.CUP, new ItemStack(HearthItems.BEER), 2);
                placeShowcaseDish(level, p2Origin.offset(1, 1, 3), PlatingForm.BOTTLE, new ItemStack(HearthItems.GREEN_TEA), 2);

                // Spawn a Chef Villager right beside the Nether Stove and verify profession + trade offers
                Villager chef = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
                check(chef != null, "Failed to create Chef villager");
                chef.setNoAi(true);
                chef.snapTo(p2Origin.getX() - 3.0 + 0.5, p2Origin.getY(), p2Origin.getZ() + 0.5, 0.0F, 0.0F);
                chef.setVillagerData(chef.getVillagerData().withProfession(level.registryAccess(), ChefVillagerIntegration.CHEF_PROFESSION_KEY));
                level.addFreshEntity(chef);
                check(chef.getVillagerData().profession().is(ChefVillagerIntegration.CHEF_PROFESSION_KEY), "Chef villager profession not assigned");
                check(!chef.getOffers().isEmpty(), "Chef villager generated empty trade offers");

                // Load Keg with Beer recipe (AMBIENT valid) and Kettle with Green Tea recipe (water + SCORCHING heat)
                KegBlockEntity keg = (KegBlockEntity) level.getBlockEntity(kegPos);
                check(keg != null, "Missing KegBlockEntity");
                keg.setItem(0, new ItemStack(Items.WHEAT));
                keg.setItem(1, new ItemStack(Items.WHEAT));
                keg.setItem(2, new ItemStack(Items.BROWN_MUSHROOM));
                keg.setItem(KegBlockEntity.FLUID_SLOT, new ItemStack(Items.WATER_BUCKET));
                keg.setItem(KegBlockEntity.CONTAINER_SLOT, new ItemStack(HearthItems.TANKARD));
                keg.toggleInputSlotLock(0);
                check(keg.isInputSlotLocked(0), "Keg slot lock failed");

                KettleBlockEntity kettle = (KettleBlockEntity) level.getBlockEntity(kettlePos);
                check(kettle != null, "Missing KettleBlockEntity");
                check(kettle.tryAddWater(3), "Kettle water fill failed");
                kettle.setItem(0, new ItemStack(HearthItems.GREEN_TEA_LEAVES));
                kettle.setItem(1, new ItemStack(HearthItems.GREEN_TEA_LEAVES));
                kettle.setItem(KettleBlockEntity.CONTAINER_SLOT, new ItemStack(Items.GLASS_BOTTLE));

                // Verify Cheese aging + knife slicing
                BlockPos unripePos = p2Origin.offset(-4, 0, 0);
                level.setBlock(unripePos, HearthBlocks.UNRIPE_FLAXEN_CHEESE_WHEEL.defaultBlockState(), Block.UPDATE_ALL);
                UnripeCheeseWheelBlock unripe = (UnripeCheeseWheelBlock) HearthBlocks.UNRIPE_FLAXEN_CHEESE_WHEEL;
                for (int step = 0; step <= UnripeCheeseWheelBlock.MAX_AGING_STAGE; step++) {
                    unripe.advanceAging(level, unripePos, level.getBlockState(unripePos));
                }
                check(level.getBlockState(unripePos).is(HearthBlocks.FLAXEN_CHEESE_WHEEL), "Unripe Flaxen Cheese Wheel did not mature into ripe wheel");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HearthItems.IRON_KNIFE));
                level.getBlockState(unripePos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(unripePos), Direction.UP, unripePos, false));
                check(level.getBlockState(unripePos).getValue(CheeseWheelBlock.SERVINGS) == 3, "Slicing Flaxen Cheese Wheel did not decrement servings to 3");

                // Verify Tea Bush 3-stage harvesting (Green -> Yellow -> Black)
                BlockPos testTea = p2Origin.offset(-4, 0, -2);
                level.setBlock(testTea.below(), HearthBlocks.RICH_SOIL.defaultBlockState(), Block.UPDATE_ALL);
                TeaBushBlock teaBlock = (TeaBushBlock) HearthBlocks.TEA_BUSH;
                for (int age : new int[] { 2, 3, 4 }) {
                    level.setBlock(testTea, teaBlock.defaultBlockState().setValue(TeaBushBlock.AGE, age), Block.UPDATE_ALL);
                    check(teaBlock.tryHarvest(level, testTea, level.getBlockState(testTea), false), "Tea bush harvest failed at age " + age);
                    check(level.getBlockState(testTea).getValue(TeaBushBlock.AGE) == 1, "Tea bush did not reset to age 1 after harvest");
                }

                // Verify Tipsy stacking + Green Tea sobering + Coffee Caffeinated
                player.removeAllEffects();
                new ItemStack(HearthItems.STRONGROOT_ALE).finishUsingItem(level, player);
                check(player.hasEffect(HearthEffects.TIPSY), "Drinking Strongroot Ale did not apply Tipsy effect");
                int tipsyBefore = player.getEffect(HearthEffects.TIPSY).getAmplifier();
                new ItemStack(HearthItems.GREEN_TEA).finishUsingItem(level, player);
                int tipsyAfter = player.hasEffect(HearthEffects.TIPSY) ? player.getEffect(HearthEffects.TIPSY).getAmplifier() : -1;
                check(tipsyAfter < tipsyBefore, "Drinking Green Tea did not reduce Tipsy potency");
                new ItemStack(HearthItems.COFFEE).finishUsingItem(level, player);
                check(player.hasEffect(HearthEffects.CAFFEINATED), "Drinking Coffee did not apply Caffeinated effect");

                // Verify Farmstead Kitchen structure piece generates cleanly in-world with resident Chef villager
                BlockPos structBase = origin.offset(34, 0, 0);
                HearthStructurePiece piece = new HearthStructurePiece(level.getRandom(), structBase.getX(), structBase.getZ(), HearthStructure.Variant.FARMSTEAD_KITCHEN);
                BoundingBox sBox = piece.getBoundingBox();
                BoundingBox fullSBox = new BoundingBox(sBox.minX(), level.getMinY(), sBox.minZ(), sBox.maxX(), level.getMaxY(), sBox.maxZ());
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), fullSBox, new ChunkPos(structBase.getX() >> 4, structBase.getZ() >> 4), structBase);

                player.setGameMode(GameType.CREATIVE);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.KEG));
                player.getInventory().setItem(1, new ItemStack(HearthItems.KETTLE));
                player.getInventory().setItem(2, new ItemStack(HearthItems.NETHER_STOVE));
                player.getInventory().setItem(3, filledCup.copy());
                player.getInventory().setItem(4, new ItemStack(HearthItems.BEER));
                player.getInventory().setItem(5, new ItemStack(HearthItems.DRAGON_BREATH_STEW));
                player.teleportTo(p2Origin.getX() + 0.2, p2Origin.getY() + 2.4, p2Origin.getZ() + 6.0);
                player.setYRot(180.0F);
                player.setXRot(24.0F);
                player.inventoryMenu.broadcastChanges();
            });

            context.waitTicks(4);
            context.runOnClient(m -> {
                m.player.setYRot(180.0F);
                m.player.setXRot(24.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(12);
            context.takeScreenshot("hearthharvest-phase2-showcase");

            // Open Keg GUI screenshot & verify fermentation finishes
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                if (player.level().getBlockEntity(kegPos) instanceof KegBlockEntity keg) {
                    player.openMenu(keg);
                }
            });
            context.waitFor(m -> m.gui.screen() instanceof KegScreen);
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-keg-gui");
            context.waitTicks(45);
            context.runOnClient(m -> {
                if (m.gui.screen() != null) m.gui.screen().onClose();
            });

            // Open Kettle GUI screenshot & verify tea steeping finishes
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();
                KegBlockEntity keg = (KegBlockEntity) level.getBlockEntity(kegPos);
                check(keg != null && keg.getItem(KegBlockEntity.OUTPUT_SLOT).is(HearthItems.BEER),
                    "Expected Beer in Keg output slot, found: " + (keg == null ? "null" : keg.getItem(KegBlockEntity.OUTPUT_SLOT)));
                check(keg.getItem(KegBlockEntity.FLUID_SLOT).is(Items.BUCKET), "Expected empty Bucket remainder in Keg fluid slot");
                if (level.getBlockEntity(kettlePos) instanceof KettleBlockEntity kettle) {
                    player.openMenu(kettle);
                }
            });
            context.waitFor(m -> m.gui.screen() instanceof KettleScreen);
            context.waitTicks(8);
            context.takeScreenshot("hearthharvest-kettle-gui");
            context.runOnClient(m -> {
                if (m.gui.screen() != null) m.gui.screen().onClose();
            });

            // Open Crab Trap GUI screenshot & verify Kettle output + Copper Cup tooltip
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();
                KettleBlockEntity kettle = (KettleBlockEntity) level.getBlockEntity(kettlePos);
                check(kettle != null && kettle.getItem(KettleBlockEntity.OUTPUT_SLOT).is(HearthItems.GREEN_TEA),
                    "Expected Green Tea in Kettle output slot, found: " + (kettle == null ? "null" : kettle.getItem(KettleBlockEntity.OUTPUT_SLOT)));
                check(kettle.getWaterLevel() == 2, "Expected Kettle water level to decrement from 3 to 2, got " + kettle.getWaterLevel());
                if (level.getBlockEntity(trapPos) instanceof CrabTrapBlockEntity trap) {
                    player.openMenu(trap);
                }
            });
            context.waitFor(m -> m.gui.screen() instanceof CrabTrapScreen);
            context.waitTicks(8);
            context.takeScreenshot("hearthharvest-crab-trap-gui");
            context.runOnClient(m -> {
                List<Component> cupTip = new ArrayList<>();
                FoodTooltipHandler.appendTooltip(FilledCopperCupItem.createFilledCup(new ItemStack(HearthItems.BEEF_STEW)), Item.TooltipContext.EMPTY, TooltipFlag.NORMAL, cupTip);
                check(cupTip.size() >= 2, "Expected delegated soup tooltip lines on Filled Copper Cup, got " + cupTip.size());
                if (m.gui.screen() != null) m.gui.screen().onClose();
            });
            context.waitTicks(2);

            // ==================== PHASE 3 END-TO-END OVERWORLD HOMESTEAD & ORCHARD ====================
            final BlockPos p3Origin = origin.offset(0, 0, -26);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();

                for (int x = -8; x <= 8; x++) {
                    for (int z = -8; z <= 8; z++) {
                        level.setBlock(p3Origin.offset(x, -2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(p3Origin.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                        for (int y = 0; y <= 7; y++) {
                            level.setBlock(p3Origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }

                // 1. Copper Sprinkler hydrating a seamless 9x9 farmland plot without canals
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        if (x == 0 && z == 0) {
                            level.setBlock(p3Origin.offset(0, -1, 0), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                        } else {
                            level.setBlock(p3Origin.offset(x, -1, z), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 0), Block.UPDATE_ALL);
                        }
                    }
                }
                level.setBlock(p3Origin, HearthBlocks.COPPER_SPRINKLER.defaultBlockState().setValue(CopperSprinklerBlock.ACTIVE, true), Block.UPDATE_ALL);
                int hydrated = CopperSprinklerBlockEntity.hydrateFarmland(level, p3Origin, 4);
                check(hydrated == 80, "Copper Sprinkler must hydrate all 80 surrounding farmland tiles in 9x9, hydrated=" + hydrated);
                check(level.getBlockState(p3Origin.offset(4, -1, 4)).getValue(FarmlandBlock.MOISTURE) == 7, "Corner 9x9 farmland tile not saturated");

                // 2. Copper Watering Can 3x3 manual watering + charge decrement + refill
                BlockPos dryTestPos = p3Origin.offset(6, -1, 6);
                level.setBlock(dryTestPos, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 0), Block.UPDATE_ALL);
                ItemStack wateringCan = new ItemStack(HearthItems.COPPER_WATERING_CAN);
                player.setGameMode(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, wateringCan);
                InteractionResult waterRes = wateringCan.useOn(new UseOnContext(
                    player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(dryTestPos), Direction.UP, dryTestPos, false)
                ));
                check(waterRes.consumesAction(), "Copper Watering Can failed to water farmland");
                check(level.getBlockState(dryTestPos).getValue(FarmlandBlock.MOISTURE) == 7, "Copper Watering Can did not saturate farmland");
                check(CopperWateringCanItem.getCharges(wateringCan) == 31, "Copper Watering Can charge did not decrement to 31");
                InteractionResult refillRes = wateringCan.useOn(new UseOnContext(
                    player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p3Origin.below()), Direction.UP, p3Origin.below(), false)
                ));
                check(refillRes.consumesAction() && CopperWateringCanItem.getCharges(wateringCan) == 32, "Copper Watering Can did not refill to 32");

                // 3. Populate 9x9 field with Overworld crops
                for (int x = -4; x <= -2; x++) {
                    for (int z = -4; z <= -2; z++) {
                        level.setBlock(p3Origin.offset(x, 0, z), HearthBlocks.SOYBEAN_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                    }
                }
                for (int x = 2; x <= 4; x++) {
                    for (int z = -4; z <= -2; z++) {
                        level.setBlock(p3Origin.offset(x, 0, z), HearthBlocks.CORN_CROP.defaultBlockState().setValue(CornCropBlock.HALF, DoubleBlockHalf.LOWER).setValue(CornCropBlock.AGE, 3), Block.UPDATE_ALL);
                        level.setBlock(p3Origin.offset(x, 1, z), HearthBlocks.CORN_CROP.defaultBlockState().setValue(CornCropBlock.HALF, DoubleBlockHalf.UPPER).setValue(CornCropBlock.AGE, 3), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(p3Origin.offset(-3, 0, 2), HearthBlocks.GARLIC_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-2, 0, 2), HearthBlocks.SWEET_POTATO_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-1, 0, 2), HearthBlocks.CUCUMBER_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(1, 0, 2), HearthBlocks.BELL_PEPPER_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);

                // Verify 3x3 Harvest Scythe sweep & auto-replant on Soybeans + 2-high Corn harvest
                ItemStack copperScythe = new ItemStack(HearthItems.COPPER_SCYTHE);
                check(copperScythe.is(HearthTags.Conventional.SCYTHES), "Copper Scythe must belong to c:tools/scythe");
                player.setItemInHand(InteractionHand.MAIN_HAND, copperScythe);
                BlockPos soyCenter = p3Origin.offset(-3, 0, -3);
                InteractionResult scytheRes = copperScythe.useOn(new UseOnContext(
                    player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(soyCenter), Direction.UP, soyCenter, false)
                ));
                check(scytheRes.consumesAction(), "Copper Harvest Scythe 3x3 harvest failed");
                check(level.getBlockState(p3Origin.offset(-4, 0, -4)).getValue(BlockStateProperties.AGE_3) == 0, "Scythe did not auto-replant outer 3x3 soybean cell");
                check(copperScythe.getDamageValue() == 5, "Scythe 9-cell sweep durability cost expected 5, got " + copperScythe.getDamageValue());

                check(RightClickHarvestHandler.harvestSingle(level, p3Origin.offset(-3, 0, 2), player, ItemStack.EMPTY) == 1, "Single-cell Garlic right-click harvest failed");
                check(level.getBlockState(p3Origin.offset(-3, 0, 2)).getValue(BlockStateProperties.AGE_3) == 0, "Garlic did not auto-replant to age 0");
                BlockPos cornSample = p3Origin.offset(2, 1, -4);
                check(RightClickHarvestHandler.harvestSingle(level, cornSample, player, ItemStack.EMPTY) == 1, "Two-block Corn harvest failed");
                check(level.getBlockState(cornSample).isAir() && level.getBlockState(cornSample.below()).getValue(CornCropBlock.AGE) == 0, "Corn did not reset to lower stage 0");

                // Restore lush mature crops for scenic screenshot
                for (int x = -4; x <= -2; x++) {
                    for (int z = -4; z <= -2; z++) {
                        level.setBlock(p3Origin.offset(x, 0, z), HearthBlocks.SOYBEAN_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(p3Origin.offset(-3, 0, 2), HearthBlocks.GARLIC_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(2, 0, -4), HearthBlocks.CORN_CROP.defaultBlockState().setValue(CornCropBlock.HALF, DoubleBlockHalf.LOWER).setValue(CornCropBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(2, 1, -4), HearthBlocks.CORN_CROP.defaultBlockState().setValue(CornCropBlock.HALF, DoubleBlockHalf.UPPER).setValue(CornCropBlock.AGE, 3), Block.UPDATE_ALL);
                for (int x = -4; x <= 4; x++) {
                    if (x == 0) continue;
                    level.setBlock(p3Origin.offset(x, 0, 3), (x < 0 ? HearthBlocks.SWEET_POTATO_CROP : HearthBlocks.BELL_PEPPER_CROP).defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                    level.setBlock(p3Origin.offset(x, 0, 4), (x < 0 ? HearthBlocks.CUCUMBER_CROP : HearthBlocks.GARLIC_CROP).defaultBlockState().setValue(BlockStateProperties.AGE_3, 3), Block.UPDATE_ALL);
                }

                // 4. Wooden Trellis vineyard archway + shear trim + glow berry light
                BlockPos leftBase = p3Origin.offset(-2, 0, -6);
                BlockPos rightBase = p3Origin.offset(2, 0, -6);
                for (int y = 0; y <= 2; y++) {
                    level.setBlock(leftBase.above(y), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                        .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.POST)
                        .setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.GRAPES)
                        .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
                    level.setBlock(rightBase.above(y), HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                        .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.POST)
                        .setValue(WoodenTrellisBlock.VINE, WoodenTrellisBlock.TrellisVine.TOMATO)
                        .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
                }
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos archPos = p3Origin.offset(dx, 2, -6);
                    WoodenTrellisBlock.TrellisVine vine = dx == 0 ? WoodenTrellisBlock.TrellisVine.GLOW_BERRIES : WoodenTrellisBlock.TrellisVine.GRAPES;
                    level.setBlock(archPos, HearthBlocks.WOODEN_TRELLIS.defaultBlockState()
                        .setValue(WoodenTrellisBlock.SHAPE, WoodenTrellisBlock.ShapeProp.CANOPY)
                        .setValue(WoodenTrellisBlock.VINE, vine)
                        .setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);
                }
                BlockPos glowArch = p3Origin.offset(0, 2, -6);
                check(WoodenTrellisBlock.lightEmission(level.getBlockState(glowArch)) == 14, "Mature Glow Berry trellis must emit light 14");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
                level.getBlockState(glowArch).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(glowArch), Direction.SOUTH, glowArch, false));
                check(level.getBlockState(glowArch).getValue(WoodenTrellisBlock.TRIMMED), "Shearing Wooden Trellis did not set TRIMMED=true");
                check(((WoodenTrellisBlock) HearthBlocks.WOODEN_TRELLIS).tryHarvest(level, leftBase.above(), level.getBlockState(leftBase.above())), "Harvesting ripe Grapes from Wooden Trellis failed");
                check(level.getBlockState(leftBase.above()).getValue(WoodenTrellisBlock.AGE) == 1, "Harvested Grape Trellis did not reset to age 1");
                level.setBlock(leftBase.above(), level.getBlockState(leftBase.above()).setValue(WoodenTrellisBlock.AGE, 3), Block.UPDATE_ALL);

                // 5. Planter Box row hosting Strawberries, Jungle Coffee Bush & Wheat
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos pb = p3Origin.offset(-6, 0, dz);
                    level.setBlock(pb, HearthBlocks.PLANTER_BOX.defaultBlockState()
                        .setValue(PlanterBoxBlock.NORTH, dz > -2)
                        .setValue(PlanterBoxBlock.SOUTH, dz < 2), Block.UPDATE_ALL);
                }
                level.setBlock(p3Origin.offset(-6, 1, -2), HearthBlocks.STRAWBERRY_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-6, 1, -1), HearthBlocks.STRAWBERRY_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-6, 1, 0), HearthBlocks.COFFEE_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-6, 1, 1), HearthBlocks.COFFEE_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-6, 1, 2), Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7), Block.UPDATE_ALL);
                check(((PerennialBushCropBlock) HearthBlocks.COFFEE_BUSH).tryHarvest(level, p3Origin.offset(-6, 1, 0), level.getBlockState(p3Origin.offset(-6, 1, 0)), false), "Coffee Bush harvest failed");
                level.setBlock(p3Origin.offset(-6, 1, 0), HearthBlocks.COFFEE_BUSH.defaultBlockState().setValue(PerennialBushCropBlock.AGE, 3), Block.UPDATE_ALL);

                // 6. Two-block Farmhouse Scarecrow
                BlockPos scarecrowPos = p3Origin.offset(5, 0, -2);
                level.setBlock(scarecrowPos, HearthBlocks.SCARECROW.defaultBlockState().setValue(ScarecrowBlock.FACING, Direction.SOUTH).setValue(ScarecrowBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
                level.setBlock(scarecrowPos.above(), HearthBlocks.SCARECROW.defaultBlockState().setValue(ScarecrowBlock.FACING, Direction.SOUTH).setValue(ScarecrowBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
                check(level.getBlockEntity(scarecrowPos) instanceof ScarecrowBlockEntity, "Scarecrow lower half missing ScarecrowBlockEntity");

                // 7. Lemon & Peach Orchard Trees
                placeShowcaseFruitTree(level, p3Origin.offset(-6, 0, -6), HearthBlocks.LEMON_LEAVES);
                placeShowcaseFruitTree(level, p3Origin.offset(6, 0, -6), HearthBlocks.PEACH_LEAVES);
                BlockPos testLemonLeaf = p3Origin.offset(-6, 3, -5);
                level.setBlock(testLemonLeaf, HearthBlocks.LEMON_LEAVES.defaultBlockState().setValue(FruitTreeLeavesBlock.STAGE, 2), Block.UPDATE_ALL);
                check(((FruitTreeLeavesBlock) HearthBlocks.LEMON_LEAVES).tryHarvest(level, testLemonLeaf, level.getBlockState(testLemonLeaf), new ItemStack(Items.SHEARS)), "Shear harvesting Lemon Leaves failed");
                check(level.getBlockState(testLemonLeaf).getValue(FruitTreeLeavesBlock.STAGE) == 0, "Harvested Lemon Leaves did not reset to stage 0");
                level.setBlock(testLemonLeaf, HearthBlocks.LEMON_LEAVES.defaultBlockState().setValue(FruitTreeLeavesBlock.STAGE, 2), Block.UPDATE_ALL);

                // 8. Phase 3 Harvest Banquet Counter + Crates & Bags
                Block[] crates = {
                    HearthBlocks.CORN_CRATE, HearthBlocks.GRAPE_CRATE, HearthBlocks.SOYBEAN_BAG,
                    HearthBlocks.GARLIC_CRATE, HearthBlocks.SWEET_POTATO_CRATE, HearthBlocks.STRAWBERRY_CRATE,
                    HearthBlocks.LEMON_CRATE, HearthBlocks.PEACH_CRATE, HearthBlocks.COFFEE_BEAN_BAG
                };
                for (int i = 0; i < crates.length; i++) {
                    level.setBlock(p3Origin.offset(-4 + i, 0, 6), crates[i].defaultBlockState(), Block.UPDATE_ALL);
                }
                level.setBlock(p3Origin.offset(-4, 1, 6), HearthBlocks.STRAWBERRY_CREAM_PIE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-3, 1, 6), HearthBlocks.SWEET_POTATO_PIE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p3Origin.offset(-2, 1, 6), HearthBlocks.ORCHARD_HARVEST_FEAST_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                placeShowcaseDish(level, p3Origin.offset(-1, 1, 6), PlatingForm.BOWL, new ItemStack(HearthItems.MAPO_TOFU), 1);
                placeShowcaseDish(level, p3Origin.offset(0, 1, 6), PlatingForm.PLATE, new ItemStack(HearthItems.TERIYAKI_TOFU_RICE), 1);
                placeShowcaseDish(level, p3Origin.offset(1, 1, 6), PlatingForm.HANDHELD, new ItemStack(HearthItems.CORN_TACO), 2);
                placeShowcaseDish(level, p3Origin.offset(2, 1, 6), PlatingForm.BOTTLE, new ItemStack(HearthItems.RED_WINE), 2);
                placeShowcaseDish(level, p3Origin.offset(3, 1, 6), PlatingForm.BOTTLE, new ItemStack(HearthItems.PEACH_OOLONG_TEA), 2);
                placeShowcaseDish(level, p3Origin.offset(4, 1, 6), PlatingForm.CUP, new ItemStack(HearthItems.WARM_SOY_MILK), 2);

                player.setGameMode(GameType.CREATIVE);
                player.removeAllEffects();
                new ItemStack(HearthItems.RED_WINE).finishUsingItem(level, player);
                check(player.hasEffect(HearthEffects.TIPSY), "Red Wine must apply Tipsy");
                new ItemStack(HearthItems.PEACH_OOLONG_TEA).finishUsingItem(level, player);
                check(player.hasEffect(net.minecraft.world.effect.MobEffects.HASTE), "Peach Oolong Tea must apply Haste");
                new ItemStack(HearthItems.MAPO_TOFU).finishUsingItem(level, player);
                check(player.hasEffect(HearthEffects.NOURISHMENT), "Mapo Tofu must apply Nourishment");
                player.removeAllEffects();

                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.COPPER_SCYTHE));
                player.getInventory().setItem(1, new ItemStack(HearthItems.COPPER_WATERING_CAN));
                player.getInventory().setItem(2, new ItemStack(HearthItems.COPPER_SPRINKLER));
                player.getInventory().setItem(3, new ItemStack(HearthItems.WOODEN_TRELLIS));
                player.getInventory().setItem(4, new ItemStack(HearthItems.MAPO_TOFU));
                player.getInventory().setItem(5, new ItemStack(HearthItems.PEACH_OOLONG_TEA));
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(p3Origin.getX() + 0.5, p3Origin.getY() + 4.4, p3Origin.getZ() + 11.4);
                player.setYRot(180.0F);
                player.setXRot(24.0F);
                player.inventoryMenu.broadcastChanges();
            });

            context.waitTicks(6);
            context.runOnClient(m -> {
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COOKING_POT).stream()
                    .anyMatch(e -> e.result().is(HearthItems.MAPO_TOFU)), "Phase 3 Mapo Tofu recipe missing from Recipe Book cache");
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.FERMENTING_KEG).stream()
                    .anyMatch(e -> e.result().is(HearthItems.RED_WINE)), "Phase 3 Red Wine recipe missing from Recipe Book cache");
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COPPER_KETTLE).stream()
                    .anyMatch(e -> e.result().is(HearthItems.PEACH_OOLONG_TEA)), "Phase 3 Peach Oolong Tea recipe missing from Recipe Book cache");
                m.player.setYRot(180.0F);
                m.player.setXRot(24.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(16);
            context.takeScreenshot("hearthharvest-phase3-homestead");

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(p3Origin.getX() + 0.5, p3Origin.getY() + 1.8, p3Origin.getZ() + 8.8);
            });
            context.waitTicks(4);
            context.runOnClient(m -> {
                m.player.setYRot(180.0F);
                m.player.setXRot(24.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(8);
            context.takeScreenshot("hearthharvest-phase3-banquet");

            // =========================================================================
            // Phase 4 (v0.5.0) E2E: Fishing, Blind-Box Rituals, Private Fishery & Seafood
            // =========================================================================
            BlockPos p4Origin = origin.offset(64, 0, 0);
            AtomicBoolean fishCaughtEventFired = new AtomicBoolean(false);
            AtomicBoolean blindBoxEventFired = new AtomicBoolean(false);
            AtomicBoolean trophyMountedEventFired = new AtomicBoolean(false);
            FishingEvents.FISH_CAUGHT.register((p, rec, stack, perf, treasure) -> fishCaughtEventFired.set(true));
            FishingEvents.BLIND_BOX_OPENED.register((lvl, pos, p, src, rarity, rewards) -> blindBoxEventFired.set(true));
            FishingEvents.TROPHY_MOUNTED.register((lvl, pos, p, rec) -> trophyMountedEventFired.set(true));

            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.SURVIVAL);

                // Build clean stone/spruce harbor platform
                for (int dx = -8; dx <= 8; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        level.setBlock(p4Origin.offset(dx, -2, dz), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(p4Origin.offset(dx, -1, dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                        for (int dy = 0; dy <= 5; dy++) {
                            level.setBlock(p4Origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }

                // 1. Tackle Box docking & zero-duplication rod customization
                BlockPos tacklePos = p4Origin.offset(-5, 0, -2);
                level.setBlock(tacklePos, HearthBlocks.TACKLE_BOX.defaultBlockState().setValue(TackleBoxBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(tacklePos) instanceof TackleBoxBlockEntity tb) {
                    ItemStack rod = new ItemStack(HearthItems.BAMBOO_COPPER_ROD);
                    tb.setItem(TackleBoxBlockEntity.ROD_SLOT, rod);
                    tb.setItem(TackleBoxBlockEntity.HOOK_SLOT, new ItemStack(HearthItems.OBSIDIAN_LAVA_HOOK));
                    tb.setItem(TackleBoxBlockEntity.BOBBER_SLOT, new ItemStack(HearthItems.CORK_WIDE_BOBBER));
                    tb.setItem(TackleBoxBlockEntity.BAIT_SLOT, new ItemStack(HearthItems.SPICY_LAVA_BAIT, 4));
                    ItemStack takenRod = tb.removeItem(TackleBoxBlockEntity.ROD_SLOT, 1);
                    RodTackleSpec equipped = FishingItemHelper.getRodTackle(takenRod);
                    check(equipped.canFishLava(), "TackleBox failed to pack obsidian_lava_hook onto rod");
                    check(RodTackleSpec.BOBBER_CORK.equals(equipped.bobberId()), "TackleBox failed to pack cork_wide_bobber");
                    check(RodTackleSpec.BAIT_LAVA.equals(equipped.baitId()), "TackleBox failed to pack spicy_lava_bait");
                    check(tb.getItem(TackleBoxBlockEntity.HOOK_SLOT).isEmpty(), "Hook slot must be consumed on rod undock (zero duplication)");
                    check(tb.getItem(TackleBoxBlockEntity.BAIT_SLOT).getCount() == 3, "Bait slot should decrement by 1 on rod undock");
                } else {
                    check(false, "Missing TackleBoxBlockEntity");
                }

                // 2. Chum Shoal + Interactive Catch + Angler's Field Guide + Woven Keepnet
                BlockPos shoalPos = p4Origin.offset(0, -1, 4);
                FishingShoalManager.spawnChumShoal(level, shoalPos, FluidMedium.WATER);
                check(FishingShoalManager.findActiveShoal(level, shoalPos, 3.0).isPresent(), "Chum shoal not registered in FishingShoalManager");

                ItemStack liveRod = new ItemStack(HearthItems.BAMBOO_COPPER_ROD);
                FishingItemHelper.setRodTackle(liveRod, new RodTackleSpec(RodTackleSpec.HOOK_LIVE_CATCH, RodTackleSpec.BOBBER_TROPHY, RodTackleSpec.BAIT_SHRIMP));
                ItemStack keepnet = new ItemStack(HearthItems.WOVEN_KEEPNET);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, liveRod);
                player.getInventory().setItem(1, keepnet);
                FishingSessionManager.completeDeterministicCatchForTest(
                    player, shoalPos, liveRod, "hearthharvest:bluefin_tuna", FishGrade.TROPHY, FishVariant.GOLDEN, true, true
                );
                check(fishCaughtEventFired.get(), "FishingEvents.FISH_CAUGHT did not fire");
                check(FishingItemHelper.getKeepnetFish(keepnet).size() == 1, "Live-catch hook should auto-stow specimen in Woven Keepnet");
                check(AnglerJournalService.getData(player).progressFor("hearthharvest:bluefin_tuna").caught(), "Angler Journal did not record Bluefin Tuna");
                check(AnglerJournalService.getData(player).progressFor("hearthharvest:bluefin_tuna").rareVariantUnlocked(), "Angler Journal did not record Golden rare variant stamp");

                // 3. Tactile Blind-Box: Pearl Oyster on Cutting Board + Drift Bottle Clue + Physical Sunken Crate Ritual
                BlockPos cutPos = p4Origin.offset(-4, 0, -2);
                level.setBlock(cutPos, HearthBlocks.CUTTING_BOARD.defaultBlockState().setValue(CuttingBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(cutPos) instanceof CuttingBoardBlockEntity board) {
                    board.placeItem(new ItemStack(HearthItems.PEARL_OYSTER), false);
                    ItemStack knife = new ItemStack(HearthItems.DIAMOND_KNIFE);
                    check(board.processItemUsingTool(knife, player, InteractionHand.MAIN_HAND, true), "Cutting Board failed to shuck Pearl Oyster");
                    check(blindBoxEventFired.get(), "FishingEvents.BLIND_BOX_OPENED did not fire for Pearl Oyster");

                    // Also verify grade-aware Trophy fish filleting yields bonus fillets + roe
                    ItemStack trophyTuna = FishingItemHelper.withFishGrade(new ItemStack(HearthItems.BLUEFIN_TUNA), FishGrade.TROPHY);
                    board.placeItem(trophyTuna, false);
                    check(board.processItemUsingTool(knife, player, InteractionHand.MAIN_HAND, true), "Cutting Board failed to fillet Trophy Bluefin Tuna");
                    var cutDrops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(cutPos).inflate(1.5));
                    int filletTotal = cutDrops.stream().filter(e -> e.getItem().is(HearthItems.FATTY_FISH_FILLET)).mapToInt(e -> e.getItem().getCount()).sum();
                    int roeTotal = cutDrops.stream().filter(e -> e.getItem().is(HearthItems.GOLDEN_ROE)).mapToInt(e -> e.getItem().getCount()).sum();
                    check(filletTotal >= 5, "Trophy Bluefin Tuna should yield >=5 fatty_fish_fillet, got " + filletTotal);
                    check(roeTotal >= 1, "Trophy Bluefin Tuna must yield >=1 golden_roe, got " + roeTotal);
                }

                // Drift bottle unlocks an undiscovered habitat clue
                int cluesBefore = AnglerJournalService.getData(player).orderedClues().size();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HearthItems.DRIFT_BOTTLE));
                HearthItems.DRIFT_BOTTLE.use(level, player, InteractionHand.MAIN_HAND);
                check(AnglerJournalService.getData(player).orderedClues().size() > cluesBefore, "Drift Bottle did not unlock a new Angler Journal clue");

                // Physical Sunken Crate 24-tick Unboxing Ritual
                BlockPos cratePos = p4Origin.offset(-6, 0, 1);
                level.setBlock(cratePos, HearthBlocks.SUNKEN_CRATE.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(cratePos) instanceof SunkenCrateBlockEntity crateBe) {
                    crateBe.beginOpening(level, player);
                    check(crateBe.isOpening(), "Sunken Crate failed to start 24-tick physical unboxing ritual");
                    for (int t = 0; t < SunkenCrateBlockEntity.UNBOXING_DURATION_TICKS; t++) {
                        SunkenCrateBlockEntity.serverTick(level, cratePos, level.getBlockState(cratePos), crateBe);
                    }
                    check(level.getBlockState(cratePos).isAir(), "Sunken Crate should clear after completing 24-tick unboxing fountain");
                }
                // Place display crates in showcase scene for screenshot
                level.setBlock(p4Origin.offset(-6, 0, -2), HearthBlocks.SUNKEN_CRATE.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p4Origin.offset(-6, 0, -1), HearthBlocks.MAGMA_LOCKBOX.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                level.setBlock(p4Origin.offset(-6, 0, 0), HearthBlocks.VOID_COFFER.defaultBlockState().setValue(SunkenCrateBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);

                // 4. Cold-Water Ecology Pond (3x1x3 basin chilled by Blue Ice -> FRIGID/CHILLY for Frost Salmon!)
                BlockPos coldPondCenter = p4Origin.offset(-4, -1, 3);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        level.setBlock(coldPondCenter.offset(dx, -1, dz), Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(coldPondCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(coldPondCenter.offset(-2, 0, 0), Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(coldPondCenter, HearthBlocks.POND_CORE.defaultBlockState().setValue(PondCoreBlock.WATERLOGGED, true), Block.UPDATE_ALL);
                if (level.getBlockEntity(coldPondCenter) instanceof PondCoreBlockEntity coldPond) {
                    check(coldPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:frost_salmon", FishGrade.PLUMP, FishVariant.NORMAL, 1L, "Tester"), player.getUUID()), "Cold Pond rejected first Frost Salmon");
                    check(coldPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:frost_salmon", FishGrade.STANDARD, FishVariant.GOLDEN, 1L, "Tester"), player.getUUID()), "Cold Pond rejected second Frost Salmon");
                    coldPond.setItem(PondCoreBlockEntity.FEED_SLOT, new ItemStack(HearthItems.SHRIMP_FISH_FEED, 4));
                    var cycle = coldPond.forceCycleForTest(level);
                    check(coldPond.getStatusSnapshot().thermalTier().isChilled(), "Blue-Ice lined pond must resolve CHILLY or FRIGID via ThermalRegistry");
                    check(coldPond.getStatusSnapshot().ecologyLevel() >= 1, "Cold Frost Salmon pond must achieve Ecology Level >= 1");
                    check(cycle.roeCount() >= 1, "Cold Frost Salmon pond cycle must yield roe");
                } else {
                    check(false, "Missing PondCoreBlockEntity for Cold Pond");
                }

                // 5. Nether Lava Ecology Pond (3x1x3 lava basin with Basalt -> SCORCHING for Magma Carp!)
                BlockPos lavaPondCenter = p4Origin.offset(0, -1, 3);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        level.setBlock(lavaPondCenter.offset(dx, -1, dz), Blocks.BASALT.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(lavaPondCenter.offset(dx, 0, dz), Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(lavaPondCenter, HearthBlocks.POND_CORE.defaultBlockState().setValue(PondCoreBlock.WATERLOGGED, false), Block.UPDATE_ALL);
                if (level.getBlockEntity(lavaPondCenter) instanceof PondCoreBlockEntity lavaPond) {
                    check(lavaPond.tryStockFish(level, FishRecord.createDefault("hearthharvest:magma_carp", FishGrade.TROPHY, FishVariant.NORMAL, 1L, "Tester"), player.getUUID()), "Lava Pond rejected Magma Carp");
                    lavaPond.setItem(PondCoreBlockEntity.FEED_SLOT, new ItemStack(HearthItems.MYSTIC_FISH_FEED, 4));
                    lavaPond.forceCycleForTest(level);
                    check(lavaPond.getStatusSnapshot().fluidMedium() == FluidMedium.LAVA, "Lava Pond must detect FluidMedium.LAVA");
                    check(lavaPond.getStatusSnapshot().thermalTier() == ThermalTier.SCORCHING, "Lava Pond must resolve ThermalTier.SCORCHING");
                    check(lavaPond.getStatusSnapshot().ecologyLevel() >= 1, "Lava Magma Carp pond must achieve Ecology Level >= 1");
                }

                // 6. Submerged Aquaculture Cage
                BlockPos cageCenter = p4Origin.offset(4, -1, 3);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        level.setBlock(cageCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(cageCenter, HearthBlocks.AQUACULTURE_CAGE.defaultBlockState().setValue(AquacultureCageBlock.WATERLOGGED, true), Block.UPDATE_ALL);
                if (level.getBlockEntity(cageCenter) instanceof AquacultureCageBlockEntity cageBe) {
                    cageBe.setItem(AquacultureCageBlockEntity.BROODSTOCK_SLOT, new ItemStack(HearthItems.KOI));
                    cageBe.setItem(AquacultureCageBlockEntity.FEED_SLOT, new ItemStack(HearthItems.GRAIN_FISH_FEED, 3));
                    ItemStack cageYield = cageBe.forceCycleForTest(level);
                    check(!cageYield.isEmpty(), "Submerged Aquaculture Cage failed to produce fish yield");
                }

                // 7. Connected 3x2x1 Modular Luminous Aquarium + Trophy Plaques + Curio Shelf + Seafood Banquet Wall
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dy = 0; dy <= 3; dy++) {
                        level.setBlock(p4Origin.offset(dx, dy, -4), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                BlockPos tankOrigin = p4Origin.offset(-1, 0, -3);
                for (int dx = 0; dx < 3; dx++) {
                    for (int dy = 0; dy < 2; dy++) {
                        level.setBlock(tankOrigin.offset(dx, dy, 0), HearthBlocks.AQUARIUM_TANK.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                if (level.getBlockEntity(tankOrigin) instanceof AquariumTankBlockEntity tankBe) {
                    AquariumTankBlockEntity master = tankBe.resolveController(level);
                    master.setSubstrateItemId("minecraft:tube_coral_fan");
                    check(master.tryAddFish(level, FishRecord.createDefault("hearthharvest:glacial_lanternfish", FishGrade.PLUMP, FishVariant.LUMINOUS, 1L, "Tester")), "Aquarium rejected Glacial Lanternfish");
                    check(master.tryAddFish(level, FishRecord.createDefault("hearthharvest:koi", FishGrade.TROPHY, FishVariant.GOLDEN, 1L, "Tester")), "Aquarium rejected Koi");
                    check(master.tryAddFish(level, FishRecord.createDefault("hearthharvest:chorus_koi", FishGrade.PLUMP, FishVariant.NORMAL, 1L, "Tester")), "Aquarium rejected Chorus Koi");
                    check(master.getBounds().cellCount() == 6, "3x2 connected Aquarium must report 6 cells, got " + master.getBounds().cellCount());
                    check(level.getBlockState(tankOrigin).getValue(AquariumTankBlock.GLOWING), "Luminous Glacial Lanternfish must light up Aquarium cluster");
                    check(level.getBlockState(tankOrigin).getLightEmission() == 12, "Glowing Aquarium must emit light level 12");
                }

                // Trophy Plaques (Gilded Starlight Ray & Bluefin Tuna)
                BlockPos plaquePos = p4Origin.offset(-3, 1, -3);
                level.setBlock(plaquePos, HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState()
                    .setValue(FishTrophyPlaqueBlock.FACING, Direction.SOUTH)
                    .setValue(FishTrophyPlaqueBlock.WALL, true)
                    .setValue(FishTrophyPlaqueBlock.GILDED, true), Block.UPDATE_ALL);
                if (level.getBlockEntity(plaquePos) instanceof FishTrophyPlaqueBlockEntity plaqueBe) {
                    FishRecord starRay = FishRecord.createDefault("hearthharvest:starlight_ray", FishGrade.TROPHY, FishVariant.LUMINOUS, 5L, "Master Angler");
                    plaqueBe.mountFish(starRay);
                    FishingEvents.TROPHY_MOUNTED.invoker().onTrophyMounted(level, plaquePos, player, starRay);
                    check(trophyMountedEventFired.get(), "FishingEvents.TROPHY_MOUNTED did not fire");
                    check(HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState().getAnalogOutputSignal(level, plaquePos, Direction.SOUTH) == 15, "Trophy plaque must output comparator signal 15");
                }

                // Curio Display Shelf
                BlockPos shelfPos = p4Origin.offset(3, 1, -3);
                level.setBlock(shelfPos, HearthBlocks.CURIO_SHELF.defaultBlockState().setValue(CurioShelfBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(shelfPos) instanceof CurioShelfBlockEntity shelfBe) {
                    check(shelfBe.tryPlaceItem(new ItemStack(HearthItems.DRIFT_BOTTLE)), "Curio Shelf rejected Drift Bottle");
                    check(shelfBe.tryPlaceItem(new ItemStack(HearthItems.NEPTUNE_PEARL)), "Curio Shelf rejected Neptune Pearl");
                    check(shelfBe.tryPlaceItem(new ItemStack(HearthItems.BRASS_COMPASS_RELIC)), "Curio Shelf rejected Brass Compass Relic");
                    check(shelfBe.occupiedCount() == 3, "Curio Shelf should hold 3 displayed curios");
                }

                // Seafood Banquet Table (Harbor Seafood Platter Feast + Golden Roe Quiche + 3D Plated Seafood Dishes)
                for (int dx = -3; dx <= 3; dx++) {
                    level.setBlock(p4Origin.offset(dx, 0, -1), Blocks.OAK_SLAB.defaultBlockState(), Block.UPDATE_ALL);
                }
                level.setBlock(p4Origin.offset(0, 1, -1), HearthBlocks.HARBOR_SEAFOOD_PLATTER_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p4Origin.offset(-1, 1, -1), HearthBlocks.GOLDEN_ROE_QUICHE.defaultBlockState(), Block.UPDATE_ALL);
                placeShowcaseDish(level, p4Origin.offset(-2, 1, -1), PlatingForm.PLATE, new ItemStack(HearthItems.LEMON_BUTTER_SNAPPER), 1);
                placeShowcaseDish(level, p4Origin.offset(1, 1, -1), PlatingForm.BOWL, new ItemStack(HearthItems.UNAGI_DON), 1);
                placeShowcaseDish(level, p4Origin.offset(2, 1, -1), PlatingForm.CUP, new ItemStack(HearthItems.GLACIAL_BERRY_FIZZ), 2);
                placeShowcaseDish(level, p4Origin.offset(3, 1, -1), PlatingForm.CUP, new ItemStack(HearthItems.VOID_JELLY_PARFAIT), 1);

                player.setGameMode(GameType.CREATIVE);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, liveRod);
                player.getInventory().setItem(1, keepnet);
                player.getInventory().setItem(2, new ItemStack(HearthItems.ANGLER_JOURNAL));
                player.getInventory().setItem(3, new ItemStack(HearthItems.PEARL_OYSTER));
                player.getInventory().setItem(4, new ItemStack(HearthItems.DRIFT_BOTTLE));
                player.getInventory().setItem(5, new ItemStack(HearthItems.HARBOR_SEAFOOD_PLATTER));
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(p4Origin.getX() + 0.5, p4Origin.getY() + 3.6, p4Origin.getZ() + 7.2);
                player.setYRot(180.0F);
                player.setXRot(22.0F);
                player.inventoryMenu.broadcastChanges();
            });

            context.waitTicks(6);
            context.runOnClient(m -> {
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COOKING_POT).stream()
                    .anyMatch(e -> e.result().is(HearthItems.LEMON_BUTTER_SNAPPER)), "Phase 4 Lemon Butter Snapper recipe missing from Recipe Book cache");
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.FERMENTING_KEG).stream()
                    .anyMatch(e -> e.result().is(HearthItems.AGED_CAVIAR)), "Phase 4 Aged Caviar recipe missing from Recipe Book cache");
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.COPPER_KETTLE).stream()
                    .anyMatch(e -> e.result().is(HearthItems.GLACIAL_BERRY_FIZZ)), "Phase 4 Glacial Berry Fizz recipe missing from Recipe Book cache");
                m.player.setYRot(180.0F);
                m.player.setXRot(22.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(18);
            context.takeScreenshot("hearthharvest-v05-fishery");

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.teleportTo(p4Origin.getX() + 0.5, p4Origin.getY() + 1.8, p4Origin.getZ() + 1.8);
            });
            context.waitTicks(6);
            context.runOnClient(m -> {
                m.player.setYRot(180.0F);
                m.player.setXRot(12.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(12);
            context.takeScreenshot("hearthharvest-v05-gallery");

            // =========================================================================
            // Phase 5 (v0.6.0): Kaleidoscope-Inspired Negentropy Upgrades Verification
            // =========================================================================
            BlockPos p5Origin = new BlockPos(96, 65, 24);
            java.util.concurrent.atomic.AtomicBoolean banquetEventFired = new java.util.concurrent.atomic.AtomicBoolean(false);
            CulinaryEvents.BANQUET_SHARED.register((lvl, pos, diner, dishes, cats, companions) -> {
                if (dishes >= 3 && cats >= 3) {
                    banquetEventFired.set(true);
                }
            });

            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();

                // Build clean stone-and-spruce kitchen & dining platform for v0.6 showcase
                for (int dx = -6; dx <= 6; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        level.setBlock(p5Origin.offset(dx, -1, dz), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
                        for (int dy = 0; dy <= 5; dy++) {
                            level.setBlock(p5Origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
                for (int dx = -5; dx <= 5; dx++) {
                    for (int dy = 0; dy <= 3; dy++) {
                        level.setBlock(p5Origin.offset(dx, dy, -4), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }

                // Module 1: Verify all 5 curated scenario status effects via unified consumption pipeline
                player.removeAllEffects();
                CulinaryConsumptionService.handleFoodConsumed(level, player, new ItemStack(HearthItems.SEAFOOD_GUMBO), false);
                check(player.hasEffect(HearthEffects.SEA_STRIDE), "Seafood Gumbo must grant Sea Stride");
                CulinaryConsumptionService.handleFoodConsumed(level, player, new ItemStack(HearthItems.HARBOR_SEAFOOD_PLATTER), false);
                check(player.hasEffect(HearthEffects.ANGLER_INSTINCT), "Harbor Seafood Platter must grant Angler's Instinct");
                CulinaryConsumptionService.handleFoodConsumed(level, player, new ItemStack(HearthItems.SPICY_MAGMA_FISH_SOUP), false);
                check(player.hasEffect(HearthEffects.HEARTH_WARMTH), "Spicy Magma Fish Soup must grant Hearth Warmth");
                CulinaryConsumptionService.handleFoodConsumed(level, player, new ItemStack(HearthItems.DRAGON_BREATH_STEW), false);
                check(player.hasEffect(HearthEffects.VOID_GRACE), "Dragon Breath Stew must grant Void Grace");
                CulinaryConsumptionService.handleFoodConsumed(level, player, new ItemStack(HearthItems.ORCHARD_HARVEST_FEAST), false);
                check(player.hasEffect(HearthEffects.ARTISAN_REACH), "Orchard Harvest Feast must grant Artisan's Reach");

                // Module 3: 4 colorful simmering Cooking Pots side by side over lit Stoves
                Item[] potDishes = new Item[] {
                    HearthItems.MAPO_TOFU,
                    HearthItems.CORN_CHOWDER,
                    HearthItems.FISH_OCHAZUKE,
                    HearthItems.DRAGON_BREATH_STEW
                };
                java.util.Set<Integer> distinctBrothColors = new java.util.HashSet<>();
                for (int i = 0; i < potDishes.length; i++) {
                    BlockPos stovePos = p5Origin.offset(-3 + i * 2, 0, -2);
                    BlockPos v06PotPos = stovePos.above();
                    level.setBlock(stovePos, HearthBlocks.STOVE.defaultBlockState()
                        .setValue(StoveBlock.FACING, Direction.SOUTH)
                        .setValue(StoveBlock.LIT, true), Block.UPDATE_ALL);
                    level.setBlock(v06PotPos, HearthBlocks.COOKING_POT.defaultBlockState()
                        .setValue(CookingPotBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                    if (level.getBlockEntity(v06PotPos) instanceof CookingPotBlockEntity potBe) {
                        potBe.setItem(CookingPotBlockEntity.MEAL_SLOT, new ItemStack(potDishes[i], 2));
                        var broth = potBe.resolveBrothVisual();
                        check(broth.isVisible(), "Cooking Pot must show dynamic broth for " + potDishes[i]);
                        distinctBrothColors.add(broth.rgb());
                    }
                }
                check(distinctBrothColors.size() == 4, "4 distinct dishes must render 4 distinct broth colors");

                // Module 4: Blind-Box Shuffle-Bag & Soft Pity on live ServerPlayer
                // Note: Phase 4 already opened 1 sunken_crate on this player; test a fresh 4-item shuffle cycle on void_coffer!
                java.util.Set<String> cycleSeen = new java.util.HashSet<>();
                for (int i = 0; i < 4; i++) {
                    var drops = AnglerJournalService.rollCrateLootForPlayer(player, "hearthharvest:void_coffer", 0.2F, 0.2F, 0.01F);
                    check(!drops.isEmpty(), "Sunken Crate pity roll returned empty drops");
                    cycleSeen.add(drops.getLast().itemId());
                }
                check(cycleSeen.size() == 4, "4-crate shuffle cycle must guarantee all 4 distinct mystery rewards without repeat, got " + cycleSeen);
                check(cycleSeen.contains("hearthharvest:neptune_pearl"), "4-crate shuffle cycle must deliver Neptune Pearl");

                // Module 5A: Cellar Vintage Aging inside CHILLY Keg + component preservation on pour
                BlockPos v06KegPos = p5Origin.offset(4, 0, -1);
                level.setBlock(v06KegPos.below(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(v06KegPos.east(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(v06KegPos.north(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(v06KegPos, HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                if (level.getBlockEntity(v06KegPos) instanceof KegBlockEntity kegBe) {
                    kegBe.setItem(KegBlockEntity.BREW_SLOT, new ItemStack(HearthItems.RED_WINE, 2));
                    VintageTier aged = kegBe.advanceCellarAgingForTest(level, 6500.0F);
                    check(aged == VintageTier.AGED, "Chilled Keg must mature fresh wine into Aged Vintage, got " + aged);
                    VintageTier reserve = kegBe.advanceCellarAgingForTest(level, 13000.0F);
                    check(reserve == VintageTier.RESERVE, "Chilled Keg must mature Aged Vintage into Cellar Reserve, got " + reserve);
                    ItemStack storedReserve = kegBe.getItem(KegBlockEntity.BREW_SLOT);
                    check("reserve".equals(storedReserve.get(HearthComponents.VINTAGE_TIER)), "Keg BREW_SLOT must carry reserve VINTAGE_TIER component");

                    // Consume Reserve wine and verify softened Tipsy (0 for mild wine!) + Comfort warmth
                    player.removeAllEffects();
                    CulinaryConsumptionService.handleFoodConsumed(level, player, storedReserve.copyWithCount(1), true);
                    check(!player.hasEffect(HearthEffects.TIPSY), "Cellar Reserve mild wine must drink smoothly with zero Tipsy penalty");
                    check(player.hasEffect(HearthEffects.COMFORT), "Cellar Reserve wine must grant lingering Comfort warmth");
                }

                // Module 2 + 5B: Seasoned Homestead Banquet Table spread + live direct table eat
                for (int dx = -3; dx <= 2; dx++) {
                    level.setBlock(p5Origin.offset(dx, 0, 1), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                }
                level.setBlock(p5Origin.offset(0, 1, 1), HearthBlocks.HARBOR_SEAFOOD_PLATTER_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p5Origin.offset(-1, 1, 1), HearthBlocks.GOLDEN_ROE_QUICHE.defaultBlockState(), Block.UPDATE_ALL);
                BlockPos chiliPlatePos = p5Origin.offset(-2, 1, 1);
                BlockPos butterPlatePos = p5Origin.offset(1, 1, 1);
                BlockPos glazeBowlPos = p5Origin.offset(2, 1, 1);
                BlockPos fishSaucePlatePos = p5Origin.offset(-3, 1, 1);
                placeShowcaseDish(level, chiliPlatePos, PlatingForm.PLATE, new ItemStack(HearthItems.LEMON_BUTTER_SNAPPER), 2);
                placeShowcaseDish(level, butterPlatePos, PlatingForm.BOWL, new ItemStack(HearthItems.CORN_CHOWDER), 2);
                placeShowcaseDish(level, glazeBowlPos, PlatingForm.HANDHELD, new ItemStack(HearthItems.STRAWBERRY_PANCAKES), 2);
                placeShowcaseDish(level, fishSaucePlatePos, PlatingForm.PLATE, new ItemStack(HearthItems.UNAGI_DON), 2);

                if (level.getBlockEntity(chiliPlatePos) instanceof PlatedDishBlockEntity d1) {
                    check(d1.tryApplySeasoning(TabletopSeasoning.CHILI_OIL), "Plated dish rejected Chili Oil drizzle");
                }
                if (level.getBlockEntity(butterPlatePos) instanceof PlatedDishBlockEntity d2) {
                    check(d2.tryApplySeasoning(TabletopSeasoning.GARLIC_HERB_BUTTER), "Plated dish rejected Garlic Herb Butter");
                }
                if (level.getBlockEntity(glazeBowlPos) instanceof PlatedDishBlockEntity d3) {
                    check(d3.tryApplySeasoning(TabletopSeasoning.HONEY_LEMON_GLAZE), "Plated dish rejected Honey Lemon Glaze");
                }
                if (level.getBlockEntity(fishSaucePlatePos) instanceof PlatedDishBlockEntity d4) {
                    check(d4.tryApplySeasoning(TabletopSeasoning.AGED_FISH_SAUCE), "Plated dish rejected Aged Fish Sauce");
                }

                // Verify FoodSeasoningRecipe crafting contract
                var seasonInput = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(
                    new ItemStack(HearthItems.CORN_CHOWDER),
                    new ItemStack(HearthItems.CHILI_OIL)
                ));
                check(FoodSeasoningRecipe.INSTANCE.matches(seasonInput, level), "FoodSeasoningRecipe must match soup + Chili Oil");
                ItemStack craftedSeasoned = FoodSeasoningRecipe.INSTANCE.assemble(seasonInput);
                check("chili_oil".equals(craftedSeasoned.get(HearthComponents.SEASONING)), "Crafted seasoned soup must carry chili_oil SEASONING component");

                // Trigger live Table Banquet Synergy by dining off the seasoned plated dish beside Feast & Pie
                player.removeAllEffects();
                player.getFoodData().setFoodLevel(10);
                if (level.getBlockEntity(chiliPlatePos) instanceof PlatedDishBlockEntity dineDish) {
                    var eatRes = PlatedDishBlock.tryEatDirectly(level, chiliPlatePos, level.getBlockState(chiliPlatePos), dineDish, player);
                    check(eatRes.consumesAction(), "Direct eat from seasoned plated banquet dish must succeed");
                }
                check(banquetEventFired.get(), "CulinaryEvents.BANQUET_SHARED did not fire on 4-dish banquet spread");
                check(player.hasEffect(HearthEffects.HOMESTEAD_BANQUET), "Dining off varied table spread must grant Homestead Banquet");
                check(player.hasEffect(HearthEffects.HEARTH_WARMTH), "Chili Oil seasoning must trigger Hearth Warmth on consumption");

                // Restore showcase dishes & frame camera for dynamic pot broth screenshot
                placeShowcaseDish(level, chiliPlatePos, PlatingForm.PLATE, new ItemStack(HearthItems.LEMON_BUTTER_SNAPPER), 1);
                if (level.getBlockEntity(chiliPlatePos) instanceof PlatedDishBlockEntity restoredChili) {
                    restoredChili.tryApplySeasoning(TabletopSeasoning.CHILI_OIL);
                }
                player.setGameMode(GameType.CREATIVE);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(HearthItems.CHILI_OIL));
                player.getInventory().setItem(1, new ItemStack(HearthItems.GARLIC_HERB_BUTTER));
                player.getInventory().setItem(2, new ItemStack(HearthItems.HONEY_LEMON_GLAZE));
                player.getInventory().setItem(3, new ItemStack(HearthItems.AGED_FISH_SAUCE));
                player.getInventory().setItem(4, craftedSeasoned);
                player.getInventory().setSelectedSlot(8);
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(p5Origin.getX() + 0.0, p5Origin.getY() + 2.15, p5Origin.getZ() + 0.45);
                player.setYRot(180.0F);
                player.setXRot(38.0F);
                player.inventoryMenu.broadcastChanges();
            });

            context.waitTicks(8);
            context.runOnClient(m -> {
                check(ClientRecipeBookCache.entriesFor(WorkstationRecipeStation.FERMENTING_KEG).stream()
                    .anyMatch(e -> e.result().is(HearthItems.AGED_FISH_SAUCE)), "v0.6 Aged Fish Sauce recipe missing from Keg Recipe Book cache");
                ItemStack reserveWine = new ItemStack(HearthItems.RED_WINE);
                reserveWine.set(HearthComponents.VINTAGE_TIER, VintageTier.RESERVE.serializedName());
                List<Component> wineTip = new java.util.ArrayList<>();
                FoodTooltipHandler.appendTooltip(reserveWine, Item.TooltipContext.EMPTY, net.minecraft.world.item.TooltipFlag.NORMAL, wineTip);
                check(wineTip.stream().anyMatch(c -> c.getString().contains("Reserve") || c.getString().contains("珍藏")), "Reserve vintage badge missing from tooltip");
                m.player.getInventory().setSelectedSlot(8);
                m.player.setYRot(180.0F);
                m.player.setXRot(38.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(18);
            context.takeScreenshot("hearthharvest-v06-pot-broth");

            // Frame camera for Seasoned Banquet Table & Chilled Cellar Keg screenshot
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.teleportTo(p5Origin.getX() + 0.5, p5Origin.getY() + 2.15, p5Origin.getZ() + 4.35);
            });
            context.waitTicks(6);
            context.runOnClient(m -> {
                m.player.setYRot(180.0F);
                m.player.setXRot(28.0F);
                m.player.yHeadRot = 180.0F;
            });
            context.waitTicks(16);
            context.takeScreenshot("hearthharvest-v06-banquet-cellar");

            // =========================================================================
            // Phase 6: Worldgen Structures 4-Variant x 4-Orientation Full Audit & QA
            // =========================================================================
            final int structSurfaceY = 110;
            final int structOriginX = 160;
            final int structOriginZ = 0;
            final int structStride = 24;
            final Direction[] orientations = new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST };
            final HearthStructure.Variant[] variants = HearthStructure.Variant.values();
            final HearthStructurePiece[][] generatedPieces = new HearthStructurePiece[variants.length][orientations.length];

            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();

                for (int vIdx = 0; vIdx < variants.length; vIdx++) {
                    HearthStructure.Variant variant = variants[vIdx];
                    for (int oIdx = 0; oIdx < orientations.length; oIdx++) {
                        Direction orientation = orientations[oIdx];
                        int baseX = structOriginX + vIdx * structStride;
                        int baseZ = structOriginZ + oIdx * structStride;

                        prepareStructureTestPad(level, baseX, structSurfaceY, baseZ, variant, orientation);

                        HearthStructurePiece piece = new HearthStructurePiece(baseX, baseZ, variant, orientation);
                        BoundingBox bb = piece.getBoundingBox();
                        BoundingBox chunkBox = new BoundingBox(bb.minX(), level.getMinY(), bb.minZ(), bb.maxX(), level.getMaxY(), bb.maxZ());
                        piece.postProcess(
                            level,
                            level.structureManager(),
                            level.getChunkSource().getGenerator(),
                            level.getRandom(),
                            chunkBox,
                            new ChunkPos(baseX >> 4, baseZ >> 4),
                            new BlockPos(baseX, structSurfaceY, baseZ)
                        );
                        generatedPieces[vIdx][oIdx] = piece;
                    }
                }

                // Verify dry-sand fallback for Coastal Crab Shack crab traps (WATERLOGGED == false, non-floating)
                int dryBaseX = structOriginX + 2 * structStride;
                int dryBaseZ = structOriginZ + 4 * structStride;
                prepareFlatPad(level, dryBaseX, structSurfaceY, dryBaseZ, Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState());
                HearthStructurePiece dryCrab = new HearthStructurePiece(dryBaseX, dryBaseZ, HearthStructure.Variant.COASTAL_CRAB_SHACK, Direction.NORTH);
                BoundingBox dryBb = dryCrab.getBoundingBox();
                BoundingBox dryBox = new BoundingBox(dryBb.minX(), level.getMinY(), dryBb.minZ(), dryBb.maxX(), level.getMaxY(), dryBb.maxZ());
                dryCrab.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), dryBox, new ChunkPos(dryBaseX >> 4, dryBaseZ >> 4), new BlockPos(dryBaseX, structSurfaceY, dryBaseZ));
                BlockState dryTrapL = level.getBlockState(dryCrab.worldPosOf(2, 0, 8));
                BlockState dryTrapR = level.getBlockState(dryCrab.worldPosOf(6, 0, 8));
                check(dryTrapL.is(HearthBlocks.CRAB_TRAP) && !dryTrapL.getValue(CrabTrapBlock.WATERLOGGED), "Dry beach crab trap (left) must not be waterlogged");
                check(dryTrapR.is(HearthBlocks.CRAB_TRAP) && !dryTrapR.getValue(CrabTrapBlock.WATERLOGGED), "Dry beach crab trap (right) must not be waterlogged");
                check(!level.getBlockState(dryCrab.worldPosOf(2, -1, 8)).isAir(), "Dry beach crab trap (left) must not float");
                check(!level.getBlockState(dryCrab.worldPosOf(6, -1, 8)).isAir(), "Dry beach crab trap (right) must not float");
            });

            // Let resident Chef villagers tick live with AI active so profession + POI binding is genuinely verified
            context.waitTicks(65);

            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                for (int vIdx = 0; vIdx < variants.length; vIdx++) {
                    for (int oIdx = 0; oIdx < orientations.length; oIdx++) {
                        HearthStructurePiece piece = generatedPieces[vIdx][oIdx];
                        switch (variants[vIdx]) {
                            case FARMSTEAD_KITCHEN -> verifyFarmsteadKitchen(level, piece, structSurfaceY);
                            case GARDEN_WAYSTATION -> verifyGardenWaystation(level, piece, structSurfaceY);
                            case COASTAL_CRAB_SHACK -> verifyCoastalCrabShack(level, piece, structSurfaceY);
                            case ANGLER_WHARF -> verifyAnglerWharf(level, piece, structSurfaceY);
                        }
                    }
                }

                final float[] camAngles = new float[2];
                // Frame Screenshot 1: Farmstead Kitchen (NORTH) 3/4 front exterior
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                HearthStructurePiece farmNorth = generatedPieces[0][0];
                player.removeAllEffects();
                player.setGameMode(GameType.CREATIVE);
                player.getInventory().clearContent();
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                positionCamera(player, farmNorth, 10.8, 3.6, 13.8, 4.0, 3.4, 4.0, camAngles);
                storeAngles(camAngles);
            });
            context.waitTicks(10);
            context.runOnClient(m -> applyStoredAngles(m));
            context.waitTicks(12);
            context.takeScreenshot("hearthharvest-struct-farmstead-north-ext");

            // Frame Screenshot 2: Farmstead Kitchen (NORTH) back-side view showing integrated brick chimney
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                HearthStructurePiece farmNorth = generatedPieces[0][0];
                float[] camAngles = new float[2];
                positionCamera(player, farmNorth, -3.2, 3.8, -5.0, 4.0, 3.6, 4.0, camAngles);
                storeAngles(camAngles);
            });
            context.waitTicks(8);
            context.runOnClient(m -> applyStoredAngles(m));
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-struct-farmstead-back");

            // Frame Screenshot 3: Farmstead Kitchen (NORTH) interior view showing open headroom, Chef & workstations
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                HearthStructurePiece farmNorth = generatedPieces[0][0];
                float[] camAngles = new float[2];
                positionCamera(player, farmNorth, 2.5, 1.1, 5.95, 4.2, 2.55, 2.2, camAngles);
                storeAngles(camAngles);
            });
            context.waitTicks(8);
            context.runOnClient(m -> applyStoredAngles(m));
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-struct-farmstead-int");

            // Frame Screenshot 4: Garden Waystation (SOUTH) 3/4 exterior
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                HearthStructurePiece gardenSouth = generatedPieces[1][1];
                float[] camAngles = new float[2];
                positionCamera(player, gardenSouth, 11.2, 3.2, 13.0, 4.5, 2.3, 4.5, camAngles);
                storeAngles(camAngles);
            });
            context.waitTicks(8);
            context.runOnClient(m -> applyStoredAngles(m));
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-struct-garden");

            // Frame Screenshot 5: Coastal Crab Shack (SOUTH) 3/4 exterior over beach + water shoreline
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                HearthStructurePiece crabSouth = generatedPieces[2][1];
                float[] camAngles = new float[2];
                positionCamera(player, crabSouth, 11.2, 3.6, 13.2, 4.5, 3.1, 4.0, camAngles);
                storeAngles(camAngles);
            });
            context.waitTicks(8);
            context.runOnClient(m -> applyStoredAngles(m));
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-struct-crab-shack");

            // Frame Screenshot 6: Angler Wharf (SOUTH) 3/4 exterior over river water
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                HearthStructurePiece wharfSouth = generatedPieces[3][1];
                float[] camAngles = new float[2];
                positionCamera(player, wharfSouth, 11.2, 3.6, 13.2, 4.5, 3.3, 3.8, camAngles);
                storeAngles(camAngles);
            });
            context.waitTicks(8);
            context.runOnClient(m -> applyStoredAngles(m));
            context.waitTicks(10);
            context.takeScreenshot("hearthharvest-struct-angler-wharf");
        } finally {
            HearthConfigLoader.overrideForTest(HearthConfig.DEFAULTS);
            world.close();
        }
    }

    private static void prepareStructureTestPad(
        ServerLevel level,
        int baseX,
        int surfaceY,
        int baseZ,
        HearthStructure.Variant variant,
        Direction orientation
    ) {
        switch (variant) {
            case FARMSTEAD_KITCHEN, GARDEN_WAYSTATION ->
                prepareFlatPad(level, baseX, surfaceY, baseZ, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState());
            case COASTAL_CRAB_SHACK -> {
                // Shoreline pad: sand under the shack (local z <= 5) transitioning into shallow water (local z >= 6)
                prepareFlatPad(level, baseX, surfaceY, baseZ, Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState());
                HearthStructurePiece probe = new HearthStructurePiece(baseX, baseZ, variant, orientation);
                for (int lx = -3; lx <= 11; lx++) {
                    for (int lz = 6; lz <= 11; lz++) {
                        BlockPos surfacePos = probe.worldPosOf(lx, 0, lz);
                        int wx = surfacePos.getX();
                        int wz = surfacePos.getZ();
                        level.setBlock(new BlockPos(wx, surfaceY - 3, wz), Blocks.SANDSTONE.defaultBlockState(), Block.UPDATE_ALL);
                        for (int y = surfaceY - 2; y <= surfaceY; y++) {
                            level.setBlock(new BlockPos(wx, y, wz), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
            case ANGLER_WHARF -> {
                // River basin: gravel bed at surfaceY - 3, 3 blocks of river water up to surfaceY
                for (int dx = -4; dx <= 12; dx++) {
                    for (int dz = -4; dz <= 12; dz++) {
                        int wx = baseX + dx;
                        int wz = baseZ + dz;
                        boolean bank = dx <= -3 || dx >= 11 || dz <= -3 || dz >= 11;
                        level.setBlock(new BlockPos(wx, surfaceY - 3, wz), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL);
                        for (int y = surfaceY - 2; y <= surfaceY; y++) {
                            BlockState fill = bank
                                ? (y == surfaceY ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState())
                                : Blocks.WATER.defaultBlockState();
                            level.setBlock(new BlockPos(wx, y, wz), fill, Block.UPDATE_ALL);
                        }
                        for (int y = surfaceY + 1; y <= surfaceY + 18; y++) {
                            level.setBlock(new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }
    }

    private static void prepareFlatPad(ServerLevel level, int baseX, int surfaceY, int baseZ, BlockState top, BlockState sub) {
        for (int dx = -4; dx <= 12; dx++) {
            for (int dz = -4; dz <= 12; dz++) {
                int wx = baseX + dx;
                int wz = baseZ + dz;
                for (int y = surfaceY - 3; y < surfaceY; y++) {
                    level.setBlock(new BlockPos(wx, y, wz), sub, Block.UPDATE_ALL);
                }
                level.setBlock(new BlockPos(wx, surfaceY, wz), top, Block.UPDATE_ALL);
                for (int y = surfaceY + 1; y <= surfaceY + 18; y++) {
                    level.setBlock(new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private static void verifyFarmsteadKitchen(ServerLevel level, HearthStructurePiece piece, int surfaceY) {
        String tag = "FARMSTEAD_KITCHEN[" + piece.getOrientation() + "]";
        Direction plusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z);
        Direction minusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_Z);
        Direction plusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X);
        Direction minusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X);

        // Foundation sits cleanly on top of ground surfaceY (y = 0 at surfaceY + 1)
        check(piece.worldPosOf(4, 0, 4).getY() == surfaceY + 1, tag + " foundation Y mismatch");

        // Bordered floor: cobble rim + oak planks interior
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                BlockState floor = level.getBlockState(piece.worldPosOf(x, 0, z));
                if (x == 3 && z == 1) {
                    check(floor.is(Blocks.BRICKS), tag + " chimney base at (3,0,1) must be bricks");
                } else if (x == 1 || x == 7 || z == 1 || z == 7) {
                    check(floor.is(Blocks.COBBLESTONE), tag + " perimeter plinth must be cobblestone at (" + x + ",0," + z + ")");
                } else {
                    check(floor.is(Blocks.OAK_PLANKS), tag + " interior floor must be oak planks at (" + x + ",0," + z + ")");
                }
            }
        }

        // Corner timber posts survive all the way up to y = 4
        for (int[] corner : new int[][] { { 1, 1 }, { 7, 1 }, { 1, 7 }, { 7, 7 } }) {
            for (int y = 1; y <= 4; y++) {
                check(level.getBlockState(piece.worldPosOf(corner[0], y, corner[1])).is(Blocks.OAK_LOG),
                    tag + " corner post missing oak log at (" + corner[0] + "," + y + "," + corner[1] + ")");
            }
        }

        // Interior walkable clearance (y = 1..3 completely open air, plus vaulted open attic at y = 4)
        for (int z = 3; z <= 6; z++) {
            for (int x = 2; x <= 5; x++) {
                for (int y = 1; y <= 3; y++) {
                    check(level.getBlockState(piece.worldPosOf(x, y, z)).isAir(),
                        tag + " interior walkway blocked at (" + x + "," + y + "," + z + ")");
                }
            }
        }
        for (int y = 1; y <= 3; y++) {
            check(level.getBlockState(piece.worldPosOf(4, y, 2)).isAir(), tag + " hearth aisle blocked at (4," + y + ",2)");
        }
        check(level.getBlockState(piece.worldPosOf(3, 3, 2)).isAir(), tag + " cooking pot headroom blocked at (3,3,2)");
        check(level.getBlockState(piece.worldPosOf(6, 2, 2)).isAir(), tag + " pantry chest lid blocked at (6,2,2)");
        check(level.getBlockState(piece.worldPosOf(3, 4, 3)).isAir() && level.getBlockState(piece.worldPosOf(5, 4, 5)).isAir(),
            tag + " upper interior vaulted roof space must stay hollow");

        // Lantern hangs in open interior below solid oak collar beam
        BlockState lantern = level.getBlockState(piece.worldPosOf(4, 4, 4));
        check(lantern.is(Blocks.LANTERN) && lantern.getValue(LanternBlock.HANGING), tag + " lantern must hang cleanly at (4,4,4)");
        check(level.getBlockState(piece.worldPosOf(4, 5, 4)).is(Blocks.OAK_LOG), tag + " lantern must hang from solid collar beam at (4,5,4)");

        // Door & front doorstep stair orientation
        BlockState doorLower = level.getBlockState(piece.worldPosOf(4, 1, 7));
        BlockState doorUpper = level.getBlockState(piece.worldPosOf(4, 2, 7));
        check(doorLower.is(Blocks.OAK_DOOR) && doorLower.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && doorLower.getValue(DoorBlock.FACING) == minusZ,
            tag + " front door lower facing mismatch: " + doorLower);
        check(doorUpper.is(Blocks.OAK_DOOR) && doorUpper.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER && doorUpper.getValue(DoorBlock.FACING) == minusZ,
            tag + " front door upper facing mismatch: " + doorUpper);
        BlockState frontStep = level.getBlockState(piece.worldPosOf(4, 0, 8));
        check(frontStep.is(Blocks.COBBLESTONE_STAIRS) && frontStep.getValue(StairBlock.FACING) == minusZ,
            tag + " front cobblestone step must ascend inward (" + minusZ + "), got " + frontStep);

        // Roof stairs slope upward toward ridge z = 4 from both sides
        for (int x = 0; x <= 8; x++) {
            for (int step = 0; step < 4; step++) {
                int y = 4 + step;
                int backZ = step;
                int frontZ = 8 - step;
                if (!(x == 3 && y == 5 && backZ == 1)) {
                    BlockState backStair = level.getBlockState(piece.worldPosOf(x, y, backZ));
                    check(backStair.getBlock() instanceof StairBlock && backStair.getValue(StairBlock.FACING) == plusZ && backStair.getValue(StairBlock.HALF) == Half.BOTTOM,
                        tag + " back roof stair facing mismatch at (" + x + "," + y + "," + backZ + "): " + backStair);
                }
                BlockState frontStair = level.getBlockState(piece.worldPosOf(x, y, frontZ));
                check(frontStair.getBlock() instanceof StairBlock && frontStair.getValue(StairBlock.FACING) == minusZ && frontStair.getValue(StairBlock.HALF) == Half.BOTTOM,
                    tag + " front roof stair facing mismatch at (" + x + "," + y + "," + frontZ + "): " + frontStair);
            }
            BlockState ridge = level.getBlockState(piece.worldPosOf(x, 8, 4));
            check(ridge.is(Blocks.DARK_OAK_SLAB) && ridge.getValue(SlabBlock.TYPE) == SlabType.BOTTOM, tag + " ridge slab mismatch at x=" + x);
        }

        // Integrated brick chimney at back wall (3, 1..7, 1) + brick wall pot + range hood corbel
        for (int y = 1; y <= 7; y++) {
            check(level.getBlockState(piece.worldPosOf(3, y, 1)).is(Blocks.BRICKS), tag + " chimney missing brick at (3," + y + ",1)");
        }
        check(level.getBlockState(piece.worldPosOf(3, 8, 1)).is(Blocks.BRICK_WALL), tag + " chimney cap missing at (3,8,1)");
        BlockState hood = level.getBlockState(piece.worldPosOf(3, 4, 2));
        check(hood.is(Blocks.BRICK_STAIRS) && hood.getValue(StairBlock.HALF) == Half.TOP && hood.getValue(StairBlock.FACING) == minusZ,
            tag + " brick range hood mismatch: " + hood);

        // Functional workstations all face into the kitchen (+Z)
        check(level.getBlockState(piece.worldPosOf(2, 1, 2)).getValue(CabinetBlock.FACING) == plusZ, tag + " oak cabinet facing mismatch");
        check(level.getBlockState(piece.worldPosOf(2, 2, 2)).getValue(CuttingBoardBlock.FACING) == plusZ, tag + " cutting board facing mismatch");
        BlockState stove = level.getBlockState(piece.worldPosOf(3, 1, 2));
        check(stove.is(HearthBlocks.STOVE) && stove.getValue(StoveBlock.LIT) && stove.getValue(StoveBlock.FACING) == plusZ, tag + " stove facing/lit mismatch");
        check(level.getBlockState(piece.worldPosOf(3, 2, 2)).getValue(CookingPotBlock.FACING) == plusZ, tag + " cooking pot facing mismatch");
        check(level.getBlockState(piece.worldPosOf(5, 1, 2)).getValue(KegBlock.FACING) == plusZ, tag + " keg facing mismatch");
        BlockState chest = level.getBlockState(piece.worldPosOf(6, 1, 2));
        check(chest.is(Blocks.CHEST) && chest.getValue(ChestBlock.FACING) == plusZ, tag + " pantry chest facing mismatch: " + chest);

        // Dining table, plated stew & chair
        BlockState table = level.getBlockState(piece.worldPosOf(6, 1, 5));
        check(table.is(Blocks.SPRUCE_STAIRS) && table.getValue(StairBlock.HALF) == Half.TOP, tag + " dining table mismatch");
        BlockState dish = level.getBlockState(piece.worldPosOf(6, 2, 5));
        check(dish.is(HearthBlocks.PLATED_DISH) && dish.getValue(PlatedDishBlock.FACING) == minusX, tag + " plated dish mismatch");
        BlockState chair = level.getBlockState(piece.worldPosOf(6, 1, 6));
        check(chair.is(Blocks.SPRUCE_STAIRS) && chair.getValue(StairBlock.FACING) == plusZ, tag + " dining chair mismatch");

        // Windows have horizontal pane connections aligned with their walls
        BlockState frontWindow = level.getBlockState(piece.worldPosOf(2, 2, 7));
        check(frontWindow.is(Blocks.GLASS_PANE)
            && frontWindow.getValue(IronBarsBlock.PROPERTY_BY_DIRECTION.get(plusX))
            && frontWindow.getValue(IronBarsBlock.PROPERTY_BY_DIRECTION.get(minusX)),
            tag + " front window glass pane missing wall connections: " + frontWindow);
        BlockState sideWindow = level.getBlockState(piece.worldPosOf(1, 2, 4));
        check(sideWindow.is(Blocks.GLASS_PANE)
            && sideWindow.getValue(IronBarsBlock.PROPERTY_BY_DIRECTION.get(plusZ))
            && sideWindow.getValue(IronBarsBlock.PROPERTY_BY_DIRECTION.get(minusZ)),
            tag + " side window glass pane missing wall connections: " + sideWindow);

        // Grounded outdoor planter & cabbage crate
        check(level.getBlockState(piece.worldPosOf(2, 0, 8)).is(HearthBlocks.PLANTER_BOX), tag + " outdoor planter missing");
        check(level.getBlockState(piece.worldPosOf(2, 1, 8)).is(HearthBlocks.TEA_BUSH), tag + " outdoor tea bush missing");
        check(level.getBlockState(piece.worldPosOf(6, 0, 8)).is(HearthBlocks.CABBAGE_CRATE), tag + " outdoor cabbage crate must sit grounded at y=0");
        check(!level.getBlockState(piece.worldPosOf(6, -1, 8)).isAir(), tag + " outdoor cabbage crate has no support underneath");

        // Resident Chef villager stood in open air, remained alive, kept hearthharvest:chef profession & Stove JOB_SITE
        BlockPos spawnPos = piece.worldPosOf(4, 1, 4);
        check(level.getBlockState(spawnPos).isAir() && level.getBlockState(spawnPos.above()).isAir(),
            tag + " chef spawn feet & head blocks must be air");
        AABB searchBox = AABB.of(piece.getBoundingBox()).inflate(2.0);
        List<Villager> chefs = level.getEntitiesOfClass(Villager.class, searchBox);
        check(!chefs.isEmpty(), tag + " missing resident Chef villager after live AI ticks");
        Villager chef = chefs.getFirst();
        BlockPos chefBlock = chef.blockPosition();
        check(level.getBlockState(chefBlock).getCollisionShape(level, chefBlock).isEmpty(),
            tag + " Chef villager feet stuck inside solid block: " + level.getBlockState(chefBlock));
        check(level.getBlockState(chefBlock.above()).getCollisionShape(level, chefBlock.above()).isEmpty(),
            tag + " Chef villager head stuck inside solid block: " + level.getBlockState(chefBlock.above()));
        check(chef.getVillagerData().profession().is(ChefVillagerIntegration.CHEF_PROFESSION_KEY),
            tag + " Chef villager lost profession; got " + chef.getVillagerData().profession().getRegisteredName());
        var jobSite = chef.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        check(jobSite.isPresent() && jobSite.get().pos().equals(piece.worldPosOf(3, 1, 2)),
            tag + " Chef villager JOB_SITE not bound to stove " + piece.worldPosOf(3, 1, 2) + ", got " + jobSite);
        check(!chef.getOffers().isEmpty(), tag + " Chef villager has empty trade offers");
    }

    private static void verifyGardenWaystation(ServerLevel level, HearthStructurePiece piece, int surfaceY) {
        String tag = "GARDEN_WAYSTATION[" + piece.getOrientation() + "]";
        Direction plusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z);
        Direction minusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_Z);
        Direction minusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X);

        // Ground sits flush with terrain at surfaceY
        check(piece.worldPosOf(4, 0, 4).getY() == surfaceY, tag + " waystation ground must be flush with terrain surfaceY=" + surfaceY);

        // Connected pergola posts & perimeter beams (no floating canopy!)
        for (int[] post : new int[][] { { 1, 1 }, { 7, 1 }, { 1, 7 }, { 7, 7 } }) {
            for (int y = 1; y <= 4; y++) {
                check(level.getBlockState(piece.worldPosOf(post[0], y, post[1])).is(Blocks.OAK_LOG), tag + " pergola post missing");
            }
        }
        for (int z = 2; z <= 6; z++) {
            check(level.getBlockState(piece.worldPosOf(1, 4, z)).is(Blocks.OAK_LOG), tag + " left pergola side beam missing at z=" + z);
            check(level.getBlockState(piece.worldPosOf(7, 4, z)).is(Blocks.OAK_LOG), tag + " right pergola side beam missing at z=" + z);
        }
        for (int x = 1; x <= 7; x++) {
            check(level.getBlockState(piece.worldPosOf(x, 5, 4)).is(Blocks.OAK_LOG), tag + " pergola ridge beam missing at x=" + x);
        }

        // Pitched canopy stairs ascend toward center ridge z = 4
        for (int x = 0; x <= 8; x++) {
            BlockState back = level.getBlockState(piece.worldPosOf(x, 5, 3));
            BlockState front = level.getBlockState(piece.worldPosOf(x, 5, 5));
            check(back.is(Blocks.SPRUCE_STAIRS) && back.getValue(StairBlock.FACING) == plusZ, tag + " canopy back stair mismatch at x=" + x);
            check(front.is(Blocks.SPRUCE_STAIRS) && front.getValue(StairBlock.FACING) == minusZ, tag + " canopy front stair mismatch at x=" + x);
        }

        // Tea stove, kettle, steam air gap, hanging lantern & chest
        BlockState stove = level.getBlockState(piece.worldPosOf(4, 1, 4));
        BlockState kettle = level.getBlockState(piece.worldPosOf(4, 2, 4));
        check(stove.is(HearthBlocks.STOVE) && stove.getValue(StoveBlock.FACING) == plusZ, tag + " waystation stove facing mismatch");
        check(kettle.is(HearthBlocks.KETTLE) && kettle.getValue(KettleBlock.FACING) == plusZ, tag + " waystation kettle facing mismatch");
        check(level.getBlockState(piece.worldPosOf(4, 3, 4)).isAir(), tag + " kettle headroom at (4,3,4) must be air");
        BlockState lantern = level.getBlockState(piece.worldPosOf(4, 4, 4));
        check(lantern.is(Blocks.LANTERN) && lantern.getValue(LanternBlock.HANGING), tag + " hanging lantern missing at (4,4,4)");
        BlockState chest = level.getBlockState(piece.worldPosOf(6, 1, 3));
        check(chest.is(Blocks.CHEST) && chest.getValue(ChestBlock.FACING) == minusX, tag + " garden chest facing mismatch: " + chest);

        // Walkable aisles & sunlit crops
        for (int z = 3; z <= 5; z++) {
            for (int y = 1; y <= 3; y++) {
                check(level.getBlockState(piece.worldPosOf(3, y, z)).isAir(), tag + " west aisle blocked");
                check(level.getBlockState(piece.worldPosOf(5, y, z)).isAir(), tag + " east aisle blocked");
            }
        }
        check(level.getBlockState(piece.worldPosOf(2, 0, 2)).is(HearthBlocks.RICH_SOIL_FARMLAND), tag + " cabbage farmland missing");
        check(level.getBlockState(piece.worldPosOf(2, 1, 2)).is(HearthBlocks.CABBAGE_CROP), tag + " cabbage crop missing");
        check(level.getBlockState(piece.worldPosOf(2, 2, 2)).isAir() && level.getBlockState(piece.worldPosOf(2, 5, 2)).isAir(),
            tag + " cabbage bed should receive open skylight overhead");
    }

    private static void verifyCoastalCrabShack(ServerLevel level, HearthStructurePiece piece, int surfaceY) {
        String tag = "COASTAL_CRAB_SHACK[" + piece.getOrientation() + "]";
        Direction plusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z);
        Direction minusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_Z);
        Direction plusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X);
        Direction minusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X);

        // Water/sand surface at y = 0 (surfaceY), raised pier deck at y = 1 (surfaceY + 1)
        check(piece.worldPosOf(4, 0, 4).getY() == surfaceY, tag + " y=0 must align with shoreline surfaceY=" + surfaceY);
        check(level.getBlockState(piece.worldPosOf(4, 1, 4)).is(Blocks.SPRUCE_PLANKS), tag + " pier deck missing at y=1");
        BlockState landingStair = level.getBlockState(piece.worldPosOf(4, 1, 8));
        check(landingStair.is(Blocks.SPRUCE_STAIRS) && landingStair.getValue(StairBlock.FACING) == minusZ, tag + " landing stair facing mismatch");

        // Walkable 3-block headroom inside shack & on open pier
        for (int z = 3; z <= 6; z++) {
            for (int x = 2; x <= 6; x++) {
                for (int y = 2; y <= 4; y++) {
                    if (z == 5 && y == 4 && (x == 2 || x == 6)) {
                        continue; // decorative corner knee braces at y = 4
                    }
                    check(level.getBlockState(piece.worldPosOf(x, y, z)).isAir(),
                        tag + " shack/pier headroom blocked at (" + x + "," + y + "," + z + ")");
                }
            }
        }
        for (int y = 2; y <= 4; y++) {
            check(level.getBlockState(piece.worldPosOf(4, y, 7)).isAir(), tag + " pier entrance blocked at (4," + y + ",7)");
        }

        // Back-wall seafood station blocks all face +Z toward pier
        check(level.getBlockState(piece.worldPosOf(2, 2, 2)).getValue(ChestBlock.FACING) == plusZ, tag + " shack chest facing mismatch");
        BlockState stove = level.getBlockState(piece.worldPosOf(3, 2, 2));
        check(stove.is(HearthBlocks.STOVE) && stove.getValue(StoveBlock.FACING) == plusZ, tag + " shack stove facing mismatch");
        check(level.getBlockState(piece.worldPosOf(3, 3, 2)).getValue(SkilletBlock.FACING) == plusZ, tag + " skillet facing mismatch");
        check(level.getBlockState(piece.worldPosOf(4, 2, 2)).getValue(CabinetBlock.FACING) == plusZ, tag + " spruce cabinet facing mismatch");
        check(level.getBlockState(piece.worldPosOf(4, 3, 2)).getValue(CuttingBoardBlock.FACING) == plusZ, tag + " cutting board facing mismatch");

        // Hanging lantern directly below solid rafter beam
        BlockState lantern = level.getBlockState(piece.worldPosOf(4, 5, 3));
        check(lantern.is(Blocks.LANTERN) && lantern.getValue(LanternBlock.HANGING), tag + " lantern missing at (4,5,3)");
        check(level.getBlockState(piece.worldPosOf(4, 6, 3)).is(Blocks.SPRUCE_PLANKS), tag + " lantern rafter deck missing at (4,6,3)");

        // Connected rope fence along front pier railing
        BlockState rail = level.getBlockState(piece.worldPosOf(2, 2, 7));
        check(rail.is(HearthBlocks.ROPE_FENCE)
            && rail.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(plusX))
            && rail.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(minusX)),
            tag + " pier rope fence not connected along railing axis: " + rail);

        // Submerged crab traps off the pier edge
        for (int tx : new int[] { 2, 6 }) {
            BlockState trap = level.getBlockState(piece.worldPosOf(tx, 0, 8));
            check(trap.is(HearthBlocks.CRAB_TRAP)
                && trap.getValue(CrabTrapBlock.FACING) == plusZ
                && trap.getValue(CrabTrapBlock.WATERLOGGED),
                tag + " submerged crab trap mismatch at x=" + tx + ": " + trap);
        }
    }

    private static void verifyAnglerWharf(ServerLevel level, HearthStructurePiece piece, int surfaceY) {
        String tag = "ANGLER_WHARF[" + piece.getOrientation() + "]";
        Direction plusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z);
        Direction minusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_Z);
        Direction plusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X);
        Direction minusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X);

        // River surface at y = 0 (surfaceY), dock deck at y = 1 (surfaceY + 1), pilings reach riverbed
        check(piece.worldPosOf(4, 0, 4).getY() == surfaceY, tag + " wharf y=0 must align with river surfaceY=" + surfaceY);
        check(level.getBlockState(piece.worldPosOf(4, 1, 4)).is(Blocks.SPRUCE_PLANKS), tag + " wharf deck missing");
        check(level.getBlockState(piece.worldPosOf(1, -2, 1)).is(Blocks.SPRUCE_LOG), tag + " wharf corner piling did not extend to riverbed");
        BlockState landingStair = level.getBlockState(piece.worldPosOf(4, 1, 8));
        check(landingStair.is(Blocks.SPRUCE_STAIRS) && landingStair.getValue(StairBlock.FACING) == minusZ, tag + " wharf landing stair mismatch");

        // Pitched canopy roof stairs ascend cleanly toward z = 2..3 ridge
        for (int x = 0; x <= 8; x++) {
            check(level.getBlockState(piece.worldPosOf(x, 5, 0)).getValue(StairBlock.FACING) == plusZ, tag + " canopy back eave stair mismatch");
            check(level.getBlockState(piece.worldPosOf(x, 6, 1)).getValue(StairBlock.FACING) == plusZ, tag + " canopy back upper stair mismatch");
            check(level.getBlockState(piece.worldPosOf(x, 5, 5)).getValue(StairBlock.FACING) == minusZ, tag + " canopy front eave stair mismatch");
            check(level.getBlockState(piece.worldPosOf(x, 6, 4)).getValue(StairBlock.FACING) == minusZ, tag + " canopy front upper stair mismatch");
        }

        // Walkable 3-block headroom across open dock
        for (int z = 3; z <= 6; z++) {
            for (int x = 2; x <= 5; x++) {
                for (int y = 2; y <= 4; y++) {
                    check(level.getBlockState(piece.worldPosOf(x, y, z)).isAir(),
                        tag + " wharf dock headroom blocked at (" + x + "," + y + "," + z + ")");
                }
            }
        }
        for (int y = 2; y <= 4; y++) {
            check(level.getBlockState(piece.worldPosOf(4, y, 7)).isAir(), tag + " wharf entrance blocked");
        }

        // Back display wall showcase items ALL face +Z out toward the dock, with grounded Curio Shelf
        check(level.getBlockState(piece.worldPosOf(2, 2, 2)).getValue(ChestBlock.FACING) == plusZ, tag + " wharf chest facing mismatch");
        check(level.getBlockState(piece.worldPosOf(3, 2, 2)).getValue(TackleBoxBlock.FACING) == plusZ, tag + " tackle box facing mismatch");
        BlockState plaque = level.getBlockState(piece.worldPosOf(4, 3, 2));
        check(plaque.is(HearthBlocks.FISH_TROPHY_PLAQUE)
            && plaque.getValue(FishTrophyPlaqueBlock.WALL)
            && plaque.getValue(FishTrophyPlaqueBlock.GILDED)
            && plaque.getValue(FishTrophyPlaqueBlock.FACING) == plusZ,
            tag + " trophy plaque wall facing mismatch: " + plaque);
        check(level.getBlockEntity(piece.worldPosOf(4, 3, 2)) instanceof FishTrophyPlaqueBlockEntity pBe && pBe.hasFish(),
            tag + " trophy plaque missing mounted Bluefin Tuna");

        check(level.getBlockState(piece.worldPosOf(5, 2, 2)).is(HearthBlocks.SPRUCE_CABINET)
            && level.getBlockState(piece.worldPosOf(5, 2, 2)).getValue(CabinetBlock.FACING) == plusZ,
            tag + " curio shelf base cabinet missing or misoriented");
        BlockState shelf = level.getBlockState(piece.worldPosOf(5, 3, 2));
        check(shelf.is(HearthBlocks.CURIO_SHELF) && shelf.getValue(CurioShelfBlock.FACING) == plusZ,
            tag + " curio shelf facing mismatch: " + shelf);
        check(level.getBlockEntity(piece.worldPosOf(5, 3, 2)) instanceof CurioShelfBlockEntity sBe && sBe.occupiedCount() == 3,
            tag + " curio shelf missing 3 coastal relics");
        check(level.getBlockState(piece.worldPosOf(6, 2, 2)).getValue(SunkenCrateBlock.FACING) == plusZ, tag + " sunken crate facing mismatch");

        // Hanging lantern below solid canopy deck + harbor bollard lantern
        BlockState lantern = level.getBlockState(piece.worldPosOf(4, 5, 3));
        check(lantern.is(Blocks.LANTERN) && lantern.getValue(LanternBlock.HANGING), tag + " wharf hanging lantern missing");
        check(level.getBlockState(piece.worldPosOf(4, 6, 3)).is(Blocks.SPRUCE_PLANKS), tag + " wharf lantern support missing");
        BlockState postLantern = level.getBlockState(piece.worldPosOf(7, 3, 7));
        check(postLantern.is(Blocks.LANTERN) && !postLantern.getValue(LanternBlock.HANGING), tag + " harbor bollard lantern missing");

        // Connected rope fence railing & submerged river traps
        BlockState rail = level.getBlockState(piece.worldPosOf(2, 2, 7));
        check(rail.is(HearthBlocks.ROPE_FENCE)
            && rail.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(plusX))
            && rail.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(minusX)),
            tag + " wharf rope fence not connected along railing axis: " + rail);

        BlockState cage = level.getBlockState(piece.worldPosOf(2, 0, 8));
        check(cage.is(HearthBlocks.AQUACULTURE_CAGE)
            && cage.getValue(AquacultureCageBlock.FACING) == plusZ
            && cage.getValue(AquacultureCageBlock.WATERLOGGED),
            tag + " submerged aquaculture cage mismatch: " + cage);
        BlockState trap = level.getBlockState(piece.worldPosOf(6, 0, 8));
        check(trap.is(HearthBlocks.CRAB_TRAP)
            && trap.getValue(CrabTrapBlock.FACING) == plusZ
            && trap.getValue(CrabTrapBlock.WATERLOGGED),
            tag + " submerged river crab trap mismatch: " + trap);
    }

    private static volatile float storedCamYaw;
    private static volatile float storedCamPitch;

    private static void storeAngles(float[] angles) {
        storedCamYaw = angles[0];
        storedCamPitch = angles[1];
    }

    private static void positionCamera(
        ServerPlayer player,
        HearthStructurePiece piece,
        double localCamX,
        double localCamY,
        double localCamZ,
        double localLookX,
        double localLookY,
        double localLookZ,
        float[] outAngles
    ) {
        Vec3 cam = localToWorld(piece, localCamX, localCamY, localCamZ);
        Vec3 target = localToWorld(piece, localLookX, localLookY, localLookZ);
        double dx = target.x - cam.x;
        double dy = target.y - (cam.y + player.getEyeHeight());
        double dz = target.z - cam.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
        outAngles[0] = yaw;
        outAngles[1] = pitch;
        player.teleportTo(cam.x, cam.y, cam.z);
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
    }

    private static Vec3 localToWorld(HearthStructurePiece piece, double lx, double ly, double lz) {
        BlockPos origin = piece.worldPosOf(0, 0, 0);
        Direction plusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X);
        Direction plusZ = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z);
        double wx = origin.getX() + 0.5 + plusX.getStepX() * lx + plusZ.getStepX() * lz;
        double wy = origin.getY() + ly;
        double wz = origin.getZ() + 0.5 + plusX.getStepZ() * lx + plusZ.getStepZ() * lz;
        return new Vec3(wx, wy, wz);
    }

    private static void applyStoredAngles(net.minecraft.client.Minecraft m) {
        if (m.player != null) {
            m.player.setYRot(storedCamYaw);
            m.player.setXRot(storedCamPitch);
            m.player.yHeadRot = storedCamYaw;
        }
    }

    private static void placeShowcaseFruitTree(ServerLevel level, BlockPos base, Block leavesBlock) {
        for (int y = 0; y <= 3; y++) {
            level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 2; dy <= 4; dy++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if (dy == 4 && (Math.abs(dx) > 1 || Math.abs(dz) > 1)) continue;
                    BlockPos leafPos = base.offset(dx, dy, dz);
                    if (level.getBlockState(leafPos).isAir()) {
                        int stage = Math.abs(dx + dz + dy) % 3;
                        level.setBlock(leafPos, leavesBlock.defaultBlockState().setValue(FruitTreeLeavesBlock.STAGE, stage), Block.UPDATE_ALL);
                    }
                }
            }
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

    private static void placeShowcaseDish(ServerLevel level, BlockPos pos, PlatingForm form, ItemStack stack, int count) {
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
}

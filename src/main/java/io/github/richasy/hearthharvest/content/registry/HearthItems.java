package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.api.culinary.FoodSpecialEffect;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.RopeItem;
import io.github.richasy.hearthharvest.content.culinary.ConsumableFoodItem;
import io.github.richasy.hearthharvest.content.culinary.DogFoodItem;
import io.github.richasy.hearthharvest.content.culinary.FilledCopperCupItem;
import io.github.richasy.hearthharvest.content.culinary.HearthFoods;
import io.github.richasy.hearthharvest.content.culinary.HorseFeedItem;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalItem;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalItem;
import io.github.richasy.hearthharvest.content.fishing.BambooCopperRodItem;
import io.github.richasy.hearthharvest.content.fishing.ChumBallItem;
import io.github.richasy.hearthharvest.content.fishing.DriftBottleItem;
import io.github.richasy.hearthharvest.content.fishing.LiveFishBucketItem;
import io.github.richasy.hearthharvest.content.fishing.PearlOysterItem;
import io.github.richasy.hearthharvest.content.fishing.SeasonalOrderItem;
import io.github.richasy.hearthharvest.content.fishing.TackleAccessoryItem;
import io.github.richasy.hearthharvest.content.fishing.WovenKeepnetItem;
import io.github.richasy.hearthharvest.content.tool.CopperWateringCanItem;
import io.github.richasy.hearthharvest.content.tool.HarvestScytheItem;
import io.github.richasy.hearthharvest.content.tool.KnifeItem;
import io.github.richasy.hearthharvest.content.tool.RottenTomatoItem;
import io.github.richasy.hearthharvest.content.tool.SkilletItem;
import io.github.richasy.hearthharvest.content.workstation.CookingPotItem;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Complete item catalog covering kitchenware, knives, crops, ingredients, drinks, meals, feasts, and pet feeds. */
public final class HearthItems {
    private static final List<Item> CREATIVE_ITEMS = new ArrayList<>();

    // Workstations & storage block items
    public static Item STOVE;
    public static Item NETHER_STOVE;
    public static Item COOKING_POT;
    public static Item KEG;
    public static Item KETTLE;
    public static Item CRAB_TRAP;
    public static Item CUTTING_BOARD;
    public static Item SKILLET;
    public static Item BASKET;
    public static Item WOODEN_BASKET;
    public static Item OAK_CABINET;
    public static Item SPRUCE_CABINET;
    public static Item BIRCH_CABINET;
    public static Item JUNGLE_CABINET;
    public static Item ACACIA_CABINET;
    public static Item DARK_OAK_CABINET;
    public static Item MANGROVE_CABINET;
    public static Item CHERRY_CABINET;
    public static Item PALE_OAK_CABINET;
    public static Item BAMBOO_CABINET;
    public static Item CRIMSON_CABINET;
    public static Item WARPED_CABINET;

    // Building & farming block items
    public static Item ROPE;
    public static Item ROPE_FENCE;
    public static Item ROPE_FENCE_GATE;
    public static Item SAFETY_NET;
    public static Item STRAW_BALE;
    public static Item RICE_BALE;
    public static Item TATAMI;
    public static Item FULL_TATAMI_MAT;
    public static Item HALF_TATAMI_MAT;
    public static Item CANVAS_RUG;
    public static Map<CanvasSignColor, Item> CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Item> HANGING_CANVAS_SIGNS = Map.of();
    public static Item ORGANIC_COMPOST;
    public static Item RICH_SOIL;
    public static Item RICH_SOIL_FARMLAND;
    public static Item BROWN_MUSHROOM_COLONY;
    public static Item RED_MUSHROOM_COLONY;
    public static Item CARROT_CRATE;
    public static Item POTATO_CRATE;
    public static Item BEETROOT_CRATE;
    public static Item CABBAGE_CRATE;
    public static Item TOMATO_CRATE;
    public static Item ONION_CRATE;
    public static Item RICE_BAG;
    public static Item WILD_CABBAGES;
    public static Item WILD_ONIONS;
    public static Item WILD_TOMATOES;
    public static Item WILD_CARROTS;
    public static Item WILD_POTATOES;
    public static Item WILD_BEETROOTS;
    public static Item WILD_RICE;
    public static Item WILD_TEA_BUSH;
    public static Item WILD_CAVE_CARROTS;
    public static Item WILD_CHILI_BUSH;
    public static Item SANDY_SHRUB;

    // Knives
    public static Item FLINT_KNIFE;
    public static Item IRON_KNIFE;
    public static Item DIAMOND_KNIFE;
    public static Item NETHERITE_KNIFE;
    public static Item GOLDEN_KNIFE;

    // Crops, seeds, and natural materials
    public static Item STRAW;
    public static Item CANVAS;
    public static Item TREE_BARK;
    public static Item CABBAGE;
    public static Item CABBAGE_SEEDS;
    public static Item CABBAGE_LEAF;
    public static Item TOMATO;
    public static Item TOMATO_SEEDS;
    public static Item ROTTEN_TOMATO;
    public static Item ONION;
    public static Item RICE_PANICLE;
    public static Item RICE;

    // Basic foods, drinks, cuts
    public static Item FRIED_EGG;
    public static Item MILK_BOTTLE;
    public static Item HOT_COCOA;
    public static Item APPLE_CIDER;
    public static Item MELON_JUICE;
    public static Item TOMATO_SAUCE;
    public static Item WHEAT_DOUGH;
    public static Item RAW_PASTA;
    public static Item PUMPKIN_SLICE;
    public static Item MINCED_BEEF;
    public static Item BEEF_PATTY;
    public static Item CHICKEN_CUTS;
    public static Item COOKED_CHICKEN_CUTS;
    public static Item BACON;
    public static Item COOKED_BACON;
    public static Item COD_SLICE;
    public static Item COOKED_COD_SLICE;
    public static Item SALMON_SLICE;
    public static Item COOKED_SALMON_SLICE;
    public static Item MUTTON_CHOPS;
    public static Item COOKED_MUTTON_CHOPS;
    public static Item HAM;
    public static Item SMOKED_HAM;

    // Pies, sweets, salads
    public static Item PIE_CRUST;
    public static Item APPLE_PIE;
    public static Item SWEET_BERRY_CHEESECAKE;
    public static Item CHOCOLATE_PIE;
    public static Item CAKE_SLICE;
    public static Item APPLE_PIE_SLICE;
    public static Item SWEET_BERRY_CHEESECAKE_SLICE;
    public static Item CHOCOLATE_PIE_SLICE;
    public static Item PUMPKIN_PIE_SLICE;
    public static Item SWEET_BERRY_COOKIE;
    public static Item HONEY_COOKIE;
    public static Item MELON_POPSICLE;
    public static Item GLOW_BERRY_CUSTARD;
    public static Item FRUIT_SALAD;
    public static Item MIXED_SALAD;
    public static Item NETHER_SALAD;

    // Handhelds & rolls
    public static Item BARBECUE_STICK;
    public static Item EGG_SANDWICH;
    public static Item CHICKEN_SANDWICH;
    public static Item HAMBURGER;
    public static Item BACON_SANDWICH;
    public static Item MUTTON_WRAP;
    public static Item DUMPLINGS;
    public static Item STUFFED_POTATO;
    public static Item CABBAGE_ROLLS;
    public static Item SALMON_ROLL;
    public static Item COD_ROLL;
    public static Item KELP_ROLL;
    public static Item KELP_ROLL_SLICE;

    // Bowls, stews, plated meals
    public static Item COOKED_RICE;
    public static Item BONE_BROTH;
    public static Item BEEF_STEW;
    public static Item CHICKEN_SOUP;
    public static Item VEGETABLE_SOUP;
    public static Item FISH_STEW;
    public static Item FRIED_RICE;
    public static Item PUMPKIN_SOUP;
    public static Item BAKED_COD_STEW;
    public static Item NOODLE_SOUP;
    public static Item ONION_SOUP;
    public static Item BACON_AND_EGGS;
    public static Item PASTA_WITH_MEATBALLS;
    public static Item PASTA_WITH_MUTTON_CHOP;
    public static Item MUSHROOM_RICE;
    public static Item ROASTED_MUTTON_CHOPS;
    public static Item VEGETABLE_NOODLES;
    public static Item STEAK_AND_POTATOES;
    public static Item RATATOUILLE;
    public static Item SQUID_INK_PASTA;
    public static Item GRILLED_SALMON;

    // Feasts & plated portions
    public static Item ROAST_CHICKEN_BLOCK;
    public static Item ROAST_CHICKEN;
    public static Item STUFFED_PUMPKIN_BLOCK;
    public static Item STUFFED_PUMPKIN;
    public static Item HONEY_GLAZED_HAM_BLOCK;
    public static Item HONEY_GLAZED_HAM;
    public static Item SHEPHERDS_PIE_BLOCK;
    public static Item SHEPHERDS_PIE;
    public static Item RICE_ROLL_MEDLEY_BLOCK;
    public static Item GLEAMING_SALAD_BLOCK;
    public static Item GLEAMING_SALAD;

    // Pet & mount feeds
    public static Item DOG_FOOD;
    public static Item HORSE_FEED;
    public static Item TASTE_JOURNAL;

    // Phase 2 · Fermentation, cheese aging, tea/coffee, copper cup & tri-dimensional ecology
    public static Item TANKARD;
    public static Item BEER;
    public static Item PALE_JANE;
    public static Item MEAD;
    public static Item RICE_WINE;
    public static Item STRONGROOT_ALE;
    public static Item DREAD_NOG;
    public static Item BLOODY_MARY;
    public static Item UNRIPE_FLAXEN_CHEESE_WHEEL;
    public static Item FLAXEN_CHEESE_WHEEL;
    public static Item UNRIPE_SCARLET_CHEESE_WHEEL;
    public static Item SCARLET_CHEESE_WHEEL;
    public static Item FLAXEN_CHEESE_WEDGE;
    public static Item SCARLET_CHEESE_WEDGE;
    public static Item CHEESY_PASTA;

    public static Item TEA_SEEDS;
    public static Item GREEN_TEA_LEAVES;
    public static Item YELLOW_TEA_LEAVES;
    public static Item BLACK_TEA_LEAVES;
    public static Item COFFEE_BEANS;
    public static Item GREEN_TEA;
    public static Item YELLOW_TEA;
    public static Item BLACK_TEA;
    public static Item ROSE_HIP_TEA;
    public static Item COFFEE;

    public static Item COPPER_CUP;
    public static Item FILLED_COPPER_CUP;
    public static Item CAVE_CARROT;
    public static Item BAKED_CAVE_CARROT;
    public static Item SILVERFISH_EGGS;
    public static Item CAVE_SOUP;
    public static Item WEIRD_CAVIAR;

    public static Item CHILI_SEEDS;
    public static Item CHILI_PEPPER;
    public static Item HOGLIN_LOIN;
    public static Item COOKED_HOGLIN_LOIN;
    public static Item STRIDER_SLICE;
    public static Item SPICY_HOGLIN_STEW;
    public static Item STRIDER_WITH_FUNGUS;

    public static Item CRAB;
    public static Item COOKED_CRAB;
    public static Item SHRIMP;
    public static Item COOKED_SHRIMP;
    public static Item CLAM;
    public static Item CLAM_MEAT;
    public static Item CRAB_CAKES;
    public static Item SEAFOOD_GUMBO;

    public static Item SHULKER_MEAT;
    public static Item ROASTED_SHULKER_MEAT;
    public static Item CHORUS_FRUIT_WINE;
    public static Item CHORUS_FRUIT_MILK_TEA;
    public static Item ENDER_CONGEE;
    public static Item DRAGON_BREATH_STEW;

    // Phase 3 · Homestead tools, facilities, Overworld crops, fruit trees, crates & 39 dishes/drinks
    public static Item COPPER_SCYTHE;
    public static Item IRON_SCYTHE;
    public static Item DIAMOND_SCYTHE;
    public static Item NETHERITE_SCYTHE;
    public static Item COPPER_WATERING_CAN;

    public static Item COPPER_SPRINKLER;
    public static Item WOODEN_TRELLIS;
    public static Item PLANTER_BOX;
    public static Item SCARECROW;

    public static Item WILD_CORN;
    public static Item WILD_GRAPES;
    public static Item WILD_SOYBEANS;
    public static Item WILD_GARLIC;
    public static Item WILD_SWEET_POTATOES;
    public static Item WILD_CUCUMBERS;
    public static Item WILD_BELL_PEPPERS;
    public static Item WILD_STRAWBERRIES;
    public static Item WILD_COFFEE_BUSH;

    public static Item LEMON_SAPLING;
    public static Item LEMON_LEAVES;
    public static Item PEACH_SAPLING;
    public static Item PEACH_LEAVES;

    public static Item CORN_CRATE;
    public static Item GRAPE_CRATE;
    public static Item SOYBEAN_BAG;
    public static Item GARLIC_CRATE;
    public static Item SWEET_POTATO_CRATE;
    public static Item CUCUMBER_CRATE;
    public static Item BELL_PEPPER_CRATE;
    public static Item STRAWBERRY_CRATE;
    public static Item COFFEE_BEAN_BAG;
    public static Item LEMON_CRATE;
    public static Item PEACH_CRATE;

    public static Item CORN;
    public static Item CORN_KERNELS;
    public static Item GRAPES;
    public static Item SOYBEAN;
    public static Item GARLIC;
    public static Item SWEET_POTATO;
    public static Item CUCUMBER;
    public static Item CUCUMBER_SEEDS;
    public static Item BELL_PEPPER;
    public static Item BELL_PEPPER_SEEDS;
    public static Item STRAWBERRY;
    public static Item LEMON;
    public static Item PEACH;
    public static Item TOFU;

    public static Item CORN_CHOWDER;
    public static Item MAPO_TOFU;
    public static Item MISO_TOFU_SOUP;
    public static Item TERIYAKI_TOFU_RICE;
    public static Item STUFFED_BELL_PEPPER;
    public static Item SWEET_POTATO_STEW;
    public static Item GARLIC_CREAM_PASTA;
    public static Item GARLIC_MUSHROOM_STEW;
    public static Item PEACH_BRAISED_CHICKEN;
    public static Item GRAPE_JELLY;

    public static Item BUTTERED_GRILLED_CORN;
    public static Item POPCORN;
    public static Item BAKED_SWEET_POTATO;
    public static Item PAN_SEARED_TOFU;
    public static Item ROASTED_GARLIC;
    public static Item ROASTED_BELL_PEPPER;
    public static Item CREAMY_MASHED_SWEET_POTATO;
    public static Item GARLIC_BUTTER_BREAD;
    public static Item STRAWBERRY_PANCAKES;
    public static Item GRILLED_PEPPER_SKEWER;

    public static Item CORN_TORTILLA;
    public static Item CORN_TACO;
    public static Item SMASHED_CUCUMBER;
    public static Item PICKLED_CUCUMBER;
    public static Item GARDEN_HARVEST_SALAD;
    public static Item STRAWBERRY_CREAM_SANDWICH;
    public static Item RAISIN_SCONE;
    public static Item LEMON_GLAZED_COOKIE;
    public static Item PEACH_TART;

    public static Item RED_WINE;
    public static Item WHITE_WINE;
    public static Item PEACH_WINE;

    public static Item HONEY_LEMON_TEA;
    public static Item WARM_SOY_MILK;
    public static Item STRAWBERRY_FRUIT_TEA;
    public static Item PEACH_OOLONG_TEA;

    public static Item STRAWBERRY_CREAM_PIE;
    public static Item STRAWBERRY_CREAM_PIE_SLICE;
    public static Item SWEET_POTATO_PIE;
    public static Item SWEET_POTATO_PIE_SLICE;
    public static Item ORCHARD_HARVEST_FEAST_BLOCK;
    public static Item ORCHARD_HARVEST_FEAST;

    // Phase 4 (v0.5.0) · Fishing, Aquaculture, Blind-Box Curios & Tri-Realm Seafood
    public static Item TACKLE_BOX;
    public static Item POND_CORE;
    public static Item AQUACULTURE_CAGE;
    public static Item AQUARIUM_TANK;
    public static Item FISH_TROPHY_PLAQUE;
    public static Item CURIO_SHELF;
    public static Item SUNKEN_CRATE;
    public static Item MAGMA_LOCKBOX;
    public static Item VOID_COFFER;
    public static Item DRIFTWOOD_LOG;

    public static Item KOI;
    public static Item RIVER_TROUT;
    public static Item SWAMP_CATFISH;
    public static Item BLUEFIN_TUNA;
    public static Item RED_SNAPPER;
    public static Item CORAL_BUTTERFLYFISH;
    public static Item FROST_SALMON;
    public static Item GLACIAL_LANTERNFISH;
    public static Item SEA_URCHIN;
    public static Item CRYSTAL_CAVEFISH;
    public static Item MOSS_EEL;
    public static Item ABYSSAL_FLOUNDER;
    public static Item MAGMA_CARP;
    public static Item BASALT_EEL;
    public static Item SOUL_LANTERNFISH;
    public static Item CHORUS_KOI;
    public static Item VOID_JELLY;
    public static Item STARLIGHT_RAY;

    public static Item BAMBOO_COPPER_ROD;
    public static Item LIVE_FISH_BUCKET;
    public static Item WOVEN_KEEPNET;
    public static Item ANGLER_JOURNAL;
    public static Item CHUM_BALL;

    public static Item BARBED_STEADY_HOOK;
    public static Item LIVE_CATCH_HOOK;
    public static Item DREDGE_CLAW_HOOK;
    public static Item OBSIDIAN_LAVA_HOOK;
    public static Item VOID_RESONANCE_HOOK;

    public static Item CORK_WIDE_BOBBER;
    public static Item COPPER_BELL_BOBBER;
    public static Item LUMINOUS_JELLY_BOBBER;
    public static Item TROPHY_LURE_BOBBER;

    public static Item GARDEN_WORM;
    public static Item GRAIN_BAIT;
    public static Item SHRIMP_BAIT;
    public static Item SPICY_LAVA_BAIT;
    public static Item CHORUS_VOID_BAIT;

    public static Item GRAIN_FISH_FEED;
    public static Item SHRIMP_FISH_FEED;
    public static Item MYSTIC_FISH_FEED;

    public static Item PEARL_OYSTER;
    public static Item WHITE_PEARL;
    public static Item BLACK_PEARL;
    public static Item NEPTUNE_PEARL;
    public static Item CONCH_SHELL;
    public static Item SCALLOP_SHELL;
    public static Item NAUTILUS_SHARD;
    public static Item BRASS_COMPASS_RELIC;
    public static Item RUSTY_ANCHOR_CHARM;
    public static Item SHIPWRECK_POTTERY;
    public static Item GLASS_FISHING_FLOAT;
    public static Item DRIFT_BOTTLE;
    public static Item SEASONAL_CATCH_ORDER;

    public static Item FISH_ROE;
    public static Item GOLDEN_ROE;
    public static Item KOI_SCALE;
    public static Item FROST_GEL;
    public static Item EMBER_FISH_OIL;
    public static Item VOID_GEL;
    public static Item SEA_SALT;

    public static Item WHITE_FISH_FILLET;
    public static Item COOKED_WHITE_FISH_FILLET;
    public static Item FATTY_FISH_FILLET;
    public static Item COOKED_FATTY_FISH_FILLET;
    public static Item EEL_CUT;
    public static Item GRILLED_EEL;
    public static Item MAGMA_FISH_CUT;
    public static Item SEARED_MAGMA_FISH;
    public static Item VOID_FISH_FILLET;
    public static Item CHILLED_VOID_SASHIMI;
    public static Item AGED_CAVIAR;
    public static Item FISH_SAUCE;

    public static Item LEMON_BUTTER_SNAPPER;
    public static Item UNAGI_DON;
    public static Item SEA_URCHIN_PASTA;
    public static Item GARLIC_BUTTER_SHRIMP;
    public static Item SWAMP_CATFISH_CHOWDER;
    public static Item SPICY_MAGMA_FISH_SOUP;
    public static Item FISH_OCHAZUKE;
    public static Item CHORUS_SASHIMI_PLATE;
    public static Item CAVIAR_TOAST;
    public static Item GRILLED_SEAFOOD_SKEWER;
    public static Item GLACIAL_BERRY_FIZZ;
    public static Item VOID_JELLY_PARFAIT;
    public static Item TUNA_SASHIMI_BOWL;
    public static Item HARBOR_SEAFOOD_PLATTER_BLOCK;
    public static Item HARBOR_SEAFOOD_PLATTER;
    public static Item GOLDEN_ROE_QUICHE;
    public static Item GOLDEN_ROE_QUICHE_SLICE;

    // Phase 5 (v0.6.0) · Curated Tabletop Seasonings
    public static Item CHILI_OIL;
    public static Item GARLIC_HERB_BUTTER;
    public static Item HONEY_LEMON_GLAZE;
    public static Item AGED_FISH_SAUCE;

    private HearthItems() {}

    public static List<Item> creativeItems() {
        return Collections.unmodifiableList(CREATIVE_ITEMS);
    }

    public static void register() {
        CREATIVE_ITEMS.clear();

        // Workstations & storage
        STOVE = blockItem("stove", HearthBlocks.STOVE);
        NETHER_STOVE = blockItem("nether_stove", HearthBlocks.NETHER_STOVE);
        COOKING_POT = RegistryHelper.registerItem("cooking_pot", props -> new CookingPotItem(HearthBlocks.COOKING_POT, props.stacksTo(1).useBlockDescriptionPrefix()), CREATIVE_ITEMS);
        KEG = blockItem("keg", HearthBlocks.KEG);
        KETTLE = blockItem("kettle", HearthBlocks.KETTLE);
        CRAB_TRAP = blockItem("crab_trap", HearthBlocks.CRAB_TRAP);
        SKILLET = RegistryHelper.registerItem("skillet", props -> new SkilletItem(HearthBlocks.SKILLET, props.useBlockDescriptionPrefix()), CREATIVE_ITEMS);
        CUTTING_BOARD = blockItem("cutting_board", HearthBlocks.CUTTING_BOARD, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        BASKET = blockItem("basket", HearthBlocks.BASKET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        WOODEN_BASKET = blockItem("wooden_basket", HearthBlocks.WOODEN_BASKET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        OAK_CABINET = blockItem("oak_cabinet", HearthBlocks.OAK_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        SPRUCE_CABINET = blockItem("spruce_cabinet", HearthBlocks.SPRUCE_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        BIRCH_CABINET = blockItem("birch_cabinet", HearthBlocks.BIRCH_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        JUNGLE_CABINET = blockItem("jungle_cabinet", HearthBlocks.JUNGLE_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        ACACIA_CABINET = blockItem("acacia_cabinet", HearthBlocks.ACACIA_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        DARK_OAK_CABINET = blockItem("dark_oak_cabinet", HearthBlocks.DARK_OAK_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        MANGROVE_CABINET = blockItem("mangrove_cabinet", HearthBlocks.MANGROVE_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        CHERRY_CABINET = blockItem("cherry_cabinet", HearthBlocks.CHERRY_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        PALE_OAK_CABINET = blockItem("pale_oak_cabinet", HearthBlocks.PALE_OAK_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        BAMBOO_CABINET = blockItem("bamboo_cabinet", HearthBlocks.BAMBOO_CABINET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        CRIMSON_CABINET = blockItem("crimson_cabinet", HearthBlocks.CRIMSON_CABINET);
        WARPED_CABINET = blockItem("warped_cabinet", HearthBlocks.WARPED_CABINET);

        // Building & agriculture blocks
        ROPE = RegistryHelper.registerItem("rope", props -> new RopeItem(HearthBlocks.ROPE, props.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE).useBlockDescriptionPrefix()), CREATIVE_ITEMS);
        ROPE_FENCE = blockItem("rope_fence", HearthBlocks.ROPE_FENCE, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        ROPE_FENCE_GATE = blockItem("rope_fence_gate", HearthBlocks.ROPE_FENCE_GATE, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        SAFETY_NET = blockItem("safety_net", HearthBlocks.SAFETY_NET, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        STRAW_BALE = blockItem("straw_bale", HearthBlocks.STRAW_BALE, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_HANGING_SIGNS));
        RICE_BALE = blockItem("rice_bale", HearthBlocks.RICE_BALE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH));
        TATAMI = blockItem("tatami", HearthBlocks.TATAMI, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        FULL_TATAMI_MAT = blockItem("full_tatami_mat", HearthBlocks.FULL_TATAMI_MAT, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        HALF_TATAMI_MAT = blockItem("half_tatami_mat", HearthBlocks.HALF_TATAMI_MAT, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS));
        CANVAS_RUG = blockItem("canvas_rug", HearthBlocks.CANVAS_RUG, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));

        EnumMap<CanvasSignColor, Item> canvasSignItems = new EnumMap<>(CanvasSignColor.class);
        EnumMap<CanvasSignColor, Item> hangingCanvasSignItems = new EnumMap<>(CanvasSignColor.class);
        for (CanvasSignColor color : CanvasSignColor.values()) {
            Block standing = HearthBlocks.STANDING_CANVAS_SIGNS.get(color);
            Block wall = HearthBlocks.WALL_CANVAS_SIGNS.get(color);
            Item signItem = RegistryHelper.registerItem(
                color.standingId(),
                props -> {
                    Item.Properties p = props.stacksTo(16).signText().cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE).useBlockDescriptionPrefix();
                    if (color.isDarkBackground()) {
                        SignText white = SignText.EMPTY.withColor(DyeColor.WHITE);
                        p = p.component(DataComponents.SIGN_TEXT_FRONT, white).component(DataComponents.SIGN_TEXT_BACK, white);
                    }
                    return new StandingAndWallBlockItem(standing, wall, Direction.DOWN, p);
                },
                CREATIVE_ITEMS
            );
            canvasSignItems.put(color, signItem);

            Block ceiling = HearthBlocks.HANGING_CANVAS_SIGNS.get(color);
            Block wallHanging = HearthBlocks.WALL_HANGING_CANVAS_SIGNS.get(color);
            Item hangingSignItem = RegistryHelper.registerItem(
                color.hangingId(),
                props -> {
                    Item.Properties p = props.stacksTo(16).signText().cookingFuel(ContextIntProviders.COOKING_TIME_HANGING_SIGNS).useBlockDescriptionPrefix();
                    if (color.isDarkBackground()) {
                        SignText white = SignText.EMPTY.withColor(DyeColor.WHITE);
                        p = p.component(DataComponents.SIGN_TEXT_FRONT, white).component(DataComponents.SIGN_TEXT_BACK, white);
                    }
                    return new HangingSignItem(ceiling, wallHanging, p);
                },
                CREATIVE_ITEMS
            );
            hangingCanvasSignItems.put(color, hangingSignItem);
        }
        CANVAS_SIGNS = Collections.unmodifiableMap(canvasSignItems);
        HANGING_CANVAS_SIGNS = Collections.unmodifiableMap(hangingCanvasSignItems);

        ORGANIC_COMPOST = blockItem("organic_compost", HearthBlocks.ORGANIC_COMPOST);
        RICH_SOIL = blockItem("rich_soil", HearthBlocks.RICH_SOIL);
        RICH_SOIL_FARMLAND = blockItem("rich_soil_farmland", HearthBlocks.RICH_SOIL_FARMLAND);
        BROWN_MUSHROOM_COLONY = blockItem("brown_mushroom_colony", HearthBlocks.BROWN_MUSHROOM_COLONY, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        RED_MUSHROOM_COLONY = blockItem("red_mushroom_colony", HearthBlocks.RED_MUSHROOM_COLONY, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        CARROT_CRATE = blockItem("carrot_crate", HearthBlocks.CARROT_CRATE);
        POTATO_CRATE = blockItem("potato_crate", HearthBlocks.POTATO_CRATE);
        BEETROOT_CRATE = blockItem("beetroot_crate", HearthBlocks.BEETROOT_CRATE);
        CABBAGE_CRATE = blockItem("cabbage_crate", HearthBlocks.CABBAGE_CRATE);
        TOMATO_CRATE = blockItem("tomato_crate", HearthBlocks.TOMATO_CRATE);
        ONION_CRATE = blockItem("onion_crate", HearthBlocks.ONION_CRATE);
        RICE_BAG = blockItem("rice_bag", HearthBlocks.RICE_BAG);
        WILD_CABBAGES = blockItem("wild_cabbages", HearthBlocks.WILD_CABBAGES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_ONIONS = blockItem("wild_onions", HearthBlocks.WILD_ONIONS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_TOMATOES = blockItem("wild_tomatoes", HearthBlocks.WILD_TOMATOES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_CARROTS = blockItem("wild_carrots", HearthBlocks.WILD_CARROTS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_POTATOES = blockItem("wild_potatoes", HearthBlocks.WILD_POTATOES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_BEETROOTS = blockItem("wild_beetroots", HearthBlocks.WILD_BEETROOTS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_RICE = blockItem("wild_rice", HearthBlocks.WILD_RICE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        SANDY_SHRUB = blockItem("sandy_shrub", HearthBlocks.SANDY_SHRUB, p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));

        // Knives
        FLINT_KNIFE = RegistryHelper.registerItem("flint_knife", props -> new KnifeItem(KnifeItem.FLINT_MATERIAL, 0.5F, -2.0F, props), CREATIVE_ITEMS);
        IRON_KNIFE = RegistryHelper.registerItem("iron_knife", props -> new KnifeItem(ToolMaterial.IRON, 0.5F, -2.0F, props), CREATIVE_ITEMS);
        DIAMOND_KNIFE = RegistryHelper.registerItem("diamond_knife", props -> new KnifeItem(ToolMaterial.DIAMOND, 0.5F, -2.0F, props), CREATIVE_ITEMS);
        NETHERITE_KNIFE = RegistryHelper.registerItem("netherite_knife", props -> new KnifeItem(ToolMaterial.NETHERITE, 0.5F, -2.0F, props.fireResistant()), CREATIVE_ITEMS);
        GOLDEN_KNIFE = RegistryHelper.registerItem("golden_knife", props -> new KnifeItem(ToolMaterial.GOLD, 0.5F, -2.0F, props), CREATIVE_ITEMS);

        // Materials & crops
        STRAW = plain("straw", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW).cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS));
        CANVAS = plain("canvas", p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        TREE_BARK = plain("tree_bark", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW).cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        CABBAGE = simpleFood("cabbage", 2, 0.4F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        CABBAGE_SEEDS = RegistryHelper.registerItem("cabbage_seeds", props -> new BlockItem(HearthBlocks.CABBAGE_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW).useItemDescriptionPrefix()), CREATIVE_ITEMS);
        CABBAGE_LEAF = fastFood("cabbage_leaf", 1, 0.4F, ContextIntProviders.COMPOSTABLE_LOW_MEDIUM);
        TOMATO = simpleFood("tomato", 1, 0.3F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        TOMATO_SEEDS = RegistryHelper.registerItem("tomato_seeds", props -> new BlockItem(HearthBlocks.BUDDING_TOMATO_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW).useItemDescriptionPrefix()), CREATIVE_ITEMS);
        ROTTEN_TOMATO = RegistryHelper.registerItem("rotten_tomato", props -> new RottenTomatoItem(props.stacksTo(16).compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH).dispensed(DispenseBehaviorIds.DEFAULT_PROJECTILE)), CREATIVE_ITEMS);
        ONION = RegistryHelper.registerItem("onion", props -> new BlockItem(HearthBlocks.ONION_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).useItemDescriptionPrefix().food(HearthFoods.food(2, 0.4F))), CREATIVE_ITEMS);
        RICE_PANICLE = plain("rice_panicle", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        RICE = RegistryHelper.registerItem("rice", props -> new BlockItem(HearthBlocks.RICE_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW).useItemDescriptionPrefix()), CREATIVE_ITEMS);

        // Basic foods & drinks
        FRIED_EGG = simpleFood("fried_egg", 4, 0.4F);
        MILK_BOTTLE = RegistryHelper.registerItem("milk_bottle", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drink()), FoodSpecialEffect.CLEAR_ONE_EFFECT), CREATIVE_ITEMS);
        HOT_COCOA = RegistryHelper.registerItem("hot_cocoa", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drink()), FoodSpecialEffect.CLEAR_ONE_HARMFUL_EFFECT), CREATIVE_ITEMS);
        APPLE_CIDER = RegistryHelper.registerItem("apple_cider", props -> new Item(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drinkWithEffect(MobEffects.ABSORPTION, HearthFoods.SHORT_DURATION, 0))), CREATIVE_ITEMS);
        MELON_JUICE = RegistryHelper.registerItem("melon_juice", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drink()), FoodSpecialEffect.HEAL_LIGHT), CREATIVE_ITEMS);
        TOMATO_SAUCE = RegistryHelper.registerItem("tomato_sauce", props -> new Item(HearthFoods.bowlFood(props, 4, 0.4F, HearthFoods.simpleEat())), CREATIVE_ITEMS);
        WHEAT_DOUGH = RegistryHelper.registerItem("wheat_dough", props -> new Item(props.food(HearthFoods.food(2, 0.3F), HearthFoods.eatWithEffect(MobEffects.HUNGER, HearthFoods.BRIEF_DURATION, 0, 0.3F))), CREATIVE_ITEMS);
        RAW_PASTA = RegistryHelper.registerItem("raw_pasta", props -> new Item(props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH).food(HearthFoods.food(2, 0.3F), HearthFoods.eatWithEffect(MobEffects.HUNGER, HearthFoods.BRIEF_DURATION, 0, 0.3F))), CREATIVE_ITEMS);
        PUMPKIN_SLICE = simpleFood("pumpkin_slice", 3, 0.3F, ContextIntProviders.COMPOSTABLE_LOW_MEDIUM);
        MINCED_BEEF = fastFood("minced_beef", 2, 0.3F);
        BEEF_PATTY = fastFood("beef_patty", 4, 0.8F);
        CHICKEN_CUTS = RegistryHelper.registerItem("chicken_cuts", props -> new Item(props.food(HearthFoods.food(1, 0.3F), HearthFoods.rawPoultryConsumable())), CREATIVE_ITEMS);
        COOKED_CHICKEN_CUTS = fastFood("cooked_chicken_cuts", 3, 0.6F);
        BACON = fastFood("bacon", 2, 0.3F);
        COOKED_BACON = fastFood("cooked_bacon", 4, 0.8F);
        COD_SLICE = fastFood("cod_slice", 1, 0.1F);
        COOKED_COD_SLICE = fastFood("cooked_cod_slice", 3, 0.5F);
        SALMON_SLICE = fastFood("salmon_slice", 1, 0.1F);
        COOKED_SALMON_SLICE = fastFood("cooked_salmon_slice", 3, 0.8F);
        MUTTON_CHOPS = fastFood("mutton_chops", 1, 0.3F);
        COOKED_MUTTON_CHOPS = fastFood("cooked_mutton_chops", 3, 0.8F);
        HAM = simpleFood("ham", 5, 0.3F);
        SMOKED_HAM = simpleFood("smoked_ham", 10, 0.8F);

        // Pies & desserts
        PIE_CRUST = simpleFood("pie_crust", 2, 0.2F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        APPLE_PIE = blockItem("apple_pie", HearthBlocks.APPLE_PIE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        SWEET_BERRY_CHEESECAKE = blockItem("sweet_berry_cheesecake", HearthBlocks.SWEET_BERRY_CHEESECAKE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        CHOCOLATE_PIE = blockItem("chocolate_pie", HearthBlocks.CHOCOLATE_PIE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        CAKE_SLICE = pieSlice("cake_slice", 2, 0.1F);
        APPLE_PIE_SLICE = pieSlice("apple_pie_slice", 3, 0.3F);
        SWEET_BERRY_CHEESECAKE_SLICE = pieSlice("sweet_berry_cheesecake_slice", 3, 0.3F);
        CHOCOLATE_PIE_SLICE = pieSlice("chocolate_pie_slice", 3, 0.3F);
        PUMPKIN_PIE_SLICE = pieSlice("pumpkin_pie_slice", 3, 0.3F);
        SWEET_BERRY_COOKIE = fastFood("sweet_berry_cookie", 2, 0.1F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        HONEY_COOKIE = fastFood("honey_cookie", 2, 0.1F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        MELON_POPSICLE = RegistryHelper.registerItem("melon_popsicle", props -> new ConsumableFoodItem(props.food(HearthFoods.alwaysEdible(3, 0.2F), HearthFoods.fastEat()), FoodSpecialEffect.EXTINGUISH_FIRE), CREATIVE_ITEMS);
        GLOW_BERRY_CUSTARD = RegistryHelper.registerItem("glow_berry_custard", props -> new Item(HearthFoods.bottleDrink(props, 7, 0.6F, HearthFoods.eatWithEffect(MobEffects.GLOWING, 100, 0, 1.0F))), CREATIVE_ITEMS);
        FRUIT_SALAD = RegistryHelper.registerItem("fruit_salad", props -> new Item(HearthFoods.bowlFood(props, 6, 0.6F, HearthFoods.eatWithEffect(MobEffects.REGENERATION, 100, 0, 1.0F))), CREATIVE_ITEMS);
        MIXED_SALAD = RegistryHelper.registerItem("mixed_salad", props -> new Item(HearthFoods.bowlFood(props, 6, 0.6F, HearthFoods.eatWithEffect(MobEffects.REGENERATION, 100, 0, 1.0F))), CREATIVE_ITEMS);
        NETHER_SALAD = RegistryHelper.registerItem("nether_salad", props -> new Item(HearthFoods.bowlFood(props, 5, 0.4F, HearthFoods.eatWithEffect(MobEffects.NAUSEA, 240, 0, 0.3F))), CREATIVE_ITEMS);

        // Handhelds & rolls
        BARBECUE_STICK = simpleFood("barbecue_stick", 8, 0.9F);
        EGG_SANDWICH = simpleFood("egg_sandwich", 8, 0.8F);
        CHICKEN_SANDWICH = simpleFood("chicken_sandwich", 10, 0.8F);
        HAMBURGER = simpleFood("hamburger", 11, 0.8F);
        BACON_SANDWICH = simpleFood("bacon_sandwich", 10, 0.8F);
        MUTTON_WRAP = simpleFood("mutton_wrap", 10, 0.8F);
        DUMPLINGS = simpleFood("dumplings", 8, 0.8F, ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE);
        STUFFED_POTATO = simpleFood("stuffed_potato", 10, 0.7F);
        CABBAGE_ROLLS = simpleFood("cabbage_rolls", 5, 0.5F);
        SALMON_ROLL = simpleFood("salmon_roll", 7, 0.6F);
        COD_ROLL = simpleFood("cod_roll", 7, 0.6F);
        KELP_ROLL = simpleFood("kelp_roll", 12, 0.6F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        KELP_ROLL_SLICE = fastFood("kelp_roll_slice", 6, 0.5F, ContextIntProviders.COMPOSTABLE_LOW_MEDIUM);

        // Soups, stews, and hearty plated meals
        COOKED_RICE = bowlComfort("cooked_rice", 6, 0.4F, HearthFoods.BRIEF_DURATION);
        BONE_BROTH = bowlComfort("bone_broth", 8, 0.7F, HearthFoods.SHORT_DURATION);
        BEEF_STEW = bowlComfort("beef_stew", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        CHICKEN_SOUP = bowlComfort("chicken_soup", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        VEGETABLE_SOUP = bowlComfort("vegetable_soup", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        FISH_STEW = bowlComfort("fish_stew", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        FRIED_RICE = bowlNourish("fried_rice", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        PUMPKIN_SOUP = bowlComfort("pumpkin_soup", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        BAKED_COD_STEW = bowlComfort("baked_cod_stew", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        NOODLE_SOUP = bowlComfort("noodle_soup", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        ONION_SOUP = bowlComfort("onion_soup", 10, 0.7F, HearthFoods.SHORT_DURATION);
        BACON_AND_EGGS = bowlNourish("bacon_and_eggs", 10, 0.6F, HearthFoods.SHORT_DURATION);
        PASTA_WITH_MEATBALLS = bowlNourish("pasta_with_meatballs", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        PASTA_WITH_MUTTON_CHOP = bowlNourish("pasta_with_mutton_chop", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        MUSHROOM_RICE = bowlComfort("mushroom_rice", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        ROASTED_MUTTON_CHOPS = bowlNourish("roasted_mutton_chops", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        VEGETABLE_NOODLES = bowlComfort("vegetable_noodles", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        STEAK_AND_POTATOES = bowlNourish("steak_and_potatoes", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        RATATOUILLE = bowlNourish("ratatouille", 10, 0.6F, HearthFoods.SHORT_DURATION);
        SQUID_INK_PASTA = bowlNourish("squid_ink_pasta", 14, 0.75F, HearthFoods.MEDIUM_DURATION);
        GRILLED_SALMON = bowlNourish("grilled_salmon", 14, 0.75F, HearthFoods.MEDIUM_DURATION);

        // Feasts & plated portions
        ROAST_CHICKEN_BLOCK = feastBlockItem("roast_chicken_block", HearthBlocks.ROAST_CHICKEN_BLOCK);
        ROAST_CHICKEN = bowlNourish("roast_chicken", 14, 0.75F, HearthFoods.LONG_DURATION);
        STUFFED_PUMPKIN_BLOCK = feastBlockItem("stuffed_pumpkin_block", HearthBlocks.STUFFED_PUMPKIN_BLOCK, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        STUFFED_PUMPKIN = bowlNourish("stuffed_pumpkin", 14, 0.75F, HearthFoods.LONG_DURATION);
        HONEY_GLAZED_HAM_BLOCK = feastBlockItem("honey_glazed_ham_block", HearthBlocks.HONEY_GLAZED_HAM_BLOCK);
        HONEY_GLAZED_HAM = bowlNourish("honey_glazed_ham", 14, 0.75F, HearthFoods.LONG_DURATION);
        SHEPHERDS_PIE_BLOCK = feastBlockItem("shepherds_pie_block", HearthBlocks.SHEPHERDS_PIE_BLOCK);
        SHEPHERDS_PIE = bowlNourish("shepherds_pie", 14, 0.75F, HearthFoods.LONG_DURATION);
        RICE_ROLL_MEDLEY_BLOCK = feastBlockItem("rice_roll_medley_block", HearthBlocks.RICE_ROLL_MEDLEY_BLOCK);
        GLEAMING_SALAD_BLOCK = feastBlockItem("gleaming_salad_block", HearthBlocks.GLEAMING_SALAD_BLOCK);
        GLEAMING_SALAD = bowlNourish("gleaming_salad", 14, 0.75F, HearthFoods.LONG_DURATION);

        // Pet & mount feeds
        DOG_FOOD = RegistryHelper.registerItem("dog_food", props -> new DogFoodItem(HearthFoods.bowlFood(props, 4, 0.2F, HearthFoods.eatWithEffect(MobEffects.NAUSEA, 600, 0, 1.0F))), CREATIVE_ITEMS);
        HORSE_FEED = RegistryHelper.registerItem("horse_feed", props -> new HorseFeedItem(props.stacksTo(16)), CREATIVE_ITEMS);
        TASTE_JOURNAL = RegistryHelper.registerItem("taste_journal", TasteJournalItem::new, CREATIVE_ITEMS);

        // Phase 2 · Fermentation, cheese aging, tea & coffee
        TANKARD = plain("tankard", p -> p.stacksTo(16));
        BEER = tankardBrew("beer", 4, 0.4F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffect(HearthEffects.COMFORT, HearthFoods.SHORT_DURATION, 0));
        PALE_JANE = tankardBrew("pale_jane", 4, 0.4F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffect(MobEffects.SPEED, HearthFoods.MEDIUM_DURATION, 0));
        MEAD = tankardBrew("mead", 5, 0.5F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffect(MobEffects.REGENERATION, 400, 0));
        RICE_WINE = tankardBrew("rice_wine", 4, 0.5F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffect(HearthEffects.NOURISHMENT, HearthFoods.SHORT_DURATION, 0));
        STRONGROOT_ALE = tankardBrew("strongroot_ale", 5, 0.5F, FoodSpecialEffect.TIPSY_STRONG, HearthFoods.drinkWithEffect(MobEffects.RESISTANCE, HearthFoods.MEDIUM_DURATION, 0));
        DREAD_NOG = tankardBrew("dread_nog", 6, 0.5F, FoodSpecialEffect.TIPSY_STRONG, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.NIGHT_VISION, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.ABSORPTION, HearthFoods.SHORT_DURATION, 0)
        ));
        BLOODY_MARY = tankardBrew("bloody_mary", 5, 0.5F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffect(MobEffects.FIRE_RESISTANCE, HearthFoods.MEDIUM_DURATION, 0));
        UNRIPE_FLAXEN_CHEESE_WHEEL = blockItem("unripe_flaxen_cheese_wheel", HearthBlocks.UNRIPE_FLAXEN_CHEESE_WHEEL, p -> p.stacksTo(16));
        FLAXEN_CHEESE_WHEEL = blockItem("flaxen_cheese_wheel", HearthBlocks.FLAXEN_CHEESE_WHEEL, p -> p.stacksTo(16));
        UNRIPE_SCARLET_CHEESE_WHEEL = blockItem("unripe_scarlet_cheese_wheel", HearthBlocks.UNRIPE_SCARLET_CHEESE_WHEEL, p -> p.stacksTo(16));
        SCARLET_CHEESE_WHEEL = blockItem("scarlet_cheese_wheel", HearthBlocks.SCARLET_CHEESE_WHEEL, p -> p.stacksTo(16));
        FLAXEN_CHEESE_WEDGE = fastFood("flaxen_cheese_wedge", 4, 0.6F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        SCARLET_CHEESE_WEDGE = RegistryHelper.registerItem("scarlet_cheese_wedge", props -> new Item(props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH).food(HearthFoods.food(4, 0.6F), HearthFoods.fastEatWithEffect(MobEffects.FIRE_RESISTANCE, 300, 0, 1.0F))), CREATIVE_ITEMS);
        CHEESY_PASTA = bowlComfort("cheesy_pasta", 14, 0.85F, HearthFoods.LONG_DURATION);

        WILD_TEA_BUSH = blockItem("wild_tea_bush", HearthBlocks.WILD_TEA_BUSH, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        TEA_SEEDS = RegistryHelper.registerItem("tea_seeds", props -> new BlockItem(HearthBlocks.TEA_BUSH, props.compostable(ContextIntProviders.COMPOSTABLE_LOW)), CREATIVE_ITEMS);
        GREEN_TEA_LEAVES = plain("green_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        YELLOW_TEA_LEAVES = plain("yellow_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        BLACK_TEA_LEAVES = plain("black_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        COFFEE_BEANS = RegistryHelper.registerItem("coffee_beans", props -> new BlockItem(HearthBlocks.COFFEE_BUSH, props.compostable(ContextIntProviders.COMPOSTABLE_LOW)), CREATIVE_ITEMS);
        GREEN_TEA = soberDrink("green_tea", 2, 0.3F, HearthFoods.drinkWithEffect(MobEffects.HASTE, HearthFoods.MEDIUM_DURATION, 0));
        YELLOW_TEA = soberDrink("yellow_tea", 2, 0.3F, HearthFoods.drinkWithEffect(MobEffects.RESISTANCE, HearthFoods.MEDIUM_DURATION, 0));
        BLACK_TEA = soberDrink("black_tea", 2, 0.3F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.CAFFEINATED, HearthFoods.MEDIUM_DURATION, 0)
        ));
        ROSE_HIP_TEA = soberDrink("rose_hip_tea", 3, 0.4F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.REGENERATION, 900, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.SHORT_DURATION, 0)
        ));
        COFFEE = soberDrink("coffee", 2, 0.3F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.HASTE, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.CAFFEINATED, HearthFoods.MEDIUM_DURATION, 1)
        ));

        // Phase 2 · Miner's Copper Cup & subterranean cuisine
        COPPER_CUP = plain("copper_cup", p -> p.stacksTo(64));
        FILLED_COPPER_CUP = RegistryHelper.registerItem("filled_copper_cup", props -> new FilledCopperCupItem(props.stacksTo(32)), CREATIVE_ITEMS);
        WILD_CAVE_CARROTS = blockItem("wild_cave_carrots", HearthBlocks.WILD_CAVE_CARROTS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        CAVE_CARROT = RegistryHelper.registerItem("cave_carrot", props -> new BlockItem(HearthBlocks.CAVE_CARROT_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).food(HearthFoods.food(3, 0.4F), HearthFoods.eatWithEffect(MobEffects.NIGHT_VISION, 300, 0, 1.0F))), CREATIVE_ITEMS);
        BAKED_CAVE_CARROT = RegistryHelper.registerItem("baked_cave_carrot", props -> new Item(props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH).food(HearthFoods.food(6, 0.65F), HearthFoods.eatWithEffect(MobEffects.NIGHT_VISION, 900, 0, 1.0F))), CREATIVE_ITEMS);
        SILVERFISH_EGGS = RegistryHelper.registerItem("silverfish_eggs", props -> new Item(props.food(HearthFoods.food(2, 0.2F), HearthFoods.eatWithEffect(MobEffects.HUNGER, 300, 0, 0.3F))), CREATIVE_ITEMS);
        CAVE_SOUP = RegistryHelper.registerItem("cave_soup", props -> new Item(HearthFoods.bowlFood(props, 12, 0.75F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.NIGHT_VISION, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.HASTE, HearthFoods.SHORT_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);
        WEIRD_CAVIAR = RegistryHelper.registerItem("weird_caviar", props -> new Item(HearthFoods.bowlFood(props, 12, 0.8F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.NIGHT_VISION, HearthFoods.SHORT_DURATION, 0)
        ))), CREATIVE_ITEMS);

        // Phase 2 · Tri-dimensional culinary ecology (Nether / Ocean / End)
        WILD_CHILI_BUSH = blockItem("wild_chili_bush", HearthBlocks.WILD_CHILI_BUSH, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        CHILI_SEEDS = RegistryHelper.registerItem("chili_seeds", props -> new BlockItem(HearthBlocks.CHILI_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW)), CREATIVE_ITEMS);
        CHILI_PEPPER = RegistryHelper.registerItem("chili_pepper", props -> new Item(props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).food(HearthFoods.food(2, 0.3F), HearthFoods.fastEatWithEffect(MobEffects.SPEED, 200, 0, 1.0F))), CREATIVE_ITEMS);
        HOGLIN_LOIN = simpleFood("hoglin_loin", 4, 0.3F);
        COOKED_HOGLIN_LOIN = simpleFood("cooked_hoglin_loin", 9, 0.85F);
        STRIDER_SLICE = simpleFood("strider_slice", 3, 0.3F);
        SPICY_HOGLIN_STEW = RegistryHelper.registerItem("spicy_hoglin_stew", props -> new Item(HearthFoods.bowlFood(props, 14, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.FIRE_RESISTANCE, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);
        STRIDER_WITH_FUNGUS = RegistryHelper.registerItem("strider_with_fungus", props -> new Item(HearthFoods.bowlFood(props, 14, 0.8F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.FIRE_RESISTANCE, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);

        CRAB = simpleFood("crab", 2, 0.2F);
        COOKED_CRAB = simpleFood("cooked_crab", 6, 0.7F);
        SHRIMP = simpleFood("shrimp", 2, 0.2F);
        COOKED_SHRIMP = fastFood("cooked_shrimp", 5, 0.65F);
        CLAM = plain("clam", p -> p.stacksTo(64));
        CLAM_MEAT = fastFood("clam_meat", 3, 0.4F);
        CRAB_CAKES = RegistryHelper.registerItem("crab_cakes", props -> new Item(HearthFoods.bowlFood(props, 12, 0.8F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.WATER_BREATHING, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);
        SEAFOOD_GUMBO = RegistryHelper.registerItem("seafood_gumbo", props -> new Item(HearthFoods.bowlFood(props, 14, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.DOLPHINS_GRACE, HearthFoods.SHORT_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);

        SHULKER_MEAT = RegistryHelper.registerItem("shulker_meat", props -> new Item(props.food(HearthFoods.food(3, 0.3F), HearthFoods.eatWithEffect(MobEffects.LEVITATION, 100, 0, 0.5F))), CREATIVE_ITEMS);
        ROASTED_SHULKER_MEAT = RegistryHelper.registerItem("roasted_shulker_meat", props -> new Item(props.food(HearthFoods.food(8, 0.8F), HearthFoods.eatWithEffect(MobEffects.SLOW_FALLING, 600, 0, 1.0F))), CREATIVE_ITEMS);
        CHORUS_FRUIT_WINE = RegistryHelper.registerItem("chorus_fruit_wine", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 5, 0.5F, HearthFoods.drinkWithEffect(MobEffects.SLOW_FALLING, HearthFoods.MEDIUM_DURATION, 0)), FoodSpecialEffect.TIPSY_MILD), CREATIVE_ITEMS);
        CHORUS_FRUIT_MILK_TEA = soberDrink("chorus_fruit_milk_tea", 4, 0.5F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.SLOW_FALLING, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.SHORT_DURATION, 0)
        ));
        ENDER_CONGEE = RegistryHelper.registerItem("ender_congee", props -> new Item(HearthFoods.bowlFood(props, 14, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.SLOW_FALLING, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0)
        ))), CREATIVE_ITEMS);
        DRAGON_BREATH_STEW = RegistryHelper.registerItem("dragon_breath_stew", props -> new Item(HearthFoods.bowlFood(props, 16, 0.95F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.REGENERATION, 600, 1),
            new MobEffectInstance(MobEffects.RESISTANCE, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.LONG_DURATION, 0)
        ))), CREATIVE_ITEMS);

        // Phase 3 · Homestead farming tools & decorative irrigation/trellis facilities
        COPPER_SCYTHE = RegistryHelper.registerItem("copper_scythe", props -> new HarvestScytheItem(ToolMaterial.COPPER, 1.5F, -2.4F, props), CREATIVE_ITEMS);
        IRON_SCYTHE = RegistryHelper.registerItem("iron_scythe", props -> new HarvestScytheItem(ToolMaterial.IRON, 2.0F, -2.3F, props), CREATIVE_ITEMS);
        DIAMOND_SCYTHE = RegistryHelper.registerItem("diamond_scythe", props -> new HarvestScytheItem(ToolMaterial.DIAMOND, 2.5F, -2.2F, props), CREATIVE_ITEMS);
        NETHERITE_SCYTHE = RegistryHelper.registerItem("netherite_scythe", props -> new HarvestScytheItem(ToolMaterial.NETHERITE, 3.0F, -2.1F, props.fireResistant()), CREATIVE_ITEMS);
        COPPER_WATERING_CAN = RegistryHelper.registerItem("copper_watering_can", CopperWateringCanItem::new, CREATIVE_ITEMS);

        COPPER_SPRINKLER = blockItem("copper_sprinkler", HearthBlocks.COPPER_SPRINKLER);
        WOODEN_TRELLIS = blockItem("wooden_trellis", HearthBlocks.WOODEN_TRELLIS, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        PLANTER_BOX = blockItem("planter_box", HearthBlocks.PLANTER_BOX, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
        SCARECROW = blockItem("scarecrow", HearthBlocks.SCARECROW, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));

        // Phase 3 · Wild flora & fruit tree block items
        WILD_CORN = blockItem("wild_corn", HearthBlocks.WILD_CORN, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_GRAPES = blockItem("wild_grapes", HearthBlocks.WILD_GRAPES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_SOYBEANS = blockItem("wild_soybeans", HearthBlocks.WILD_SOYBEANS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_GARLIC = blockItem("wild_garlic", HearthBlocks.WILD_GARLIC, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_SWEET_POTATOES = blockItem("wild_sweet_potatoes", HearthBlocks.WILD_SWEET_POTATOES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_CUCUMBERS = blockItem("wild_cucumbers", HearthBlocks.WILD_CUCUMBERS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_BELL_PEPPERS = blockItem("wild_bell_peppers", HearthBlocks.WILD_BELL_PEPPERS, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_STRAWBERRIES = blockItem("wild_strawberries", HearthBlocks.WILD_STRAWBERRIES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
        WILD_COFFEE_BUSH = blockItem("wild_coffee_bush", HearthBlocks.WILD_COFFEE_BUSH, p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));

        LEMON_SAPLING = blockItem("lemon_sapling", HearthBlocks.LEMON_SAPLING, p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW).cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS));
        LEMON_LEAVES = blockItem("lemon_leaves", HearthBlocks.LEMON_LEAVES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        PEACH_SAPLING = blockItem("peach_sapling", HearthBlocks.PEACH_SAPLING, p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW).cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS));
        PEACH_LEAVES = blockItem("peach_leaves", HearthBlocks.PEACH_LEAVES, p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));

        // Phase 3 · Storage crates & bags
        CORN_CRATE = blockItem("corn_crate", HearthBlocks.CORN_CRATE);
        GRAPE_CRATE = blockItem("grape_crate", HearthBlocks.GRAPE_CRATE);
        SOYBEAN_BAG = blockItem("soybean_bag", HearthBlocks.SOYBEAN_BAG);
        GARLIC_CRATE = blockItem("garlic_crate", HearthBlocks.GARLIC_CRATE);
        SWEET_POTATO_CRATE = blockItem("sweet_potato_crate", HearthBlocks.SWEET_POTATO_CRATE);
        CUCUMBER_CRATE = blockItem("cucumber_crate", HearthBlocks.CUCUMBER_CRATE);
        BELL_PEPPER_CRATE = blockItem("bell_pepper_crate", HearthBlocks.BELL_PEPPER_CRATE);
        STRAWBERRY_CRATE = blockItem("strawberry_crate", HearthBlocks.STRAWBERRY_CRATE);
        COFFEE_BEAN_BAG = blockItem("coffee_bean_bag", HearthBlocks.COFFEE_BEAN_BAG);
        LEMON_CRATE = blockItem("lemon_crate", HearthBlocks.LEMON_CRATE);
        PEACH_CRATE = blockItem("peach_crate", HearthBlocks.PEACH_CRATE);

        // Phase 3 · Crops, fruits, seeds & culinary prep ingredients
        CORN = simpleFood("corn", 3, 0.4F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        CORN_KERNELS = RegistryHelper.registerItem("corn_kernels", props -> new BlockItem(HearthBlocks.CORN_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW)), CREATIVE_ITEMS);
        GRAPES = RegistryHelper.registerItem("grapes", props -> new BlockItem(HearthBlocks.GRAPE_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).food(HearthFoods.food(2, 0.3F), HearthFoods.fastEat())), CREATIVE_ITEMS);
        SOYBEAN = RegistryHelper.registerItem("soybean", props -> new BlockItem(HearthBlocks.SOYBEAN_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW).food(HearthFoods.food(1, 0.2F), HearthFoods.fastEat())), CREATIVE_ITEMS);
        GARLIC = RegistryHelper.registerItem("garlic", props -> new BlockItem(HearthBlocks.GARLIC_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).food(HearthFoods.food(2, 0.25F), HearthFoods.fastEat())), CREATIVE_ITEMS);
        SWEET_POTATO = RegistryHelper.registerItem("sweet_potato", props -> new BlockItem(HearthBlocks.SWEET_POTATO_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).food(HearthFoods.food(2, 0.35F))), CREATIVE_ITEMS);
        CUCUMBER = simpleFood("cucumber", 2, 0.35F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        CUCUMBER_SEEDS = RegistryHelper.registerItem("cucumber_seeds", props -> new BlockItem(HearthBlocks.CUCUMBER_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW)), CREATIVE_ITEMS);
        BELL_PEPPER = simpleFood("bell_pepper", 3, 0.35F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        BELL_PEPPER_SEEDS = RegistryHelper.registerItem("bell_pepper_seeds", props -> new BlockItem(HearthBlocks.BELL_PEPPER_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW)), CREATIVE_ITEMS);
        STRAWBERRY = RegistryHelper.registerItem("strawberry", props -> new BlockItem(HearthBlocks.STRAWBERRY_BUSH, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).food(HearthFoods.food(2, 0.35F), HearthFoods.fastEat())), CREATIVE_ITEMS);
        LEMON = fastFood("lemon", 2, 0.3F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        PEACH = simpleFood("peach", 4, 0.5F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        TOFU = simpleFood("tofu", 3, 0.45F, ContextIntProviders.COMPOSTABLE_MEDIUM);

        // Phase 3 · Cooking Pot mains, soups & jellies (10 dishes)
        CORN_CHOWDER = bowlComfort("corn_chowder", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        MAPO_TOFU = RegistryHelper.registerItem("mapo_tofu", props -> new Item(HearthFoods.bowlFood(props, 14, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(MobEffects.FIRE_RESISTANCE, HearthFoods.SHORT_DURATION, 0)
        ))), CREATIVE_ITEMS);
        MISO_TOFU_SOUP = bowlComfort("miso_tofu_soup", 11, 0.75F, HearthFoods.MEDIUM_DURATION);
        TERIYAKI_TOFU_RICE = bowlNourish("teriyaki_tofu_rice", 13, 0.8F, HearthFoods.LONG_DURATION);
        STUFFED_BELL_PEPPER = bowlNourish("stuffed_bell_pepper", 14, 0.85F, HearthFoods.LONG_DURATION);
        SWEET_POTATO_STEW = bowlComfort("sweet_potato_stew", 13, 0.8F, HearthFoods.MEDIUM_DURATION);
        GARLIC_CREAM_PASTA = bowlComfort("garlic_cream_pasta", 14, 0.85F, HearthFoods.LONG_DURATION);
        GARLIC_MUSHROOM_STEW = bowlComfort("garlic_mushroom_stew", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        PEACH_BRAISED_CHICKEN = RegistryHelper.registerItem("peach_braised_chicken", props -> new Item(HearthFoods.bowlFood(props, 14, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(MobEffects.REGENERATION, 300, 0)
        ))), CREATIVE_ITEMS);
        GRAPE_JELLY = RegistryHelper.registerItem("grape_jelly", props -> new Item(HearthFoods.bottleDrink(props, 7, 0.65F, HearthFoods.eatWithEffect(MobEffects.SPEED, HearthFoods.SHORT_DURATION, 0, 1.0F))), CREATIVE_ITEMS);

        // Phase 3 · Skillet, Stove & oven roasts / pan-fries (10 dishes)
        BUTTERED_GRILLED_CORN = simpleFood("buttered_grilled_corn", 7, 0.7F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        POPCORN = fastFood("popcorn", 4, 0.5F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        BAKED_SWEET_POTATO = RegistryHelper.registerItem("baked_sweet_potato", props -> new Item(props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH).food(HearthFoods.food(7, 0.75F), HearthFoods.comforted(HearthFoods.BRIEF_DURATION))), CREATIVE_ITEMS);
        PAN_SEARED_TOFU = simpleFood("pan_seared_tofu", 7, 0.7F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        ROASTED_GARLIC = fastFood("roasted_garlic", 4, 0.5F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        ROASTED_BELL_PEPPER = fastFood("roasted_bell_pepper", 6, 0.65F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        CREAMY_MASHED_SWEET_POTATO = bowlComfort("creamy_mashed_sweet_potato", 11, 0.8F, HearthFoods.MEDIUM_DURATION);
        GARLIC_BUTTER_BREAD = simpleFood("garlic_butter_bread", 8, 0.75F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        STRAWBERRY_PANCAKES = bowlNourish("strawberry_pancakes", 12, 0.8F, HearthFoods.MEDIUM_DURATION);
        GRILLED_PEPPER_SKEWER = simpleFood("grilled_pepper_skewer", 9, 0.8F);

        // Phase 3 · Cold salads, tortillas, tacos, pickles & bakery (9 dishes)
        CORN_TORTILLA = fastFood("corn_tortilla", 5, 0.55F, ContextIntProviders.COMPOSTABLE_MEDIUM);
        CORN_TACO = simpleFood("corn_taco", 11, 0.85F);
        SMASHED_CUCUMBER = RegistryHelper.registerItem("smashed_cucumber", props -> new Item(HearthFoods.bowlFood(props, 7, 0.65F, HearthFoods.eatWithEffect(MobEffects.SPEED, HearthFoods.SHORT_DURATION, 0, 1.0F))), CREATIVE_ITEMS);
        PICKLED_CUCUMBER = RegistryHelper.registerItem("pickled_cucumber", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 6, 0.6F, HearthFoods.fastEatWithEffect(MobEffects.HASTE, HearthFoods.SHORT_DURATION, 0, 1.0F)), FoodSpecialEffect.SOBER_TIPSY), CREATIVE_ITEMS);
        GARDEN_HARVEST_SALAD = RegistryHelper.registerItem("garden_harvest_salad", props -> new Item(HearthFoods.bowlFood(props, 9, 0.7F, HearthFoods.eatWithEffect(MobEffects.REGENERATION, 300, 0, 1.0F))), CREATIVE_ITEMS);
        STRAWBERRY_CREAM_SANDWICH = simpleFood("strawberry_cream_sandwich", 9, 0.75F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        RAISIN_SCONE = fastFood("raisin_scone", 6, 0.65F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        LEMON_GLAZED_COOKIE = fastFood("lemon_glazed_cookie", 3, 0.35F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);
        PEACH_TART = fastFood("peach_tart", 7, 0.7F, ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH);

        // Phase 3 · Fermentation Keg orchard wines (3 drinks)
        RED_WINE = wineDrink("red_wine", 5, 0.5F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffects(
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.REGENERATION, 300, 0)
        ));
        WHITE_WINE = wineDrink("white_wine", 5, 0.5F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.RESISTANCE, HearthFoods.SHORT_DURATION, 0)
        ));
        PEACH_WINE = wineDrink("peach_wine", 5, 0.55F, FoodSpecialEffect.TIPSY_MILD, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.LUCK, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.REGENERATION, 400, 0)
        ));

        // Phase 3 · Copper Kettle fruit teas & warm soy milk (4 sobering drinks)
        HONEY_LEMON_TEA = soberDrink("honey_lemon_tea", 4, 0.45F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.REGENERATION, 400, 0),
            new MobEffectInstance(MobEffects.RESISTANCE, HearthFoods.SHORT_DURATION, 0)
        ));
        WARM_SOY_MILK = soberDrink("warm_soy_milk", 5, 0.6F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.SHORT_DURATION, 0)
        ));
        STRAWBERRY_FRUIT_TEA = soberDrink("strawberry_fruit_tea", 4, 0.45F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.SHORT_DURATION, 0)
        ));
        PEACH_OOLONG_TEA = soberDrink("peach_oolong_tea", 4, 0.45F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.HASTE, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.SHORT_DURATION, 0)
        ));

        // Phase 3 · Placeable pies & orchard harvest feast (3 blocks / 6 items)
        STRAWBERRY_CREAM_PIE = blockItem("strawberry_cream_pie", HearthBlocks.STRAWBERRY_CREAM_PIE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        STRAWBERRY_CREAM_PIE_SLICE = pieSlice("strawberry_cream_pie_slice", 4, 0.4F);
        SWEET_POTATO_PIE = blockItem("sweet_potato_pie", HearthBlocks.SWEET_POTATO_PIE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        SWEET_POTATO_PIE_SLICE = pieSlice("sweet_potato_pie_slice", 4, 0.45F);
        ORCHARD_HARVEST_FEAST_BLOCK = feastBlockItem("orchard_harvest_feast_block", HearthBlocks.ORCHARD_HARVEST_FEAST_BLOCK);
        ORCHARD_HARVEST_FEAST = RegistryHelper.registerItem("orchard_harvest_feast", props -> new Item(HearthFoods.bowlFood(props, 15, 0.9F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(MobEffects.REGENERATION, 400, 0)
        ))), CREATIVE_ITEMS);

        // Phase 4 (v0.5.0) · Private Fishery, Blind-Box Crates & Display Block Items
        TACKLE_BOX = blockItem("tackle_box", HearthBlocks.TACKLE_BOX, p -> p.stacksTo(1));
        POND_CORE = blockItem("pond_core", HearthBlocks.POND_CORE);
        AQUACULTURE_CAGE = blockItem("aquaculture_cage", HearthBlocks.AQUACULTURE_CAGE);
        AQUARIUM_TANK = blockItem("aquarium_tank", HearthBlocks.AQUARIUM_TANK);
        FISH_TROPHY_PLAQUE = blockItem("fish_trophy_plaque", HearthBlocks.FISH_TROPHY_PLAQUE);
        CURIO_SHELF = blockItem("curio_shelf", HearthBlocks.CURIO_SHELF);
        SUNKEN_CRATE = blockItem("sunken_crate", HearthBlocks.SUNKEN_CRATE, p -> p.stacksTo(16));
        MAGMA_LOCKBOX = blockItem("magma_lockbox", HearthBlocks.MAGMA_LOCKBOX, p -> p.stacksTo(16).fireResistant());
        VOID_COFFER = blockItem("void_coffer", HearthBlocks.VOID_COFFER, p -> p.stacksTo(16));
        DRIFTWOOD_LOG = blockItem("driftwood_log", HearthBlocks.DRIFTWOOD_LOG, p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));

        // 18 Curated Tri-Realm Fish Species
        KOI = simpleFood("koi", 2, 0.1F);
        RIVER_TROUT = simpleFood("river_trout", 2, 0.15F);
        SWAMP_CATFISH = simpleFood("swamp_catfish", 3, 0.2F);
        BLUEFIN_TUNA = simpleFood("bluefin_tuna", 4, 0.25F);
        RED_SNAPPER = simpleFood("red_snapper", 3, 0.2F);
        CORAL_BUTTERFLYFISH = simpleFood("coral_butterflyfish", 1, 0.1F);
        FROST_SALMON = simpleFood("frost_salmon", 3, 0.2F);
        GLACIAL_LANTERNFISH = simpleFood("glacial_lanternfish", 2, 0.15F);
        SEA_URCHIN = simpleFood("sea_urchin", 3, 0.3F);
        CRYSTAL_CAVEFISH = simpleFood("crystal_cavefish", 2, 0.15F);
        MOSS_EEL = simpleFood("moss_eel", 3, 0.2F);
        ABYSSAL_FLOUNDER = simpleFood("abyssal_flounder", 3, 0.25F);
        MAGMA_CARP = RegistryHelper.registerItem("magma_carp", props -> new Item(props.fireResistant().food(HearthFoods.food(3, 0.2F))), CREATIVE_ITEMS);
        BASALT_EEL = RegistryHelper.registerItem("basalt_eel", props -> new Item(props.fireResistant().food(HearthFoods.food(3, 0.25F))), CREATIVE_ITEMS);
        SOUL_LANTERNFISH = RegistryHelper.registerItem("soul_lanternfish", props -> new Item(props.fireResistant().food(HearthFoods.food(2, 0.15F))), CREATIVE_ITEMS);
        CHORUS_KOI = simpleFood("chorus_koi", 3, 0.25F);
        VOID_JELLY = simpleFood("void_jelly", 2, 0.2F);
        STARLIGHT_RAY = simpleFood("starlight_ray", 4, 0.3F);

        // Rod, Live Containers, Journal & Chum
        BAMBOO_COPPER_ROD = RegistryHelper.registerItem("bamboo_copper_rod", props -> new BambooCopperRodItem(props.durability(192)), CREATIVE_ITEMS);
        LIVE_FISH_BUCKET = RegistryHelper.registerItem("live_fish_bucket", props -> new LiveFishBucketItem(props.stacksTo(1)), CREATIVE_ITEMS);
        WOVEN_KEEPNET = RegistryHelper.registerItem("woven_keepnet", props -> new WovenKeepnetItem(props.stacksTo(1)), CREATIVE_ITEMS);
        ANGLER_JOURNAL = RegistryHelper.registerItem("angler_journal", props -> new AnglerJournalItem(props.stacksTo(1)), CREATIVE_ITEMS);
        CHUM_BALL = RegistryHelper.registerItem("chum_ball", props -> new ChumBallItem(props.stacksTo(16)), CREATIVE_ITEMS);

        // Hooks (5), Bobbers (4), Baits (5), Feeds (3)
        BARBED_STEADY_HOOK = tackle("barbed_steady_hook", TackleAccessoryItem.AccessoryKind.HOOK, 16);
        LIVE_CATCH_HOOK = tackle("live_catch_hook", TackleAccessoryItem.AccessoryKind.HOOK, 16);
        DREDGE_CLAW_HOOK = tackle("dredge_claw_hook", TackleAccessoryItem.AccessoryKind.HOOK, 16);
        OBSIDIAN_LAVA_HOOK = RegistryHelper.registerItem("obsidian_lava_hook", props -> new TackleAccessoryItem(TackleAccessoryItem.AccessoryKind.HOOK, props.stacksTo(16).fireResistant()), CREATIVE_ITEMS);
        VOID_RESONANCE_HOOK = tackle("void_resonance_hook", TackleAccessoryItem.AccessoryKind.HOOK, 16);

        CORK_WIDE_BOBBER = tackle("cork_wide_bobber", TackleAccessoryItem.AccessoryKind.BOBBER, 16);
        COPPER_BELL_BOBBER = tackle("copper_bell_bobber", TackleAccessoryItem.AccessoryKind.BOBBER, 16);
        LUMINOUS_JELLY_BOBBER = tackle("luminous_jelly_bobber", TackleAccessoryItem.AccessoryKind.BOBBER, 16);
        TROPHY_LURE_BOBBER = tackle("trophy_lure_bobber", TackleAccessoryItem.AccessoryKind.BOBBER, 16);

        GARDEN_WORM = tackle("garden_worm", TackleAccessoryItem.AccessoryKind.BAIT, 64);
        GRAIN_BAIT = tackle("grain_bait", TackleAccessoryItem.AccessoryKind.BAIT, 64);
        SHRIMP_BAIT = tackle("shrimp_bait", TackleAccessoryItem.AccessoryKind.BAIT, 64);
        SPICY_LAVA_BAIT = RegistryHelper.registerItem("spicy_lava_bait", props -> new TackleAccessoryItem(TackleAccessoryItem.AccessoryKind.BAIT, props.stacksTo(64).fireResistant()), CREATIVE_ITEMS);
        CHORUS_VOID_BAIT = tackle("chorus_void_bait", TackleAccessoryItem.AccessoryKind.BAIT, 64);

        GRAIN_FISH_FEED = tackle("grain_fish_feed", TackleAccessoryItem.AccessoryKind.FISH_FEED, 64);
        SHRIMP_FISH_FEED = tackle("shrimp_fish_feed", TackleAccessoryItem.AccessoryKind.FISH_FEED, 64);
        MYSTIC_FISH_FEED = tackle("mystic_fish_feed", TackleAccessoryItem.AccessoryKind.FISH_FEED, 64);

        // Blind-Box Pearls, Shells, Curios, Drift Bottle & Seasonal Order
        PEARL_OYSTER = RegistryHelper.registerItem("pearl_oyster", props -> new PearlOysterItem(props.stacksTo(16)), CREATIVE_ITEMS);
        WHITE_PEARL = plain("white_pearl", p -> p.stacksTo(64));
        BLACK_PEARL = plain("black_pearl", p -> p.stacksTo(64));
        NEPTUNE_PEARL = plain("neptune_pearl", p -> p.stacksTo(16));
        CONCH_SHELL = plain("conch_shell", p -> p.stacksTo(64));
        SCALLOP_SHELL = plain("scallop_shell", p -> p.stacksTo(64));
        NAUTILUS_SHARD = plain("nautilus_shard", p -> p.stacksTo(64));
        BRASS_COMPASS_RELIC = plain("brass_compass_relic", p -> p.stacksTo(16));
        RUSTY_ANCHOR_CHARM = plain("rusty_anchor_charm", p -> p.stacksTo(16));
        SHIPWRECK_POTTERY = plain("shipwreck_pottery", p -> p.stacksTo(16));
        GLASS_FISHING_FLOAT = plain("glass_fishing_float", p -> p.stacksTo(16));
        DRIFT_BOTTLE = RegistryHelper.registerItem("drift_bottle", props -> new DriftBottleItem(props.stacksTo(16)), CREATIVE_ITEMS);
        SEASONAL_CATCH_ORDER = RegistryHelper.registerItem("seasonal_catch_order", props -> new SeasonalOrderItem(props.stacksTo(16)), CREATIVE_ITEMS);

        // Aquaculture Byproducts & Fillets
        FISH_ROE = fastFood("fish_roe", 2, 0.35F);
        GOLDEN_ROE = fastFood("golden_roe", 3, 0.55F);
        KOI_SCALE = plain("koi_scale", p -> p.stacksTo(64));
        FROST_GEL = plain("frost_gel", p -> p.stacksTo(64));
        EMBER_FISH_OIL = plain("ember_fish_oil", p -> p.stacksTo(64).fireResistant().cookingFuel(ContextIntProviders.COOKING_TIME_COAL));
        VOID_GEL = plain("void_gel", p -> p.stacksTo(64));
        SEA_SALT = plain("sea_salt", p -> p.stacksTo(64));

        WHITE_FISH_FILLET = fastFood("white_fish_fillet", 2, 0.15F);
        COOKED_WHITE_FISH_FILLET = fastFood("cooked_white_fish_fillet", 5, 0.65F);
        FATTY_FISH_FILLET = fastFood("fatty_fish_fillet", 3, 0.25F);
        COOKED_FATTY_FISH_FILLET = fastFood("cooked_fatty_fish_fillet", 6, 0.80F);
        EEL_CUT = fastFood("eel_cut", 2, 0.2F);
        GRILLED_EEL = fastFood("grilled_eel", 6, 0.75F);
        MAGMA_FISH_CUT = RegistryHelper.registerItem("magma_fish_cut", props -> new Item(props.fireResistant().food(HearthFoods.food(2, 0.2F), HearthFoods.fastEat())), CREATIVE_ITEMS);
        SEARED_MAGMA_FISH = RegistryHelper.registerItem("seared_magma_fish", props -> new Item(props.fireResistant().food(HearthFoods.food(6, 0.8F), HearthFoods.fastEat())), CREATIVE_ITEMS);
        VOID_FISH_FILLET = fastFood("void_fish_fillet", 2, 0.25F);
        CHILLED_VOID_SASHIMI = fastFood("chilled_void_sashimi", 6, 0.80F);
        AGED_CAVIAR = RegistryHelper.registerItem("aged_caviar", props -> new Item(HearthFoods.bottleDrink(props, 6, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(MobEffects.LUCK, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);
        FISH_SAUCE = plain("fish_sauce", p -> p.stacksTo(16));

        // 15 Curated Seafood & Tri-Realm Culinary Creations
        LEMON_BUTTER_SNAPPER = bowlNourish("lemon_butter_snapper", 12, 0.85F, HearthFoods.LONG_DURATION);
        UNAGI_DON = bowlNourish("unagi_don", 13, 0.85F, HearthFoods.LONG_DURATION);
        SEA_URCHIN_PASTA = bowlNourish("sea_urchin_pasta", 14, 0.90F, HearthFoods.LONG_DURATION);
        GARLIC_BUTTER_SHRIMP = bowlComfort("garlic_butter_shrimp", 11, 0.80F, HearthFoods.MEDIUM_DURATION);
        SWAMP_CATFISH_CHOWDER = bowlComfort("swamp_catfish_chowder", 12, 0.80F, HearthFoods.LONG_DURATION);
        SPICY_MAGMA_FISH_SOUP = RegistryHelper.registerItem("spicy_magma_fish_soup", props -> new Item(HearthFoods.bowlFood(props.fireResistant(), 13, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(MobEffects.FIRE_RESISTANCE, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);
        FISH_OCHAZUKE = RegistryHelper.registerItem("fish_ochazuke", props -> new ConsumableFoodItem(HearthFoods.bowlFood(props, 10, 0.75F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.CAFFEINATED, HearthFoods.SHORT_DURATION, 0)
        )), FoodSpecialEffect.SOBER_TIPSY), CREATIVE_ITEMS);
        CHORUS_SASHIMI_PLATE = RegistryHelper.registerItem("chorus_sashimi_plate", props -> new Item(HearthFoods.bowlFood(props, 13, 0.85F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(MobEffects.SLOW_FALLING, 300, 0)
        ))), CREATIVE_ITEMS);
        CAVIAR_TOAST = RegistryHelper.registerItem("caviar_toast", props -> new Item(props.food(HearthFoods.food(8, 0.85F), HearthFoods.fastEatWithEffect(MobEffects.LUCK, HearthFoods.SHORT_DURATION, 0, 1.0F))), CREATIVE_ITEMS);
        GRILLED_SEAFOOD_SKEWER = simpleFood("grilled_seafood_skewer", 9, 0.75F);
        GLACIAL_BERRY_FIZZ = soberDrink("glacial_berry_fizz", 5, 0.55F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.SPEED, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(MobEffects.WATER_BREATHING, HearthFoods.MEDIUM_DURATION, 0)
        ));
        VOID_JELLY_PARFAIT = RegistryHelper.registerItem("void_jelly_parfait", props -> new Item(HearthFoods.bottleDrink(props, 7, 0.75F, HearthFoods.drinkWithEffects(
            new MobEffectInstance(MobEffects.NIGHT_VISION, HearthFoods.MEDIUM_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.MEDIUM_DURATION, 0)
        ))), CREATIVE_ITEMS);
        TUNA_SASHIMI_BOWL = bowlNourish("tuna_sashimi_bowl", 14, 0.90F, HearthFoods.LONG_DURATION);
        HARBOR_SEAFOOD_PLATTER_BLOCK = feastBlockItem("harbor_seafood_platter_block", HearthBlocks.HARBOR_SEAFOOD_PLATTER_BLOCK);
        HARBOR_SEAFOOD_PLATTER = RegistryHelper.registerItem("harbor_seafood_platter", props -> new Item(HearthFoods.bowlFood(props, 16, 0.95F, HearthFoods.eatWithEffects(
            new MobEffectInstance(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(HearthEffects.COMFORT, HearthFoods.LONG_DURATION, 0),
            new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 600, 0)
        ))), CREATIVE_ITEMS);
        GOLDEN_ROE_QUICHE = blockItem("golden_roe_quiche", HearthBlocks.GOLDEN_ROE_QUICHE, p -> p.compostable(ContextIntProviders.COMPOSTABLE_ALWAYS_ADD_ONE));
        GOLDEN_ROE_QUICHE_SLICE = pieSlice("golden_roe_quiche_slice", 5, 0.55F);

        // Phase 5 (v0.6.0) · Curated Tabletop Seasonings (glass-bottle craft remainder, zero food bloat)
        CHILI_OIL = plain("chili_oil", p -> p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
        GARLIC_HERB_BUTTER = plain("garlic_herb_butter", p -> p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
        HONEY_LEMON_GLAZE = plain("honey_lemon_glaze", p -> p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
        AGED_FISH_SAUCE = plain("aged_fish_sauce", p -> p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
    }

    private static Item tackle(String id, TackleAccessoryItem.AccessoryKind kind, int stackSize) {
        return RegistryHelper.registerItem(id, props -> new TackleAccessoryItem(kind, props.stacksTo(stackSize)), CREATIVE_ITEMS);
    }

    private static Item blockItem(String id, Block block) {
        return RegistryHelper.registerBlockItem(id, block, CREATIVE_ITEMS);
    }

    private static Item blockItem(String id, Block block, UnaryOperator<Item.Properties> customizer) {
        return RegistryHelper.registerItem(id, props -> new BlockItem(block, customizer.apply(props).useBlockDescriptionPrefix()), CREATIVE_ITEMS);
    }

    private static Item feastBlockItem(String id, Block block) {
        return feastBlockItem(id, block, UnaryOperator.identity());
    }

    private static Item feastBlockItem(String id, Block block, UnaryOperator<Item.Properties> customizer) {
        return RegistryHelper.registerItem(id, props -> new BlockItem(block, customizer.apply(props.stacksTo(1)).useBlockDescriptionPrefix()), CREATIVE_ITEMS);
    }

    private static Item plain(String id, UnaryOperator<Item.Properties> customizer) {
        return RegistryHelper.registerItem(id, props -> new Item(customizer.apply(props)), CREATIVE_ITEMS);
    }

    private static Item simpleFood(String id, int nutrition, float saturation) {
        return RegistryHelper.registerItem(id, props -> new Item(props.food(HearthFoods.food(nutrition, saturation))), CREATIVE_ITEMS);
    }

    private static Item simpleFood(String id, int nutrition, float saturation, ResourceKey<ContextIntProvider> compostable) {
        return RegistryHelper.registerItem(id, props -> new Item(props.compostable(compostable).food(HearthFoods.food(nutrition, saturation))), CREATIVE_ITEMS);
    }

    private static Item fastFood(String id, int nutrition, float saturation) {
        return RegistryHelper.registerItem(id, props -> new Item(props.food(HearthFoods.food(nutrition, saturation), HearthFoods.fastEat())), CREATIVE_ITEMS);
    }

    private static Item fastFood(String id, int nutrition, float saturation, ResourceKey<ContextIntProvider> compostable) {
        return RegistryHelper.registerItem(id, props -> new Item(props.compostable(compostable).food(HearthFoods.food(nutrition, saturation), HearthFoods.fastEat())), CREATIVE_ITEMS);
    }

    private static Item pieSlice(String id, int nutrition, float saturation) {
        return RegistryHelper.registerItem(id, props -> new Item(props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH).food(HearthFoods.food(nutrition, saturation), HearthFoods.pieSliceConsumable())), CREATIVE_ITEMS);
    }

    private static Item bowlComfort(String id, int nutrition, float saturation, int duration) {
        return RegistryHelper.registerItem(id, props -> new Item(HearthFoods.bowlFood(props, nutrition, saturation, HearthFoods.comforted(duration))), CREATIVE_ITEMS);
    }

    private static Item bowlNourish(String id, int nutrition, float saturation, int duration) {
        return RegistryHelper.registerItem(id, props -> new Item(HearthFoods.bowlFood(props, nutrition, saturation, HearthFoods.nourished(duration))), CREATIVE_ITEMS);
    }

    private static Item tankardBrew(String id, int nutrition, float saturation, FoodSpecialEffect tipsyEffect, net.minecraft.world.item.component.Consumable consumable) {
        return RegistryHelper.registerItem(id, props -> new ConsumableFoodItem(HearthFoods.vesselDrink(props, TANKARD, nutrition, saturation, consumable), tipsyEffect), CREATIVE_ITEMS);
    }

    private static Item soberDrink(String id, int nutrition, float saturation, net.minecraft.world.item.component.Consumable consumable) {
        return RegistryHelper.registerItem(id, props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, nutrition, saturation, consumable), FoodSpecialEffect.SOBER_TIPSY), CREATIVE_ITEMS);
    }

    private static Item wineDrink(String id, int nutrition, float saturation, FoodSpecialEffect tipsyEffect, net.minecraft.world.item.component.Consumable consumable) {
        return RegistryHelper.registerItem(id, props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, nutrition, saturation, consumable), tipsyEffect), CREATIVE_ITEMS);
    }
}

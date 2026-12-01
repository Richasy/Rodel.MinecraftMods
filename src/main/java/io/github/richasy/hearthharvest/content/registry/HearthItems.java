package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.RopeItem;
import io.github.richasy.hearthharvest.content.culinary.ConsumableFoodItem;
import io.github.richasy.hearthharvest.content.culinary.DogFoodItem;
import io.github.richasy.hearthharvest.content.culinary.HearthFoods;
import io.github.richasy.hearthharvest.content.culinary.HorseFeedItem;
import io.github.richasy.hearthharvest.content.tool.KnifeItem;
import io.github.richasy.hearthharvest.content.tool.RottenTomatoItem;
import io.github.richasy.hearthharvest.content.tool.SkilletItem;
import io.github.richasy.hearthharvest.content.workstation.CookingPotItem;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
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
    public static Item COOKING_POT;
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

    private HearthItems() {}

    public static List<Item> creativeItems() {
        return Collections.unmodifiableList(CREATIVE_ITEMS);
    }

    public static void register() {
        CREATIVE_ITEMS.clear();

        // Workstations & storage
        STOVE = blockItem("stove", HearthBlocks.STOVE);
        COOKING_POT = RegistryHelper.registerItem("cooking_pot", props -> new CookingPotItem(HearthBlocks.COOKING_POT, props.stacksTo(1).useBlockDescriptionPrefix()), CREATIVE_ITEMS);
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
        ROTTEN_TOMATO = RegistryHelper.registerItem("rotten_tomato", props -> new RottenTomatoItem(props.stacksTo(16).compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH)), CREATIVE_ITEMS);
        ONION = RegistryHelper.registerItem("onion", props -> new BlockItem(HearthBlocks.ONION_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM).useItemDescriptionPrefix().food(HearthFoods.food(2, 0.4F))), CREATIVE_ITEMS);
        RICE_PANICLE = plain("rice_panicle", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        RICE = RegistryHelper.registerItem("rice", props -> new BlockItem(HearthBlocks.RICE_CROP, props.compostable(ContextIntProviders.COMPOSTABLE_LOW).useItemDescriptionPrefix()), CREATIVE_ITEMS);

        // Basic foods & drinks
        FRIED_EGG = simpleFood("fried_egg", 4, 0.4F);
        MILK_BOTTLE = RegistryHelper.registerItem("milk_bottle", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drink()), ConsumableFoodItem.SpecialAction.CLEAR_ONE_EFFECT), CREATIVE_ITEMS);
        HOT_COCOA = RegistryHelper.registerItem("hot_cocoa", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drink()), ConsumableFoodItem.SpecialAction.CLEAR_ONE_HARMFUL_EFFECT), CREATIVE_ITEMS);
        APPLE_CIDER = RegistryHelper.registerItem("apple_cider", props -> new Item(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drinkWithEffect(MobEffects.ABSORPTION, HearthFoods.SHORT_DURATION, 0))), CREATIVE_ITEMS);
        MELON_JUICE = RegistryHelper.registerItem("melon_juice", props -> new ConsumableFoodItem(HearthFoods.bottleDrink(props, 0, 0.0F, HearthFoods.drink()), ConsumableFoodItem.SpecialAction.HEAL_LIGHT), CREATIVE_ITEMS);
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
        MELON_POPSICLE = RegistryHelper.registerItem("melon_popsicle", props -> new ConsumableFoodItem(props.food(HearthFoods.alwaysEdible(3, 0.2F), HearthFoods.fastEat()), ConsumableFoodItem.SpecialAction.EXTINGUISH_FIRE), CREATIVE_ITEMS);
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
}

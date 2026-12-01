package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import net.minecraft.world.level.block.Block;

import java.util.Map;

/**
 * Unified block registry facade delegating registration to domain-specific catalogs
 * ({@link WorkstationBlocks}, {@link AgricultureBlocks}, {@link CulinaryBlocks}, {@link BuildingBlocks}).
 */
public final class HearthBlocks {
    // Workstations & storage
    public static Block STOVE;
    public static Block COOKING_POT;
    public static Block CUTTING_BOARD;
    public static Block SKILLET;
    public static Block BASKET;
    public static Block WOODEN_BASKET;
    public static Block OAK_CABINET;
    public static Block SPRUCE_CABINET;
    public static Block BIRCH_CABINET;
    public static Block JUNGLE_CABINET;
    public static Block ACACIA_CABINET;
    public static Block DARK_OAK_CABINET;
    public static Block MANGROVE_CABINET;
    public static Block CHERRY_CABINET;
    public static Block BAMBOO_CABINET;
    public static Block CRIMSON_CABINET;
    public static Block WARPED_CABINET;

    // Agriculture & soils
    public static Block ORGANIC_COMPOST;
    public static Block RICH_SOIL;
    public static Block RICH_SOIL_FARMLAND;
    public static Block BROWN_MUSHROOM_COLONY;
    public static Block RED_MUSHROOM_COLONY;
    public static Block CABBAGE_CROP;
    public static Block ONION_CROP;
    public static Block BUDDING_TOMATO_CROP;
    public static Block TOMATO_CROP;
    public static Block RICE_CROP;
    public static Block RICE_CROP_PANICLES;
    public static Block WILD_CABBAGES;
    public static Block WILD_ONIONS;
    public static Block WILD_TOMATOES;
    public static Block WILD_CARROTS;
    public static Block WILD_POTATOES;
    public static Block WILD_BEETROOTS;
    public static Block WILD_RICE;
    public static Block SANDY_SHRUB;
    public static Block CARROT_CRATE;
    public static Block POTATO_CRATE;
    public static Block BEETROOT_CRATE;
    public static Block CABBAGE_CRATE;
    public static Block TOMATO_CRATE;
    public static Block ONION_CRATE;
    public static Block RICE_BAG;

    // Culinary blocks
    public static Block APPLE_PIE;
    public static Block SWEET_BERRY_CHEESECAKE;
    public static Block CHOCOLATE_PIE;
    public static Block PUMPKIN_PIE;
    public static Block ROAST_CHICKEN_BLOCK;
    public static Block STUFFED_PUMPKIN_BLOCK;
    public static Block HONEY_GLAZED_HAM_BLOCK;
    public static Block SHEPHERDS_PIE_BLOCK;
    public static Block RICE_ROLL_MEDLEY_BLOCK;
    public static Block GLEAMING_SALAD_BLOCK;

    // Building blocks
    public static Block ROPE;
    public static Block ROPE_FENCE;
    public static Block ROPE_FENCE_GATE;
    public static Block SAFETY_NET;
    public static Block STRAW_BALE;
    public static Block RICE_BALE;
    public static Block TATAMI;
    public static Block FULL_TATAMI_MAT;
    public static Block HALF_TATAMI_MAT;
    public static Block CANVAS_RUG;
    public static Map<CanvasSignColor, Block> STANDING_CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Block> WALL_CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Block> HANGING_CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Block> WALL_HANGING_CANVAS_SIGNS = Map.of();

    private HearthBlocks() {}

    public static void register() {
        WorkstationBlocks.register();
        AgricultureBlocks.register();
        CulinaryBlocks.register();
        BuildingBlocks.register();

        STOVE = WorkstationBlocks.STOVE;
        COOKING_POT = WorkstationBlocks.COOKING_POT;
        CUTTING_BOARD = WorkstationBlocks.CUTTING_BOARD;
        SKILLET = WorkstationBlocks.SKILLET;
        BASKET = WorkstationBlocks.BASKET;
        WOODEN_BASKET = WorkstationBlocks.WOODEN_BASKET;
        OAK_CABINET = WorkstationBlocks.OAK_CABINET;
        SPRUCE_CABINET = WorkstationBlocks.SPRUCE_CABINET;
        BIRCH_CABINET = WorkstationBlocks.BIRCH_CABINET;
        JUNGLE_CABINET = WorkstationBlocks.JUNGLE_CABINET;
        ACACIA_CABINET = WorkstationBlocks.ACACIA_CABINET;
        DARK_OAK_CABINET = WorkstationBlocks.DARK_OAK_CABINET;
        MANGROVE_CABINET = WorkstationBlocks.MANGROVE_CABINET;
        CHERRY_CABINET = WorkstationBlocks.CHERRY_CABINET;
        BAMBOO_CABINET = WorkstationBlocks.BAMBOO_CABINET;
        CRIMSON_CABINET = WorkstationBlocks.CRIMSON_CABINET;
        WARPED_CABINET = WorkstationBlocks.WARPED_CABINET;

        ORGANIC_COMPOST = AgricultureBlocks.ORGANIC_COMPOST;
        RICH_SOIL = AgricultureBlocks.RICH_SOIL;
        RICH_SOIL_FARMLAND = AgricultureBlocks.RICH_SOIL_FARMLAND;
        BROWN_MUSHROOM_COLONY = AgricultureBlocks.BROWN_MUSHROOM_COLONY;
        RED_MUSHROOM_COLONY = AgricultureBlocks.RED_MUSHROOM_COLONY;
        CABBAGE_CROP = AgricultureBlocks.CABBAGE_CROP;
        ONION_CROP = AgricultureBlocks.ONION_CROP;
        BUDDING_TOMATO_CROP = AgricultureBlocks.BUDDING_TOMATO_CROP;
        TOMATO_CROP = AgricultureBlocks.TOMATO_CROP;
        RICE_CROP = AgricultureBlocks.RICE_CROP;
        RICE_CROP_PANICLES = AgricultureBlocks.RICE_CROP_PANICLES;
        WILD_CABBAGES = AgricultureBlocks.WILD_CABBAGES;
        WILD_ONIONS = AgricultureBlocks.WILD_ONIONS;
        WILD_TOMATOES = AgricultureBlocks.WILD_TOMATOES;
        WILD_CARROTS = AgricultureBlocks.WILD_CARROTS;
        WILD_POTATOES = AgricultureBlocks.WILD_POTATOES;
        WILD_BEETROOTS = AgricultureBlocks.WILD_BEETROOTS;
        WILD_RICE = AgricultureBlocks.WILD_RICE;
        SANDY_SHRUB = AgricultureBlocks.SANDY_SHRUB;
        CARROT_CRATE = AgricultureBlocks.CARROT_CRATE;
        POTATO_CRATE = AgricultureBlocks.POTATO_CRATE;
        BEETROOT_CRATE = AgricultureBlocks.BEETROOT_CRATE;
        CABBAGE_CRATE = AgricultureBlocks.CABBAGE_CRATE;
        TOMATO_CRATE = AgricultureBlocks.TOMATO_CRATE;
        ONION_CRATE = AgricultureBlocks.ONION_CRATE;
        RICE_BAG = AgricultureBlocks.RICE_BAG;

        APPLE_PIE = CulinaryBlocks.APPLE_PIE;
        SWEET_BERRY_CHEESECAKE = CulinaryBlocks.SWEET_BERRY_CHEESECAKE;
        CHOCOLATE_PIE = CulinaryBlocks.CHOCOLATE_PIE;
        PUMPKIN_PIE = CulinaryBlocks.PUMPKIN_PIE;
        ROAST_CHICKEN_BLOCK = CulinaryBlocks.ROAST_CHICKEN_BLOCK;
        STUFFED_PUMPKIN_BLOCK = CulinaryBlocks.STUFFED_PUMPKIN_BLOCK;
        HONEY_GLAZED_HAM_BLOCK = CulinaryBlocks.HONEY_GLAZED_HAM_BLOCK;
        SHEPHERDS_PIE_BLOCK = CulinaryBlocks.SHEPHERDS_PIE_BLOCK;
        RICE_ROLL_MEDLEY_BLOCK = CulinaryBlocks.RICE_ROLL_MEDLEY_BLOCK;
        GLEAMING_SALAD_BLOCK = CulinaryBlocks.GLEAMING_SALAD_BLOCK;

        ROPE = BuildingBlocks.ROPE;
        ROPE_FENCE = BuildingBlocks.ROPE_FENCE;
        ROPE_FENCE_GATE = BuildingBlocks.ROPE_FENCE_GATE;
        SAFETY_NET = BuildingBlocks.SAFETY_NET;
        STRAW_BALE = BuildingBlocks.STRAW_BALE;
        RICE_BALE = BuildingBlocks.RICE_BALE;
        TATAMI = BuildingBlocks.TATAMI;
        FULL_TATAMI_MAT = BuildingBlocks.FULL_TATAMI_MAT;
        HALF_TATAMI_MAT = BuildingBlocks.HALF_TATAMI_MAT;
        CANVAS_RUG = BuildingBlocks.CANVAS_RUG;
        STANDING_CANVAS_SIGNS = BuildingBlocks.STANDING_CANVAS_SIGNS;
        WALL_CANVAS_SIGNS = BuildingBlocks.WALL_CANVAS_SIGNS;
        HANGING_CANVAS_SIGNS = BuildingBlocks.HANGING_CANVAS_SIGNS;
        WALL_HANGING_CANVAS_SIGNS = BuildingBlocks.WALL_HANGING_CANVAS_SIGNS;
    }
}

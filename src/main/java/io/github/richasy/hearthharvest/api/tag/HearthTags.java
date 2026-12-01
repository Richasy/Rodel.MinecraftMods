package io.github.richasy.hearthharvest.api.tag;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Public block and item tags exposed for data packs and third-party add-on integration.
 */
public final class HearthTags {
    private HearthTags() {}

    public static final class Blocks {
        public static final TagKey<Block> HEAT_SOURCES = block("heat_sources");
        public static final TagKey<Block> HEAT_CONDUCTORS = block("heat_conductors");
        public static final TagKey<Block> TRAY_HEAT_SOURCES = block("tray_heat_sources");
        public static final TagKey<Block> COMPOST_ACTIVATORS = block("compost_activators");
        public static final TagKey<Block> UNAFFECTED_BY_RICH_SOIL = block("unaffected_by_rich_soil");
        public static final TagKey<Block> MINEABLE_WITH_KNIFE = block("mineable/knife");
        public static final TagKey<Block> WILD_CROPS = block("wild_crops");
        public static final TagKey<Block> ROPE_BLOCKS = block("rope_blocks");
        public static final TagKey<Block> MUSHROOM_COLONY_GROWABLE_ON = block("mushroom_colony_growable_on");
        public static final TagKey<Block> DROPS_CAKE_SLICE = block("drops_cake_slice");
        public static final TagKey<Block> CAMPFIRE_SIGNAL_SMOKE = block("campfire_signal_smoke");
        public static final TagKey<Block> CANVAS_SIGNS = block("canvas_signs");
        public static final TagKey<Block> HANGING_CANVAS_SIGNS = block("hanging_canvas_signs");

        private static TagKey<Block> block(String path) {
            return TagKey.create(Registries.BLOCK, HearthHarvestApi.id(path));
        }
    }

    public static final class Items {
        public static final TagKey<Item> KNIVES = item("tools/knives");
        public static final TagKey<Item> KNIFE_ENCHANTABLE = item("enchantable/knife");
        public static final TagKey<Item> CABBAGE_ROLL_INGREDIENTS = item("cabbage_roll_ingredients");
        public static final TagKey<Item> WILD_CROPS_ITEM = item("wild_crops");
        public static final TagKey<Item> STRAW_HARVESTERS = item("straw_harvesters");
        public static final TagKey<Item> OFFHAND_EQUIPMENT = item("offhand_equipment");
        public static final TagKey<Item> MEALS = item("meals");
        public static final TagKey<Item> DRINKS = item("drinks");
        public static final TagKey<Item> WOODEN_CABINETS = item("cabinets/wooden");
        public static final TagKey<Item> CABINETS = item("cabinets");
        public static final TagKey<Item> CANVAS_SIGNS = item("canvas_signs");
        public static final TagKey<Item> HANGING_CANVAS_SIGNS = item("hanging_canvas_signs");
        public static final TagKey<Item> SERVING_CONTAINERS = item("serving_containers");
        public static final TagKey<Item> FLAT_ON_CUTTING_BOARD = item("flat_on_cutting_board");
        public static final TagKey<Item> FLINT_REPAIR = item("repair/flint");
        public static final TagKey<Item> RAW_FISHES = item("foods/raw_fishes");
        public static final TagKey<Item> RAW_MEATS = item("foods/raw_meats");
        public static final TagKey<Item> COOKED_MEATS = item("foods/cooked_meats");
        public static final TagKey<Item> VEGETABLES = item("foods/vegetables");
        public static final TagKey<Item> MILK = item("drinks/milk");
        public static final TagKey<Item> DOUGH = item("foods/dough");
        public static final TagKey<Item> PASTA = item("foods/pasta");
        public static final TagKey<Item> SALAD_INGREDIENTS = item("foods/salad_ingredients");
        public static final TagKey<Item> CABBAGE = item("crops/cabbage");
        public static final TagKey<Item> TOMATO = item("crops/tomato");
        public static final TagKey<Item> ONION = item("crops/onion");
        public static final TagKey<Item> RICE = item("crops/rice");
        public static final TagKey<Item> GRAIN = item("crops/grain");
        public static final TagKey<Item> COOKED_EGGS = item("foods/cooked_eggs");
        public static final TagKey<Item> RAW_BACON = item("foods/raw_bacon");
        public static final TagKey<Item> COOKED_BACON = item("foods/cooked_bacon");
        public static final TagKey<Item> RAW_BEEF = item("foods/raw_beef");
        public static final TagKey<Item> COOKED_BEEF = item("foods/cooked_beef");
        public static final TagKey<Item> RAW_CHICKEN = item("foods/raw_chicken");
        public static final TagKey<Item> COOKED_CHICKEN = item("foods/cooked_chicken");
        public static final TagKey<Item> RAW_MUTTON = item("foods/raw_mutton");
        public static final TagKey<Item> COOKED_MUTTON = item("foods/cooked_mutton");
        public static final TagKey<Item> RAW_COD = item("foods/raw_cod");
        public static final TagKey<Item> COOKED_COD = item("foods/cooked_cod");
        public static final TagKey<Item> RAW_SALMON = item("foods/raw_salmon");
        public static final TagKey<Item> COOKED_SALMON = item("foods/cooked_salmon");

        private static TagKey<Item> item(String path) {
            return TagKey.create(Registries.ITEM, HearthHarvestApi.id(path));
        }
    }
}

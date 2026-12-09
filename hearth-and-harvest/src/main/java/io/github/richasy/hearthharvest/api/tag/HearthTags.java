package io.github.richasy.hearthharvest.api.tag;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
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
        public static final TagKey<Block> SCORCHING_SOURCES = block("scorching_sources");
        public static final TagKey<Block> COLD_SOURCES = block("cold_sources");
        public static final TagKey<Block> FRIGID_SOURCES = block("frigid_sources");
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
        public static final TagKey<Block> FERTILE_FARMLAND = block("fertile_farmland");
        public static final TagKey<Block> TRELLIS_BLOCKS = block("trellis_blocks");
        public static final TagKey<Block> FRUIT_TREE_LEAVES = block("fruit_tree_leaves");
        public static final TagKey<Block> MINEABLE_WITH_SCYTHE = block("mineable/scythe");
        public static final TagKey<Block> POND_SUBSTRATE_VEGETATION = block("pond_substrate/vegetation");
        public static final TagKey<Block> POND_SUBSTRATE_CORAL = block("pond_substrate/coral");
        public static final TagKey<Block> POND_SUBSTRATE_CRYSTAL = block("pond_substrate/crystal");
        public static final TagKey<Block> POND_SUBSTRATE_VOLCANIC = block("pond_substrate/volcanic");
        public static final TagKey<Block> POND_SUBSTRATE_END = block("pond_substrate/end");
        public static final TagKey<Block> AQUARIUM_TANKS = block("aquarium_tanks");

        private static TagKey<Block> block(String path) {
            return TagKey.create(Registries.BLOCK, HearthHarvestApi.id(path));
        }
    }

    public static final class Items {
        public static final TagKey<Item> KNIVES = item("tools/knives");
        public static final TagKey<Item> SCYTHES = item("tools/scythes");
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
        public static final TagKey<Item> STIRRING_UTENSILS = item("tools/stirring_utensils");
        public static final TagKey<Item> FLIPPING_UTENSILS = item("tools/flipping_utensils");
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
        public static final TagKey<Item> CHEESE_WEDGES = item("foods/cheese");
        public static final TagKey<Item> TEA_LEAVES = item("crops/tea_leaves");
        public static final TagKey<Item> SOBERING_DRINKS = item("drinks/sobering");
        public static final TagKey<Item> ALCOHOLIC_DRINKS = item("drinks/alcoholic");
        public static final TagKey<Item> CRAB_TRAP_BAIT = item("crab_trap_bait");
        public static final TagKey<Item> CUP_COMPATIBLE_SOUPS = item("foods/cup_compatible_soups");
        public static final TagKey<Item> RAW_SEAFOOD = item("foods/raw_seafood");
        public static final TagKey<Item> COOKED_SEAFOOD = item("foods/cooked_seafood");
        public static final TagKey<Item> FRUITS = item("foods/fruits");
        public static final TagKey<Item> BERRIES = item("foods/berries");
        public static final TagKey<Item> TOFU = item("foods/tofu");
        public static final TagKey<Item> WINES = item("drinks/wines");
        public static final TagKey<Item> CORN = item("crops/corn");
        public static final TagKey<Item> GRAPES = item("crops/grapes");
        public static final TagKey<Item> SOYBEAN = item("crops/soybean");
        public static final TagKey<Item> GARLIC = item("crops/garlic");
        public static final TagKey<Item> SWEET_POTATO = item("crops/sweet_potato");
        public static final TagKey<Item> CUCUMBER = item("crops/cucumber");
        public static final TagKey<Item> BELL_PEPPER = item("crops/bell_pepper");
        public static final TagKey<Item> STRAWBERRY = item("crops/strawberry");
        public static final TagKey<Item> LEMON = item("crops/lemon");
        public static final TagKey<Item> PEACH = item("crops/peach");
        public static final TagKey<Item> FISHING_RODS = item("tools/fishing_rods");
        public static final TagKey<Item> FISHING_HOOKS = item("fishing/hooks");
        public static final TagKey<Item> FISHING_BOBBERS = item("fishing/bobbers");
        public static final TagKey<Item> FISHING_BAITS = item("fishing/baits");
        public static final TagKey<Item> FISH_FEEDS = item("fishing/feeds");
        public static final TagKey<Item> FISH_FILLETS = item("foods/fish_fillets");
        public static final TagKey<Item> FISH_ROE = item("foods/fish_roe");
        public static final TagKey<Item> PEARLS = item("fishing/pearls");
        public static final TagKey<Item> DISPLAYABLE_CURIOS = item("fishing/curios");
        public static final TagKey<Item> SUNKEN_CRATES = item("fishing/sunken_crates");
        public static final TagKey<Item> SEASONINGS = item("seasonings");

        private static TagKey<Item> item(String path) {
            return TagKey.create(Registries.ITEM, HearthHarvestApi.id(path));
        }
    }

    /**
     * Fabric Conventional Tags v2 ({@code c:}) bridged by Hearth &amp; Harvest for cross-mod
     * interoperability across foods, crops, seeds, drinks, knives, and storage cabinets.
     */
    public static final class Conventional {
        private Conventional() {}

        public static final TagKey<Item> FOODS = item("foods");
        public static final TagKey<Item> RAW_MEATS = item("foods/raw_meat");
        public static final TagKey<Item> COOKED_MEATS = item("foods/cooked_meat");
        public static final TagKey<Item> RAW_FISHES = item("foods/raw_fish");
        public static final TagKey<Item> COOKED_FISHES = item("foods/cooked_fish");
        public static final TagKey<Item> VEGETABLES = item("foods/vegetable");
        public static final TagKey<Item> FRUITS = item("foods/fruit");
        public static final TagKey<Item> BERRIES = item("foods/berry");
        public static final TagKey<Item> SOUPS = item("foods/soup");
        public static final TagKey<Item> DOUGH = item("foods/dough");
        public static final TagKey<Item> PASTA = item("foods/pasta");
        public static final TagKey<Item> CHEESE = item("foods/cheese");
        public static final TagKey<Item> CONDIMENTS = item("foods/condiment");
        public static final TagKey<Item> ROES = item("foods/roe");
        public static final TagKey<Item> DRINKS = item("drinks");
        public static final TagKey<Item> MILK_DRINKS = item("drinks/milk");
        public static final TagKey<Item> WINES = item("drinks/wine");
        public static final TagKey<Item> TEAS = item("drinks/tea");
        public static final TagKey<Item> COFFEES = item("drinks/coffee");
        public static final TagKey<Item> CROPS = item("crops");
        public static final TagKey<Item> SEEDS = item("seeds");
        public static final TagKey<Item> KNIVES = item("tools/knife");
        public static final TagKey<Item> SCYTHES = item("tools/scythe");
        public static final TagKey<Item> ROPES_ITEM = item("ropes");
        public static final TagKey<Item> WOODEN_BARRELS_ITEM = item("barrels/wooden");

        public static final TagKey<Block> ROPES_BLOCK = block("ropes");
        public static final TagKey<Block> WOODEN_BARRELS_BLOCK = block("barrels/wooden");
        public static final TagKey<Block> WOODEN_FENCES_BLOCK = block("fences/wooden");
        public static final TagKey<Block> WOODEN_FENCE_GATES_BLOCK = block("fence_gates/wooden");

        private static TagKey<Item> item(String path) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
        }

        private static TagKey<Block> block(String path) {
            return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", path));
        }
    }
}

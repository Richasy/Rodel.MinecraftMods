package io.github.richasy.rodel.buildsim.client;

import io.github.richasy.rodel.buildsim.core.model.BlockCatalogEntry;
import io.github.richasy.rodel.buildsim.core.model.BlockCategory;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.mc.BlockStateCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the complete searchable block catalog from Minecraft 26.3's live {@link BuiltInRegistries#BLOCK}
 * registry — preserving every non-air vanilla and third-party modded block without arbitrary
 * filtering, with localized display names, namespace search tokens, map-color fallbacks, and
 * player hotbar synchronization.
 */
public final class ClientBlockCatalog {
    private static final List<String> FEATURED_ORDER = List.of(
        "minecraft:stone_bricks",
        "minecraft:stripped_spruce_log",
        "minecraft:spruce_log",
        "minecraft:oak_planks",
        "minecraft:spruce_planks",
        "minecraft:deepslate_tile_stairs",
        "minecraft:deepslate_tile_slab",
        "minecraft:deepslate_tiles",
        "minecraft:white_concrete",
        "minecraft:calcite",
        "minecraft:cobblestone",
        "minecraft:mossy_stone_bricks",
        "minecraft:dark_oak_planks",
        "minecraft:stripped_oak_log",
        "minecraft:oak_stairs",
        "minecraft:spruce_stairs",
        "minecraft:spruce_slab",
        "minecraft:glass_pane",
        "minecraft:glass",
        "minecraft:lantern",
        "minecraft:glowstone",
        "minecraft:barrel",
        "minecraft:chest",
        "minecraft:oak_leaves",
        "minecraft:grass_block"
    );

    private static volatile String cachedLang = "";
    private static volatile int cachedRegistrySize = -1;
    private static volatile List<BlockCatalogEntry> cachedEntries = List.of();

    private ClientBlockCatalog() {}

    public static List<BlockCatalogEntry> loadForActiveLanguage(Minecraft mc) {
        String lang = mc != null && mc.options != null && mc.options.languageCode != null
            ? mc.options.languageCode
            : "en_us";
        int regSize = BuiltInRegistries.BLOCK.size();
        if (lang.equals(cachedLang) && regSize == cachedRegistrySize && !cachedEntries.isEmpty()) {
            return cachedEntries;
        }

        Map<String, BlockCatalogEntry> itemBacked = new LinkedHashMap<>();
        List<BlockCatalogEntry> blockOnly = new ArrayList<>();

        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState def = block.defaultBlockState();
            // Exclude only pure air variants; never arbitrarily filter out vanilla or modded blocks.
            if (def.isAir()) {
                continue;
            }
            Identifier key = BuiltInRegistries.BLOCK.getKey(block);
            String namespace = key.getNamespace();
            String path = key.getPath();
            String fullId = key.toString();
            String displayName = block.getName().getString();
            BlockCategory category = classify(def, path);
            int mapCol = block.defaultMapColor().col;
            int swatch = mapCol != 0 ? (0xFF000000 | (mapCol & 0xFFFFFF)) : fallbackSwatch(category);
            String modToken = "minecraft".equals(namespace) ? "" : (" modded " + namespace);
            String tokens = namespace + " " + path.replace('_', ' ') + " " + category.id() + modToken;
            BlockCatalogEntry entry = new BlockCatalogEntry(fullId, displayName, category, swatch, tokens);

            if (block.asItem() != Items.AIR || !def.getFluidState().isEmpty()) {
                itemBacked.put(fullId, entry);
            } else {
                blockOnly.add(entry);
            }
        }

        List<BlockCatalogEntry> ordered = new ArrayList<>(itemBacked.size() + blockOnly.size());
        for (String featured : FEATURED_ORDER) {
            BlockCatalogEntry e = itemBacked.remove(featured);
            if (e != null) {
                ordered.add(e);
            }
        }
        ordered.addAll(itemBacked.values());
        ordered.addAll(blockOnly);
        cachedEntries = List.copyOf(ordered);
        cachedLang = lang;
        cachedRegistrySize = regSize;
        return cachedEntries;
    }

    public static List<BlockStateSpec> readPlayerHotbar(Minecraft mc) {
        List<BlockStateSpec> result = new ArrayList<>(9);
        if (mc == null || mc.player == null) {
            return result;
        }
        var inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem) {
                BlockState state = blockItem.getBlock().defaultBlockState();
                if (!state.isAir()) {
                    result.add(BlockStateCodec.toSpec(state));
                    continue;
                }
            }
            result.add(BlockStateSpec.AIR);
        }
        return result;
    }

    private static BlockCategory classify(BlockState def, String rawPath) {
        String p = rawPath.toLowerCase(Locale.ROOT);
        if (!def.getFluidState().isEmpty()
            || p.contains("sapling") || p.contains("propagule") || p.contains("leaves")
            || p.contains("flower") || p.contains("tulip") || p.contains("orchid")
            || p.contains("poppy") || p.contains("dandelion") || p.contains("allium")
            || p.contains("bluet") || p.contains("daisy") || p.contains("cornflower")
            || p.contains("lily") || p.contains("rose") || p.contains("sunflower")
            || p.contains("lilac") || p.contains("peony") || p.contains("pitcher")
            || p.contains("eyeblossom") || p.contains("petals") || p.contains("leaf_litter")
            || p.contains("wildflowers") || p.contains("potted_")
            || p.contains("grass") || p.equals("moss_block") || p.equals("moss_carpet")
            || p.contains("_moss") || p.startsWith("moss_")
            || p.contains("dirt") || p.contains("podzol") || p.contains("mycelium")
            || p.contains("farmland") || p.contains("nylium") || p.contains("fern")
            || p.contains("vine") || p.contains("azalea") || p.contains("bush")
            || p.contains("hay") || p.contains("cactus") || p.contains("pumpkin")
            || p.contains("melon") || p.contains("coral") || p.contains("kelp")
            || p.contains("seagrass") || p.contains("sea_pickle") || p.contains("dripleaf")
            || p.contains("spore") || p.contains("lichen") || p.contains("mushroom")
            || p.contains("fungus") || p.contains("roots") || p.contains("sprouts")
            || p.contains("wheat") || p.contains("carrot") || p.contains("potato")
            || p.contains("beetroot") || p.contains("berry") || p.contains("sugar_cane")
            || p.contains("cocoa") || p.contains("nether_wart") || p.contains("chorus")
            || p.contains("sculk") || p.contains("sponge") || p.contains("honey")
            || p.contains("bee") || p.contains("egg") || p.contains("cobweb")
            || p.contains("water") || p.contains("lava") || p.contains("snow")
            || p.contains("ice") || p.contains("gravel") || p.equals("mud")
            || p.equals("muddy_mangrove_roots")
            || (p.contains("sand") && !p.contains("sandstone"))) {
            if (p.contains("jack_o_lantern")) {
                return BlockCategory.LIGHTING;
            }
            return BlockCategory.NATURE;
        }
        if (p.contains("lantern") || p.contains("lamp") || p.contains("glowstone") || p.contains("sea_lantern")
            || p.contains("shroomlight") || p.contains("torch") || p.contains("froglight") || p.contains("candle")
            || p.contains("end_rod") || p.contains("copper_bulb") || p.contains("campfire") || p.contains("beacon")
            || p.contains("fire")) {
            return BlockCategory.LIGHTING;
        }
        if (p.contains("glass") || p.contains("door") || p.contains("trapdoor") || p.contains("fence_gate")
            || p.contains("iron_bars") || p.contains("pane") || p.contains("window") || p.contains("shutter")) {
            return BlockCategory.GLASS_DOOR;
        }
        if (p.endsWith("_stairs") || p.endsWith("_slab") || p.contains("tile") || p.contains("shingle")
            || p.contains("roof") || (p.contains("copper") && (p.contains("cut") || p.contains("grate")))) {
            return BlockCategory.ROOF;
        }
        if (p.contains("log") || p.contains("wood") || p.contains("planks") || p.contains("fence")
            || p.contains("bamboo") || p.contains("oak") || p.contains("spruce") || p.contains("birch")
            || p.contains("jungle") || p.contains("acacia") || p.contains("mangrove") || p.contains("cherry")
            || p.contains("crimson") || p.contains("warped") || p.contains("pale_oak") || p.contains("barrel")
            || p.contains("chest") || p.contains("bookshelf") || p.contains("sign")
            || p.contains("stem") || p.contains("hyphae") || p.contains("lectern")
            || p.contains("loom") || p.contains("composter") || p.contains("crafting_table")
            || p.contains("scaffolding") || p.contains("ladder")) {
            return BlockCategory.WOOD;
        }
        if (p.contains("stone") || p.contains("brick") || p.contains("cobble") || p.contains("deepslate")
            || p.contains("blackstone") || p.contains("basalt") || p.contains("granite") || p.contains("diorite")
            || p.contains("andesite") || p.contains("tuff") || p.contains("calcite") || p.contains("quartz")
            || p.contains("prismarine") || p.contains("purpur") || p.contains("terracotta") || p.contains("concrete")
            || p.contains("obsidian") || p.contains("bedrock") || p.contains("dripstone") || p.contains("amethyst")
            || p.contains("netherrack") || p.contains("magma") || p.contains("clay") || p.contains("packed_mud")
            || p.contains("ore") || p.contains("raw_") || p.contains("copper") || p.contains("iron_block")
            || p.contains("gold_block") || p.contains("diamond_block") || p.contains("emerald_block")
            || p.contains("lapis_block") || p.contains("coal_block") || p.contains("netherite_block")
            || p.contains("pillar") || p.contains("chiseled") || p.contains("polished") || p.contains("smooth")
            || p.contains("marble") || p.contains("slate") || p.contains("plaster") || p.contains("stucco")
            || p.endsWith("_wall")) {
            return BlockCategory.STONE;
        }
        return BlockCategory.ALL;
    }

    private static int fallbackSwatch(BlockCategory category) {
        return switch (category) {
            case WOOD -> 0xFF8C6740;
            case STONE -> 0xFF8A8D91;
            case ROOF -> 0xFF474952;
            case GLASS_DOOR -> 0xFFA8CFE0;
            case LIGHTING -> 0xFFE6B555;
            case NATURE -> 0xFF5A8741;
            case MODDED -> 0xFF7B6BB8;
            case ALL, RECENT -> 0xFF80868D;
        };
    }
}

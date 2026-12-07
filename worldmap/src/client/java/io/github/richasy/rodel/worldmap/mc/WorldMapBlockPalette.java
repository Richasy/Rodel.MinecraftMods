package io.github.richasy.rodel.worldmap.mc;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;

import java.util.Locale;
import java.util.Optional;

/**
 * Maps Minecraft 26.3 block IDs (plus properties and biome tints) into sculpted tabletop diorama
 * voxel colors, simplified architectural shapes, and shader material classes. Hand-tunes iconic
 * vanilla blocks for cohesive figurine clarity and falls back to {@link BuiltInRegistries#BLOCK}
 * {@link MapColor} for every other vanilla or modded block.
 */
public final class WorldMapBlockPalette {
    public record VoxelSpec(int rgb, byte shape, byte material) {
        public static final VoxelSpec AIR = new VoxelSpec(0, WorldMapMaterials.SHAPE_AIR, WorldMapMaterials.MAT_STONE);
    }

    private WorldMapBlockPalette() {}

    public static VoxelSpec resolve(String blockId, String halfOrTypeProp, String biomeId) {
        return resolve(blockId, halfOrTypeProp, biomeId, 0, 0, 0);
    }

    /**
     * Resolves a block into miniature voxel color, shape, and shader material, optionally honoring
     * live client biome tint colors ({@code BiomeColors}) for full modded biome fidelity (e.g.
     * TerraVista's 52 custom biomes) when non-zero RGB values are provided.
     */
    public static VoxelSpec resolve(
        String blockId,
        String halfOrTypeProp,
        String biomeId,
        int dynamicGrassRgb,
        int dynamicFoliageRgb,
        int dynamicWaterRgb
    ) {
        if (blockId == null || blockId.isEmpty()) {
            return VoxelSpec.AIR;
        }
        String id = blockId.toLowerCase(Locale.ROOT);
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;

        if (path.equals("air") || path.equals("cave_air") || path.equals("void_air") || path.equals("light")
            || path.equals("barrier") || path.equals("structure_void")) {
            return VoxelSpec.AIR;
        }

        // Water & bubble columns
        if (path.equals("water") || path.equals("bubble_column") || path.equals("kelp") || path.equals("kelp_plant")
            || path.equals("seagrass") || path.equals("tall_seagrass")) {
            int waterRgb = (dynamicWaterRgb & 0xFFFFFF) != 0
                ? enhanceLegoWaterTint(dynamicWaterRgb & 0xFFFFFF)
                : biomeWaterColor(biomeId);
            return new VoxelSpec(waterRgb, WorldMapMaterials.SHAPE_WATER, WorldMapMaterials.MAT_WATER);
        }

        // Underwater glowing accents & coral fans/polyps
        if (path.equals("sea_pickle")) {
            return new VoxelSpec(0xB8EA74, WorldMapMaterials.SHAPE_TORCH, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("conduit")) {
            return new VoxelSpec(0x70F0EC, WorldMapMaterials.SHAPE_TORCH, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.contains("coral") && !path.endsWith("_block")) {
            return new VoxelSpec(resolveCoralColor(path), WorldMapMaterials.SHAPE_PLANT, WorldMapMaterials.MAT_FOLIAGE);
        }

        // Lava & fire
        if (path.equals("lava") || path.equals("magma_block")) {
            return new VoxelSpec(0xF56E24, WorldMapMaterials.SHAPE_EMISSIVE_FULL, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("glow_lichen") || path.equals("cave_vines") || path.equals("cave_vines_plant")
            || path.equals("spore_blossom")) {
            int caveGlowRgb = path.contains("cave_vines") ? 0xF4B852
                : (path.equals("spore_blossom") ? 0xE67CB8 : 0x7CE6C2);
            return new VoxelSpec(caveGlowRgb, WorldMapMaterials.SHAPE_CARPET, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("sculk_shrieker") || path.equals("sculk_sensor") || path.equals("calibrated_sculk_sensor")
            || path.equals("sculk_catalyst")) {
            return new VoxelSpec(0x2CC6C8, WorldMapMaterials.SHAPE_FULL, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("sculk") || path.equals("sculk_vein")) {
            byte sculkShape = path.equals("sculk_vein") ? WorldMapMaterials.SHAPE_CARPET : WorldMapMaterials.SHAPE_FULL;
            return new VoxelSpec(0x16313E, sculkShape, WorldMapMaterials.MAT_STONE);
        }
        if (path.equals("pointed_dripstone")) {
            return new VoxelSpec(0x9E836D, WorldMapMaterials.SHAPE_POST, WorldMapMaterials.MAT_STONE);
        }
        if (path.equals("amethyst_cluster") || path.endsWith("_amethyst_bud")) {
            return new VoxelSpec(0xB87EE8, WorldMapMaterials.SHAPE_TORCH, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("fire") || path.equals("campfire")) {
            return new VoxelSpec(0xFF9A36, WorldMapMaterials.SHAPE_TORCH, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("soul_fire") || path.equals("soul_campfire") || path.equals("soul_torch")
            || path.equals("soul_wall_torch") || path.equals("soul_lantern")) {
            return new VoxelSpec(0x52DFEB, WorldMapMaterials.SHAPE_TORCH, WorldMapMaterials.MAT_EMISSIVE);
        }

        // Torches, lanterns, candles, end rods
        if (path.contains("torch") || path.contains("lantern") || path.contains("candle") || path.equals("end_rod")) {
            int col = path.contains("redstone") ? 0xE84438
                : (path.contains("copper") ? 0xFFB861 : 0xFFD266);
            return new VoxelSpec(col, WorldMapMaterials.SHAPE_TORCH, WorldMapMaterials.MAT_EMISSIVE);
        }

        // Full emissive light blocks
        if (path.equals("glowstone") || path.equals("shroomlight") || path.equals("ochre_froglight")
            || path.equals("jack_o_lantern") || path.equals("redstone_lamp")) {
            return new VoxelSpec(0xF6C45B, WorldMapMaterials.SHAPE_EMISSIVE_FULL, WorldMapMaterials.MAT_EMISSIVE);
        }
        if (path.equals("sea_lantern") || path.equals("beacon") || path.equals("pearlescent_froglight")
            || path.equals("verdant_froglight")) {
            return new VoxelSpec(0xA6ECE8, WorldMapMaterials.SHAPE_EMISSIVE_FULL, WorldMapMaterials.MAT_EMISSIVE);
        }

        // Grass block (special top/side split in DioramaMeshBuilder!)
        if (path.equals("grass_block")) {
            int grassRgb = (dynamicGrassRgb & 0xFFFFFF) != 0
                ? enhanceLegoBiomeTint(dynamicGrassRgb & 0xFFFFFF)
                : biomeGrassColor(biomeId);
            return new VoxelSpec(grassRgb, WorldMapMaterials.SHAPE_FULL, WorldMapMaterials.MAT_GRASS_EARTH);
        }
        if (path.equals("mycelium")) {
            return new VoxelSpec(0x7E6D7B, WorldMapMaterials.SHAPE_FULL, WorldMapMaterials.MAT_GRASS_EARTH);
        }
        if (path.equals("podzol")) {
            return new VoxelSpec(0x7C5832, WorldMapMaterials.SHAPE_FULL, WorldMapMaterials.MAT_GRASS_EARTH);
        }
        if (path.equals("crimson_nylium")) {
            return new VoxelSpec(0xA1303E, WorldMapMaterials.SHAPE_FULL, WorldMapMaterials.MAT_GRASS_EARTH);
        }
        if (path.equals("warped_nylium")) {
            return new VoxelSpec(0x2D9089, WorldMapMaterials.SHAPE_FULL, WorldMapMaterials.MAT_GRASS_EARTH);
        }

        // Leaves & foliage canopies
        if (path.endsWith("_leaves") || path.equals("mangrove_roots") || path.equals("moss_block")) {
            int leafRgb = resolveLeavesColor(path, biomeId, dynamicFoliageRgb);
            return new VoxelSpec(leafRgb, WorldMapMaterials.SHAPE_FOLIAGE, WorldMapMaterials.MAT_FOLIAGE);
        }

        // Snow layers, carpets, rails, pressure plates, moss carpet, petals, leaf litter
        if (path.equals("snow") || path.endsWith("_carpet") || path.endsWith("rail")
            || path.endsWith("_pressure_plate") || path.equals("pink_petals") || path.equals("wildflowers")
            || path.equals("leaf_litter") || path.equals("lily_pad")) {
            int col = path.equals("snow") ? 0xEEF4F8
                : (path.equals("pink_petals") ? 0xF3B0C8
                : (path.equals("wildflowers") ? 0xEED566
                : (path.equals("lily_pad") ? 0x4E8E42
                : resolveBaseColor(id, path, biomeId))));
            return new VoxelSpec(col, WorldMapMaterials.SHAPE_CARPET,
                path.equals("snow") ? WorldMapMaterials.MAT_STONE : WorldMapMaterials.MAT_FOLIAGE);
        }

        // Short plants, flowers, ferns, crops, saplings, bushes, mushrooms
        if (isPlantPath(path)) {
            return new VoxelSpec(resolvePlantColor(path, biomeId), WorldMapMaterials.SHAPE_PLANT, WorldMapMaterials.MAT_FOLIAGE);
        }

        // Glass blocks & panes
        if (path.contains("glass") || path.equals("ice") || path.equals("frosted_ice")) {
            int col = path.contains("ice") ? 0x9AD1F5 : resolveGlassColor(path);
            byte sh = path.endsWith("_pane") ? WorldMapMaterials.SHAPE_POST : WorldMapMaterials.SHAPE_GLASS;
            return new VoxelSpec(col, sh, WorldMapMaterials.MAT_GLASS);
        }

        // Fences, walls, iron bars, chains, ladders, signs
        if (path.equals("bamboo") || path.equals("sugar_cane")) {
            int stalkRgb = path.equals("bamboo") ? 0x67A83E : 0x76BD4E;
            return new VoxelSpec(stalkRgb, WorldMapMaterials.SHAPE_STALK, WorldMapMaterials.MAT_FOLIAGE);
        }
        if (path.endsWith("_fence") || path.endsWith("_fence_gate") || path.endsWith("_wall")
            || path.equals("iron_bars") || path.equals("chain")
            || path.equals("lightning_rod") || path.endsWith("_sign")) {
            int col = resolveBaseColor(id, path, biomeId);
            byte mat = resolveMaterial(path);
            return new VoxelSpec(col, WorldMapMaterials.SHAPE_POST, mat);
        }

        // Slabs & trapdoors & dirt path & farmland
        if (path.endsWith("_slab")) {
            byte sh = "double".equalsIgnoreCase(halfOrTypeProp)
                ? WorldMapMaterials.SHAPE_FULL
                : ("top".equalsIgnoreCase(halfOrTypeProp) ? WorldMapMaterials.SHAPE_SLAB_TOP : WorldMapMaterials.SHAPE_SLAB_BOTTOM);
            return new VoxelSpec(resolveBaseColor(id, path, biomeId), sh, resolveMaterial(path));
        }
        if (path.endsWith("_trapdoor") || path.endsWith("_bed") || path.equals("daylight_detector")) {
            byte sh = "top".equalsIgnoreCase(halfOrTypeProp)
                ? WorldMapMaterials.SHAPE_SLAB_TOP
                : WorldMapMaterials.SHAPE_SLAB_BOTTOM;
            return new VoxelSpec(resolveBaseColor(id, path, biomeId), sh, resolveMaterial(path));
        }
        if (path.endsWith("_stairs")) {
            // Sculpted stepped slab silhouette for stairs (clean and readable at miniature scale).
            byte sh = "top".equalsIgnoreCase(halfOrTypeProp)
                ? WorldMapMaterials.SHAPE_SLAB_TOP
                : WorldMapMaterials.SHAPE_FULL;
            return new VoxelSpec(resolveBaseColor(id, path, biomeId), sh, resolveMaterial(path));
        }

        // Standard full sculpted blocks
        int rgb = resolveBaseColor(id, path, biomeId);
        byte mat = resolveMaterial(path);
        return new VoxelSpec(rgb, WorldMapMaterials.SHAPE_FULL, mat);
    }

    public static int biomeGrassColor(String biomeId) {
        String b = biomeId != null ? biomeId.toLowerCase(Locale.ROOT) : "";
        if (b.contains("cherry") || b.contains("meadow")) return 0x6CC44A;
        if (b.contains("taiga") || b.contains("grove") || b.contains("snow") || b.contains("frozen") || b.contains("peaks")) return 0x599D64;
        if (b.contains("savanna") || b.contains("badlands") || b.contains("desert")) return 0xB8B44C;
        if (b.contains("swamp") || b.contains("mangrove")) return 0x608744;
        if (b.contains("jungle")) return 0x4EC436;
        if (b.contains("dark_forest") || b.contains("pale_garden")) return 0x4E8E43;
        if (b.contains("birch")) return 0x72BE4C;
        return 0x62B844;
    }

    public static int biomeWaterColor(String biomeId) {
        String b = biomeId != null ? biomeId.toLowerCase(Locale.ROOT) : "";
        if (b.contains("warm_ocean")) return 0x35D2DA;
        if (b.contains("lukewarm")) return 0x32B8E8;
        if (b.contains("swamp") || b.contains("mangrove")) return 0x4C8C7E;
        if (b.contains("cold") || b.contains("frozen")) return 0x3A84D8;
        return 0x34A6F0;
    }

    private static int resolveLeavesColor(String path, String biomeId, int dynamicFoliageRgb) {
        if (path.contains("cherry")) return 0xF0A6C4;
        if (path.contains("birch")) return 0x6FA355;
        if (path.contains("spruce")) return 0x4B7853;
        if (path.contains("pale_oak")) return 0x8F9A96;
        if (path.contains("flowering_azalea")) return 0x7EA85C;
        if (path.contains("azalea")) return 0x5D9A45;
        if (path.contains("jungle") || path.contains("mangrove")) return 0x4E9E3B;
        if (path.contains("acacia")) return 0x869E46;
        if (path.equals("moss_block")) return 0x64943F;
        if ((dynamicFoliageRgb & 0xFFFFFF) != 0) {
            return darken(enhanceLegoBiomeTint(dynamicFoliageRgb & 0xFFFFFF), 0.90f);
        }
        return darken(biomeGrassColor(biomeId), 0.86f);
    }

    private static int resolveCoralColor(String path) {
        if (path.contains("dead_")) return 0x8A8784;
        if (path.contains("tube_coral")) return 0x3A6CE0;
        if (path.contains("brain_coral")) return 0xE36DA8;
        if (path.contains("bubble_coral")) return 0xB942C8;
        if (path.contains("fire_coral")) return 0xDF424A;
        if (path.contains("horn_coral")) return 0xE8C846;
        return 0xE07A8C;
    }

    private static int enhanceLegoBiomeTint(int rgb) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        float avg = (r + g + b) / 3.0f;
        int er = Math.max(0, Math.min(255, Math.round(avg + (r - avg) * 1.06f)));
        int eg = Math.max(0, Math.min(255, Math.round(avg + (g - avg) * 1.06f)));
        int eb = Math.max(0, Math.min(255, Math.round(avg + (b - avg) * 1.06f)));
        return (er << 16) | (eg << 8) | eb;
    }

    private static int enhanceLegoWaterTint(int rgb) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int er = Math.max(0, Math.min(255, Math.round(r * 0.90f)));
        int eg = Math.max(0, Math.min(255, Math.round(g * 1.04f + 6f)));
        int eb = Math.max(0, Math.min(255, Math.round(b * 1.06f + 6f)));
        return (er << 16) | (eg << 8) | eb;
    }

    private static boolean isPlantPath(String path) {
        return path.equals("short_grass") || path.equals("tall_grass") || path.equals("fern") || path.equals("large_fern")
            || path.equals("bush") || path.equals("firefly_bush") || path.equals("dead_bush")
            || path.equals("dandelion") || path.equals("poppy") || path.equals("blue_orchid")
            || path.equals("allium") || path.equals("azure_bluet") || path.equals("oxeye_daisy")
            || path.equals("cornflower") || path.equals("lily_of_the_valley") || path.equals("sunflower")
            || path.equals("lilac") || path.equals("rose_bush") || path.equals("peony")
            || path.contains("_tulip") || path.endsWith("_sapling") || path.equals("sugar_cane")
            || path.equals("wheat") || path.equals("carrots") || path.equals("potatoes") || path.equals("beetroots")
            || path.equals("sweet_berry_bush") || path.equals("brown_mushroom") || path.equals("red_mushroom")
            || path.equals("crimson_fungus") || path.equals("warped_fungus") || path.equals("crimson_roots")
            || path.equals("warped_roots") || path.equals("cactus") || path.equals("bamboo_sapling")
            || path.equals("azalea") || path.equals("flowering_azalea") || path.equals("torchflower");
    }

    private static int resolvePlantColor(String path, String biomeId) {
        if (path.equals("dandelion") || path.equals("sunflower")) return 0xF2C944;
        if (path.equals("poppy") || path.equals("rose_bush") || path.equals("red_tulip") || path.equals("red_mushroom")) return 0xDE4D4B;
        if (path.equals("cornflower") || path.equals("blue_orchid")) return 0x528CE8;
        if (path.equals("allium") || path.equals("lilac")) return 0xC67AE2;
        if (path.equals("peony") || path.equals("pink_tulip")) return 0xEE8FB8;
        if (path.equals("orange_tulip") || path.equals("torchflower")) return 0xF0873E;
        if (path.equals("oxeye_daisy") || path.equals("azure_bluet") || path.equals("lily_of_the_valley") || path.equals("white_tulip")) return 0xECECE8;
        if (path.equals("wheat")) return 0xD8B454;
        if (path.equals("dead_bush")) return 0x8F6B46;
        if (path.equals("crimson_fungus") || path.equals("crimson_roots")) return 0xB83A4B;
        if (path.equals("warped_fungus") || path.equals("warped_roots")) return 0x38B0A6;
        return biomeGrassColor(biomeId);
    }

    private static int resolveGlassColor(String path) {
        if (path.contains("white")) return 0xE6EEF2;
        if (path.contains("light_blue") || path.contains("cyan")) return 0x7FC8E8;
        if (path.contains("blue")) return 0x5A84D6;
        if (path.contains("yellow") || path.contains("orange")) return 0xECC66B;
        if (path.contains("red") || path.contains("pink")) return 0xDC7A86;
        if (path.contains("lime") || path.contains("green")) return 0x7AC872;
        if (path.contains("purple") || path.contains("magenta")) return 0xB07AD8;
        if (path.contains("black") || path.contains("gray")) return 0x58626E;
        return 0xB4D6EA;
    }

    private static byte resolveMaterial(String path) {
        if (path.contains("gold") || path.contains("iron") || path.contains("copper") || path.contains("diamond")
            || path.contains("emerald") || path.contains("amethyst") || path.contains("netherite")
            || path.contains("anvil") || path.contains("bell") || path.contains("cauldron")) {
            return WorldMapMaterials.MAT_METAL;
        }
        if (path.contains("plank") || path.contains("log") || path.contains("wood") || path.contains("stem")
            || path.contains("hyphae") || path.contains("oak") || path.contains("spruce") || path.contains("birch")
            || path.contains("jungle") || path.contains("acacia") || path.contains("mangrove")
            || path.contains("cherry") || path.contains("bamboo") || path.contains("chest")
            || path.contains("barrel") || path.contains("bookshelf") || path.contains("crafting_table")
            || path.contains("door") || path.contains("fence") || path.contains("sign")) {
            return WorldMapMaterials.MAT_WOOD;
        }
        if (path.contains("dirt") || path.contains("mud") || path.contains("farmland") || path.contains("clay")) {
            return WorldMapMaterials.MAT_STONE;
        }
        return WorldMapMaterials.MAT_STONE;
    }

    private static int resolveBaseColor(String fullId, String path, String biomeId) {
        // Crisp, clean LEGO ABS plastic color palette (vibrant, zero muddy tones!).
        // TerraVista geological strata blocks
        if (path.equals("limestone")) return 0xCFC8B2;
        if (path.equals("weathered_limestone")) return 0xACA899;
        if (path.equals("peat")) return 0x594230;
        if (path.equals("alluvial_silt")) return 0x9B9382;

        // Underwater coral blocks & cave speleothems
        if (path.contains("coral_block")) return resolveCoralColor(path);
        if (path.equals("dripstone_block")) return 0x967D68;

        // Distinct cave ore veins (stand out clearly inside subterranean cutaways!)
        if (path.endsWith("_ore")) {
            if (path.contains("diamond")) return 0x5BE0DC;
            if (path.contains("emerald")) return 0x46CF74;
            if (path.contains("gold")) return 0xE6C34A;
            if (path.contains("redstone")) return 0xD9453E;
            if (path.contains("lapis")) return 0x3B66C4;
            if (path.contains("copper")) return 0xB87A5C;
            if (path.contains("iron")) return 0xC6A286;
            if (path.contains("coal")) return 0x444952;
        }

        if (path.equals("dirt") || path.equals("coarse_dirt") || path.equals("rooted_dirt")) return 0x9C6B43;
        if (path.equals("dirt_path") || path.equals("farmland")) return 0xB4874E;
        if (path.equals("sand") || path.contains("sandstone") && !path.contains("red")) return 0xDEC68C;
        if (path.equals("red_sand") || path.contains("red_sandstone")) return 0xD87442;
        if (path.equals("snow_block") || path.equals("powder_snow")) return 0xF4F8FC;
        if (path.equals("packed_ice") || path.equals("blue_ice")) return 0x8CD0FA;
        if (path.equals("stone") || path.equals("andesite") || path.equals("polished_andesite")) return 0x9CA4AE;
        if (path.equals("cobblestone") || path.equals("gravel")) return 0x8D949E;
        if (path.contains("mossy_")) return 0x71856A;
        if (path.contains("stone_brick")) return 0x91979D;
        if (path.equals("diorite") || path.equals("polished_diorite") || path.equals("calcite")) return 0xCFD3D6;
        if (path.equals("granite") || path.equals("polished_granite")) return 0xA87664;
        if (path.contains("deepslate") || path.contains("tuff")) return 0x585C65;
        if (path.contains("blackstone") || path.contains("basalt")) return 0x3D4048;
        if (path.contains("obsidian")) return 0x262038;
        if (path.equals("bedrock")) return 0x45474C;
        if (path.contains("quartz")) return 0xE7E1D6;
        if (path.contains("brick") && !path.contains("stone") && !path.contains("nether") && !path.contains("deepslate") && !path.contains("mud") && !path.contains("end") && !path.contains("prismarine")) {
            return 0xA75C4A;
        }
        if (path.contains("nether_brick")) return 0x46262C;
        if (path.equals("netherrack")) return 0x7B393B;
        if (path.equals("soul_sand") || path.equals("soul_soil")) return 0x5A473C;
        if (path.contains("end_stone")) return 0xDBD6A4;
        if (path.contains("purpur")) return 0xA97EB0;
        if (path.contains("prismarine")) return 0x5D9C94;

        // Copper patina spectrum
        if (path.contains("oxidized") && path.contains("copper")) return 0x52A48E;
        if (path.contains("weathered") && path.contains("copper")) return 0x6CA180;
        if (path.contains("exposed") && path.contains("copper")) return 0xA47E66;
        if (path.contains("copper")) return 0xC67352;

        // Woods (distinct warm species tones!)
        if (path.contains("spruce")) return path.contains("log") ? 0x4E3622 : 0x7A5738;
        if (path.contains("dark_oak")) return 0x4E3724;
        if (path.contains("birch")) return path.contains("log") ? 0xD6D2C9 : 0xCFB783;
        if (path.contains("cherry")) return path.contains("log") ? 0x4B323A : 0xE2B2B5;
        if (path.contains("pale_oak")) return 0xCBD0CE;
        if (path.contains("acacia")) return path.contains("log") ? 0x6E6A63 : 0xB8663F;
        if (path.contains("jungle")) return 0xA87A56;
        if (path.contains("mangrove")) return 0x823F3C;
        if (path.contains("crimson")) return 0x7D3551;
        if (path.contains("warped")) return 0x357E7B;
        if (path.contains("bamboo")) return 0xC8B259;
        if (path.contains("oak") || path.contains("chest") || path.contains("barrel") || path.contains("bookshelf") || path.contains("crafting")) {
            return path.contains("log") ? 0x6D5337 : 0xB28D58;
        }

        // Metals & precious blocks
        if (path.contains("gold")) return 0xE6BD4B;
        if (path.contains("diamond")) return 0x5FD4D0;
        if (path.contains("emerald")) return 0x42BF6C;
        if (path.contains("lapis")) return 0x3A62B5;
        if (path.contains("iron")) return 0xC8CDD2;
        if (path.contains("amethyst")) return 0x9C6EC8;

        // Fallback: query Minecraft's own block registry MapColor (covers ALL vanilla 26.3 + modded blocks!)
        Identifier rl = Identifier.tryParse(fullId);
        if (rl != null) {
            Optional<Block> opt = BuiltInRegistries.BLOCK.getOptional(rl);
            if (opt.isPresent() && opt.get() != Blocks.AIR) {
                MapColor mc = opt.get().defaultMapColor();
                if (mc != null && mc != MapColor.NONE && mc.col != 0) {
                    return liftMapColor(mc.col);
                }
            }
        }
        return 0x8C9198;
    }

    private static int liftMapColor(int rgb) {
        // Gently lift very dark raw MapColors so sculpted shading stays readable.
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * 0.96f + 12f));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * 0.96f + 12f));
        int b = Math.min(255, Math.round((rgb & 0xFF) * 0.96f + 12f));
        return (r << 16) | (g << 8) | b;
    }

    private static int darken(int rgb, float factor) {
        int r = Math.max(0, Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((rgb & 0xFF) * factor)));
        return (r << 16) | (g << 8) | b;
    }
}

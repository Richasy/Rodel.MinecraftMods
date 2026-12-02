package dev.richasy.terravista.tools;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import javax.imageio.ImageIO;

final class NaturalWorldExporter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, String> BLOCKS = new LinkedHashMap<>();

    /**
     * Canonical Phase-B understory feature ordering (appended after retained vanilla step-9 features
     * and before terravista:natural_decorations). Emitting features in this strict enum order guarantees
     * an acyclic FeatureSorter DAG across every combination of vanilla and TerraVista biomes.
     */
    private enum UnderstoryFeature {
        SHRUB_LAYER_TEMPERATE("terravista:shrub_layer_temperate"),
        SHRUB_LAYER_BOREAL("terravista:shrub_layer_boreal"),
        FLOWERS_AUTUMN_DRIFT("terravista:flowers_autumn_drift"),
        FLOWERS_ALPINE_DRIFT("terravista:flowers_alpine_drift"),
        FLOWERS_MEDITERRANEAN_DRIFT("terravista:flowers_mediterranean_drift"),
        FLOWERS_MEADOW_DRIFT("terravista:flowers_meadow_drift"),
        FLOWERS_WARM_MEADOW_DRIFT("terravista:flowers_warm_meadow_drift"),
        GROUND_WILDFLOWERS_DENSE("terravista:ground_wildflowers_dense"),
        GROUND_LEAF_LITTER_RICH("terravista:ground_leaf_litter_rich"),
        GROUND_DRY_GRASS_STEPPE("terravista:ground_dry_grass_steppe"),
        GROUND_BUSH_SCRUB("terravista:ground_bush_scrub"),
        GROUND_ESTUARY_TUSSOCKS("terravista:ground_estuary_tussocks"),
        GROUND_REED_BANKS("terravista:ground_reed_banks"),
        GROUND_LAKE_REEDS("terravista:ground_lake_reeds"),
        TUNDRA_MOSS_STONE("terravista:tundra_moss_stone"),
        TUNDRA_FROST_GRAVEL("terravista:tundra_frost_gravel");

        final String id;
        UnderstoryFeature(String id) { this.id = id; }
    }

    private record SoundAddition(String sound, double tickChance) {}

    private record ParticleEntry(String particle, double probability) {}

    private record Atmosphere(
            String musicSound,
            boolean waterMusic,
            List<SoundAddition> ambientAdditions,
            List<ParticleEntry> ambientParticles
    ) {}

    private record VegetationDelta(
            boolean stripVanillaCanopy,
            Set<String> removeVanilla,
            List<String> addVanilla
    ) {
        static final VegetationDelta NONE = new VegetationDelta(false, Set.of(), List.of());
    }

    private record BiomeSpec(
            String zhName,
            double temperature,
            double downfall,
            boolean precipitation,
            String grassColor,
            String foliageColor,
            String dryFoliageColor,
            String waterColor,
            String waterFogColor,
            String skyColor,
            String fogColor,
            double fogEndMultiplier,
            String customTreeFeature,
            boolean stripVanillaFlowers,
            List<UnderstoryFeature> understory,
            VegetationDelta delta,
            Atmosphere atmosphere
    ) {}

    private static final Map<Habitat, BiomeSpec> SPECS = new EnumMap<>(Habitat.class);

    private static SoundAddition snd(String sound, double tickChance) {
        return new SoundAddition(sound, tickChance);
    }

    private static ParticleEntry ptl(String particle, double probability) {
        return new ParticleEntry(particle, probability);
    }

    private static Atmosphere atm(String music, List<SoundAddition> sounds, List<ParticleEntry> particles) {
        return new Atmosphere(music, false, sounds, particles);
    }

    private static Atmosphere waterAtm(String music, List<SoundAddition> sounds, List<ParticleEntry> particles) {
        return new Atmosphere(music, true, sounds, particles);
    }

    private static VegetationDelta delta(boolean stripCanopy, List<String> remove, List<String> add) {
        return new VegetationDelta(stripCanopy, Set.copyOf(remove), List.copyOf(add));
    }

    private static void spec(Habitat h, String zh, double temp, double down, boolean precip,
                             String grass, String foliage, String dryFoliage,
                             String water, String waterFog, String sky, String fog, double fogMul,
                             String customTrees, boolean stripFlowers, VegetationDelta vegDelta,
                             Atmosphere atmosphere, UnderstoryFeature... under) {
        SPECS.put(h, new BiomeSpec(zh, temp, down, precip, grass, foliage, dryFoliage,
                water, waterFog, sky, fog, fogMul, customTrees, stripFlowers, List.of(under),
                vegDelta == null ? VegetationDelta.NONE : vegDelta, atmosphere));
    }

    static {
        BLOCKS.put("limestone", "石灰岩");
        BLOCKS.put("weathered_limestone", "风化石灰岩");
        BLOCKS.put("alluvial_silt", "冲积粉土");
        BLOCKS.put("peat", "泥炭土");

        // Shared gentle Overworld ambient sound palettes (all preserve minecraft:ambient.cave mood)
        var sLeaf = List.of(snd("minecraft:block.poplar_leaves.ambient", 0.0024));
        var sConifer = List.of(snd("minecraft:block.poplar_leaves.ambient", 0.0020), snd("minecraft:block.dry_grass.ambient", 0.0014));
        var sHumidForest = List.of(snd("minecraft:block.poplar_leaves.ambient", 0.0020), snd("minecraft:block.firefly_bush.idle", 0.0020));
        var sMarsh = List.of(snd("minecraft:block.firefly_bush.idle", 0.0026), snd("minecraft:block.water.ambient", 0.0018));
        var sBreeze = List.of(snd("minecraft:block.dry_grass.ambient", 0.0025));
        var sScrub = List.of(snd("minecraft:block.deadbush.idle", 0.0022), snd("minecraft:block.dry_grass.ambient", 0.0016));
        var sAridSand = List.of(snd("minecraft:block.sand.idle", 0.0026), snd("minecraft:block.deadbush.idle", 0.0014));
        var sWaterOpen = List.of(snd("minecraft:block.water.ambient", 0.0028), snd("minecraft:block.dry_grass.ambient", 0.0012));
        var sWaterHumid = List.of(snd("minecraft:block.water.ambient", 0.0028), snd("minecraft:block.firefly_bush.idle", 0.0016));
        List<ParticleEntry> noPtl = List.of();

        // --- Temperate meadows, woodlands & floristic provinces ---
        spec(Habitat.WILDFLOWER_MEADOW, "繁花草甸", 0.55, 0.80, true,
                "#7ec468", "#6eb255", "#9d8e52", "#4788b5", "#1c3d54", "#7db2ff", "#c8e0ff", 1.0,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.flower_forest", sBreeze, List.of(ptl("minecraft:spore_blossom_air", 0.0014))),
                UnderstoryFeature.FLOWERS_MEADOW_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);
        spec(Habitat.MIXED_WOODLAND, "混交林地", 0.70, 0.78, true,
                "#6fb858", "#5ea446", "#8f7b44", "#467fa8", "#1a384f", "#7aaeff", "#c3dbff", 1.0,
                "terravista:trees_mixed_woodland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.forest", sLeaf, noPtl),
                UnderstoryFeature.SHRUB_LAYER_TEMPERATE, UnderstoryFeature.GROUND_LEAF_LITTER_RICH);
        spec(Habitat.AUTUMNAL_WOODLAND, "秋色枫橡林", 0.58, 0.72, true,
                "#98a04b", "#cf7b34", "#c96a2b", "#457a9e", "#1b3648", "#88b3f5", "#d8d6e0", 0.94,
                "terravista:trees_autumnal_woodland", true, VegetationDelta.NONE,
                atm("minecraft:music.overworld.forest", sLeaf,
                        List.of(ptl("minecraft:orange_poplar_leaves", 0.0026), ptl("minecraft:red_poplar_leaves", 0.0018))),
                UnderstoryFeature.SHRUB_LAYER_TEMPERATE, UnderstoryFeature.FLOWERS_AUTUMN_DRIFT, UnderstoryFeature.GROUND_LEAF_LITTER_RICH);
        spec(Habitat.ASPEN_PARKLAND, "金叶白杨林", 0.48, 0.65, true,
                "#97bf58", "#d6b83e", "#bfa03c", "#4b8ab0", "#1c3c52", "#82b6ff", "#cfe2ff", 1.0,
                "terravista:trees_aspen_parkland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.cherry_grove", sLeaf,
                        List.of(ptl("minecraft:yellow_poplar_leaves", 0.0030))),
                UnderstoryFeature.FLOWERS_AUTUMN_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE, UnderstoryFeature.GROUND_LEAF_LITTER_RICH);
        spec(Habitat.ANCIENT_OAK_WOODLAND, "古橡密林", 0.68, 0.85, true,
                "#5ea14c", "#4b8b3c", "#7d683b", "#3e708e", "#162d3d", "#74a5f0", "#bccfe3", 0.92,
                "terravista:trees_ancient_oak_woodland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.old_growth_taiga", sLeaf,
                        List.of(ptl("minecraft:spore_blossom_air", 0.0012))),
                UnderstoryFeature.SHRUB_LAYER_TEMPERATE, UnderstoryFeature.GROUND_LEAF_LITTER_RICH);
        spec(Habitat.BIRCH_UPLANDS, "白桦高地", 0.60, 0.65, true,
                "#85be62", "#78b354", "#a38d4c", "#4a84ab", "#1c3c50", "#7fb3ff", "#c8dfff", 1.0,
                "terravista:trees_birch_uplands", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.forest", sLeaf, noPtl),
                UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);
        spec(Habitat.FLOODPLAIN_WOODLAND, "河漫滩林地", 0.72, 0.85, true,
                "#6ab55a", "#56a047", "#877643", "#43879c", "#183942", "#7bb0ff", "#c4dcf5", 0.95,
                "terravista:trees_floodplain_woodland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.forest", sHumidForest, noPtl),
                UnderstoryFeature.SHRUB_LAYER_TEMPERATE);
        spec(Habitat.VALLEY_MEADOW, "河谷草甸", 0.75, 0.68, true,
                "#7cc45e", "#6ab24d", "#9f8e4d", "#4885b0", "#1c3b52", "#7cb2ff", "#c6dfff", 1.0,
                "terravista:trees_valley_meadow", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.meadow", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_MEADOW_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);
        spec(Habitat.CLOVER_PRAIRIE, "三叶草大草原", 0.72, 0.55, true,
                "#8ec25b", "#78ad49", "#ad9a52", "#4c87ad", "#1d3d52", "#82b7ff", "#cde2ff", 1.0,
                "terravista:trees_clover_prairie", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.meadow", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_MEADOW_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);

        // --- Coastal & maritime belt ---
        spec(Habitat.COASTAL_HEATH, "滨海石南荒原", 0.58, 0.55, true,
                "#8ea85c", "#76914b", "#a68a52", "#3f7ea3", "#18384a", "#85b5f2", "#c8daeb", 0.94,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.meadow", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_MEDITERRANEAN_DRIFT, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.ROCKY_TIDEPOOLS, "岩岸潮池", 0.55, 0.65, true,
                "#799e63", "#648a52", "#8c8256", "#3785a1", "#153d4c", "#7db1eb", "#c2d8eb", 0.94,
                null, false,
                delta(false, List.of("minecraft:patch_pumpkin", "minecraft:patch_firefly_bush_near_water"),
                        List.of("minecraft:seagrass_cold", "minecraft:sea_pickle")),
                atm("minecraft:music.overworld.stony_peaks", sWaterOpen, noPtl),
                UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.COASTAL_PINE_DUNES, "海滨松林沙丘", 0.45, 0.62, true,
                "#7ea664", "#558250", "#9c8754", "#3d7fa6", "#16384d", "#80b4f2", "#c9dced", 0.95,
                "terravista:trees_coastal_pine_dunes", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.grove", sConifer, noPtl),
                UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.COASTAL_RAINFOREST, "温带海岸雨林", 0.48, 0.95, true,
                "#4c9652", "#3b8042", "#6e653a", "#357587", "#122e38", "#7da8cc", "#b6cdd9", 0.76,
                "terravista:trees_coastal_rainforest", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.old_growth_taiga", sHumidForest,
                        List.of(ptl("minecraft:spore_blossom_air", 0.0018))),
                UnderstoryFeature.SHRUB_LAYER_BOREAL);
        spec(Habitat.ESTUARY_MARSH, "河口湿地", 0.68, 0.90, true,
                "#6e9453", "#5c8044", "#827345", "#4c7d74", "#1b332f", "#83aec9", "#bdd1d9", 0.85,
                "terravista:trees_estuary_marsh", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.swamp", sMarsh, noPtl),
                UnderstoryFeature.GROUND_ESTUARY_TUSSOCKS);

        // --- Specialized wetlands & oases ---
        spec(Habitat.REED_MARSH, "芦岸湿地", 0.78, 0.90, true,
                "#648c4d", "#567d41", "#7e683b", "#4e7a69", "#1d2e26", "#7faae0", "#bdd4e3", 0.88,
                "terravista:trees_reed_marsh", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.swamp", sMarsh, noPtl),
                UnderstoryFeature.GROUND_REED_BANKS);
        spec(Habitat.PEAT_BOG, "泥炭沼泽", 0.35, 0.92, true,
                "#6e7a48", "#57663c", "#735a38", "#485947", "#1b211a", "#7b93ab", "#a8b5bd", 0.70,
                "terravista:trees_peat_bog", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.swamp", sMarsh, List.of(ptl("minecraft:white_ash", 0.0018))),
                UnderstoryFeature.SHRUB_LAYER_BOREAL);
        spec(Habitat.FEN_MEADOW, "草本沼泽甸", 0.62, 0.88, true,
                "#74a85b", "#60944b", "#8a7a47", "#488682", "#193635", "#7eb0eb", "#c0d9e8", 0.90,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.lush_caves", sMarsh, noPtl),
                UnderstoryFeature.FLOWERS_MEADOW_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);
        spec(Habitat.CANYON_OASIS, "峡谷绿洲", 0.92, 0.85, true,
                "#4eb84b", "#3aa33a", "#8a7d42", "#2fa39c", "#124744", "#70b8ff", "#c7e6f5", 0.90,
                "terravista:trees_canyon_oasis", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.lush_caves", sHumidForest,
                        List.of(ptl("minecraft:spore_blossom_air", 0.0018))));

        // --- Warm, Mediterranean, rain-shadow & rainforest belt ---
        spec(Habitat.MEDITERRANEAN_CHAPARRAL, "地中海灌丛", 0.95, 0.25, true,
                "#a1a658", "#7d8c45", "#b59654", "#3d8fb8", "#163d52", "#6eaef7", "#d9e4f0", 1.0,
                "terravista:trees_chaparral", true, VegetationDelta.NONE,
                atm("minecraft:music.overworld.desert", sScrub, noPtl),
                UnderstoryFeature.FLOWERS_MEDITERRANEAN_DRIFT, UnderstoryFeature.GROUND_DRY_GRASS_STEPPE, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.CYPRESS_HILLS, "柏树暖丘", 0.88, 0.42, true,
                "#98b555", "#5a8240", "#ad914b", "#408cb5", "#173c52", "#70b0fa", "#d4e3f5", 1.0,
                "terravista:trees_cypress_hills", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.meadow", sLeaf, noPtl),
                UnderstoryFeature.FLOWERS_MEDITERRANEAN_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);
        spec(Habitat.DRY_SCRUBLAND, "旱生灌木原", 1.15, 0.12, false,
                "#b3ab59", "#959445", "#bd9c58", "#4f969c", "#1e3d40", "#76b2f5", "#e0e3d5", 0.94,
                "terravista:trees_dry_scrubland", false,
                delta(false, List.of("minecraft:patch_firefly_bush_near_water"), List.of("minecraft:patch_dead_bush")),
                atm("minecraft:music.overworld.badlands", sScrub, List.of(ptl("minecraft:white_ash", 0.0012))),
                UnderstoryFeature.GROUND_DRY_GRASS_STEPPE, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.GOLDEN_SAVANNA, "金色稀树草原", 1.25, 0.08, false,
                "#bfb356", "#a69e42", "#c4a052", "#4d949e", "#1c3b40", "#73aff5", "#e3e1cf", 1.0,
                "terravista:trees_golden_savanna", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.desert", sScrub, noPtl),
                UnderstoryFeature.GROUND_DRY_GRASS_STEPPE);
        spec(Habitat.SEMIARID_STEPPE, "半干旱草原", 0.92, 0.18, true,
                "#aba85e", "#8f9149", "#b59b5c", "#508da1", "#1e3a42", "#7cb3f2", "#dce0d8", 1.0,
                null, true,
                delta(false, List.of("minecraft:patch_firefly_bush_near_water"), List.of()),
                atm("minecraft:music.overworld.badlands", sScrub, noPtl),
                UnderstoryFeature.GROUND_DRY_GRASS_STEPPE, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.WARM_MEADOW, "暖地草甸", 0.95, 0.72, true,
                "#7bc950", "#65b53e", "#9e9045", "#3d94a8", "#163f4a", "#72b3ff", "#cbe3ff", 1.0,
                "terravista:trees_warm_meadow", true,
                delta(false, List.of(), List.of("minecraft:patch_sunflower")),
                atm("minecraft:music.overworld.flower_forest", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_WARM_MEADOW_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE, UnderstoryFeature.GROUND_DRY_GRASS_STEPPE);
        spec(Habitat.BLOOMING_DESERT, "繁花荒漠", 1.65, 0.04, false,
                "#b8ad54", "#9e9642", "#c79e54", "#499da3", "#1a4145", "#6eb2f7", "#ebdec7", 0.90,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.desert", sAridSand, List.of(ptl("minecraft:white_ash", 0.0016))),
                UnderstoryFeature.FLOWERS_AUTUMN_DRIFT, UnderstoryFeature.GROUND_DRY_GRASS_STEPPE);
        spec(Habitat.TROPICAL_WOODLAND, "热带疏林", 0.95, 0.80, true,
                "#5ec447", "#48b036", "#8c823e", "#349494", "#134040", "#70b5ff", "#c7e6f5", 0.95,
                "terravista:trees_tropical_woodland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.sparse_jungle", sHumidForest, noPtl));
        spec(Habitat.MONSOON_FOREST, "季雨林", 0.95, 0.92, true,
                "#4ab840", "#36a32e", "#7a7538", "#2f8c8a", "#113b3a", "#6db0f7", "#bfe0eb", 0.88,
                "terravista:trees_monsoon_forest", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.bamboo_jungle", sHumidForest,
                        List.of(ptl("minecraft:spore_blossom_air", 0.0016))));
        spec(Habitat.LUSH_RAINFOREST, "苍翠热带雨林", 0.96, 1.00, true,
                "#3dad3b", "#299928", "#6b6932", "#298582", "#0f3836", "#6da8eb", "#b3d6d9", 0.80,
                "terravista:trees_lush_rainforest", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.jungle", sHumidForest,
                        List.of(ptl("minecraft:spore_blossom_air", 0.0024))));

        // --- Tablelands, canyons & rock highlands ---
        spec(Habitat.KARST_TABLELAND, "喀斯特桌山台地", 0.52, 0.58, true,
                "#7eb868", "#659c52", "#968a56", "#4289ab", "#183c4f", "#7ab2fa", "#cbe0f5", 1.0,
                "terravista:trees_karst_tableland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.stony_peaks", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_ALPINE_DRIFT, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.PAINTED_MESA, "彩岩方山台地", 1.35, 0.05, false,
                "#a89452", "#8e8042", "#b88248", "#4f8d96", "#1f3b40", "#75aef0", "#e6d2bf", 0.92,
                "terravista:trees_painted_mesa", false,
                delta(false, List.of("minecraft:patch_firefly_bush_near_water"), List.of()),
                atm("minecraft:music.overworld.badlands", sAridSand, List.of(ptl("minecraft:ash", 0.0018))),
                UnderstoryFeature.GROUND_DRY_GRASS_STEPPE, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.HIGHLAND_STEPPE_PLATEAU, "高原草原台地", 0.45, 0.25, true,
                "#99a35d", "#7d8a4b", "#a89256", "#4b829e", "#1d3847", "#80b2ed", "#d4dee6", 1.0,
                "terravista:trees_highland_steppe", false,
                delta(false, List.of("minecraft:flower_warm", "minecraft:patch_firefly_bush_near_water"), List.of()),
                atm("minecraft:music.overworld.stony_peaks", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_ALPINE_DRIFT, UnderstoryFeature.GROUND_DRY_GRASS_STEPPE, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.GORGE_SLOPES, "深切峡谷岩坡", 0.55, 0.45, true,
                "#7ca65d", "#638c49", "#948451", "#3a879e", "#163b47", "#7cb0f0", "#c9dbeb", 1.0,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.jagged_peaks", sBreeze, noPtl),
                UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.LIMESTONE_HILLS, "石灰岩丘陵", 0.48, 0.45, true,
                "#85b067", "#6b9651", "#998c57", "#4387ab", "#193c4f", "#7db1f5", "#cce0f2", 1.0,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.stony_peaks", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_ALPINE_DRIFT);
        spec(Habitat.ROCKY_UPLANDS, "岩质高地", 0.22, 0.35, true,
                "#7c996b", "#648056", "#8c825c", "#40779c", "#183347", "#82aef0", "#cbd9eb", 0.96,
                null, false,
                delta(false, List.of("minecraft:patch_firefly_bush_near_water"), List.of()),
                atm("minecraft:music.overworld.jagged_peaks", sBreeze, noPtl));

        // --- Boreal, alpine & polar belt ---
        spec(Habitat.PINE_FOOTHILLS, "松林山麓", 0.30, 0.72, true,
                "#6b9e63", "#52824c", "#85744a", "#3f769c", "#173145", "#7da9eb", "#c4d8ed", 0.96,
                "terravista:trees_pine_foothills", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.old_growth_taiga", sConifer, noPtl),
                UnderstoryFeature.SHRUB_LAYER_BOREAL);
        spec(Habitat.MISTY_WOODLAND, "雾润针叶林", 0.28, 0.90, true,
                "#5b915f", "#457849", "#736946", "#3b6e87", "#142c38", "#83a6c9", "#b5cad6", 0.78,
                "terravista:trees_misty_woodland", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.old_growth_taiga", sConifer,
                        List.of(ptl("minecraft:spore_blossom_air", 0.0015))),
                UnderstoryFeature.SHRUB_LAYER_BOREAL);
        spec(Habitat.LARCH_TAIGA, "金叶落叶松林", 0.22, 0.58, true,
                "#8fa154", "#cf9f38", "#ba8434", "#40789e", "#173247", "#84b0f0", "#cedced", 0.96,
                "terravista:trees_larch_taiga", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.grove", sConifer,
                        List.of(ptl("minecraft:yellow_poplar_leaves", 0.0022), ptl("minecraft:orange_poplar_leaves", 0.0010))),
                UnderstoryFeature.FLOWERS_AUTUMN_DRIFT, UnderstoryFeature.GROUND_LEAF_LITTER_RICH);
        spec(Habitat.ALPINE_MEADOW, "高山花甸", 0.28, 0.75, true,
                "#6ebf72", "#58a65c", "#8f8a54", "#3b87b0", "#163b52", "#79b0ff", "#cce3ff", 1.0,
                null, false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.meadow", sBreeze, noPtl),
                UnderstoryFeature.FLOWERS_ALPINE_DRIFT, UnderstoryFeature.GROUND_WILDFLOWERS_DENSE);
        spec(Habitat.SUBALPINE_HEATH, "亚高山矮松荒原", 0.15, 0.55, true,
                "#859960", "#667d4c", "#967a4e", "#3e7699", "#173145", "#83aef0", "#cbdced", 0.92,
                "terravista:trees_subalpine_heath", false, VegetationDelta.NONE,
                atm("minecraft:music.overworld.snowy_slopes", sBreeze, List.of(ptl("minecraft:snowflake", 0.0014))),
                UnderstoryFeature.FLOWERS_ALPINE_DRIFT, UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.SNOWY_PINE_WOODS, "雪覆松林", -0.45, 0.55, true,
                "#6e997e", "#557d64", "#7e785c", "#3a6894", "#152a40", "#89b0e8", "#d1e0f2", 0.88,
                "terravista:trees_snowy_pine_woods", false,
                delta(false, List.of("minecraft:patch_sugar_cane", "minecraft:patch_firefly_bush_near_water"), List.of()),
                atm("minecraft:music.overworld.grove", sConifer, List.of(ptl("minecraft:snowflake", 0.0025))));
        spec(Habitat.SNOWY_CLEARING, "雪地林隙", -0.50, 0.50, true,
                "#7aa38a", "#608870", "#878266", "#3d6d99", "#162d42", "#8cb3eb", "#d6e4f5", 0.92,
                "terravista:trees_snowy_clearing", false,
                delta(false, List.of("minecraft:patch_firefly_bush_near_water"), List.of("minecraft:patch_berry_rare")),
                atm("minecraft:music.overworld.snowy_slopes", sBreeze, List.of(ptl("minecraft:snowflake", 0.0022))));
        spec(Habitat.GLACIAL_TUNDRA, "冰原冻土", -0.60, 0.42, true,
                "#7d9685", "#657d6e", "#877c64", "#39628a", "#14273b", "#8eaed9", "#ccd9e8", 0.82,
                null, true,
                delta(true, List.of("minecraft:patch_pumpkin", "minecraft:patch_sugar_cane",
                        "minecraft:patch_firefly_bush_near_water"), List.of()),
                atm("minecraft:music.overworld.frozen_peaks", sBreeze, List.of(ptl("minecraft:snowflake", 0.0040))),
                UnderstoryFeature.TUNDRA_MOSS_STONE, UnderstoryFeature.TUNDRA_FROST_GRAVEL);

        // --- Water bodies (every water biome has a unique riparian/aquatic profile) ---
        spec(Habitat.COLD_RIVER, "寒地河流", -0.50, 0.70, true,
                "#6f9c82", "#58826b", "#857d5c", "#3f6ea3", "#142942", "#88b0eb", "#cfe0f2", 1.0,
                "terravista:trees_cold_bank", false,
                delta(false, List.of("minecraft:patch_pumpkin", "minecraft:patch_sugar_cane",
                        "minecraft:patch_firefly_bush_near_water"), List.of("minecraft:seagrass_cold")),
                waterAtm("minecraft:music.overworld.frozen_peaks", sWaterOpen, List.of(ptl("minecraft:snowflake", 0.0016))));
        spec(Habitat.TEMPERATE_RIVER, "温带河流", 0.55, 0.70, true,
                "#76bd62", "#62a84f", "#94864c", "#4481ad", "#18384f", "#7bb0ff", "#c6dfff", 1.0,
                "terravista:trees_temperate_bank", false, VegetationDelta.NONE,
                waterAtm("minecraft:music.game", sWaterOpen, noPtl));
        spec(Habitat.WARM_RIVER, "暖地河流", 1.15, 0.18, true,
                "#a3b058", "#8a9944", "#b09652", "#479a9c", "#193e40", "#75b2f7", "#d8e6ed", 1.0,
                "terravista:trees_warm_bank", false,
                delta(false, List.of("minecraft:patch_bush"), List.of("minecraft:patch_dry_grass_badlands")),
                waterAtm("minecraft:music.overworld.desert", sWaterOpen, noPtl));
        spec(Habitat.TROPICAL_RIVER, "热带河流", 0.95, 0.90, true,
                "#52bd48", "#3ea636", "#827c3b", "#319188", "#113d39", "#70b5ff", "#c4e4f0", 1.0,
                "terravista:trees_tropical_bank", false,
                delta(false, List.of(), List.of("minecraft:bamboo_light", "minecraft:vines")),
                waterAtm("minecraft:music.overworld.sparse_jungle", sWaterHumid, noPtl));
        spec(Habitat.CANYON_RIVER, "峡谷碧河", 0.72, 0.45, true,
                "#7cb35f", "#669c4c", "#96854d", "#2e969e", "#113f45", "#74b3fa", "#c8e3f2", 1.0,
                null, false,
                delta(true, List.of("minecraft:patch_bush", "minecraft:patch_pumpkin"),
                        List.of("minecraft:patch_dry_grass_badlands")),
                waterAtm("minecraft:music.overworld.badlands", sWaterOpen, noPtl),
                UnderstoryFeature.GROUND_BUSH_SCRUB);
        spec(Habitat.COLD_LAKE, "寒地湖泊", -0.50, 0.70, true,
                "#6f9c82", "#58826b", "#857d5c", "#3b679c", "#13263d", "#88b0eb", "#cfe0f2", 1.0,
                "terravista:trees_cold_bank", false,
                delta(false, List.of("minecraft:patch_pumpkin", "minecraft:patch_sugar_cane",
                        "minecraft:patch_firefly_bush_near_water"),
                        List.of("minecraft:seagrass_cold", "minecraft:kelp_cold")),
                waterAtm("minecraft:music.overworld.frozen_peaks", sWaterOpen, List.of(ptl("minecraft:snowflake", 0.0016))));
        spec(Habitat.CLEARWATER_LAKE, "清水湖泊", 0.55, 0.70, true,
                "#76bd62", "#62a84f", "#94864c", "#3c7fa8", "#15364d", "#7bb0ff", "#c6dfff", 1.0,
                "terravista:trees_temperate_bank", false,
                delta(false, List.of("minecraft:seagrass_river"),
                        List.of("minecraft:patch_waterlily", "minecraft:seagrass_normal")),
                waterAtm("minecraft:music.game", sWaterOpen, noPtl),
                UnderstoryFeature.GROUND_LAKE_REEDS);
        spec(Habitat.WARM_LAKE, "暖地湖泊", 1.15, 0.18, true,
                "#a3b058", "#8a9944", "#b09652", "#43999c", "#183d40", "#75b2f7", "#d8e6ed", 1.0,
                "terravista:trees_warm_bank", false,
                delta(false, List.of("minecraft:seagrass_river"),
                        List.of("minecraft:patch_dry_grass_badlands", "minecraft:patch_waterlily",
                                "minecraft:seagrass_warm", "minecraft:kelp_warm")),
                waterAtm("minecraft:music.overworld.desert", sWaterHumid, noPtl));
        spec(Habitat.TROPICAL_LAKE, "热带湖泊", 0.95, 0.90, true,
                "#52bd48", "#3ea636", "#827c3b", "#2c8f88", "#103b38", "#70b5ff", "#c4e4f0", 1.0,
                "terravista:trees_tropical_bank", false,
                delta(false, List.of("minecraft:seagrass_river"),
                        List.of("minecraft:bamboo_light", "minecraft:patch_waterlily", "minecraft:vines",
                                "minecraft:seagrass_warm", "minecraft:sea_pickle")),
                waterAtm("minecraft:music.overworld.sparse_jungle", sWaterHumid, noPtl));
        spec(Habitat.GLACIAL_TARN, "冰川碧潭", 0.05, 0.65, true,
                "#6fb57d", "#599c66", "#8a8658", "#2fa1ba", "#114452", "#7ab5ff", "#cde6fa", 0.95,
                null, false,
                delta(true, List.of("minecraft:patch_bush", "minecraft:patch_pumpkin", "minecraft:patch_sugar_cane",
                        "minecraft:patch_firefly_bush_near_water", "minecraft:seagrass_river"),
                        List.of("minecraft:seagrass_cold")),
                waterAtm("minecraft:music.overworld.snowy_slopes", sWaterOpen, List.of(ptl("minecraft:snowflake", 0.0022))),
                UnderstoryFeature.FLOWERS_ALPINE_DRIFT, UnderstoryFeature.TUNDRA_MOSS_STONE);
    }

    static void export(Path root) throws IOException {
        if (SPECS.size() != Habitat.values().length) {
            throw new IllegalStateException("Every Habitat must define a BiomeSpec: expected "
                    + Habitat.values().length + " got " + SPECS.size());
        }
        Map<String, Integer> step9Ranks = loadVanillaStep9Ranks();
        exportCustomFeatures(root);
        var en = readLanguage(root, "en_us");
        var zh = readLanguage(root, "zh_cn");
        for (var habitat : Habitat.values()) {
            var spec = SPECS.get(habitat);
            var biome = FullWorldSettings.vanilla("worldgen/biome/" + habitat.base());
            biome.addProperty("temperature", spec.temperature());
            biome.addProperty("downfall", spec.downfall());
            biome.addProperty("has_precipitation", spec.precipitation());

            var effects = biome.getAsJsonObject("effects");
            effects.remove("grass_color_modifier");
            effects.addProperty("grass_color", spec.grassColor());
            effects.addProperty("foliage_color", spec.foliageColor());
            effects.addProperty("dry_foliage_color", spec.dryFoliageColor());
            effects.addProperty("water_color", spec.waterColor());

            var attrs = biome.has("attributes") ? biome.getAsJsonObject("attributes") : new JsonObject();
            biome.add("attributes", attrs);
            attrs.addProperty("minecraft:visual/sky_color", spec.skyColor());
            attrs.addProperty("minecraft:visual/fog_color", spec.fogColor());
            attrs.addProperty("minecraft:visual/water_fog_color", spec.waterFogColor());
            if (spec.fogEndMultiplier() < 0.999) {
                var mul = new JsonObject();
                mul.addProperty("argument", spec.fogEndMultiplier());
                mul.addProperty("modifier", "multiply");
                attrs.add("minecraft:visual/fog_end_distance", mul);
            } else {
                attrs.remove("minecraft:visual/fog_end_distance");
            }

            applyAtmosphere(attrs, spec.atmosphere());
            applyMobSpawns(attrs, habitat);
            applyVegetationLayers(biome, spec, step9Ranks);
            write(root.resolve("data\\terravista\\worldgen\\biome\\" + habitat.id() + ".json"), biome);
            en.addProperty("biome.terravista." + habitat.id(), title(habitat.id()));
            zh.addProperty("biome.terravista." + habitat.id(), spec.zhName());
        }
        write(root.resolve("data\\terravista\\worldgen\\feature\\natural_decorations.json"),
                GSON.fromJson("{\"type\":\"terravista:natural_decorations\",\"config\":{}}", JsonObject.class));
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\natural_decorations.json"),
                GSON.fromJson("{\"feature\":\"terravista:natural_decorations\",\"placement\":[]}", JsonObject.class));
        write(root.resolve("data\\terravista\\worldgen\\feature\\cave_mouth.json"),
                GSON.fromJson("{\"type\":\"terravista:cave_mouth\",\"config\":{}}", JsonObject.class));
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\cave_mouth.json"),
                GSON.fromJson("{\"feature\":\"terravista:cave_mouth\",\"placement\":[]}", JsonObject.class));
        en.addProperty("terravista.upstream.gui.slider.entranceVersion", "Cave entrance generation version");
        zh.addProperty("terravista.upstream.gui.slider.entranceVersion", "洞口生成版本");
        en.addProperty("terravista.upstream.gui.slider.architectureVersion", "Underground architecture version");
        zh.addProperty("terravista.upstream.gui.slider.architectureVersion", "地下建筑生成版本");
        en.addProperty("generator.terravista.survival_island", "Perfect World: Survival Island");
        zh.addProperty("generator.terravista.survival_island", "完美世界：孤岛开局");
        en.addProperty("terravista.upstream.gui.button.startingIsland", "Starting landscape");
        zh.addProperty("terravista.upstream.gui.button.startingIsland", "开局地形");
        en.addProperty("terravista.upstream.gui.button.islandLayout","Island layout");
        zh.addProperty("terravista.upstream.gui.button.islandLayout","岛屿布局");
        en.addProperty("terravista.upstream.gui.button.startingIslandSize","Home island size");
        zh.addProperty("terravista.upstream.gui.button.startingIslandSize","主岛大小");
        en.addProperty("terravista.upstream.gui.button.islandLayout.tooltip","A single home island or a local group of 3–5 islands separated by sailing water. Distant continents are unchanged.");
        zh.addProperty("terravista.upstream.gui.button.islandLayout.tooltip","选独岛，或由 3–5 座岛组成的近海群岛。各岛之间可以行船，不改变远方大陆。");
        for(String[] choice:new String[][]{{"islandlayout.single","Single island","独岛"},{"islandlayout.archipelago","Archipelago","群岛"},
                {"islandsize.small","Small","小"},{"islandsize.medium","Medium","中"},{"islandsize.large","Large","大"}}){
            en.addProperty("terravista.editor.enum."+choice[0],choice[1]);
            zh.addProperty("terravista.editor.enum."+choice[0],choice[2]);
        }
        en.addProperty("terravista.upstream.gui.slider.shorelineVersion", "Lake shoreline generation version");
        zh.addProperty("terravista.upstream.gui.slider.shorelineVersion", "湖岸生成版本");
        en.addProperty("terravista.editor.start.mainland", "Normal world");
        zh.addProperty("terravista.editor.start.mainland", "常规大陆");
        en.addProperty("terravista.editor.start.island", "Survival island");
        zh.addProperty("terravista.editor.start.island", "孤岛生存");
        en.addProperty("terravista.upstream.gui.button.startingIsland.tooltip", "Start on a seed-shaped island surrounded by open water. This controls first spawn, not beds or the world beyond the island.");
        zh.addProperty("terravista.upstream.gui.button.startingIsland.tooltip", "出生在由种子塑形、四面环海的岛上。只接管初始出生，不移动床或改造远方大陆。");
        en.addProperty("terravista.upstream.gui.slider.ecotoneVersion", "Landscape mosaic version");
        zh.addProperty("terravista.upstream.gui.slider.ecotoneVersion", "景观镶嵌版本");
        en.addProperty("terravista.upstream.gui.slider.wonderVersion", "Geological wonders version");
        zh.addProperty("terravista.upstream.gui.slider.wonderVersion", "地质奇观生成版本");
        int blockIndex = 0;
        for (var entry : BLOCKS.entrySet()) {
            String name = entry.getKey(), model = "terravista:block/" + name;
            write(root.resolve("assets\\terravista\\blockstates\\" + name + ".json"),
                    GSON.fromJson("{\"variants\":{\"\":{\"model\":\"" + model + "\"}}}", JsonObject.class));
            write(root.resolve("assets\\terravista\\models\\block\\" + name + ".json"),
                    GSON.fromJson("{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"" + model + "\"}}", JsonObject.class));
            write(root.resolve("assets\\terravista\\items\\" + name + ".json"),
                    GSON.fromJson("{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model + "\"}}", JsonObject.class));
            write(root.resolve("data\\terravista\\loot_table\\blocks\\" + name + ".json"), GSON.fromJson(
                    "{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"terravista:"
                            + name + "\"}],\"conditions\":[{\"condition\":\"minecraft:survives_explosion\"}]}]}", JsonObject.class));
            texture(root.resolve("assets\\terravista\\textures\\block\\" + name + ".png"), blockIndex++);
            en.addProperty("block.terravista." + name, title(name));
            zh.addProperty("block.terravista." + name, entry.getValue());
        }
        en.addProperty("terravista.editor.ecosystem_marker", "Saved ecosystem generation version; not a world mode.");
        zh.addProperty("terravista.editor.ecosystem_marker", "随完整预设保存的生态生成版本，不是另一种世界模式。");
        en.addProperty("terravista.upstream.gui.slider.ecosystemVersion", "Ecosystem generation version");
        zh.addProperty("terravista.upstream.gui.slider.ecosystemVersion", "生态生成版本");
        en.addProperty("terravista.upstream.gui.slider.morphologyVersion", "River morphology version");
        zh.addProperty("terravista.upstream.gui.slider.morphologyVersion", "河段形态版本");
        write(root.resolve("assets\\terravista\\lang\\en_us.json"), en);
        write(root.resolve("assets\\terravista\\lang\\zh_cn.json"), zh);
        blockTag(root, "mineable/pickaxe", "limestone", "weathered_limestone");
        blockTag(root, "mineable/shovel", "alluvial_silt", "peat");
        blockTag(root, "dirt", "alluvial_silt", "peat");
        // Carbonate replaces otherwise minable stone. Its mined item must still work at the cobblestone tier.
        var toolStone = new JsonArray();
        toolStone.add("terravista:limestone");
        toolStone.add("terravista:weathered_limestone");
        for (String material : List.of("stone_tool_materials", "stone_crafting_materials")) {
            write(root.resolve("data\\minecraft\\tags\\item\\" + material + ".json"), tag(toolStone));
        }
        for (String tag : List.of("base_stone_overworld", "stone_ore_replaceables", "overworld_carver_replaceables")) {
            blockTag(root, tag, "limestone", "weathered_limestone");
        }
        biomeTags(root);
    }

    private static Map<String, Integer> loadVanillaStep9Ranks() throws IOException {
        String prefix = "data/minecraft/worldgen/biome/";
        Map<String, Set<String>> edges = new HashMap<>();
        Set<String> nodes = new LinkedHashSet<>();
        var connection = (JarURLConnection) FullWorldSettings.class
                .getResource("/data/minecraft/worldgen/biome/forest.json").openConnection();
        connection.setUseCaches(false);
        try (var jar = connection.getJarFile()) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().startsWith(prefix) || !entry.getName().endsWith(".json")) continue;
                JsonObject biome;
                try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                    biome = GSON.fromJson(reader, JsonObject.class);
                }
                var features = biome.getAsJsonArray("features");
                if (features == null || features.size() <= 9) continue;
                var step9 = features.get(9).getAsJsonArray();
                String prev = null;
                for (JsonElement el : step9) {
                    String cur = el.getAsString();
                    nodes.add(cur);
                    edges.computeIfAbsent(cur, k -> new LinkedHashSet<>());
                    if (prev != null && !prev.equals(cur)) {
                        edges.computeIfAbsent(prev, k -> new LinkedHashSet<>()).add(cur);
                    }
                    prev = cur;
                }
            }
        }
        Map<String, Integer> indeg = new HashMap<>();
        for (String n : nodes) indeg.put(n, 0);
        for (var e : edges.entrySet()) {
            for (String dst : e.getValue()) indeg.merge(dst, 1, Integer::sum);
        }
        var queue = new PriorityQueue<String>();
        for (var e : indeg.entrySet()) {
            if (e.getValue() == 0) queue.add(e.getKey());
        }
        Map<String, Integer> ranks = new LinkedHashMap<>();
        int rank = 0;
        while (!queue.isEmpty()) {
            String u = queue.poll();
            ranks.put(u, rank++);
            for (String v : edges.getOrDefault(u, Set.of())) {
                int rem = indeg.merge(v, -1, Integer::sum);
                if (rem == 0) queue.add(v);
            }
        }
        if (ranks.size() != nodes.size()) {
            throw new IllegalStateException("Vanilla step-9 feature graph contains a cycle: resolved "
                    + ranks.size() + " of " + nodes.size());
        }
        return ranks;
    }

    private static void applyAtmosphere(JsonObject attrs, Atmosphere atm) {
        if (atm == null) throw new IllegalStateException("Every biome must define an Atmosphere");

        // 1. Background music
        var music = new JsonObject();
        if (atm.waterMusic()) {
            music.add("creative", musicTrack("minecraft:music.creative"));
            music.add("default", musicTrack(atm.musicSound()));
            music.add("underwater", musicTrack("minecraft:music.under_water"));
        } else {
            music.add("default", musicTrack(atm.musicSound()));
        }
        attrs.add("minecraft:audio/background_music", music);

        // 2. Ambient sounds (ALWAYS include minecraft:ambient.cave mood so underground mood is preserved)
        var ambient = new JsonObject();
        var mood = new JsonObject();
        mood.addProperty("block_search_extent", 8);
        mood.addProperty("offset", 2.0);
        mood.addProperty("sound", "minecraft:ambient.cave");
        mood.addProperty("tick_delay", 6000);
        ambient.add("mood", mood);
        if (!atm.ambientAdditions().isEmpty()) {
            if (atm.ambientAdditions().size() == 1) {
                var a = atm.ambientAdditions().get(0);
                var obj = new JsonObject();
                obj.addProperty("sound", a.sound());
                obj.addProperty("tick_chance", a.tickChance());
                ambient.add("additions", obj);
            } else {
                var arr = new JsonArray();
                for (var a : atm.ambientAdditions()) {
                    var obj = new JsonObject();
                    obj.addProperty("sound", a.sound());
                    obj.addProperty("tick_chance", a.tickChance());
                    arr.add(obj);
                }
                ambient.add("additions", arr);
            }
        }
        attrs.add("minecraft:audio/ambient_sounds", ambient);

        // 3. Ambient particles
        if (!atm.ambientParticles().isEmpty()) {
            var wrapped = new JsonObject();
            var list = new JsonArray();
            for (var p : atm.ambientParticles()) {
                var entry = new JsonObject();
                var particle = new JsonObject();
                particle.addProperty("type", p.particle());
                entry.add("particle", particle);
                entry.addProperty("probability", p.probability());
                list.add(entry);
            }
            wrapped.add("argument", list);
            wrapped.addProperty("modifier", "append");
            attrs.add("minecraft:visual/ambient_particles", wrapped);
        } else {
            attrs.remove("minecraft:visual/ambient_particles");
        }
    }

    private static JsonObject musicTrack(String sound) {
        var o = new JsonObject();
        o.addProperty("max_delay", 24000);
        o.addProperty("min_delay", 12000);
        o.addProperty("sound", sound);
        return o;
    }

    private static void applyMobSpawns(JsonObject attrs, Habitat habitat) {
        if (!attrs.has("minecraft:gameplay/natural_mob_spawns")) return;
        var spawnsAttr = attrs.getAsJsonObject("minecraft:gameplay/natural_mob_spawns");
        var arg = spawnsAttr.getAsJsonObject("argument");
        var byCategory = arg.getAsJsonObject("spawns_by_category");

        // 1. Deduplicate repeated entity types within every category (e.g., jungle double-chicken, swamp double-slime)
        for (String category : List.copyOf(byCategory.keySet())) {
            var arr = byCategory.getAsJsonArray(category);
            Map<String, JsonObject> deduped = new LinkedHashMap<>();
            for (JsonElement el : arr) {
                var obj = el.getAsJsonObject();
                String type = obj.get("type").getAsString();
                var existing = deduped.get(type);
                if (existing == null || obj.get("weight").getAsInt() > existing.get("weight").getAsInt()) {
                    deduped.put(type, obj);
                }
            }
            var rebuilt = new JsonArray();
            for (var obj : deduped.values()) rebuilt.add(obj);
            byCategory.add(category, rebuilt);
        }

        // 2. Habitat-specific ecological wildlife enrichments
        switch (habitat) {
            case ALPINE_MEADOW, KARST_TABLELAND, ROCKY_UPLANDS, GORGE_SLOPES ->
                    upsertSpawn(byCategory, "creature", spawnEntry("minecraft:goat", 5, 1, 3));
            case TROPICAL_RIVER, TROPICAL_LAKE, CANYON_OASIS ->
                    upsertSpawn(byCategory, "water_ambient", spawnEntryConst("minecraft:tropical_fish", 25, 8));
            case ROCKY_TIDEPOOLS -> {
                upsertSpawn(byCategory, "creature", spawnEntry("minecraft:turtle", 5, 2, 5));
                upsertSpawn(byCategory, "water_ambient", spawnEntry("minecraft:cod", 10, 3, 6));
                upsertSpawn(byCategory, "water_ambient", spawnEntry("minecraft:tropical_fish", 6, 4, 6));
                upsertSpawn(byCategory, "water_creature", spawnEntry("minecraft:squid", 2, 1, 4));
            }
            case PAINTED_MESA -> {
                upsertSpawn(byCategory, "creature", spawnEntry("minecraft:rabbit", 4, 2, 3));
                upsertSpawn(byCategory, "creature", spawnEntry("minecraft:wolf", 2, 2, 4));
            }
            case GLACIAL_TUNDRA ->
                    upsertSpawn(byCategory, "creature", spawnEntry("minecraft:fox", 4, 1, 2));
            default -> {}
        }
    }

    private static void upsertSpawn(JsonObject byCategory, String category, JsonObject entry) {
        var arr = byCategory.has(category) ? byCategory.getAsJsonArray(category) : new JsonArray();
        String type = entry.get("type").getAsString();
        for (int i = 0; i < arr.size(); i++) {
            if (type.equals(arr.get(i).getAsJsonObject().get("type").getAsString())) {
                arr.set(i, entry);
                byCategory.add(category, arr);
                return;
            }
        }
        arr.add(entry);
        byCategory.add(category, arr);
    }

    private static JsonObject spawnEntry(String type, int weight, int minCount, int maxCount) {
        var o = new JsonObject();
        o.addProperty("type", type);
        o.add("count", uniform(minCount, maxCount));
        o.addProperty("weight", weight);
        return o;
    }

    private static JsonObject spawnEntryConst(String type, int weight, int count) {
        var o = new JsonObject();
        o.addProperty("type", type);
        o.addProperty("count", count);
        o.addProperty("weight", weight);
        return o;
    }

    private static JsonObject readLanguage(Path root, String language) throws IOException {
        return GSON.fromJson(Files.readString(root.resolve("assets\\terravista\\lang\\" + language + ".json")),
                JsonObject.class);
    }

    private static void blockTag(Path root, String name, String... blocks) throws IOException {
        var values = new JsonArray();
        for (String block : blocks) values.add("terravista:" + block);
        write(root.resolve("data\\minecraft\\tags\\block\\" + name.replace('/', '\\') + ".json"), tag(values));
    }

    private static void biomeTags(Path root) throws IOException {
        String prefix = "data/minecraft/tags/worldgen/biome/";
        Map<String, EnumSet<Habitat>> tagMap = new LinkedHashMap<>();
        var connection = (JarURLConnection) FullWorldSettings.class
                .getResource("/data/minecraft/worldgen/biome/forest.json").openConnection();
        connection.setUseCaches(false);
        try (var jar = connection.getJarFile()) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().startsWith(prefix) || !entry.getName().endsWith(".json")) continue;
                String rel = entry.getName().substring(prefix.length(), entry.getName().length() - 5);
                JsonObject source;
                try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                    source = GSON.fromJson(reader, JsonObject.class);
                }
                var matched = EnumSet.noneOf(Habitat.class);
                for (var habitat : SurfaceEcology.Habitat.values()) {
                    if (rel.equals("is_overworld")
                            || source.getAsJsonArray("values").asList().stream().anyMatch(value ->
                            value.isJsonPrimitive() && value.getAsString().equals("minecraft:" + habitat.base()))) {
                        matched.add(habitat);
                    }
                }
                if (!matched.isEmpty()) tagMap.put(rel, matched);
            }
        }

        // --- Ecological climate & mob-variant tag refinements ---
        tagMap.computeIfAbsent("is_badlands", k -> EnumSet.noneOf(Habitat.class)).add(Habitat.PAINTED_MESA);
        tagMap.computeIfPresent("is_savanna", (k, set) -> {
            set.remove(Habitat.PAINTED_MESA);
            set.remove(Habitat.HIGHLAND_STEPPE_PLATEAU);
            return set;
        });

        var warmBiomes = EnumSet.of(
                Habitat.BLOOMING_DESERT, Habitat.PAINTED_MESA, Habitat.DRY_SCRUBLAND, Habitat.GOLDEN_SAVANNA,
                Habitat.MEDITERRANEAN_CHAPARRAL, Habitat.SEMIARID_STEPPE, Habitat.CYPRESS_HILLS, Habitat.WARM_MEADOW,
                Habitat.TROPICAL_WOODLAND, Habitat.MONSOON_FOREST, Habitat.LUSH_RAINFOREST, Habitat.CANYON_OASIS,
                Habitat.WARM_RIVER, Habitat.WARM_LAKE, Habitat.TROPICAL_RIVER, Habitat.TROPICAL_LAKE
        );
        tagMap.put("spawns_warm_variant_farm_animals", EnumSet.copyOf(warmBiomes));
        tagMap.put("spawns_warm_variant_frogs", EnumSet.copyOf(warmBiomes));

        var coldFarm = tagMap.computeIfAbsent("spawns_cold_variant_farm_animals", k -> EnumSet.noneOf(Habitat.class));
        coldFarm.add(Habitat.ALPINE_MEADOW);
        coldFarm.add(Habitat.GLACIAL_TARN);
        coldFarm.removeAll(warmBiomes);

        var coldFrogs = tagMap.computeIfAbsent("spawns_cold_variant_frogs", k -> EnumSet.noneOf(Habitat.class));
        coldFrogs.add(Habitat.GLACIAL_TARN);
        coldFrogs.add(Habitat.ALPINE_MEADOW);
        coldFrogs.add(Habitat.SUBALPINE_HEATH);
        coldFrogs.removeAll(warmBiomes);

        tagMap.put("spawns_gold_rabbits", EnumSet.of(
                Habitat.BLOOMING_DESERT, Habitat.PAINTED_MESA, Habitat.DRY_SCRUBLAND, Habitat.SEMIARID_STEPPE));
        tagMap.computeIfAbsent("spawns_white_rabbits", k -> EnumSet.noneOf(Habitat.class)).add(Habitat.GLACIAL_TARN);
        tagMap.computeIfAbsent("spawns_snow_foxes", k -> EnumSet.noneOf(Habitat.class)).add(Habitat.GLACIAL_TARN);
        tagMap.put("allows_tropical_fish_spawns_at_any_height", EnumSet.of(
                Habitat.TROPICAL_RIVER, Habitat.TROPICAL_LAKE, Habitat.CANYON_OASIS, Habitat.ROCKY_TIDEPOOLS));

        // --- Structure tag refinements ---
        var allNonBadlands = EnumSet.allOf(Habitat.class);
        allNonBadlands.remove(Habitat.PAINTED_MESA);
        tagMap.put("has_structure/mineshaft", allNonBadlands);
        tagMap.put("has_structure/mineshaft_mesa", EnumSet.of(Habitat.PAINTED_MESA));

        tagMap.computeIfPresent("has_structure/village_plains", (k, set) -> {
            set.remove(Habitat.ALPINE_MEADOW);
            set.remove(Habitat.KARST_TABLELAND);
            return set;
        });
        tagMap.computeIfPresent("has_structure/village_taiga", (k, set) -> {
            set.remove(Habitat.SUBALPINE_HEATH);
            return set;
        });
        tagMap.computeIfPresent("has_structure/village_snowy", (k, set) -> {
            set.remove(Habitat.GLACIAL_TUNDRA);
            return set;
        });
        tagMap.put("has_structure/ruined_portal_jungle", EnumSet.of(
                Habitat.TROPICAL_WOODLAND, Habitat.MONSOON_FOREST, Habitat.LUSH_RAINFOREST, Habitat.CANYON_OASIS));
        var mountainPortals = tagMap.computeIfAbsent("has_structure/ruined_portal_mountain", k -> EnumSet.noneOf(Habitat.class));
        mountainPortals.addAll(EnumSet.of(
                Habitat.PAINTED_MESA, Habitat.ALPINE_MEADOW, Habitat.KARST_TABLELAND, Habitat.ROCKY_UPLANDS,
                Habitat.LIMESTONE_HILLS, Habitat.GORGE_SLOPES, Habitat.HIGHLAND_STEPPE_PLATEAU,
                Habitat.ROCKY_TIDEPOOLS, Habitat.DRY_SCRUBLAND));

        for (var entry : tagMap.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            var values = new JsonArray();
            for (var habitat : entry.getValue()) values.add("terravista:" + habitat.id());
            write(root.resolve((prefix + entry.getKey() + ".json").replace('/', '\\')), tag(values));
        }
    }

    private static JsonObject tag(JsonArray values) {
        var result = new JsonObject();
        result.addProperty("replace", false);
        result.add("values", values);
        return result;
    }

    /**
     * Applies custom TerraVista canopy (Phase A), vanilla step-9 additions/removals sorted in strict
     * canonical vanilla topological order, and understory/ground/boulder layers (Phase B) to
     * VEGETAL_DECORATION (step 9) while mathematically guaranteeing an acyclic FeatureSorter DAG.
     */
    private static void applyVegetationLayers(JsonObject biome, BiomeSpec spec, Map<String, Integer> step9Ranks) {
        var delta = spec.delta();
        boolean stripCanopy = spec.customTreeFeature() != null || delta.stripVanillaCanopy();
        if (!stripCanopy && !spec.stripVanillaFlowers() && delta.removeVanilla().isEmpty()
                && delta.addVanilla().isEmpty() && spec.understory().isEmpty()) {
            return;
        }
        var steps = biome.getAsJsonArray("features");
        while (steps.size() <= 9) steps.add(new JsonArray());
        var original = steps.get(9).getAsJsonArray();
        var rebuilt = new JsonArray();

        boolean hasGlowLichen = false;
        Set<String> vanillaPool = new LinkedHashSet<>();
        for (JsonElement el : original) {
            String id = el.getAsString();
            if ("minecraft:glow_lichen".equals(id)) {
                hasGlowLichen = true;
                continue;
            }
            if (stripCanopy && isVanillaCanopy(id)) continue;
            if (spec.stripVanillaFlowers() && isVanillaFlower(id)) continue;
            if (delta.removeVanilla().contains(id)) continue;
            vanillaPool.add(id);
        }
        for (String added : delta.addVanilla()) {
            if (!step9Ranks.containsKey(added)) {
                throw new IllegalStateException("Unknown vanilla step-9 feature ID: " + added);
            }
            vanillaPool.add(added);
        }

        if (hasGlowLichen) {
            rebuilt.add("minecraft:glow_lichen");
        }
        // Phase A: custom TerraVista canopy placed right after glow_lichen (before all other vanilla step-9 features).
        if (spec.customTreeFeature() != null) {
            rebuilt.add(spec.customTreeFeature());
        }
        // Retained + added vanilla step-9 features sorted by the global vanilla DAG topological order.
        List<String> sortedVanilla = new ArrayList<>(vanillaPool);
        sortedVanilla.sort(Comparator.comparingInt(id -> step9Ranks.getOrDefault(id, Integer.MAX_VALUE)));
        for (String id : sortedVanilla) {
            rebuilt.add(id);
        }
        // Phase B: custom understory/ground/boulder features in strict canonical enum order.
        for (var feature : UnderstoryFeature.values()) {
            if (spec.understory().contains(feature)) rebuilt.add(feature.id);
        }
        steps.set(9, rebuilt);
    }

    private static boolean isVanillaCanopy(String id) {
        return id.startsWith("minecraft:trees_")
                || id.equals("minecraft:forest_flowers")
                || id.equals("minecraft:birch_tall")
                || id.equals("minecraft:dark_forest_vegetation")
                || id.equals("minecraft:pale_garden_vegetation");
    }

    private static boolean isVanillaFlower(String id) {
        return id.startsWith("minecraft:flower_") || id.equals("minecraft:forest_flowers");
    }

    private static void exportCustomFeatures(Path root) throws IOException {
        // 1. Custom tree & shrub configured features (native MC 26.3 flattened feature schema) + checked placements.
        writeTree(root, "tree_autumn_oak", "oak_sapling", treeFancy("minecraft:oak_log", "minecraft:oak_leaves", 4, 7, true, false));
        writeTree(root, "tree_autumn_birch", "birch_sapling", treeStraightBlob("minecraft:birch_log", "minecraft:birch_leaves", 6, 4, 0, true));
        writeTree(root, "tree_tall_aspen", "birch_sapling", treeStraightBlob("minecraft:birch_log", "minecraft:birch_leaves", 8, 4, 2, false));
        writeTree(root, "tree_ancient_oak", "oak_sapling", treeFancy("minecraft:oak_log", "minecraft:oak_leaves", 5, 9, true, true));
        writeTree(root, "tree_larch", "spruce_sapling", treeSpruce("minecraft:spruce_log", "minecraft:birch_leaves", 7, 4, 2, 2, 3));
        writeTree(root, "tree_coastal_pine", "spruce_sapling", treePine("minecraft:spruce_log", "minecraft:spruce_leaves", 6, 4, 3, 5));
        writeTree(root, "tree_cypress", "spruce_sapling", treePine("minecraft:spruce_log", "minecraft:dark_oak_leaves", 8, 4, 5, 7));
        writeTree(root, "tree_chaparral_scrub", "oak_sapling", treeForking("minecraft:oak_log", "minecraft:oak_leaves", 3, 2, 1));
        writeTree(root, "tree_bog_spruce", "spruce_sapling", treeSpruce("minecraft:spruce_log", "minecraft:spruce_leaves", 5, 3, 1, 2, 2));
        writeTree(root, "tree_krummholz_pine", "spruce_sapling", treePine("minecraft:spruce_log", "minecraft:spruce_leaves", 3, 2, 2, 3));
        writeTree(root, "shrub_oak", "oak_sapling", treeBush("minecraft:oak_log", "minecraft:oak_leaves"));
        writeTree(root, "shrub_spruce", "spruce_sapling", treeBush("minecraft:spruce_log", "minecraft:spruce_leaves"));
        writeTree(root, "shrub_jungle", "jungle_sapling", treeBush("minecraft:jungle_log", "minecraft:oak_leaves"));

        // 2. Sculpted FTF template-backed tree features (100% vanilla blocks inside .nbt) + checked placements.
        writeTemplateTree(root, "template_pine", "spruce_sapling", 3,
                "terravista:structures/trees/pine/scots_pine_1.nbt",
                "terravista:structures/trees/pine/scots_pine_2.nbt",
                "terravista:structures/trees/pine/scots_pine_small_1.nbt",
                "terravista:structures/trees/pine/scots_pine_small_2.nbt",
                "terravista:structures/trees/pine/huangshan_pine_1.nbt",
                "terravista:structures/trees/pine/huangshan_pine_2.nbt",
                "terravista:structures/trees/pine/huangshan_pine_3.nbt",
                "terravista:structures/trees/pine/stone_pine_1.nbt",
                "terravista:structures/trees/pine/stone_pine_2.nbt");
        writeTemplateTree(root, "template_spruce_tall", "spruce_sapling", 3,
                "terravista:structures/trees/spruce/large/spruce_large_1.nbt",
                "terravista:structures/trees/spruce/large/spruce_large_2.nbt",
                "terravista:structures/trees/spruce/large/spruce_large_3.nbt",
                "terravista:structures/trees/spruce/large/spruce_large_4.nbt",
                "terravista:structures/trees/spruce/large/spruce_large_5.nbt",
                "terravista:structures/trees/spruce/small/spruce_small_1.nbt",
                "terravista:structures/trees/spruce/small/spruce_small_2.nbt",
                "terravista:structures/trees/spruce/small/spruce_small_3.nbt",
                "terravista:structures/trees/spruce/small/spruce_small_4.nbt");
        writeTemplateTree(root, "template_jungle_tall", "jungle_sapling", 3,
                "terravista:structures/trees/jungle/large/jungle_tall_1.nbt",
                "terravista:structures/trees/jungle/large/jungle_tall_2.nbt",
                "terravista:structures/trees/jungle/large/jungle_tall_3.nbt",
                "terravista:structures/trees/jungle/large/jungle_tall_4.nbt",
                "terravista:structures/trees/jungle/small/jungle_small_1.nbt",
                "terravista:structures/trees/jungle/small/jungle_small_2.nbt",
                "terravista:structures/trees/jungle/small/jungle_small_3.nbt");
        writeTemplateTree(root, "template_jungle_massive", "jungle_sapling", 3,
                "terravista:structures/trees/jungle/huge/jungle_massive_1.nbt",
                "terravista:structures/trees/jungle/huge/jungle_massive_2.nbt",
                "terravista:structures/trees/jungle/huge/jungle_massive_3.nbt",
                "terravista:structures/trees/jungle/huge/jungle_massive_4.nbt",
                "terravista:structures/trees/jungle/huge/jungle_massive_5.nbt",
                "terravista:structures/trees/jungle/huge/jungle_massive_6.nbt");
        writeTemplateTree(root, "template_acacia_grand", "acacia_sapling", 3,
                "terravista:structures/trees/acacia/large/acacia_1.nbt",
                "terravista:structures/trees/acacia/large/acacia_2.nbt",
                "terravista:structures/trees/acacia/small/acacia_small_1.nbt",
                "terravista:structures/trees/acacia/small/acacia_small_2.nbt");
        writeTemplateTree(root, "template_acacia_bush", "acacia_sapling", 2,
                "terravista:structures/trees/acacia/bush/acacia_bush_1.nbt",
                "terravista:structures/trees/acacia/bush/acacia_bush_2.nbt");
        writeTemplateTree(root, "template_birch_tall", "birch_sapling", 3,
                "terravista:structures/trees/birch/forest/forest_birch_1.nbt",
                "terravista:structures/trees/birch/forest/forest_birch_2.nbt",
                "terravista:structures/trees/birch/forest/forest_birch_3.nbt",
                "terravista:structures/trees/birch/forest/forest_birch_4.nbt",
                "terravista:structures/trees/birch/large/birch_1.nbt",
                "terravista:structures/trees/birch/large/birch_2.nbt",
                "terravista:structures/trees/birch/large/birch_3.nbt");
        writeTemplateTree(root, "template_oak_forest", "oak_sapling", 3,
                "terravista:structures/trees/oak/forest/forest_oak_1.nbt",
                "terravista:structures/trees/oak/forest/forest_oak_2.nbt",
                "terravista:structures/trees/oak/large/oak_1.nbt",
                "terravista:structures/trees/oak/large/oak_2.nbt",
                "terravista:structures/trees/oak/large/oak_3.nbt",
                "terravista:structures/trees/oak/large/oak_4.nbt",
                "terravista:structures/trees/oak/large/oak_5.nbt");
        writeTemplateTree(root, "template_willow", "oak_sapling", 3,
                "terravista:structures/trees/willow/large/weeping_willow_big_1.nbt",
                "terravista:structures/trees/willow/large/weeping_willow_big_2.nbt");
        writeTemplateTree(root, "template_willow_small", "oak_sapling", 2,
                "terravista:structures/trees/willow/small/weeping_willow_small_1.nbt",
                "terravista:structures/trees/willow/small/weeping_willow_small_2.nbt");

        // 2. Biome canopy random_selector features + placed features (Phase A).
        writeCanopy(root, "trees_autumnal_woodland", 8, 9, 0, "minecraft:oak_bees_0002_leaf_litter",
                entry("terravista:tree_autumn_oak_checked", 0.36),
                entry("terravista:tree_autumn_birch_checked", 0.24),
                entry("minecraft:fancy_oak_leaf_litter", 0.12),
                entry("minecraft:fallen_oak_tree", 0.02));
        writeCanopy(root, "trees_aspen_parkland", 5, 6, 0, "minecraft:birch_checked",
                entry("terravista:tree_tall_aspen_checked", 0.52),
                entry("minecraft:super_birch_bees_0002", 0.22),
                entry("minecraft:fallen_birch_tree", 0.015));
        writeCanopy(root, "trees_ancient_oak_woodland", 7, 8, 0, "minecraft:oak_bees_0002_leaf_litter",
                entry("terravista:tree_ancient_oak_checked", 0.42),
                entry("minecraft:fancy_oak_leaf_litter", 0.24),
                entry("terravista:shrub_oak_checked", 0.14),
                entry("minecraft:fallen_oak_tree", 0.025));
        writeCanopy(root, "trees_larch_taiga", 8, 9, 0, "minecraft:spruce_checked",
                entry("terravista:tree_larch_checked", 0.58),
                entry("minecraft:pine_checked", 0.18),
                entry("minecraft:fallen_spruce_tree", 0.015));
        writeCanopy(root, "trees_coastal_pine_dunes", 4, 5, 0, "minecraft:pine_checked",
                entry("terravista:tree_coastal_pine_checked", 0.56),
                entry("terravista:shrub_spruce_checked", 0.18));
        writeCanopy(root, "trees_coastal_rainforest", 10, 11, 0, "minecraft:spruce_checked",
                entry("minecraft:mega_spruce_checked", 0.30),
                entry("minecraft:mega_pine_checked", 0.16),
                entry("terravista:shrub_spruce_checked", 0.18),
                entry("minecraft:fallen_spruce_tree", 0.025));
        writeCanopy(root, "trees_cypress_hills", 3, 4, 0, "minecraft:oak_checked",
                entry("terravista:tree_cypress_checked", 0.58),
                entry("terravista:shrub_oak_checked", 0.16));
        writeCanopy(root, "trees_chaparral", 2, 3, 0, "terravista:shrub_oak_checked",
                entry("terravista:tree_chaparral_scrub_checked", 0.56));
        writeCanopy(root, "trees_peat_bog", 3, 4, 0, "minecraft:oak_checked",
                entry("terravista:tree_bog_spruce_checked", 0.58),
                entry("terravista:shrub_spruce_checked", 0.14));
        writeCanopy(root, "trees_subalpine_heath", 1, 2, 2, "terravista:shrub_spruce_checked",
                entry("terravista:tree_krummholz_pine_checked", 0.65));
        writeCanopy(root, "trees_karst_tableland", 2, 3, 0, "minecraft:oak_checked",
                entry("terravista:tree_coastal_pine_checked", 0.55));
        writeCanopy(root, "trees_lush_rainforest", 14, 16, 0, "minecraft:jungle_tree",
                entry("minecraft:mega_jungle_tree_checked", 0.14),
                entry("terravista:shrub_jungle_checked", 0.32),
                entry("minecraft:fallen_jungle_tree", 0.02));
        writeCanopy(root, "trees_canyon_oasis", 6, 7, 0, "minecraft:oak_checked",
                entry("minecraft:jungle_tree", 0.45),
                entry("terravista:shrub_jungle_checked", 0.25));
        writeCanopy(root, "trees_clover_prairie", 1, 1, 4, "minecraft:oak_checked",
                entry("minecraft:fancy_oak_checked", 0.38));

        // 2b. High-frequency mainland canopies blending sculpted FTF templates + native trees
        writeCanopy(root, "trees_pine_foothills", 9, 10, 0, "minecraft:spruce_checked",
                entry("terravista:template_pine_checked", 0.34),
                entry("minecraft:mega_pine_checked", 0.20),
                entry("minecraft:pine_checked", 0.22),
                entry("minecraft:fallen_spruce_tree", 0.02));
        writeCanopy(root, "trees_misty_woodland", 9, 10, 0, "minecraft:spruce_checked",
                entry("terravista:template_spruce_tall_checked", 0.36),
                entry("minecraft:mega_spruce_checked", 0.24),
                entry("terravista:shrub_spruce_checked", 0.14),
                entry("minecraft:fallen_spruce_tree", 0.025));
        writeCanopy(root, "trees_monsoon_forest", 13, 15, 0, "minecraft:jungle_tree",
                entry("terravista:template_jungle_tall_checked", 0.32),
                entry("terravista:template_jungle_massive_checked", 0.14),
                entry("minecraft:mega_jungle_tree_checked", 0.12),
                entry("terravista:shrub_jungle_checked", 0.22),
                entry("minecraft:fallen_jungle_tree", 0.02));
        writeCanopyWithWeights(root, "trees_golden_savanna", 1, 7, 2, 3, 0, "minecraft:acacia_checked",
                entry("terravista:template_acacia_grand_checked", 0.46),
                entry("terravista:template_acacia_bush_checked", 0.18));
        writeCanopy(root, "trees_birch_uplands", 8, 9, 0, "minecraft:birch_bees_0002",
                entry("terravista:template_birch_tall_checked", 0.42),
                entry("minecraft:super_birch_bees_0002", 0.18),
                entry("minecraft:fallen_birch_tree", 0.015));
        writeCanopy(root, "trees_mixed_woodland", 8, 9, 0, "minecraft:oak_bees_0002_leaf_litter",
                entry("terravista:template_oak_forest_checked", 0.30),
                entry("terravista:template_birch_tall_checked", 0.18),
                entry("minecraft:fancy_oak_leaf_litter", 0.18),
                entry("minecraft:birch_leaf_litter", 0.14),
                entry("minecraft:fallen_oak_tree", 0.02));
        writeCanopy(root, "trees_floodplain_woodland", 7, 8, 0, "minecraft:oak_checked",
                entry("terravista:template_willow_checked", 0.34),
                entry("terravista:template_willow_small_checked", 0.18),
                entry("terravista:template_oak_forest_checked", 0.22),
                entry("minecraft:fallen_oak_tree", 0.02));
        writeCanopy(root, "trees_snowy_pine_woods", 8, 9, 0, "minecraft:spruce_checked",
                entry("terravista:template_spruce_tall_checked", 0.35),
                entry("terravista:template_pine_checked", 0.20),
                entry("minecraft:pine_checked", 0.25));
        writeCanopy(root, "trees_tropical_woodland", 4, 5, 0, "minecraft:jungle_tree",
                entry("terravista:template_jungle_tall_checked", 0.35),
                entry("terravista:shrub_jungle_checked", 0.25),
                entry("minecraft:oak_checked", 0.20));

        // 2c. Split-group bespoke canopies (eliminating every identical-features[9] group)
        writeCanopy(root, "trees_painted_mesa", 1, 2, 3, "terravista:shrub_oak_checked",
                entry("terravista:tree_chaparral_scrub_checked", 0.65));
        writeCanopy(root, "trees_dry_scrubland", 1, 2, 0, "minecraft:acacia_checked",
                entry("terravista:template_acacia_bush_checked", 0.50),
                entry("terravista:tree_chaparral_scrub_checked", 0.25));
        writeCanopy(root, "trees_highland_steppe", 1, 2, 3, "minecraft:spruce_checked",
                entry("terravista:tree_krummholz_pine_checked", 0.55),
                entry("terravista:shrub_spruce_checked", 0.25));
        writeCanopyWithWeights(root, "trees_snowy_clearing", 0, 5, 1, 1, 0, "minecraft:spruce_checked",
                entry("terravista:template_spruce_tall_checked", 0.35),
                entry("terravista:shrub_spruce_checked", 0.25));
        writeCanopyWithWeights(root, "trees_estuary_marsh", 1, 7, 2, 3, 0, "minecraft:oak_checked",
                entry("terravista:template_willow_small_checked", 0.45),
                entry("terravista:shrub_oak_checked", 0.20));
        writeCanopyWithWeights(root, "trees_reed_marsh", 2, 8, 3, 2, 0, "minecraft:oak_checked",
                entry("terravista:template_willow_checked", 0.42),
                entry("terravista:template_willow_small_checked", 0.24));
        writeCanopyWithWeights(root, "trees_valley_meadow", 0, 9, 1, 1, 0, "minecraft:oak_bees_002",
                entry("terravista:template_oak_forest_checked", 0.35),
                entry("minecraft:fancy_oak_bees_002", 0.25),
                entry("minecraft:birch_checked", 0.20));
        writeCanopyWithWeights(root, "trees_warm_meadow", 0, 7, 1, 1, 0, "minecraft:oak_checked",
                entry("terravista:template_oak_forest_checked", 0.35),
                entry("terravista:template_acacia_bush_checked", 0.25),
                entry("minecraft:fancy_oak_checked", 0.20));

        // 2d. Sparse climate-matched riparian bank canopies for rivers & lakes
        writeCanopyWithWeights(root, "trees_cold_bank", 0, 7, 1, 1, 0, "minecraft:spruce_checked",
                entry("terravista:tree_bog_spruce_checked", 0.45));
        writeCanopyWithWeights(root, "trees_temperate_bank", 0, 7, 1, 1, 0, "minecraft:oak_checked",
                entry("terravista:template_willow_small_checked", 0.45),
                entry("minecraft:birch_checked", 0.25));
        writeCanopyWithWeights(root, "trees_warm_bank", 0, 7, 1, 1, 0, "minecraft:oak_checked",
                entry("terravista:template_acacia_bush_checked", 0.50));
        writeCanopyWithWeights(root, "trees_tropical_bank", 0, 7, 1, 1, 0, "minecraft:oak_checked",
                entry("minecraft:jungle_tree", 0.45),
                entry("terravista:shrub_jungle_checked", 0.30));

        // 3. Phase-B Understory, flower-drift & groundcover features.
        writeShrubLayer(root, "shrub_layer_temperate", "terravista:shrub_oak", "oak_sapling", 2);
        writeShrubLayer(root, "shrub_layer_boreal", "terravista:shrub_spruce", "spruce_sapling", 2);
        writeFlowerDrift(root, "flowers_autumn_drift", 2, 16, 4,
                orderedMap("minecraft:orange_tulip", 4, "minecraft:dandelion", 3, "minecraft:poppy", 2, "minecraft:oxeye_daisy", 2));
        writeFlowerDrift(root, "flowers_alpine_drift", 2, 18, 4,
                orderedMap("minecraft:cornflower", 4, "minecraft:azure_bluet", 4, "minecraft:allium", 3, "minecraft:oxeye_daisy", 2));
        writeFlowerDrift(root, "flowers_mediterranean_drift", 2, 14, 4,
                orderedMap("minecraft:allium", 4, "minecraft:dandelion", 3, "minecraft:white_tulip", 2, "minecraft:oxeye_daisy", 2));
        writeFlowerDrift(root, "flowers_meadow_drift", 2, 20, 5,
                orderedMap("minecraft:cornflower", 3, "minecraft:oxeye_daisy", 3, "minecraft:dandelion", 3, "minecraft:azure_bluet", 2, "minecraft:poppy", 2));
        writeFlowerDrift(root, "flowers_warm_meadow_drift", 2, 20, 5,
                orderedMap("minecraft:dandelion", 4, "minecraft:orange_tulip", 3, "minecraft:poppy", 3, "minecraft:red_tulip", 2, "minecraft:oxeye_daisy", 2));
        writeGroundPatch(root, "ground_wildflowers_dense", "minecraft:wildflower", 0, 2, 10, 5, true);
        writeGroundPatch(root, "ground_leaf_litter_rich", "minecraft:leaf_litter", 0, 3, 28, 6, true);
        writeGroundPatch(root, "ground_dry_grass_steppe", "minecraft:dry_grass", 2, 1, 38, 6, false);
        writeGroundPatch(root, "ground_bush_scrub", "minecraft:bush", 2, 1, 18, 5, false);
        writeRiparianFloraPatch(root, "ground_estuary_tussocks", 2, 20, 5,
                orderedMap("minecraft:short_dry_grass", 4, "minecraft:tall_dry_grass", 2, "minecraft:fern", 2));
        writeRiparianFloraPatch(root, "ground_reed_banks", 2, 22, 5,
                orderedMap("minecraft:fern", 4, "minecraft:blue_orchid", 3, "minecraft:short_grass", 3));
        writeRiparianFloraPatch(root, "ground_lake_reeds", 2, 16, 4,
                orderedMap("minecraft:fern", 4, "minecraft:cornflower", 2, "minecraft:oxeye_daisy", 2, "minecraft:short_grass", 3));
        writeBlockBlob(root, "tundra_moss_stone", "minecraft:mossy_cobblestone", 3);
        writeBlockBlob(root, "tundra_frost_gravel", "minecraft:tuff", 4);
    }

    private static Map<String, Integer> orderedMap(Object... kv) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], (Integer) kv[i + 1]);
        }
        return map;
    }

    private static void writeTemplateTree(Path root, String name, String sapling, int baseDepth,
                                          String... templates) throws IOException {
        var cfg = new JsonObject();
        cfg.addProperty("type", "terravista:upstream/template");
        var inner = new JsonObject();
        var list = new JsonArray();
        for (String t : templates) list.add(t);
        inner.add("templates", list);
        var placement = new JsonObject();
        placement.addProperty("type", "terravista:tree");
        inner.add("placement", placement);
        var paste = new JsonObject();
        paste.addProperty("base_depth", baseDepth);
        paste.addProperty("paste_air", false);
        paste.addProperty("check_bounds", true);
        paste.addProperty("replace_solid", false);
        paste.addProperty("update_post_paste", false);
        inner.add("paste", paste);
        var decorator = new JsonObject();
        decorator.add("default_decorator", new JsonArray());
        decorator.add("biome_decorators", new JsonObject());
        inner.add("decorator", decorator);
        cfg.add("config", inner);
        writeTree(root, name, sapling, cfg);
    }

    private static void writeTree(Path root, String name, String sapling, JsonObject feature) throws IOException {
        write(root.resolve("data\\terravista\\worldgen\\feature\\" + name + ".json"), feature);
        var placed = new JsonObject();
        placed.addProperty("feature", "terravista:" + name);
        var placements = new JsonArray();
        placements.add(wouldSurvive("minecraft:" + sapling));
        placed.add("placement", placements);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + "_checked.json"), placed);
    }

    private static void writeCanopy(Path root, String name, int baseCount, int extraCount, int rarity,
                                    String defaultPlaced, JsonObject... entries) throws IOException {
        writeCanopyWithWeights(root, name, baseCount, 9, extraCount, 1, rarity, defaultPlaced, entries);
    }

    private static void writeCanopyWithWeights(Path root, String name, int countA, int weightA,
                                               int countB, int weightB, int rarity,
                                               String defaultPlaced, JsonObject... entries) throws IOException {
        var cfg = new JsonObject();
        cfg.addProperty("type", "minecraft:random_selector");
        cfg.addProperty("default", defaultPlaced);
        var list = new JsonArray();
        for (var e : entries) list.add(e);
        cfg.add("features", list);
        write(root.resolve("data\\terravista\\worldgen\\feature\\" + name + ".json"), cfg);

        var placed = new JsonObject();
        placed.addProperty("feature", "terravista:" + name);
        var p = new JsonArray();
        if (rarity > 1) p.add(rarityFilter(rarity));
        p.add(weightedCount(countA, weightA, countB, weightB));
        p.add(simpleType("minecraft:in_square"));
        p.add(surfaceWaterDepthFilter(0));
        p.add(heightmap("OCEAN_FLOOR"));
        p.add(simpleType("minecraft:biome"));
        placed.add("placement", p);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + ".json"), placed);
    }

    private static void writeShrubLayer(Path root, String name, String featureId, String sapling, int rarity) throws IOException {
        var placed = new JsonObject();
        placed.addProperty("feature", featureId);
        var p = new JsonArray();
        if (rarity > 1) p.add(rarityFilter(rarity));
        p.add(weightedCount(1, 3, 2, 1));
        p.add(simpleType("minecraft:in_square"));
        p.add(surfaceWaterDepthFilter(0));
        p.add(heightmap("OCEAN_FLOOR"));
        p.add(wouldSurvive("minecraft:" + sapling));
        p.add(simpleType("minecraft:biome"));
        placed.add("placement", p);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + ".json"), placed);
    }

    private static void writeFlowerDrift(Path root, String name, int rarity, int clusterCount, int spread,
                                         Map<String, Integer> weights) throws IOException {
        var cfg = weightedSimpleBlock(weights);
        write(root.resolve("data\\terravista\\worldgen\\feature\\" + name + ".json"), cfg);

        var placed = new JsonObject();
        placed.addProperty("feature", "terravista:" + name);
        var p = new JsonArray();
        if (rarity > 1) p.add(rarityFilter(rarity));
        p.add(simpleType("minecraft:in_square"));
        p.add(heightmap("MOTION_BLOCKING_NO_LEAVES"));
        p.add(simpleType("minecraft:biome"));
        p.add(constCount(clusterCount));
        p.add(trapezoidOffset(spread, 2));
        p.add(airAboveGrassPredicate());
        placed.add("placement", p);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + ".json"), placed);
    }

    private static void writeRiparianFloraPatch(Path root, String name, int rarity, int clusterCount, int spread,
                                                Map<String, Integer> weights) throws IOException {
        var cfg = weightedSimpleBlock(weights);
        write(root.resolve("data\\terravista\\worldgen\\feature\\" + name + ".json"), cfg);

        var placed = new JsonObject();
        placed.addProperty("feature", "terravista:" + name);
        var p = new JsonArray();
        if (rarity > 1) p.add(rarityFilter(rarity));
        p.add(simpleType("minecraft:in_square"));
        p.add(heightmap("MOTION_BLOCKING_NO_LEAVES"));
        p.add(simpleType("minecraft:biome"));
        p.add(constCount(clusterCount));
        p.add(trapezoidOffset(spread, 2));
        p.add(airAboveRiparianSoilPredicate());
        placed.add("placement", p);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + ".json"), placed);
    }

    private static void writeBlockBlob(Path root, String name, String blockId, int rarity) throws IOException {
        var cfg = new JsonObject();
        cfg.addProperty("type", "minecraft:block_blob");
        var pred = new JsonObject();
        pred.addProperty("type", "minecraft:matching_block_tag");
        pred.addProperty("tag", "minecraft:forest_rock_can_place_on");
        cfg.add("can_place_on", pred);
        cfg.addProperty("state", blockId);
        write(root.resolve("data\\terravista\\worldgen\\feature\\" + name + ".json"), cfg);

        var placed = new JsonObject();
        placed.addProperty("feature", "terravista:" + name);
        var p = new JsonArray();
        if (rarity > 1) p.add(rarityFilter(rarity));
        p.add(simpleType("minecraft:in_square"));
        p.add(surfaceWaterDepthFilter(0));
        p.add(heightmap("MOTION_BLOCKING"));
        p.add(simpleType("minecraft:biome"));
        placed.add("placement", p);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + ".json"), placed);
    }

    private static JsonObject weightedSimpleBlock(Map<String, Integer> weights) {
        var cfg = new JsonObject();
        cfg.addProperty("type", "minecraft:simple_block");
        var provider = new JsonObject();
        provider.addProperty("type", "minecraft:weighted");
        var entries = new JsonArray();
        for (var e : weights.entrySet()) {
            var row = new JsonObject();
            row.addProperty("data", e.getKey());
            row.addProperty("weight", e.getValue());
            entries.add(row);
        }
        provider.add("entries", entries);
        cfg.add("to_place", provider);
        return cfg;
    }

    private static JsonObject surfaceWaterDepthFilter(int maxDepth) {
        var water = new JsonObject();
        water.addProperty("type", "minecraft:surface_water_depth_filter");
        water.addProperty("max_water_depth", maxDepth);
        return water;
    }

    private static void writeGroundPatch(Path root, String name, String featureId, int rarity, int outerCount,
                                         int innerCount, int spread, boolean requireGrass) throws IOException {
        var placed = new JsonObject();
        placed.addProperty("feature", featureId);
        var p = new JsonArray();
        if (rarity > 1) p.add(rarityFilter(rarity));
        if (outerCount > 1) p.add(constCount(outerCount));
        p.add(simpleType("minecraft:in_square"));
        p.add(heightmap("MOTION_BLOCKING"));
        p.add(simpleType("minecraft:biome"));
        p.add(constCount(innerCount));
        p.add(trapezoidOffset(spread, 2));
        p.add(requireGrass ? airAboveGrassPredicate() : airOnlyPredicate());
        placed.add("placement", p);
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\" + name + ".json"), placed);
    }

    private static JsonObject treeFancy(String log, String leaves, int baseH, int randA, boolean leafLitter, boolean moss) {
        var t = baseTree(log, leaves);
        var trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:fancy_trunk_placer");
        trunk.addProperty("base_height", baseH);
        trunk.addProperty("height_rand_a", randA);
        trunk.addProperty("height_rand_b", 0);
        t.add("trunk_placer", trunk);
        var foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:fancy_foliage_placer");
        foliage.addProperty("height", 4);
        foliage.addProperty("offset", 4);
        foliage.addProperty("radius", 2);
        t.add("foliage_placer", foliage);
        var minSize = new JsonObject();
        minSize.addProperty("type", "minecraft:two_layers_feature_size");
        minSize.addProperty("limit", 0);
        minSize.addProperty("min_clipped_height", 4);
        minSize.addProperty("upper_size", 0);
        t.add("minimum_size", minSize);
        var decs = new JsonArray();
        if (leafLitter) decs.add(leafLitterDecorator(4, 72));
        if (moss) decs.add(mossCarpetDecorator(3, 40));
        t.add("decorators", decs);
        return t;
    }

    private static JsonObject treeStraightBlob(String log, String leaves, int baseH, int randA, int randB, boolean leafLitter) {
        var t = baseTree(log, leaves);
        var trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:straight_trunk_placer");
        trunk.addProperty("base_height", baseH);
        trunk.addProperty("height_rand_a", randA);
        trunk.addProperty("height_rand_b", randB);
        t.add("trunk_placer", trunk);
        var foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:blob_foliage_placer");
        foliage.addProperty("height", 3);
        foliage.addProperty("offset", 0);
        foliage.addProperty("radius", 2);
        t.add("foliage_placer", foliage);
        var minSize = new JsonObject();
        minSize.addProperty("type", "minecraft:two_layers_feature_size");
        minSize.addProperty("limit", 1);
        minSize.addProperty("lower_size", 0);
        minSize.addProperty("upper_size", 1);
        t.add("minimum_size", minSize);
        var decs = new JsonArray();
        if (leafLitter) decs.add(leafLitterDecorator(3, 48));
        t.add("decorators", decs);
        return t;
    }

    private static JsonObject treeSpruce(String log, String leaves, int baseH, int randA, int randB, int minRad, int maxRad) {
        var t = baseTree(log, leaves);
        var trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:straight_trunk_placer");
        trunk.addProperty("base_height", baseH);
        trunk.addProperty("height_rand_a", randA);
        trunk.addProperty("height_rand_b", randB);
        t.add("trunk_placer", trunk);
        var foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:spruce_foliage_placer");
        foliage.add("offset", uniform(0, 2));
        foliage.add("radius", uniform(minRad, maxRad));
        foliage.add("trunk_height", uniform(1, 2));
        t.add("foliage_placer", foliage);
        var minSize = new JsonObject();
        minSize.addProperty("type", "minecraft:two_layers_feature_size");
        minSize.addProperty("limit", 2);
        minSize.addProperty("upper_size", 2);
        t.add("minimum_size", minSize);
        return t;
    }

    private static JsonObject treePine(String log, String leaves, int baseH, int randA, int minCrown, int maxCrown) {
        var t = baseTree(log, leaves);
        var trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:straight_trunk_placer");
        trunk.addProperty("base_height", baseH);
        trunk.addProperty("height_rand_a", randA);
        trunk.addProperty("height_rand_b", 0);
        t.add("trunk_placer", trunk);
        var foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:pine_foliage_placer");
        foliage.add("height", uniform(minCrown, maxCrown));
        foliage.addProperty("offset", 1);
        foliage.addProperty("radius", 1);
        t.add("foliage_placer", foliage);
        var minSize = new JsonObject();
        minSize.addProperty("type", "minecraft:two_layers_feature_size");
        minSize.addProperty("limit", 2);
        minSize.addProperty("upper_size", 2);
        t.add("minimum_size", minSize);
        return t;
    }

    private static JsonObject treeForking(String log, String leaves, int baseH, int randA, int randB) {
        var t = baseTree(log, leaves);
        var trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:forking_trunk_placer");
        trunk.addProperty("base_height", baseH);
        trunk.addProperty("height_rand_a", randA);
        trunk.addProperty("height_rand_b", randB);
        t.add("trunk_placer", trunk);
        var foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:acacia_foliage_placer");
        foliage.addProperty("offset", 0);
        foliage.addProperty("radius", 2);
        t.add("foliage_placer", foliage);
        var minSize = new JsonObject();
        minSize.addProperty("type", "minecraft:two_layers_feature_size");
        minSize.addProperty("upper_size", 2);
        t.add("minimum_size", minSize);
        return t;
    }

    private static JsonObject treeBush(String log, String leaves) {
        var t = baseTree(log, leaves);
        var trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:straight_trunk_placer");
        trunk.addProperty("base_height", 1);
        trunk.addProperty("height_rand_a", 0);
        trunk.addProperty("height_rand_b", 0);
        t.add("trunk_placer", trunk);
        var foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:bush_foliage_placer");
        foliage.addProperty("height", 2);
        foliage.addProperty("offset", 1);
        foliage.addProperty("radius", 2);
        t.add("foliage_placer", foliage);
        var minSize = new JsonObject();
        minSize.addProperty("type", "minecraft:two_layers_feature_size");
        minSize.addProperty("limit", 0);
        minSize.addProperty("upper_size", 0);
        t.add("minimum_size", minSize);
        return t;
    }

    private static JsonObject baseTree(String log, String leaves) {
        var t = new JsonObject();
        t.addProperty("type", "minecraft:tree");
        t.addProperty("below_trunk_provider", "minecraft:soil_beneath_tree");
        t.add("decorators", new JsonArray());
        t.addProperty("ignore_vines", true);
        var trunkState = new JsonObject();
        trunkState.addProperty("id", log);
        var tProps = new JsonObject();
        tProps.addProperty("axis", "y");
        trunkState.add("properties", tProps);
        t.add("trunk_provider", trunkState);
        var leafState = new JsonObject();
        leafState.addProperty("id", leaves);
        var lProps = new JsonObject();
        lProps.addProperty("distance", "7");
        lProps.addProperty("persistent", "false");
        lProps.addProperty("waterlogged", "false");
        leafState.add("properties", lProps);
        t.add("foliage_provider", leafState);
        return t;
    }

    private static JsonObject leafLitterDecorator(int radius, int tries) {
        var dec = new JsonObject();
        dec.addProperty("type", "minecraft:place_on_ground");
        dec.addProperty("height", 2);
        dec.addProperty("radius", radius);
        dec.addProperty("tries", tries);
        var provider = new JsonObject();
        provider.addProperty("type", "minecraft:weighted");
        var entries = new JsonArray();
        for (int seg = 1; seg <= 4; seg++) {
            for (String facing : new String[]{"north", "east", "south", "west"}) {
                var row = new JsonObject();
                var st = new JsonObject();
                st.addProperty("id", "minecraft:leaf_litter");
                var props = new JsonObject();
                props.addProperty("facing", facing);
                props.addProperty("segment_amount", Integer.toString(seg));
                st.add("properties", props);
                row.add("data", st);
                row.addProperty("weight", 1);
                entries.add(row);
            }
        }
        provider.add("entries", entries);
        dec.add("block_state_provider", provider);
        return dec;
    }

    private static JsonObject mossCarpetDecorator(int radius, int tries) {
        var dec = new JsonObject();
        dec.addProperty("type", "minecraft:place_on_ground");
        dec.addProperty("height", 2);
        dec.addProperty("radius", radius);
        dec.addProperty("tries", tries);
        var provider = new JsonObject();
        provider.addProperty("type", "minecraft:weighted");
        var entries = new JsonArray();
        var row = new JsonObject();
        row.addProperty("data", "minecraft:moss_carpet");
        row.addProperty("weight", 1);
        entries.add(row);
        provider.add("entries", entries);
        dec.add("block_state_provider", provider);
        return dec;
    }

    private static JsonObject entry(String feature, double chance) {
        var e = new JsonObject();
        e.addProperty("chance", chance);
        e.addProperty("feature", feature);
        return e;
    }

    private static JsonObject uniform(int min, int max) {
        var u = new JsonObject();
        u.addProperty("type", "minecraft:uniform");
        u.addProperty("min_inclusive", min);
        u.addProperty("max_inclusive", max);
        return u;
    }

    private static JsonObject simpleType(String type) {
        var o = new JsonObject();
        o.addProperty("type", type);
        return o;
    }

    private static JsonObject rarityFilter(int chance) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:rarity_filter");
        o.addProperty("chance", chance);
        return o;
    }

    private static JsonObject constCount(int count) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:count");
        o.addProperty("count", count);
        return o;
    }

    private static JsonObject weightedCount(int a, int wa, int b, int wb) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:count");
        var wl = new JsonObject();
        wl.addProperty("type", "minecraft:weighted_list");
        var dist = new JsonArray();
        var da = new JsonObject();
        da.addProperty("data", a);
        da.addProperty("weight", wa);
        dist.add(da);
        var db = new JsonObject();
        db.addProperty("data", b);
        db.addProperty("weight", wb);
        dist.add(db);
        wl.add("distribution", dist);
        o.add("count", wl);
        return o;
    }

    private static JsonObject heightmap(String hm) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:heightmap");
        o.addProperty("heightmap", hm);
        return o;
    }

    private static JsonObject wouldSurvive(String state) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:block_predicate_filter");
        var pred = new JsonObject();
        pred.addProperty("type", "minecraft:would_survive");
        pred.addProperty("state", state);
        o.add("predicate", pred);
        return o;
    }

    private static JsonObject trapezoidOffset(int xz, int y) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:offset");
        o.add("x", trapezoid(-xz, xz));
        o.add("y", trapezoid(-y, y));
        o.add("z", trapezoid(-xz, xz));
        return o;
    }

    private static JsonObject trapezoid(int min, int max) {
        var t = new JsonObject();
        t.addProperty("type", "minecraft:trapezoid");
        t.addProperty("min", min);
        t.addProperty("max", max);
        t.addProperty("plateau", 0);
        return t;
    }

    private static JsonObject airOnlyPredicate() {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:block_predicate_filter");
        var pred = new JsonObject();
        pred.addProperty("type", "minecraft:matching_block_tag");
        pred.addProperty("tag", "minecraft:air");
        o.add("predicate", pred);
        return o;
    }

    private static JsonObject airAboveGrassPredicate() {
        return airAboveBlocksPredicate("minecraft:grass_block", "minecraft:podzol", "minecraft:coarse_dirt", "minecraft:moss_block");
    }

    private static JsonObject airAboveRiparianSoilPredicate() {
        return airAboveBlocksPredicate("minecraft:grass_block", "minecraft:podzol", "minecraft:coarse_dirt",
                "minecraft:moss_block", "minecraft:mud", "terravista:alluvial_silt", "terravista:peat");
    }

    private static JsonObject airAboveBlocksPredicate(String... blockIds) {
        var o = new JsonObject();
        o.addProperty("type", "minecraft:block_predicate_filter");
        var all = new JsonObject();
        all.addProperty("type", "minecraft:all_of");
        var preds = new JsonArray();
        var air = new JsonObject();
        air.addProperty("type", "minecraft:matching_block_tag");
        air.addProperty("tag", "minecraft:air");
        preds.add(air);
        var ground = new JsonObject();
        ground.addProperty("type", "minecraft:matching_blocks");
        var blocks = new JsonArray();
        for (String id : blockIds) blocks.add(id);
        ground.add("blocks", blocks);
        var offset = new JsonArray();
        offset.add(0);
        offset.add(-1);
        offset.add(0);
        ground.add("offset", offset);
        preds.add(ground);
        all.add("predicates", preds);
        o.add("predicate", all);
        return o;
    }

    private static void texture(Path path, int kind) throws IOException {
        int[][] palette = {{185, 183, 162}, {161, 162, 140}, {134, 119, 88}, {69, 61, 43}};
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int hash = (x * 73428767 ^ z * 912931 ^ kind * 73856093);
                hash ^= hash >>> 13;
                int variation = (hash & 15) - 7;
                if (kind < 2 && (z == 5 || z == 12) && (x + kind * 3) % 7 != 0) variation -= 10;
                if (kind == 1 && (hash & 63) < 5) variation -= 20;
                if (kind == 3 && (x + 2 * z) % 9 == 0) variation += 14;
                int[] color = palette[kind];
                int rgb = 0xff000000;
                for (int c = 0; c < 3; c++) rgb |= Math.clamp(color[c] + variation, 0, 255) << ((2 - c) * 8);
                image.setRGB(x, z, rgb);
            }
        }
        Files.createDirectories(path.getParent());
        ImageIO.write(image, "png", path.toFile());
    }

    private static String title(String id) {
        return java.util.Arrays.stream(id.split("_")).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private static void write(Path path, JsonObject json) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(json) + "\n", StandardCharsets.UTF_8);
    }
}

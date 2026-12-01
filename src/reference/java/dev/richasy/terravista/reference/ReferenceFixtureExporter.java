package dev.richasy.terravista.reference;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.richasy.terravista.reference.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.reference.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.reference.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.reference.world.worldgen.GeneratorContext;
import dev.richasy.terravista.reference.world.worldgen.cell.Cell;
import dev.richasy.terravista.reference.world.worldgen.cell.CellPopulator;
import dev.richasy.terravista.reference.world.worldgen.cell.heightmap.RegionConfig;
import dev.richasy.terravista.reference.world.worldgen.cell.terrain.Populators;
import dev.richasy.terravista.reference.world.worldgen.cell.terrain.TerrainType;
import dev.richasy.terravista.reference.world.worldgen.cell.terrain.populator.VolcanoPopulator;
import dev.richasy.terravista.reference.world.worldgen.noise.module.Noises;
import dev.richasy.terravista.reference.world.worldgen.util.Seed;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ReferenceFixtureExporter {
    public static void main(String[] arguments) throws Exception {
        Path project = Path.of(arguments[0]);
        Map<String, Preset> presets = new LinkedHashMap<>();
        presets.put("default", Presets.makeFTFDefault());
        presets.put("modern_rivers", Presets.modernDefaultWithRivers());
        presets.put("community", Presets.makeCommunityPreset1());
        presets.put("legacy", Presets.makeLegacyDefault());
        presets.put("vanillaish", Presets.makeLegacyVanillaish());
        presets.put("beautiful", Presets.makeLegacyBeautiful());
        presets.put("lite", Presets.makeLegacyLite());
        presets.put("huge_biomes", Presets.makeLegacyHugeBiomes());
        JsonArray cases = new JsonArray();
        for (var entry : presets.entrySet()) {
            for (int seed : new int[]{0, 18421}) {
                var preset = entry.getValue();
                var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), seed, 1, 1, 2);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                Cell cell = new Cell();
                for (int[] point : new int[][]{{0, 0}, {-1, -1}, {127, 128}, {-129, 31}, {913, -428},
                        {4391, 2876}, {-12000, -7000}, {16384, -2048}, {-23467, 16783}}) {
                    context.generator.getHeightmap().apply(cell.reset(), point[0], point[1], true);
                    update(digest, cell);
                }
                JsonObject result = new JsonObject();
                result.addProperty("preset", entry.getKey());
                result.addProperty("seed", seed);
                result.addProperty("raw_sha256", HexFormat.of().formatHex(digest.digest()));
                try (var tile = context.generator.generate(0, 0).get(30, java.util.concurrent.TimeUnit.SECONDS)) {
                    for (int z = 0; z < 32; z++) {
                        for (int x = 0; x < 32; x++) update(digest, tile.lookup(x, z));
                    }
                }
                result.addProperty("filtered_sha256", HexFormat.of().formatHex(digest.digest()));
                cases.add(result);
            }
        }
        JsonObject root = new JsonObject();
        root.addProperty("source", "FreeTerraForged 0.0.6006; original numerical sources compiled in an independent package");
        root.add("algorithm_sources", JsonParser.parseString(Files.readString(project.resolve("build\\reference\\source-hashes.json"))));
        root.add("cases", cases);
        JsonObject styles = new JsonObject();
        var stylePreset = Presets.makeFTFDefault();
        var styleContext = GeneratorContext.makeUncached(stylePreset, PresetNoiseData.createLookup(stylePreset), 44095, 1, 1, 2);
        for (var style : styles(styleContext).entrySet()) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            Cell cell = new Cell();
            for (int z = -768; z <= 768; z += 64) {
                for (int x = -768; x <= 768; x += 64) {
                    cell.reset();
                    cell.terrain = TerrainType.VOLCANO;
                    style.getValue().apply(cell, x, z);
                    update(digest, cell);
                }
            }
            styles.addProperty(style.getKey(), HexFormat.of().formatHex(digest.digest()));
        }
        root.add("terrain_styles", styles);
        Path target = project.resolve("src\\test\\resources\\terravista-upstream-reference.json");
        Files.createDirectories(target.getParent());
        Files.writeString(target, new GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n", StandardCharsets.UTF_8);
        System.out.println("Exported " + cases.size() + " independent raw/filtered upstream reference cases");
    }

    private static Map<String, CellPopulator> styles(GeneratorContext context) {
        var terrain = context.preset.terrain();
        var general = terrain.general;
        Seed seed = new Seed(44095);
        var ground = Noises.constant(context.levels.ground);
        Map<String, CellPopulator> result = new LinkedHashMap<>();
        result.put("steppe", Populators.makeSteppe(seed, ground, terrain.steppe));
        result.put("plains", Populators.makePlains(seed, ground, terrain.plains, general.globalVerticalScale));
        result.put("dales", Populators.makeDales(seed, ground, terrain.dales));
        result.put("hills_1", Populators.makeHills1(seed, ground, terrain.hills, general.globalVerticalScale));
        result.put("hills_2", Populators.makeHills2(seed, ground, terrain.hills, general.globalVerticalScale));
        result.put("torridonian", Populators.makeTorridonian(seed, ground, terrain.torridonian));
        result.put("plateau", Populators.makePlateau(seed, ground, terrain.plateau, general.globalVerticalScale));
        result.put("badlands", Populators.makeBadlands(seed, ground, terrain.badlands));
        result.put("mountains_1", Populators.makeMountains(seed, ground, terrain.mountains, 1, general.globalVerticalScale, general.fancyMountains, general.legacyMountainScaling));
        result.put("mountains_2", Populators.makeMountains2(seed, ground, terrain.mountains, general.globalVerticalScale, general.fancyMountains, general.legacyMountainScaling));
        result.put("mountains_3", Populators.makeMountains3(seed, ground, terrain.mountains, general.globalVerticalScale, general.fancyMountains, general.legacyMountainScaling));
        result.put("volcano", new VolcanoPopulator(seed, new RegionConfig(44095, 1024,
                Noises.simplex(901, 500, 2), Noises.simplex(902, 500, 2), 150), context.levels, terrain.volcano.weight));
        return result;
    }

    private static void update(MessageDigest digest, Cell cell) {
        ByteBuffer data = ByteBuffer.allocate(13 * Float.BYTES);
        for (float value : new float[]{cell.height, cell.gradient, cell.erosion, cell.terrainErosion, cell.weirdness,
                cell.temperature, cell.moisture, cell.continentEdge, cell.riverMask, cell.riverWaterLevel,
                cell.waterTable, cell.heightErosion, cell.sediment}) data.putInt(Float.floatToIntBits(value));
        digest.update(data.array());
        digest.update(cell.terrain.getName().getBytes(StandardCharsets.UTF_8));
        digest.update((byte)0);
    }
}

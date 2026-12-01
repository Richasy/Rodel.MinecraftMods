package dev.richasy.terravista.upstream;

import com.google.gson.JsonParser;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.CellPopulator;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.RegionConfig;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.Populators;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.TerrainType;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.populator.VolcanoPopulator;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noises;
import dev.richasy.terravista.upstream.world.worldgen.util.Seed;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Tag("upstream")
class UpstreamParityTest {
    @Test
    void allTwelveBaseTerrainAlgorithmsMatchTheirOriginalSource() throws Exception {
        try (var input = getClass().getResourceAsStream("/terravista-upstream-reference.json")) {
            assertNotNull(input);
            var expected = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("terrain_styles");
            Preset preset = Presets.makeFTFDefault();
            var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), 44095, 1, 1, 2);
            for (var style : styles(context).entrySet()) {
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
                assertEquals(expected.get(style.getKey()).getAsString(), HexFormat.of().formatHex(digest.digest()), style.getKey());
            }
        }
    }

    @Test
    void originalSourceReferenceMatchesRawAndFilteredTerrainBitForBit() throws Exception {
        try (var stream = getClass().getResourceAsStream("/terravista-upstream-reference.json")) {
            assertNotNull(stream);
            var reference = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var element : reference.getAsJsonArray("cases")) {
                var sample = element.getAsJsonObject();
                String name = sample.get("preset").getAsString();
                int seed = sample.get("seed").getAsInt();
                Preset preset = preset(name);
                var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), seed, 1, 1, 2);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                Cell cell = new Cell();
                for (int[] point : new int[][]{{0, 0}, {-1, -1}, {127, 128}, {-129, 31}, {913, -428},
                        {4391, 2876}, {-12000, -7000}, {16384, -2048}, {-23467, 16783}}) {
                    context.generator.getHeightmap().apply(cell.reset(), point[0], point[1], true);
                    update(digest, cell);
                }
                assertEquals(sample.get("raw_sha256").getAsString(), HexFormat.of().formatHex(digest.digest()),
                        name + " seed " + seed + " raw numerical source parity");
                try (var tile = context.generator.generate(0, 0).get(30, TimeUnit.SECONDS)) {
                    for (int z = 0; z < 32; z++) {
                        for (int x = 0; x < 32; x++) update(digest, tile.lookup(x, z));
                    }
                }
                assertEquals(sample.get("filtered_sha256").getAsString(), HexFormat.of().formatHex(digest.digest()),
                        name + " seed " + seed + " hydraulic erosion and filter parity");
            }
        }
    }

    private static Preset preset(String name) {
        return switch (name) {
            case "default" -> Presets.makeFTFDefault();
            case "modern_rivers" -> Presets.modernDefaultWithRivers();
            case "community" -> Presets.makeCommunityPreset1();
            case "legacy" -> Presets.makeLegacyDefault();
            case "vanillaish" -> Presets.makeLegacyVanillaish();
            case "beautiful" -> Presets.makeLegacyBeautiful();
            case "lite" -> Presets.makeLegacyLite();
            case "huge_biomes" -> Presets.makeLegacyHugeBiomes();
            default -> throw new IllegalArgumentException(name);
        };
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

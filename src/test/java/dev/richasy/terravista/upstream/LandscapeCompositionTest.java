package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.terrain.landscape.LandscapeMosaic;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import java.util.HashMap;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class LandscapeCompositionTest {
    @Test
    void actualTerrainWindowsContainOpenAndWoodedLandWithPersistentVersionedClimate() {
        for (int seed : new int[]{0, 18421, 9251}) {
            var preset = Presets.makePerfectWorld();
            var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), seed, 1, 1, 1);
            int diverse = 0, habitable = 0;
            for (int cz = -1024; cz <= 1024; cz += 512) {
                for (int cx = -1024; cx <= 1024; cx += 512) {
                    int land = 0, open = 0, wooded = 0;
                    var biomes = new HashMap<String, Integer>();
                    for (int z = cz - 256; z < cz + 256; z += 32) {
                        for (int x = cx - 256; x < cx + 256; x += 32) {
                            var cell = context.climateCell(x, z);
                            if (cell.terrain.isRiver() || cell.terrain.isLake() || cell.terrain.isDeepOcean()
                                    || cell.terrain.isShallowOcean() || cell.natural.rawHeight() < context.levels.waterY + 3) continue;
                            land++;
                            String biome = LandscapeMosaic.biome("forest", cell.natural, cell.temperature, cell.moisture,
                                    context.levels.waterY, SurfaceEcology.Water.LAND, seed, x, z);
                            biomes.merge(biome, 1, Integer::sum);
                            if (biome.contains("meadow") || biome.contains("clearing") || biome.contains("prairie")
                                    || biome.contains("steppe") || biome.contains("savanna") || biome.contains("heath")
                                    || biome.contains("tundra") || biome.contains("desert") || biome.contains("tableland")
                                    || biome.contains("mesa") || biome.contains("tidepools")) open++;
                            else if (biome.contains("wood") || biome.contains("forest") || biome.contains("foothills")
                                    || biome.contains("taiga") || biome.contains("parkland") || biome.contains("cypress")
                                    || biome.contains("chaparral") || biome.contains("bog") || biome.contains("oasis")
                                    || biome.contains("uplands") || biome.contains("scrubland")) wooded++;
                        }
                    }
                    if (land < 128) continue;
                    habitable++;
                    if (open >= land * 0.1 && wooded >= land * 0.1) diverse++;
                    System.out.println("Landscape seed=" + seed + " center=" + cx + "," + cz
                            + " land=" + land + " open=" + open + " wooded=" + wooded + " biomes=" + biomes);
                }
            }
            assertTrue(habitable >= 3);
            assertTrue(diverse >= habitable * 0.55, "Most habitable 512m windows should combine wooded and open ground: " + seed
                    + " diverse=" + diverse + "/" + habitable);
        }
        var preset = Presets.makePerfectWorld();
        var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset.copy()).getOrThrow().getAsJsonObject();
        assertEquals(3, Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().climate().ecotoneVersion);
        json.getAsJsonObject("climate").remove("ecotoneVersion");
        assertEquals(0, Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().climate().ecotoneVersion);
    }
}

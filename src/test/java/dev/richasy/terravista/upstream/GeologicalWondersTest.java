package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.terrain.landscape.GeologicalWonders;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import java.util.EnumMap;
import java.util.HashSet;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class GeologicalWondersTest {
    @Test
    void emergentWondersAreSparseDiversePhysicallyGroundedAndVersionIsolated() {
        var preset = Presets.makePerfectWorld();
        assertEquals(1, preset.terrain().general.wonderVersion);

        // Verify serialization round-trip and legacy default=0 when field is omitted.
        var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset.copy()).getOrThrow().getAsJsonObject();
        assertEquals(1, json.getAsJsonObject("terrain").getAsJsonObject("general").remove("wonderVersion").getAsInt());
        var legacy = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(0, legacy.terrain().general.wonderVersion);

        var counts = new EnumMap<GeologicalWonders.Kind, Integer>(GeologicalWonders.Kind.class);
        int cenoteSkylights = 0, pillarGates = 0, cirqueTarns = 0, travertinePools = 0;

        for (long seed : new long[]{0L, 18421L, 9251L}) {
            var nowCtx = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), seed, 1, 1, 1);
            var oldCtx = GeneratorContext.makeUncached(legacy, PresetNoiseData.createLookup(legacy), seed, 1, 1, 1);
            var nowLand = (CoupledLandscape) nowCtx.generator.getHeightmap().terrain();
            var oldLand = (CoupledLandscape) oldCtx.generator.getHeightmap().terrain();

            assertTrue(oldLand.mainlandWonders(0, 0).isEmpty(), "wonderVersion=0 must not generate wonders");
            var sites = nowLand.mainlandWonders(0, 0);
            assertFalse(sites.isEmpty(), "Expected sparse emergent wonders on continent for seed=" + seed);

            // Check strict minimum spacing between wonders.
            for (int i = 0; i < sites.size(); i++) {
                for (int j = i + 1; j < sites.size(); j++) {
                    double d = Math.hypot(sites.get(i).x() - sites.get(j).x(), sites.get(i).z() - sites.get(j).z());
                    assertTrue(d >= 1350, "Wonders must stay sparse: d=" + d);
                }
            }

            // Sample representative wonder sites for geometric & hydrological sanity.
            for (var site : sites) {
                counts.merge(site.kind(), 1, Integer::sum);
                // Convert warped basin coordinate back near world coordinate by probing around (site.x, site.z).
                int peakY = Integer.MIN_VALUE;
                int minY = Integer.MAX_VALUE;
                boolean foundWonderCell = false;
                for (int dz = -96; dz <= 96; dz += 6) {
                    for (int dx = -96; dx <= 96; dx += 6) {
                        var cell = nowCtx.climateCell(site.x() + dx, site.z() + dz);
                        if (cell.natural == null || cell.natural.wonderKind() != site.kind()) continue;
                        foundWonderCell = true;
                        int h = nowCtx.levels.scale(cell.height);
                        peakY = Math.max(peakY, h);
                        minY = Math.min(minY, h);
                        if (site.kind() == GeologicalWonders.Kind.KARST_CENOTE
                                && cell.natural.deepPassage() != null
                                && Float.isFinite(cell.natural.wonderWaterLevel())) {
                            if (cell.natural.seal(0.4f, h - 1, h) < 0) cenoteSkylights++;
                        }
                        if (site.kind() == GeologicalWonders.Kind.SANDSTONE_PILLARS
                                && cell.natural.deepPassage() != null) {
                            var dp = cell.natural.deepPassage();
                            if (cell.natural.seal(0.4f, Math.round((dp.floor() + dp.ceiling()) * 0.5f), h) < 0
                                    && h > dp.ceiling() + 6) {
                                pillarGates++;
                            }
                        }
                        if (site.kind() == GeologicalWonders.Kind.ALPINE_CIRQUE
                                && Float.isFinite(cell.natural.wonderWaterLevel())) {
                            cirqueTarns++;
                        }
                        if (site.kind() == GeologicalWonders.Kind.TRAVERTINE_TERRACES
                                && Float.isFinite(cell.natural.wonderWaterLevel())) {
                            travertinePools++;
                        }
                    }
                }
                assertTrue(peakY < nowCtx.levels.worldHeight - 24, "Wonder must never clip ceiling: " + site);
                if (foundWonderCell) {
                    assertTrue(minY >= nowCtx.levels.waterY - 12);
                }
            }
            System.out.println("Wonders seed=" + seed + " total=" + sites.size() + " sites=" + sites.stream().limit(6).toList());
        }
        System.out.println("Wonder counts across 3 seeds: " + counts
                + " cenoteSkylights=" + cenoteSkylights + " pillarGates=" + pillarGates
                + " cirqueTarns=" + cirqueTarns + " travertinePools=" + travertinePools);
        assertTrue(counts.size() >= 4, "Expected at least 4 distinct emergent wonder types across 3 seeds: " + counts);
    }
}


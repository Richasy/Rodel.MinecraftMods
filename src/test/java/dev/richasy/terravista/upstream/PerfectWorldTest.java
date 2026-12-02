package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class PerfectWorldTest {
    @Test
    void chainRaritySurvivesCopyAndSerializationWithLegacyFallback() {
        Preset preset = Presets.makePerfectWorld();
        float rarity = preset.terrain().general.mountainChainRarity;
        Preset copy = preset.copy();
        var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, copy).getOrThrow().getAsJsonObject();
        Preset restored = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var first = context(preset, 18421).generator.getHeightmap();
        var second = context(restored, 18421).generator.getHeightmap();
        for (int[] point : new int[][]{{0, 0}, {-913, 428}, {4391, 2876}, {-12000, -7000}}) {
            Cell a = new Cell();
            Cell b = new Cell();
            first.apply(a, point[0], point[1], true);
            second.apply(b, point[0], point[1], true);
            assertEquals(a.height, b.height, 0);
            assertEquals(a.terrain, b.terrain);
            assertEquals(a.temperature, b.temperature, 0);
        }
        copy.terrain().general.mountainChainRarity = 1;
        assertEquals(rarity, restored.terrain().general.mountainChainRarity);
        assertEquals(rarity, preset.terrain().general.mountainChainRarity);

        var general = json.getAsJsonObject("terrain").getAsJsonObject("general");
        general.remove("mountainChainRarity");
        assertEquals(1, Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()
                .terrain().general.mountainChainRarity);
        for (float invalid : new float[]{0, 9, Float.NaN}) {
            general.addProperty("mountainChainRarity", invalid);
            assertTrue(Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).isError());
        }
    }

    @Test
    void mountainFlanksGainReliefWithoutMovingWaterOrLiftingTheRange() {
        Preset preset = Presets.makePerfectWorld();
        var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset.copy()).getOrThrow().getAsJsonObject();
        assertEquals(2, json.getAsJsonObject("terrain").getAsJsonObject("general").remove("mountainReliefVersion").getAsInt());
        Preset unrelief = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var old = context(unrelief, 9251);
        var now = context(preset, 9251);
        int[] center = findMountainRangeCenter(unrelief, 9251, 8192);
        int x0 = center[0] - 512, x1 = center[0] + 512, z0 = center[1] - 512, z1 = center[1] + 512;
        Cell a = new Cell(), b = new Cell();
        double sum = 0, absolute = 0, beforeBend = 0, afterBend = 0;
        int changed = 0, wet = 0, low = 0, bends = 0;
        float min = 0, max = 0;
        for (int z = z0; z <= z1; z += 16) {
            float a2 = 0, a1 = 0, b2 = 0, b1 = 0;
            for (int x = x0; x <= x1; x += 16) {
                old.generator.getHeightmap().apply(a.reset(), x, z, true);
                now.generator.getHeightmap().apply(b.reset(), x, z, true);
                float ha = a.natural.rawHeight(), hb = b.natural.rawHeight();
                float delta = hb-ha;
                assertEquals(a.riverWaterLevel, b.riverWaterLevel, 0, "Routed head changed at " + x + "," + z);
                if (a.terrain.isRiver() || a.terrain.isLake()) {
                    wet++;
                    assertEquals(ha, hb, 0);
                    assertEquals(a.flowAngle, b.flowAngle);
                    assertEquals(a.terrain, b.terrain);
                }
                if (ha < now.levels.waterY + 18) { low++; assertEquals(ha, hb, 0); }
                if (Math.abs(delta) > 1) {
                    changed++;
                    sum += delta; absolute += Math.abs(delta);
                    min = Math.min(min, delta); max = Math.max(max, delta);
                }
                if (x >= x0 + 32 && (Math.abs(a1-b1)>1 || Math.abs(delta)>1)) {
                    beforeBend += Math.abs(a2-2*a1+ha); afterBend += Math.abs(b2-2*b1+hb); bends++;
                }
                a2=a1; a1=ha; b2=b1; b1=hb;
            }
        }
        String report = "seed=9251 changed=" + changed + " low=" + low + " wet=" + wet + " min/max=" + min + "/" + max
                + " mean=" + sum/changed + " 16-block profile curvature=" + beforeBend/bends + " -> " + afterBend/bends;
        System.out.println(report);
        assertTrue(changed >= 100 && wet >= 5 && low >= 5 && min < -6 && max > 6, report);
        assertTrue(Math.abs(sum) < 0.65 * absolute && afterBend > beforeBend*1.12, report);
    }

    @Test
    void sustainedClimbsReverseLessOftenWithoutEliminatingSteepSlopes() {
        var current = Presets.makePerfectWorld();
        var previous = current.copy();
        previous.terrain().general.mountainReliefVersion = 1;
        // Locate representative steep mountain ranges across two independent seeds with the old generator.
        for (int seed : new int[]{9251, 18421}) {
            int[] center = findMountainRangeCenter(previous, seed, 8192);
            int[] site = new int[]{seed, center[0] - 192, center[1] - 192, 384, 384};
            var old = steepClimbs(previous, site);
            var now = steepClimbs(current, site);
            assertTrue(old.total >= 300 && now.total >= 0.8 * old.total,
                    "Do not improve continuity by removing the steep faces: seed=" + site[0]);
            assertTrue(now.continuous / (double) now.total > old.continuous / (double) old.total + 0.03,
                    "Side ribs should leave longer uninterrupted inclines: seed=" + site[0] + " " + old + " -> " + now);
        }
    }

    private static int[] findMountainRangeCenter(Preset preset, int seed, int radius) {
        var generator = context(preset, seed);
        var map = generator.generator.getHeightmap();
        var cell = new Cell();
        int bestX = 0, bestZ = 0;
        float bestScore = -1;
        for (int z = -radius; z <= radius; z += 128) {
            for (int x = -radius; x <= radius; x += 128) {
                map.applyTerrain(cell.reset(), x, z);
                if (!cell.terrain.isMountain() || cell.terrain.isVolcano()) continue;
                float h = cell.height * generator.levels.terrainScaleFactor;
                if (h > bestScore) {
                    bestScore = h;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        assertTrue(bestScore > generator.levels.waterY + 60, "Expected mountain range on seed=" + seed);
        return new int[]{bestX, bestZ};
    }

    private record Climbs(int continuous, int total) {}

    private static Climbs steepClimbs(Preset preset, int[] site) {
        var generator = context(preset, site[0]);
        var map = generator.generator.getHeightmap();
        var cell = new Cell();
        int width = site[3]/4, depth = site[4]/4, sea = generator.levels.waterY;
        int[] ground = new int[width*depth];
        for (int z=0; z<depth; z++) for (int x=0; x<width; x++) {
            int wx=site[1]+4*x, wz=site[2]+4*z;
            map.applyTerrain(cell.reset(), wx, wz);
            map.applyRivers(cell, wx, wz, map.rivers(cell, null));
            ground[z*width+x] = cell.terrain.isRiver() || cell.terrain.isLake()
                    ? Integer.MIN_VALUE : generator.levels.scale(cell.height);
        }
        int continuous=0, total=0;
        for (boolean east : new boolean[]{true, false}) {
            int step = east ? 4 : 4*width;
            for (int z=0; z<depth-(east ? 0 : 16); z++) for (int x=0; x<width-(east ? 16 : 0); x++) {
                int i=z*width+x;
                boolean dry=true;
                for (int k=0; k<=4; k++) if (ground[i+k*step] < sea+12) dry=false;
                if (!dry || ground[i+2*step] < sea+30) continue;
                int net=ground[i+4*step]-ground[i];
                if (Math.abs(net)<32 || Math.abs(net)>=48) continue;
                total++;
                boolean uninterrupted=true;
                for (int k=1; k<=4; k++) {
                    if ((ground[i+k*step]-ground[i+(k-1)*step])*Integer.signum(net)<-1) uninterrupted=false;
                }
                if (uninterrupted) continuous++;
            }
        }
        return new Climbs(continuous, total);
    }

    @Test
    void survivalLowlandsDominateWhileLandmarksRemain() {
        for (int seed : new int[]{0, 18421, 9251}) {
            var generator = context(Presets.makePerfectWorld(), seed);
            var heightmap = generator.generator.getHeightmap();
            Cell cell = new Cell();
            Cell east = new Cell();
            Cell south = new Cell();
            int land = 0;
            int lowlands = 0;
            int highlands = 0;
            int gentle = 0;
            int sea = 0;
            float highest = 0;
            for (int z = -8192; z <= 8192; z += 256) {
                for (int x = -8192; x <= 8192; x += 256) {
                    heightmap.apply(cell.reset(), x, z, true);
                    float height = cell.height * generator.levels.terrainScaleFactor;
                    assertTrue(Float.isFinite(height) && Float.isFinite(cell.temperature)
                            && Float.isFinite(cell.moisture), "Non-finite terrain at " + x + ", " + z);
                    int waterY = cell.riverWaterLevel > 0
                            ? generator.levels.scale(cell.riverWaterLevel) : generator.levels.waterY;
                    if ((int) height < waterY) {
                        sea++;
                        continue;
                    }
                    land++;
                    if (height <= 128) lowlands++;
                    if (height >= 160) highlands++;
                    highest = Math.max(highest, height);
                    heightmap.apply(east.reset(), x + 4, z, true);
                    heightmap.apply(south.reset(), x, z + 4, true);
                    float rise = Math.max(Math.abs(east.height - cell.height),
                            Math.abs(south.height - cell.height)) * generator.levels.terrainScaleFactor;
                    if (rise <= 2) gentle++;
                }
            }
            String result = "seed=" + seed + " land=" + land + " sea=" + sea
                    + " lowlands=" + lowlands / (float) land + " highlands=" + highlands / (float) land
                    + " gentle=" + gentle / (float) land + " highest=" + highest;
            System.out.println(result);
            assertTrue(land > 400 && sea > 100, result);
            assertTrue(lowlands >= land * 0.85, result);
            assertTrue(highlands < land * 0.05, result);
            assertTrue(gentle >= land * 0.85, result);
            assertTrue(highest >= 140 && highest < 300, result);
        }
    }

    @Test
    void independentMountainChainsRespondToRarity() {
        Preset sparse = Presets.makePerfectWorld();
        Preset dense = sparse.copy();
        dense.terrain().general.mountainChainRarity = 1;
        var a = context(sparse, 18421);
        var b = context(dense, 18421);
        Cell first = new Cell();
        Cell second = new Cell();
        int sparseHigh = 0;
        int denseHigh = 0;
        for (int z = -8192; z <= 8192; z += 256) {
            for (int x = -8192; x <= 8192; x += 256) {
                a.generator.getHeightmap().applyTerrain(first.reset(), x, z);
                b.generator.getHeightmap().applyTerrain(second.reset(), x, z);
                if (first.height * a.levels.terrainScaleFactor >= 128) sparseHigh++;
                if (second.height * b.levels.terrainScaleFactor >= 128) denseHigh++;
            }
        }
        assertTrue(sparseHigh > 0 && sparseHigh < denseHigh * 0.6,
                "Chain coverage must decrease independently of regional weights: " + sparseHigh + " / " + denseHigh);
    }

    private static GeneratorContext context(Preset preset, int seed) {
        return GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), seed, 1, 1, 1);
    }
}

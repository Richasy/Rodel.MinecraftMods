package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class CoupledLandscapeTest {
    @Test
    void coupledWorldsRejectInsufficientSurfaceHeadroomWithoutRestrictingLegacyPresets() {
        var preset = Presets.makePerfectWorld();
        preset.world().properties.worldHeight = 96;
        preset.world().properties.seaLevel = 49;
        assertThrows(IllegalArgumentException.class,
                () -> dev.richasy.terravista.worldgen.full.FullWorldSettings.validate(preset));
        assertThrows(IllegalArgumentException.class, () -> context(preset));
        preset.world().properties.seaLevel = 48;
        assertDoesNotThrow(() -> dev.richasy.terravista.worldgen.full.FullWorldSettings.validate(preset));
        assertDoesNotThrow(() -> context(preset));
        preset.world().properties.seaLevel = 49;
        preset.terrain().general.landscapeVersion = 0;
        preset.terrain().general.ecosystemVersion = 0;
        preset.terrain().general.mountainReliefVersion = 0;
        preset.terrain().general.wonderVersion = 0;
        preset.world().properties.livingRegionVersion = 0;
        preset.rivers().morphologyVersion = 0;
        preset.caves().entranceVersion = 0;
        preset.climate().ecotoneVersion = 0;
        assertDoesNotThrow(() -> dev.richasy.terravista.worldgen.full.FullWorldSettings.validate(preset));
        assertDoesNotThrow(() -> context(preset));
    }

    @Test
    void livingRegionsRecurBeyondHomeButLeaveWildernessAndLegacyPresetsAlone() {
        var p=Presets.makePerfectWorld();
        var encoded=Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE,p.copy()).getOrThrow().getAsJsonObject();
        var properties=encoded.getAsJsonObject("world").getAsJsonObject("properties");
        assertEquals(1,properties.remove("livingRegionVersion").getAsInt());
        var legacy=Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,encoded).getOrThrow();
        var old=context(legacy);var now=context(p);var repeat=context(p.copy());
        var l=(CoupledLandscape)now.generator.getHeightmap().terrain();
        var sites=l.mainlandRegions(2408,4792);
        assertTrue(sites.size()>1);
        assertEquals(sites,((CoupledLandscape)repeat.generator.getHeightmap().terrain()).mainlandRegions(2408,4792));
        assertTrue(((CoupledLandscape)old.generator.getHeightmap().terrain()).mainlandRegions(2408,4792).isEmpty());
        for(int i=0;i<sites.size();i++)for(int j=i+1;j<sites.size();j++) {
            var a=sites.get(i);var b=sites.get(j);
            assertTrue(Math.hypot(a.x()-b.x(),a.z()-b.z())>=a.radius()+b.radius()+96);
        }
        Cell a=new Cell(),b=new Cell();int independent=0,wilderness=0;
        for(int z=1500;z<=3100;z+=48)for(int x=300;x<=2200;x+=48){
            old.generator.getHeightmap().apply(a.reset(),x,z,true);
            now.generator.getHeightmap().apply(b.reset(),x,z,true);
            if(b.regionWeight>0.2 && !b.terrain.isSubmerged() && Math.abs(a.height-b.height)>0.001f)independent++;
            if(b.livingRegion==null && !a.terrain.isSubmerged() && a.natural.waterDistance()>72){
                assertEquals(a.height,b.height,0);wilderness++;
            }
        }
        assertTrue(independent>0 && wilderness>100,"Regional terrain should change near a real site, not blanket the map");
    }

    @Test
    void localizedPassagesStayBelowTheHillsideAfterTheirMouths() {
        var generator = context(Presets.makePerfectWorld());
        var heightmap = generator.generator.getHeightmap();
        Cell cell = new Cell();
        int tunnels = 0, rooms = 0, mouths = 0;
        for (int z = -3072; z <= 3072; z += 16) {
            for (int x = -3072; x <= 3072; x += 16) {
                heightmap.apply(cell.reset(), x, z, true);
                var column = cell.natural;
                if (column.roomDistanceSquared() < 1) rooms++;
                if (column.tubeDistanceSquared() >= 0.6f) continue;
                tunnels++;
                if (column.mouthWeight() > 0) {
                    if (mouths == 0) System.out.println("First sampled natural mouth: " + x + ","
                            + column.tubeHeight() + "," + z);
                    mouths++;
                }
                else assertTrue(column.rawHeight() - column.tubeHeight() > 4,
                        "A hillside passage must not become an exposed linear ravine at " + x + "," + z);
            }
        }
        System.out.println("Natural passages: tube samples=" + tunnels + " rooms=" + rooms + " mouths=" + mouths);
        assertTrue(tunnels > 0 && rooms > 0 && mouths > 0,
                "Natural entrances and their covered chambers must actually be reachable in generated terrain");
    }

    @Test
    void coupledSurfaceIsDeterministicAcrossSerializationAndSharesWaterAndCaveContext() {
        Preset preset = Presets.makePerfectWorld();
        preset.terrain().general.landscapeVersion = 1;
        preset.caves().entranceCaveProbability = 0.4f;
        Preset restored = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,
                Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset.copy()).getOrThrow()).getOrThrow();
        var first = context(preset);
        var second = context(restored);
        Cell a = new Cell(), b = new Cell();
        int water = 0;
        float minimumWater = Float.POSITIVE_INFINITY, maximumWater = Float.NEGATIVE_INFINITY;
        for (int z = -1024; z <= 1024; z += 128) {
            for (int x = -1024; x <= 1024; x += 128) {
                first.generator.getHeightmap().apply(a.reset(), x, z, true);
                second.generator.getHeightmap().apply(b.reset(), x, z, true);
                assertNotNull(a.natural);
                assertTrue(Float.isFinite(a.height) && Float.isFinite(a.natural.rawHeight()));
                assertEquals(a.height, b.height, 0);
                assertEquals(a.riverWaterLevel, b.riverWaterLevel, 0);
                assertEquals(a.natural, b.natural);
                if (a.terrain.isRiver() || a.terrain.isLake()) {
                    water++;
                    float level = a.riverWaterLevel * first.levels.terrainScaleFactor;
                    minimumWater = Math.min(minimumWater, level);
                    maximumWater = Math.max(maximumWater, level);
                    assertTrue(a.height < a.riverWaterLevel);
                    assertTrue(a.erosionMask);
                }
            }
        }
        var landscape = (CoupledLandscape) first.generator.getHeightmap().terrain();
        System.out.println("Coupled sample: water=" + water + " levels=" + minimumWater + ".." + maximumWater
                + " basins=" + landscape.generatedBasins());
        assertTrue(water > 0);
        assertTrue(maximumWater > first.levels.waterY + 1, "Inland drainage must not be a fixed sea-level carving");
        Cell copy = new Cell();
        copy.copyFrom(a);
        assertEquals(a.natural, copy.natural, "Filtered/raw cells must retain the immutable shared landscape data");
        var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset).getOrThrow().getAsJsonObject();
        json.getAsJsonObject("terrain").getAsJsonObject("general").remove("landscapeVersion");
        json.getAsJsonObject("terrain").getAsJsonObject("general").remove("ecosystemVersion");
        assertEquals(0, Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().terrain().general.landscapeVersion);
    }

    @Test
    void incisedGorgeValleysStayContinuousAcrossBendsAndPointBars() {
        var ctx = context(Presets.makePerfectWorld());
        float scale = ctx.levels.terrainScaleFactor;
        float maxStep = 0f;
        int gorgeSamples = 0;
        for (int z = 3340; z <= 3620; z += 4) {
            for (int x = 2780; x <= 3020; x += 2) {
                Cell a = ctx.climateCell(x, z);
                Cell b = ctx.climateCell(x + 2, z);
                Cell c = ctx.climateCell(x, z + 2);
                if (a.natural.gorgeWall() > 0.25f) gorgeSamples++;
                float dx = Math.abs(b.height - a.height) * scale;
                float dz = Math.abs(c.height - a.height) * scale;
                maxStep = Math.max(maxStep, Math.max(dx, dz));
            }
        }
        assertTrue(gorgeSamples > 200, "Incised gorge canyon walls must remain well represented");
        assertTrue(maxStep < 10.5f, "River valley bends and point bars must not produce shear walls, got max 2-block step=" + maxStep);
    }

    @Test
    void coastalEstuaryRiversConvergeToSeaLevel() {
        var ctx = context(Presets.makePerfectWorld());
        float scale = ctx.levels.terrainScaleFactor;
        int riverMouthCells = 0;
        for (int z = -5780; z <= -5720; z += 4) {
            for (int x = -5680; x <= -5610; x += 4) {
                Cell c = ctx.climateCell(x, z);
                if (!c.terrain.isRiver()) continue;
                riverMouthCells++;
                float riverY = c.riverWaterLevel * scale;
                if (c.continentEdge < 0.34f) {
                    assertTrue(riverY <= ctx.levels.waterY + 1.0f,
                            "Coastal river mouth should converge to sea level, got riverY=" + riverY + " at " + x + "," + z);
                }
            }
        }
        assertTrue(riverMouthCells > 0, "Expected tropical river mouth cells in sample box");
    }

    private static GeneratorContext context(Preset preset) {
        return GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), 18421, 1, 1, 1);
    }
}

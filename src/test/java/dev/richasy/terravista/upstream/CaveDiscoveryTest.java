package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class CaveDiscoveryTest {
    @Test
    void siteAlternativesImproveDistanceWithoutMultiplyingRuinsOrOpeningDeepOreLayers() {
        for (int[] site : new int[][]{{0,1673,1190}, {18421,973,2646}, {9251,2471,-3469}}) {
            double[] p90 = new double[2];
            int[] ruins = new int[2];
            for (int version = 1; version <= 2; version++) {
                var p = Presets.makePerfectWorld();
                p.caves().entranceVersion = p.climate().ecotoneVersion = version;
                var c = GeneratorContext.makeUncached(p, PresetNoiseData.createLookup(p), site[0], 1, 1, 1);
                var l = (CoupledLandscape)c.generator.getHeightmap().terrain();
                var mouths = l.mouthsNear(site[1], site[2], 3072);
                ruins[version-1] = (int) mouths.stream().filter(m -> m.ruins()).count();
                var distances = new java.util.ArrayList<Double>();
                for (int z = site[2]-1024; z <= site[2]+1024; z += 128) {
                    for (int x = site[1]-1024; x <= site[1]+1024; x += 128) {
                        var cell = c.climateCell(x,z);
                        if (cell.terrain.isLake() || cell.terrain.isRiver() || cell.terrain.isDeepOcean()
                                || cell.terrain.isShallowOcean() || cell.natural.rawHeight() < Math.max(c.levels.waterY,
                                cell.riverWaterLevel * c.levels.terrainScaleFactor) + 2) continue;
                        double nearest = Double.POSITIVE_INFINITY;
                        for (var mouth : mouths) nearest = Math.min(nearest, Math.hypot(mouth.x()-x, mouth.z()-z));
                        distances.add(nearest);
                    }
                }
                distances.sort(Double::compare);
                p90[version-1] = distances.get((int)Math.ceil(distances.size()*0.9)-1);
                // Look inside marked galleries rather than counting a deep noise cave as part of the entrance.
                for (var mouth : mouths) {
                    for (int t = 0; t <= 160; t += 16) {
                        var column = c.climateCell(Math.round(mouth.x()+mouth.dx()*t), Math.round(mouth.z()+mouth.dz()*t)).natural;
                        if (column.tubeDistanceSquared() < 1) assertTrue(column.tubeHeight() - 3.25f > 0);
                        if (column.roomDistanceSquared() < 1) assertTrue(column.roomHeight() - 11 > 0);
                    }
                }
            }
            System.out.printf(java.util.Locale.ROOT, "Cave access %d P90 %.0f -> %.0f ruins %d -> %d%n",
                    site[0], p90[0], p90[1], ruins[0], ruins[1]);
            assertTrue(p90[1] < p90[0], "Dry-land tail distance must improve for seed "+site[0]);
            assertTrue(ruins[1] <= ruins[0] + 1, "Extra candidates should not create a new source of rail/timber loot");
        }
    }

    @Test
    void visibleEntrancesHaveRealPortalGeometryAndOccasionalDeterministicRuins() {
        var preset = Presets.makePerfectWorld();
        var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), 18421, 1, 1, 1);
        var landscape = (CoupledLandscape) context.generator.getHeightmap().terrain();
        var mouths = landscape.mouthsNear(0, 0, 4096);
        assertTrue(mouths.size() >= 8, "Actual accepted mouths should not disappear behind strict candidate rejection");
        assertTrue(mouths.stream().anyMatch(mouth -> mouth.ruins()));
        for (var mouth : mouths) {
            var cell = context.climateCell(Math.round(mouth.x()), Math.round(mouth.z()));
            assertNotNull(cell.natural);
            assertTrue(cell.natural.tubeDistanceSquared() < 1);
            assertTrue(cell.natural.mouthWeight() > 0.9f);
            assertFalse(cell.terrain.isLake() || cell.terrain.isRiver());
            assertTrue(cell.natural.portalDensity(Math.round(mouth.y()), context.levels.scale(cell.height)) < 0);
        }
        System.out.println("Accepted visible mouths=" + mouths.size() + " ruins="
                + mouths.stream().filter(mouth -> mouth.ruins()).count());
        mouths.stream().limit(8).forEach(mouth -> System.out.println("Cave site " + mouth));
        var restored = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,
                Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset.copy()).getOrThrow()).getOrThrow();
        assertEquals(6, restored.caves().entranceVersion);
        assertEquals(1, restored.structures().architectureVersion);
        var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset).getOrThrow().getAsJsonObject();
        json.getAsJsonObject("caves").remove("entranceVersion");
        json.getAsJsonObject("structures").remove("architectureVersion");
        assertEquals(0, Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().structures().architectureVersion);
        assertEquals(0, Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().caves().entranceVersion);
    }

    @Test
    void entranceVersion6AttachesDiverseOrganicDeepSystemsWhileKeepingV5Compatible() {
        var preset = Presets.makePerfectWorld();
        assertEquals(6, preset.caves().entranceVersion);
        var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), 18421, 1, 1, 1);
        var landscape = (CoupledLandscape) context.generator.getHeightmap().terrain();
        var mouths = landscape.mouthsNear(0, 0, 4096);
        assertFalse(mouths.isEmpty());
        int withDeep = 0;
        var archetypes = new java.util.HashSet<dev.richasy.terravista.terrain.landscape.CaveGallery.DeepSystem.Archetype>();
        for (var mouth : mouths) {
            var g = landscape.galleryAt(mouth);
            if (g == null || g.deep() == null) continue;
            var deep = g.deep();
            assertNotEquals(dev.richasy.terravista.terrain.landscape.CaveGallery.DeepSystem.Archetype.LEGACY_HELIX, deep.archetype());
            archetypes.add(deep.archetype());
            assertTrue(deep.hubY() <= -12, "Deep hub must reach deep mineral strata: " + deep.hubY());
            assertTrue(deep.hubRadius() >= 24 && deep.hubHeight() >= 17);
            assertTrue(deep.arms().length >= 2 && deep.arms().length <= 5, "Arm count should vary organically: " + deep.arms().length);
            float prevY = deep.rampFloorAt(0);
            for (int i = 1; i <= 100; i++) {
                float u = i / 100f;
                float y = deep.rampFloorAt(u);
                float dx = deep.rampXAt(u) - deep.rampXAt((i - 1) / 100f);
                float dz = deep.rampZAt(u) - deep.rampZAt((i - 1) / 100f);
                float horiz = (float) Math.hypot(dx, dz);
                float slope = Math.abs(y - prevY) / Math.max(0.25f, horiz);
                assertTrue(slope < 0.65f, "Ramp slope must remain walkable: arch=" + deep.archetype()
                        + " u=" + u + " dy=" + (y - prevY) + " horiz=" + horiz + " slope=" + slope);
                prevY = y;
            }
            var hubCell = context.climateCell(Math.round(deep.hubX()), Math.round(deep.hubZ()));
            assertNotNull(hubCell.natural);
            assertTrue(hubCell.natural.deepCaveBias() > 0.03f && hubCell.natural.deepCaveBias() < 0.10f);
            assertTrue(hubCell.natural.seal(0.4f, Math.round(deep.hubY() + 4), Math.round(hubCell.natural.rawHeight())) < 0);
            int minY = -preset.world().properties.worldDepth;
            assertTrue(hubCell.natural.seal(0.0375f, minY, Math.round(hubCell.natural.rawHeight()), minY) > 0,
                    "Deep cave bias must never carve through bottom bedrock at Y=" + minY);
            withDeep++;
        }
        assertEquals(mouths.size(), withDeep, "Every v6 cave gallery should descend into a deep cavern system");
        assertTrue(archetypes.size() >= 3, "v6 deep systems should diversify across archetypes: " + archetypes);
        System.out.println("v6 deep archetypes observed across " + withDeep + " mouths: " + archetypes);

        var v5 = Presets.makePerfectWorld();
        v5.caves().entranceVersion = 5;
        var v5Ctx = GeneratorContext.makeUncached(v5, PresetNoiseData.createLookup(v5), 18421, 1, 1, 1);
        var v5Landscape = (CoupledLandscape) v5Ctx.generator.getHeightmap().terrain();
        for (var mouth : v5Landscape.mouthsNear(0, 0, 2048)) {
            var g = v5Landscape.galleryAt(mouth);
            assertNotNull(g.deep());
            assertEquals(dev.richasy.terravista.terrain.landscape.CaveGallery.DeepSystem.Archetype.LEGACY_HELIX, g.deep().archetype());
            assertEquals(3, g.deep().arms().length);
        }

        var v4 = Presets.makePerfectWorld();
        v4.caves().entranceVersion = 4;
        var v4Ctx = GeneratorContext.makeUncached(v4, PresetNoiseData.createLookup(v4), 18421, 1, 1, 1);
        var v4Landscape = (CoupledLandscape) v4Ctx.generator.getHeightmap().terrain();
        for (var mouth : v4Landscape.mouthsNear(0, 0, 2048)) {
            var g = v4Landscape.galleryAt(mouth);
            assertNull(g.deep(), "Saved v4 presets must not gain v5 deep systems");
        }
    }
}

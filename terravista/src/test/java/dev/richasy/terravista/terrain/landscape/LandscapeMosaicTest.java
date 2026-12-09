package dev.richasy.terravista.terrain.landscape;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Water.*;

class LandscapeMosaicTest {
    @Test
    void aSingleWetClimateCanContainMeadowsAndWoodsWithoutBecomingRandomClimateConfetti() {
        var found = new HashSet<String>();
        var column = column(92, 0.1f, 0, 14);
        for (int z = -1024; z <= 1024; z += 16) {
            for (int x = -1024; x <= 1024; x += 16) {
                var biome = LandscapeMosaic.biome("jungle", column, 0.65f, 0.7f, 62, LAND, 18421, x, z);
                found.add(biome);
                assertFalse(biome.contains("snow") || biome.contains("savanna") || biome.contains("badlands"));
            }
        }
        assertTrue(found.contains("terravista:warm_meadow"));
        assertTrue(found.contains("terravista:tropical_woodland"));
        assertTrue(found.contains("terravista:monsoon_forest"));
    }

    @Test
    void geologyDoesNotMakeAnEntireWetValleyBareAndColdHighlandsHaveTheirOwnMosaic() {
        var warm = new HashSet<String>();
        var high = new HashSet<String>();
        for (int x = -2048; x <= 2048; x += 32) {
            warm.add(LandscapeMosaic.biome("badlands", column(96, 0.95f, -0.5f, 18),
                    0.3f, 0.5f, 62, LAND, 0, x, 256));
            high.add(LandscapeMosaic.biome("taiga", column(155, 0.3f, 0.15f, 36),
                    -0.35f, 0.2f, 62, LAND, 0, x, 256));
        }
        assertFalse(warm.contains("badlands") || warm.contains("terravista:limestone_hills"));
        assertTrue(warm.contains("terravista:valley_meadow"));
        assertTrue(high.contains("terravista:alpine_meadow"));
        assertTrue(high.contains("terravista:pine_foothills"));
    }

    @Test
    void waterAndSpecialBiomesRemainOwnedByTheirActualTerrainAndNativeDefinitions() {
        var column = column(92, 0.9f, 0, 16);
        assertEquals("deep_ocean", LandscapeMosaic.biome("deep_ocean", column, 0.2f, 0.2f, 62, OCEAN, 1, 0, 0));
        assertEquals("cherry_grove", LandscapeMosaic.biome("cherry_grove", column, 0.2f, 0.2f, 62, LAND, 1, 0, 0));
        assertEquals("terravista:cold_river", LandscapeMosaic.biome("river", column, -0.7f, 0.2f, 62, RIVER, 1, 0, 0));
    }

    @Test
    void expandedContinentalBiomeMatrixCoversAllLandAndWaterHabitats() {
        var found = java.util.EnumSet.noneOf(SurfaceEcology.Habitat.class);
        // Water bodies
        for (float temp : new float[]{-0.7f, -0.25f, 0.0f, 0.55f}) {
            for (float hum : new float[]{-0.5f, 0.6f}) {
                for (float height : new float[]{74f, 128f}) {
                    for (float gorge : new float[]{0f, 0.6f}) {
                        var col = fullColumn(height, 4f, 0.3f, 0.5f, 0.7f, 12f, 0f, 0f, 0f, 0f, gorge, 0.5f, 0f);
                        for (var w : new SurfaceEcology.Water[]{RIVER, LAKE}) {
                            var h = SurfaceEcology.select(col, temp, hum, 62f, w, 0.5f);
                            if (h != null) found.add(h);
                        }
                    }
                }
            }
        }
        // Land habitats across climate, continentality, tableland/cliff/gorge, rain shadow, and floristic provinces
        for (int z = -2048; z <= 2048; z += 512) {
            for (int x = -2048; x <= 2048; x += 256) {
                for (float temp : new float[]{-0.8f, -0.35f, 0.05f, 0.30f, 0.65f}) {
                    for (float hum : new float[]{-0.7f, -0.35f, -0.15f, 0.1f, 0.65f}) {
                        for (float cont : new float[]{0.10f, 0.65f}) {
                            for (float wdist : new float[]{10f, 45f, 180f}) {
                                for (float height : new float[]{70f, 92f, 156f}) {
                                    float wet = Math.clamp((hum + 1f) * 0.5f + (wdist < 30f ? 0.35f : 0f), 0f, 1f);
                                    float rel = height > 120f ? 34f : 10f;
                                    var col = fullColumn(height, wdist, (height - 62f) / 140f, 0.85f, wet, rel,
                                            height > 120f ? 0.2f : 0f, 0f, 0f, 0f, 0f, cont, hum < -0.2f ? -0.3f : 0.3f);
                                    var h = LandscapeMosaic.selectLandHabitat("forest", col, temp, hum, 62f, 18421L, x, z, null, 0f);
                                    if (h != null) found.add(h);
                                }
                            }
                        }
                    }
                }
            }
        }
        // Specialized landforms: coastal cliff, gorge wall, karst/painted/steppe tableland
        found.add(LandscapeMosaic.selectLandHabitat("forest",
                fullColumn(76f, 40f, 0.1f, 0.3f, 0.5f, 18f, 0.1f, 0f, 0f, 0.6f, 0f, 0.10f, 0f),
                0.1f, 0.1f, 62f, 18421L, 0, 0, null, 0f));
        found.add(LandscapeMosaic.selectLandHabitat("forest",
                fullColumn(100f, 24f, 0.3f, 0.3f, 0.5f, 28f, 0.1f, 0f, 0f, 0f, 0.6f, 0.5f, 0f),
                0.1f, 0.1f, 62f, 18421L, 0, 0, null, 0f));
        found.add(LandscapeMosaic.selectLandHabitat("forest",
                fullColumn(118f, 120f, 0.4f, 0.8f, 0.5f, 20f, 0.1f, 0.8f, 0f, 0f, 0f, 0.6f, 0f),
                0.1f, 0.3f, 62f, 18421L, 0, 0, null, 0f));
        found.add(LandscapeMosaic.selectLandHabitat("forest",
                fullColumn(118f, 120f, 0.4f, 0.2f, 0.2f, 20f, 0.1f, 0.8f, 0f, 0f, 0f, 0.6f, -0.2f),
                0.5f, -0.4f, 62f, 18421L, 0, 0, null, 0f));
        found.add(LandscapeMosaic.selectLandHabitat("forest",
                fullColumn(118f, 120f, 0.4f, 0.2f, 0.3f, 20f, 0.1f, 0.8f, 0f, 0f, 0f, 0.6f, -0.2f),
                0.0f, -0.2f, 62f, 18421L, 0, 0, null, 0f));
        var missing = java.util.EnumSet.complementOf(found);
        assertTrue(missing.isEmpty(), "Unreachable TerraVista habitats: " + missing);
    }

    @Test
    void provinceBoundariesWarpOrganicallyAndRemainDeterministic() {
        var col = fullColumn(92f, 120f, 0.15f, 0.3f, 0.6f, 12f, 0.05f, 0f, 0f, 0f, 0f, 0.65f, 0f);
        var seen = new HashSet<SurfaceEcology.Habitat>();
        int transitions = 0;
        SurfaceEcology.Habitat prev = null;
        for (int x = -3072; x <= 3072; x += 32) {
            var h1 = LandscapeMosaic.selectLandHabitat("forest", col, 0.12f, 0.28f, 62f, 18421L, x, 256, null, 0f);
            var h2 = LandscapeMosaic.selectLandHabitat("forest", col, 0.12f, 0.28f, 62f, 18421L, x, 256, null, 0f);
            assertEquals(h1, h2, "Warped province selection must be deterministic");
            if (h1 != null) {
                seen.add(h1);
                if (prev != null && prev != h1) transitions++;
                prev = h1;
            }
        }
        assertTrue(seen.size() >= 3 && transitions >= 4,
                "Warped temperate forest transect should cross multiple floristic provinces with organic transitions: "
                        + seen + " transitions=" + transitions);
    }

    private static NaturalColumn fullColumn(float height, float waterDistance, float relief, float carbonate,
                                            float wetness, float localRelief, float terrainPosition,
                                            float tablelandTop, float tablelandCliff, float coastalCliff,
                                            float gorgeWall, float continentality, float rainShadow) {
        return new NaturalColumn(height, waterDistance, relief, carbonate, wetness, false,
                16, 0, 0, 16, 0, localRelief, terrainPosition, 0.08f, 0f, 0f,
                null, null, null, 0f, GeologicalWonders.Kind.NONE, 0f, Float.NaN,
                false, false, false, tablelandTop, tablelandCliff, coastalCliff, 0f,
                gorgeWall, continentality, rainShadow);
    }

    private static NaturalColumn column(float height, float carbonate, float position, float relief) {
        return new NaturalColumn(height, 120, 0.3f, carbonate, 0.7f, false, 16, 0, 0, 16, 0, relief, position);
    }
}

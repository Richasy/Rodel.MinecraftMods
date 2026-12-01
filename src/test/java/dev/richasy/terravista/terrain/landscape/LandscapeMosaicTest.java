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

    private static NaturalColumn column(float height, float carbonate, float position, float relief) {
        return new NaturalColumn(height, 120, 0.3f, carbonate, 0.7f, false, 16, 0, 0, 16, 0, relief, position);
    }
}

package dev.richasy.terravista.terrain.landscape;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Water.*;

class SurfaceEcologyTest {
    @Test
    void riversAndLakesFollowTheSurroundingClimateWithoutReplacingOceans() {
        var column = column(90, 0.4f, 0.6f, 0);
        assertEquals(COLD_RIVER, SurfaceEcology.select(column, -0.7f, 0.2f, 62, RIVER, 0.5f));
        assertEquals(TEMPERATE_RIVER, SurfaceEcology.select(column, 0, 0.2f, 62, RIVER, 0.5f));
        assertEquals(WARM_RIVER, SurfaceEcology.select(column, 0.7f, -0.6f, 62, RIVER, 0.5f));
        assertEquals(TROPICAL_RIVER, SurfaceEcology.select(column, 0.7f, 0.7f, 62, RIVER, 0.5f));
        assertEquals(CLEARWATER_LAKE, SurfaceEcology.select(column, 0, 0.2f, 62, LAKE, 0.5f));
        assertEquals(TROPICAL_LAKE, SurfaceEcology.select(column, 0.7f, 0.7f, 62, LAKE, 0.5f));
        assertNull(SurfaceEcology.select(column, 0.7f, 0.7f, 62, OCEAN, 0.5f));
        var gorgeCol = new NaturalColumn(90, 4, 0.2f, 0.4f, 0.6f, false, 16, 0, 0, 16, 0,
                20, -0.3f, 0.2f, 0, 0, null, null, null, 0,
                GeologicalWonders.Kind.NONE, 0, Float.NaN, false, false, false,
                0, 0, 0, 0, 0.65f, 0.5f, 0);
        assertEquals(CANYON_RIVER, SurfaceEcology.select(gorgeCol, 0.2f, -0.2f, 62, RIVER, 0.5f));
        assertEquals(GLACIAL_TARN, SurfaceEcology.select(column(130, 0.4f, 0.6f, 0), -0.3f, 0.2f, 62, LAKE, 0.5f));
    }

    @Test
    void wetlandsAndLimestoneUplandsRequireTheirActualHydrologyAndGeology() {
        assertEquals(REED_MARSH, SurfaceEcology.select(column(80, 0.5f, 0.9f, 8),
                0.2f, 0.7f, 62, LAND, 0.5f));
        assertNotEquals(REED_MARSH, SurfaceEcology.select(column(80, 0.5f, 0.9f, 500),
                0.2f, 0.7f, 62, LAND, 0.5f));
        assertEquals(LIMESTONE_HILLS, SurfaceEcology.select(column(130, 0.9f, 0.4f, 500),
                0.2f, 0, 62, LAND, 0.5f));
        assertNotEquals(LIMESTONE_HILLS, SurfaceEcology.select(column(130, 0.1f, 0.4f, 500),
                0.2f, 0, 62, LAND, 0.5f));
    }

    @Test
    void allHabitatFamiliesAreReachableAndTheSnowlineDoesNotBecomeTropicalWoodland() {
        var found = java.util.EnumSet.noneOf(SurfaceEcology.Habitat.class);
        for (float height : new float[]{70, 90, 110, 150, 200}) {
            for (float temperature : new float[]{-0.8f, -0.3f, 0, 0.3f, 0.8f}) {
                for (float moisture : new float[]{-0.7f, 0, 0.7f}) {
                    for (float distance : new float[]{8, 40, 100, 500}) {
                        for (float region : new float[]{0.2f, 0.5f, 0.8f}) {
                            for (var water : SurfaceEcology.Water.values()) {
                                for (float carbonate : new float[]{0.1f, 0.9f}) {
                                    var result = SurfaceEcology.select(column(height, carbonate,
                                            (moisture + 1) * 0.5f, distance), temperature, moisture, 62, water, region);
                                    if (result != null) found.add(result);
                                }
                            }
                        }
                    }
                }
            }
        }
        var legacy = java.util.EnumSet.allOf(SurfaceEcology.Habitat.class);
        for (var h : new SurfaceEcology.Habitat[]{WILDFLOWER_MEADOW, MIXED_WOODLAND, BIRCH_UPLANDS,
                PINE_FOOTHILLS, MISTY_WOODLAND, FLOODPLAIN_WOODLAND, REED_MARSH, ALPINE_MEADOW,
                ROCKY_UPLANDS, LIMESTONE_HILLS, DRY_SCRUBLAND, GOLDEN_SAVANNA, TROPICAL_WOODLAND,
                MONSOON_FOREST, SNOWY_PINE_WOODS, COASTAL_HEATH,
                COLD_RIVER, TEMPERATE_RIVER, WARM_RIVER, TROPICAL_RIVER,
                COLD_LAKE, CLEARWATER_LAKE, WARM_LAKE, TROPICAL_LAKE}) {
            assertTrue(found.contains(h), "Expected legacy SurfaceEcology habitat reachable: " + h);
        }
        assertNull(SurfaceEcology.select(column(220, 0.3f, 0.5f, 500),
                -0.8f, 0.3f, 62, LAND, 0.5f), "High frozen peaks should retain their native biome");
    }

    @Test
    void seedBasedRegionsAreContinuousAcrossNegativeCoordinateAndGridBoundaries() {
        for (int x : new int[]{-1024, -512, 0, 512, 1024}) {
            assertEquals(SurfaceEcology.region(42, x - 1, -3, 512),
                    SurfaceEcology.region(42, x, -3, 512), 0.001f);
        }
        assertNotEquals(SurfaceEcology.region(42, 900, -700, 512),
                SurfaceEcology.region(43, 900, -700, 512));
    }

    private static NaturalColumn column(float height, float carbonate, float wetness, float distance) {
        return new NaturalColumn(height, distance, Math.clamp((height - 80) / 140, 0, 1),
                carbonate, wetness, false, 16, 0, 0, 16, 0);
    }
}

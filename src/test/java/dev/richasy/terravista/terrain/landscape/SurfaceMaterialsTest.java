package dev.richasy.terravista.terrain.landscape;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceMaterials.Base.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceMaterials.Material.*;

class SurfaceMaterialsTest {
    @Test
    void mountainSpursExposeRockWhileAdjacentChutesKeepLooseTalus() {
        for (float exposure : new float[]{0.75f, -0.75f}) {
            var dry = new NaturalColumn(162, 200, 0.7f, 0.3f, 0.4f, false, 16, 0, 0, 16, 0,
                    66, 0.1f, 0.38f, 0, exposure, null, null);
            assertEquals(exposure > 0 ? EXPOSED_STONE : SurfaceMaterials.Material.GRAVEL,
                    SurfaceMaterials.select(dry, GRASS, 0, 0, 0, 162, 62, false, false));
            assertEquals(KEEP, SurfaceMaterials.select(dry, OTHER, 0, 0, 0, 162, 62, false, false));
            assertEquals(KEEP, SurfaceMaterials.select(dry, GRASS, 0, 0, 0, 162, 62, false, true));
        }
    }

    @Test
    void bendAndLocalGradeDistinguishAQuietTerraceFromACutBankEvenInAnElevatedValley() {
        var bar = new NaturalColumn(142, 1, 0.8f, 0.5f, 0.8f, false, 16, 0, 0, 16, 0, 36, -0.5f, 0.04f, 0.5f);
        var cliff = new NaturalColumn(142, 1, 0.8f, 0.5f, 0.8f, false, 16, 0, 0, 16, 0, 36, -0.5f, 0.2f, -0.5f);
        assertEquals(SILT, SurfaceMaterials.select(bar, GRASS, 0.1f, 0.4f, 0, 142, 141, false, true));
        assertEquals(EXPOSED_STONE, SurfaceMaterials.select(cliff, GRASS, 0.1f, 0.4f, 0, 142, 141, false, true));
        assertEquals(KEEP, SurfaceMaterials.select(cliff, OTHER, 0.1f, 0.4f, 0, 142, 141, false, true));
        assertEquals(KEEP, SurfaceMaterials.select(cliff, GRASS, 0.1f, 0.4f, 0, 142, 141, true, true));
    }

    @Test
    void bankMaterialsFollowClimateButDoNotPaintOceansOrEraseOreAndStructures() {
        var wet = column(0.9f, false);
        assertEquals(SAND, SurfaceMaterials.select(wet, SOIL, 0.7f, -0.5f, 0, 80, 80, false, true));
        assertEquals(SurfaceMaterials.Material.GRAVEL,
                SurfaceMaterials.select(wet, SOIL, -0.7f, 0.4f, 0, 80, 80, false, true));
        assertEquals(KEEP, SurfaceMaterials.select(wet, GRASS, 0.7f, -0.5f, 0, 80, 80, true, true));
        assertEquals(KEEP, SurfaceMaterials.select(wet, OTHER, 0.7f, -0.5f, 8, 72, 80, false, true));
        assertEquals(KEEP, SurfaceMaterials.select(wet, GRASS, 0.7f, -0.5f, 0, 90, 80, false, true));
    }

    @Test
    void wetAlluviumAndPeatDoNotReplaceDryGrassOrTheSeabed() {
        assertEquals(PEAT, SurfaceMaterials.select(column(0.9f, false), SOIL, 0.2f, 0.6f,
                1, 80, 80, false, true));
        assertEquals(SILT, SurfaceMaterials.select(column(0.6f, false), SOIL, 0.2f, 0.2f,
                1, 80, 80, false, true));
        assertEquals(SILT, SurfaceMaterials.select(column(0.6f, false), SurfaceMaterials.Base.GRAVEL, 0.2f, 0.2f,
                0, 80, 80, false, true));
        assertEquals(SILT, SurfaceMaterials.select(column(0.6f, false), STONE, 0.2f, 0.2f,
                0, 72, 80, false, true), "Quiet elevated lake beds need a thin sediment cover over bare rock");
        assertEquals(KEEP, SurfaceMaterials.select(column(0.6f, false), OTHER, 0.2f, 0.2f,
                0, 72, 80, false, true), "Sediment must not replace exposed ore or structures");
        assertEquals(KEEP, SurfaceMaterials.select(column(0.6f, false), GRASS, 0.2f, 0.2f,
                0, 81, 80, false, true));
        assertEquals(KEEP, SurfaceMaterials.select(column(0.9f, false), SOIL, 0.2f, 0.6f,
                1, 80, 80, true, true));
        assertEquals(KEEP, SurfaceMaterials.select(column(0.9f, false), SOIL, 0.2f, 0.6f,
                40, 40, 80, false, true), "Modern bank sediment must not replace deep clay or buried soil");
    }

    @Test
    void carbonateLayersWeatherNearTheSurfaceWithoutReplacingVolcanicOrDeepRock() {
        var karst = column(0.6f, false);
        assertEquals(WEATHERED_LIMESTONE, SurfaceMaterials.select(karst, STONE, 0.2f, 0, 6, 90, 62, false, false));
        assertEquals(LIMESTONE, SurfaceMaterials.select(karst, STONE, 0.2f, 0, 32, 64, 62, false, false));
        assertEquals(KEEP, SurfaceMaterials.select(karst, STONE, 0.2f, 0, 100, -4, 62, false, false));
        assertEquals(KEEP, SurfaceMaterials.select(column(0.6f, true), STONE, 0.2f, 0, 32, 64, 62, false, false));
    }

    private static NaturalColumn column(float wetness, boolean volcanic) {
        return new NaturalColumn(96, 4, 0.1f, 0.9f, wetness, volcanic, 16, 0, 0, 16, 0);
    }
}

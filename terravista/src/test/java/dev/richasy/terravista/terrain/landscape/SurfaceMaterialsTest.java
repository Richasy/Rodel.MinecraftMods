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
        assertEquals(SurfaceMaterials.Material.SAND, SurfaceMaterials.select(wet, SOIL, 0.7f, -0.5f, 0, 80, 80, false, true));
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

    @Test
    void steepSlopesExposeRockAndBiomeSurfacePaintingProducesNaturalSoilVariation() {
        var steep = new NaturalColumn(118, 120, 0.5f, 0.25f, 0.4f, false, 16, 0, 0, 16, 0,
                42, 0.2f, 0.52f, 0, 0, null, null);
        assertEquals(EXPOSED_STONE, SurfaceMaterials.paintBiomeSurface(
                SurfaceEcology.Habitat.MIXED_WOODLAND, steep, GRASS, 18421L, 40, 118, 40, 0, 63, 0.1f, 0.1f, false));
        var karstSteep = new NaturalColumn(118, 120, 0.5f, 0.85f, 0.4f, false, 16, 0, 0, 16, 0,
                42, 0.2f, 0.52f, 0, 0, null, null);
        var karstMat = SurfaceMaterials.paintBiomeSurface(
                SurfaceEcology.Habitat.KARST_TABLELAND, karstSteep, GRASS, 18421L, 40, 118, 40, 0, 63, 0.1f, 0.1f, false);
        assertTrue(karstMat == WEATHERED_LIMESTONE || karstMat == CALCITE);

        var gentle = new NaturalColumn(86, 120, 0.1f, 0.3f, 0.6f, false, 16, 0, 0, 16, 0,
                8, 0f, 0.05f, 0, 0, null, null);
        var autumnMats = java.util.EnumSet.noneOf(SurfaceMaterials.Material.class);
        for (int z = 0; z < 96; z += 4) {
            for (int x = 0; x < 96; x += 4) {
                autumnMats.add(SurfaceMaterials.paintBiomeSurface(
                        SurfaceEcology.Habitat.AUTUMNAL_WOODLAND, gentle, GRASS, 18421L, x, 86, z, 0, 63, 0.1f, 0.3f, false));
            }
        }
        assertTrue(autumnMats.contains(PODZOL) && autumnMats.contains(COARSE_DIRT) && autumnMats.contains(KEEP),
                "Autumnal woodland should blend podzol, coarse dirt and grass naturally: " + autumnMats);
    }

    @Test
    void everyDryMainlandHabitatProducesDistinctSurfaceMaterialPainting() {
        var gentle = new NaturalColumn(86, 120, 0.2f, 0.35f, 0.65f, false, 16, 0, 0, 16, 0,
                12, 0f, 0.14f, 0, 0, null, null);
        var sloped = new NaturalColumn(104, 120, 0.45f, 0.45f, 0.55f, false, 16, 0, 0, 16, 0,
                26, 0.1f, 0.30f, 0, 0, null, null);
        for (var habitat : SurfaceEcology.Habitat.values()) {
            if (habitat.water()) continue;
            var mats = java.util.EnumSet.noneOf(SurfaceMaterials.Material.class);
            for (int z = 0; z < 256; z += 4) {
                for (int x = 0; x < 256; x += 4) {
                    mats.add(SurfaceMaterials.paintBiomeSurface(
                            habitat, gentle, GRASS, 18421L, x, 86, z, 0, 63, 0.1f, 0.25f, false));
                    mats.add(SurfaceMaterials.paintBiomeSurface(
                            habitat, sloped, GRASS, 18421L, x, 104, z, 0, 63, 0.1f, 0.25f, false));
                }
            }
            mats.remove(KEEP);
            assertFalse(mats.isEmpty(),
                    "Dry mainland habitat " + habitat + " must paint natural surface material variation instead of uniform KEEP");
        }
    }

    private static NaturalColumn column(float wetness, boolean volcanic) {
        return new NaturalColumn(96, 4, 0.1f, 0.9f, wetness, volcanic, 16, 0, 0, 16, 0);
    }
}

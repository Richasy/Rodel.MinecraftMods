package dev.richasy.terravista.terrain.landscape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NaturalCavesTest {
    @Test
    void surfaceRoofClosesNoiseRavinesWithoutFillingDeepCavernsOrTheOutsideAir() {
        NaturalColumn column = column(0.9f, 0.8f, false, 16, 0, 16, 0);
        for (int y = 61; y <= 79; y++) {
            assertTrue(column.seal(-0.4f, y, 80) > 0, "Near-surface noise holes must have a rock roof");
        }
        assertEquals(-0.4f, column.seal(-0.4f, 20, 80), 0);
        assertTrue(column.seal(-0.4f, 90, 80) < 0);
    }

    @Test
    void aLocalizedEntranceReachesAChamberWithoutOpeningTheWholeRoof() {
        NaturalColumn tunnel = column(0.9f, 0.8f, false, 0, 77, 16, 0);
        assertTrue(tunnel.seal(0.4f, 77, 80) < 0);
        assertTrue(tunnel.seal(-0.4f, 65, 80) > 0,
                "A mouth must not turn the entire near-surface column into an open shaft");
        NaturalColumn room = column(0.9f, 0.8f, false, 16, 0, 0, 35);
        assertTrue(room.seal(0.4f, 35, 80) < 0);
        assertTrue(room.seal(-0.4f, 75, 80) > 0);
    }

    @Test
    void specialCaveHabitatsRequireMatchingCoverWaterAndGeology() {
        NaturalColumn wetCarbonate = column(1, 0.9f, false, 16, 0, 16, 0);
        NaturalColumn dryCarbonate = column(1, 0.1f, false, 16, 0, 16, 0);
        NaturalColumn crystalline = column(0.1f, 0.9f, false, 16, 0, 16, 0);
        NaturalColumn volcanic = column(0.1f, 0.2f, true, 16, 0, 16, 0);
        assertEquals(CaveHabitat.LUSH, CaveHabitat.select(wetCarbonate, 64, 0.3f, 0.5f, 0.25f));
        assertEquals(CaveHabitat.DRIPSTONE, CaveHabitat.select(dryCarbonate, 64, 0.6f, -0.8f, 0.25f));
        assertEquals(CaveHabitat.NONE, CaveHabitat.select(crystalline, 64, 0.3f, 0.5f, 0.25f));
        assertEquals(CaveHabitat.SULFUR, CaveHabitat.select(volcanic, 64, 0.3f, -0.4f, 0.25f));
        assertEquals(CaveHabitat.NONE, CaveHabitat.select(volcanic, 64, 0.3f, -0.4f, 0.25f, 1, false));
        assertEquals(CaveHabitat.NONE, CaveHabitat.select(wetCarbonate, 8, 0.3f, 0.5f, 0.25f));
        assertEquals(CaveHabitat.NONE, CaveHabitat.select(wetCarbonate, 64, 0.3f, 0.5f, 0));
    }

    @Test
    void sulfurHabitatRespectsAllowSulfurToggleWithoutSuppressingOtherHabitats() {
        NaturalColumn volcanicCarbonate = column(1, 0.9f, true, 16, 0, 16, 0);
        assertEquals(CaveHabitat.SULFUR, CaveHabitat.select(volcanicCarbonate, 64, 0.3f, 0.5f, 0.25f, 1, true));
        assertEquals(CaveHabitat.LUSH, CaveHabitat.select(volcanicCarbonate, 64, 0.3f, 0.5f, 0.25f, 1, false));
    }

    private static NaturalColumn column(float carbonate, float wetness, boolean volcanic,
                                         float tubeDistance, float tubeY, float roomDistance, float roomY) {
        return new NaturalColumn(80, 60, 0.4f, carbonate, wetness, volcanic,
                tubeDistance, tubeY, 1, roomDistance, roomY);
    }
}

package dev.richasy.terravista.terrain.landscape;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CaveMouthTest {
    @Test
    void visibleRockArchRetainsAThreeBlockWalkwayAndAStepwiseApproach() {
        var mouth = new CaveMouth(0, 80, 0, 0, 1, 4, false, 42);
        int previous = mouth.floor(-18);
        for (int step = -18; step <= 8; step++) {
            int floor = mouth.floor(step);
            assertTrue(Math.abs(floor - previous) <= 1, "The approach must be walkable without a vertical shaft");
            assertTrue(mouth.walkwayFloor(0, floor, step));
            for (int h = 1; h <= 3; h++) assertTrue(mouth.doorway(0, floor + h, step));
            previous = floor;
        }
        assertTrue(mouth.rock(4, 81, 4));
        assertTrue(mouth.rock(0, 82, 4), "The entrance should have a low visible bare-rock crown");
        assertFalse(mouth.rock(0, 86, 2), "Weathered outcrops should not become tall regular stone towers");
        assertTrue(mouth.erosion(5, -4) > mouth.erosion(20, -4));
        assertFalse(mouth.rock(20, 85, 0));
    }

    @Test
    void mouthProtectionRotatesWithTheActualTunnelAndDoesNotClearTheWholeForest() {
        var mouth = new CaveMouth(-10, 80, 5, 1, 0, 4, true, 42);
        assertTrue(mouth.protectsVegetation(-18, 5));
        assertTrue(mouth.protectsVegetation(-34, 5), "Tree crowns must not grow back over the extended approach");
        assertFalse(mouth.protectsVegetation(-44, 5));
        assertTrue(mouth.doorway(-10, mouth.floor(0) + 2, 5));
        assertFalse(mouth.protectsVegetation(-10, 25));
        assertEquals(mouth.y() + 3, mouth.shifted(3).y(), 0);
        assertEquals(mouth.floor(0) + 3, mouth.shifted(3).floor(0));
    }
}

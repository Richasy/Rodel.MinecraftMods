package dev.richasy.terravista.terrain;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HydraulicErosionTest {
    @Test
    void transportsSedimentDownhillWithoutLosingMaterialOrCreatingInvalidHeights() {
        int size = 49;
        float[] heights = new float[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                heights[z * size + x] = 100 + x * 0.4f + z * 0.2f;
            }
        }
        float[] before = heights.clone();
        HydraulicErosion.apply(heights, size, 123, 300);
        assertFalse(Arrays.equals(before, heights), "Erosion must actually alter the terrain");
        assertEquals(sum(before), sum(heights), 0.2, "Eroded sediment must be deposited, not silently deleted");
        for (float height : heights) {
            assertTrue(Float.isFinite(height) && height >= 64);
        }
        float[] repeated = before.clone();
        HydraulicErosion.apply(repeated, size, 123, 300);
        assertArrayEquals(heights, repeated);
    }

    @Test
    void leavesOceanAndRiverBedsUntouched() {
        float[] seabed = new float[33 * 33];
        Arrays.fill(seabed, 57);
        float[] before = seabed.clone();
        HydraulicErosion.apply(seabed, 33, 99, 200);
        assertArrayEquals(before, seabed);
    }

    private static double sum(float[] values) {
        double result = 0;
        for (float value : values) {
            result += value;
        }
        return result;
    }
}

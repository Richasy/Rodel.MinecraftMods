package dev.richasy.terravista.terrain.landscape;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TablelandReliefTest {
    @Test
    void tablelandsFormFlatToppedBenchesWithCliffsAndYieldToRiversAndMountains() {
        var relief = new TablelandRelief(18421);
        var sample = new TablelandRelief.Sample();
        int benches = 0;
        int cliffs = 0;
        float maxDelta = 0f;
        float benchX = Float.NaN, benchZ = Float.NaN;

        for (int z = -2400; z <= 2400; z += 48) {
            for (int x = -2400; x <= 2400; x += 48) {
                relief.evaluate(x, z, 0.72f, 0f, 0f, Float.POSITIVE_INFINITY, 36f, 200f,
                        84f, 63f, 280f, sample);
                assertTrue(Float.isFinite(sample.heightDelta) && sample.heightDelta >= 0f);
                assertTrue(sample.heightDelta <= 280f - 84f);
                if (sample.topWeight > 0.35f) {
                    benches++;
                    if (Float.isNaN(benchX)) { benchX = x; benchZ = z; }
                }
                if (sample.cliffStrength > 0.25f) cliffs++;
                maxDelta = Math.max(maxDelta, sample.heightDelta);
            }
        }

        assertTrue(benches > 50, "Expected continental tableland benches: " + benches);
        assertTrue(cliffs > 20, "Expected escarpment cliffs: " + cliffs);
        assertTrue(maxDelta >= 12f && maxDelta <= 48f, "Unexpected bench relief: " + maxDelta);

        // Must yield cleanly to routed rivers, lakes, mountains, and coastal waters.
        relief.evaluate(benchX, benchZ, 0.72f, 0f, 0f, 12f, 36f, 200f, 84f, 63f, 280f, sample);
        assertEquals(0f, sample.heightDelta, 0.001f, "Tablelands must yield to river channels");

        relief.evaluate(benchX, benchZ, 0.72f, 0.85f, 0f, Float.POSITIVE_INFINITY, 36f, 200f, 84f, 63f, 280f, sample);
        assertEquals(0f, sample.heightDelta, 0.001f, "Tablelands must yield to mountain cores");

        relief.evaluate(benchX, benchZ, 0.72f, 0f, 0f, Float.POSITIVE_INFINITY, 36f, 10f, 84f, 63f, 280f, sample);
        assertEquals(0f, sample.heightDelta, 0.001f, "Tablelands must yield to lakes");

        relief.evaluate(benchX, benchZ, 0.02f, 0f, 0f, Float.POSITIVE_INFINITY, 36f, 200f, 84f, 63f, 280f, sample);
        assertEquals(0f, sample.heightDelta, 0.001f, "Tablelands must stay inland");
    }
}

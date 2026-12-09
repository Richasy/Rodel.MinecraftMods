package io.github.richasy.hearthharvest.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CompostCalculatorTest {
    @Test
    void scalesProbabilityWithActivatorsWaterAndSunlight() {
        float baseOnly = CompostCalculator.computeAdvancementChance(0.05F, 0, false, false);
        float withWater = CompostCalculator.computeAdvancementChance(0.05F, 0, true, false);
        float withWaterSunAndActivators = CompostCalculator.computeAdvancementChance(0.05F, 6, true, true);

        assertEquals(0.05F, baseOnly, 1e-5F);
        assertTrue(withWater > baseOnly);
        assertTrue(withWaterSunAndActivators > withWater);
        assertTrue(withWaterSunAndActivators <= 1.0F);
    }

    @Test
    void clampsChanceAndComparatorSignalBounds() {
        assertEquals(0.50F, CompostCalculator.computeAdvancementChance(0.9F, 50, true, true), 1e-5F);
        assertEquals(8, CompostCalculator.comparatorSignal(0));
        assertEquals(1, CompostCalculator.comparatorSignal(CompostCalculator.MAX_STAGE));
    }
}

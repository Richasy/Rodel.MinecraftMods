package io.github.richasy.hearthharvest.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pure unit tests for the Backstabbing rear-hemisphere angle check and level-scaled damage boost. */
final class BackstabbingCalculatorTest {
    @Test
    void detectsAttackerBehindTargetAcrossCardinalDirections() {
        assertTrue(BackstabbingCalculator.isBehindTarget(0.0, 1.0, 0.0, -2.0, 0.0, 0.0));
        assertFalse(BackstabbingCalculator.isBehindTarget(0.0, 1.0, 0.0, 2.0, 0.0, 0.0));
        assertTrue(BackstabbingCalculator.isBehindTarget(1.0, 0.0, -1.0, 0.8, 0.0, 0.0));
        assertTrue(BackstabbingCalculator.isBehindTarget(1.0, 0.0, -1.0, -0.8, 0.0, 0.0));
        assertFalse(BackstabbingCalculator.isBehindTarget(0.0, 1.0, 2.0, 0.0, 0.0, 0.0));
        assertFalse(BackstabbingCalculator.isBehindTarget(0.0, 1.0, 0.0, 0.0, 0.0, 0.0));
        assertFalse(BackstabbingCalculator.isBehindTarget(0.0, 0.0, 0.0, -2.0, 0.0, 0.0));
    }

    @Test
    void scalesDamageByTwentyPercentPerLevel() {
        assertEquals(1.0F, BackstabbingCalculator.damageMultiplier(0), 1.0E-5F);
        assertEquals(1.2F, BackstabbingCalculator.damageMultiplier(1), 1.0E-5F);
        assertEquals(1.4F, BackstabbingCalculator.damageMultiplier(2), 1.0E-5F);
        assertEquals(1.6F, BackstabbingCalculator.damageMultiplier(3), 1.0E-5F);
        assertEquals(8.0F, BackstabbingCalculator.computeDamage(5.0F, 3), 1.0E-5F);
        assertEquals(5.0F, BackstabbingCalculator.computeDamage(5.0F, 0), 1.0E-5F);
        assertEquals(0.0F, BackstabbingCalculator.computeDamage(0.0F, 3), 1.0E-5F);
    }
}

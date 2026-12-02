package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class Phase2CalculatorsTest {
    @Test
    void fermentationCalculatorValidatesTemperatureWindowsAndSpeeds() {
        assertTrue(FermentationCalculator.isTemperatureCompatible(ThermalTier.AMBIENT, ThermalTier.AMBIENT, ThermalTier.WARM));
        assertTrue(FermentationCalculator.isTemperatureCompatible(ThermalTier.WARM, ThermalTier.AMBIENT, ThermalTier.WARM));
        assertFalse(FermentationCalculator.isTemperatureCompatible(ThermalTier.FRIGID, ThermalTier.AMBIENT, ThermalTier.WARM));
        assertFalse(FermentationCalculator.isTemperatureCompatible(null, ThermalTier.AMBIENT, ThermalTier.WARM));

        assertEquals(0, FermentationCalculator.computeFermentTicks(400, ThermalTier.SCORCHING, ThermalTier.FRIGID, ThermalTier.CHILLY, 1.0F));
        int idealTicks = FermentationCalculator.computeFermentTicks(400, ThermalTier.WARM, ThermalTier.AMBIENT, ThermalTier.SCORCHING, 1.0F);
        int edgeTicks = FermentationCalculator.computeFermentTicks(400, ThermalTier.AMBIENT, ThermalTier.AMBIENT, ThermalTier.SCORCHING, 1.0F);
        assertTrue(idealTicks < edgeTicks, "Center thermal tier should ferment faster than window edges");
        assertEquals(320, idealTicks);
        assertEquals(400, edgeTicks);
        assertEquals(160, FermentationCalculator.computeFermentTicks(400, ThermalTier.WARM, ThermalTier.AMBIENT, ThermalTier.SCORCHING, 2.0F));
    }

    @Test
    void cheeseAgingAndTipsyPotencyStackAndSoberCleanly() {
        // Flaxen cheese loves chilly cellars and stalls in heat
        assertTrue(FermentationCalculator.cheeseAgingMultiplier(ThermalTier.CHILLY, false) > 1.5F);
        assertEquals(0.0F, FermentationCalculator.cheeseAgingMultiplier(ThermalTier.WARM, false));
        // Scarlet cheese loves warmth and stalls in cold
        assertTrue(FermentationCalculator.cheeseAgingMultiplier(ThermalTier.WARM, true) > 1.5F);
        assertEquals(0.0F, FermentationCalculator.cheeseAgingMultiplier(ThermalTier.CHILLY, true));

        // Tipsy stacking & sobering
        assertEquals(0, FermentationCalculator.nextTipsyAmplifier(-1, 1));
        assertEquals(1, FermentationCalculator.nextTipsyAmplifier(0, 1));
        assertEquals(3, FermentationCalculator.nextTipsyAmplifier(2, 2));
        assertEquals(FermentationCalculator.MAX_TIPSY_AMPLIFIER, FermentationCalculator.nextTipsyAmplifier(3, 2));
        assertEquals(1, FermentationCalculator.soberTipsyAmplifier(2, 1));
        assertEquals(-1, FermentationCalculator.soberTipsyAmplifier(0, 1));
        assertEquals(-1, FermentationCalculator.soberTipsyAmplifier(-1, 1));
    }

    @Test
    void teaBushAndKettleBrewingFollowStageProgressionAndThermalScale() {
        assertEquals(TeaBushCalculator.TeaHarvestKind.NONE, TeaBushCalculator.harvestForAge(0));
        assertEquals(TeaBushCalculator.TeaHarvestKind.NONE, TeaBushCalculator.harvestForAge(1));
        assertEquals(TeaBushCalculator.TeaHarvestKind.GREEN, TeaBushCalculator.harvestForAge(2));
        assertEquals(TeaBushCalculator.TeaHarvestKind.YELLOW, TeaBushCalculator.harvestForAge(3));
        assertEquals(TeaBushCalculator.TeaHarvestKind.BLACK, TeaBushCalculator.harvestForAge(4));
        assertEquals(TeaBushCalculator.POST_HARVEST_AGE, TeaBushCalculator.ageAfterHarvest(3));
        assertEquals(0, TeaBushCalculator.ageAfterHarvest(0));

        assertEquals(0, TeaBushCalculator.computeKettleTicks(160, ThermalTier.AMBIENT, 1.0F));
        int warmTicks = TeaBushCalculator.computeKettleTicks(160, ThermalTier.WARM, 1.0F);
        int scorchingTicks = TeaBushCalculator.computeKettleTicks(160, ThermalTier.SCORCHING, 1.0F);
        assertTrue(warmTicks > scorchingTicks && scorchingTicks > 0, "Scorching heat must steep kettle faster than warm heat");
    }

    @Test
    void crabTrapEligibilityTimingAndWeightedRollsWorkDeterministically() {
        assertFalse(CrabTrapCalculator.isSubmergedEligible(false, 8));
        assertFalse(CrabTrapCalculator.isSubmergedEligible(true, 2));
        assertTrue(CrabTrapCalculator.isSubmergedEligible(true, 3));

        int plainTicks = CrabTrapCalculator.computeCatchTicks(600, false, false, 4);
        int baitedOceanTicks = CrabTrapCalculator.computeCatchTicks(600, true, true, 8);
        assertTrue(baitedOceanTicks < plainTicks / 2, "Bait + ocean + open water must substantially speed up catches");

        assertEquals(CrabTrapCalculator.CatchKind.CRAB, CrabTrapCalculator.rollCatch(0.0F, true, true));
        assertEquals(CrabTrapCalculator.CatchKind.KELP, CrabTrapCalculator.rollCatch(0.99F, false, false));
    }
}

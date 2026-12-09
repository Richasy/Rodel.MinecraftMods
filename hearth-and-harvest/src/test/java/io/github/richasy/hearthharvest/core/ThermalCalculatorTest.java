package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.thermal.HeatLevel;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pure domain tests for the 5-tier bidirectional thermal model and unified cook-time scaling. */
final class ThermalCalculatorTest {
    @Test
    void combinesDirectAndConductedSourcesCorrectly() {
        assertEquals(ThermalTier.WARM, ThermalCalculator.combineDirectAndConducted(ThermalTier.WARM, true, ThermalTier.FRIGID));
        assertEquals(ThermalTier.SCORCHING, ThermalCalculator.combineDirectAndConducted(ThermalTier.AMBIENT, true, ThermalTier.SCORCHING));
        assertEquals(ThermalTier.AMBIENT, ThermalCalculator.combineDirectAndConducted(ThermalTier.AMBIENT, false, ThermalTier.SCORCHING));
        assertEquals(ThermalTier.FRIGID, ThermalCalculator.combineDirectAndConducted(ThermalTier.AMBIENT, true, ThermalTier.FRIGID));
    }

    @Test
    void balancesDirectTierAgainstThreeByThreeNeighborhood() {
        assertEquals(ThermalTier.WARM, ThermalCalculator.sampleNeighborhood(ThermalTier.WARM, 0, 0, 0, 0));
        assertEquals(ThermalTier.SCORCHING, ThermalCalculator.sampleNeighborhood(ThermalTier.SCORCHING, 0, 0, 0, 0));
        assertEquals(ThermalTier.CHILLY, ThermalCalculator.sampleNeighborhood(ThermalTier.AMBIENT, 0, 2, 0, 0));
        assertEquals(ThermalTier.FRIGID, ThermalCalculator.sampleNeighborhood(ThermalTier.AMBIENT, 2, 0, 0, 0));
        assertEquals(ThermalTier.AMBIENT, ThermalCalculator.sampleNeighborhood(ThermalTier.WARM, 1, 0, 0, 0));
        assertEquals(ThermalTier.CHILLY, ThermalCalculator.sampleNeighborhood(ThermalTier.WARM, 2, 0, 0, 0));
        assertEquals(ThermalTier.SCORCHING, ThermalCalculator.sampleNeighborhood(ThermalTier.WARM, 0, 0, 2, 0));
    }

    @Test
    void scalesCookTicksAndMapsLegacyHeatLevels() {
        assertEquals(200, ThermalCalculator.computeCookTicks(200, ThermalTier.WARM, 1.0F, 1.0F));
        assertEquals(100, ThermalCalculator.computeCookTicks(200, ThermalTier.SCORCHING, 1.0F, 1.0F));
        assertEquals(74, ThermalCalculator.computeCookTicks(200, ThermalTier.SCORCHING, 1.0F, 1.35F));
        assertEquals(1, ThermalCalculator.computeCookTicks(10, ThermalTier.SCORCHING, 10.0F, 2.0F));

        assertEquals(ThermalTier.WARM, HeatLevel.HEATED.toThermalTier());
        assertEquals(ThermalTier.SCORCHING, HeatLevel.SUPERHEATED.toThermalTier());
        assertEquals(HeatLevel.COLD, HeatLevel.fromThermalTier(ThermalTier.FRIGID));
        assertEquals(HeatLevel.SUPERHEATED, HeatLevel.fromThermalTier(ThermalTier.SCORCHING));
    }
}

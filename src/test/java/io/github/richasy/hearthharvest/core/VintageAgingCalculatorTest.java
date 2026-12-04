package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class VintageAgingCalculatorTest {
    @Test
    void chillyCellarsAgeFastestWhileHeatPausesMaturation() {
        float chilly = VintageAgingCalculator.cellarAgingRate(ThermalTier.CHILLY);
        float frigid = VintageAgingCalculator.cellarAgingRate(ThermalTier.FRIGID);
        float ambient = VintageAgingCalculator.cellarAgingRate(ThermalTier.AMBIENT);
        assertTrue(chilly > frigid && frigid > ambient && ambient > 0.0F);
        assertEquals(0.0F, VintageAgingCalculator.cellarAgingRate(ThermalTier.WARM));
        assertEquals(0.0F, VintageAgingCalculator.cellarAgingRate(ThermalTier.SCORCHING));
    }

    @Test
    void advancesThroughFreshAgedAndReserveTiersAndCapsCleanly() {
        assertEquals(VintageTier.FRESH, VintageAgingCalculator.tierForProgress(0.0F));
        assertEquals(VintageTier.FRESH, VintageAgingCalculator.tierForProgress(5999.0F));
        assertEquals(VintageTier.AGED, VintageAgingCalculator.tierForProgress(6000.0F));
        assertEquals(VintageTier.RESERVE, VintageAgingCalculator.tierForProgress(18000.0F));

        assertEquals(50, VintageAgingCalculator.progressPercentToNextTier(3000.0F));
        assertEquals(50, VintageAgingCalculator.progressPercentToNextTier(12000.0F));
        assertEquals(100, VintageAgingCalculator.progressPercentToNextTier(18000.0F));

        float progressed = VintageAgingCalculator.advanceAgingProgress(17999.5F, ThermalTier.CHILLY, 2.0F);
        assertEquals(VintageAgingCalculator.TICKS_TO_RESERVE, progressed, 1e-4F);
    }

    @Test
    void agingSoftensTipsyWhileExtendingBeneficialBuffs() {
        assertEquals(2400, VintageAgingCalculator.scaledTipsyDuration(2400, VintageTier.FRESH));
        assertEquals(1560, VintageAgingCalculator.scaledTipsyDuration(2400, VintageTier.AGED));
        assertEquals(960, VintageAgingCalculator.scaledTipsyDuration(2400, VintageTier.RESERVE));

        assertEquals(1, VintageAgingCalculator.scaledTipsyPotency(1, VintageTier.AGED));
        assertEquals(0, VintageAgingCalculator.scaledTipsyPotency(1, VintageTier.RESERVE));
        assertEquals(1, VintageAgingCalculator.scaledTipsyPotency(2, VintageTier.RESERVE));

        assertEquals(3600, VintageAgingCalculator.scaledPositiveDuration(3600, VintageTier.FRESH));
        assertEquals(4860, VintageAgingCalculator.scaledPositiveDuration(3600, VintageTier.AGED));
        assertEquals(6300, VintageAgingCalculator.scaledPositiveDuration(3600, VintageTier.RESERVE));
        assertEquals(12000, VintageAgingCalculator.scaledPositiveDuration(10000, VintageTier.RESERVE));
    }

    @Test
    void tabletopSeasoningLookupRoundTripsAllCuratedCondiments() {
        assertEquals(4, TabletopSeasoning.values().length);
        for (TabletopSeasoning s : TabletopSeasoning.values()) {
            assertEquals(s, TabletopSeasoning.fromName(s.serializedName()));
            assertEquals(s, TabletopSeasoning.fromItemId(s.itemId()));
            assertTrue(s.bonusNutrition() >= 1);
        }
        assertNull(TabletopSeasoning.fromName("unknown"));
    }
}

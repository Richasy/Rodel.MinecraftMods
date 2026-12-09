package io.github.richasy.hearthharvest.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class TableBanquetCalculatorTest {
    @Test
    void doesNotTriggerBelowMinimumVariety() {
        var single = TableBanquetCalculator.evaluateSpread(1, 1, false, 3);
        assertFalse(single.triggersBanquet());
        assertEquals(TableBanquetCalculator.BanquetTier.NONE, single.tier());

        var sameCategory = TableBanquetCalculator.evaluateSpread(4, 1, false, 3);
        assertFalse(sameCategory.triggersBanquet());
        assertEquals(TableBanquetCalculator.BanquetTier.NONE, sameCategory.tier());

        var pairOnly = TableBanquetCalculator.evaluateSpread(2, 2, false, 3);
        assertFalse(pairOnly.triggersBanquet());
    }

    @Test
    void escalatesThroughCozyHomesteadAndGrandFeastTiers() {
        var cozy = TableBanquetCalculator.evaluateSpread(3, 2, false, 3);
        assertTrue(cozy.triggersBanquet());
        assertEquals(TableBanquetCalculator.BanquetTier.COZY_MEAL, cozy.tier());
        assertEquals(0, cozy.banquetAmplifier());

        var homestead = TableBanquetCalculator.evaluateSpread(3, 3, false, 3);
        assertTrue(homestead.triggersBanquet());
        assertEquals(TableBanquetCalculator.BanquetTier.HOMESTEAD_BANQUET, homestead.tier());
        assertTrue(homestead.banquetDurationTicks() > cozy.banquetDurationTicks());

        var grandByCenterpiece = TableBanquetCalculator.evaluateSpread(3, 3, true, 3);
        assertEquals(TableBanquetCalculator.BanquetTier.GRAND_FEAST, grandByCenterpiece.tier());
        assertEquals(1, grandByCenterpiece.banquetAmplifier());

        var grandByCategories = TableBanquetCalculator.evaluateSpread(4, 4, false, 3);
        assertEquals(TableBanquetCalculator.BanquetTier.GRAND_FEAST, grandByCategories.tier());
        assertTrue(grandByCategories.banquetDurationTicks() > grandByCenterpiece.banquetDurationTicks());
    }

    @Test
    void capsCompanionShareAndBuffExtensionSafely() {
        assertEquals(0, TableBanquetCalculator.companionShareDuration(0));
        assertEquals(200, TableBanquetCalculator.companionShareDuration(200));
        assertEquals(2340, TableBanquetCalculator.companionShareDuration(3600));

        assertEquals(0, TableBanquetCalculator.extendExistingBuffDuration(0, 600));
        assertEquals(4200, TableBanquetCalculator.extendExistingBuffDuration(3600, 600));
        assertEquals(12000, TableBanquetCalculator.extendExistingBuffDuration(11800, 1200));
    }
}

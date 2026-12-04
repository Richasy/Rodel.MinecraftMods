package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.config.HearthConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ScenarioEffectCalculatorTest {
    @Test
    void respectsMasterSwitchAndIndividualScenarioEffectToggles() {
        var allOn = HearthConfig.ScenarioEffectsConfig.DEFAULTS;
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(allOn, ScenarioEffectCalculator.KEY_SEA_STRIDE));
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(allOn, ScenarioEffectCalculator.KEY_ANGLER_INSTINCT));
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(allOn, ScenarioEffectCalculator.KEY_HEARTH_WARMTH));
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(allOn, ScenarioEffectCalculator.KEY_VOID_GRACE));
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(allOn, ScenarioEffectCalculator.KEY_ARTISAN_REACH));

        var masterOff = new HearthConfig.ScenarioEffectsConfig(false, 1.0F, true, true, true, true, true);
        assertFalse(ScenarioEffectCalculator.isEffectEnabled(masterOff, ScenarioEffectCalculator.KEY_SEA_STRIDE));
        assertFalse(ScenarioEffectCalculator.isEffectEnabled(masterOff, ScenarioEffectCalculator.KEY_VOID_GRACE));

        var partial = new HearthConfig.ScenarioEffectsConfig(true, 1.5F, false, true, false, true, false);
        assertFalse(ScenarioEffectCalculator.isEffectEnabled(partial, ScenarioEffectCalculator.KEY_SEA_STRIDE));
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(partial, ScenarioEffectCalculator.KEY_ANGLER_INSTINCT));
        assertFalse(ScenarioEffectCalculator.isEffectEnabled(partial, ScenarioEffectCalculator.KEY_HEARTH_WARMTH));
        assertTrue(ScenarioEffectCalculator.isEffectEnabled(partial, ScenarioEffectCalculator.KEY_VOID_GRACE));
        assertFalse(ScenarioEffectCalculator.isEffectEnabled(partial, ScenarioEffectCalculator.KEY_ARTISAN_REACH));
    }

    @Test
    void scalesDurationsSafelyWithinBounds() {
        assertEquals(3600, ScenarioEffectCalculator.scaleDurationTicks(3600, 1.0F));
        assertEquals(5400, ScenarioEffectCalculator.scaleDurationTicks(3600, 1.5F));
        assertEquals(900, ScenarioEffectCalculator.scaleDurationTicks(3600, 0.01F)); // clamped to 0.25x
        assertEquals(10800, ScenarioEffectCalculator.scaleDurationTicks(3600, 10.0F)); // clamped to 3.0x
        assertEquals(20, ScenarioEffectCalculator.scaleDurationTicks(30, 0.25F)); // floor 20 ticks
        assertEquals(0, ScenarioEffectCalculator.scaleDurationTicks(0, 1.0F));
        assertEquals(3600, ScenarioEffectCalculator.scaleDurationTicks(3600, Float.NaN));
    }

    @Test
    void anglerInstinctWidensReelingSweetZoneAndBoostsRareVariants() {
        var species = FishSpeciesCatalog.byId("hearthharvest:bluefin_tuna").orElseThrow();
        var base = ReelTensionCalculator.createInitial(species, RodTackleSpec.EMPTY, false, 0.5F);
        float bonus = ScenarioEffectCalculator.anglerInstinctSweetZoneBonus(0);
        var boosted = ReelTensionCalculator.createInitial(species, RodTackleSpec.EMPTY, false, 0.5F, bonus);

        assertTrue(boosted.barWidth() > base.barWidth(), "Angler's Instinct must widen sweet zone");
        assertTrue(ScenarioEffectCalculator.anglerInstinctSweetZoneBonus(1) > bonus);
        assertTrue(ScenarioEffectCalculator.anglerInstinctRareVariantBonus(0) > 0.0F);
        assertTrue(ScenarioEffectCalculator.anglerInstinctRareVariantBonus(1) > ScenarioEffectCalculator.anglerInstinctRareVariantBonus(0));
    }

    @Test
    void hearthWarmthHealsNearHeatAndQuenchesOnlyNonLavaFire() {
        assertTrue(ScenarioEffectCalculator.hearthWarmthShouldHeal(100, true, 14.0F, 20.0F));
        assertFalse(ScenarioEffectCalculator.hearthWarmthShouldHeal(100, false, 14.0F, 20.0F));
        assertFalse(ScenarioEffectCalculator.hearthWarmthShouldHeal(100, true, 20.0F, 20.0F));
        assertFalse(ScenarioEffectCalculator.hearthWarmthShouldHeal(80, true, 14.0F, 20.0F));

        assertTrue(ScenarioEffectCalculator.hearthWarmthShouldQuenchFire(true, false));
        assertFalse(ScenarioEffectCalculator.hearthWarmthShouldQuenchFire(true, true));
        assertFalse(ScenarioEffectCalculator.hearthWarmthShouldQuenchFire(false, false));
    }

    @Test
    void seaStrideRestoresGentleUnderwaterAirSupply() {
        assertEquals(153, ScenarioEffectCalculator.seaStrideRestoredAir(150, 300, true, 0));
        assertEquals(300, ScenarioEffectCalculator.seaStrideRestoredAir(299, 300, true, 0));
        assertEquals(150, ScenarioEffectCalculator.seaStrideRestoredAir(150, 300, false, 0));
    }
}

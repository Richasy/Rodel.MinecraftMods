package io.github.richasy.hearthharvest.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BrothColorCalculatorTest {
    @Test
    void hidesBrothWhenEmptyAndShowsRichColorForFinishedMeal() {
        var empty = BrothColorCalculator.resolveLiveBroth(0xC93822, false, false, 0.0F, false);
        assertFalse(empty.isVisible());

        var finished = BrothColorCalculator.resolveLiveBroth(0xC93822, true, false, 0.0F, false);
        assertTrue(finished.isVisible());
        assertEquals(0xC93822, finished.rgb());
        assertTrue(finished.alpha() >= 220);
        assertEquals((finished.alpha() << 24) | 0xC93822, finished.packedArgb());
    }

    @Test
    void transitionsSmoothlyFromSimmeringWaterToDishColorDuringCooking() {
        int dishRed = 0xC93822;
        var early = BrothColorCalculator.resolveLiveBroth(dishRed, false, true, 0.0F, true);
        var mid = BrothColorCalculator.resolveLiveBroth(dishRed, false, true, 0.5F, true);
        var late = BrothColorCalculator.resolveLiveBroth(dishRed, false, true, 1.0F, true);

        assertTrue(early.isVisible() && mid.isVisible() && late.isVisible());
        assertEquals(dishRed, late.rgb());
        int earlyRed = (early.rgb() >> 16) & 0xFF;
        int midRed = (mid.rgb() >> 16) & 0xFF;
        int lateRed = (late.rgb() >> 16) & 0xFF;
        assertTrue(earlyRed < midRed && midRed < lateRed, "Broth should warm steadily toward dish red");
        assertTrue(early.alpha() < late.alpha());
    }

    @Test
    void softensBrothColorForAppetizingSteamWisps() {
        int darkStew = 0x7A3E24;
        int steam = BrothColorCalculator.steamTintRgb(darkStew);
        int stewLum = ((darkStew >> 16) & 0xFF) + ((darkStew >> 8) & 0xFF) + (darkStew & 0xFF);
        int steamLum = ((steam >> 16) & 0xFF) + ((steam >> 8) & 0xFF) + (steam & 0xFF);
        assertTrue(steamLum > stewLum, "Steam tint should be lighter than dark stew broth");
        assertEquals(0xEAE6DF, BrothColorCalculator.steamTintRgb(-1));
    }
}

package io.github.richasy.hearthharvest.api;

import io.github.richasy.hearthharvest.api.thermal.HeatLevel;
import io.github.richasy.hearthharvest.core.ChanceMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class HeatLevelAndChanceResultTest {
    @Test
    void heatLevelOrderingAndHeatedPredicate() {
        assertFalse(HeatLevel.COLD.isHeated());
        assertTrue(HeatLevel.HEATED.isHeated());
        assertTrue(HeatLevel.SUPERHEATED.isHeated());
        assertEquals(0.0F, HeatLevel.COLD.speedMultiplier(), 1e-5F);
        assertEquals(1.0F, HeatLevel.HEATED.speedMultiplier(), 1e-5F);
        assertEquals(2.0F, HeatLevel.SUPERHEATED.speedMultiplier(), 1e-5F);
        assertEquals(HeatLevel.SUPERHEATED, HeatLevel.max(HeatLevel.HEATED, HeatLevel.SUPERHEATED));
        assertEquals(HeatLevel.HEATED, HeatLevel.max(HeatLevel.COLD, HeatLevel.HEATED));
    }

    @Test
    void chanceResultFortuneScalingClampsCorrectly() {
        assertEquals(1.0F, ChanceMath.effectiveChance(1.0F, 0), 1e-5F);
        assertEquals(0.5F, ChanceMath.effectiveChance(0.2F, 3), 1e-5F);
        assertEquals(1.0F, ChanceMath.effectiveChance(0.8F, 5), 1e-5F);
        assertEquals(0.0F, ChanceMath.effectiveChance(-0.2F, 0), 1e-5F);
    }
}

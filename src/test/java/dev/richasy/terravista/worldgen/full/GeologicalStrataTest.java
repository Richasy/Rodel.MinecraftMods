package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.terrain.landscape.IslandRelief;
import java.util.EnumSet;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class GeologicalStrataTest {
    @Test
    void v6IslandStrataAvoidsPeriod16WallpaperAndAddsBasaltColumns() {
        // Check a 112-block vertical cliff profile: aperiodic strata must not repeat identically every 16 blocks.
        int exactPeriod16Matches = 0;
        int totalPairs = 0;
        var cliffBlocks = EnumSet.noneOf(GeologicalStrata.Rock.class);
        for (int y = 64; y < 160; y++) {
            var a = GeologicalStrata.islandV6Rock(IslandRelief.Skin.CLIFF, 42, y, -19, 0, 62);
            var b = GeologicalStrata.islandV6Rock(IslandRelief.Skin.CLIFF, 42, y + 16, -19, 0, 62);
            assertNotNull(a);
            assertNotNull(b);
            cliffBlocks.add(a);
            totalPairs++;
            if (a == b) exactPeriod16Matches++;
        }
        assertTrue(cliffBlocks.size() >= 4, "Cliff should expose rich sedimentary lithology: " + cliffBlocks);
        assertTrue(exactPeriod16Matches < totalPairs * 0.72,
                "Non-periodic strata must not repeat cleanly with period 16: " + exactPeriod16Matches + "/" + totalPairs);

        // Volcanic rock must vary laterally via columnar basalt jointing even at constant Y.
        var volcanicBlocks = EnumSet.noneOf(GeologicalStrata.Rock.class);
        int lateralChanges = 0;
        GeologicalStrata.Rock prev = null;
        for (int x = 0; x < 64; x++) {
            var st = GeologicalStrata.islandV6Rock(IslandRelief.Skin.VOLCANIC_ROCK, x, 92, 15, 0, 62);
            assertNotNull(st);
            volcanicBlocks.add(st);
            if (prev != null && prev != st) lateralChanges++;
            prev = st;
        }
        assertTrue(volcanicBlocks.size() >= 3 && lateralChanges >= 12,
                "Volcanic cliffs should show lateral columnar basalt joints: blocks=" + volcanicBlocks + " changes=" + lateralChanges);
    }

    @Test
    void warpedHorizonRemainsSmoothFarFromOrigin() {
        // Strata must remain gentle tilted beds even 15,000 blocks from spawn, not steep confetti.
        double sumGrad = 0;
        int steep = 0;
        int samples = 256;
        for (int x = 15_000; x < 15_000 + samples; x++) {
            float d = Math.abs(GeologicalStrata.warpedHorizon(x + 1, 100, -12_400, 1.0f)
                    - GeologicalStrata.warpedHorizon(x, 100, -12_400, 1.0f));
            sumGrad += d;
            if (d > 1.2f) steep++;
        }
        double meanGrad = sumGrad / samples;
        assertTrue(meanGrad < 0.45, "Far-from-origin strata dip should stay gentle, got meanGrad=" + meanGrad);
        assertTrue(steep <= 12, "Only narrow fault throws should jump steeply, got steep=" + steep);
    }
}


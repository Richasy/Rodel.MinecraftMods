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

    @Test
    void v6IslandBeachesMixCoherentSandAndGravelZones() {
        int ridgeSand = 0, ridgeGravel = 0, ridgeRuns = 0;
        int keySand = 0, keyGravel = 0;
        int shelteredGravel = 0, exposedGravel = 0;
        int waterlineGravel = 0, upperBermGravel = 0;
        GeologicalStrata.Rock prev = null;
        for (int z = -120; z <= 120; z += 4) {
            for (int x = -120; x <= 120; x += 4) {
                var ridge = GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.FOLDED_RIDGE, 0.65f, x, 64, z, 0, 62);
                if (ridge == GeologicalStrata.Rock.SAND) ridgeSand++;
                else if (ridge == GeologicalStrata.Rock.GRAVEL) ridgeGravel++;
                else fail("Unexpected beach surface rock: " + ridge);
                if (prev != null && prev == ridge) ridgeRuns++;
                prev = ridge;

                var key = GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.SAND_KEY, 0.65f, x, 64, z, 0, 62);
                if (key == GeologicalStrata.Rock.SAND) keySand++;
                else if (key == GeologicalStrata.Rock.GRAVEL) keyGravel++;

                if (GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.FOLDED_RIDGE, 0.1f, x, 64, z, 0, 62)
                        == GeologicalStrata.Rock.GRAVEL) shelteredGravel++;
                if (GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.FOLDED_RIDGE, 0.9f, x, 64, z, 0, 62)
                        == GeologicalStrata.Rock.GRAVEL) exposedGravel++;
                if (GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.FOLDED_RIDGE, 0.55f, x, 63, z, 0, 62)
                        == GeologicalStrata.Rock.GRAVEL) waterlineGravel++;
                if (GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.FOLDED_RIDGE, 0.55f, x, 67, z, 0, 62)
                        == GeologicalStrata.Rock.GRAVEL) upperBermGravel++;

                var sub = GeologicalStrata.islandV6Rock(IslandRelief.Skin.SAND, IslandRelief.Kind.FOLDED_RIDGE, 0.7f, x, 61, z, 3, 62);
                assertTrue(sub != GeologicalStrata.Rock.SAND && sub != GeologicalStrata.Rock.GRAVEL,
                        "Sub-surface depthY>=3 under beach must stay solid non-falling stone/sandstone: " + sub);
            }
        }
        int total = ridgeSand + ridgeGravel;
        double ridgeGravelRatio = ridgeGravel / (double) total;
        double keyGravelRatio = keyGravel / (double) (keySand + keyGravel);
        assertTrue(ridgeGravelRatio >= 0.08 && ridgeGravelRatio <= 0.35,
                "Rocky island beach should stay predominantly sand with natural gravel pockets: gravelRatio=" + ridgeGravelRatio);
        assertTrue(keyGravelRatio >= 0.03 && keyGravelRatio < ridgeGravelRatio,
                "Sand key should remain much sandier than rocky islands with restrained gravel pockets: key="
                        + keyGravelRatio + " ridge=" + ridgeGravelRatio);
        assertTrue(exposedGravel > shelteredGravel * 2,
                "Exposed windward beaches should hold noticeably more shingle/gravel than sheltered coves: exposed="
                        + exposedGravel + " sheltered=" + shelteredGravel);
        assertTrue(waterlineGravel > upperBermGravel,
                "Wave-washed waterline swash should hold more shingle than dry upper beach berms: waterline="
                        + waterlineGravel + " upper=" + upperBermGravel);
        assertTrue(ridgeRuns > total * 0.70,
                "Sand and gravel must form coherent multi-block beach stretches rather than noisy speckles: runs="
                        + ridgeRuns + "/" + total);
    }
}


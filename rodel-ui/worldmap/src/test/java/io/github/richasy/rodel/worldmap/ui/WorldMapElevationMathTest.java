package io.github.richasy.rodel.worldmap.ui;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification for terrain-anchored WorldMap &amp; minimap vertical framing across
 * grounded walking, Creative flight at high altitude, hills/cliffs, canopies, and cutaway mode.
 */
final class WorldMapElevationMathTest {
    @Test
    void minimapAnchorStaysGroundedOnFlatTerrainRegardlessOfCreativeFlightAltitude() {
        int[] flat64 = new int[120];
        Arrays.fill(flat64, 64);

        double groundedAnchor = WorldMapElevationMath.computeMedallionAnchorY(flat64, flat64.length, 64.0, true, false, 69, 64.0);
        double lowFlightAnchor = WorldMapElevationMath.computeMedallionAnchorY(flat64, flat64.length, 64.0, true, false, 90, 85.0);
        double highFlightAnchor = WorldMapElevationMath.computeMedallionAnchorY(flat64, flat64.length, 64.0, true, false, 260, 255.0);

        assertEquals(64.0, groundedAnchor, 1e-4);
        assertEquals(64.0, lowFlightAnchor, 1e-4);
        assertEquals(64.0, highFlightAnchor, 1e-4);
    }

    @Test
    void minimapAnchorFramesRollingHillsInsidePlinthWithoutClippingValleys() {
        int[] hills = new int[100];
        for (int i = 0; i < 100; i++) {
            hills[i] = 64 + (i * 16) / 99; // 64..80 inclusive
        }
        double anchor = WorldMapElevationMath.computeMedallionAnchorY(hills, hills.length, 74.0, true, false, 155, 150.0);
        // Valley (p20 ~= 67.2) must sit above the plinth clip plane (-5.35), and hilltops (80) stay inside frame.
        assertTrue(64.0 - anchor >= -5.35, "Lower slope should sit above plinth clip floor, got relY=" + (64.0 - anchor));
        assertTrue(80.0 - anchor <= 13.0, "Hilltops should stay comfortably within medallion headroom, got relY=" + (80.0 - anchor));
    }

    @Test
    void minimapAnchorFallsBackCleanlyOverEmptyEndVoid() {
        double anchor = WorldMapElevationMath.computeMedallionAnchorY(new int[0], 0, 0.0, false, false, 125, 120.0);
        assertEquals(120.0, anchor, 1e-4);
    }

    @Test
    void minimapPlayerDisplayGroundsNormallyAndTethersAirborneCreativeFlight() {
        WorldMapElevationMath.PlayerVerticalPose grounded = WorldMapElevationMath.computeMinimapPlayerDisplay(
            64.0, 64.0, 64.0, true, 64.0
        );
        assertEquals(0.0f, grounded.figureRelY(), 1e-3f);
        assertFalse(grounded.showTether());

        WorldMapElevationMath.PlayerVerticalPose flyingHigh = WorldMapElevationMath.computeMinimapPlayerDisplay(
            220.0, 64.0, 64.0, true, 64.0
        );
        assertTrue(flyingHigh.showTether(), "Airborne player should display vertical altitude tether");
        assertEquals(0.0f, flyingHigh.groundRelY(), 1e-3f);
        assertTrue(
            flyingHigh.figureRelY() > 4.0f && flyingHigh.figureRelY() <= 11.5f,
            "Flying minifigure must hover visibly above terrain while staying inside medallion frustum, got " + flyingHigh.figureRelY()
        );

        // Flying above a tall tree canopy should clear the canopy crown cleanly.
        WorldMapElevationMath.PlayerVerticalPose aboveCanopy = WorldMapElevationMath.computeMinimapPlayerDisplay(
            74.0, 64.0, 71.0, true, 64.0
        );
        assertTrue(aboveCanopy.showTether());
        assertTrue(aboveCanopy.figureRelY() >= 7.5f, "Figure flying above canopy should hover above crown, got " + aboveCanopy.figureRelY());
    }

    @Test
    void fullscreenFocusAndPlayerDisplayStayConnectedToTerrainAtHighAltitude() {
        int[] terrain = new int[49];
        Arrays.fill(terrain, 68);
        double focusY = WorldMapElevationMath.computeFullscreenFocusY(terrain, terrain.length, 68.0, true, false, 240, 235.0);
        assertEquals(68.0, focusY, 1e-4);

        WorldMapElevationMath.PlayerVerticalPose flying = WorldMapElevationMath.computeFullscreenPlayerDisplay(
            235.0, 68.0, true, focusY, 68f
        );
        assertTrue(flying.showTether());
        assertEquals(0.0f, flying.groundRelY(), 1e-3f);
        assertTrue(
            flying.figureRelY() > 10.0f && flying.figureRelY() <= 30.0f,
            "Fullscreen airborne minifigure should stay softly capped within view frustum, got " + flying.figureRelY()
        );
    }

    @Test
    void smoothAnchorDampsSmallChangesAndSnapsOnTeleportsOrReducedMotion() {
        assertEquals(80.0, WorldMapElevationMath.smoothAnchorY(0.0, 80.0, 0.016f, false, false), 1e-4);
        assertEquals(80.0, WorldMapElevationMath.smoothAnchorY(64.0, 80.0, 0.016f, true, true), 1e-4);
        assertEquals(180.0, WorldMapElevationMath.smoothAnchorY(64.0, 180.0, 0.016f, true, false), 1e-4);
        double stepped = WorldMapElevationMath.smoothAnchorY(64.0, 74.0, 0.05f, true, false);
        assertTrue(stepped > 64.0 && stepped < 74.0, "Normal step should smooth monotonically, got " + stepped);
    }
}

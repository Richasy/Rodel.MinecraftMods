package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.tools.PlacementDragGuard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PlacementDragGuardTest {
    @Test
    void rejectsShallowRoofEaveAnglesEvenWhenDraggedLongAndFar() {
        assertFalse(PlacementDragGuard.isSafePlaneRay(0.0));
        assertFalse(PlacementDragGuard.isSafePlaneRay(0.05));
        assertFalse(PlacementDragGuard.isSafePlaneRay(-0.12));
        assertFalse(PlacementDragGuard.isSafePlaneRay(0.21));
        assertFalse(PlacementDragGuard.shouldActivateContinuousDrag(48.0, 12.0, 500L, -0.08));
        assertTrue(PlacementDragGuard.isSafePlaneRay(-0.25));
    }

    @Test
    void rejectsFastLightClicksAndSmallHandTremor() {
        // Steep overhead ray, but short hold (<140ms) -> single click only.
        assertFalse(PlacementDragGuard.shouldActivateContinuousDrag(24.0, 0.0, 60L, -0.85));
        // Steep overhead ray and long hold, but small jitter (<14px) -> single click only.
        assertFalse(PlacementDragGuard.shouldActivateContinuousDrag(8.0, 5.0, 400L, -0.85));
        // Deliberate drag meeting distance, hold time, and steep ray angle activates cleanly.
        assertTrue(PlacementDragGuard.shouldActivateContinuousDrag(16.0, 2.0, 180L, -0.85));
    }

    @Test
    void anchorsDragPlaneToExactClickYAndBoundsSingleSteps() {
        assertEquals(70.18, PlacementDragGuard.anchorDragPlaneY(70.18, 70), 1e-6);
        assertEquals(70.0, PlacementDragGuard.anchorDragPlaneY(69.5, 70), 1e-6);
        assertEquals(71.0, PlacementDragGuard.anchorDragPlaneY(71.4, 70), 1e-6);
        assertEquals(70.5, PlacementDragGuard.anchorDragPlaneY(Double.NaN, 70), 1e-6);

        assertTrue(PlacementDragGuard.isWithinStepLimit(0, 0, 4, 3));
        assertTrue(PlacementDragGuard.isWithinStepLimit(0, 0, 8, 0));
        assertFalse(PlacementDragGuard.isWithinStepLimit(0, 0, 9, 0));

        assertFalse(PlacementDragGuard.exceedsRightClickThreshold(4.0, 4.0));
        assertTrue(PlacementDragGuard.exceedsRightClickThreshold(7.0, 0.0));
    }
}

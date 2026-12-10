package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SiteBoxWorkspaceTest {
    @Test
    void resolvesStandingAndFlyingWorkspacesWithoutSquashingNearWorldCeiling() {
        // Standing on flat ground (solid grass at Y=63, feet at Y=64) -> 32x32x32 anchored at Y=63..94.
        SiteBox standing = SiteBox.resolveInitialWorkspace(10, 64, -20, 63, -64, 319);
        assertEquals(32, standing.sizeX());
        assertEquals(32, standing.sizeY());
        assertEquals(32, standing.sizeZ());
        assertEquals(63, standing.min().y());
        assertEquals(94, standing.max().y());

        // Flying 25 blocks above terrain -> snaps minY down to terrain and expands height to cover hovering player.
        SiteBox hoveringOverGround = SiteBox.resolveInitialWorkspace(10, 88, -20, 63, -64, 319);
        assertEquals(63, hoveringOverGround.min().y());
        assertTrue(hoveringOverGround.sizeY() >= 40, "Hovering altitude must be covered, got " + hoveringOverGround.sizeY());
        assertTrue(hoveringOverGround.contains(new BlockPos3i(10, 88, -20)));

        // Flying high over void / >64 blocks above ground -> anchors cleanly at flying height.
        SiteBox skyBuild = SiteBox.resolveInitialWorkspace(0, 200, 0, null, -64, 319);
        assertEquals(32, skyBuild.sizeY());
        assertEquals(199, skyBuild.min().y());
        assertEquals(230, skyBuild.max().y());

        // Flying near or above build limit (Y=315 and Y=450) -> preserves full 32-block height inside [-64, 319].
        SiteBox nearCeiling = SiteBox.resolveInitialWorkspace(0, 315, 0, null, -64, 319);
        assertEquals(32, nearCeiling.sizeY());
        assertEquals(288, nearCeiling.min().y());
        assertEquals(319, nearCeiling.max().y());

        SiteBox aboveCeiling = SiteBox.resolveInitialWorkspace(0, 450, 0, null, -64, 319);
        assertEquals(32, aboveCeiling.sizeY());
        assertEquals(288, aboveCeiling.min().y());
        assertEquals(319, aboveCeiling.max().y());

        // Near world bottom -> preserves full 32-block height inside [-64, 319].
        SiteBox nearFloor = SiteBox.resolveInitialWorkspace(0, -64, 0, null, -64, 319);
        assertEquals(32, nearFloor.sizeY());
        assertEquals(-64, nearFloor.min().y());
        assertEquals(-33, nearFloor.max().y());
    }

    @Test
    void supportsDirectionalExpansionResizingTranslationAndVolumeLimits() {
        SiteBox base = SiteBox.centeredAt(new BlockPos3i(0, 63, 0), 32, 32, 32);

        SiteBox up = base.expanded(0, 0, 0, 16, 0, 0);
        assertEquals(32, up.sizeX());
        assertEquals(48, up.sizeY());
        assertEquals(32, up.sizeZ());
        assertEquals(63, up.min().y());
        assertEquals(110, up.max().y());

        SiteBox down = up.expanded(0, 0, 8, 0, 0, 0);
        assertEquals(56, down.sizeY());
        assertEquals(55, down.min().y());
        assertEquals(110, down.max().y());

        SiteBox wide = base.expanded(8, 8, 0, 0, 8, 8);
        assertEquals(48, wide.sizeX());
        assertEquals(32, wide.sizeY());
        assertEquals(48, wide.sizeZ());

        SiteBox translated = base.translatedY(40);
        assertEquals(40, translated.min().y());
        assertEquals(71, translated.max().y());
        assertEquals(base.sizeX(), translated.sizeX());
        assertEquals(base.sizeZ(), translated.sizeZ());

        // Enforces max workspace span (128) and max volume (524,288 blocks).
        SiteBox maxed = base.resized(256, 256, 256);
        assertTrue(maxed.sizeX() <= SiteBox.MAX_WORKSPACE_SPAN);
        assertTrue(maxed.sizeY() <= SiteBox.MAX_WORKSPACE_SPAN);
        assertTrue(maxed.sizeZ() <= SiteBox.MAX_WORKSPACE_SPAN);
        assertTrue(maxed.volume() <= SiteBox.MAX_WORKSPACE_VOLUME);
    }
}

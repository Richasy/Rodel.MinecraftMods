package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BlockTransform;
import io.github.richasy.rodel.buildsim.core.model.BuildClipboard;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.SymmetryEngine;
import io.github.richasy.rodel.buildsim.core.model.SymmetryMode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlockTransformAndSymmetryTest {
    @Test
    void rotatesFacingAxisAndSignRotationClockwiseByQuarterTurns() {
        BlockStateSpec stair = new BlockStateSpec("minecraft:oak_stairs", Map.of("facing", "north", "half", "bottom"));
        assertEquals("east", BlockTransform.rotateClockwiseY(stair, 1).properties().get("facing"));
        assertEquals("south", BlockTransform.rotateClockwiseY(stair, 2).properties().get("facing"));
        assertEquals("west", BlockTransform.rotateClockwiseY(stair, 3).properties().get("facing"));
        assertEquals("north", BlockTransform.rotateClockwiseY(stair, 4).properties().get("facing"));

        BlockStateSpec log = BlockStateSpec.of("minecraft:spruce_log", "axis", "x");
        assertEquals("z", BlockTransform.rotateClockwiseY(log, 1).properties().get("axis"));
        assertEquals("x", BlockTransform.rotateClockwiseY(log, 2).properties().get("axis"));
    }

    @Test
    void mirrorsDoorsStairsAndSymmetryPlanesAcrossOddAndEvenAxes() {
        BlockStateSpec door = new BlockStateSpec("minecraft:oak_door", Map.of("facing", "east", "hinge", "left"));
        BlockStateSpec mx = BlockTransform.mirrorX(door);
        assertEquals("west", mx.properties().get("facing"));
        assertEquals("right", mx.properties().get("hinge"));

        CellProposal cell = new CellProposal(new BlockPos3i(2, 64, 3), door, "place");
        // Even axis at x = 4.5 (doubledAxisX = 9) -> mirror of 2 is 7; z = 5.0 (doubledAxisZ = 10) -> mirror of 3 is 7
        List<CellProposal> expanded = SymmetryEngine.expand(List.of(cell), SymmetryMode.MIRROR_XZ, 9, 10);
        assertEquals(4, expanded.size());
        assertTrue(expanded.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(7, 64, 3)) && "west".equals(c.state().properties().get("facing"))));
        assertTrue(expanded.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(2, 64, 7)) && "east".equals(c.state().properties().get("facing"))));
        assertTrue(expanded.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(7, 64, 7)) && "west".equals(c.state().properties().get("facing"))));
    }

    @Test
    void preservesStructuralPropertiesDuringReplacement() {
        BlockStateSpec existing = new BlockStateSpec("minecraft:oak_stairs", Map.of("facing", "west", "half", "top", "shape", "inner_left"));
        BlockStateSpec replacement = BlockStateSpec.of("minecraft:deepslate_tile_stairs");
        BlockStateSpec merged = BlockTransform.preserveStructuralProperties(existing, replacement);
        assertEquals("minecraft:deepslate_tile_stairs", merged.blockId());
        assertEquals("west", merged.properties().get("facing"));
        assertEquals("top", merged.properties().get("half"));
        assertEquals("inner_left", merged.properties().get("shape"));
    }

    @Test
    void clipboardCapturesRotatesAndFlipsBlocksAccurately() {
        SiteBox box = new SiteBox(new BlockPos3i(10, 64, 20), new BlockPos3i(11, 64, 22));
        BlockStateSpec northStair = new BlockStateSpec("minecraft:spruce_stairs", Map.of("facing", "north"));
        BuildClipboard clip = BuildClipboard.capture(box, Map.of(new BlockPos3i(10, 64, 20), northStair), false);
        assertEquals(2, clip.sizeX());
        assertEquals(3, clip.sizeZ());

        List<CellProposal> rotated = clip.materialize(new BlockPos3i(0, 70, 0), 1, false, false, true);
        assertEquals(1, rotated.size());
        // local (0,0,0) rotated 90 deg CW in (sizeX=2, sizeZ=3) -> (sizeZ - 1 - 0, 0, 0) = (2, 0, 0)
        assertEquals(new BlockPos3i(2, 70, 0), rotated.getFirst().pos());
        assertEquals("east", rotated.getFirst().state().properties().get("facing"));
    }
}

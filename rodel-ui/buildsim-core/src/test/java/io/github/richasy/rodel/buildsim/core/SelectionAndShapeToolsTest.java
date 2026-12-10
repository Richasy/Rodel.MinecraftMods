package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import io.github.richasy.rodel.buildsim.core.tools.SelectionOperations;
import io.github.richasy.rodel.buildsim.core.tools.ShapeOperations;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SelectionAndShapeToolsTest {
    @Test
    void fillSupportsSolidWallsAndHollowStyles() {
        SiteBox box = new SiteBox(new BlockPos3i(0, 0, 0), new BlockPos3i(3, 3, 3)); // 4x4x4 = 64
        BlockStateSpec stone = BlockStateSpec.of("minecraft:stone_bricks");
        assertEquals(64, SelectionOperations.fill(box, stone, BuildTool.FillStyle.SOLID, 1000).size());
        assertEquals(48, SelectionOperations.fill(box, stone, BuildTool.FillStyle.WALLS, 1000).size());
        assertEquals(56, SelectionOperations.fill(box, stone, BuildTool.FillStyle.HOLLOW, 1000).size());
    }

    @Test
    void replaceFiltersAndPreservesStairOrientation() {
        SiteBox box = new SiteBox(new BlockPos3i(0, 0, 0), new BlockPos3i(1, 0, 0));
        Map<BlockPos3i, BlockStateSpec> world = new HashMap<>();
        world.put(new BlockPos3i(0, 0, 0), new BlockStateSpec("minecraft:oak_stairs", Map.of("facing", "south", "half", "bottom")));
        world.put(new BlockPos3i(1, 0, 0), BlockStateSpec.of("minecraft:stone_bricks"));

        List<CellProposal> replaced = SelectionOperations.replace(
            box,
            world,
            "minecraft:oak_stairs",
            true,
            BlockStateSpec.of("minecraft:spruce_stairs"),
            true,
            1000
        );
        assertEquals(1, replaced.size());
        assertEquals("minecraft:spruce_stairs", replaced.getFirst().state().blockId());
        assertEquals("south", replaced.getFirst().state().properties().get("facing"));
    }

    @Test
    void stackRepeatsSelectionAlongDirection() {
        SiteBox box = new SiteBox(new BlockPos3i(0, 0, 0), new BlockPos3i(1, 0, 0));
        Map<BlockPos3i, BlockStateSpec> src = Map.of(
            new BlockPos3i(0, 0, 0), BlockStateSpec.of("minecraft:stone_bricks"),
            new BlockPos3i(1, 0, 0), BlockStateSpec.of("minecraft:oak_planks")
        );
        List<CellProposal> stacked = SelectionOperations.stack(box, src, BuildTool.StackDirection.POS_X, 2, true, 1000);
        assertEquals(4, stacked.size());
        assertTrue(stacked.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(2, 0, 0)) && c.state().blockId().equals("minecraft:stone_bricks")));
        assertTrue(stacked.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(5, 0, 0)) && c.state().blockId().equals("minecraft:oak_planks")));
    }

    @Test
    void wallAndMaskedSphereBrushGenerateExpectedCells() {
        List<CellProposal> wall = ShapeOperations.wall(
            new BlockPos3i(0, 64, 0),
            new BlockPos3i(4, 64, 0),
            3,
            BlockStateSpec.of("minecraft:white_concrete")
        );
        assertEquals(15, wall.size());

        BlockPos3i center = new BlockPos3i(0, 64, 0);
        List<CellProposal> paintSolidOnly = ShapeOperations.brush(
            center,
            BuildTool.BrushShape.SPHERE,
            2,
            BuildTool.BrushAction.PAINT,
            BuildTool.BrushMask.SOLID_ONLY,
            null,
            BlockStateSpec.of("minecraft:stone_bricks"),
            pos -> pos.equals(center) ? BlockStateSpec.of("minecraft:cobblestone") : BlockStateSpec.AIR
        );
        assertEquals(1, paintSolidOnly.size());
        assertEquals(center, paintSolidOnly.getFirst().pos());
        assertEquals("brush_paint", paintSolidOnly.getFirst().structuralTag());

        SiteBox extreme = new SiteBox(new BlockPos3i(Integer.MIN_VALUE, -64, 0), new BlockPos3i(Integer.MAX_VALUE, 319, 0));
        assertEquals(Integer.MAX_VALUE, extreme.sizeX());
        assertTrue(extreme.volume() > 0L);
    }

    @Test
    void selectionAndBrushFlattenClearBumpsAndFillPits() {
        // Column (0,0): solid at 63..64 + bump at 65 + flower at 66 -> should clear 65, 66.
        // Column (1,0): solid at 61, pit (air) at 62..64 -> should fill 64, 63, 62.
        Map<BlockPos3i, BlockStateSpec> world = new HashMap<>();
        world.put(new BlockPos3i(0, 63, 0), BlockStateSpec.of("minecraft:dirt"));
        world.put(new BlockPos3i(0, 64, 0), BlockStateSpec.of("minecraft:grass_block"));
        world.put(new BlockPos3i(0, 65, 0), BlockStateSpec.of("minecraft:dirt"));
        world.put(new BlockPos3i(0, 66, 0), BlockStateSpec.of("minecraft:dandelion"));
        world.put(new BlockPos3i(1, 61, 0), BlockStateSpec.of("minecraft:stone"));

        SiteBox footprint = new SiteBox(new BlockPos3i(0, 64, 0), new BlockPos3i(1, 64, 0));
        List<CellProposal> flatSel = SelectionOperations.flatten(
            footprint,
            64,
            70,
            60,
            BlockStateSpec.of("minecraft:grass_block"),
            pos -> world.getOrDefault(pos, BlockStateSpec.AIR),
            1000
        );
        assertEquals(5, flatSel.size());
        assertTrue(flatSel.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(0, 65, 0)) && c.state().isAir()));
        assertTrue(flatSel.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(0, 66, 0)) && c.state().isAir()));
        assertTrue(flatSel.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(1, 64, 0)) && c.state().blockId().equals("minecraft:grass_block")));
        assertTrue(flatSel.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(1, 63, 0)) && c.state().blockId().equals("minecraft:grass_block")));
        assertTrue(flatSel.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(1, 62, 0)) && c.state().blockId().equals("minecraft:grass_block")));

        List<CellProposal> flatBrush = ShapeOperations.brush(
            new BlockPos3i(0, 64, 0),
            BuildTool.BrushShape.CYLINDER,
            1,
            BuildTool.BrushAction.FLATTEN,
            BuildTool.BrushMask.ALL,
            null,
            BlockStateSpec.of("minecraft:grass_block"),
            pos -> world.getOrDefault(pos, BlockStateSpec.AIR)
        );
        assertTrue(flatBrush.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(0, 65, 0)) && c.state().isAir()));
        assertTrue(flatBrush.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(1, 64, 0)) && c.state().blockId().equals("minecraft:grass_block")));
    }
}

package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridGenerator;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ColumnGridGeneratorTest {
    @Test
    void generatesDeterministicOddAndEvenSymmetryBayFramesWithoutDuplicates() {
        ColumnGridParams oddParams = ColumnGridParams.defaultsAt(new BlockPos3i(-12, 64, -8));
        assertTrue(oddParams.isOddWidthX());
        assertEquals(9, oddParams.totalWidthX());
        assertEquals(-16, oddParams.doubledSymmetryAxisX()); // exact center block at x = -8

        GrammarPreview first = ColumnGridGenerator.generate(oddParams);
        GrammarPreview second = ColumnGridGenerator.generate(oddParams);
        assertEquals(first.proposals(), second.proposals());
        assertFalse(first.proposals().isEmpty());
        assertEquals(-12, first.bounds().min().x());
        assertEquals(-4, first.bounds().max().x());
        assertEquals(63, first.bounds().min().y()); // 1-block foundation depth
        assertEquals(68, first.bounds().max().y());

        // Verify log orientation properties along Y (pillar), X (X tie-beam), and Z (Z tie-beam).
        boolean sawPillarY = false;
        boolean sawBeamX = false;
        boolean sawBeamZ = false;
        for (CellProposal p : first.proposals()) {
            if ("pillar".equals(p.structuralTag())) {
                assertEquals("y", p.state().properties().get("axis"));
                sawPillarY = true;
            } else if ("perimeter_beam".equals(p.structuralTag())) {
                String axis = p.state().properties().get("axis");
                if ("x".equals(axis)) {
                    sawBeamX = true;
                } else if ("z".equals(axis)) {
                    sawBeamZ = true;
                }
            }
        }
        assertTrue(sawPillarY && sawBeamX && sawBeamZ);

        // Even total width: 1 bay * span 3 + 1 = 4 blocks wide -> doubled axis is odd.
        ColumnGridParams evenParams = oddParams.withBaysX(1).withBaySpanX(3);
        assertFalse(evenParams.isOddWidthX());
        assertEquals(4, evenParams.totalWidthX());
        assertEquals(1, Math.floorMod(evenParams.doubledSymmetryAxisX(), 2));

        // Extreme coordinates near Integer.MAX_VALUE must throw cleanly instead of overflowing loops.
        ColumnGridParams overflowParams = ColumnGridParams.defaultsAt(new BlockPos3i(Integer.MAX_VALUE - 8, 64, 0));
        org.junit.jupiter.api.Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> ColumnGridGenerator.generate(overflowParams)
        );
    }
}

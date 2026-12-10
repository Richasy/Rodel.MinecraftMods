package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.grammar.RoofGenerator;
import io.github.richasy.rodel.buildsim.core.grammar.RoofParams;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RoofGeneratorTest {
    @Test
    void generatesAllFourRoofStylesWithOverhangAndCustomMaterials() {
        BlockPos3i origin = new BlockPos3i(-4, 69, -4);
        for (RoofParams.RoofStyle style : RoofParams.RoofStyle.values()) {
            RoofParams params = RoofParams.defaultsAt(origin)
                .withStyle(style)
                .withWidthX(9)
                .withDepthZ(9)
                .withOverhang(1)
                .withQuarterTurns(style == RoofParams.RoofStyle.GABLE ? 1 : 0);
            GrammarPreview preview = RoofGenerator.generate(params);
            assertFalse(preview.proposals().isEmpty(), "Roof style " + style + " must emit blocks");
            assertTrue(
                preview.proposals().stream().anyMatch(c -> c.state().blockId().equals("minecraft:deepslate_tile_stairs")),
                "Roof style " + style + " should emit cladding stairs"
            );
        }
    }
}

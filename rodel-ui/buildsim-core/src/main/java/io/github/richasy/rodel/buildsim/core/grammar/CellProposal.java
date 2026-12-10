package io.github.richasy.rodel.buildsim.core.grammar;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;

import java.util.Objects;

/**
 * Single proposed block placement emitted by a structural grammar generator with semantic tagging.
 */
public record CellProposal(
    BlockPos3i pos,
    BlockStateSpec state,
    String structuralTag
) {
    public CellProposal {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(structuralTag, "structuralTag");
    }
}

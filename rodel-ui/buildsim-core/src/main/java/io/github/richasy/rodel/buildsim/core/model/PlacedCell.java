package io.github.richasy.rodel.buildsim.core.model;

import java.util.Objects;

/**
 * Single permanent cell bound to a stable identity, global integer coordinate, owning component,
 * and full Minecraft block state.
 */
public record PlacedCell(
    String cellId,
    BlockPos3i pos,
    String componentId,
    BlockStateSpec state
) {
    public PlacedCell {
        Objects.requireNonNull(cellId, "cellId");
        if (cellId.isBlank()) {
            throw new IllegalArgumentException("PlacedCell cellId must not be blank");
        }
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(componentId, "componentId");
        Objects.requireNonNull(state, "state");
    }
}

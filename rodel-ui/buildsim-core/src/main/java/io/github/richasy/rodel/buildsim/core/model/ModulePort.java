package io.github.richasy.rodel.buildsim.core.model;

import java.util.List;
import java.util.Objects;

/**
 * Snappable module connection interface (doorway, road, courtyard gate, bridge end).
 */
public record ModulePort(
    String id,
    String kind,
    String direction,
    int width,
    int floorY,
    List<BlockPos3i> cells,
    int internalGateWidth
) {
    public ModulePort {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(direction, "direction");
        cells = cells != null ? List.copyOf(cells) : List.of();
    }
}

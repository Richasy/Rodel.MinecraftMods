package io.github.richasy.rodel.buildsim.core.model;

import java.util.Objects;

/**
 * Exact before/after state capture for one world voxel (including neighbor shape updates).
 */
public record WorldBlockChange(
    BlockPos3i pos,
    BlockStateSpec before,
    BlockStateSpec after
) {
    public WorldBlockChange {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
    }
}

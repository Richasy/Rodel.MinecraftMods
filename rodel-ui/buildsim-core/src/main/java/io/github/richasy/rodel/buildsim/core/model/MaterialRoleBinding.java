package io.github.richasy.rodel.buildsim.core.model;

import java.util.List;
import java.util.Objects;

/**
 * Material role assignment binding a semantic architectural role to an active block state and
 * compatible replacement candidates.
 */
public record MaterialRoleBinding(
    MaterialRole role,
    BlockStateSpec primaryState,
    List<BlockStateSpec> candidates
) {
    public MaterialRoleBinding {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(primaryState, "primaryState");
        candidates = candidates != null ? List.copyOf(candidates) : List.of();
    }
}

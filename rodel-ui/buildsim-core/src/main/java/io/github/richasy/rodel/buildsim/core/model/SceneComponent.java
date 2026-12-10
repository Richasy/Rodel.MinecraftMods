package io.github.richasy.rodel.buildsim.core.model;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Named architectural component owning permanent cells within one of the seven scene domains.
 */
public record SceneComponent(
    String id,
    String name,
    SceneDomain domain,
    String floorId,
    BlockPos3i origin,
    boolean enabled,
    @Nullable String parentId
) {
    public SceneComponent {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("SceneComponent id must not be blank");
        }
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(domain, "domain");
        Objects.requireNonNull(floorId, "floorId");
        Objects.requireNonNull(origin, "origin");
    }
}

package io.github.richasy.rodel.buildsim.core.model;

import java.util.Objects;

/**
 * Non-block living entity anchor (livestock, villagers, displays) kept strictly separate from
 * permanent block counts.
 */
public record EntityAnchor(
    String id,
    String entityTypeId,
    double x,
    double y,
    double z,
    float yawDeg,
    SceneDomain domain
) {
    public EntityAnchor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(entityTypeId, "entityTypeId");
        Objects.requireNonNull(domain, "domain");
    }
}

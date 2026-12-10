package io.github.richasy.rodel.buildsim.core.model;

import java.util.Objects;

/**
 * Named interior or courtyard slot exposed by a host shell module.
 */
public record HostSlot(
    String id,
    String floorId,
    SiteBox bounds,
    SceneDomain acceptsDomain
) {
    public HostSlot {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(floorId, "floorId");
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(acceptsDomain, "acceptsDomain");
    }
}

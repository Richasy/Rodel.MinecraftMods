package io.github.richasy.rodel.buildsim.core.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Recorded structural grammar operation linking parametric architectural intent to stable cell IDs.
 */
public record GrammarOpRecord(
    String opId,
    String generatorKind,
    String componentId,
    Map<String, String> parameters,
    List<String> producedCellIds
) {
    public GrammarOpRecord {
        Objects.requireNonNull(opId, "opId");
        Objects.requireNonNull(generatorKind, "generatorKind");
        Objects.requireNonNull(componentId, "componentId");
        parameters = Collections.unmodifiableMap(new TreeMap<>(parameters != null ? parameters : Map.of()));
        producedCellIds = producedCellIds != null ? List.copyOf(producedCellIds) : List.of();
    }
}

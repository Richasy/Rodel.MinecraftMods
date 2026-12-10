package io.github.richasy.rodel.buildsim.core.model;

import java.util.Locale;

/**
 * Canonical seven architectural scene domains aligning with {@code minecraft-building-workflow}.
 */
public enum SceneDomain {
    TERRAIN("terrain"),
    STRUCTURES("structures"),
    INTERIORS("interiors"),
    LANDSCAPE("landscape"),
    CIRCULATION("circulation"),
    HUSBANDRY("husbandry"),
    DETAILS("details");

    private final String id;

    SceneDomain(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static SceneDomain fromId(String id) {
        if (id != null) {
            String normalized = id.trim().toLowerCase(Locale.ROOT);
            for (SceneDomain domain : values()) {
                if (domain.id.equals(normalized)) {
                    return domain;
                }
            }
        }
        return STRUCTURES;
    }
}

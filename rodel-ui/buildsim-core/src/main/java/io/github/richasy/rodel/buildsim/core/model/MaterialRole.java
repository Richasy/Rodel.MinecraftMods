package io.github.richasy.rodel.buildsim.core.model;

import java.util.Locale;

/**
 * Semantic architectural material role supporting shape-safe palette swapping and biome skins.
 */
public enum MaterialRole {
    FOUNDATION("foundation"),
    PRIMARY_FRAME("primary_frame"),
    WALL_INFILL("wall_infill"),
    ROOF_CLADDING("roof_cladding"),
    FLOOR("floor"),
    TRIM("trim"),
    GLAZING("glazing"),
    ACCENT("accent");

    private final String id;

    MaterialRole(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static MaterialRole fromId(String id) {
        if (id != null) {
            String norm = id.trim().toLowerCase(Locale.ROOT);
            for (MaterialRole role : values()) {
                if (role.id.equals(norm)) {
                    return role;
                }
            }
        }
        return PRIMARY_FRAME;
    }
}

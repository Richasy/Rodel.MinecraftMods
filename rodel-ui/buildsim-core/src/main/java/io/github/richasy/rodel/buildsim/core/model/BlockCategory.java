package io.github.richasy.rodel.buildsim.core.model;

/**
 * Architectural block palette filter tabs for the interactive Block Picker.
 */
public enum BlockCategory {
    ALL("all"),
    WOOD("wood"),
    STONE("stone"),
    ROOF("roof"),
    GLASS_DOOR("glass_door"),
    LIGHTING("lighting"),
    NATURE("nature"),
    MODDED("modded"),
    RECENT("recent");

    private final String id;

    BlockCategory(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}

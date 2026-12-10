package io.github.richasy.rodel.buildsim.core.model;

/**
 * Live mirroring symmetry plane mode for interactive placement, lines, walls, boxes, and brushes.
 */
public enum SymmetryMode {
    OFF,
    MIRROR_X,
    MIRROR_Z,
    MIRROR_XZ;

    public SymmetryMode next() {
        return switch (this) {
            case OFF -> MIRROR_X;
            case MIRROR_X -> MIRROR_Z;
            case MIRROR_Z -> MIRROR_XZ;
            case MIRROR_XZ -> OFF;
        };
    }

    public boolean mirrorsX() {
        return this == MIRROR_X || this == MIRROR_XZ;
    }

    public boolean mirrorsZ() {
        return this == MIRROR_Z || this == MIRROR_XZ;
    }
}

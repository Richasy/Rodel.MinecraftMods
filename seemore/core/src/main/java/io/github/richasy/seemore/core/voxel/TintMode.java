package io.github.richasy.seemore.core.voxel;

/**
 * Biome color tinting mode applied to a block state when resolving GPU materials.
 */
public enum TintMode {
    NONE((byte) 0),
    GRASS((byte) 1),
    FOLIAGE((byte) 2),
    WATER((byte) 3);

    private final byte id;

    TintMode(byte id) {
        this.id = id;
    }

    public byte id() {
        return id;
    }

    public static TintMode fromId(int id) {
        return switch (id) {
            case 0 -> NONE;
            case 1 -> GRASS;
            case 2 -> FOLIAGE;
            case 3 -> WATER;
            default -> NONE;
        };
    }
}

package io.github.richasy.rodel.worldmap.mc;

/**
 * Voxel shape, shader material class, and dimension atmosphere constants shared across the
 * standalone Rodel WorldMap sampling, meshing, and RenderPearl rendering pipeline.
 */
public final class WorldMapMaterials {
    private WorldMapMaterials() {}

    // Voxel shapes
    public static final byte SHAPE_AIR = 0;
    public static final byte SHAPE_FULL = 1;
    public static final byte SHAPE_SLAB_BOTTOM = 2;
    public static final byte SHAPE_SLAB_TOP = 3;
    public static final byte SHAPE_FOLIAGE = 4;
    public static final byte SHAPE_WATER = 5;
    public static final byte SHAPE_PLANT = 6;
    public static final byte SHAPE_POST = 7;
    public static final byte SHAPE_TORCH = 8;
    public static final byte SHAPE_CARPET = 9;
    public static final byte SHAPE_GLASS = 10;
    public static final byte SHAPE_EMISSIVE_FULL = 11;
    public static final byte SHAPE_STALK = 12;

    // Shader material classes (must match rodel_worldmap3d.fsh)
    public static final byte MAT_STONE = 0;
    public static final byte MAT_GRASS_EARTH = 1;
    public static final byte MAT_WOOD = 2;
    public static final byte MAT_FOLIAGE = 3;
    public static final byte MAT_WATER = 4;
    public static final byte MAT_EMISSIVE = 5;
    public static final byte MAT_METAL = 6;
    public static final byte MAT_PLINTH = 7;
    public static final byte MAT_PLAYER = 8;
    public static final byte MAT_SHADOW = 9;
    public static final byte MAT_GLASS = 10;

    // Dimension atmospheres
    public static final byte DIM_OVERWORLD = 0;
    public static final byte DIM_NETHER = 1;
    public static final byte DIM_END = 2;
}

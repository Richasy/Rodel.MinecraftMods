package dev.richasy.terravista.terrain;

import static dev.richasy.terravista.terrain.TerrainNoise.*;

public final class TerrainKernel {
    public static final int TILE_SIZE = 128;
    public static final int CACHE_CAPACITY = 48;
    private static final int GRID_STEP = 4;
    private static final int HALO = 16;
    private static final int RADIUS = TILE_SIZE + HALO;
    private static final int GRID_SIZE = RADIUS * 2 / GRID_STEP + 1;
    private final long seed;
    private final TerrainProfile profile;
    private final TerrainShape shape;
    private final BoundedCache<Tile> tiles;

    public TerrainKernel(long seed, TerrainProfile profile) {
        this(seed, profile, CACHE_CAPACITY);
    }

    TerrainKernel(long seed, TerrainProfile profile, int cacheCapacity) {
        this.seed = seed;
        this.profile = profile;
        this.shape = new TerrainShape(seed, profile);
        this.tiles = new BoundedCache<>(cacheCapacity, this::buildTile);
    }

    public enum Channel {
        HEIGHT, CONTINENT, EROSION, RIDGES, RIVER, LANDFORM
    }

    public Cursor cursor() {
        return new Cursor();
    }

    public float sample(Channel channel, int x, int z) {
        return cursor().sample(channel, x, z);
    }

    public int cachedTiles() {
        return tiles.size();
    }

    public long generatedTiles() {
        return tiles.builds();
    }

    public long cachedBytes() {
        return (long) cachedTiles() * GRID_SIZE * GRID_SIZE * Float.BYTES;
    }

    static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private Tile buildTile(long key) {
        int originX = (int) (key >> 32) * TILE_SIZE;
        int originZ = (int) key * TILE_SIZE;
        float[] heights = new float[GRID_SIZE * GRID_SIZE];
        TerrainShape.Sampler sampler = shape.sampler();
        for (int z = 0; z < GRID_SIZE; z++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                sampler.sample(originX - RADIUS + x * GRID_STEP, originZ - RADIUS + z * GRID_STEP);
                int index = z * GRID_SIZE + x;
                heights[index] = sampler.values[Channel.HEIGHT.ordinal()];
            }
        }
        HydraulicErosion.apply(heights, GRID_SIZE, mix(seed ^ key), profile.droplets);
        float[] previous = heights.clone();
        for (int z = 1; z < GRID_SIZE - 1; z++) {
            for (int x = 1; x < GRID_SIZE - 1; x++) {
                int index = z * GRID_SIZE + x;
                double average = (previous[index - 1] + previous[index + 1]
                        + previous[index - GRID_SIZE] + previous[index + GRID_SIZE]) * 0.25;
                double strength = 0.16 * smooth(64, 76, previous[index]);
                heights[index] = (float) clamp(lerp(previous[index], average, strength), 8, 304);
            }
        }
        return new Tile(originX - RADIUS, originZ - RADIUS, heights);
    }

    public final class Cursor {
        private TerrainShape.Sampler estimator;
        private int estimateX = Integer.MIN_VALUE;
        private int estimateZ = Integer.MIN_VALUE;
        private int tileX = Integer.MIN_VALUE;
        private int tileZ = Integer.MIN_VALUE;
        private Tile northwest;
        private Tile northeast;
        private Tile southwest;
        private Tile southeast;

        public float estimate(Channel channel, int x, int z) {
            if (estimator == null) {
                estimator = shape.sampler();
            }
            if (estimateX != x || estimateZ != z) {
                estimator.sample(x, z);
                estimateX = x;
                estimateZ = z;
            }
            return estimator.values[channel.ordinal()];
        }

        public float sample(Channel channel, int x, int z) {
            if (channel != Channel.HEIGHT) {
                return estimate(channel, x, z);
            }
            int tx = Math.floorDiv(x, TILE_SIZE);
            int tz = Math.floorDiv(z, TILE_SIZE);
            if (tileX != tx || tileZ != tz) {
                northwest = tiles.get(pack(tx, tz));
                northeast = tiles.get(pack(tx + 1, tz));
                southwest = tiles.get(pack(tx, tz + 1));
                southeast = tiles.get(pack(tx + 1, tz + 1));
                tileX = tx;
                tileZ = tz;
            }
            // Overlapping immutable simulations form a partition of unity. Generation
            // order and tile eviction cannot expose the edge of an erosion simulation.
            double alphaX = smooth(0, TILE_SIZE, x - tx * TILE_SIZE);
            double alphaZ = smooth(0, TILE_SIZE, z - tz * TILE_SIZE);
            double north = lerp(northwest.sample(x, z), northeast.sample(x, z), alphaX);
            double south = lerp(southwest.sample(x, z), southeast.sample(x, z), alphaX);
            return (float) lerp(north, south, alphaZ);
        }
    }

    private record Tile(int minX, int minZ, float[] values) {
        double sample(int x, int z) {
            double gx = (x - minX) / (double) GRID_STEP;
            double gz = (z - minZ) / (double) GRID_STEP;
            int ix = (int) Math.floor(gx);
            int iz = (int) Math.floor(gz);
            double fx = gx - ix;
            double fz = gz - iz;
            int index = iz * GRID_SIZE + ix;
            return lerp(lerp(values[index], values[index + 1], fx),
                    lerp(values[index + GRID_SIZE], values[index + GRID_SIZE + 1], fx), fz);
        }
    }
}

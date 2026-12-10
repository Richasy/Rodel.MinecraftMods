package io.github.richasy.rodel.buildsim.core.model;

/**
 * Pure-Java integer 3D voxel coordinate in Minecraft world space (X east, Y up, Z south).
 */
public record BlockPos3i(int x, int y, int z) implements Comparable<BlockPos3i> {
    public static final BlockPos3i ZERO = new BlockPos3i(0, 0, 0);

    public BlockPos3i offset(int dx, int dy, int dz) {
        return new BlockPos3i(Math.addExact(x, dx), Math.addExact(y, dy), Math.addExact(z, dz));
    }

    public BlockPos3i add(BlockPos3i other) {
        return offset(other.x, other.y, other.z);
    }

    public BlockPos3i subtract(BlockPos3i other) {
        return new BlockPos3i(
            Math.subtractExact(x, other.x),
            Math.subtractExact(y, other.y),
            Math.subtractExact(z, other.z)
        );
    }

    public int chunkX() {
        return x >> 4;
    }

    public int sectionY() {
        return y >> 4;
    }

    public int chunkZ() {
        return z >> 4;
    }

    @Override
    public int compareTo(BlockPos3i other) {
        int cmp = Integer.compare(this.y, other.y);
        if (cmp != 0) {
            return cmp;
        }
        cmp = Integer.compare(this.z, other.z);
        if (cmp != 0) {
            return cmp;
        }
        return Integer.compare(this.x, other.x);
    }
}

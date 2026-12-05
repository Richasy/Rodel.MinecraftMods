package io.github.richasy.seemore.core.voxel;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/**
 * Off-heap 32x32x32 section of 64-bit packed {@link VoxelData} atoms.
 *
 * <p>Voxel layout is Y-major ({@code (y << 10) | (z << 5) | x}) to maximize cache locality during
 * horizontal chunk-section copies and top-down height/greedy sweeps.
 */
public final class VoxelSection {
    public static final int SIZE = 32;
    public static final int VOLUME = SIZE * SIZE * SIZE;
    public static final ValueLayout.OfLong LONG_LE = ValueLayout.JAVA_LONG_UNALIGNED;

    private final long key;
    private final MemorySegment data;
    private int nonEmptyCount;
    private int revision;
    private boolean released;

    public VoxelSection(long key, MemorySegment data) {
        if (data.byteSize() < SectionArenaPool.SECTION_BYTES) {
            throw new IllegalArgumentException("Segment smaller than 256 KiB section size: " + data.byteSize());
        }
        this.key = key;
        this.data = data;
    }

    public static int index(int x, int y, int z) {
        return ((y & 31) << 10) | ((z & 31) << 5) | (x & 31);
    }

    public long key() {
        return key;
    }

    public MemorySegment segment() {
        return data;
    }

    public long get(int x, int y, int z) {
        return data.getAtIndex(LONG_LE, index(x, y, z));
    }

    public long getByIndex(int index) {
        return data.getAtIndex(LONG_LE, index);
    }

    /**
     * Sets one voxel and updates {@link #nonEmptyCount} and {@link #revision} only when changed.
     *
     * @return {@code true} if the voxel value changed.
     */
    public boolean set(int x, int y, int z, long voxel) {
        int idx = index(x, y, z);
        long prev = data.getAtIndex(LONG_LE, idx);
        if (prev == voxel) {
            return false;
        }
        data.setAtIndex(LONG_LE, idx, voxel);
        boolean wasAir = VoxelData.isAir(prev);
        boolean nowAir = VoxelData.isAir(voxel);
        if (wasAir && !nowAir) {
            nonEmptyCount++;
        } else if (!wasAir && nowAir) {
            nonEmptyCount--;
        }
        revision++;
        return true;
    }

    public void setRawByIndex(int index, long voxel) {
        data.setAtIndex(LONG_LE, index, voxel);
    }

    public void recomputeNonEmptyCount() {
        int count = 0;
        for (int i = 0; i < VOLUME; i++) {
            if (!VoxelData.isAir(data.getAtIndex(LONG_LE, i))) {
                count++;
            }
        }
        nonEmptyCount = count;
        revision++;
    }

    public void clear() {
        data.fill((byte) 0);
        nonEmptyCount = 0;
        revision++;
    }

    public int nonEmptyCount() {
        return nonEmptyCount;
    }

    public boolean isEmpty() {
        return nonEmptyCount == 0;
    }

    public int revision() {
        return revision;
    }

    public boolean isReleased() {
        return released;
    }

    void releaseTo(SectionArenaPool pool) {
        if (!released) {
            released = true;
            pool.release(data);
        }
    }
}

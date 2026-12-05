package io.github.richasy.seemore.core.voxel;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Zero-GC slab pool allocating 32x32x32 voxel sections (256 KiB each) in Java 25 FFM off-heap memory.
 */
public final class SectionArenaPool implements AutoCloseable {
    public static final int VOXELS_PER_SECTION = 32 * 32 * 32;
    public static final long SECTION_BYTES = (long) VOXELS_PER_SECTION * Long.BYTES;
    private static final int SECTIONS_PER_SLAB = 64; // 16 MiB per slab
    private static final long SLAB_BYTES = SECTION_BYTES * SECTIONS_PER_SLAB;

    private final Arena arena;
    private final List<MemorySegment> slabs = new ArrayList<>();
    private final ArrayDeque<MemorySegment> freeList = new ArrayDeque<>();
    private long allocatedBytes;
    private int checkedOutCount;
    private boolean closed;

    @SuppressWarnings("MustBeClosedChecker")
    public SectionArenaPool() {
        this.arena = Arena.ofShared();
    }

    public synchronized MemorySegment acquireCleared() {
        if (closed) {
            throw new IllegalStateException("SectionArenaPool is closed");
        }
        if (freeList.isEmpty()) {
            allocateSlab();
        }
        MemorySegment seg = freeList.pop();
        seg.fill((byte) 0);
        checkedOutCount++;
        return seg;
    }

    public synchronized void release(MemorySegment segment) {
        if (closed) {
            return;
        }
        checkedOutCount--;
        freeList.push(segment);
    }

    public synchronized long allocatedBytes() {
        return allocatedBytes;
    }

    public synchronized int checkedOutCount() {
        return checkedOutCount;
    }

    private void allocateSlab() {
        MemorySegment slab = arena.allocate(SLAB_BYTES, Long.BYTES);
        slabs.add(slab);
        allocatedBytes += SLAB_BYTES;
        for (int i = SECTIONS_PER_SLAB - 1; i >= 0; i--) {
            freeList.push(slab.asSlice(i * SECTION_BYTES, SECTION_BYTES));
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        freeList.clear();
        slabs.clear();
        arena.close();
    }
}

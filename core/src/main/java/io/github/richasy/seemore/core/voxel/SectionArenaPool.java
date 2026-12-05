package io.github.richasy.seemore.core.voxel;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Zero-GC tiered off-heap slab pool allocating compact 4-bit (16 KiB), 8-bit (32 KiB), 16-bit
 * (64 KiB), and legacy raw 64-bit (256 KiB) section index buffers in Java 25 FFM memory.
 *
 * <p>Uses FIFO free queues per tier so retired segments from tier upgrades are never immediately
 * overwritten while lock-free mesh/MIP readers finish inspecting a prior snapshot.
 */
public final class SectionArenaPool implements AutoCloseable {
    public static final int VOXELS_PER_SECTION = 32 * 32 * 32;
    public static final long SECTION_BYTES = (long) VOXELS_PER_SECTION * Long.BYTES;
    public static final long BYTES_4BIT = VOXELS_PER_SECTION / 2L; // 16 KiB
    public static final long BYTES_8BIT = VOXELS_PER_SECTION; // 32 KiB
    public static final long BYTES_16BIT = (long) VOXELS_PER_SECTION * Short.BYTES; // 64 KiB

    private static final long COMPACT_SLAB_BYTES = 4L * 1024L * 1024L; // 4 MiB per compact tier slab
    private static final int SECTIONS_PER_SLAB = 64; // 16 MiB per slab
    private static final long SLAB_BYTES = SECTION_BYTES * SECTIONS_PER_SLAB;

    private final Arena arena;
    private final List<MemorySegment> slabs = new ArrayList<>();
    private final ArrayDeque<MemorySegment> free4Bit = new ArrayDeque<>();
    private final ArrayDeque<MemorySegment> free8Bit = new ArrayDeque<>();
    private final ArrayDeque<MemorySegment> free16Bit = new ArrayDeque<>();
    private final ArrayDeque<MemorySegment> freeRaw = new ArrayDeque<>();
    private long allocatedBytes;
    private int checkedOutCount;
    private boolean closed;

    @SuppressWarnings("MustBeClosedChecker")
    public SectionArenaPool() {
        this.arena = Arena.ofShared();
    }

    public synchronized MemorySegment acquireCleared() {
        return acquireFromTier(freeRaw, SECTION_BYTES, SLAB_BYTES);
    }

    public synchronized MemorySegment acquire4BitCleared() {
        return acquireFromTier(free4Bit, BYTES_4BIT, COMPACT_SLAB_BYTES);
    }

    public synchronized MemorySegment acquire8BitCleared() {
        return acquireFromTier(free8Bit, BYTES_8BIT, COMPACT_SLAB_BYTES);
    }

    public synchronized MemorySegment acquire16BitCleared() {
        return acquireFromTier(free16Bit, BYTES_16BIT, COMPACT_SLAB_BYTES);
    }

    public synchronized void release(MemorySegment segment) {
        if (closed || segment == null) {
            return;
        }
        checkedOutCount--;
        long size = segment.byteSize();
        if (size == BYTES_4BIT) {
            free4Bit.offerLast(segment);
        } else if (size == BYTES_8BIT) {
            free8Bit.offerLast(segment);
        } else if (size == BYTES_16BIT) {
            free16Bit.offerLast(segment);
        } else {
            freeRaw.offerLast(segment);
        }
    }

    private MemorySegment acquireFromTier(ArrayDeque<MemorySegment> queue, long blockBytes, long slabBytes) {
        if (closed) {
            throw new IllegalStateException("SectionArenaPool is closed");
        }
        if (queue.isEmpty()) {
            allocateTierSlab(queue, blockBytes, slabBytes);
        }
        MemorySegment seg = Objects.requireNonNull(queue.pollFirst(), "Tier slab allocation failed");
        seg.fill((byte) 0);
        checkedOutCount++;
        return seg;
    }

    public synchronized long allocatedBytes() {
        return allocatedBytes;
    }

    public synchronized int checkedOutCount() {
        return checkedOutCount;
    }

    private void allocateTierSlab(ArrayDeque<MemorySegment> queue, long blockBytes, long slabBytes) {
        MemorySegment slab = arena.allocate(slabBytes, Long.BYTES);
        slabs.add(slab);
        allocatedBytes += slabBytes;
        int count = (int) (slabBytes / blockBytes);
        for (int i = 0; i < count; i++) {
            queue.offerLast(slab.asSlice((long) i * blockBytes, blockBytes));
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        free4Bit.clear();
        free8Bit.clear();
        free16Bit.clear();
        freeRaw.clear();
        slabs.clear();
        arena.close();
    }
}

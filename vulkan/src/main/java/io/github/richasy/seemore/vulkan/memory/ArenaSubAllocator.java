package io.github.richasy.seemore.vulkan.memory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Coalescing free-list sub-allocator over fixed-size quad slots inside the GPU {@code QuadArenaSSBO},
 * with frame-deferred retirement so freed slots are never overwritten while still read by in-flight GPU frames.
 */
public final class ArenaSubAllocator {
    private final int capacitySlots;
    private final List<Block> freeBlocks = new ArrayList<>();
    private final ArrayDeque<DeferredFree> deferredFrees = new ArrayDeque<>();
    private int usedSlots;
    private int pendingFreeSlots;

    public ArenaSubAllocator(int capacitySlots) {
        if (capacitySlots <= 0) {
            throw new IllegalArgumentException("capacitySlots must be positive: " + capacitySlots);
        }
        this.capacitySlots = capacitySlots;
        this.freeBlocks.add(new Block(0, capacitySlots));
    }

    /**
     * Allocates {@code count} contiguous quad slots using best-fit selection, or returns {@code -1}
     * if no contiguous free range can satisfy the request.
     */
    public int allocate(int count) {
        if (count <= 0) {
            return 0;
        }
        int bestIdx = -1;
        int bestLen = Integer.MAX_VALUE;
        for (int i = 0; i < freeBlocks.size(); i++) {
            Block b = freeBlocks.get(i);
            if (b.length >= count && b.length < bestLen) {
                bestLen = b.length;
                bestIdx = i;
                if (bestLen == count) {
                    break;
                }
            }
        }
        if (bestIdx < 0) {
            return -1;
        }
        Block chosen = freeBlocks.get(bestIdx);
        int offset = chosen.offset;
        if (chosen.length == count) {
            freeBlocks.remove(bestIdx);
        } else {
            chosen.offset += count;
            chosen.length -= count;
        }
        usedSlots += count;
        return offset;
    }

    /**
     * Schedules {@code [offset, offset + count)} to be reclaimed once {@code completedFrame >= retireFrame}.
     */
    public void freeDeferred(int offset, int count, long retireFrame) {
        if (count <= 0) {
            return;
        }
        deferredFrees.addLast(new DeferredFree(offset, count, retireFrame));
        pendingFreeSlots += count;
    }

    /**
     * Reclaims and coalesces all deferred frees eligible at {@code currentFrame}.
     */
    public void reclaimUpTo(long currentFrame) {
        boolean added = false;
        while (!deferredFrees.isEmpty() && deferredFrees.peekFirst().retireFrame <= currentFrame) {
            DeferredFree df = deferredFrees.removeFirst();
            usedSlots -= df.count;
            pendingFreeSlots -= df.count;
            freeBlocks.add(new Block(df.offset, df.count));
            added = true;
        }
        if (added) {
            coalesce();
        }
    }

    public int capacitySlots() {
        return capacitySlots;
    }

    public int usedSlots() {
        return usedSlots;
    }

    public int pendingFreeSlots() {
        return pendingFreeSlots;
    }

    public int freeFragmentCount() {
        return freeBlocks.size();
    }

    private void coalesce() {
        if (freeBlocks.size() <= 1) {
            return;
        }
        freeBlocks.sort(Comparator.comparingInt(b -> b.offset));
        int write = 0;
        for (int read = 1; read < freeBlocks.size(); read++) {
            Block cur = freeBlocks.get(write);
            Block next = freeBlocks.get(read);
            if (cur.offset + cur.length == next.offset) {
                cur.length += next.length;
            } else {
                write++;
                freeBlocks.set(write, next);
            }
        }
        while (freeBlocks.size() > write + 1) {
            freeBlocks.remove(freeBlocks.size() - 1);
        }
    }

    private static final class Block {
        int offset;
        int length;

        Block(int offset, int length) {
            this.offset = offset;
            this.length = length;
        }
    }

    private record DeferredFree(int offset, int count, long retireFrame) {
    }
}

package io.github.richasy.seemore.vulkan;

import io.github.richasy.seemore.vulkan.memory.ArenaSubAllocator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ArenaSubAllocatorTest {
    @Test
    void deferredFreeReclaimsAndCoalescesAdjacentRanges() {
        ArenaSubAllocator alloc = new ArenaSubAllocator(1000);
        int a = alloc.allocate(300);
        int b = alloc.allocate(400);
        int c = alloc.allocate(300);
        assertEquals(0, a);
        assertEquals(300, b);
        assertEquals(700, c);
        assertEquals(-1, alloc.allocate(1));

        alloc.freeDeferred(a, 300, 5);
        alloc.freeDeferred(b, 400, 5);
        // Before frame 5, slots stay protected for in-flight GPU frames.
        alloc.reclaimUpTo(4);
        assertEquals(-1, alloc.allocate(500));
        assertEquals(700, alloc.pendingFreeSlots());

        // At frame 5, a + b coalesce into one contiguous 700-slot block!
        alloc.reclaimUpTo(5);
        assertEquals(0, alloc.pendingFreeSlots());
        assertEquals(1, alloc.freeFragmentCount());
        assertEquals(0, alloc.allocate(700));
    }
}

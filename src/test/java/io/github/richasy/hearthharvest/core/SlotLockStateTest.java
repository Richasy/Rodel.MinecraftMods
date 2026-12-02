package io.github.richasy.hearthharvest.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pure domain tests for multi-slot locking, ghost filters, and hopper filtering rules. */
final class SlotLockStateTest {
    @Test
    void pinsSpecificIngredientAndBlocksMismatchEvenWhenDrained() {
        SlotLockState locks = new SlotLockState(6);
        assertTrue(locks.accepts(0, "minecraft:beef"));
        assertTrue(locks.toggle(0, "minecraft:beef"));
        assertTrue(locks.isLocked(0));
        assertEquals("minecraft:beef", locks.filterKey(0));
        assertTrue(locks.accepts(0, "minecraft:beef"));
        assertFalse(locks.accepts(0, "minecraft:carrot"));
        assertFalse(locks.isBlockedEmpty(0));

        assertTrue(locks.toggle(1, ""));
        assertTrue(locks.isBlockedEmpty(1));
        assertFalse(locks.accepts(1, "minecraft:beef"));

        SlotLockState restored = new SlotLockState(6);
        restored.load(locks.lockMask(), locks.copyFilterKeys());
        assertTrue(restored.isLocked(0));
        assertEquals("minecraft:beef", restored.filterKey(0));
        assertTrue(restored.isBlockedEmpty(1));
        assertFalse(restored.isLocked(2));

        assertFalse(restored.toggle(0, "minecraft:beef"));
        assertFalse(restored.isLocked(0));
        assertEquals("", restored.filterKey(0));
        assertTrue(restored.accepts(0, "minecraft:carrot"));

        restored.unlockAll();
        assertFalse(restored.hasAnyLock());
        assertEquals(0, restored.lockMask());
    }
}

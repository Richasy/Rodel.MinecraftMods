package io.github.richasy.hearthharvest.core;

import java.util.Arrays;
import java.util.List;

/**
 * Pure, Minecraft-independent slot-locking state machine shared by multi-input workstations.
 *
 * <p>A locked slot either pins a specific item key (non-empty string — allowing only matching items,
 * even after the slot drains to zero) or blocks the slot completely (empty filter key — rejecting
 * all hopper and shift-click insertions).</p>
 */
public final class SlotLockState {
    private final int slotCount;
    private final boolean[] locked;
    private final String[] filterKeys;

    public SlotLockState(int slotCount) {
        if (slotCount < 1 || slotCount > 30) {
            throw new IllegalArgumentException("slotCount must be in [1, 30], got " + slotCount);
        }
        this.slotCount = slotCount;
        this.locked = new boolean[slotCount];
        this.filterKeys = new String[slotCount];
        Arrays.fill(this.filterKeys, "");
    }

    /** Number of lockable input slots managed by this state. */
    public int slotCount() {
        return slotCount;
    }

    /** Returns true when {@code slot} is currently locked. */
    public boolean isLocked(int slot) {
        return inRange(slot) && locked[slot];
    }

    /** Returns the pinned item key for {@code slot}, or {@code ""} when unlocked or locked-closed. */
    public String filterKey(int slot) {
        return inRange(slot) ? filterKeys[slot] : "";
    }

    /** Returns true when {@code slot} is locked to an empty/blocked state (rejecting every item). */
    public boolean isBlockedEmpty(int slot) {
        return isLocked(slot) && filterKeys[slot].isEmpty();
    }

    /** Locks {@code slot} to {@code itemKey} (or locked-empty if {@code itemKey} is blank/null). */
    public void lock(int slot, String itemKey) {
        if (!inRange(slot)) {
            return;
        }
        locked[slot] = true;
        filterKeys[slot] = itemKey == null ? "" : itemKey;
    }

    /** Unlocks {@code slot} and clears any remembered ghost filter item. */
    public void unlock(int slot) {
        if (!inRange(slot)) {
            return;
        }
        locked[slot] = false;
        filterKeys[slot] = "";
    }

    /**
     * Toggles the lock state of {@code slot}. Locking captures {@code currentItemKey} (which may be
     * empty to lock the slot closed); unlocking clears both lock flag and remembered filter.
     */
    public boolean toggle(int slot, String currentItemKey) {
        if (!inRange(slot)) {
            return false;
        }
        if (locked[slot]) {
            unlock(slot);
            return false;
        }
        lock(slot, currentItemKey);
        return true;
    }

    /** Clears all slot locks and filters. */
    public void unlockAll() {
        Arrays.fill(locked, false);
        Arrays.fill(filterKeys, "");
    }

    /** Returns true if at least one slot is currently locked. */
    public boolean hasAnyLock() {
        for (boolean b : locked) {
            if (b) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true if {@code candidateItemKey} is permitted to enter {@code slot}.
     * Unlocked slots accept any non-blank candidate; locked-empty slots reject everything;
     * pinned slots accept only exact filter key matches.
     */
    public boolean accepts(int slot, String candidateItemKey) {
        if (!inRange(slot) || candidateItemKey == null || candidateItemKey.isEmpty()) {
            return false;
        }
        if (!locked[slot]) {
            return true;
        }
        return !filterKeys[slot].isEmpty() && filterKeys[slot].equals(candidateItemKey);
    }

    /** Encodes lock flags into a compact bitmask suitable for ContainerData sync. */
    public int lockMask() {
        int mask = 0;
        for (int i = 0; i < slotCount; i++) {
            if (locked[i]) {
                mask |= (1 << i);
            }
        }
        return mask;
    }

    /** Applies lock bitmask flags (clearing filter keys on unlocked slots). */
    public void applyLockMask(int mask) {
        for (int i = 0; i < slotCount; i++) {
            boolean flag = (mask & (1 << i)) != 0;
            locked[i] = flag;
            if (!flag) {
                filterKeys[i] = "";
            }
        }
    }

    /** Returns an immutable snapshot of all slot filter keys for serialization. */
    public List<String> copyFilterKeys() {
        return List.of(filterKeys);
    }

    /** Restores lock bitmask and per-slot filter keys from persisted data. */
    public void load(int mask, List<String> persistedFilters) {
        unlockAll();
        for (int i = 0; i < slotCount; i++) {
            if ((mask & (1 << i)) != 0) {
                String key = (persistedFilters != null && i < persistedFilters.size() && persistedFilters.get(i) != null)
                    ? persistedFilters.get(i)
                    : "";
                lock(i, key);
            }
        }
    }

    private boolean inRange(int slot) {
        return slot >= 0 && slot < slotCount;
    }
}

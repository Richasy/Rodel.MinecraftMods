package io.github.richasy.seemore.core.voxel;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Arrays;
import java.util.Objects;

/**
 * Compact adaptive off-heap 32x32x32 section of 64-bit packed {@link VoxelData} atoms.
 *
 * <p>Backed by tiered Java 25 FFM off-heap storage (0-bit uniform = 0 B, 4-bit paletted = 16 KiB,
 * 8-bit paletted = 32 KiB, 16-bit paletted = 64 KiB) for an ~8x RAM reduction versus flat 256 KiB
 * arrays while keeping lock-free O(1) reads safe for concurrent greedy-meshing and MIP threads.
 *
 * <p>Voxel layout is Y-major ({@code (y << 10) | (z << 5) | x}) to maximize cache locality during
 * horizontal chunk-section copies and top-down height/greedy sweeps.
 */
public final class VoxelSection {
    public static final int SIZE = 32;
    public static final int VOLUME = SIZE * SIZE * SIZE;
    public static final ValueLayout.OfLong LONG_LE = ValueLayout.JAVA_LONG_UNALIGNED;
    private static final ValueLayout.OfChar CHAR_LE = ValueLayout.JAVA_CHAR_UNALIGNED;
    private static final long[] EMPTY_PALETTE = new long[0];
    private static final int[] EMPTY_INDICES = new int[0];
    private static final Storage UNIFORM_AIR = new Storage(0, VoxelData.AIR, EMPTY_PALETTE, MemorySegment.NULL);

    private final long key;
    private final @Nullable SectionArenaPool pool;
    private volatile Storage state;
    private int paletteSize;
    private @Nullable Long2IntOpenHashMap paletteLookup;
    private int nonEmptyCount;
    private int revision;
    private boolean released;

    /**
     * Creates an adaptive paletted off-heap section backed by {@code pool}, starting in 0-byte
     * uniform air mode and promoting automatically to 4-bit (16 KiB), 8-bit (32 KiB), or 16-bit
     * (64 KiB) as distinct voxel states are written.
     */
    public VoxelSection(long key, SectionArenaPool pool) {
        this.key = key;
        this.pool = pool;
        this.state = UNIFORM_AIR;
        this.paletteSize = 1;
    }

    /**
     * Legacy constructor wrapping an externally owned raw 256 KiB {@link MemorySegment}.
     */
    public VoxelSection(long key, MemorySegment data) {
        if (data.byteSize() < SectionArenaPool.SECTION_BYTES) {
            throw new IllegalArgumentException("Segment smaller than 256 KiB section size: " + data.byteSize());
        }
        this.key = key;
        this.pool = null;
        this.state = new Storage(64, VoxelData.AIR, EMPTY_PALETTE, data);
        this.paletteSize = 0;
    }

    public static int index(int x, int y, int z) {
        return ((y & 31) << 10) | ((z & 31) << 5) | (x & 31);
    }

    public long key() {
        return key;
    }

    public @Nullable MemorySegment segment() {
        Storage s = this.state;
        return s.bits == 0 ? null : s.seg;
    }

    public long get(int x, int y, int z) {
        return getByIndex(index(x, y, z));
    }

    public long getByIndex(int index) {
        Storage s = this.state;
        int bits = s.bits;
        if (bits == 0) {
            return s.singleValue;
        }
        int pIdx;
        if (bits == 8) {
            pIdx = s.seg.get(ValueLayout.JAVA_BYTE, index) & 0xFF;
        } else if (bits == 4) {
            int b = s.seg.get(ValueLayout.JAVA_BYTE, index >>> 1) & 0xFF;
            pIdx = ((index & 1) == 0) ? (b & 0x0F) : (b >>> 4);
        } else if (bits == 16) {
            pIdx = s.seg.getAtIndex(CHAR_LE, index);
        } else {
            return s.seg.getAtIndex(LONG_LE, index);
        }
        long[] pal = s.palette;
        return pIdx < pal.length ? pal[pIdx] : this.state.palette[pIdx];
    }

    /**
     * Sets one voxel and updates {@link #nonEmptyCount} and {@link #revision} only when changed.
     *
     * @return {@code true} if the voxel value changed.
     */
    public boolean set(int x, int y, int z, long voxel) {
        int idx = index(x, y, z);
        Storage s = this.state;
        int bits = s.bits;
        if (bits == 64) {
            long prev = s.seg.getAtIndex(LONG_LE, idx);
            if (prev == voxel) {
                return false;
            }
            s.seg.setAtIndex(LONG_LE, idx, voxel);
            updateCountAndRev(prev, voxel);
            return true;
        }
        if (bits == 0) {
            if (s.singleValue == voxel) {
                return false;
            }
            promoteZeroTo4Bit(s.singleValue, voxel, idx);
            updateCountAndRev(s.singleValue, voxel);
            return true;
        }

        int prevIdx = readIndexRaw(s, idx);
        long prev = s.palette[prevIdx];
        if (prev == voxel) {
            return false;
        }
        int targetIdx = findOrInsertPalette(voxel);
        writeIndexRaw(this.state, idx, targetIdx);
        updateCountAndRev(prev, voxel);
        return true;
    }

    public void setRawByIndex(int index, long voxel) {
        Storage s = this.state;
        if (s.bits == 64) {
            s.seg.setAtIndex(LONG_LE, index, voxel);
            return;
        }
        if (s.bits == 0) {
            if (s.singleValue == voxel) {
                return;
            }
            promoteZeroTo4Bit(s.singleValue, voxel, index);
            return;
        }
        int targetIdx = findOrInsertPalette(voxel);
        writeIndexRaw(this.state, index, targetIdx);
    }

    /**
     * Bulk-loads a uniform single-value section into 0-byte off-heap mode (or fills legacy 64-bit
     * storage when externally backed).
     */
    public void loadUniform(long value) {
        Storage old = this.state;
        if (old.bits == 64) {
            for (int i = 0; i < VOLUME; i++) {
                old.seg.setAtIndex(LONG_LE, i, value);
            }
            this.nonEmptyCount = VoxelData.isAir(value) ? 0 : VOLUME;
            this.revision++;
            return;
        }
        this.paletteLookup = null;
        this.state = value == VoxelData.AIR
                ? UNIFORM_AIR
                : new Storage(0, value, EMPTY_PALETTE, MemorySegment.NULL);
        this.paletteSize = 1;
        this.nonEmptyCount = VoxelData.isAir(value) ? 0 : VOLUME;
        this.revision++;
        releaseSegmentIfOwned(old);
    }

    /**
     * Bulk-loads a decoded paletted section directly into the tightest off-heap tier (0/4/8/16-bit)
     * without allocating any temporary write hash map.
     */
    public void loadPaletted(long[] decodedPalette, int decodedSize, int[] decodedIndices) {
        if (decodedSize <= 1) {
            loadUniform(decodedSize == 1 ? decodedPalette[0] : VoxelData.AIR);
            return;
        }
        Storage old = this.state;
        if (old.bits == 64) {
            int count = 0;
            for (int i = 0; i < VOLUME; i++) {
                long v = decodedPalette[decodedIndices[i]];
                old.seg.setAtIndex(LONG_LE, i, v);
                if (!VoxelData.isAir(v)) {
                    count++;
                }
            }
            this.nonEmptyCount = count;
            this.revision++;
            return;
        }

        this.paletteLookup = null;
        SectionArenaPool activePool = requirePool();
        int targetBits;
        MemorySegment dst;
        if (decodedSize <= 16) {
            targetBits = 4;
            dst = activePool.acquire4BitCleared();
        } else if (decodedSize <= 256) {
            targetBits = 8;
            dst = activePool.acquire8BitCleared();
        } else {
            targetBits = 16;
            dst = activePool.acquire16BitCleared();
        }

        long[] pal = new long[decodedSize];
        System.arraycopy(decodedPalette, 0, pal, 0, decodedSize);
        int nonEmpty = 0;
        if (targetBits == 4) {
            for (int i = 0; i < VOLUME; i += 2) {
                int i0 = decodedIndices[i] & 0x0F;
                int i1 = decodedIndices[i + 1] & 0x0F;
                dst.set(ValueLayout.JAVA_BYTE, i >>> 1, (byte) (i0 | (i1 << 4)));
                if (!VoxelData.isAir(pal[i0])) nonEmpty++;
                if (!VoxelData.isAir(pal[i1])) nonEmpty++;
            }
        } else if (targetBits == 8) {
            for (int i = 0; i < VOLUME; i++) {
                int pIdx = decodedIndices[i] & 0xFF;
                dst.set(ValueLayout.JAVA_BYTE, i, (byte) pIdx);
                if (!VoxelData.isAir(pal[pIdx])) nonEmpty++;
            }
        } else {
            for (int i = 0; i < VOLUME; i++) {
                int pIdx = decodedIndices[i] & 0xFFFF;
                dst.setAtIndex(CHAR_LE, i, (char) pIdx);
                if (!VoxelData.isAir(pal[pIdx])) nonEmpty++;
            }
        }

        this.state = new Storage(targetBits, VoxelData.AIR, pal, dst);
        this.paletteSize = decodedSize;
        this.nonEmptyCount = nonEmpty;
        this.revision++;
        releaseSegmentIfOwned(old);
    }

    /**
     * Extracts compact deduplicated palette and per-voxel index arrays for fast disk encoding
     * without hashing 64-bit voxels or allocating per-section index buffers when already in
     * paletted mode.
     */
    public @Nullable CompactExport exportForEncoding(int[] scratchIndices, int[] scratchRemap) {
        Storage s = this.state;
        int bits = s.bits;
        if (bits == 0) {
            return new CompactExport(new long[]{s.singleValue}, 1, EMPTY_INDICES);
        }
        if (bits == 4 || bits == 8 || bits == 16) {
            long[] srcPal = s.palette;
            int palLen = srcPal.length;
            int[] remap = scratchRemap.length >= palLen ? scratchRemap : new int[palLen];
            Arrays.fill(remap, 0, palLen, -1);
            long[] outPal = new long[Math.min(Math.max(1, palLen), 64)];
            int outSize = 0;
            int[] indices = scratchIndices;
            if (bits == 4) {
                for (int i = 0; i < VOLUME; i += 2) {
                    int b = s.seg.get(ValueLayout.JAVA_BYTE, i >>> 1) & 0xFF;
                    int p0 = b & 0x0F;
                    int p1 = b >>> 4;
                    int r0 = remap[p0];
                    if (r0 < 0) {
                        r0 = outSize++;
                        if (r0 == outPal.length) outPal = Arrays.copyOf(outPal, outPal.length << 1);
                        outPal[r0] = srcPal[p0];
                        remap[p0] = r0;
                    }
                    indices[i] = r0;
                    int r1 = remap[p1];
                    if (r1 < 0) {
                        r1 = outSize++;
                        if (r1 == outPal.length) outPal = Arrays.copyOf(outPal, outPal.length << 1);
                        outPal[r1] = srcPal[p1];
                        remap[p1] = r1;
                    }
                    indices[i + 1] = r1;
                }
            } else if (bits == 8) {
                for (int i = 0; i < VOLUME; i++) {
                    int p = s.seg.get(ValueLayout.JAVA_BYTE, i) & 0xFF;
                    int r = remap[p];
                    if (r < 0) {
                        r = outSize++;
                        if (r == outPal.length) outPal = Arrays.copyOf(outPal, outPal.length << 1);
                        outPal[r] = srcPal[p];
                        remap[p] = r;
                    }
                    indices[i] = r;
                }
            } else {
                for (int i = 0; i < VOLUME; i++) {
                    int p = s.seg.getAtIndex(CHAR_LE, i);
                    int r = remap[p];
                    if (r < 0) {
                        r = outSize++;
                        if (r == outPal.length) outPal = Arrays.copyOf(outPal, outPal.length << 1);
                        outPal[r] = srcPal[p];
                        remap[p] = r;
                    }
                    indices[i] = r;
                }
            }
            return new CompactExport(outPal, outSize, outSize <= 1 ? EMPTY_INDICES : indices);
        }
        return null;
    }

    /**
     * Releases the temporary write-acceleration palette hash map once bulk writes complete.
     * Must be called while holding the section write lock.
     */
    public void trimWriteCache() {
        this.paletteLookup = null;
    }

    public void recomputeNonEmptyCount() {
        Storage s = this.state;
        if (s.bits == 0) {
            nonEmptyCount = VoxelData.isAir(s.singleValue) ? 0 : VOLUME;
            revision++;
            return;
        }
        int count = 0;
        for (int i = 0; i < VOLUME; i++) {
            if (!VoxelData.isAir(getByIndex(i))) {
                count++;
            }
        }
        nonEmptyCount = count;
        revision++;
    }

    public void clear() {
        Storage old = this.state;
        if (old.bits == 64) {
            old.seg.fill((byte) 0);
        } else {
            this.state = UNIFORM_AIR;
            this.paletteSize = 1;
            this.paletteLookup = null;
            releaseSegmentIfOwned(old);
        }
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

    void releaseTo(SectionArenaPool targetPool) {
        if (!released) {
            released = true;
            Storage s = this.state;
            if (s.bits != 0) {
                targetPool.release(s.seg);
            }
            this.state = UNIFORM_AIR;
            this.paletteLookup = null;
        }
    }

    private void updateCountAndRev(long prev, long voxel) {
        boolean wasAir = VoxelData.isAir(prev);
        boolean nowAir = VoxelData.isAir(voxel);
        if (wasAir && !nowAir) {
            nonEmptyCount++;
        } else if (!wasAir && nowAir) {
            nonEmptyCount--;
        }
        revision++;
    }

    private void promoteZeroTo4Bit(long baseValue, long newValue, int firstIndex) {
        MemorySegment seg = requirePool().acquire4BitCleared();
        long[] pal = new long[16];
        pal[0] = baseValue;
        pal[1] = newValue;
        Storage next = new Storage(4, VoxelData.AIR, pal, seg);
        writeIndexRaw(next, firstIndex, 1);
        this.state = next;
        this.paletteSize = 2;
        this.paletteLookup = null;
    }

    private int findOrInsertPalette(long voxel) {
        Storage s = this.state;
        long[] pal = s.palette;
        int size = this.paletteSize;
        if (size <= 16) {
            for (int i = 0; i < size; i++) {
                if (pal[i] == voxel) {
                    return i;
                }
            }
        } else {
            Long2IntOpenHashMap map = this.paletteLookup;
            if (map == null) {
                map = new Long2IntOpenHashMap(Math.max(32, size * 2));
                map.defaultReturnValue(-1);
                for (int i = 0; i < size; i++) {
                    map.put(pal[i], i);
                }
                this.paletteLookup = map;
            }
            int existing = map.get(voxel);
            if (existing >= 0) {
                return existing;
            }
        }

        int newIdx = size;
        if (s.bits == 4 && newIdx == 16) {
            upgrade4To8(voxel);
        } else if (s.bits == 8 && newIdx == 256) {
            upgrade8To16(voxel);
        } else if (newIdx >= pal.length) {
            int newCap = nextPow2Capped(newIdx + 1, s.bits == 8 ? 256 : VOLUME);
            long[] bigger = Arrays.copyOf(pal, newCap);
            bigger[newIdx] = voxel;
            this.state = new Storage(s.bits, VoxelData.AIR, bigger, s.seg);
            this.paletteSize = newIdx + 1;
            if (this.paletteLookup != null) {
                this.paletteLookup.put(voxel, newIdx);
            }
        } else {
            pal[newIdx] = voxel;
            this.paletteSize = newIdx + 1;
            if (this.paletteLookup != null) {
                this.paletteLookup.put(voxel, newIdx);
            }
        }
        return newIdx;
    }

    private void upgrade4To8(long newVoxel) {
        Storage old = this.state;
        MemorySegment dst = requirePool().acquire8BitCleared();
        for (int i = 0; i < VOLUME; i += 2) {
            int b = old.seg.get(ValueLayout.JAVA_BYTE, i >>> 1) & 0xFF;
            dst.set(ValueLayout.JAVA_BYTE, i, (byte) (b & 0x0F));
            dst.set(ValueLayout.JAVA_BYTE, i + 1, (byte) (b >>> 4));
        }
        long[] pal = Arrays.copyOf(old.palette, 64);
        pal[16] = newVoxel;
        Long2IntOpenHashMap map = new Long2IntOpenHashMap(64);
        map.defaultReturnValue(-1);
        for (int i = 0; i <= 16; i++) {
            map.put(pal[i], i);
        }
        this.paletteLookup = map;
        this.paletteSize = 17;
        this.state = new Storage(8, VoxelData.AIR, pal, dst);
        releaseSegmentIfOwned(old);
    }

    private void upgrade8To16(long newVoxel) {
        Storage old = this.state;
        MemorySegment dst = requirePool().acquire16BitCleared();
        for (int i = 0; i < VOLUME; i++) {
            int p = old.seg.get(ValueLayout.JAVA_BYTE, i) & 0xFF;
            dst.setAtIndex(CHAR_LE, i, (char) p);
        }
        long[] pal = Arrays.copyOf(old.palette, 512);
        pal[256] = newVoxel;
        if (this.paletteLookup != null) {
            this.paletteLookup.put(newVoxel, 256);
        }
        this.paletteSize = 257;
        this.state = new Storage(16, VoxelData.AIR, pal, dst);
        releaseSegmentIfOwned(old);
    }

    private SectionArenaPool requirePool() {
        return Objects.requireNonNull(pool, "Adaptive VoxelSection requires a SectionArenaPool");
    }

    private void releaseSegmentIfOwned(Storage old) {
        if (pool != null && old.bits != 0) {
            pool.release(old.seg);
        }
    }

    private static int readIndexRaw(Storage s, int idx) {
        if (s.bits == 8) {
            return s.seg.get(ValueLayout.JAVA_BYTE, idx) & 0xFF;
        }
        if (s.bits == 4) {
            int b = s.seg.get(ValueLayout.JAVA_BYTE, idx >>> 1) & 0xFF;
            return ((idx & 1) == 0) ? (b & 0x0F) : (b >>> 4);
        }
        return s.seg.getAtIndex(CHAR_LE, idx);
    }

    private static void writeIndexRaw(Storage s, int idx, int pIdx) {
        if (s.bits == 8) {
            s.seg.set(ValueLayout.JAVA_BYTE, idx, (byte) pIdx);
        } else if (s.bits == 4) {
            int byteOff = idx >>> 1;
            int cur = s.seg.get(ValueLayout.JAVA_BYTE, byteOff) & 0xFF;
            int next = ((idx & 1) == 0) ? ((cur & 0xF0) | (pIdx & 0x0F)) : ((cur & 0x0F) | ((pIdx & 0x0F) << 4));
            s.seg.set(ValueLayout.JAVA_BYTE, byteOff, (byte) next);
        } else {
            s.seg.setAtIndex(CHAR_LE, idx, (char) pIdx);
        }
    }

    private static int nextPow2Capped(int min, int cap) {
        int v = Math.max(16, Integer.highestOneBit(min - 1) << 1);
        return Math.min(v, cap);
    }

    public static final class CompactExport {
        private final long[] palette;
        private final int paletteSize;
        private final int[] indices;

        public CompactExport(long[] palette, int paletteSize, int[] indices) {
            this.palette = palette;
            this.paletteSize = paletteSize;
            this.indices = indices;
        }

        public long[] palette() {
            return palette;
        }

        public int paletteSize() {
            return paletteSize;
        }

        public int[] indices() {
            return indices;
        }
    }

    private static final class Storage {
        final int bits;
        final long singleValue;
        final long[] palette;
        final MemorySegment seg;

        Storage(int bits, long singleValue, long[] palette, MemorySegment seg) {
            this.bits = bits;
            this.singleValue = singleValue;
            this.palette = palette;
            this.seg = seg;
        }
    }
}

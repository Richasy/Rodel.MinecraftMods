package io.github.richasy.seemore.core.voxel;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.locks.StampedLock;
import java.util.function.LongConsumer;

/**
 * Striped concurrent off-heap voxel store managing 32x32x32 sections across LOD levels 0..5.
 */
public final class LodWorld implements AutoCloseable {
    private static final int STRIPE_COUNT = 64;
    private static final int STRIPE_MASK = STRIPE_COUNT - 1;

    private final MaterialPalette palette;
    private final SectionArenaPool pool;
    private final Stripe[] stripes;
    private volatile boolean closed;

    public LodWorld(MaterialPalette palette) {
        this.palette = palette;
        this.pool = new SectionArenaPool();
        this.stripes = new Stripe[STRIPE_COUNT];
        for (int i = 0; i < STRIPE_COUNT; i++) {
            this.stripes[i] = new Stripe();
        }
    }

    public MaterialPalette palette() {
        return palette;
    }

    public SectionArenaPool pool() {
        return pool;
    }

    public long offHeapAllocatedBytes() {
        return pool.allocatedBytes();
    }

    public int residentSectionCount() {
        int total = 0;
        for (Stripe stripe : stripes) {
            long stamp = stripe.lock.readLock();
            try {
                total += stripe.sections.size();
            } finally {
                stripe.lock.unlockRead(stamp);
            }
        }
        return total;
    }

    /**
     * Executes a mutating callback while holding the write lock for {@code key}'s stripe.
     */
    public <R> R withSectionWrite(long key, SectionWriter<R> writer) {
        ensureOpen();
        Stripe stripe = stripeFor(key);
        long stamp = stripe.lock.writeLock();
        try {
            VoxelSection section = stripe.sections.get(key);
            if (section == null) {
                section = new VoxelSection(key, pool);
                stripe.sections.put(key, section);
            }
            return writer.write(section);
        } finally {
            stripe.lock.unlockWrite(stamp);
        }
    }

    /**
     * Executes a read callback on {@code key} if resident, returning {@code null} if absent.
     */
    public <R> @Nullable R withSectionRead(long key, SectionReader<R> reader) {
        ensureOpen();
        Stripe stripe = stripeFor(key);
        long stamp = stripe.lock.readLock();
        try {
            VoxelSection section = stripe.sections.get(key);
            if (section == null) {
                return null;
            }
            return reader.read(section);
        } finally {
            stripe.lock.unlockRead(stamp);
        }
    }

    /**
     * Returns a direct reference to a resident section (caller must respect thread lifecycle /
     * read synchronization).
     */
    public @Nullable VoxelSection getSection(long key) {
        if (closed) {
            return null;
        }
        Stripe stripe = stripeFor(key);
        long stamp = stripe.lock.tryOptimisticRead();
        VoxelSection sec = stripe.sections.get(key);
        if (stripe.lock.validate(stamp)) {
            return sec;
        }
        stamp = stripe.lock.readLock();
        try {
            return stripe.sections.get(key);
        } finally {
            stripe.lock.unlockRead(stamp);
        }
    }

    public boolean containsSection(long key) {
        return getSection(key) != null;
    }

    /**
     * Propagates an updated section upward from its LOD level through {@code maxLod}, invoking
     * {@code onModifiedParent} for every parent section whose voxel contents actually changed.
     */
    public void propagateUpward(long startKey, int maxLod, LongConsumer onModifiedParent) {
        ensureOpen();
        int cappedMaxLod = Math.min(maxLod, LodSectionKey.MAX_LOD);
        long currentKey = startKey;
        while (LodSectionKey.lodLevel(currentKey) < cappedMaxLod) {
            VoxelSection child = getSection(currentKey);
            if (child == null) {
                break;
            }
            int cx = LodSectionKey.sectionX(currentKey);
            int cy = LodSectionKey.sectionY(currentKey);
            int cz = LodSectionKey.sectionZ(currentKey);
            long parentKey = LodSectionKey.parentKey(currentKey);
            int octX = cx & 1;
            int octY = cy & 1;
            int octZ = cz & 1;

            boolean changed = withSectionWrite(parentKey, parent ->
                    MipDownsampler.downsampleOctant(child, parent, octX, octY, octZ));
            if (!changed) {
                break;
            }
            onModifiedParent.accept(parentKey);
            currentKey = parentKey;
        }
    }

    public LongArrayList snapshotAllKeys() {
        LongArrayList keys = new LongArrayList();
        for (Stripe stripe : stripes) {
            long stamp = stripe.lock.readLock();
            try {
                keys.addAll(stripe.sections.keySet());
            } finally {
                stripe.lock.unlockRead(stamp);
            }
        }
        return keys;
    }

    /**
     * Releases temporary per-section write hash maps across all loaded sections to keep JVM heap
     * compact after bulk imports or background flushes.
     */
    public void trimAllWriteCaches() {
        if (closed) {
            return;
        }
        for (Stripe stripe : stripes) {
            long stamp = stripe.lock.writeLock();
            try {
                for (VoxelSection section : stripe.sections.values()) {
                    section.trimWriteCache();
                }
            } finally {
                stripe.lock.unlockWrite(stamp);
            }
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (Stripe stripe : stripes) {
            long stamp = stripe.lock.writeLock();
            try {
                for (VoxelSection section : stripe.sections.values()) {
                    section.releaseTo(pool);
                }
                stripe.sections.clear();
            } finally {
                stripe.lock.unlockWrite(stamp);
            }
        }
        pool.close();
    }

    private Stripe stripeFor(long key) {
        long mixed = key ^ (key >>> 33);
        mixed *= 0xFF51_AFD7_ED55_8CCDL;
        mixed ^= mixed >>> 33;
        return stripes[(int) mixed & STRIPE_MASK];
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("LodWorld is closed");
        }
    }

    @FunctionalInterface
    public interface SectionWriter<R> {
        R write(VoxelSection section);
    }

    @FunctionalInterface
    public interface SectionReader<R> {
        R read(VoxelSection section);
    }

    private static final class Stripe {
        final StampedLock lock = new StampedLock();
        final Long2ObjectOpenHashMap<VoxelSection> sections = new Long2ObjectOpenHashMap<>(128);
    }
}

package dev.richasy.terravista.upstream.concurrent.cache;

import dev.richasy.terravista.terrain.BoundedCache;
import dev.richasy.terravista.upstream.concurrent.cache.map.LongMap;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.function.LongFunction;

public class Cache<V extends ExpiringEntry> implements AutoCloseable {
    private final BoundedCache<V> entries;

    public Cache(int capacity, long expireTime, long pollInterval, TimeUnit unit, IntFunction<LongMap<V>> mapFunc) {
        // Capacity bounds replace timer-owned retention. Eviction never destroys a value
        // that another generator thread has already borrowed.
        entries = new BoundedCache<>(capacity, key -> {
            throw new IllegalStateException("A cache factory is required");
        });
    }

    public void remove(long key) {
        entries.remove(key);
    }

    public V get(long key) {
        return entries.getIfPresent(key);
    }

    public V computeIfAbsent(long key, LongFunction<V> factory) {
        return entries.get(key, factory);
    }

    @Override
    public void close() {
        entries.clear();
    }
}

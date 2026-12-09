package dev.richasy.terravista.upstream.concurrent.cache;

import java.util.Collections;
import java.lang.ref.WeakReference;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import dev.richasy.terravista.upstream.concurrent.cache.map.LongMap;
import dev.richasy.terravista.upstream.concurrent.cache.map.StampedBoundLongMap;

@Deprecated
public class CacheManager {
	private static final List<WeakReference<Cache<?>>> CACHES = Collections.synchronizedList(new LinkedList<>());
	
    public static <V extends ExpiringEntry> Cache<V> createCache(long expireTime, long pollInterval, TimeUnit unit) {
    	return createCache(256, expireTime, pollInterval, unit);
    }
	
	public static <V extends ExpiringEntry> Cache<V> createCache(int capacity, long expireTime, long pollInterval, TimeUnit unit) {
		return createCache(capacity, expireTime, pollInterval, unit, StampedBoundLongMap::new);
	}
	
	public static <V extends ExpiringEntry> Cache<V> createCache(int capacity, long expireTime, long pollInterval, TimeUnit unit, IntFunction<LongMap<V>> mapFunc) {
		Cache<V> cache = new Cache<>(capacity, expireTime, pollInterval, unit, mapFunc);
		synchronized (CACHES) {
			CACHES.removeIf(reference -> reference.get() == null);
			CACHES.add(new WeakReference<>(cache));
		}
		return cache;
	}
	
	public static void clear() throws Exception {
		synchronized (CACHES) {
			for (WeakReference<Cache<?>> reference : CACHES) {
				Cache<?> cache = reference.get();
				if (cache != null) {
					cache.close();
				}
			}
			CACHES.clear();
		}
	}
}
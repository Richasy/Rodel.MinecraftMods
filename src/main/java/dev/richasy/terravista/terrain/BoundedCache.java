package dev.richasy.terravista.terrain;

import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.LongFunction;

public final class BoundedCache<T> {
    private final int capacity;
    private final LongFunction<T> factory;
    private final LinkedHashMap<Long, CompletableFuture<T>> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final LongAdder builds = new LongAdder();

    public BoundedCache(int capacity) {
        this(capacity, null);
    }

    public BoundedCache(int capacity, LongFunction<T> factory) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Cache capacity must be positive");
        }
        this.capacity = capacity;
        this.factory = factory;
    }

    public T get(long key) {
        if (factory == null) throw new IllegalStateException("This cache requires an explicit loader");
        return get(key, factory);
    }

    public T get(long key, LongFunction<T> factory) {
        T cached = getIfPresent(key);
        if (cached != null) return cached;
        return await(getFuture(key, value -> CompletableFuture.completedFuture(factory.apply(value))));
    }

    public static <T> T await(CompletableFuture<T> future) {
        if (!future.isDone()) {
            CountDownLatch ready = new CountDownLatch(1);
            future.whenComplete((value, failure) -> ready.countDown());
            ForkJoinPool.ManagedBlocker blocker = new ForkJoinPool.ManagedBlocker() {
                @Override public boolean isReleasable() { return future.isDone(); }
                @Override public boolean block() throws InterruptedException {
                    ready.await();
                    return true;
                }
            };
            boolean interrupted = false;
            while (!future.isDone()) {
                try {
                    // CompletableFuture.join() may re-enter Minecraft's chunk scheduler while a stage is incomplete.
                    ForkJoinPool.managedBlock(blocker);
                } catch (InterruptedException exception) {
                    interrupted = true;
                }
            }
            if (interrupted) Thread.currentThread().interrupt();
        }
        return future.join();
    }

    public CompletableFuture<T> getFuture(long key, LongFunction<CompletableFuture<T>> factory) {
        for (;;) {
            CompletableFuture<T> result;
            CompletableFuture<T> pending = null;
            boolean owner = false;
            synchronized (entries) {
                result = entries.get(key);
                if (result == null) {
                    if (entries.size() == capacity) {
                        var iterator = entries.values().iterator();
                        while (iterator.hasNext()) {
                            CompletableFuture<T> candidate = iterator.next();
                            if (candidate.isDone()) {
                                iterator.remove();
                                break;
                            }
                            if (pending == null) {
                                pending = candidate;
                            }
                        }
                    }
                    if (entries.size() < capacity) {
                        result = new CompletableFuture<>();
                        entries.put(key, result);
                        owner = true;
                    }
                }
            }
            if (result == null) {
                return pending.handle((value, failure) -> null).thenCompose(ignored -> getFuture(key, factory));
            }
            if (owner) {
                CompletableFuture<T> entry = result;
                try {
                    // Publish completion on the producer, not on a waiting ForkJoin worker that can re-enter this cache.
                    factory.apply(key).whenComplete((value, failure) -> {
                        if (failure == null) {
                            builds.increment();
                            entry.complete(value);
                        } else {
                            synchronized (entries) {
                                entries.remove(key, entry);
                            }
                            entry.completeExceptionally(failure);
                        }
                    });
                } catch (Throwable failure) {
                    synchronized (entries) {
                        entries.remove(key, entry);
                    }
                    entry.completeExceptionally(failure);
                }
            }
            return result;
        }
    }

    public T getIfPresent(long key) {
        synchronized (entries) {
            CompletableFuture<T> value = entries.get(key);
            return value != null && value.isDone() && !value.isCompletedExceptionally() ? value.join() : null;
        }
    }

    public void remove(long key) {
        synchronized (entries) {
            entries.remove(key);
        }
    }

    public void clear() {
        synchronized (entries) {
            entries.clear();
        }
    }

    public int size() {
        synchronized (entries) {
            return entries.size();
        }
    }

    public long builds() {
        return builds.sum();
    }
}

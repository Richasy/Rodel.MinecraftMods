package io.github.richasy.seemore.core.pipeline;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.mesh.GreedyMesher;
import io.github.richasy.seemore.core.mesh.SectionMeshData;
import io.github.richasy.seemore.core.voxel.LodWorld;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

/**
 * Stage-isolated, coalesced asynchronous worker pipeline:
 * {@code L0 Ingest -> MIP Propagation (L1..maxLod) -> 6-Direction Greedy Meshing -> Upload Callback}.
 */
public final class LodPipelineScheduler implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-Pipeline");

    private final LodWorld world;
    private final int maxLod;
    private final boolean cullSealedDarkCaves;
    private final Consumer<SectionMeshData> meshReadySink;
    private final @Nullable LongConsumer onParentModified;
    private final ExecutorService mipPool;
    private final ExecutorService meshPool;
    private final ThreadLocal<GreedyMesher.Scratch> scratchPool = ThreadLocal.withInitial(GreedyMesher.Scratch::new);

    private final Set<Long> queuedMipKeys = ConcurrentHashMap.newKeySet();
    private final Set<Long> queuedMeshKeys = ConcurrentHashMap.newKeySet();
    private final AtomicInteger pendingMipJobs = new AtomicInteger();
    private final AtomicInteger pendingMeshJobs = new AtomicInteger();
    private volatile boolean closed;

    public LodPipelineScheduler(
            LodWorld world,
            int maxLod,
            int meshThreads,
            Consumer<SectionMeshData> meshReadySink) {
        this(world, maxLod, meshThreads, meshReadySink, null);
    }

    public LodPipelineScheduler(
            LodWorld world,
            int maxLod,
            int meshThreads,
            Consumer<SectionMeshData> meshReadySink,
            @Nullable LongConsumer onParentModified) {
        this(world, maxLod, meshThreads, false, meshReadySink, onParentModified);
    }

    public LodPipelineScheduler(
            LodWorld world,
            int maxLod,
            int meshThreads,
            boolean cullSealedDarkCaves,
            Consumer<SectionMeshData> meshReadySink,
            @Nullable LongConsumer onParentModified) {
        this.world = world;
        this.maxLod = Math.max(LodSectionKey.MIN_LOD, Math.min(maxLod, LodSectionKey.MAX_LOD));
        this.cullSealedDarkCaves = cullSealedDarkCaves;
        this.meshReadySink = meshReadySink;
        this.onParentModified = onParentModified;
        int effectiveMeshThreads = Math.max(1, meshThreads);
        this.mipPool = Executors.newFixedThreadPool(2, runnable -> {
            Thread t = new Thread(runnable, "SeeMore-MIP");
            t.setDaemon(true);
            return t;
        });
        AtomicInteger meshIdx = new AtomicInteger();
        this.meshPool = Executors.newFixedThreadPool(effectiveMeshThreads, runnable -> {
            Thread t = new Thread(runnable, "SeeMore-Mesh-" + meshIdx.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Schedules an updated L0 section for MIP propagation and greedy meshing (coalesced by key).
     */
    public void markSectionDirty(long sectionKey) {
        if (closed) {
            return;
        }
        scheduleMesh(sectionKey);
        if (LodSectionKey.lodLevel(sectionKey) == 0 && maxLod > 0) {
            if (queuedMipKeys.add(sectionKey)) {
                pendingMipJobs.incrementAndGet();
                mipPool.execute(() -> runMipPropagation(sectionKey));
            }
        }
    }

    public void scheduleMesh(long sectionKey) {
        if (closed) {
            return;
        }
        if (queuedMeshKeys.add(sectionKey)) {
            pendingMeshJobs.incrementAndGet();
            meshPool.execute(() -> runMesh(sectionKey));
        }
    }

    public int pendingMipJobs() {
        return pendingMipJobs.get();
    }

    public int pendingMeshJobs() {
        return pendingMeshJobs.get();
    }

    private void runMipPropagation(long l0Key) {
        try {
            queuedMipKeys.remove(l0Key);
            if (closed) {
                return;
            }
            world.propagateUpward(l0Key, maxLod, parentKey -> {
                if (onParentModified != null) {
                    onParentModified.accept(parentKey);
                }
                scheduleMesh(parentKey);
                scheduleExistingNeighbors(parentKey);
            });
        } catch (Throwable t) {
            LOGGER.error("MIP propagation failed for {}", LodSectionKey.format(l0Key), t);
        } finally {
            pendingMipJobs.decrementAndGet();
        }
    }

    private void scheduleExistingNeighbors(long key) {
        int lod = LodSectionKey.lodLevel(key);
        int sx = LodSectionKey.sectionX(key);
        int sy = LodSectionKey.sectionY(key);
        int sz = LodSectionKey.sectionZ(key);
        long[] neighbors = {
            LodSectionKey.pack(lod, sx + 1, sy, sz),
            LodSectionKey.pack(lod, sx - 1, sy, sz),
            LodSectionKey.pack(lod, sx, sy + 1, sz),
            LodSectionKey.pack(lod, sx, sy - 1, sz),
            LodSectionKey.pack(lod, sx, sy, sz + 1),
            LodSectionKey.pack(lod, sx, sy, sz - 1)
        };
        for (long nk : neighbors) {
            if (world.containsSection(nk)) {
                scheduleMesh(nk);
            }
        }
    }

    private void runMesh(long key) {
        try {
            queuedMeshKeys.remove(key);
            if (closed) {
                return;
            }
            VoxelSection sec = world.getSection(key);
            if (sec == null) {
                return;
            }
            int lod = LodSectionKey.lodLevel(key);
            int sx = LodSectionKey.sectionX(key);
            int sy = LodSectionKey.sectionY(key);
            int sz = LodSectionKey.sectionZ(key);

            VoxelSection posY = world.getSection(LodSectionKey.pack(lod, sx, sy + 1, sz));
            VoxelSection negY = world.getSection(LodSectionKey.pack(lod, sx, sy - 1, sz));
            VoxelSection posZ = world.getSection(LodSectionKey.pack(lod, sx, sy, sz + 1));
            VoxelSection negZ = world.getSection(LodSectionKey.pack(lod, sx, sy, sz - 1));
            VoxelSection posX = world.getSection(LodSectionKey.pack(lod, sx + 1, sy, sz));
            VoxelSection negX = world.getSection(LodSectionKey.pack(lod, sx - 1, sy, sz));

            SectionMeshData mesh = GreedyMesher.mesh(
                    sec,
                    world.palette(),
                    posY,
                    negY,
                    posZ,
                    negZ,
                    posX,
                    negX,
                    scratchPool.get(),
                    cullSealedDarkCaves);
            if (!closed) {
                meshReadySink.accept(mesh);
            }
        } catch (Throwable t) {
            LOGGER.error("Greedy meshing failed for {}", LodSectionKey.format(key), t);
        } finally {
            pendingMeshJobs.decrementAndGet();
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        mipPool.shutdown();
        meshPool.shutdownNow();
        try {
            if (!mipPool.awaitTermination(500, TimeUnit.MILLISECONDS)) {
                mipPool.shutdownNow();
                mipPool.awaitTermination(1500, TimeUnit.MILLISECONDS);
            }
            meshPool.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        queuedMipKeys.clear();
        queuedMeshKeys.clear();
    }
}

package dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile;

import dev.richasy.terravista.terrain.BoundedCache;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.generation.TileGenerator;
import dev.richasy.terravista.upstream.world.worldgen.util.PosUtil;
import org.jetbrains.annotations.Nullable;

public class TileCache implements TileFactory {
    private final int tileSize;
    private final TileGenerator generator;
    private final BoundedCache<Tile> cache;

    public TileCache(int tileSize, boolean queue, TileGenerator generator) {
        this.tileSize = tileSize;
        this.generator = generator;
        // A 16-chunk view spans up to 5x5 tiles; keep room for adjacent LOD generation as well.
        this.cache = new BoundedCache<>(64);
    }

    public TileGenerator getGenerator() {
        return generator;
    }

    @Nullable
    public Tile provideIfPresent(int tileX, int tileZ) {
        return cache.getIfPresent(PosUtil.pack(tileX, tileZ));
    }

    @Override
    public Tile provide(int tileX, int tileZ) {
        long key = PosUtil.pack(tileX, tileZ);
        Tile ready = cache.getIfPresent(key);
        if (ready != null) return ready;
        return BoundedCache.await(cache.getFuture(key, value ->
                generator.generate(PosUtil.unpackLeft(value), PosUtil.unpackRight(value))));
    }

    @Override
    public void queue(int tileX, int tileZ) {
        // Native 26.3 generation requests the shared future on demand.
    }

    @Override
    public void drop(int tileX, int tileZ) {
        // Readers own their tile reference; never reset/recycle published Cell arrays.
        cache.remove(PosUtil.pack(tileX, tileZ));
    }

    @Override
    public int chunkToTile(int chunkCoord) {
        return chunkCoord >> tileSize;
    }

    public int cachedTiles() {
        return cache.size();
    }

    public long generatedTiles() {
        return cache.builds();
    }
}

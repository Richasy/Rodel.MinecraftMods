package dev.richasy.terravista.upstream.world.worldgen;

import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.Levels;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.TileCache;
import dev.richasy.terravista.upstream.world.worldgen.util.Seed;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderGetter;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.Heightmap;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.WorldLookup;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.generation.TileGenerator;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.terrain.BoundedCache;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;

public class GeneratorContext {
    public Seed seed;
    public final long worldSeed;
    public Levels levels;
    public Preset preset;
    public HolderGetter<Noise> noiseLookup;
    public TileGenerator generator;
    @Nullable
    public TileCache cache;
    public WorldLookup lookup;
    private final BoundedCache<Cell> climateCells = new BoundedCache<>(4096, key -> {
        Cell cell = new Cell();
        generator.getHeightmap().apply(cell, (int)(key >> 32), (int)key, true);
        return cell;
    });
    private final ThreadLocal<LastClimateCell> lastClimateCell = ThreadLocal.withInitial(LastClimateCell::new);

    public Cell climateCell(int x, int z) {
        long key = (long)x << 32 | Integer.toUnsignedLong(z);
        LastClimateCell last = lastClimateCell.get();
        if (last.cell == null || last.key != key) {
            Cell cell = climateCells.get(key);
            last.key = key;
            last.cell = cell;
        }
        return last.cell;
    }

    private static final class LastClimateCell {
        private long key;
        private Cell cell;
    }
    
    public GeneratorContext(Preset preset, HolderGetter<Noise> noiseLookup, int seed, int tileSize, int tileBorder, int batchCount, @Nullable TileCache cache) {
        this(preset, noiseLookup, (long) seed, tileSize, tileBorder, batchCount, cache);
    }

    private GeneratorContext(Preset preset, HolderGetter<Noise> noiseLookup, long seed, int tileSize, int tileBorder, int batchCount, @Nullable TileCache cache) {
        this.preset = preset;
        this.noiseLookup = noiseLookup;
        this.worldSeed = seed;
        this.seed = new Seed((int) seed);
        this.levels = new Levels(preset.world().properties.terrainScaler(), preset.world().properties.worldHeight, preset.world().properties.worldDepth, preset.world().properties.seaLevel);
        this.generator = new TileGenerator(Heightmap.make(this), new WorldFilters(this), tileSize, tileBorder, batchCount);
        this.cache = cache;
        this.lookup = new WorldLookup(this);
    }

    public static GeneratorContext makeCached(Preset preset, HolderGetter<Noise> noiseLookup, int seed, int tileSize, int batchCount, boolean queue) {
        return makeCached(preset, noiseLookup, (long) seed, tileSize, batchCount, queue);
    }

    public static GeneratorContext makeCached(Preset preset, HolderGetter<Noise> noiseLookup, long seed, int tileSize, int batchCount, boolean queue) {
    	GeneratorContext ctx = makeUncached(preset, noiseLookup, seed, tileSize, Math.min(2, Math.max(1, preset.filters().erosion.dropletLifetime / 16)), batchCount);
    	ctx.cache = new TileCache(tileSize, queue, ctx.generator);
    	ctx.lookup = new WorldLookup(ctx);
    	return ctx;
    }
    
    public static GeneratorContext makeUncached(Preset preset, HolderGetter<Noise> noiseLookup, int seed, int tileSize, int tileBorder, int batchCount) {
        return makeUncached(preset, noiseLookup, (long) seed, tileSize, tileBorder, batchCount);
    }

    public static GeneratorContext makeUncached(Preset preset, HolderGetter<Noise> noiseLookup, long seed, int tileSize, int tileBorder, int batchCount) {
        return new GeneratorContext(preset, noiseLookup, seed, tileSize, tileBorder, batchCount, null);
    }

    public dev.richasy.terravista.terrain.landscape.SurvivalIsland startingIsland() {
        return generator.getHeightmap().terrain() instanceof dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape l
                ? l.startingIsland() : null;
    }
}

package dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.generation;

import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import dev.richasy.terravista.upstream.concurrent.ThreadPools;
import dev.richasy.terravista.upstream.concurrent.pool.ArrayPool;
import dev.richasy.terravista.terrain.BoundedCache;
import dev.richasy.terravista.upstream.world.worldgen.WorldFilters;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.rivermap.Rivermap;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.Heightmap;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Size;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile.Chunk;
import dev.richasy.terravista.upstream.world.worldgen.util.PosUtil;

public class TileGenerator {
	private Heightmap heightmap;
	private WorldFilters filters;
	private ArrayPool<Cell> cellPool;
	private ArrayPool<Chunk> chunkPool;
	private int tileChunks;
	private int tileBorder;
	private Size tileSizeBlocks;
	private Size tileSizeChunks;
	private int batchSize;
	private int batchCount;
	private final BoundedCache<Cell[]> rawChunks = new BoundedCache<>(4096, key ->
			this.generateRawChunk(PosUtil.unpackLeft(key), PosUtil.unpackRight(key)));
	
	public TileGenerator(Heightmap heightmap, WorldFilters filters, int tileChunks, int tileBorder, int batchCount) {
		this.heightmap = heightmap;
		this.filters = filters;
		this.cellPool = ArrayPool.of(100, (length) -> {
			Cell[] cells = new Cell[length];
			for(int i = 0; i < cells.length; i++) {
				cells[i] = new Cell();
			}
			return cells;
		});
		this.chunkPool = ArrayPool.of(100, Chunk[]::new);
		this.tileChunks = tileChunks;
		this.tileBorder = tileBorder;
		this.tileSizeBlocks = Size.blocks(tileChunks, tileBorder);
		this.tileSizeChunks = Size.chunks(tileChunks, tileBorder);
		this.batchSize = getBatchSize(batchCount, this.tileSizeChunks);
		this.batchCount = batchCount;
	}
	
	public Heightmap getHeightmap() {
		return this.heightmap;
	}

	public int getTileBlockSize() {
		return this.tileSizeBlocks.size();
	}

	public long generatedRawChunks() {
		return this.rawChunks.builds();
	}

	public int cachedRawChunks() {
		return this.rawChunks.size();
	}
	
	public CompletableFuture<Tile> generate(int tileX, int tileZ) {
		Tile tile = this.makeTile(tileX, tileZ);
		CompletableFuture<?>[] futures = new CompletableFuture<?>[this.batchCount * this.batchCount];
		for (int batchZ = 0; batchZ < this.batchCount; batchZ++) {
			for (int batchX = 0; batchX < this.batchCount; batchX++) {
				int chunkX = batchX * this.batchSize;
				int chunkZ = batchZ * this.batchSize;
				futures[batchX * this.batchCount + batchZ] = CompletableFuture.runAsync(() -> {
			        int maxX = Math.min(this.tileSizeChunks.total(), chunkX + this.batchSize);
			        int maxZ = Math.min(this.tileSizeChunks.total(), chunkZ + this.batchSize);
		            for (int cZ = chunkZ; cZ < maxZ; cZ++) {
		            	for (int cX = chunkX; cX < maxX; cX++) {
			            	Chunk chunk = tile.getChunkWriter(cX, cZ);
			            	
			                Cell[] raw = this.rawChunks.get(PosUtil.pack(chunk.getBlockX() >> 4, chunk.getBlockZ() >> 4));
	                    	for (int dz = 0; dz < 16; dz++) {
	                    		for (int dx = 0; dx < 16; dx++) {
		                    		// Adjacent erosion tiles overlap; only their private copies may be filtered.
		                    		chunk.getCell(dx, dz).copyFrom(raw[(dz << 4) | dx]);
			                    }
			                }
			            }
			        }
				}, ThreadPools.WORLD_GEN);
	        }
	    }
		return CompletableFuture.allOf(futures).thenApply((v) -> {
			this.filters.apply(tile, true);
			return tile;
		});
	}

	private Cell[] generateRawChunk(int chunkX, int chunkZ) {
		Cell[] cells = new Cell[256];
		Rivermap rivers = null;
		for (int dz = 0; dz < 16; dz++) {
			for (int dx = 0; dx < 16; dx++) {
				int worldX = (chunkX << 4) + dx;
				int worldZ = (chunkZ << 4) + dz;
				Cell cell = new Cell();
				this.heightmap.applyTerrain(cell, worldX, worldZ);
				rivers = this.heightmap.rivers(cell, rivers);
				this.heightmap.applyRivers(cell, worldX, worldZ, rivers);
				this.heightmap.applyClimate(cell, worldX, worldZ, true);
				cells[(dz << 4) | dx] = cell;
			}
		}
		return cells;
	}
	
	public CompletableFuture<Tile> generateZoomed(float centerX, float centerZ, float zoom, boolean applyOptionalFilters) {
		return this.generateZoomed(centerX, centerZ, zoom, applyOptionalFilters, () -> false);
	}

	/** Generates a preview tile while allowing superseded UI requests to stop work promptly. */
	public CompletableFuture<Tile> generateZoomed(
		float centerX,
		float centerZ,
		float zoom,
		boolean applyOptionalFilters,
		BooleanSupplier cancelled
	) {
		Tile tile = this.makeTile(0, 0);
		CompletableFuture<?>[] futures = new CompletableFuture<?>[this.batchCount * this.batchCount];
        float translateX = centerX - this.tileSizeBlocks.size() * zoom / 2.0F;
        float translateZ = centerZ - this.tileSizeBlocks.size() * zoom / 2.0F;
		for (int batchZ = 0; batchZ < this.batchCount; batchZ++) {
			for (int batchX = 0; batchX < this.batchCount; batchX++) {
				int chunkX = batchX * this.batchSize;
				int chunkZ = batchZ * this.batchSize;
				futures[batchX * this.batchCount + batchZ] = CompletableFuture.runAsync(() -> {
					checkCancelled(cancelled);
						int maxX = Math.min(this.tileSizeChunks.total(), chunkX + this.batchSize);
						int maxZ = Math.min(this.tileSizeChunks.total(), chunkZ + this.batchSize);
						for (int cZ = chunkZ; cZ < maxZ; cZ++) {
							for (int cX = chunkX; cX < maxX; cX++) {
								checkCancelled(cancelled);
								Chunk chunk = tile.getChunkWriter(cX, cZ);

								Rivermap rivers = null;
								for (int dz = 0; dz < 16; dz++) {
									for (int dx = 0; dx < 16; dx++) {
										checkCancelled(cancelled);
										float worldX = (chunk.getBlockX() + dx) * zoom + translateX;
										float worldZ = (chunk.getBlockZ() + dz) * zoom + translateZ;
										Cell cell = chunk.getCell(dx, dz);

										this.heightmap.applyTerrain(cell, worldX, worldZ);
										rivers = this.heightmap.rivers(cell, rivers);
										this.heightmap.applyRivers(cell, worldX, worldZ, rivers);
										this.heightmap.applyClimate(cell, worldX, worldZ, true);
									}
								}
							}
						}
				}, ThreadPools.WORLD_GEN);
	        }
	    }
		return CompletableFuture.allOf(futures).thenApply((v) -> {
			checkCancelled(cancelled);
			this.filters.apply(tile, applyOptionalFilters);
			checkCancelled(cancelled);
			return tile;
		}).whenComplete((result, throwable) -> {
			if (throwable != null) {
				tile.close();
			}
		});
	}

	private static void checkCancelled(BooleanSupplier cancelled) {
		if (cancelled.getAsBoolean()) {
			throw new java.util.concurrent.CancellationException("Preview tile generation superseded");
		}
	}
    
	private Tile makeTile(int x, int z) {
		return new Tile(x, z, this.tileChunks, this.tileBorder, this.tileSizeBlocks, this.tileSizeChunks, this.cellPool.get(this.tileSizeBlocks.arraySize()), this.chunkPool.get(this.tileSizeChunks.arraySize()));
	}
	
    private static int getBatchSize(int batchCount, Size chunkSize) {
        int batchSize = chunkSize.total() / batchCount;
        if (batchSize * batchCount < chunkSize.total()) {
            ++batchSize;
        }
        return batchSize;
    }
}

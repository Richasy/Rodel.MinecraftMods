package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.mixin.NoiseColumnAccessor;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.rivermap.ContinentalHydrology;
import dev.richasy.terravista.upstream.world.worldgen.cell.rivermap.river.RiverCarverSettings.RiverZone;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;

public final class UpstreamHydrology {
    private static final int[] DX = {0, 0, 1, -1};
    private static final int[] DZ = {-1, 1, 0, 0};

    private UpstreamHydrology() {
    }

    public static ChunkState prepare(ChunkAccess chunk, GeneratorContext context) {
        return new ChunkState(chunk, context);
    }

    public static final class ChunkState {
        private final GeneratorContext context;
        private final int minX;
        private final int minZ;
        private final int oceanY;
        private final boolean fitted;
        private final BlockState water = Blocks.WATER.defaultBlockState();
        private final BlockState flowing = water.setValue(BlockStateProperties.LEVEL, 1);
        private final BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        private final Cell[][] cells = new Cell[18][18];
        private final byte[] flow = new byte[256];
        private final boolean hasSurfaceWonderWater;
        private boolean hasFlow;

        private ChunkState(ChunkAccess chunk, GeneratorContext context) {
            this.context = context;
            this.minX = chunk.getPos().getMinBlockX();
            this.minZ = chunk.getPos().getMinBlockZ();
            this.oceanY = context.levels.scale(context.levels.water);
            this.fitted = context.preset.terrain().general.landscapeVersion == 1
                    && context.preset.rivers().lakes.shorelineVersion >= 1;
            Map<Long, Tile> tiles = new HashMap<>();
            for (int x = 0; x < 18; x++) {
                for (int z = 0; z < 18; z++) {
                    int bx = minX + x - 1;
                    int bz = minZ + z - 1;
                    int tx = context.cache.chunkToTile(bx >> 4);
                    int tz = context.cache.chunkToTile(bz >> 4);
                    long key = (long) tx << 32 | Integer.toUnsignedLong(tz);
                    cells[x][z] = tiles.computeIfAbsent(key, ignored -> context.cache.provide(tx, tz)).lookup(bx, bz);
                }
            }
            boolean surfaceWonder = false;
            for (int x = 1; x <= 16 && !surfaceWonder; x++) {
                for (int z = 1; z <= 16; z++) {
                    Cell cell = cells[x][z];
                    if (cell.natural != null && Float.isFinite(cell.natural.wonderWaterLevel())
                            && cell.natural.wonderKind() != dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE
                            && !isWater(cell)) {
                        surfaceWonder = true;
                        break;
                    }
                }
            }
            this.hasSurfaceWonderWater = surfaceWonder;
        }

        public void applyColumn(ChunkAccess chunk, NoiseColumn column, int bx, int bz) {
            int x = bx - minX + 1;
            int z = bz - minZ + 1;
            if (x < 1 || x > 16 || z < 1 || z > 16) return;
            Cell cell = cells[x][z];
            if (cell.hasFlow) {
                flow[((z - 1) << 4) | (x - 1)] = cell.flowAngle;
                hasFlow = true;
            }
            int colMinY = Math.max(chunk.getMinY(), column.minBlockY());
            int colMaxY = Math.min(chunk.getMaxY(), column.maxBlockY());
            int height = context.levels.scale(cell.height);
            if (cell.natural != null && cell.natural.passage() != null && !isWater(cell)
                    && cell.natural.waterDistance() >= 8 && height > oceanY + 1) {
                dryPassageColumn(column, colMinY, colMaxY, cell, cell.natural.passage(), height);
                if (cell.natural.joiningPassage() != null) {
                    dryPassageColumn(column, colMinY, colMaxY, cell, cell.natural.joiningPassage(), height);
                }
            }
            if (cell.natural != null && cell.natural.deepPassage() != null && cell.natural.deepPassage().hasRamp()) {
                dryDeepPassageColumn(column, colMinY, colMaxY, cell.natural.deepPassage(), height);
            }
            if (cell.natural != null && Float.isFinite(cell.natural.wonderWaterLevel()) && !isWater(cell)
                    && cell.natural.wonderKind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE) {
                int poolY = Math.min(colMaxY, Math.min(chunk.getMaxY() - 1, (int) Math.floor(cell.natural.wonderWaterLevel())));
                int minFill = Math.max(colMinY, Math.max(chunk.getMinY() + 2, poolY - 18));
                for (int y = minFill; y <= poolY; y++) {
                    if (column.isEmpty(y)) {
                        column.setFluid(y, water);
                    }
                }
            }
            if (isWater(cell)) {
                int top = Math.min(colMaxY, Math.max(oceanY, waterHeight(context, cell)));
                if (fitted) height = column.findTopSolidBlockY();
                if (top <= height) return;
                int lowest = top;
                for (int i = 0; i < 4; i++) {
                    Cell neighbor = cells[x + DX[i]][z + DZ[i]];
                    if (isWater(neighbor)) lowest = Math.min(lowest, Math.max(oceanY, waterHeight(context, neighbor)));
                }
                boolean transition = lowest < top;
                boolean waterfall = top - lowest > 1;
                if (transition && waterfall && !fitted) height = (height + lowest) / 2;
                NoiseColumnAccessor access = (NoiseColumnAccessor) column;
                for (int y = Math.max(colMinY, height + 1); y <= top; y++) {
                    boolean solid = false;
                    BlockState state = water;
                    boolean update = y == top;
                    if (y == top && transition && !waterfall) {
                        position.set(bx, y, bz);
                        state = chunk.getBiome(bx, y, bz).value().coldEnoughToSnow(position, oceanY)
                                ? Blocks.ICE.defaultBlockState() : flowing;
                        update = false;
                    } else if (y < top && waterfall) {
                        if (y > lowest) {
                            state = flowing;
                            update = true;
                        } else if (fitted) {
                            state = water;
                            update = false;
                        } else {
                            solid = true;
                            update = false;
                        }
                    }
                    int idx = y - column.minBlockY();
                    if (solid) {
                        column.setSolid(y);
                        access.terravista$fluidUpdates().clear(idx);
                    } else {
                        column.setFluid(y, state);
                        access.terravista$fluidUpdates().set(idx, update);
                    }
                }
            } else if (fitted && !cell.terrain.isLake() && !cell.terrain.isDeepOcean() && !cell.terrain.isShallowOcean()) {
                boolean openMouth = cell.natural != null && (cell.natural.mouthWeight() > 0.05f || cell.natural.passage() != null);
                if (!openMouth) {
                    int bankTarget = Integer.MIN_VALUE;
                    if (cell.riverZone == RiverZone.Banks && cell.riverWaterLevel > 0
                            && (cell.natural == null || cell.natural.waterDistance() <= 5.5f)) {
                        bankTarget = Math.max(oceanY, waterHeight(context, cell));
                    }
                    for (int i = 0; i < 4; i++) {
                        Cell neighbor = cells[x + DX[i]][z + DZ[i]];
                        if (neighbor.terrain.isRiver() && neighbor.riverWaterLevel > 0) {
                            bankTarget = Math.max(bankTarget, Math.max(oceanY, waterHeight(context, neighbor)));
                        }
                    }
                    if (bankTarget > Integer.MIN_VALUE) {
                        int actualGround = column.findTopSolidBlockY();
                        if (bankTarget > actualGround && bankTarget - actualGround <= 3 && actualGround >= chunk.getMinY() + 2
                                && !column.isEmpty(actualGround)) {
                            int capped = Math.min(colMaxY, bankTarget);
                            for (int y = Math.max(colMinY, actualGround + 1); y <= capped; y++) {
                                column.setSolid(y);
                            }
                        }
                    }
                }
            } else if ((cell.terrain.isShallowOcean() || cell.terrain.isDeepOcean()) && height <= oceanY) {
                if (oceanY >= colMinY && oceanY <= colMaxY && column.isEmpty(oceanY)) {
                    int minFill = Math.max(colMinY, Math.max(chunk.getMinY() + 1, height - 6));
                    for (int y = oceanY; y >= minFill; y--) {
                        if (!column.isEmpty(y)) break;
                        column.setFluid(y, water);
                    }
                }
            } else if (!fitted && height >= oceanY) {
                int ceiling = height;
                for (int i = 0; i < 4; i++) {
                    Cell neighbor = cells[x + DX[i]][z + DZ[i]];
                    if (neighbor.terrain.isRiver() || neighbor.terrain.isLake()) {
                        ceiling = Math.max(ceiling, waterHeight(context, neighbor));
                    }
                }
                boolean bank = cell.riverZone == RiverZone.Banks || cell.riverZone == RiverZone.ValleyFloor
                        || cell.riverZone == RiverZone.ValleyFadeout;
                if (bank && height > oceanY) ceiling = Math.max(ceiling, waterHeight(context, cell));
                ceiling = Math.min(colMaxY, ceiling);
                for (int y = Math.max(colMinY, height + 1); y <= ceiling; y++) {
                    column.setSolid(y);
                }
            }
        }

        public void finishChunk(ChunkAccess chunk) {
            if (hasSurfaceWonderWater) {
                Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG));
                int[][] wonderWaterGrid = resolveSurfaceWonderWater(chunk, cells, context);
                for (int x = 1; x <= 16; x++) {
                    for (int z = 1; z <= 16; z++) {
                        Cell cell = cells[x][z];
                        if (cell.natural != null && Float.isFinite(cell.natural.wonderWaterLevel())
                                && cell.natural.wonderKind() != dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE
                                && !isWater(cell)) {
                            fillWonderWater(chunk, position, minX + x - 1, minZ + z - 1, x, z, wonderWaterGrid, cell, water);
                        }
                    }
                }
            }
            if (hasFlow) {
                ((AttachmentTarget) chunk).setAttached(RiverFlowData.TYPE, new RiverFlowData(flow, context.preset.flow()));
            }
        }
    }

    private static void dryPassageColumn(NoiseColumn column, int colMinY, int colMaxY, Cell cell,
                                         dev.richasy.terravista.terrain.landscape.CaveGallery.Section section, int height) {
        float shift = height - cell.natural.rawHeight();
        int bottom = Math.max(colMinY, (int) Math.floor(section.floor() + section.lip() * shift) + 1);
        int top = Math.min(colMaxY, (int) Math.ceil(section.top(height, shift)) - 1);
        for (int y = bottom; y <= top; y++) {
            BlockState block = column.getBlock(y);
            if (block == NoiseColumn.SOLID || block.is(Blocks.WATER)) {
                clearColumnBlock(column, y);
            }
        }
    }

    private static void dryDeepPassageColumn(NoiseColumn column, int colMinY, int colMaxY,
                                             dev.richasy.terravista.terrain.landscape.CaveGallery.DeepSection section, int height) {
        for (var cur = section; cur != null; cur = cur.other()) {
            if (!cur.ramp()) continue;
            int bottom = Math.max(colMinY, Math.max(column.minBlockY() + 1, (int) Math.floor(cur.floor()) + 1));
            int top = Math.min(colMaxY, Math.min(height - 3, (int) Math.ceil(cur.top(height)) - 1));
            for (int y = bottom; y <= top; y++) {
                BlockState block = column.getBlock(y);
                if (block != NoiseColumn.SOLID && block.is(Blocks.WATER)) {
                    clearColumnBlock(column, y);
                }
            }
        }
    }

    private static void clearColumnBlock(NoiseColumn column, int y) {
        int idx = y - column.minBlockY();
        if (idx < 0 || idx >= column.sizeY()) return;
        NoiseColumnAccessor access = (NoiseColumnAccessor) column;
        BlockState[] blocks = access.terravista$blocks();
        if (blocks[idx] == NoiseColumn.AIR) return;
        blocks[idx] = NoiseColumn.AIR;
        access.terravista$fluidUpdates().clear(idx);
        if (idx == access.terravista$topIndexY()) {
            int top = idx - 1;
            while (top >= 0 && blocks[top] == NoiseColumn.AIR) top--;
            access.terravista$setTopIndexY(top);
        }
    }

    public static void buildSurface(ChunkAccess chunk, BiomeResolver biomes, GeneratorContext context) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int oceanY = context.levels.scale(context.levels.water);
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState flowing = water.setValue(BlockStateProperties.LEVEL, 1);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        Cell[][] cells = new Cell[18][18];
        byte[] flow = new byte[256];
        boolean hasFlow = false;
        boolean fitted=context.preset.terrain().general.landscapeVersion==1 && context.preset.rivers().lakes.shorelineVersion>=1;
        Map<Long, Tile> tiles = new HashMap<>();
        for (int x = 0; x < 18; x++) {
            for (int z = 0; z < 18; z++) {
                int bx = minX + x - 1;
                int bz = minZ + z - 1;
                int tx = context.cache.chunkToTile(bx >> 4);
                int tz = context.cache.chunkToTile(bz >> 4);
                long key = (long) tx << 32 | Integer.toUnsignedLong(tz);
                cells[x][z] = tiles.computeIfAbsent(key, ignored -> context.cache.provide(tx, tz)).lookup(bx, bz);
            }
        }
        boolean hasSurfaceWonderWater = false;
        for (int x = 1; x <= 16 && !hasSurfaceWonderWater; x++) {
            for (int z = 1; z <= 16; z++) {
                Cell cell = cells[x][z];
                if (cell.natural != null && Float.isFinite(cell.natural.wonderWaterLevel())
                        && cell.natural.wonderKind() != dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE
                        && !isWater(cell)) {
                    hasSurfaceWonderWater = true;
                    break;
                }
            }
        }
        int[][] wonderWaterGrid = hasSurfaceWonderWater ? resolveSurfaceWonderWater(chunk, cells, context) : null;
        for (int x = 1; x <= 16; x++) {
            for (int z = 1; z <= 16; z++) {
                Cell cell = cells[x][z];
                if (cell.hasFlow) {
                    flow[((z - 1) << 4) | (x - 1)] = cell.flowAngle;
                    hasFlow = true;
                }
                int height = context.levels.scale(cell.height);
                int bx = minX + x - 1;
                int bz = minZ + z - 1;
                // Native perched aquifers can fill an otherwise dry, above-sea-level gallery.
                // Resolve only the surveyed void before surface materials, ores and decoration.
                if (cell.natural != null && cell.natural.passage() != null && !isWater(cell)
                        && cell.natural.waterDistance() >= 8 && height > oceanY + 1) {
                    dryPassage(chunk, position, bx, bz, cell, cell.natural.passage(), height);
                    if (cell.natural.joiningPassage() != null)
                        dryPassage(chunk, position, bx, bz, cell, cell.natural.joiningPassage(), height);
                }
                if (cell.natural != null && cell.natural.deepPassage() != null && cell.natural.deepPassage().hasRamp()) {
                    dryDeepPassage(chunk, position, bx, bz, cell.natural.deepPassage(), height);
                }
                if (cell.natural != null && Float.isFinite(cell.natural.wonderWaterLevel()) && !isWater(cell)) {
                    fillWonderWater(chunk, position, bx, bz, x, z, wonderWaterGrid, cell, water);
                }
                if (isWater(cell)) {
                    int top = Math.min(chunk.getMaxY(), Math.max(oceanY, waterHeight(context, cell)));
                    if (fitted) height=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,bx&15,bz&15);
                    if (top <= height) continue;
                    int lowest = top;
                    for (int i = 0; i < 4; i++) {
                        Cell neighbor = cells[x + DX[i]][z + DZ[i]];
                        if (isWater(neighbor)) lowest = Math.min(lowest, Math.max(oceanY, waterHeight(context, neighbor)));
                    }
                    boolean transition = lowest < top;
                    boolean waterfall = top - lowest > 1;
                    if (transition && waterfall && !fitted) height = (height + lowest) / 2;
                    for (int y = Math.max(chunk.getMinY(), height + 1); y <= top; y++) {
                        position.set(bx, y, bz);
                        BlockState state = water;
                        boolean update = y == top;
                        if (y == top && transition && !waterfall) {
                            state = biomes.getBiome(position).value().coldEnoughToSnow(position, oceanY)
                                    ? Blocks.ICE.defaultBlockState() : flowing;
                            update = false;
                        } else if (y < top && waterfall) {
                            state = y > lowest ? flowing : fitted ? water : stone;
                            update = y > lowest;
                        }
                        chunk.setBlockState(position, state, 0);
                        if (update) chunk.markPosForPostProcessing(position);
                    }
                } else if (fitted && !cell.terrain.isLake() && !cell.terrain.isDeepOcean() && !cell.terrain.isShallowOcean()) {
                    // Keep riverbanks flush with adjacent elevated river surfaces after tile smoothing
                    // so post-processing water ticks do not spill sideways and wash away bank vegetation.
                    // Lakes stay exempt so shorelineVersion=1 never recreates suspended lake walls.
                    boolean openMouth = cell.natural != null && (cell.natural.mouthWeight() > 0.05f || cell.natural.passage() != null);
                    if (!openMouth) {
                        int bankTarget = Integer.MIN_VALUE;
                        if (cell.riverZone == RiverZone.Banks && cell.riverWaterLevel > 0
                                && (cell.natural == null || cell.natural.waterDistance() <= 5.5f)) {
                            bankTarget = Math.max(oceanY, waterHeight(context, cell));
                        }
                        for (int i = 0; i < 4; i++) {
                            Cell neighbor = cells[x + DX[i]][z + DZ[i]];
                            if (neighbor.terrain.isRiver() && neighbor.riverWaterLevel > 0) {
                                bankTarget = Math.max(bankTarget, Math.max(oceanY, waterHeight(context, neighbor)));
                            }
                        }
                        if (bankTarget > Integer.MIN_VALUE) {
                            int actualGround = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, bx & 15, bz & 15);
                            if (bankTarget > actualGround && bankTarget - actualGround <= 3 && actualGround >= chunk.getMinY() + 2
                                    && !chunk.getBlockState(position.set(bx, actualGround, bz)).isAir()) {
                                int capped = Math.min(chunk.getMaxY(), bankTarget);
                                for (int y = actualGround + 1; y <= capped; y++) {
                                    chunk.setBlockState(position.set(bx, y, bz), stone, 0);
                                }
                            }
                        }
                    }
                } else if ((cell.terrain.isShallowOcean() || cell.terrain.isDeepOcean()) && height <= oceanY) {
                    // Guard narrow coastal inlets/fjords where the aquifer's chunk-offset grid can step over water.
                    if (chunk.getBlockState(position.set(bx, oceanY, bz)).isAir()) {
                        int minFill = Math.max(chunk.getMinY() + 1, height - 6);
                        for (int y = oceanY; y >= minFill; y--) {
                            position.set(bx, y, bz);
                            if (!chunk.getBlockState(position).isAir()) break;
                            chunk.setBlockState(position, water, 0);
                        }
                    }
                } else if (!fitted && height >= oceanY) {
                    int ceiling = height;
                    for (int i = 0; i < 4; i++) {
                        Cell neighbor = cells[x + DX[i]][z + DZ[i]];
                        if (neighbor.terrain.isRiver() || neighbor.terrain.isLake()) {
                            ceiling = Math.max(ceiling, waterHeight(context, neighbor));
                        }
                    }
                    boolean bank = cell.riverZone == RiverZone.Banks || cell.riverZone == RiverZone.ValleyFloor
                            || cell.riverZone == RiverZone.ValleyFadeout;
                    if (bank && height > oceanY) ceiling = Math.max(ceiling, waterHeight(context, cell));
                    ceiling = Math.min(chunk.getMaxY(), ceiling);
                    for (int y = Math.max(chunk.getMinY(), height + 1); y <= ceiling; y++) {
                        chunk.setBlockState(position.set(bx, y, bz), stone, 0);
                    }
                }
            }
        }
        if (hasFlow) {
            ((AttachmentTarget) chunk).setAttached(RiverFlowData.TYPE, new RiverFlowData(flow, context.preset.flow()));
        }
    }

    private static int[][] resolveSurfaceWonderWater(ChunkAccess chunk, Cell[][] cells, GeneratorContext context) {
        int[][] ground = new int[18][18];
        int[][] level = new int[18][18];
        int minY = chunk.getMinY() + 4, maxY = chunk.getMaxY() - 1;
        for (int x = 0; x < 18; x++) {
            for (int z = 0; z < 18; z++) {
                Cell c = cells[x][z];
                int g = (x >= 1 && x <= 16 && z >= 1 && z <= 16)
                        ? chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, (x - 1) & 15, (z - 1) & 15)
                        : context.levels.scale(c.height);
                ground[x][z] = g;
                if (c.natural != null && Float.isFinite(c.natural.wonderWaterLevel())
                        && c.natural.wonderKind() != dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE
                        && !isWater(c)) {
                    int py = Math.min(maxY, (int) Math.floor(c.natural.wonderWaterLevel()));
                    if (py > g && py - g <= 14 && g >= minY) {
                        level[x][z] = py;
                    }
                }
            }
        }
        // Fixed-point erosion: any water cell adjacent to a lower open ground/water level drains so zero water spills sideways.
        boolean changed = true;
        for (int iter = 0; iter < 32 && changed; iter++) {
            changed = false;
            for (int x = 1; x <= 16; x++) {
                for (int z = 1; z <= 16; z++) {
                    int w = level[x][z];
                    if (w <= 0) continue;
                    int cap = w;
                    for (int i = 0; i < 4; i++) {
                        int nx = x + DX[i], nz = z + DZ[i];
                        int wall = Math.max(ground[nx][nz], level[nx][nz]);
                        if (wall < cap) cap = wall;
                    }
                    int next = cap > ground[x][z] ? cap : 0;
                    if (next != w) {
                        level[x][z] = next;
                        changed = true;
                    }
                }
            }
        }
        return level;
    }

    private static void fillWonderWater(ChunkAccess chunk, BlockPos.MutableBlockPos pos,
                                        int bx, int bz, int cx, int cz, int[][] wonderWaterGrid,
                                        Cell cell, BlockState water) {
        int poolY = Math.min(chunk.getMaxY() - 1, (int) Math.floor(cell.natural.wonderWaterLevel()));
        if (cell.natural.wonderKind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE) {
            // Fill only carved cave-air inside the enclosed subterranean cenote vault up to groundwater level.
            int minFill = Math.max(chunk.getMinY() + 2, poolY - 18);
            for (int y = minFill; y <= poolY; y++) {
                pos.set(bx, y, bz);
                if (chunk.getBlockState(pos).isAir()) {
                    chunk.setBlockState(pos, water, 0);
                }
            }
            return;
        }
        if (wonderWaterGrid == null) return;
        int safePoolY = wonderWaterGrid[cx][cz];
        if (safePoolY <= 0) return;
        int ground = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, bx & 15, bz & 15);
        for (int y = ground + 1; y <= safePoolY; y++) {
            pos.set(bx, y, bz);
            if (chunk.getBlockState(pos).isAir()) {
                chunk.setBlockState(pos, water, 0);
            }
        }
    }

    private static void dryPassage(ChunkAccess chunk, BlockPos.MutableBlockPos pos, int x, int z, Cell cell,
                                   dev.richasy.terravista.terrain.landscape.CaveGallery.Section section, int height) {
        float shift = height - cell.natural.rawHeight();
        int bottom = Math.max(chunk.getMinY(), (int)Math.floor(section.floor() + section.lip() * shift) + 1);
        int top = Math.min(chunk.getMaxY(), (int)Math.ceil(section.top(height, shift)) - 1);
        for (int y = bottom; y <= top; y++) {
            pos.set(x, y, z);
            var block = chunk.getBlockState(pos);
            if (block.is(Blocks.WATER) || block.is(Blocks.STONE) || block.is(Blocks.DEEPSLATE))
                chunk.setBlockState(pos, Blocks.CAVE_AIR.defaultBlockState(), 0);
        }
    }

    private static void dryDeepPassage(ChunkAccess chunk, BlockPos.MutableBlockPos pos, int x, int z,
                                       dev.richasy.terravista.terrain.landscape.CaveGallery.DeepSection section, int height) {
        for (var cur = section; cur != null; cur = cur.other()) {
            if (!cur.ramp()) continue;
            int bottom = Math.max(chunk.getMinY() + 1, (int) Math.floor(cur.floor()) + 1);
            int top = Math.min(chunk.getMaxY() - 1, Math.min(height - 3, (int) Math.ceil(cur.top(height)) - 1));
            for (int y = bottom; y <= top; y++) {
                pos.set(x, y, z);
                var block = chunk.getBlockState(pos);
                if (block.is(Blocks.WATER)) {
                    chunk.setBlockState(pos, Blocks.CAVE_AIR.defaultBlockState(), 0);
                }
            }
        }
    }

    public static boolean isWater(Cell cell) {
        return (cell.terrain.isRiver() || cell.terrain.isLake() || cell.terrain.isWetland())
                && cell.riverWaterLevel > 0;
    }

    public static int waterHeight(GeneratorContext context, Cell cell) {
        if (context.preset.terrain().general.landscapeVersion == 1) {
            return cell.riverWaterLevel > 0 ? context.levels.scale(cell.riverWaterLevel) : context.levels.waterY;
        }
        return context.levels.scale(ContinentalHydrology.getComplexWaterHeight(
                cell.waterTable, cell.globalContinentScale, cell.continentSizeModifier) + context.levels.water);
    }
}

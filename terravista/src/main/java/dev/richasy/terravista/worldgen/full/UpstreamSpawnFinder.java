package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.upstream.data.worldgen.preset.settings.SpawnType;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

public final class UpstreamSpawnFinder {
    private UpstreamSpawnFinder() {
    }

    public static BlockPos find(RandomState state, GeneratorContext context) {
        return find(state, context, false);
    }

    public static BlockPos findNaturalStart(RandomState state, GeneratorContext context) {
        var island=context.startingIsland();
        if(island!=null) {
            BlockPos best=null; double rank=Double.POSITIVE_INFINITY;
            int rx=16*Math.round(13*island.homeScale()),rz=16*Math.round(10*island.homeScale());
            var mine = context.preset.world().properties.islandLandformVersion >= 5
                    && context.generator.getHeightmap().terrain() instanceof dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape coupled
                    ? coupled.homeMine() : null;
            for(int dz=-rz;dz<=rz;dz+=16) for(int dx=-rx;dx<=rx;dx+=16) {
                int x=island.centerX()+dx+8,z=island.centerZ()+dz+8;
                var land=island.homeGround(x,z);
                if(land.shore()<20 || land.shore()>105) continue;
                var cell=context.climateCell(x,z);
                double height=cell.height*context.levels.terrainScaleFactor;
                double cost=Math.abs(land.shore()-40)*0.45+Math.max(0,height-context.levels.waterY-15)
                        +land.exposure()*16 + Math.abs(land.v()+0.28)*9;
                if (mine != null) {
                    double dMine = Math.hypot(x - mine.mouth().x(), z - mine.mouth().z());
                    if (dMine < 28) cost += (28 - dMine) * 0.9;
                    else if (dMine > 145) cost += (dMine - 145) * 0.08;
                }
                if(cost<rank && dryPatch(context,x,z)){rank=cost;best=new BlockPos(x,0,z);}
            }
            if(best!=null) return best;
            for(int r=0;r<=128;r+=16) for(int dz=-r;dz<=r;dz+=16) for(int dx=-r;dx<=r;dx+=16) {
                int x=island.centerX()+dx+8,z=island.centerZ()+dz+8;
                if(Math.max(Math.abs(dx),Math.abs(dz))==r && island.homeGround(x,z).shore()>8
                        && Double.isFinite(dryHeight(context,x,z))) return new BlockPos(x,0,z);
            }
            return new BlockPos(island.centerX(),0,island.centerZ());
        }
        BlockPos ranked = find(state, context, true);
        if (context.preset.climate().ecotoneVersion < 2
                || context.preset.world().properties.spawnType != SpawnType.CONTINENT_CENTER) return ranked;
        return dryStart(context, ranked);
    }

    static BlockPos dryStart(GeneratorContext context, BlockPos ranked) {
        int cx = (ranked.getX() & ~15) + 8, cz = (ranked.getZ() & ~15) + 8;
        if (dryPatch(context, cx, cz)) return ranked;
        // A nominal continent center can lie several kilometres offshore. Search numerically,
        // not by force-generating chunks, and change only initial spawn, never structure origins.
        int limit = Math.clamp(context.preset.world().continent.continentScale * 8, 8192, 32768);
        for (int r = 64; r <= limit;) {
            int step = r < 512 ? 64 : r < 2048 ? 128 : r < 8192 ? 256 : 512;
            BlockPos best = null;
            long bestDistance = Long.MAX_VALUE;
            for (int along = -r; along <= r; along += step) {
                for (int edge = 0; edge < 4; edge++) {
                    if (edge >= 2 && Math.abs(along) == r) continue;
                    int dx = edge < 2 ? along : edge == 2 ? -r : r;
                    int dz = edge >= 2 ? along : edge == 0 ? -r : r;
                    long distance = (long) dx * dx + (long) dz * dz;
                    if (distance < bestDistance && dryPatch(context, cx + dx, cz + dz)) {
                        best = new BlockPos(cx + dx, 0, cz + dz);
                        bestDistance = distance;
                    }
                }
            }
            if (best != null) return best;
            r += step;
        }
        return ranked;
    }

    static boolean dryPatch(GeneratorContext context, int cx, int cz) {
        double center = dryHeight(context, cx, cz);
        if (!Double.isFinite(center)) return false;
        for (int dz = -16; dz <= 16; dz += 16) {
            for (int dx = -16; dx <= 16; dx += 16) {
                if (dx == 0 && dz == 0) continue;
                double h = dryHeight(context, cx + dx, cz + dz);
                if (!Double.isFinite(h) || Math.abs(h - center) > 8) return false;
            }
        }
        return true;
    }

    private static double dryHeight(GeneratorContext context, int x, int z) {
        var cell = context.climateCell(x, z);
        if (cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean() || cell.terrain.isRiver()
                || cell.terrain.isLake() || cell.terrain.isWetland() || cell.terrain.isVolcano()) return Double.NaN;
        double h = cell.height * context.levels.terrainScaleFactor;
        double head = Math.max(context.levels.waterLevel, cell.riverWaterLevel * context.levels.terrainScaleFactor);
        return h >= head + 4 ? h : Double.NaN;
    }

    private static BlockPos find(RandomState state, GeneratorContext context, boolean preferGround) {
        var properties = context.preset.world().properties;
        BlockPos center = properties.spawnType.getSearchCenter(context, properties);
        List<Climate.ParameterPoint> targets = properties.spawnType.getParameterPoints();
        if (properties.spawnType == SpawnType.USER_SELECTED || properties.spawnType == SpawnType.WORLD_ORIGIN
                || targets.isEmpty()) return center;
        Climate.Sampler sampler = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        GeneratorContext terrain = preferGround ? context : null;
        BlockPos origin = preferGround ? center : BlockPos.ZERO;
        Result result = fitness(targets, sampler, terrain, origin, center.getX(), center.getZ(), Long.MAX_VALUE);
        result = search(targets, sampler, terrain, origin, result, 2048, 512);
        return search(targets, sampler, terrain, origin, result, 512, 32).position();
    }

    private static Result search(List<Climate.ParameterPoint> targets, Climate.Sampler sampler, GeneratorContext context,
                                 BlockPos origin, Result result, float radius, float step) {
        float angle = 0, distance = step;
        BlockPos center = result.position();
        while (distance <= radius) {
            int x = center.getX() + (int)(Math.sin(angle) * distance);
            int z = center.getZ() + (int)(Math.cos(angle) * distance);
            Result candidate = fitness(targets, sampler, context, origin, x, z, result.fitness());
            if (candidate.fitness() < result.fitness()) result = candidate;
            angle += step / distance;
            if (angle > Math.PI * 2) {
                angle = 0;
                distance += step;
            }
        }
        return result;
    }

    private static Result fitness(List<Climate.ParameterPoint> targets, Climate.Sampler sampler, GeneratorContext context,
                                  BlockPos origin, int x, int z, long best) {
        long dx = (long)x - origin.getX();
        long dz = (long)z - origin.getZ();
        long distancePenalty = (long)(10000.0f * 10000.0f
                * Math.pow((dx * dx + dz * dz) / (2500.0 * 2500.0), 2));
        int bx = QuartPos.toBlock(QuartPos.fromBlock(x));
        int bz = QuartPos.toBlock(QuartPos.fromBlock(z));
        Climate.TargetPoint point = Climate.target(sampler.temperature().sampleValue(bx, 0, bz),
                sampler.humidity().sampleValue(bx, 0, bz), sampler.continentalness().sampleValue(bx, 0, bz),
                sampler.erosion().sampleValue(bx, 0, bz), 0, sampler.weirdness().sampleValue(bx, 0, bz));
        long climatePenalty = Long.MAX_VALUE;
        for (var target : targets) climatePenalty = Math.min(climatePenalty, target.fitness(point));
        long total = addPenalty(distancePenalty, climatePenalty);
        if (context == null) return new Result(new BlockPos(x, 0, z), total);
        var cell = context.climateCell(bx, bz);
        double height = cell.height * context.levels.terrainScaleFactor;
        int water = UpstreamHydrology.isWater(cell) ? Math.max(context.levels.waterY, UpstreamHydrology.waterHeight(context, cell))
                : context.levels.waterY;
        double elevation = Math.max(0, height - context.levels.waterLevel - 64) / 64.0;
        double wetness = Math.max(0, water + 3 - height) / 8.0;
        long terrainPenalty = (long)(100_000_000.0 * (elevation * elevation + wetness * wetness));
        total = addPenalty(total, terrainPenalty);
        if (total < best) {
            // Raw climate cells are sufficient for ranking; never generate erosion tiles just to choose a spawn.
            double rise = 0;
            rise = Math.max(rise, Math.abs(context.climateCell(bx - 8, bz).height * context.levels.terrainScaleFactor - height));
            rise = Math.max(rise, Math.abs(context.climateCell(bx + 8, bz).height * context.levels.terrainScaleFactor - height));
            rise = Math.max(rise, Math.abs(context.climateCell(bx, bz - 8).height * context.levels.terrainScaleFactor - height));
            rise = Math.max(rise, Math.abs(context.climateCell(bx, bz + 8).height * context.levels.terrainScaleFactor - height));
            double steepness = Math.max(0, rise - 4) / 8.0;
            total = addPenalty(total, (long)(100_000_000.0 * steepness * steepness));
        }
        return new Result(new BlockPos(x, 0, z), total);
    }

    private static long addPenalty(long value, long penalty) {
        return value > Long.MAX_VALUE - penalty ? Long.MAX_VALUE : value + penalty;
    }

    private record Result(BlockPos position, long fitness) {
    }
}

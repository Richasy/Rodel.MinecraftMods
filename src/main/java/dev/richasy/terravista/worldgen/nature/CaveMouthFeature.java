package dev.richasy.terravista.worldgen.nature;

import dev.richasy.terravista.terrain.landscape.CaveMouth;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import dev.richasy.terravista.worldgen.compat.Feature;
import dev.richasy.terravista.worldgen.compat.FeaturePlaceContext;
import dev.richasy.terravista.worldgen.compat.NoneFeatureConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.AbstractHugeMushroomFeature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;

public final class CaveMouthFeature extends Feature<NoneFeatureConfiguration> {
    public static final CaveMouthFeature INSTANCE = new CaveMouthFeature();
    private CaveMouthFeature() { super(NoneFeatureConfiguration.CODEC); }
    public static void bootstrap() { INSTANCE.register("cave_mouth"); }

    public static boolean allowsSurfacePlacement(WorldGenLevel level, BlockPos position,
                                                 net.minecraft.world.level.levelgen.feature.Feature feature) {
        var generator = context(level);
        if (generator == null || generator.preset.caves().entranceVersion == 0
                || !(generator.generator.getHeightmap().terrain() instanceof CoupledLandscape landscape)) return true;
        if(generator.preset.caves().entranceVersion>=4) {
            // These run after density/aquifers. A sulfur pool can remove the floor under an already dry passage.
            int x=position.getX(), y=position.getY(), z=position.getZ();
            if (generator.preset.caves().entranceVersion >= 6 && isRootedSulfurSpring(level, feature)) {
                return allowsRootedSulfurSpring(level, generator, landscape, x, y, z);
            }
            if(feature instanceof net.minecraft.world.level.levelgen.feature.LakeFeature
                    && crossesWalk(landscape,x,y,z,8,4,4)) return false;
            if(feature instanceof net.minecraft.world.level.levelgen.feature.WaterloggedVegetationPatchFeature
                    && crossesWalk(landscape,x,y,z,8,6,6)) return false;
            if(feature instanceof net.minecraft.world.level.levelgen.feature.SpringFeature
                    && crossesWalk(landscape,x,y,z,7,9,1)) return false;
            if(feature instanceof net.minecraft.world.level.levelgen.feature.SpeleothemFeature
                    && crossesWalk(landscape,x,y,z,0,4,4)) return false;
            if(feature instanceof net.minecraft.world.level.levelgen.feature.LargeSpeleothemFeature large
                    && crossesWalk(landscape,x,y,z,Math.min(64,large.columnRadius().maxInclusive()+2),
                    large.floorToCeilingSearchRange(),large.floorToCeilingSearchRange())) return false;
        }
        if (generator.preset.caves().entranceVersion >= 2 && !(feature instanceof TreeFeature)
                && !(feature instanceof AbstractHugeMushroomFeature)
                && !(feature instanceof net.minecraft.world.level.levelgen.feature.BlockBlobFeature)
                && !dev.richasy.terravista.upstream.world.worldgen.feature.FTFFeatures.TEMPLATE.owns(feature)) return true;
        boolean protectedMouth = landscape.mouthsNear(position.getX(), position.getZ(), 16).stream()
                .anyMatch(mouth -> mouth.protectsVegetation(position.getX(), position.getZ()));
        if (!protectedMouth) return true;
        var cell = generator.climateCell(position.getX(), position.getZ());
        int surface = generator.levels.scale(cell.height);
        return position.getY() < surface - 16 || position.getY() > surface + 48;
    }

    private static boolean isRootedSulfurSpring(WorldGenLevel level,
                                                net.minecraft.world.level.levelgen.feature.Feature feature) {
        if (!(feature instanceof net.minecraft.world.level.levelgen.feature.RootSystemFeature root)) return false;
        return root.rootStateProvider().value()
                .getState(level, net.minecraft.util.RandomSource.create(0L), BlockPos.ZERO)
                .is(Blocks.SULFUR);
    }

    private static boolean allowsRootedSulfurSpring(WorldGenLevel level, GeneratorContext generator,
                                                    CoupledLandscape landscape, int x, int y, int z) {
        var cell = generator.climateCell(x, z);
        int surfaceY = generator.levels.scale(cell.height);
        int midY = (y + surfaceY) / 2;
        int halfSpan = Math.max(10, Math.abs(surfaceY - y) / 2 + 12);
        if (crossesWalk(landscape, x, midY, z, 12, halfSpan, halfSpan) || !landscape.mouthsNear(x, z, 32).isEmpty()) {
            return false;
        }
        var island = generator.startingIsland();
        boolean onIsland = island != null && island.weight(x, z) >= 0.5f;
        if (onIsland) {
            var g = island.ground(x, z);
            if (g.kind() != dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.RIFT_SHIELD
                    || g.skin() != dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.VOLCANIC_ROCK
                    || g.shore() < 18f) {
                return false;
            }
        }
        if (!inGeothermalVentPocket(generator.worldSeed, x, z, onIsland)) {
            return false;
        }
        return !hasNearbySurfaceSpring(level, x, surfaceY, z, 16);
    }

    private static boolean hasNearbySurfaceSpring(WorldGenLevel level, int x, int surfaceY, int z, int radius) {
        int minY = Math.max(level.getMinY(), surfaceY - 12);
        int maxY = Math.min(level.getMaxY() - 1, surfaceY + 8);
        var pos = new BlockPos.MutableBlockPos();
        for (int dz = -radius; dz <= radius; dz++) {
            int bz = z + dz;
            for (int dx = -radius; dx <= radius; dx++) {
                int bx = x + dx;
                if (!level.hasChunk(bx >> 4, bz >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    if (level.getBlockState(pos.set(bx, y, bz)).is(Blocks.POTENT_SULFUR)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean inGeothermalVentPocket(long worldSeed, int x, int z, boolean islandVolcanicCore) {
        final int cellSize = islandVolcanicCore ? 56 : 84;
        final int margin = islandVolcanicCore ? 17 : 24;
        final int halfWindow = 8;
        int cx = Math.floorDiv(x, cellSize);
        int cz = Math.floorDiv(z, cellSize);
        long h = mix64(worldSeed ^ (cx * 0x9E3779B97F4A7C15L) ^ (cz * 0xBF58476D1CE4E5B9L) ^ 0x51C0F3E1L);
        int span = cellSize - 2 * margin + 1;
        int vx = cx * cellSize + margin + Math.floorMod((int) h, span);
        int vz = cz * cellSize + margin + Math.floorMod((int) (h >>> 32), span);
        return Math.abs(x - vx) <= halfWindow && Math.abs(z - vz) <= halfWindow;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var generator = context(level);
        if (generator == null || generator.preset.caves().entranceVersion == 0
                || !(generator.generator.getHeightmap().terrain() instanceof CoupledLandscape landscape)) return false;
        int minX = context.origin().getX() & ~15, minZ = context.origin().getZ() & ~15;
        boolean placed = false;
        for (var raw : landscape.mouthsNear(minX + 8, minZ + 8, generator.preset.caves().entranceVersion >= 2 ? 36 : 24)) {
            var mouth = resolve(generator, raw);
            if (obstructed(level, mouth, minX, minZ)) continue;
            placed |= build(level, generator, mouth, minX, minZ);
        }
        return placed;
    }

    public static CaveMouth resolve(GeneratorContext generator, CaveMouth raw) {
        int bx = (int) Math.floor(raw.x()), bz = (int) Math.floor(raw.z());
        var center = generator.cache.provideAtChunk(bx >> 4, bz >> 4).lookup(bx, bz);
        float delta = center.natural == null ? 0
                : center.height * generator.levels.terrainScaleFactor - center.natural.rawHeight();
        int ax = (int) Math.floor(raw.x() - raw.dx() * 18), az = (int) Math.floor(raw.z() - raw.dz() * 18);
        var approach = generator.cache.provideAtChunk(ax >> 4, az >> 4).lookup(ax, az);
        return new CaveMouth(raw.x(), raw.y() + delta, raw.z(), raw.dx(), raw.dz(), raw.radius(),
                raw.ruins(), raw.seed(), approach.height * generator.levels.terrainScaleFactor, raw.bedded());
    }

    public static boolean protectsWalkColumn(WorldGenLevel level,BlockPos pos,int range) {
        var c=context(level);
        if(c==null || c.preset.caves().entranceVersion<4
                || (!c.preset.world().properties.startingIsland && c.preset.caves().entranceVersion<5)
                || !(c.generator.getHeightmap().terrain() instanceof CoupledLandscape terrain)) return false;
        return crossesWalk(terrain,pos.getX(),pos.getY(),pos.getZ(),0,range,range);
    }

    private static boolean crossesWalk(CoupledLandscape landscape,int x,int y,int z,int radius,int down,int up) {
        var mine=landscape.homeMine();
        if(mine!=null && mine.crossesWalk(x,y,z,radius,down,up)) return true;
        var island=landscape.startingIsland();
        if (island!=null && island.hollow()!=null
                && dev.richasy.terravista.terrain.landscape.HomeIslandMine.crossesWalk(
                        island.hollow().gallery(),x,y,z,radius,down,up)) return true;
        return landscape.crossesDeepWalk(x, y, z, radius, down, up);
    }

    private static GeneratorContext context(WorldGenLevel level) {
        var state = level.getLevel().getChunkSource().randomState();
        return (Object) state instanceof FTFRandomState owner ? owner.generatorContext() : null;
    }

    private static boolean replaceable(BlockState state) {
        if (!state.getFluidState().isEmpty()) return false;
        return state.isAir() || state.is(BlockTags.REPLACEABLE) || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.LEAVES)
                || soil(state) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY) || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.PACKED_MUD)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.SMOOTH_SANDSTONE)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.SNOW) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.BROWN_MUSHROOM)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MOSS_CARPET)
                || state.is(NaturalBlocks.LIMESTONE) || state.is(NaturalBlocks.WEATHERED_LIMESTONE)
                || state.is(NaturalBlocks.PEAT) || state.is(NaturalBlocks.ALLUVIAL_SILT);
    }

    private static boolean soil(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM)
                || state.is(NaturalBlocks.PEAT) || state.is(NaturalBlocks.ALLUVIAL_SILT);
    }

    private static boolean aridSurface(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.PACKED_MUD)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.SANDSTONE);
    }

    private static boolean obstructed(WorldGenLevel level, CaveMouth mouth, int minX, int minZ) {
        var pos = new BlockPos.MutableBlockPos();
        for (int step = -17; step <= 7; step++) {
            for (int side = -1; side <= 1; side++) {
                int x = Math.round(mouth.x() + mouth.dx() * step - mouth.dz() * side);
                int z = Math.round(mouth.z() + mouth.dz() * step + mouth.dx() * side);
                if ((x & ~15) != minX || (z & ~15) != minZ) continue;
                for (int h = 1; h <= 3; h++) {
                    var state = level.getBlockState(pos.set(x, mouth.floor(mouth.forward(x, z)) + h, z));
                    if (!state.getFluidState().isEmpty()
                            || !replaceable(state) && !(mouth.ruins() && state.is(Blocks.RAIL))) return true;
                }
            }
        }
        return false;
    }

    private static boolean build(WorldGenLevel level, GeneratorContext generator, CaveMouth mouth, int minX, int minZ) {
        boolean changed = false;
        var pos = new BlockPos.MutableBlockPos();
        for (int z = minZ; z < minZ + 16; z++) {
            for (int x = minX; x < minX + 16; x++) {
                float t = mouth.forward(x, z), side = mouth.side(x, z);
                if (Math.abs(side) > 14 || t < (mouth.bedded() ? -37 : -22) || t > 12) continue;
                var cell = generator.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                float weather = mouth.weather(side, t), erosion = mouth.erosion(x, z);
                boolean gallery = generator.preset.caves().entranceVersion >= 3;
                boolean path = t >= -18 && t <= (gallery ? 12 : 8) && Math.abs(side) < 2.1f;
                int floor = t < 0 ? Math.min(mouth.floor(t), generator.levels.scale(cell.height) - 1) : mouth.floor(t);
                if (gallery && t > 6 && cell.natural.passage() != null) {
                    var section = cell.natural.passage();
                    float galleryFloor = (float) Math.floor(section.floor()
                            + section.lip() * (generator.levels.scale(cell.height) - cell.natural.rawHeight()));
                    float blend = Math.clamp((t - 6f) / 6f, 0f, 1f);
                    floor = Math.round(mouth.floor(t) + (galleryFloor - mouth.floor(t)) * blend);
                }
                if (mouth.bedded() && (cell.terrain.isLake() || cell.terrain.isRiver()
                        || cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean())) continue;
                int wornGround = ground;
                if (!path && erosion > (mouth.bedded() ? 0.36f : 0.3f)) {
                    int cut = erosion > 0.8f ? 2 : 1;
                    for (int y = ground; y > ground - cut; y--) {
                        pos.set(x, y, z);
                        var soil = level.getBlockState(pos);
                        if (!soil.getFluidState().isEmpty() || !soil(soil) && !soil.is(Blocks.SNOW) && !soil.is(Blocks.SNOW_BLOCK)) break;
                        changed |= level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        wornGround = y - 1;
                    }
                    if (wornGround < ground) {
                        for (int y = ground + 1; y <= ground + 2; y++) {
                            pos.set(x, y, z);
                            var cover = level.getBlockState(pos);
                            if (cover.getFluidState().isEmpty() && (cover.is(BlockTags.REPLACEABLE) || cover.is(Blocks.SNOW) || cover.is(Blocks.SNOW_BLOCK))) {
                                changed |= level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                    }
                    pos.set(x, wornGround, z);
                    var worn = level.getBlockState(pos);
                    if (soil(worn)) {
                        changed |= level.setBlock(pos, weather > 0.58f ? Blocks.GRAVEL.defaultBlockState()
                                : weather < 0.25f ? Blocks.PODZOL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState(), 2);
                    } else if (aridSurface(worn)) {
                        changed |= level.setBlock(pos, weather > 0.52f ? Blocks.GRAVEL.defaultBlockState()
                                : Blocks.COARSE_DIRT.defaultBlockState(), 2);
                    }
                }
                int firstRock = Integer.MAX_VALUE, lastRock = Integer.MIN_VALUE;
                if (mouth.bedded()) {
                    float top = mouth.ledgeTop(side, t);
                    if (Float.isFinite(top)) {
                        firstRock = (int) Math.ceil(mouth.y() - 4);
                        lastRock = (int) Math.floor(mouth.y() + top);
                    }
                } else for (int y = (int) mouth.y() - 8; y <= mouth.y() + 9; y++) {
                    if (mouth.rock(x, y, z)) {
                        firstRock = Math.min(firstRock, y);
                        lastRock = y;
                    }
                }
                for (int y = Math.max(level.getMinY() + 1, (int) mouth.y() - 8);
                     y <= Math.min(level.getMaxY() - 1, (int) mouth.y() + 9); y++) {
                    pos.set(x, y, z);
                    var before = level.getBlockState(pos);
                    if (!replaceable(before)) continue;
                    BlockState state = null;
                    if (path && Math.abs(side) < 1.9f && y > floor && y <= floor + 3
                            && (gallery || y < floor + 3 || Math.abs(side) < 1.15f || t < -3)) state = Blocks.AIR.defaultBlockState();
                    else if (path && y == floor) {
                        if (mouth.bedded() && t < -4 && before.isCollisionShapeFullBlock(level, pos)) continue;
                        state = t < 0 ? weather > 0.62f ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState()
                                : stone(mouth, cell.natural.carbonate(), x, y, z);
                    }
                    else if (path && y >= floor - 2 && y < floor) {
                        state = stone(mouth, cell.natural.carbonate(), x, y, z);
                    }
                    else if (y >= wornGround - 2 && (firstRock != Integer.MAX_VALUE && y < firstRock
                            || path && y < floor)) {
                        state = stone(mouth, cell.natural.carbonate(), x, y, z);
                    }
                    else if (y >= wornGround - 3 && (mouth.bedded() ? y >= firstRock && y <= lastRock : mouth.rock(x, y, z))) {
                        state = stone(mouth, cell.natural.carbonate(), x, y, z);
                    }
                    if (state != null && !state.equals(before)) changed |= level.setBlock(pos, state, 2);
                }
                if (lastRock > ground && lastRock >= floor + 3 && weather > 0.58f && t > 1) {
                    pos.set(x, lastRock + 1, z);
                    if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir()) {
                        changed |= level.setBlock(pos, Blocks.MOSS_CARPET.defaultBlockState(), 2);
                    }
                }
                boolean scree = mouth.bedded() ? erosion > 0.14f && erosion < 0.68f && weather > 0.57f
                        : erosion > 0.3f && erosion < 0.75f && weather > 0.58f;
                if (!path && scree && t < 1 && Math.abs(side) > 3) {
                    pos.set(x, wornGround + 1, z);
                    var support = level.getBlockState(pos.below());
                    if (level.getBlockState(pos).isAir() && (mouth.bedded() ? soil(support) || support.is(Blocks.GRAVEL)
                            : !support.isAir())) {
                        changed |= level.setBlock(pos, mouth.bedded() && weather > 0.67f
                                ? stone(mouth, cell.natural.carbonate(), x, wornGround, z) : Blocks.GRAVEL.defaultBlockState(), 2);
                    }
                }
            }
        }
        if (mouth.ruins()) changed |= ruins(level, mouth, minX, minZ);
        if (generator.preset.caves().entranceVersion >= 5) {
            changed |= lightEntrance(level, mouth, minX, minZ);
        }
        return changed;
    }

    private static boolean lightEntrance(WorldGenLevel level, CaveMouth mouth, int minX, int minZ) {
        boolean changed = false;
        var pos = new BlockPos.MutableBlockPos();
        // Hang one weathered lantern under a surviving timber beam on ruined mines.
        if (mouth.ruins()) {
            int lx = Math.round(mouth.x() - mouth.dz() * -2);
            int lz = Math.round(mouth.z() + mouth.dx() * -2);
            if ((lx & ~15) == minX && (lz & ~15) == minZ) {
                int ly = mouth.floor(mouth.forward(lx, lz)) + 3;
                pos.set(lx, ly, lz);
                if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).is(Blocks.SPRUCE_LOG)) {
                    changed |= level.setBlock(pos, Blocks.LANTERN.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 2);
                }
            }
        }
        // Place sparse natural glow lichen on rock walls near the cave mouth so initial entry is readable and not mob-packed.
        for (int step = 2; step <= 11; step += 4) {
            for (int side : new int[]{-2, 2}) {
                int wx = Math.round(mouth.x() + mouth.dx() * step - mouth.dz() * side);
                int wz = Math.round(mouth.z() + mouth.dz() * step + mouth.dx() * side);
                if ((wx & ~15) != minX || (wz & ~15) != minZ) continue;
                int fy = mouth.floor(step) + 1 + ((step + side) & 1);
                pos.set(wx, fy, wz);
                if (!level.getBlockState(pos).isAir()) continue;
                var lichen = attachGlowLichen(level, pos);
                if (lichen != null) changed |= level.setBlock(pos, lichen, 2);
            }
        }
        return changed;
    }

    static BlockState attachGlowLichen(WorldGenLevel level, BlockPos pos) {
        BlockState state = Blocks.GLOW_LICHEN.defaultBlockState();
        boolean attached = false;
        for (var dir : net.minecraft.core.Direction.values()) {
            var neighborPos = pos.relative(dir);
            var neighbor = level.getBlockState(neighborPos);
            if (neighbor.is(BlockTags.BASE_STONE_OVERWORLD) || neighbor.is(NaturalBlocks.LIMESTONE)
                    || neighbor.is(NaturalBlocks.WEATHERED_LIMESTONE) || neighbor.is(Blocks.DEEPSLATE)
                    || neighbor.is(Blocks.TUFF)) {
                if (neighbor.isFaceSturdy(level, neighborPos, dir.getOpposite())) {
                    state = state.setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(dir), true);
                    attached = true;
                }
            }
        }
        return attached ? state : null;
    }

    private static BlockState stone(CaveMouth mouth, float carbonate, int x, int y, int z) {
        float patch = mouth.weather(mouth.side(x, z) + (y - mouth.y()) * 0.35f, mouth.forward(x, z));
        if (carbonate > 0.6f) return (patch < 0.3f ? NaturalBlocks.LIMESTONE
                : NaturalBlocks.WEATHERED_LIMESTONE).defaultBlockState();
        if (mouth.ruins() && patch > 0.78f && y < mouth.y()) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        return patch < 0.32f ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    private static boolean ruins(WorldGenLevel level, CaveMouth mouth, int minX, int minZ) {
        boolean changed = false;
        var pos = new BlockPos.MutableBlockPos();
        for (int side : new int[]{-3, 3}) {
            int x = Math.round(mouth.x() - mouth.dz() * side), z = Math.round(mouth.z() + mouth.dx() * side);
            if ((x & ~15) != minX || (z & ~15) != minZ) continue;
            int floor = mouth.floor(mouth.forward(x, z));
            for (int y = floor; y <= floor + (side < 0 ? 4 : 2); y++) {
                pos.set(x, y, z);
                if (replaceable(level.getBlockState(pos))) {
                    changed |= level.setBlock(pos, Blocks.SPRUCE_LOG.defaultBlockState(), 2);
                }
            }
        }
        for (int side = -3; side <= -1; side++) {
            int x = Math.round(mouth.x() - mouth.dz() * side), z = Math.round(mouth.z() + mouth.dx() * side);
            if ((x & ~15) != minX || (z & ~15) != minZ) continue;
            pos.set(x, mouth.floor(mouth.forward(x, z)) + 4, z);
            if (replaceable(level.getBlockState(pos))) changed |= level.setBlock(pos,
                    Blocks.SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                            Math.abs(mouth.dx()) > Math.abs(mouth.dz()) ? net.minecraft.core.Direction.Axis.Z
                                    : net.minecraft.core.Direction.Axis.X), 2);
        }
        for (int step = 0; step < 6; step++) {
            if (step == 3) continue;
            int x = Math.round(mouth.x() + mouth.dx() * step), z = Math.round(mouth.z() + mouth.dz() * step);
            if ((x & ~15) != minX || (z & ~15) != minZ) continue;
            pos.set(x, mouth.floor(mouth.forward(x, z)) + 1, z);
            if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir()) {
                changed |= level.setBlock(pos, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
                        Math.abs(mouth.dx()) > Math.abs(mouth.dz()) ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH), 2);
            }
        }
        return changed;
    }
}

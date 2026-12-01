package dev.richasy.terravista.worldgen.nature;

import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.compat.Feature;
import dev.richasy.terravista.worldgen.compat.FeaturePlaceContext;
import dev.richasy.terravista.worldgen.compat.NoneFeatureConfiguration;
import dev.richasy.terravista.terrain.landscape.SurfaceMaterials;
import dev.richasy.terravista.terrain.landscape.LandscapeMosaic;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.worldgen.full.UpstreamHydrology;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class NaturalDecorations extends Feature<NoneFeatureConfiguration> {
    public static final NaturalDecorations INSTANCE = new NaturalDecorations();

    private NaturalDecorations() { super(NoneFeatureConfiguration.CODEC); }

    public static void bootstrap() { INSTANCE.register("natural_decorations"); }

    public static boolean allowsCanopy(net.minecraft.world.level.WorldGenLevel level, BlockPos pos,
                                       net.minecraft.world.level.levelgen.feature.TreeFeature tree) {
        var state = level.getLevel().getChunkSource().randomState();
        if (!((Object) state instanceof FTFRandomState owner) || owner.generatorContext() == null
                || owner.generatorContext().preset.climate().ecotoneVersion < 2
                || !tree.decorators().isEmpty() || tree.rootPlacer().isPresent()) return true;
        var id = level.getBiome(pos).unwrapKey().map(key -> key.identifier()).orElse(null);
        if (id == null || !id.getNamespace().equals(TerraVista.MOD_ID)) return true;
        boolean scrub = id.getPath().equals("dry_scrubland");
        if (!scrub && !id.getPath().equals("mixed_woodland") && !id.getPath().equals("pine_foothills")
                && !id.getPath().equals("birch_uplands") && !id.getPath().equals("floodplain_woodland")) return true;
        int x = pos.getX(), z = pos.getZ();
        var cell = owner.generatorContext().climateCell(x, z);
        if (cell.natural == null || Math.abs(pos.getY() - cell.natural.rawHeight()) > 10) return true;
        float margin = LandscapeMosaic.margin(LandscapeMosaic.cover(level.getSeed(), x, z), cell.moisture, cell.natural.terrainPosition());
        float edge = Math.clamp(1 - margin / (scrub ? 0.24f : 0.15f), 0, 1);
        float grove = SurfaceEcology.patch(level.getSeed() ^ 0xD341BL, x, z, 27);
        // Keep native trees in the core and in groves. Never thin trees with bee/cocoa/etc. decorators.
        return grove >= edge * (scrub ? 0.50f : 0.38f);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var owner = (FTFRandomState) (Object) level.getLevel().getChunkSource().randomState();
        var generator = owner.generatorContext();
        if (generator == null || generator.preset.terrain().general.ecosystemVersion != 1) return false;
        var random = context.random();
        int minX = context.origin().getX() & ~15, minZ = context.origin().getZ() & ~15;
        var pos = new BlockPos.MutableBlockPos();
        int placed = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = minX + dx, z = minZ + dz;
                var cell = generator.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                if (cell.natural == null || cell.natural.waterDistance() >= 24
                        || cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean()) continue;
                int surfaceY = generator.levels.scale(cell.height);
                var biome = level.getBiome(pos.set(x, surfaceY + 1, z)).unwrapKey()
                        .map(key -> key.identifier()).orElse(null);
                if (biome == null || !biome.getNamespace().equals(TerraVista.MOD_ID)) continue;
                for (int depth = 0; depth <= 3; depth++) {
                    int y = surfaceY - depth;
                    if (y < level.getMinY() || y >= level.getMaxY()) continue;
                    var state = level.getBlockState(pos.set(x, y, z));
                    var base = NaturalBlocks.surfaceBase(state, generator.preset.climate().ecotoneVersion >= 2);
                    if (base == SurfaceMaterials.Base.OTHER) continue;
                    var material = SurfaceMaterials.select(cell.natural, base, cell.temperature, cell.moisture,
                            depth, y, UpstreamHydrology.waterHeight(generator, cell), false, cell.riverWaterLevel > 0);
                    var replacement = NaturalBlocks.material(material);
                    if (replacement != null && !state.is(replacement)) {
                        var nextState = replacement.defaultBlockState();
                        if ((replacement == Blocks.SAND || replacement == Blocks.GRAVEL) && y > level.getMinY()) {
                            var support = level.getBlockState(pos.below());
                            if (support.isAir() || !support.getFluidState().isEmpty() || support.is(BlockTags.REPLACEABLE)) {
                                nextState = (replacement == Blocks.SAND ? Blocks.SANDSTONE : Blocks.STONE).defaultBlockState();
                            }
                        }
                        if (!state.equals(nextState) && level.setBlock(pos, nextState, 2)) placed++;
                    }
                }
            }
        }
        for (int attempt = 0; attempt < 28; attempt++) {
            int x = minX + random.nextInt(16), z = minZ + random.nextInt(16);
            var cell = generator.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
            if (cell.natural == null || cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean()) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y < level.getMinY() + 1 || y >= level.getMaxY()) continue;
            pos.set(x, y, z);
            if (!level.getBlockState(pos).isAir()) continue;
            var below = level.getBlockState(pos.below());
            if (cell.riverWaterLevel > 0 && y <= UpstreamHydrology.waterHeight(generator, cell)) continue;
            if (!below.is(BlockTags.DIRT) && !below.is(Blocks.GRASS_BLOCK)) continue;
            var biomeId = level.getBiome(pos).unwrapKey().map(key -> key.identifier()).orElse(null);
            if (biomeId == null || !biomeId.getNamespace().equals(TerraVista.MOD_ID)) continue;
            String biome = biomeId.getPath();
            BlockState plant;
            if (cell.natural.waterDistance() < 12 && cell.natural.wetness() > 0.5f
                    && Blocks.SUGAR_CANE.defaultBlockState().canSurvive(level, pos)) {
                plant = Blocks.SUGAR_CANE.defaultBlockState();
            } else if (biome.equals("wildflower_meadow") || biome.equals("alpine_meadow")
                    || biome.equals("coastal_heath")) {
                plant = switch (random.nextInt(5)) {
                    case 0 -> Blocks.OXEYE_DAISY.defaultBlockState();
                    case 1 -> Blocks.CORNFLOWER.defaultBlockState();
                    case 2 -> Blocks.DANDELION.defaultBlockState();
                    case 3 -> Blocks.ALLIUM.defaultBlockState();
                    default -> Blocks.SHORT_GRASS.defaultBlockState();
                };
            } else if (cell.natural.wetness() > 0.55f && cell.moisture > 0) {
                plant = random.nextInt(4) == 0 ? Blocks.BROWN_MUSHROOM.defaultBlockState()
                        : Blocks.FERN.defaultBlockState();
            } else if (cell.temperature > 0.4f && cell.moisture < -0.3f) {
                plant = Blocks.DEAD_BUSH.defaultBlockState();
            } else {
                if (cell.natural.waterDistance() > 64 || random.nextInt(3) != 0) continue;
                plant = Blocks.SHORT_GRASS.defaultBlockState();
            }
            if (safeForFragilePlant(level, pos, plant) && plant.canSurvive(level, pos) && level.setBlock(pos, plant, 2)) placed++;
        }
        if (generator.preset.climate().ecotoneVersion >= 2) {
            var tile = generator.cache.provideAtChunk(minX >> 4, minZ >> 4);
            long seed = level.getSeed();
            for (int z = minZ; z < minZ + 16; z++) {
                for (int x = minX; x < minX + 16; x++) {
                    if (SurfaceEcology.patch(seed ^ 0x72392L, x, z, 1) > 0.41f) continue;
                    var cell = tile.lookup(x, z);
                    var c = cell.natural;
                    if (c == null || c.volcanic() || cell.terrain.isRiver() || cell.terrain.isLake()
                            || cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean()) continue;
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (Math.abs(y - c.rawHeight()) > 5 || y <= level.getMinY() || y >= level.getMaxY()) continue;
                    pos.set(x, y, z);
                    if (cell.riverWaterLevel > 0 && y <= UpstreamHydrology.waterHeight(generator, cell)) continue;
                    if (!level.getBlockState(pos).isAir()) continue;
                    var substrate = level.getBlockState(pos.below());
                    if (!substrate.is(Blocks.GRASS_BLOCK) && !substrate.is(Blocks.PODZOL)
                            && !substrate.is(Blocks.COARSE_DIRT) && !substrate.is(Blocks.DIRT)
                            && !substrate.is(NaturalBlocks.ALLUVIAL_SILT) && !substrate.is(NaturalBlocks.PEAT)) continue;
                    var biome = level.getBiome(pos).unwrapKey().map(key -> key.identifier()).orElse(null);
                    if (biome == null || !TerraVista.MOD_ID.equals(biome.getNamespace())) continue;
                    float patch = SurfaceEcology.patch(seed ^ 0x41AD2L, x, z, 16);
                    var plant = understory(biome.getPath(), c, cell.moisture, seed, x, z, patch);
                    if (plant != null && safeForFragilePlant(level, pos, plant)
                            && plant.canSurvive(level, pos) && level.setBlock(pos, plant, 2)) placed++;
                }
            }
            if (generator.preset.climate().ecotoneVersion >= 3) {
                placed += OrganicScenery.decorateChunk(level, generator, tile, minX, minZ, random);
            }
        }
        return placed > 0;
    }

    private static boolean safeForFragilePlant(net.minecraft.world.level.WorldGenLevel level, BlockPos pos, BlockState plant) {
        if (plant.is(Blocks.SUGAR_CANE)) return true;
        if (!level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) return false;
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (!level.getFluidState(pos.relative(dir)).isEmpty()) return false;
        }
        return true;
    }

    private static BlockState understory(String biome, dev.richasy.terravista.terrain.landscape.NaturalColumn c,
                                         float moisture, long seed, int x, int z, float patch) {
        if (biome.startsWith("snowy_") || c.bankProcess() < -0.12f) return null;
        if (c.waterDistance() < 9 && c.wetness() > 0.6f && c.groundSlope() < 0.12f && patch > 0.56f) {
            return (patch > 0.77f ? Blocks.BUSH : Blocks.FERN).defaultBlockState();
        }
        if (biome.equals("dry_scrubland")) {
            return patch > 0.65f ? Blocks.BUSH.defaultBlockState()
                    : patch < 0.28f ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
        }
        if (biome.equals("golden_savanna")) return patch > 0.7f ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
        float margin = LandscapeMosaic.margin(LandscapeMosaic.cover(seed, x, z), moisture, c.terrainPosition());
        if (margin > -0.10f && margin < 0.11f && patch > 0.58f) return Blocks.BUSH.defaultBlockState();
        if ((biome.contains("wood") || biome.endsWith("forest") || biome.equals("pine_foothills")) && patch > 0.56f) {
            return (moisture > 0.2f && patch > 0.72f ? Blocks.FERN : Blocks.LEAF_LITTER).defaultBlockState();
        }
        if ((biome.equals("valley_meadow") || biome.equals("warm_meadow")) && patch > 0.79f) {
            return Blocks.WILDFLOWERS.defaultBlockState();
        }
        return null;
    }
}

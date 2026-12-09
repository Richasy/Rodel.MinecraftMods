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
    private static final java.util.Set<String> SCRUB_CANOPY = java.util.Set.of(
            "dry_scrubland", "mediterranean_chaparral", "semiarid_steppe", "subalpine_heath");
    private static final java.util.Set<String> DENSE_RAINFOREST_CANOPY = java.util.Set.of(
            "coastal_rainforest", "lush_rainforest", "monsoon_forest");
    private static final java.util.Set<String> WOODLAND_CANOPY = java.util.Set.of(
            "mixed_woodland", "pine_foothills", "birch_uplands", "floodplain_woodland",
            "autumnal_woodland", "aspen_parkland", "ancient_oak_woodland", "larch_taiga",
            "cypress_hills", "misty_woodland", "tropical_woodland", "coastal_pine_dunes",
            "snowy_pine_woods");

    private NaturalDecorations() { super(NoneFeatureConfiguration.CODEC); }

    public static void bootstrap() { INSTANCE.register("natural_decorations"); }

    public static boolean allowsCanopy(net.minecraft.world.level.WorldGenLevel level, BlockPos pos,
                                       net.minecraft.world.level.levelgen.feature.Feature feature) {
        if (feature instanceof net.minecraft.world.level.levelgen.feature.TreeFeature tree) {
            return allowsCanopy(level, pos, tree);
        }
        if (dev.richasy.terravista.upstream.world.worldgen.feature.FTFFeatures.TEMPLATE.owns(feature)) {
            return allowsCanopyAt(level, pos);
        }
        return true;
    }

    public static boolean allowsCanopy(net.minecraft.world.level.WorldGenLevel level, BlockPos pos,
                                       net.minecraft.world.level.levelgen.feature.TreeFeature tree) {
        if (!tree.decorators().isEmpty() || tree.rootPlacer().isPresent()) return true;
        return allowsCanopyAt(level, pos);
    }

    private static boolean allowsCanopyAt(net.minecraft.world.level.WorldGenLevel level, BlockPos pos) {
        var state = level.getLevel().getChunkSource().randomState();
        if (!((Object) state instanceof FTFRandomState owner) || owner.generatorContext() == null
                || owner.generatorContext().preset.climate().ecotoneVersion < 2) return true;
        var id = level.getBiome(pos).unwrapKey().map(key -> key.identifier()).orElse(null);
        if (id == null || !id.getNamespace().equals(TerraVista.MOD_ID)) return true;
        String path = id.getPath();
        boolean scrub = SCRUB_CANOPY.contains(path);
        boolean rainforest = DENSE_RAINFOREST_CANOPY.contains(path);
        if (!scrub && !rainforest && !WOODLAND_CANOPY.contains(path)) return true;
        int x = pos.getX(), z = pos.getZ();
        var cell = owner.generatorContext().climateCell(x, z);
        if (cell.natural == null || Math.abs(pos.getY() - cell.natural.rawHeight()) > 10) return true;
        float margin = LandscapeMosaic.margin(LandscapeMosaic.cover(level.getSeed(), x, z), cell.moisture, cell.natural.terrainPosition());
        float band = scrub ? 0.24f : rainforest ? 0.13f : 0.15f;
        float edge = Math.clamp(1 - margin / band, 0, 1);
        float grove = SurfaceEcology.patch(level.getSeed() ^ 0xD341BL, x, z, 27);
        // Keep native trees in the core and in groves. Never thin trees with bee/cocoa/etc. decorators.
        float strength = scrub ? 0.50f : rainforest ? 0.32f : 0.38f;
        return grove >= edge * strength;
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
            boolean sandySubstrate = below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
            if (!below.is(BlockTags.DIRT) && !below.is(Blocks.GRASS_BLOCK) && !below.is(Blocks.MOSS_BLOCK) && !sandySubstrate) continue;
            var biomeId = level.getBiome(pos).unwrapKey().map(key -> key.identifier()).orElse(null);
            if (biomeId == null || !biomeId.getNamespace().equals(TerraVista.MOD_ID)) continue;
            String biome = biomeId.getPath();
            long seed = level.getSeed();
            // Spatial-patch species selector creates cohesive drifted colonies rather than single-block flower confetti.
            float drift = SurfaceEcology.patch(seed ^ 0x91B3F7L, x, z, 18);
            BlockState plant = null;
            if (cell.natural.waterDistance() < 12 && cell.natural.wetness() > 0.5f
                    && Blocks.SUGAR_CANE.defaultBlockState().canSurvive(level, pos)) {
                plant = Blocks.SUGAR_CANE.defaultBlockState();
            } else if (sandySubstrate) {
                if (biome.equals("blooming_desert") || biome.equals("painted_mesa")
                        || biome.equals("dry_scrubland")) {
                    plant = drift > 0.62f ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : Blocks.DEAD_BUSH.defaultBlockState();
                }
            } else if (biome.equals("wildflower_meadow") || biome.equals("clover_prairie")
                    || biome.equals("valley_meadow")) {
                plant = drift < 0.22f ? Blocks.CORNFLOWER.defaultBlockState()
                        : drift < 0.44f ? Blocks.OXEYE_DAISY.defaultBlockState()
                        : drift < 0.66f ? Blocks.DANDELION.defaultBlockState()
                        : drift < 0.84f ? Blocks.AZURE_BLUET.defaultBlockState()
                        : Blocks.POPPY.defaultBlockState();
            } else if (biome.equals("warm_meadow")) {
                plant = drift < 0.28f ? Blocks.ORANGE_TULIP.defaultBlockState()
                        : drift < 0.56f ? Blocks.DANDELION.defaultBlockState()
                        : drift < 0.80f ? Blocks.POPPY.defaultBlockState()
                        : Blocks.PINK_TULIP.defaultBlockState();
            } else if (biome.equals("alpine_meadow") || biome.equals("karst_tableland")) {
                plant = drift < 0.30f ? Blocks.CORNFLOWER.defaultBlockState()
                        : drift < 0.58f ? Blocks.AZURE_BLUET.defaultBlockState()
                        : drift < 0.80f ? Blocks.ALLIUM.defaultBlockState()
                        : Blocks.OXEYE_DAISY.defaultBlockState();
            } else if (biome.equals("birch_uplands")) {
                if (random.nextInt(2) == 0) {
                    plant = drift < 0.36f ? Blocks.LILY_OF_THE_VALLEY.defaultBlockState()
                            : drift < 0.70f ? Blocks.OXEYE_DAISY.defaultBlockState()
                            : Blocks.AZURE_BLUET.defaultBlockState();
                }
            } else if (biome.equals("autumnal_woodland") || biome.equals("aspen_parkland")) {
                if (random.nextInt(2) == 0) {
                    plant = drift < 0.34f ? Blocks.ORANGE_TULIP.defaultBlockState()
                            : drift < 0.66f ? Blocks.DANDELION.defaultBlockState()
                            : Blocks.POPPY.defaultBlockState();
                }
            } else if (biome.equals("mediterranean_chaparral") || biome.equals("cypress_hills")
                    || biome.equals("coastal_heath")) {
                plant = drift < 0.32f ? Blocks.ALLIUM.defaultBlockState()
                        : drift < 0.60f ? Blocks.DANDELION.defaultBlockState()
                        : drift < 0.82f ? Blocks.WHITE_TULIP.defaultBlockState()
                        : Blocks.OXEYE_DAISY.defaultBlockState();
            } else if (biome.equals("blooming_desert")) {
                plant = drift < 0.35f ? Blocks.ORANGE_TULIP.defaultBlockState()
                        : drift < 0.70f ? Blocks.POPPY.defaultBlockState()
                        : Blocks.DANDELION.defaultBlockState();
            } else if (biome.equals("fen_meadow") || biome.equals("estuary_marsh")
                    || biome.equals("peat_bog") || biome.equals("reed_marsh")) {
                plant = drift < 0.36f ? Blocks.BLUE_ORCHID.defaultBlockState()
                        : drift < 0.72f ? Blocks.FERN.defaultBlockState()
                        : Blocks.OXEYE_DAISY.defaultBlockState();
            } else if (biome.equals("monsoon_forest") || biome.equals("tropical_woodland")
                    || biome.equals("lush_rainforest") || biome.equals("canyon_oasis")) {
                plant = drift < 0.55f ? Blocks.FERN.defaultBlockState()
                        : drift < 0.82f ? Blocks.BLUE_ORCHID.defaultBlockState()
                        : Blocks.ORANGE_TULIP.defaultBlockState();
            } else if (cell.natural.wetness() > 0.55f && cell.moisture > 0) {
                plant = random.nextInt(4) == 0 ? Blocks.BROWN_MUSHROOM.defaultBlockState()
                        : Blocks.FERN.defaultBlockState();
            } else if (cell.temperature > 0.4f && cell.moisture < -0.3f) {
                plant = Blocks.DEAD_BUSH.defaultBlockState();
            } else {
                if (cell.natural.waterDistance() > 64 || random.nextInt(3) != 0) continue;
                plant = Blocks.SHORT_GRASS.defaultBlockState();
            }
            if (plant != null && safeForFragilePlant(level, pos, plant) && plant.canSurvive(level, pos)
                    && level.setBlock(pos, plant, 2)) placed++;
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
                            && !substrate.is(Blocks.MOSS_BLOCK) && !substrate.is(Blocks.ROOTED_DIRT)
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
        if (biome.startsWith("snowy_") || biome.equals("glacial_tundra") || c.bankProcess() < -0.12f) return null;
        if (c.waterDistance() < 9 && c.wetness() > 0.6f && c.groundSlope() < 0.12f && patch > 0.56f) {
            return (patch > 0.77f ? Blocks.BUSH : Blocks.FERN).defaultBlockState();
        }
        if (biome.equals("dry_scrubland") || biome.equals("mediterranean_chaparral")
                || biome.equals("semiarid_steppe") || biome.equals("highland_steppe_plateau")
                || biome.equals("painted_mesa")) {
            return patch > 0.65f ? Blocks.BUSH.defaultBlockState()
                    : patch < 0.34f ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
        }
        if (biome.equals("golden_savanna") || biome.equals("blooming_desert")) {
            return patch > 0.66f ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
        }
        if (biome.equals("subalpine_heath")) {
            return patch > 0.68f ? Blocks.FERN.defaultBlockState()
                    : patch < 0.24f ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
        }
        if (biome.equals("coastal_rainforest") || biome.equals("lush_rainforest")
                || biome.equals("canyon_oasis") || biome.equals("peat_bog")) {
            return patch > 0.64f ? Blocks.FERN.defaultBlockState()
                    : patch < 0.24f ? Blocks.MOSS_CARPET.defaultBlockState() : null;
        }
        if (biome.equals("reed_marsh") || biome.equals("estuary_marsh")) {
            return patch > 0.62f ? Blocks.FERN.defaultBlockState()
                    : patch < 0.26f ? Blocks.BUSH.defaultBlockState() : null;
        }
        if (biome.equals("autumnal_woodland") || biome.equals("ancient_oak_woodland") || biome.equals("aspen_parkland")) {
            return patch > 0.44f ? Blocks.LEAF_LITTER.defaultBlockState()
                    : patch < 0.18f ? Blocks.FERN.defaultBlockState() : null;
        }
        float margin = LandscapeMosaic.margin(LandscapeMosaic.cover(seed, x, z), moisture, c.terrainPosition());
        if (margin > -0.10f && margin < 0.11f && patch > 0.58f) return Blocks.BUSH.defaultBlockState();
        if ((biome.contains("wood") || biome.endsWith("forest") || biome.equals("pine_foothills")
                || biome.equals("larch_taiga") || biome.equals("coastal_pine_dunes")) && patch > 0.56f) {
            return (moisture > 0.2f && patch > 0.72f ? Blocks.FERN : Blocks.LEAF_LITTER).defaultBlockState();
        }
        if ((biome.equals("valley_meadow") || biome.equals("warm_meadow") || biome.equals("clover_prairie")
                || biome.equals("cypress_hills") || biome.equals("fen_meadow")) && patch > 0.74f) {
            return Blocks.WILDFLOWERS.defaultBlockState();
        }
        return null;
    }
}

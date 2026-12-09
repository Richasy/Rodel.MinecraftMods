package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.upstream.concurrent.Resource;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.biome.Continentalness;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.rivermap.ContinentalHydrology;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.TerrainCategory;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.TerrainType;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import dev.richasy.terravista.upstream.world.worldgen.noise.NoiseUtil;
import net.minecraft.core.Holder;
import net.minecraft.util.Interval;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.jetbrains.annotations.Nullable;

public record UpstreamField(Holder<Preset> preset, Field field) implements DensityFunction {
    public static final MapCodec<UpstreamField> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Preset.CODEC.fieldOf("preset").forGetter(UpstreamField::preset),
            Field.CODEC.fieldOf("field").forGetter(UpstreamField::field)
    ).apply(instance, UpstreamField::new));
    private static final float DEEP_OCEAN_MAX =
            Climate.unquantizeCoord(Climate.quantizeCoord(Continentalness.DEEP_OCEAN.max()) - 1);
    private static final float SHALLOW_OCEAN_MIN =
            Climate.unquantizeCoord(Climate.quantizeCoord(Continentalness.OCEAN.min()) + 1);

    public enum Field implements StringRepresentable {
        HEIGHT("height", true), SURFACE("surface", false), DEPTH("depth", false),
        CONTINENT("continent", false), CONTINENT_EDGE("continent_edge", false),
        EROSION("erosion", false), TERRAIN_EROSION("terrain_erosion", false),
        WEIRDNESS("weirdness", false), TEMPERATURE("temperature", false), MOISTURE("moisture", false),
        BIOME_REGION("biome_region", false), GRADIENT("gradient", true),
        HEIGHT_EROSION("height_erosion", true), SEDIMENT("sediment", true),
        WATER_LEVEL("water_level", false), RIVER("river", false), TERRAIN("terrain", false),
        SPAWN_DISTANCE("spawn_distance", false);

        public static final Codec<Field> CODEC = StringRepresentable.fromEnum(Field::values);
        private final String id;
        private final boolean filtered;

        Field(String id, boolean filtered) {
            this.id = id;
            this.filtered = filtered;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    @Nullable
    public static Holder<Preset> findPreset(DensityFunction function) {
        while (function instanceof DensityFunctions.HolderHolder holder) {
            function = holder.function().value();
        }
        return function instanceof UpstreamField full ? full.preset : null;
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        if (!(context instanceof WorldSeedContext seeded)) {
            throw new IllegalStateException("The full terrain engine requires the world-seeded 26.3 compiler context");
        }
        GeneratorContext generator = seeded.owner().contextFor(preset);
        return new DensitySampler() {
            @Override
            public float sampleValue(SamplerContext context, int x, int y, int z) {
                if (field.filtered) {
                    Tile tile = generator.cache.provideAtChunk(x >> 4, z >> 4);
                    return read(tile.lookup(x, z), generator, x, y, z);
                }
                return read(generator.climateCell(x, z), generator, x, y, z);
            }

            @Override
            public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
                Tile tile = null;
                int lastTileX = Integer.MIN_VALUE;
                int lastTileZ = Integer.MIN_VALUE;
                for (int z = 0; z < volume.sizeZ(); z++) {
                    int blockZ = volume.blockZ(z);
                    for (int x = 0; x < volume.sizeX(); x++) {
                        int blockX = volume.blockX(x);
                        Cell cell;
                        if (field.filtered) {
                            int tileX = generator.cache.chunkToTile(blockX >> 4);
                            int tileZ = generator.cache.chunkToTile(blockZ >> 4);
                            if (tile == null || lastTileX != tileX || lastTileZ != tileZ) {
                                tile = generator.cache.provide(tileX, tileZ);
                                lastTileX = tileX;
                                lastTileZ = tileZ;
                            }
                            cell = tile.lookup(blockX, blockZ);
                        } else {
                            cell = generator.climateCell(blockX, blockZ);
                        }
                        for (int y = 0; y < volume.sizeY(); y++) {
                            buffer.set(volume.indexUnchecked(x, y, z), read(cell, generator, blockX, volume.blockY(y), blockZ));
                        }
                    }
                }
            }
        };
    }

    private float read(Cell cell, GeneratorContext context, int x, int y, int z) {
        return switch (field) {
            case HEIGHT, SURFACE -> context.levels.scale(cell.height);
            case DEPTH -> (context.levels.scale(cell.height) - y) / 128.0f - 0.00375f;
            case CONTINENT -> continent(cell, context);
            case CONTINENT_EDGE -> cell.continentEdge;
            case EROSION -> cell.erosion;
            case TERRAIN_EROSION -> cell.terrainErosion;
            case WEIRDNESS -> cell.weirdness;
            case TEMPERATURE -> cell.temperature;
            case MOISTURE -> cell.moisture;
            case BIOME_REGION -> cell.biomeRegionId;
            case GRADIENT -> cell.gradient;
            case HEIGHT_EROSION -> cell.heightErosion;
            case SEDIMENT -> cell.sediment;
            case WATER_LEVEL -> UpstreamHydrology.waterHeight(context, cell);
            case RIVER -> cell.riverMask;
            case TERRAIN -> cell.terrain.getId();
            case SPAWN_DISTANCE -> {
                var origin = context.preset.world().properties.spawnType.getSearchCenter(context, context.preset.world().properties);
                yield (float) Math.min(2, Math.hypot(x - origin.getX(), z - origin.getZ())
                        / Math.max(1, context.preset.world().continent.continentScale));
            }
        };
    }

    public static float continent(Cell cell, GeneratorContext context) {
        var levels = context.levels;
        var points = context.preset.world().controlPoints;
        if (cell.terrain == TerrainType.MUSHROOM_FIELDS) return Continentalness.MUSHROOM_FIELDS.mid();
        if (cell.terrain.isDeepOcean()) {
            if (points.deepOcean <= 0) return Continentalness.DEEP_OCEAN.mid();
            float alpha = NoiseUtil.clamp(cell.continentEdge, 0, points.deepOcean);
            alpha = NoiseUtil.lerp(alpha, 0, points.deepOcean, 0, 1);
            return Math.min(DEEP_OCEAN_MAX, NoiseUtil.lerp(Continentalness.DEEP_OCEAN.min() + 0.05f,
                    Continentalness.DEEP_OCEAN.max(), alpha));
        }
        if (cell.terrain.isShallowOcean()) {
            if (points.shallowOcean <= points.deepOcean) return Continentalness.OCEAN.mid();
            float alpha = NoiseUtil.clamp(cell.continentEdge, points.deepOcean, points.shallowOcean);
            alpha = NoiseUtil.lerp(alpha, points.deepOcean, points.shallowOcean, 0, 0.98f);
            return Math.max(SHALLOW_OCEAN_MIN, NoiseUtil.lerp(Continentalness.OCEAN.min(), Continentalness.OCEAN.max(), alpha));
        }
        if (cell.terrain.getDelegate() == TerrainCategory.BEACH && cell.height + cell.beachNoise < levels.water(5)) {
            float alpha = NoiseUtil.clamp(cell.continentEdge, points.shallowOcean, points.beach);
            alpha = NoiseUtil.lerp(alpha, points.shallowOcean, points.beach, 0, 1);
            return NoiseUtil.lerp(Continentalness.COAST.min(), Continentalness.COAST.max(), alpha);
        }
        if (cell.terrain == TerrainType.ISLAND_BEACH) return Continentalness.COAST.mid();
        float alpha = NoiseUtil.clamp(cell.continentEdge, points.beach, points.inland);
        alpha = NoiseUtil.lerp(alpha, points.beach, points.inland, 0, 1);
        return NoiseUtil.lerp(Continentalness.NEAR_INLAND.mid(), Continentalness.FAR_INLAND.max(), alpha);
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return this;
    }

    @Override
    public Interval range() {
        return Interval.INFINITE;
    }

    @Override
    public int domainAxes() {
        return field == Field.DEPTH ? ALL_AXES : AXIS_X | AXIS_Z;
    }

    @Override
    public MapCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}

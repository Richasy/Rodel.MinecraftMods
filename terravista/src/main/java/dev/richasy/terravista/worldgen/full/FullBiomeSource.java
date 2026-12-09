package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.datafixers.util.Pair;
import dev.richasy.terravista.mixin.MultiNoiseParametersAccessor;
import dev.richasy.terravista.terrain.BoundedCache;
import dev.richasy.terravista.terrain.landscape.CaveHabitat;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.worldgen.nature.NaturalBiomes;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.biome.FTFClimateSampler;
import dev.richasy.terravista.upstream.world.worldgen.biome.UndergroundBiomeBanding;
import dev.richasy.terravista.upstream.world.worldgen.biome.UndergroundBiomeClimatePolicy;
import dev.richasy.terravista.upstream.world.worldgen.biome.UndergroundBiomeSurfaceProtection;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

public final class FullBiomeSource extends BiomeSource {
    private static final java.util.Set<String> PROTECTED_SURFACE_BIOMES = java.util.Set.of(
            "mushroom_fields", "cherry_grove", "pale_garden", "dappled_forest", "ice_spikes",
            "badlands", "eroded_badlands", "wooded_badlands", "mangrove_swamp", "beach",
            "snowy_beach", "stony_shore", "frozen_peaks", "jagged_peaks", "stony_peaks",
            "plains", "sunflower_plains", "snowy_plains", "desert", "dark_forest");
    public static final MapCodec<FullBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("input").forGetter(FullBiomeSource::input),
            Preset.CODEC.fieldOf("preset").forGetter(FullBiomeSource::preset),
            RegistryOps.retrieveGetter(Registries.BIOME),
            RegistryOps.retrieveGetter(Registries.FEATURE),
            RegistryOps.retrieveGetter(Registries.PLACED_FEATURE),
            RegistryOps.retrieveGetter(Registries.BLOCK)
    ).apply(instance, FullBiomeSource::new));
    private final BiomeSource input;
    private final Holder<Preset> preset;
    private final HolderGetter<Biome> biomes;
    private final HolderGetter<Feature> features;
    private final HolderGetter<PlacedFeature> placements;
    private final HolderGetter<Block> blocks;
    private final BoundedCache<UndergroundBiomeBanding.Layout<Holder<Biome>>> layouts;
    private volatile FullFeatureCatalog catalog;

    public FullBiomeSource(BiomeSource input, Holder<Preset> preset, HolderGetter<Biome> biomes,
                           HolderGetter<Feature> features, HolderGetter<PlacedFeature> placements,
                           HolderGetter<Block> blocks) {
        this.input = input;
        this.preset = preset;
        this.biomes = biomes;
        this.features = features;
        this.placements = placements;
        this.blocks = blocks;
        this.layouts = new BoundedCache<>(2, seed -> UndergroundBiomeBanding.apply(preset.value(),
                ((MultiNoiseParametersAccessor) input).terravista$parameters().values(), seed));
    }

    public BiomeSource input() { return input; }
    public Holder<Preset> preset() { return preset; }

    public FullBiomeSource withPreset(Holder<Preset> settings) {
        return new FullBiomeSource(input, settings, biomes, features, placements, blocks);
    }

    public BiomeGenerationSettings generationSettings(Holder<Biome> biome) {
        FullFeatureCatalog result = catalog;
        if (result == null) {
            synchronized (this) {
                result = catalog;
                if (result == null) {
                    result = new FullFeatureCatalog(preset.value(), biomes, features, placements, blocks);
                    catalog = result;
                }
            }
        }
        return result.settings(biome);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        if (preset.value().terrain().general.ecosystemVersion == 1) {
            var possible=Stream.concat(input.possibleBiomes().stream(), NaturalBiomes.ALL.stream().map(biomes::getOrThrow));
            var world=preset.value().world().properties;
            if (world.startingIsland && world.islandEcologyVersion>=1)
                possible=Stream.concat(possible,Stream.of(Biomes.CHERRY_GROVE,Biomes.DAPPLED_FOREST).map(biomes::getOrThrow));
            return possible.distinct();
        }
        return input.possibleBiomes().stream();
    }

    @Override
    public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
        NoiseBiomeResolver original = input.createResolver(sampler);
        if (!(input instanceof MultiNoiseBiomeSource)
                || !((Object) sampler instanceof FTFClimateSampler owner)
                || owner.getUndergroundBiomeBandingPreset() == null) return original;
        Climate.ParameterList<Holder<Biome>> parameters = ((MultiNoiseParametersAccessor) input).terravista$parameters();
        var layout = layouts.get(owner.getUndergroundBiomeBandingSeed());
        return (x, y, z) -> {
            Climate.TargetPoint raw = sampler.sample(x, y, z);
            Holder<Biome> selected = original.getNoiseBiome(x, y, z);
            if (!Objects.equals(selected, parameters.findValue(raw))) return selected;
            return compose(sampler, raw, parameters, layout, x, y, z);
        };
    }

    /** For ranking surface candidates, not resolving biomes in generated chunks. */
    NoiseBiomeResolver createSurfaceSurveyResolver(Climate.Sampler sampler) {
        if (!(input instanceof MultiNoiseBiomeSource source)
                || !((Object) sampler instanceof FTFClimateSampler owner)
                || owner.getUndergroundBiomeSurfaceContext() == null) {
            return createResolver(sampler);
        }
        // Sampling climate depth here would erode distant tiles just to estimate the surface biome.
        return (qx, ignoredY, qz) -> surfaceBiome(source, sampler, QuartPos.toBlock(qx), QuartPos.toBlock(qz));
    }

    @Override
    public NoiseBiomeResolver createResolverForChunk(Climate.Sampler sampler, int minX, int minY, int minZ,
                                                int sizeX, int sizeY, int sizeZ) {
        if (!(input instanceof MultiNoiseBiomeSource source)
                || !((Object) sampler instanceof FTFClimateSampler owner)
                || owner.getUndergroundBiomeBandingPreset() == null) {
            return input.createResolverForChunk(sampler, minX, minY, minZ, sizeX, sizeY, sizeZ);
        }
        var parameters = ((MultiNoiseParametersAccessor) source).terravista$parameters();
        var layout = layouts.get(owner.getUndergroundBiomeBandingSeed());
        DensityVolume volume = new DensityVolume(sizeX, sizeY, sizeZ, minX * 4, minY * 4, minZ * 4, 4, 4, 4);
        DensitySampler.Bound[] fields = {sampler.temperature(), sampler.humidity(), sampler.continentalness(),
                sampler.erosion(), sampler.depth(), sampler.weirdness()};
        DensityBuffer[] buffers = new DensityBuffer[fields.length];
        for (int i = 0; i < fields.length; i++) {
            buffers[i] = DensityBuffer.createUnpooled(volume.size());
            fields[i].sampleVolume(buffers[i], volume);
        }
        NoiseBiomeResolver fallback = createResolver(sampler);
        return (x, y, z) -> {
            int lx = x - minX, ly = y - minY, lz = z - minZ;
            if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= sizeY || lz >= sizeZ) {
                return fallback.getNoiseBiome(x, y, z);
            }
            int i = volume.indexUnchecked(lx, ly, lz);
            Climate.TargetPoint raw = Climate.target(buffers[0].get(i), buffers[1].get(i), buffers[2].get(i),
                    buffers[3].get(i), buffers[4].get(i), buffers[5].get(i));
            Holder<Biome> selected = source.getNoiseBiome(raw);
            if (!Objects.equals(selected, parameters.findValue(raw))) return selected;
            return compose(sampler, raw, parameters, layout, x, y, z);
        };
    }

    private Holder<Biome> compose(Climate.Sampler sampler, Climate.TargetPoint raw,
                                          Climate.ParameterList<Holder<Biome>> parameters,
                                          UndergroundBiomeBanding.Layout<Holder<Biome>> layout, int x, int y, int z) {
        if (preset.value().terrain().general.landscapeVersion == 1
                && (Object) sampler instanceof FTFClimateSampler owner
                && owner.getUndergroundBiomeSurfaceContext() != null) {
            return naturalCaveBiome(owner, raw, parameters, layout, x, y, z);
        }
        Climate.TargetPoint target = UndergroundBiomeClimatePolicy.apply(sampler, raw, x, y, z);
        Holder<Biome> selected = parameters.findValue(target);
        float coverage = UndergroundBiomeSurfaceProtection.coverageFactor(sampler, target, x, y, z);
        if (layout.appliesAt(target)) return layout.findValue(target, x, y, z, coverage);
        if (coverage <= 0 && layout.isCaveCandidate(selected)) return layout.backgroundValue(target);
        return selected;
    }

    private Holder<Biome> naturalCaveBiome(FTFClimateSampler owner, Climate.TargetPoint target,
                                           Climate.ParameterList<Holder<Biome>> parameters,
                                           UndergroundBiomeBanding.Layout<Holder<Biome>> layout, int x, int y, int z) {
        var context = owner.getUndergroundBiomeSurfaceContext();
        Holder<Biome> original = parameters.findValue(target);
        float clearance = (Climate.unquantizeCoord(target.depth()) + 0.00375f) * 128;
        int by = QuartPos.toBlock(y);
        if (original.is(Biomes.DEEP_DARK) && by < -preset.value().world().properties.worldDepth + 48
                && clearance >= 64) return original;
        var sulfur = ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace("sulfur_caves"));
        boolean nativeCandidate = original.is(Biomes.LUSH_CAVES) || original.is(Biomes.DRIPSTONE_CAVES)
                || original.is(Biomes.DEEP_DARK) || original.is(sulfur);
        if (clearance < 24 && !nativeCandidate) return ecosystem(owner, target, original, x, z);
        if (layout.isCaveCandidate(original) && !nativeCandidate) return original;
        var settings = preset.value().climate().biomeShape;
        int bx = QuartPos.toBlock(x), bz = QuartPos.toBlock(z);
        var column = context.climateCell(bx, bz).natural;
        boolean allowSulfur = true;
        var island = context.startingIsland();
        if (island != null && preset.value().world().properties.islandLandformVersion >= 6
                && island.weight(bx, bz) >= 0.5f) {
            var g = island.ground(bx, bz);
            allowSulfur = g.kind() == dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.RIFT_SHIELD
                    && g.skin() == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.VOLCANIC_ROCK
                    && g.shore() > 14f;
        }
        CaveHabitat habitat = CaveHabitat.select(column, clearance,
                Climate.unquantizeCoord(target.temperature()), Climate.unquantizeCoord(target.humidity()),
                settings.undergroundBiomeCoverage(), settings.undergroundBiomeClimateInfluence(), allowSulfur);
        return switch (habitat) {
            case LUSH -> biomes.getOrThrow(Biomes.LUSH_CAVES);
            case DRIPSTONE -> biomes.getOrThrow(Biomes.DRIPSTONE_CAVES);
            case SULFUR -> biomes.getOrThrow(sulfur);
            case NONE -> ecosystem(owner, target, layout.backgroundValue(target), x, z);
        };
    }

    private Holder<Biome> ecosystem(FTFClimateSampler owner, Climate.TargetPoint target,
                                    Holder<Biome> original, int x, int z) {
        if (preset.value().terrain().general.ecosystemVersion != 1) return original;
        var id = original.unwrapKey().map(ResourceKey::identifier).orElse(null);
        if (id == null || !id.getNamespace().equals("minecraft")) return original;
        var context = owner.getUndergroundBiomeSurfaceContext();
        if (context == null) return original;
        int bx = QuartPos.toBlock(x), bz = QuartPos.toBlock(z);
        var cell = context.climateCell(bx, bz);
        SurfaceEcology.Water water = cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean() ? SurfaceEcology.Water.OCEAN
                : cell.terrain.isLake() ? SurfaceEcology.Water.LAKE
                : cell.terrain.isRiver() ? SurfaceEcology.Water.RIVER : SurfaceEcology.Water.LAND;
        var island=context.startingIsland();
        if (island!=null && water==SurfaceEcology.Water.LAND && island.weight(bx,bz)==1) {
            String habitat=island.landBiome(bx,bz,cell.height*context.levels.terrainScaleFactor,cell.temperature);
            if(habitat!=null) return biomes.getOrThrow(ResourceKey.create(Registries.BIOME,Identifier.parse(habitat)));
        }
        if (preset.value().climate().ecotoneVersion >= 1) {
            String selected = dev.richasy.terravista.terrain.landscape.LandscapeMosaic.biome(id.getPath(),
                    cell.natural, Climate.unquantizeCoord(target.temperature()), Climate.unquantizeCoord(target.humidity()),
                    context.levels.waterY, water, owner.getUndergroundBiomeBandingSeed(), bx, bz, cell.livingRegion, cell.regionWeight);
            return selected.equals(id.getPath()) ? original
                    : biomes.getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse(selected)));
        }
        if (water == SurfaceEcology.Water.LAND && PROTECTED_SURFACE_BIOMES.contains(id.getPath())) return original;
        float region = SurfaceEcology.region(owner.getUndergroundBiomeBandingSeed() + 0x7ACE91,
                bx, bz, Math.max(512, preset.value().climate().biomeShape.biomeSize));
        var habitat = SurfaceEcology.select(cell.natural, Climate.unquantizeCoord(target.temperature()),
                Climate.unquantizeCoord(target.humidity()), context.levels.waterY, water, region);
        return habitat == null ? original : biomes.getOrThrow(NaturalBiomes.key(habitat));
    }

    @Nullable
    public Pair<BlockPos, Holder<Biome>> findPreferredSurfaceBiome(int x, int y, int z, int radius,
                                                                  Predicate<Holder<Biome>> preferred,
                                                                  RandomSource random, RandomState state) {
        if (!(input instanceof MultiNoiseBiomeSource source)) {
            return input.findBiomeHorizontal(x, y, z, radius, preferred, random, state);
        }
        var sampler = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        int minX = QuartPos.fromBlock(x - radius), minZ = QuartPos.fromBlock(z - radius);
        int width = QuartPos.fromBlock(x + radius) - minX + 1;
        int depth = QuartPos.fromBlock(z + radius) - minZ + 1;
        // Rejection sampling is uniform over matching biomes, without eroding distant stronghold-search tiles.
        for (int attempt = 0; attempt < 64; attempt++) {
            int bx = QuartPos.toBlock(minX + random.nextInt(width));
            int bz = QuartPos.toBlock(minZ + random.nextInt(depth));
            Holder<Biome> biome = surfaceBiome(source, sampler, bx, bz);
            if (preferred.test(biome)) return Pair.of(new BlockPos(bx, y, bz), biome);
        }
        Pair<BlockPos, Holder<Biome>> result = null;
        int matches = 0;
        for (int dz = 0; dz < depth; dz++) {
            for (int dx = 0; dx < width; dx++) {
                int bx = QuartPos.toBlock(minX + dx), bz = QuartPos.toBlock(minZ + dz);
                Holder<Biome> biome = surfaceBiome(source, sampler, bx, bz);
                if (preferred.test(biome) && random.nextInt(++matches) == 0) {
                    result = Pair.of(new BlockPos(bx, y, bz), biome);
                }
            }
        }
        return result;
    }

    private Holder<Biome> surfaceBiome(MultiNoiseBiomeSource source, Climate.Sampler sampler, int x, int z) {
        var target = Climate.target(
                sampler.temperature().sampleValue(x, 0, z),
                sampler.humidity().sampleValue(x, 0, z),
                sampler.continentalness().sampleValue(x, 0, z),
                sampler.erosion().sampleValue(x, 0, z), 0,
                sampler.weirdness().sampleValue(x, 0, z));
        var original = source.getNoiseBiome(target);
        return (Object) sampler instanceof FTFClimateSampler owner
                ? ecosystem(owner, target, original, QuartPos.fromBlock(x), QuartPos.fromBlock(z)) : original;
    }

    @Override
    public void addDebugInfo(BiConsumer<String, String> lines, BlockPos position, Climate.Sampler sampler) {
        input.addDebugInfo(lines, position, sampler);
        lines.accept("Terra Vista", "upstream terrain, max Y " + (preset.value().world().properties.worldHeight - 1));
    }
}

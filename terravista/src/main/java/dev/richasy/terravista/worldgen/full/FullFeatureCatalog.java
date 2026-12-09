package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.upstream.data.worldgen.preset.PresetBiomeModifierData;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetConfiguredFeatures;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetPlacedFeatures;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.registries.FTFRegistries;
import dev.richasy.terravista.upstream.world.worldgen.biome.modifier.BiomeModifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.CaveFeatures;
import net.minecraft.data.worldgen.placement.CavePlacements;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.OffsetPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import com.mojang.serialization.JsonOps;

public final class FullFeatureCatalog {
    private final MappedRegistry<PlacedFeature> placed;
    private final List<BiomeModifier> modifiers;
    private final Preset preset;
    private final HolderGetter<PlacedFeature> globalPlacements;
    private final Map<Holder<WorldCarver>, Holder<WorldCarver>> carvers = new ConcurrentHashMap<>();
    private final Map<Holder<Biome>, BiomeGenerationSettings> settings = new ConcurrentHashMap<>();

    public FullFeatureCatalog(Preset preset, HolderGetter<Biome> biomes, HolderGetter<Feature> features,
                              HolderGetter<PlacedFeature> placements, HolderGetter<Block> blocks) {
        this.preset = preset;
        this.globalPlacements = placements;
        ScopedRegistries scopes = new ScopedRegistries();
        scopes.include(Registries.BIOME, biomes);
        scopes.include(Registries.FEATURE, features);
        scopes.include(Registries.PLACED_FEATURE, placements);
        scopes.include(Registries.BLOCK, blocks);
        scopes.include(FTFRegistries.NOISE, PresetNoiseData.createLookup(preset));
        MappedRegistry<Feature> configured = scopes.create(Registries.FEATURE);
        placed = scopes.create(Registries.PLACED_FEATURE);
        MappedRegistry<BiomeModifier> biomeModifiers = scopes.create(FTFRegistries.BIOME_MODIFIER);
        PresetConfiguredFeatures.bootstrap(preset, scopes.bootstrap(configured));
        PresetPlacedFeatures.bootstrap(preset, scopes.bootstrap(placed));
        if (preset.caves().entranceVersion >= 6) {
            features.get(CaveFeatures.ROOTED_SULFUR_SPRING).ifPresent(sulfurSpring -> PlacementUtils.register(
                    scopes.bootstrap(placed),
                    CavePlacements.ROOTED_SULFUR_SPRING,
                    sulfurSpring,
                    CountPlacement.of(UniformInt.of(72, 92)),
                    InSquarePlacement.spread(),
                    HeightRangePlacement.uniform(VerticalAnchor.aboveBottom(0), VerticalAnchor.absolute(96)),
                    EnvironmentScanPlacement.scanningFor(Direction.UP, BlockPredicate.solid(),
                            BlockPredicate.matchesTag(BlockTags.AIR), 24),
                    OffsetPlacement.vertical(ConstantInt.of(-1)),
                    BiomeFilter.biome()));
        }
        PresetBiomeModifierData.bootstrap(preset, scopes.bootstrap(biomeModifiers));
        configured.freeze();
        placed.freeze();
        biomeModifiers.freeze();
        modifiers = biomeModifiers.stream().toList();
    }

    public BiomeGenerationSettings settings(Holder<Biome> biome) {
        return settings.computeIfAbsent(biome, this::build);
    }

    private BiomeGenerationSettings build(Holder<Biome> biome) {
        BiomeGenerationSettings original = biome.value().getGenerationSettings();
        List<List<Holder<PlacedFeature>>> features = new ArrayList<>();
        for (var step : original.features()) {
            List<Holder<PlacedFeature>> copy = new ArrayList<>();
            for (var feature : step) {
                if (!preset.miscellaneous().surfaceLavaLakes && feature.is(MiscOverworldPlacements.LAKE_LAVA_SURFACE)) {
                    continue;
                }
                copy.add(feature.unwrapKey().flatMap(placed::get).<Holder<PlacedFeature>>map(holder -> holder).orElse(feature));
            }
            features.add(copy);
        }
        for (BiomeModifier modifier : modifiers) modifier.apply(biome, features, placed);
        if (preset.terrain().general.ecosystemVersion == 1) {
            int step = net.minecraft.world.level.levelgen.GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
            while (features.size() <= step) features.add(new ArrayList<>());
            var key = net.minecraft.resources.ResourceKey.create(Registries.PLACED_FEATURE,
                    dev.richasy.terravista.TerraVista.id("natural_decorations"));
            if (features.get(step).stream().noneMatch(feature -> feature.is(key))) {
                features.get(step).add(globalPlacements.getOrThrow(key));
            }
        }
        if (preset.caves().entranceVersion >= 1) {
            int step = net.minecraft.world.level.levelgen.GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal();
            while (features.size() <= step) features.add(new ArrayList<>());
            var key = net.minecraft.resources.ResourceKey.create(Registries.PLACED_FEATURE,
                    dev.richasy.terravista.TerraVista.id("cave_mouth"));
            features.get(step).add(globalPlacements.getOrThrow(key));
        }
        if (preset.caves().entranceVersion >= 5) {
            int step = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
            while (features.size() <= step) features.add(new ArrayList<>());
            var key = net.minecraft.resources.ResourceKey.create(Registries.PLACED_FEATURE,
                    dev.richasy.terravista.TerraVista.id("cave_minerals"));
            if (features.get(step).stream().noneMatch(feature -> feature.is(key))) {
                features.get(step).add(globalPlacements.getOrThrow(key));
            }
        }
        BiomeGenerationSettings.PlainBuilder builder = new BiomeGenerationSettings.PlainBuilder();
        original.getCarvers().forEach(carver -> builder.addCarver(carvers.computeIfAbsent(carver, this::carver)));
        for (int step = 0; step < features.size(); step++) {
            for (var feature : features.get(step)) builder.addFeature(step, feature);
        }
        return builder.build();
    }

    private Holder<WorldCarver> carver(Holder<WorldCarver> original) {
        var key = original.unwrapKey().orElse(null);
        if (key == null || !key.identifier().getNamespace().equals("minecraft")) return original;
        float probability = switch (key.identifier().getPath()) {
            case "cave" -> preset.caves().caveCarverProbability;
            case "cave_extra_underground" -> preset.caves().deepCaveCarverProbability;
            case "canyon" -> preset.caves().ravineCarverProbability;
            default -> -1;
        };
        if (probability < 0) return original;
        var json = WorldCarver.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, original.value()).getOrThrow().getAsJsonObject();
        json.addProperty("probability", probability);
        return Holder.direct(WorldCarver.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }
}

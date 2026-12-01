package dev.richasy.terravista.upstream.world.worldgen.biome.modifier;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public final class BiomeModifiers {
    private BiomeModifiers() {
    }

    public static BiomeModifier add(Order order, GenerationStep.Decoration step, HolderSet<PlacedFeature> features) {
        return add(order, step, Optional.empty(), features);
    }

    public static BiomeModifier add(Order order, GenerationStep.Decoration step, Filter.Behavior behavior,
                                    HolderSet<Biome> biomes, HolderSet<PlacedFeature> features) {
        return add(order, step, Optional.of(Pair.of(behavior, biomes)), features);
    }

    public static BiomeModifier add(Order order, GenerationStep.Decoration step,
                                    Optional<Pair<Filter.Behavior, HolderSet<Biome>>> filter,
                                    HolderSet<PlacedFeature> additions) {
        return (biome, features, lookup) -> {
            if (filter.isPresent()) {
                var selection = filter.get();
                boolean included = selection.getSecond().contains(biome);
                if (included != (selection.getFirst() == Filter.Behavior.WHITELIST)) return;
            }
            while (features.size() <= step.ordinal()) features.add(new ArrayList<>());
            var target = features.get(step.ordinal());
            if (order == Order.PREPEND) target.addAll(0, additions.stream().toList());
            else target.addAll(additions.stream().toList());
        };
    }

    public static BiomeModifier replace(GenerationStep.Decoration step, HolderSet<Biome> biomes,
                                        Map<ResourceKey<PlacedFeature>, ResourceKey<PlacedFeature>> replacements) {
        return replace(step, Optional.of(biomes), replacements);
    }

    public static BiomeModifier replace(GenerationStep.Decoration step,
                                        Map<ResourceKey<PlacedFeature>, ResourceKey<PlacedFeature>> replacements) {
        return replace(step, Optional.empty(), replacements);
    }

    public static BiomeModifier replace(GenerationStep.Decoration step, Optional<HolderSet<Biome>> biomes,
                                        Map<ResourceKey<PlacedFeature>, ResourceKey<PlacedFeature>> replacements) {
        return (biome, features, lookup) -> {
            if (biomes.isPresent() && !biomes.get().contains(biome) || step.ordinal() >= features.size()) return;
            var target = features.get(step.ordinal());
            for (int i = 0; i < target.size(); i++) {
                var replacement = target.get(i).unwrapKey().map(replacements::get).orElse(null);
                if (replacement != null) target.set(i, lookup.getOrThrow(replacement));
            }
        };
    }
}

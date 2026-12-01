package dev.richasy.terravista.worldgen.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.feature.WeightedPlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public record RandomFeatureConfiguration(List<WeightedPlacedFeature> features, Holder<PlacedFeature> defaultFeature)
        implements FeatureConfiguration {
    public static final Codec<RandomFeatureConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WeightedPlacedFeature.CODEC.listOf().fieldOf("features").forGetter(RandomFeatureConfiguration::features),
            PlacedFeature.CODEC.fieldOf("default").forGetter(RandomFeatureConfiguration::defaultFeature)
    ).apply(instance, RandomFeatureConfiguration::new));
}

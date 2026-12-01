package dev.richasy.terravista.worldgen.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

public record NoneFeatureConfiguration() implements FeatureConfiguration {
    public static final NoneFeatureConfiguration INSTANCE = new NoneFeatureConfiguration();
    public static final Codec<NoneFeatureConfiguration> CODEC = MapCodec.unit(INSTANCE).codec();
}

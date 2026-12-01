package dev.richasy.terravista.worldgen.compat;

import com.mojang.serialization.Codec;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public record SimpleBlockConfiguration(BlockStateProvider toPlace) implements FeatureConfiguration {
    public static final Codec<SimpleBlockConfiguration> CODEC = BlockStateProvider.DIRECT_CODEC
            .fieldOf("to_place").xmap(SimpleBlockConfiguration::new, SimpleBlockConfiguration::toPlace).codec();
}

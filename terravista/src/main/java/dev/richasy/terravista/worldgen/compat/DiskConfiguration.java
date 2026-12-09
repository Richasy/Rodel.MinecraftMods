package dev.richasy.terravista.worldgen.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public record DiskConfiguration(BlockStateProvider stateProvider, BlockPredicate target, IntProvider radius, int halfHeight)
        implements FeatureConfiguration {
    public static final Codec<DiskConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockStateProvider.DIRECT_CODEC.fieldOf("state_provider").forGetter(DiskConfiguration::stateProvider),
            BlockPredicate.CODEC.fieldOf("target").forGetter(DiskConfiguration::target),
            net.minecraft.util.valueproviders.IntProviders.CODEC.fieldOf("radius").forGetter(DiskConfiguration::radius),
            Codec.INT.fieldOf("half_height").forGetter(DiskConfiguration::halfHeight)
    ).apply(instance, DiskConfiguration::new));
}

package dev.richasy.terravista.worldgen.compat;

import net.minecraft.core.Holder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public final class FeatureUtils {
    private FeatureUtils() {
    }

    public static <C extends FeatureConfiguration> void register(
            BootstrapContext<net.minecraft.world.level.levelgen.feature.Feature> context,
            ResourceKey<net.minecraft.world.level.levelgen.feature.Feature> key, Feature<C> feature, C config) {
        context.register(key, feature.configured(config));
    }

    public static RandomPatchConfiguration simpleRandomPatchConfiguration(int tries, Holder<PlacedFeature> feature) {
        return new RandomPatchConfiguration(tries, 7, 3, feature);
    }
}

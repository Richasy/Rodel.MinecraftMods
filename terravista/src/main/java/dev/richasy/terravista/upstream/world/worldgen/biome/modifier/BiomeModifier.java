package dev.richasy.terravista.upstream.world.worldgen.biome.modifier;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

@FunctionalInterface
public interface BiomeModifier {
    void apply(Holder<Biome> biome, List<List<Holder<PlacedFeature>>> features, HolderGetter<PlacedFeature> lookup);
}

package dev.richasy.terravista.mixin;

import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.biome.FTFClimateSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Climate.Sampler.class)
public abstract class FullClimateSamplerMixin implements FTFClimateSampler {
    @Unique private Preset terravista$preset;
    @Unique private long terravista$seed;
    @Unique private GeneratorContext terravista$context;
    @Unique private BlockPos terravista$spawn = BlockPos.ZERO;

    @Override public void setSpawnSearchCenter(BlockPos center) { terravista$spawn = center; }
    @Override public BlockPos getSpawnSearchCenter() { return terravista$spawn; }
    @Override public void setUndergroundBiomeBandingPreset(Preset preset, long seed) {
        terravista$preset = preset;
        terravista$seed = seed;
    }
    @Override public Preset getUndergroundBiomeBandingPreset() { return terravista$preset; }
    @Override public long getUndergroundBiomeBandingSeed() { return terravista$seed; }
    @Override public void setUndergroundBiomeSurfaceContext(GeneratorContext context) { terravista$context = context; }
    @Override public GeneratorContext getUndergroundBiomeSurfaceContext() { return terravista$context; }
}

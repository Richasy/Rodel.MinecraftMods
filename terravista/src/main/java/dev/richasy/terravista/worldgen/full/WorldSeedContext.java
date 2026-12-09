package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.Upscaler;
import net.minecraft.world.level.levelgen.synth.Noise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

public record WorldSeedContext(DensityFunction.CompileContext delegate, FTFRandomState owner)
        implements DensityFunction.CompileContext {
    @Override
    public Noise createNoiseSampler(Holder<NormalNoise> noise) {
        return delegate.createNoiseSampler(noise);
    }

    @Override
    public RandomSource createRandom(Identifier id) {
        return delegate.createRandom(id);
    }

    @Override
    public RandomSource createEndIslandRandom() {
        return delegate.createEndIslandRandom();
    }

    @Override
    public Upscaler.Cache upscalerCache() {
        return delegate.upscalerCache();
    }

    @Override
    public VerticalAnchor.Context verticalAnchors() {
        return delegate.verticalAnchors();
    }
}

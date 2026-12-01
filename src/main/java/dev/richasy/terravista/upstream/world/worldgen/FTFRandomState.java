package dev.richasy.terravista.upstream.world.worldgen;

import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noises;
import net.minecraft.core.Holder;
import org.jetbrains.annotations.Nullable;

public interface FTFRandomState {
    @Nullable Preset preset();
    @Nullable GeneratorContext generatorContext();
    GeneratorContext contextFor(Holder<Preset> preset);
    long seed();

    default Noise seed(Noise noise) {
        return Noises.shiftSeed(noise, (int) seed());
    }
}

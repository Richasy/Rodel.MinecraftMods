package dev.richasy.terravista.upstream.data.worldgen.preset;

import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import net.minecraft.resources.ResourceKey;

public final class PresetTerrainNoise {
    private PresetTerrainNoise() {
    }

    static ResourceKey<Noise> createKey(String name) {
        return PresetNoiseData.createKey("terrain/" + name);
    }
}

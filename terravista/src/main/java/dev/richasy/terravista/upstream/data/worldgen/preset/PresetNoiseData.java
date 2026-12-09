package dev.richasy.terravista.upstream.data.worldgen.preset;

import com.mojang.serialization.Lifecycle;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.registries.FTFBuiltInRegistries;
import dev.richasy.terravista.upstream.registries.FTFRegistries;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noises;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.data.worldgen.BootstrapContext;
import dev.richasy.terravista.worldgen.full.ScopedRegistries;

public final class PresetNoiseData {
    private PresetNoiseData() {
    }

    public static ResourceKey<Noise> createKey(String name) {
        return FTFRegistries.createKey(FTFRegistries.NOISE, name);
    }

    public static Noise getNoise(HolderGetter<Noise> lookup, ResourceKey<Noise> key) {
        return new Noises.HolderHolder(lookup.getOrThrow(key));
    }

    public static Noise registerAndWrap(BootstrapContext<Noise> context, ResourceKey<Noise> key, Noise noise) {
        return new Noises.HolderHolder(context.register(key, noise));
    }

    public static HolderGetter<Noise> createLookup(Preset preset) {
        FTFBuiltInRegistries.bootstrapNoise();
        ScopedRegistries scopes = new ScopedRegistries();
        MappedRegistry<Noise> registry = scopes.create(FTFRegistries.NOISE);
        var properties = preset.world().properties;
        Registry.register(registry, PresetTerrainTypeNoise.GROUND,
                Noises.constant(properties.seaLevel / (float) properties.terrainScaler()));
        Registry.register(registry, PresetClimateNoise.BIOME_EDGE_SHAPE, preset.climate().biomeEdgeShape.build(0));
        PresetSurfaceNoise.bootstrap(preset, scopes.bootstrap(registry));
        PresetStrataNoise.bootstrap(preset, scopes.bootstrap(registry));
        return registry.freeze();
    }
}

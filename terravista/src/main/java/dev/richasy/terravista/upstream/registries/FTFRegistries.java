package dev.richasy.terravista.upstream.registries;

import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.biome.modifier.BiomeModifier;
import dev.richasy.terravista.upstream.world.worldgen.structure.rule.StructureRule;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

public final class FTFRegistries {
    public static final ResourceKey<Registry<Noise>> NOISE = key("upstream_noise");
    public static final ResourceKey<Registry<Preset>> PRESET = key("upstream_preset");
    public static final ResourceKey<Registry<BiomeModifier>> BIOME_MODIFIER = key("upstream_biome_modifier");
    public static final ResourceKey<Registry<StructureRule>> STRUCTURE_RULE = key("upstream_structure_rule");

    private FTFRegistries() {
    }

    public static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(TerraVista.id(name));
    }

    public static <T> ResourceKey<T> createKey(ResourceKey<? extends Registry<T>> registry, String name) {
        return ResourceKey.create(registry, TerraVista.id(name));
    }
}

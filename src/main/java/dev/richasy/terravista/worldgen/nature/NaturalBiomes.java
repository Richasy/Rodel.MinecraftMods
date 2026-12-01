package dev.richasy.terravista.worldgen.nature;

import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public final class NaturalBiomes {
    public static final List<ResourceKey<Biome>> ALL = Arrays.stream(SurfaceEcology.Habitat.values())
            .map(habitat -> ResourceKey.create(Registries.BIOME, TerraVista.id(habitat.id()))).toList();

    public static ResourceKey<Biome> key(SurfaceEcology.Habitat habitat) {
        return ALL.get(habitat.ordinal());
    }

    private NaturalBiomes() { }
}

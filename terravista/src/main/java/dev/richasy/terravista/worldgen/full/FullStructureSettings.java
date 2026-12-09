package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.Lifecycle;
import dev.richasy.terravista.mixin.SpreadingPlacementAccessor;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.StructureSettings.StructureSetEntry;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.ExclusionZone;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

public final class FullStructureSettings {
    private FullStructureSettings() {
    }

    public static void populate(Preset preset, HolderLookup<StructureSet> structures, Set<Holder<Biome>> biomes) {
        structures.listElements().forEach(holder -> {
            if (holder.value().placement() instanceof RandomSpreadStructurePlacement spread
                    && holder.value().structures().stream().anyMatch(entry ->
                    entry.structure().value().biomes().stream().anyMatch(biomes::contains))) {
                preset.structures().entries.computeIfAbsent(holder.key(), key -> new StructureSetEntry(
                        spread.spacing(), spread.separation(), ((SpreadingPlacementAccessor) spread).terravista$salt(), false));
            }
        });
    }

    public static HolderLookup<StructureSet> apply(Preset preset, HolderLookup<StructureSet> original) {
        if (preset.structures().entries.isEmpty()) return original;
        MappedRegistry<StructureSet> registry = new MappedRegistry<>(Registries.STRUCTURE_SET, Lifecycle.stable());
        var pending = registry.createRegistrationLookup();
        original.listElements().forEach(holder -> {
            StructureSetEntry settings = preset.structures().entries.get(holder.key());
            StructureSet value = holder.value();
            StructurePlacement placement = value.placement();
            if (placement instanceof RandomSpreadStructurePlacement spread) {
                var access = (SpreadingPlacementAccessor) spread;
                var exclusion = access.terravista$exclusion().flatMap(zone -> {
                    var key = zone.otherSet().unwrapKey().orElse(null);
                    StructureSetEntry other = key == null ? null : preset.structures().entries.get(key);
                    if (other != null && other.disabled) return Optional.<ExclusionZone>empty();
                    return Optional.of(new ExclusionZone(key == null ? zone.otherSet() : pending.getOrThrow(key), zone.chunkCount()));
                });
                placement = new RandomSpreadStructurePlacement(spread.locateOffset(), access.terravista$frequencyReduction(),
                        settings != null && settings.disabled ? 0 : access.terravista$frequency(),
                        settings == null ? access.terravista$salt() : settings.salt, exclusion,
                        settings == null ? spread.spacing() : settings.spacing,
                        settings == null ? spread.separation() : settings.separation, spread.spreadType());
            }
            registry.register(holder.key(), new StructureSet(value.structures(), placement), RegistrationInfo.BUILT_IN);
        });
        registry.freeze();
        return registry;
    }
}

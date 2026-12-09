package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.structure.IslandVillageSite;
import dev.richasy.terravista.worldgen.structure.UndergroundArchitecture;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
public abstract class FullStructureStartMixin {
    @Inject(method = "generate", at = @At("RETURN"), cancellable = true)
    private void terravista$rebuild(Holder<Structure> structure, ResourceKey<Level> dimension, HolderGetter.Provider registries,
            ChunkGenerator generator, BiomeSource source, Climate.Sampler sampler, RandomState state,
            StructureTemplateManager templates, long seed, ChunkPos chunk, LevelHeightAccessor height,
            Predicate<Holder<Biome>> valid, CallbackInfoReturnable<StructureStart> ci) {
        StructureStart start = ci.getReturnValue();
        if (!(source instanceof FullBiomeSource full) || start == null || start.getPieces().isEmpty()) return;
        var preset = full.preset().value();
        if (preset.world().properties.startingIsland && preset.world().properties.islandLandformVersion >= 4
                && structure.is(StructureTags.VILLAGE)) {
            var context = ((FTFRandomState)(Object)state).contextFor(full.preset());
            if (!IslandVillageSite.fits(context, start)) ci.setReturnValue(null);
            return;
        }
        if (preset.structures().architectureVersion != 1) return;
        boolean trial = structure.is(BuiltinStructures.TRIAL_CHAMBERS);
        if (trial || structure.is(BuiltinStructures.STRONGHOLD)) {
            ci.setReturnValue(UndergroundArchitecture.plan(start, trial, generator, height, state, templates, seed));
        }
    }
}

package dev.richasy.terravista.mixin;

import com.google.common.base.Suppliers;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.worldgen.full.FullStructureSettings;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGenerator.class)
public abstract class FullGenerationSettingsMixin {
    @Shadow @Final @Mutable private Function<Holder<Biome>, BiomeGenerationSettings> generationSettingsGetter;
    @Shadow @Final @Mutable private Supplier<List<FeatureSorter.StepFeatureData>> featuresPerStep;
    @Shadow public abstract BiomeSource getBiomeSource();
    @Shadow public abstract ChunkPos getOrigin(RandomState state);

    @Inject(method = "createState", at = @At("HEAD"), cancellable = true)
    private void terravista$structures(HolderLookup<StructureSet> structures, RandomState state, long seed,
                                       CallbackInfoReturnable<ChunkGeneratorStructureState> callback) {
        if (getBiomeSource() instanceof FullBiomeSource full && !full.preset().value().structures().entries.isEmpty()) {
            callback.setReturnValue(ChunkGeneratorStructureState.createForNormal(state, seed, getOrigin(state), full,
                    FullStructureSettings.apply(full.preset().value(), structures)));
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/world/level/biome/BiomeSource;Ljava/util/function/Function;)V", at = @At("RETURN"))
    private void terravista$settings(BiomeSource biomes, Function<Holder<Biome>, BiomeGenerationSettings> original,
                                    CallbackInfo callback) {
        if (biomes instanceof FullBiomeSource full) {
            generationSettingsGetter = full::generationSettings;
            featuresPerStep = Suppliers.memoize(() -> FeatureSorter.buildFeaturesPerStep(
                    List.copyOf(full.possibleBiomes()), biome -> generationSettingsGetter.apply(biome).features(), true));
        }
    }
}

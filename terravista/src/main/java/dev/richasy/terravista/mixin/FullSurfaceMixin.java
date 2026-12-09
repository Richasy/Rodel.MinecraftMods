package dev.richasy.terravista.mixin;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.SharedConstants;
import dev.richasy.terravista.worldgen.full.UpstreamField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class FullSurfaceMixin {
    @Inject(method = "createFluidPicker", at = @At("HEAD"), cancellable = true)
    private static void terravista$lavaLevel(NoiseGeneratorSettings settings,
                                              CallbackInfoReturnable<Aquifer.FluidPicker> callback) {
        var preset = UpstreamField.findPreset(settings.noiseRouter().continents());
        if (preset == null) return;
        int lavaLevel = preset.value().world().properties.lavaLevel;
        var lava = new Aquifer.FluidStatus(lavaLevel, Blocks.LAVA.defaultBlockState());
        var water = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
        var air = new Aquifer.FluidStatus(DimensionType.MIN_Y * 2, Blocks.AIR.defaultBlockState());
        callback.setReturnValue((x, y, z) -> SharedConstants.DEBUG_DISABLE_FLUID_GENERATION
                ? air : y < Math.min(lavaLevel, settings.seaLevel()) ? lava : water);
    }

    @Inject(method = "getOrigin", at = @At("HEAD"), cancellable = true)
    private void terravista$spawnOrigin(RandomState state, CallbackInfoReturnable<ChunkPos> callback) {
        if ((Object) state instanceof FTFRandomState full && full.generatorContext() != null) {
            callback.setReturnValue(ChunkPos.containing(UpstreamSpawnFinder.find(state, full.generatorContext())));
        }
    }
}

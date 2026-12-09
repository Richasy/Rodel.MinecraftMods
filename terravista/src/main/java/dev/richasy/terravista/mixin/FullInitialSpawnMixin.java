package dev.richasy.terravista.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder;
import dev.richasy.terravista.worldgen.full.LivingStart;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftServer.class)
public abstract class FullInitialSpawnMixin {
    @WrapOperation(method = "setInitialSpawn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getOrigin(Lnet/minecraft/world/level/levelgen/RandomState;)Lnet/minecraft/world/level/ChunkPos;"))
    private static ChunkPos terravista$naturalStart(ChunkGenerator generator, RandomState state, Operation<ChunkPos> original,
                                                    @Local(argsOnly=true) ServerLevel level) {
        if (generator instanceof NoiseBasedChunkGenerator && (Object) state instanceof FTFRandomState full
                && full.generatorContext() != null) {
            var context=full.generatorContext();
            var fallback=UpstreamSpawnFinder.findNaturalStart(state,context);
            return ChunkPos.containing(LivingStart.choose(level,context,fallback).ground());
        }
        return original.call(generator, state);
    }
}

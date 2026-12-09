package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.full.CaveMobPacing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
public abstract class FullNaturalSpawnerMixin {
    @Inject(method = "isValidSpawnPostitionForType", at = @At("RETURN"), cancellable = true)
    private static void terravista$paceCaveMonsters(ServerLevel level, MobCategory mobCategory,
                                                    StructureManager structureManager, ChunkGenerator generator,
                                                    MobSpawnSettings.SpawnerData currentSpawnData,
                                                    BlockPos.MutableBlockPos pos, double nearestPlayerDistanceSqr,
                                                    CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !CaveMobPacing.allowsUndergroundMonsterSpawn(level, mobCategory, pos)) {
            callback.setReturnValue(false);
        }
    }
}

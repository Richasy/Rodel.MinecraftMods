package dev.richasy.terravista.mixin;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.full.FullMaterialContext;
import dev.richasy.terravista.worldgen.full.UpstreamHydrology;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkTerrainBuilder.class)
public abstract class FullChunkTerrainBuilderMixin {
    @Shadow @Final private MaterialRuleContext ruleContext;
    @Unique private UpstreamHydrology.ChunkState terravista$hydrology;

    @Inject(method = "fillChunk", at = @At("HEAD"))
    private void terravista$beginChunk(ChunkAccess chunk, NoiseChunk noiseChunk, CarvingMask carvingMask, CallbackInfo ci) {
        FullMaterialContext access = (FullMaterialContext)(Object) ruleContext;
        access.terravista$setChunk(chunk);
        if ((Object) access.terravista$randomState() instanceof FTFRandomState full && full.generatorContext() != null) {
            terravista$hydrology = UpstreamHydrology.prepare(chunk, full.generatorContext());
        } else {
            terravista$hydrology = null;
        }
    }

    @Inject(method = "fillColumn", at = @At("HEAD"))
    private void terravista$beforeColumn(ChunkAccess chunk, NoiseColumn column, int x, int z,
                                         CarvingMask.Column carvingMask, Aquifer aquifer, CallbackInfo ci) {
        if (terravista$hydrology != null) {
            terravista$hydrology.applyColumn(chunk, column, x, z);
        }
        ((FullMaterialContext)(Object) ruleContext).terravista$setColumnHeight(column.topBlockY());
    }

    @Inject(method = "fillChunk", at = @At("RETURN"))
    private void terravista$endChunk(ChunkAccess chunk, NoiseChunk noiseChunk, CarvingMask carvingMask, CallbackInfo ci) {
        if (terravista$hydrology != null) {
            terravista$hydrology.finishChunk(chunk);
            terravista$hydrology = null;
        }
        ((FullMaterialContext)(Object) ruleContext).terravista$setColumnHeight(Integer.MIN_VALUE);
    }
}

package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.full.FullMaterialContext;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MaterialRuleContext.class)
public abstract class FullMaterialContextMixin implements FullMaterialContext {
    @Shadow @Final private RandomState randomState;
    @Shadow @Final private MaterialSystem system;
    @Shadow @Final private BiomeResolver biomeGetter;
    @Unique private ChunkAccess terravista$chunk;
    @Unique private int terravista$columnHeight = Integer.MIN_VALUE;

    @Override public RandomState terravista$randomState() { return randomState; }
    @Override public MaterialSystem terravista$system() { return system; }
    @Override public ChunkAccess terravista$chunk() {
        return terravista$chunk != null ? terravista$chunk : (biomeGetter instanceof ChunkAccess chunk ? chunk : null);
    }
    @Override public void terravista$setChunk(ChunkAccess chunk) { terravista$chunk = chunk; }
    @Override public int terravista$surfaceHeight(int localX, int localZ) {
        if (terravista$columnHeight != Integer.MIN_VALUE) return terravista$columnHeight;
        ChunkAccess chunk = terravista$chunk();
        return chunk != null ? chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, localX, localZ) : 0;
    }
    @Override public void terravista$setColumnHeight(int height) { terravista$columnHeight = height; }
}

package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.full.FullMaterialContext;
import net.minecraft.world.level.chunk.ChunkAccess;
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
    @Unique private ChunkAccess terravista$chunk;

    @Override public RandomState terravista$randomState() { return randomState; }
    @Override public MaterialSystem terravista$system() { return system; }
    @Override public ChunkAccess terravista$chunk() { return terravista$chunk; }
    @Override public void terravista$setChunk(ChunkAccess chunk) { terravista$chunk = chunk; }
}

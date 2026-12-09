package dev.richasy.terravista.worldgen.full;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.material.MaterialSystem;

public interface FullMaterialContext {
    RandomState terravista$randomState();
    MaterialSystem terravista$system();
    ChunkAccess terravista$chunk();
    void terravista$setChunk(ChunkAccess chunk);
    int terravista$surfaceHeight(int localX, int localZ);
    void terravista$setColumnHeight(int height);
}

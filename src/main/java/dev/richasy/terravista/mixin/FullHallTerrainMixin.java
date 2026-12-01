package dev.richasy.terravista.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.richasy.terravista.worldgen.structure.HallPiece;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Beardifier.class)
public abstract class FullHallTerrainMixin {
    // The gate already fits the native ground. Encapsulating its air volume would bury the approach in a hill.
    @WrapOperation(method = "forStructuresInChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/StructurePiece;isCloseToChunk(Lnet/minecraft/world/level/ChunkPos;I)Z"))
    private static boolean terravista$fitHall(StructurePiece piece, ChunkPos chunk, int margin, Operation<Boolean> original) {
        return !(piece instanceof HallPiece) && original.call(piece, chunk, margin);
    }
}

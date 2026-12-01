package dev.richasy.terravista.mixin;

import com.mojang.datafixers.util.Pair;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class FullStrongholdSearchMixin {
    @Redirect(method = "lambda$generateRingPositions$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/BiomeSource;findBiomeHorizontal(IIIILjava/util/function/Predicate;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/RandomState;)Lcom/mojang/datafixers/util/Pair;"))
    private Pair<BlockPos, Holder<Biome>> terravista$surfaceBiomes(BiomeSource source, int x, int y, int z, int radius,
                                                                   Predicate<Holder<Biome>> preferred,
                                                                   RandomSource random, RandomState state) {
        return source instanceof FullBiomeSource full
                ? full.findPreferredSurfaceBiome(x, y, z, radius, preferred, random, state)
                : source.findBiomeHorizontal(x, y, z, radius, preferred, random, state);
    }
}

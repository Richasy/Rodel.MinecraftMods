package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

/** Prevents growing trees from converting Rich Soil beneath their trunks back into plain Dirt. */
@Mixin(TrunkPlacer.class)
public abstract class KeepRichSoilTreeMixin {
    @Inject(method = "placeBelowTrunkBlock", at = @At("HEAD"), cancellable = true)
    private static void hearthharvest$preserveRichSoilUnderTrees(
        WorldGenLevel level,
        BiConsumer<BlockPos, BlockState> blockSetter,
        RandomSource random,
        BlockPos pos,
        TreeFeature tree,
        CallbackInfo ci
    ) {
        if (HearthBlocks.RICH_SOIL != null && level.getBlockState(pos).is(HearthBlocks.RICH_SOIL)) {
            ci.cancel();
        }
    }
}

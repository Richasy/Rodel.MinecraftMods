package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlock;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps vanilla farmland hydrated whenever an active Copper Sprinkler covers its block position. */
@Mixin(FarmlandBlock.class)
public abstract class FarmlandSprinklerHydrationMixin {
    @Inject(method = "isNearWater", at = @At("RETURN"), cancellable = true)
    private static void hearthharvest$keepHydratedNearActiveSprinkler(
        LevelReader level,
        BlockPos pos,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (cir.getReturnValue() || HearthBlocks.COPPER_SPRINKLER == null) {
            return;
        }
        int radius = HearthConfigLoader.current().farming().sprinklerRadius();
        for (BlockPos scan : BlockPos.betweenClosed(
            pos.getX() - radius,
            pos.getY() - 1,
            pos.getZ() - radius,
            pos.getX() + radius,
            pos.getY() + 1,
            pos.getZ() + radius
        )) {
            BlockState candidate = level.getBlockState(scan);
            if (candidate.is(HearthBlocks.COPPER_SPRINKLER) && candidate.getValue(CopperSprinklerBlock.ACTIVE)) {
                cir.setReturnValue(true);
                return;
            }
        }
    }
}

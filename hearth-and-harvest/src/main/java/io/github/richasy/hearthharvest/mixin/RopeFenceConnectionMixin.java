package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps regular wooden fences visually separate from Rope Fences and Rope Fence Gates. */
@Mixin(FenceBlock.class)
public abstract class RopeFenceConnectionMixin {
    @Inject(method = "connectsTo", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$denyRopeFenceGateConnection(
        BlockState state,
        boolean isSideSolid,
        Direction direction,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (HearthBlocks.ROPE_FENCE_GATE != null && state.is(HearthBlocks.ROPE_FENCE_GATE)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isSameFence", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$denyRopeFenceConnection(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (HearthBlocks.ROPE_FENCE != null && state.is(HearthBlocks.ROPE_FENCE)) {
            cir.setReturnValue(false);
        }
    }
}

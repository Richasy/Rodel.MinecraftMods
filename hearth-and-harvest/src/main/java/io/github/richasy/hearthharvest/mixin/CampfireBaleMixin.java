package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Treats Straw Bales and Rice Bales (via tag) as campfire signal smoke boosters alongside Hay Bales. */
@Mixin(CampfireBlock.class)
public abstract class CampfireBaleMixin {
    @Inject(method = "isSmokeSource", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$allowModBalesAsSmokeSource(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (state.is(HearthTags.Blocks.CAMPFIRE_SIGNAL_SMOKE)) {
            cir.setReturnValue(true);
        }
    }
}

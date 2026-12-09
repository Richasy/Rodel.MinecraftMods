package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.content.agriculture.RichSoilFarmlandBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ensures entity trampling never converts Rich Soil Farmland back into dirt or Rich Soil. */
@Mixin(FarmlandBlock.class)
public abstract class KeepRichSoilUntrampledMixin {
    @Inject(method = "turnToBaseBlock", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$preventRichSoilTrampling(
        @Nullable Entity entity,
        BlockState state,
        Level level,
        BlockPos pos,
        CallbackInfo ci
    ) {
        if (state.getBlock() instanceof RichSoilFarmlandBlock && entity != null) {
            ci.cancel();
        }
    }
}

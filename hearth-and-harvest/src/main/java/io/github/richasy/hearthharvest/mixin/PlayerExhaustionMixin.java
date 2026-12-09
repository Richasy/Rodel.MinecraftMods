package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses activity exhaustion and allows eating while full
 * when the player holds the Nourishment status effect.
 */
@Mixin(Player.class)
public abstract class PlayerExhaustionMixin {
    @Inject(method = "causeFoodExhaustion", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$suppressExhaustionWhenNourished(float exhaustion, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (HearthEffects.NOURISHMENT != null && self.hasEffect(HearthEffects.NOURISHMENT)) {
            ci.cancel();
        }
    }

    @Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$allowEatWhenNourished(boolean ignoreHunger, CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (HearthEffects.NOURISHMENT != null && self.hasEffect(HearthEffects.NOURISHMENT)) {
            cir.setReturnValue(true);
        }
    }
}

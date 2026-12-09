package dev.richasy.terravista.acceptance.mixin;

import dev.richasy.terravista.acceptance.BackgroundAcceptanceClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class AcceptanceRenderMixin {
    @Inject(method = "renderFrame", at = @At("TAIL"))
    private void terravista$afterRender(boolean renderLevel, CallbackInfo callback) {
        BackgroundAcceptanceClient.afterRender((Minecraft) (Object) this);
    }
}

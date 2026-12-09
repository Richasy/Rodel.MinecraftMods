package dev.richasy.terravista.acceptance.mixin;

import dev.richasy.terravista.acceptance.BackgroundAcceptanceClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class AcceptanceCameraMixin {
    @Inject(method = "extractCamera", at = @At("HEAD"))
    private void terravista$stabilizeCamera(DeltaTracker deltaTracker, float partialTick, CallbackInfo callback) {
        BackgroundAcceptanceClient.beforeCamera(Minecraft.getInstance());
    }
}

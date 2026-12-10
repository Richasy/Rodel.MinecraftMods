package io.github.richasy.rodel.buildsim.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.buildsim.client.BuildSimMouseLock;
import io.github.richasy.rodel.buildsim.client.RodelBuildSimScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes grabbed relative mouse motion directly into BuildSim's Crosshair Precision Aim camera
 * while {@link RodelBuildSimScreen} is active, keeping the player's body orientation untouched.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin implements BuildSimMouseLock {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private double xpos;

    @Shadow
    private double ypos;

    @Shadow
    private boolean ignoreFirstMove;

    @Shadow
    private boolean mouseGrabbed;

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Unique
    @Override
    public boolean rodelBuildSim$grabMouseKeepingScreen() {
        if (!this.minecraft.isWindowActive()) {
            return false;
        }
        if (this.mouseGrabbed) {
            return true;
        }
        this.mouseGrabbed = true;
        this.xpos = this.minecraft.getWindow().getScreenWidth() / 2.0;
        this.ypos = this.minecraft.getWindow().getScreenHeight() / 2.0;
        InputConstants.grabMouse(this.minecraft.getWindow(), this.xpos, this.ypos);
        this.ignoreFirstMove = true;
        this.accumulatedDX = 0.0;
        this.accumulatedDY = 0.0;
        return true;
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void rodelBuildSim$routeCrosshairLook(double dt, CallbackInfo ci) {
        if (RodelBuildSimScreen.consumeCrosshairLook(this.minecraft, this.accumulatedDX, this.accumulatedDY)) {
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
            ci.cancel();
        }
    }
}

package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.hud.RodelHudBatch1Controller;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts Minecraft 26.3's post-screen {@link Hud#extractSavingIndicator} pass (which executes
 * inside {@code Gui.extractRenderState} outside {@code VanillaHudElements}) to render Rodel's
 * frosted architectural autosave indicator pill.
 */
@Mixin(Hud.class)
public abstract class HudSavingIndicatorMixin {
    @Inject(method = "extractSavingIndicator", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractSavingIndicator(
        GuiGraphicsExtractor graphics,
        DeltaTracker deltaTracker,
        CallbackInfo ci
    ) {
        if (RodelHudBatch1Controller.get().renderSavingIndicator(graphics, deltaTracker)) {
            ci.cancel();
        }
    }
}

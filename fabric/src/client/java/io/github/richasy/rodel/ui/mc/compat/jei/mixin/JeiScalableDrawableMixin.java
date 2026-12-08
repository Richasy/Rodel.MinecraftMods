package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiThemeRenderer;
import mezz.jei.common.gui.elements.ScalableDrawable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes JEI's 9-slice {@link ScalableDrawable} panels, cards, buttons, tabs, popovers, and
 * scrollbars through Rodel's RenderPearl frosted-glass &amp; SDF surface engine.
 */
@Mixin(value = ScalableDrawable.class, remap = false)
public abstract class JeiScalableDrawableMixin {
    @Shadow
    @Final
    private Identifier spriteId;

    @Inject(
        method = "draw(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void rodelUi$drawRodelSurface(
        GuiGraphicsExtractor guiGraphics,
        int x,
        int y,
        int width,
        int height,
        CallbackInfo ci
    ) {
        if (RodelJeiBridge.isOverhaulActive()
            && RodelJeiThemeRenderer.drawScalableSprite(guiGraphics, this.spriteId, x, y, width, height)
        ) {
            ci.cancel();
        }
    }
}

package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiThemeRenderer;
import mezz.jei.common.gui.elements.DrawableSprite;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

/**
 * Routes JEI's {@link DrawableSprite} slots, recipe tabs, progress arrows, flames, brewing
 * conduits, and button icons through Rodel's SDF geometry and Fluent System Icons renderer.
 */
@Mixin(value = DrawableSprite.class, remap = false)
public abstract class JeiDrawableSpriteMixin {
    @Shadow
    @Final
    private Supplier<TextureAtlasSprite> spriteSupplier;

    @Shadow
    protected abstract int getWidth(TextureAtlasSprite sprite);

    @Shadow
    protected abstract int getHeight(TextureAtlasSprite sprite);

    @Inject(
        method = "draw(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIII)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void rodelUi$drawRodelSprite(
        GuiGraphicsExtractor guiGraphics,
        int x,
        int y,
        int maskTop,
        int maskBottom,
        int maskLeft,
        int maskRight,
        CallbackInfo ci
    ) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        TextureAtlasSprite sprite = this.spriteSupplier.get();
        if (sprite == null || sprite.contents() == null) {
            return;
        }
        Identifier id = sprite.contents().name();
        int w = this.getWidth(sprite);
        int h = this.getHeight(sprite);
        if (RodelJeiThemeRenderer.drawStaticSprite(
            guiGraphics,
            id,
            x,
            y,
            w,
            h,
            maskTop,
            maskBottom,
            maskLeft,
            maskRight
        )) {
            ci.cancel();
        }
    }
}

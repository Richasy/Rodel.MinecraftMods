package io.github.richasy.rodel.ui.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.FontAtlasSampling;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

@Mixin(GlyphStitcher.class)
public abstract class GlyphStitcherMixin {
    @Shadow
    @Final
    private Identifier texturePrefix;

    @WrapOperation(method = "stitch", at = @At(value = "NEW", target = "net/minecraft/client/gui/font/FontTexture"))
    private FontTexture rodelUi$linearFontAtlas(
        Supplier<String> label,
        GlyphRenderTypes types,
        boolean colored,
        Operation<FontTexture> original
    ) {
        FontTexture texture = original.call(label, types, colored);
        if (!colored
            && RodelPipelines.NAMESPACE.equals(texturePrefix.getNamespace())
            && RodelUiConfig.get().fontSmoothing()) {
            ((FontAtlasSampling) texture).rodelUi$useLinearSampling();
        }
        return texture;
    }
}

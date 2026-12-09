package io.github.richasy.rodel.ui.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.SamplerCache;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FontTexture.class)
public abstract class FontAtlasSamplingMixin {
    @Shadow
    @Final
    private Identifier textureId;

    @Shadow
    @Final
    private boolean colored;

    @WrapOperation(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;"
        )
    )
    private GpuSampler rodelUi$useLinearSampling(
        SamplerCache cache,
        FilterMode filterMode,
        Operation<GpuSampler> original
    ) {
        if (!colored
            && textureId != null
            && RodelPipelines.NAMESPACE.equals(textureId.getNamespace())
            && RodelUiConfig.get().fontSmoothing()) {
            return original.call(cache, FilterMode.LINEAR);
        }
        return original.call(cache, filterMode);
    }
}

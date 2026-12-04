package io.github.richasy.seemore.fabric.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanFeatureSets;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(VulkanFeatureSets.class)
public abstract class VulkanFeatureSetsMixin {
    @Inject(method = "optionalFeatureSets", at = @At("RETURN"), cancellable = true)
    private static void seemore$appendOptionalFeatureSets(CallbackInfoReturnable<Set<FeatureSet>> cir) {
        Set<FeatureSet> merged = new ObjectOpenHashSet<>(cir.getReturnValue());
        merged.addAll(SeeMoreVulkanFeatureSets.ALL_OPTIONAL);
        cir.setReturnValue(merged);
    }
}

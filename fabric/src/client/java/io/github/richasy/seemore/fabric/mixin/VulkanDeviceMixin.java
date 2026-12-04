package io.github.richasy.seemore.fabric.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Releases SeeMore's Vulkan resources strictly before RenderPearl destroys the shared {@code VkDevice}.
 */
@Mixin(VulkanDevice.class)
public abstract class VulkanDeviceMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void seemore$onDeviceClose(CallbackInfo ci) {
        SeeMoreVulkanBridge.shutdown();
    }
}

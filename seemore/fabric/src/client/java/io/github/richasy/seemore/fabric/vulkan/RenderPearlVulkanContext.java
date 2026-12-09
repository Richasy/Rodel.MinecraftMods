package io.github.richasy.seemore.fabric.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import io.github.richasy.seemore.vulkan.VulkanCapabilities;
import io.github.richasy.seemore.vulkan.VulkanContext;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkQueue;

/**
 * Concrete {@link VulkanContext} backed directly by Minecraft 26.3's native RenderPearl {@link VulkanDevice}.
 */
public final class RenderPearlVulkanContext implements VulkanContext {
    private final VulkanDevice vulkanDevice;
    private final VulkanCapabilities capabilities;

    public RenderPearlVulkanContext(VulkanDevice vulkanDevice, VulkanCapabilities capabilities) {
        this.vulkanDevice = vulkanDevice;
        this.capabilities = capabilities;
    }

    @Override
    public VkInstance instance() {
        return vulkanDevice.instance().vkInstance();
    }

    @Override
    public VkPhysicalDevice physicalDevice() {
        return vulkanDevice.vkDevice().getPhysicalDevice();
    }

    @Override
    public VkDevice device() {
        return vulkanDevice.vkDevice();
    }

    @Override
    public VulkanCapabilities capabilities() {
        return capabilities;
    }

    @Override
    public VkQueue graphicsQueue() {
        return vulkanDevice.graphicsQueue().vkQueue();
    }

    @Override
    public VkQueue computeQueue() {
        return vulkanDevice.computeQueue().vkQueue();
    }

    @Override
    public VkQueue transferQueue() {
        return vulkanDevice.transferQueue().vkQueue();
    }

    @Override
    public VkCommandBuffer beginTransientGraphicsCommandBuffer() {
        return encoder().allocateAndBeginTransientCommandBuffer();
    }

    @Override
    public void enqueueGraphicsCommandBuffer(VkCommandBuffer commandBuffer) {
        encoder().execute(commandBuffer);
    }

    @Override
    public void deferDestroy(Runnable destroyAction) {
        encoder().queueForDestroy(destroyAction::run);
    }

    private VulkanCommandEncoder encoder() {
        return vulkanDevice.createCommandEncoder();
    }
}

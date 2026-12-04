package io.github.richasy.seemore.vulkan;

import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkQueue;

/**
 * Host-agnostic pure Vulkan interop contract implemented by the Minecraft 26.3 RenderPearl adapter.
 */
public interface VulkanContext {
    VkInstance instance();

    VkPhysicalDevice physicalDevice();

    VkDevice device();

    VulkanCapabilities capabilities();

    VkQueue graphicsQueue();

    VkQueue computeQueue();

    VkQueue transferQueue();

    /**
     * Allocates and begins a one-time primary {@link VkCommandBuffer} from the host's active frame pool.
     */
    VkCommandBuffer beginTransientGraphicsCommandBuffer();

    /**
     * Submits a completed {@link VkCommandBuffer} into the host's active graphics queue submission stream.
     */
    void enqueueGraphicsCommandBuffer(VkCommandBuffer commandBuffer);

    /**
     * Schedules a cleanup callback to execute once all in-flight GPU submissions referencing it have retired.
     */
    void deferDestroy(Runnable destroyAction);
}

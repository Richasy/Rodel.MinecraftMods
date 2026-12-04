package io.github.richasy.seemore.vulkan;

/**
 * Snapshot of probed Vulkan physical/logical device capabilities available to SeeMore.
 */
public record VulkanCapabilities(
        String deviceName,
        int vendorId,
        int apiVersionMajor,
        int apiVersionMinor,
        int apiVersionPatch,
        int graphicsQueueFamily,
        int computeQueueFamily,
        int transferQueueFamily,
        float timestampPeriodNs,
        long maxDrawIndirectCount,
        boolean multiDrawIndirect,
        boolean drawIndirectCount,
        boolean samplerFilterMinmax,
        boolean shaderInt64,
        boolean meshShaderExt,
        boolean calibratedTimestamps) {

    public boolean hasDedicatedComputeQueue() {
        return computeQueueFamily >= 0 && computeQueueFamily != graphicsQueueFamily;
    }

    public boolean hasDedicatedTransferQueue() {
        return transferQueueFamily >= 0
                && transferQueueFamily != graphicsQueueFamily
                && transferQueueFamily != computeQueueFamily;
    }

    public String apiVersionString() {
        return apiVersionMajor + "." + apiVersionMinor + "." + apiVersionPatch;
    }
}

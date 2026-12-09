package io.github.richasy.seemore.vulkan;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.lwjgl.util.vma.VmaVulkanFunctions;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkMemoryBarrier2;
import org.lwjgl.vulkan.VkQueryPoolCreateInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.LongBuffer;

/**
 * Minimal pure-Vulkan lifecycle smoke harness proving dedicated VMA allocation, raw command buffer
 * recording with {@code VK_KHR_synchronization2} barriers, GPU timestamp queries, and zero-leak
 * shutdown inside Minecraft 26.3's RenderPearl Vulkan 1.2 device.
 */
public final class VulkanSmokeHarness implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-Vulkan");
    private static final long TEST_BUFFER_BYTES = 4096L;

    private final VulkanContext context;
    private final long vmaAllocator;
    private final long stagingBuffer;
    private final long stagingAllocation;
    private final long deviceBuffer;
    private final long deviceAllocation;
    private final long timestampQueryPool;
    private boolean closed;
    private int executedSubmissions;

    public VulkanSmokeHarness(VulkanContext context) {
        this.context = context;
        this.vmaAllocator = createDedicatedVma(context);
        try {
            BufferAlloc staging = createBuffer(
                    vmaAllocator,
                    TEST_BUFFER_BYTES,
                    VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT,
                    Vma.VMA_MEMORY_USAGE_AUTO_PREFER_HOST,
                    Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT);
            this.stagingBuffer = staging.buffer;
            this.stagingAllocation = staging.allocation;

            BufferAlloc deviceLocal = createBuffer(
                    vmaAllocator,
                    TEST_BUFFER_BYTES,
                    VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT | VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT,
                    Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE,
                    0);
            this.deviceBuffer = deviceLocal.buffer;
            this.deviceAllocation = deviceLocal.allocation;

            this.timestampQueryPool = createTimestampQueryPool(context.device());
        } catch (RuntimeException ex) {
            close();
            throw ex;
        }
        LOGGER.info(
                "Initialized SeeMore dedicated VMA allocator and Vulkan smoke resources on {} (Vulkan {})",
                context.capabilities().deviceName(),
                context.capabilities().apiVersionString());
    }

    /**
     * Records and enqueues a validation-clean buffer copy + Sync2 barrier + timestamp pair into
     * RenderPearl's active command submission stream.
     */
    public void recordAndEnqueueSmokeCopy() {
        if (closed) {
            throw new IllegalStateException("VulkanSmokeHarness is already closed");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer mappedPtr = stack.mallocPointer(1);
            checkVk(Vma.vmaMapMemory(vmaAllocator, stagingAllocation, mappedPtr), "vmaMapMemory");
            long addr = mappedPtr.get(0);
            MemoryUtil.memPutLong(addr, 0x5345_454D_4F52_4501L);
            MemoryUtil.memPutLong(addr + 8L, executedSubmissions + 1L);
            Vma.vmaFlushAllocation(vmaAllocator, stagingAllocation, 0L, 64L);
            Vma.vmaUnmapMemory(vmaAllocator, stagingAllocation);

            VkCommandBuffer cmd = context.beginTransientGraphicsCommandBuffer();
            VK10.vkCmdResetQueryPool(cmd, timestampQueryPool, 0, 2);
            VK10.vkCmdWriteTimestamp(cmd, VK10.VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, timestampQueryPool, 0);

            VkBufferCopy.Buffer copy = VkBufferCopy.calloc(1, stack)
                    .srcOffset(0L)
                    .dstOffset(0L)
                    .size(TEST_BUFFER_BYTES);
            VK10.vkCmdCopyBuffer(cmd, stagingBuffer, deviceBuffer, copy);

            VkMemoryBarrier2.Buffer barrier = VkMemoryBarrier2.calloc(1, stack)
                    .sType$Default()
                    .srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_COPY_BIT_KHR)
                    .srcAccessMask(KHRSynchronization2.VK_ACCESS_2_TRANSFER_WRITE_BIT_KHR)
                    .dstStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR)
                    .dstAccessMask(
                            KHRSynchronization2.VK_ACCESS_2_MEMORY_READ_BIT_KHR
                                    | KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR);
            VkDependencyInfo depInfo = VkDependencyInfo.calloc(stack)
                    .sType$Default()
                    .pMemoryBarriers(barrier);
            KHRSynchronization2.vkCmdPipelineBarrier2KHR(cmd, depInfo);

            VK10.vkCmdWriteTimestamp(cmd, VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, timestampQueryPool, 1);
            checkVk(VK10.vkEndCommandBuffer(cmd), "vkEndCommandBuffer");
            context.enqueueGraphicsCommandBuffer(cmd);
            executedSubmissions++;
        }
    }

    public int executedSubmissions() {
        return executedSubmissions;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        VkDevice vkDevice = context.device();
        VK10.vkDeviceWaitIdle(vkDevice);
        if (timestampQueryPool != VK10.VK_NULL_HANDLE) {
            VK10.vkDestroyQueryPool(vkDevice, timestampQueryPool, null);
        }
        if (deviceBuffer != VK10.VK_NULL_HANDLE && deviceAllocation != MemoryUtil.NULL) {
            Vma.vmaDestroyBuffer(vmaAllocator, deviceBuffer, deviceAllocation);
        }
        if (stagingBuffer != VK10.VK_NULL_HANDLE && stagingAllocation != MemoryUtil.NULL) {
            Vma.vmaDestroyBuffer(vmaAllocator, stagingBuffer, stagingAllocation);
        }
        if (vmaAllocator != MemoryUtil.NULL) {
            Vma.vmaDestroyAllocator(vmaAllocator);
        }
        LOGGER.info("Cleanly released SeeMore Vulkan smoke resources ({} submissions executed)", executedSubmissions);
    }

    private static long createDedicatedVma(VulkanContext context) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VmaVulkanFunctions functions = VmaVulkanFunctions.calloc(stack)
                    .set(context.instance(), context.device());
            VmaAllocatorCreateInfo createInfo = VmaAllocatorCreateInfo.calloc(stack)
                    .vulkanApiVersion(VK12.VK_API_VERSION_1_2)
                    .instance(context.instance())
                    .physicalDevice(context.physicalDevice())
                    .device(context.device())
                    .pVulkanFunctions(functions);
            PointerBuffer outAllocator = stack.callocPointer(1);
            checkVk(Vma.vmaCreateAllocator(createInfo, outAllocator), "vmaCreateAllocator");
            return outAllocator.get(0);
        }
    }

    private static BufferAlloc createBuffer(long allocator, long size, int usage, int memUsage, int allocFlags) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(size)
                    .usage(usage)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack)
                    .usage(memUsage)
                    .flags(allocFlags);
            LongBuffer outBuffer = stack.callocLong(1);
            PointerBuffer outAlloc = stack.callocPointer(1);
            checkVk(
                    Vma.vmaCreateBuffer(allocator, bufferInfo, allocInfo, outBuffer, outAlloc, null),
                    "vmaCreateBuffer");
            return new BufferAlloc(outBuffer.get(0), outAlloc.get(0));
        }
    }

    private static long createTimestampQueryPool(VkDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkQueryPoolCreateInfo info = VkQueryPoolCreateInfo.calloc(stack)
                    .sType$Default()
                    .queryType(VK10.VK_QUERY_TYPE_TIMESTAMP)
                    .queryCount(2);
            LongBuffer outPool = stack.callocLong(1);
            checkVk(VK10.vkCreateQueryPool(device, info, null, outPool), "vkCreateQueryPool");
            return outPool.get(0);
        }
    }

    private static void checkVk(int result, String op) {
        if (result != VK10.VK_SUCCESS) {
            throw new IllegalStateException("Vulkan call failed: " + op + " returned " + result);
        }
    }

    private record BufferAlloc(long buffer, long allocation) {
    }
}

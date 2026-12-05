package io.github.richasy.seemore.vulkan.memory;

import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCreateInfo;

import java.nio.LongBuffer;

/**
 * Persistently mapped host-visible staging ring buffer segmented across {@code framesInFlight}
 * disjoint slices for zero-map, zero-stall GPU uploads.
 */
public final class StagingRingBuffer implements AutoCloseable {
    private final long vmaAllocator;
    private final long vkBuffer;
    private final long vmaAllocation;
    private final long baseMappedAddress;
    private final int framesInFlight;
    private final long sliceSizeBytes;

    private int activeSliceIndex;
    private long activeSliceCursor;
    private boolean closed;

    public StagingRingBuffer(long vmaAllocator, int framesInFlight, long sliceSizeBytes) {
        if (framesInFlight < 1 || sliceSizeBytes <= 0) {
            throw new IllegalArgumentException("Invalid staging ring configuration");
        }
        this.vmaAllocator = vmaAllocator;
        this.framesInFlight = framesInFlight;
        this.sliceSizeBytes = sliceSizeBytes;
        long totalBytes = sliceSizeBytes * framesInFlight;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(totalBytes)
                    .usage(VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT)
                    .sharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE);
            VmaAllocationCreateInfo allocInfo = VmaAllocationCreateInfo.calloc(stack)
                    .usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_HOST)
                    .flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT
                            | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT);
            LongBuffer outBuf = stack.callocLong(1);
            PointerBuffer outAlloc = stack.callocPointer(1);
            VmaAllocationInfo outInfo = VmaAllocationInfo.calloc(stack);
            int res = Vma.vmaCreateBuffer(vmaAllocator, bufferInfo, allocInfo, outBuf, outAlloc, outInfo);
            if (res != VK10.VK_SUCCESS) {
                throw new IllegalStateException("Failed to create staging ring buffer: VkResult=" + res);
            }
            this.vkBuffer = outBuf.get(0);
            this.vmaAllocation = outAlloc.get(0);
            this.baseMappedAddress = outInfo.pMappedData();
            if (this.baseMappedAddress == MemoryUtil.NULL) {
                Vma.vmaDestroyBuffer(vmaAllocator, vkBuffer, vmaAllocation);
                throw new IllegalStateException("StagingRingBuffer returned null persistent mapping");
            }
        }
    }

    public void beginFrame(long frameIndex) {
        this.activeSliceIndex = Math.floorMod(frameIndex, framesInFlight);
        this.activeSliceCursor = 0L;
    }

    /**
     * Allocates an aligned slice inside the current frame's ring partition, or returns {@code null}
     * if this frame's staging budget is full (backpressure defers remaining uploads to next frame).
     */
    public @Nullable Allocation allocate(long bytes, long alignment) {
        if (closed || bytes <= 0L) {
            return null;
        }
        long alignMask = Math.max(1L, alignment) - 1L;
        long alignedCursor = (activeSliceCursor + alignMask) & ~alignMask;
        if (alignedCursor + bytes > sliceSizeBytes) {
            return null;
        }
        long bufferOffset = activeSliceIndex * sliceSizeBytes + alignedCursor;
        long hostAddr = baseMappedAddress + bufferOffset;
        activeSliceCursor = alignedCursor + bytes;
        return new Allocation(vkBuffer, bufferOffset, hostAddr, bytes);
    }

    public void flushActiveSlice() {
        if (!closed && activeSliceCursor > 0L) {
            long sliceOffset = activeSliceIndex * sliceSizeBytes;
            Vma.vmaFlushAllocation(vmaAllocator, vmaAllocation, sliceOffset, activeSliceCursor);
        }
    }

    public long totalBytes() {
        return sliceSizeBytes * framesInFlight;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        Vma.vmaDestroyBuffer(vmaAllocator, vkBuffer, vmaAllocation);
    }

    public record Allocation(long vkBuffer, long bufferOffset, long hostAddress, long sizeBytes) {
    }
}

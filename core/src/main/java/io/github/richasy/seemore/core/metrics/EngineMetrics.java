package io.github.richasy.seemore.core.metrics;

/**
 * Immutable telemetry snapshot for runtime HUD overlays and automated Vulkan performance benchmarks.
 */
public record EngineMetrics(
        long frameIndex,
        double gpuPassMillis,
        double frameTimeP50Millis,
        double frameTimeP99Millis,
        int residentSections,
        int renderedSections,
        int frustumCulledSections,
        int hizCulledSections,
        long visibleQuads,
        long vramAllocatedBytes,
        long offHeapAllocatedBytes,
        int pendingIngestJobs,
        int pendingMeshJobs) {

    public static final EngineMetrics EMPTY = new EngineMetrics(
            0L, 0.0, 0.0, 0.0, 0, 0, 0, 0, 0L, 0L, 0L, 0, 0);
}

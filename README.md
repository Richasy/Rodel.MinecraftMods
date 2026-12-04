# SeeMore

**SeeMore** is a 100% pure-Vulkan distant voxel and Level-of-Detail (LOD) rendering engine for **Minecraft 26.3+ / Fabric / Java 25**.

Built natively on Minecraft 26.3's RenderPearl Vulkan 1.2 backend (with `VK_KHR_dynamic_rendering`, `VK_KHR_synchronization2`, `VK_KHR_push_descriptor`, `VK12.vkCmdDrawIndexedIndirectCount`, and optional `VK_EXT_mesh_shader`), SeeMore targets massive view distances (64 to 512+ chunks) with GPU-driven frustum and Reverse-Z Hi-Z occlusion culling, 8-byte packed greedy quads, off-heap zero-GC Java 25 FFM processing, and crash-safe region-sharded storage.

## Modules

- **`:core`**: Pure Java 25 voxel engine, 6-level 32x32x32 LOD hierarchy, off-heap FFM memory pools, greedy mesher, storage format, and metrics (zero Minecraft, Fabric, or LWJGL imports).
- **`:vulkan`**: Pure LWJGL 3.4.3 Vulkan / VMA / ShaderC GPU-driven renderer, SPIR-V shader compiler, persistent ring staging, GPU Arena allocator, Hi-Z pyramid, Compute culling, and MDI / optional Mesh Shader pipelines (zero Minecraft or Fabric imports).
- **`:fabric`**: Minecraft 26.3 Fabric mod integrating with RenderPearl's `VulkanDevice`, `VulkanCommandEncoder`, `LevelRenderer` Reverse-Z `D32_FLOAT` passes, chunk ingestion, and Vulkan Validation Client GameTests.

## Documentation

- [Community & Ecosystem Research](docs/RESEARCH.md)
- [System Architecture & Roadmap](docs/ARCHITECTURE.md)
- [Engineering Invariants & Agent Guide](AGENTS.md)

## Verification Commands

```powershell
# Offline quality, static analysis, unit tests, ArchUnit guardrails, and JAR packaging
.\gradlew.bat spotlessCheck :core:test :vulkan:test :fabric:test :fabric:jar

# Real Minecraft 26.3 Vulkan E2E verification with Khronos Validation Layers
.\gradlew.bat :fabric:runClientGameTest
```

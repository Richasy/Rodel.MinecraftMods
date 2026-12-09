# SeeMore

**SeeMore** is a 100% pure-Vulkan distant voxel and Level-of-Detail (LOD) rendering engine for **Minecraft 26.3+ / Fabric / Java 25**.

Built natively on Minecraft 26.3's RenderPearl Vulkan 1.2 backend (with `VK_KHR_dynamic_rendering`, `VK_KHR_synchronization2`, `VK_KHR_push_descriptor`, `VK12.vkCmdDrawIndexedIndirectCount`, and hardware `VK_EXT_mesh_shader`), SeeMore delivers massive view distances (16 to 512+ chunks across 6 LOD levels L0–L5) with GPU-driven frustum + Reverse-Z Hi-Z occlusion culling, 8-byte packed greedy quads, off-heap zero-GC Java 25 FFM processing, crash-safe Zstd/LZ4 region storage (`.smr`), read-only MC 26.3 Anvil `.mca` region fast-import, and Freecam-aware camera separation.

## Verified Live RTX 4090 Benchmarks (MC 26.3 Vulkan + Validation Layers)

All live tests run under `--graphicsBackend vulkan --vulkanValidation` on **NVIDIA GeForce RTX 4090 (Vulkan 1.4.341)** with **0 Khronos Vulkan Validation Errors and 0 resource leaks**:

| Metric | Observed Result |
| --- | --- |
| GPU LOD Pass Time (`VK_EXT_mesh_shader` + 10-mip Reverse-Z Hi-Z, ~32K quads) | **0.10 ms** |
| GPU LOD Pass Time (Universal Compute + `vkCmdDrawIndexedIndirectCount`, ~32K quads) | **0.11 ms** |
| GPU LOD Pass Time (Anvil-imported 718 sections / 76,367 visible quads) | **0.05 – 0.16 ms** |
| Reverse-Z Hi-Z Occlusion Culling (solid cliff wall A/B + underground caves) | **14–34 sections culled/frame** (zero popping) |
| Read-Only Anvil `.mca` Importer Throughput (391 Overworld chunks / 1,925 L0 sections) | **246 ms** (~1,590 chunks/sec) |
| Cross-Session Zstd `.smr` Hydration (311 L0–L5 sections on world rejoin at RD=3) | **< 100 ms**, >100x disk compression |
| Draw Calls Emitted per Frame | **2** (1 opaque + 1 translucent indirect call) |

## Client Commands (`/seemore`)

- `/seemore` or `/seemore stats`: Display active Vulkan path (`VK_EXT_mesh_shader` or `Universal Compute+MDI`), GPU pass latency, visible/culled/evicted sections, quad count, and VRAM/off-heap RAM telemetry.
- `/seemore toggle`: Toggle LOD rendering on/off and persist to `config/seemore.properties`.
- `/seemore distance <16..512>`: Set LOD render distance in chunks (up to 512 chunks / 8,192 blocks).
- `/seemore hiz <on|off>`: Toggle previous-frame unified Reverse-Z Hi-Z occlusion culling.
- `/seemore meshshader <on|off>`: Toggle hardware `VK_EXT_mesh_shader` acceleration vs Universal Compute+MDI.
- `/seemore import [radiusChunks]`: Run a read-only background Anvil `.mca` import around the active camera (Freecam-friendly) in singleplayer worlds.
- `/seemore flush`: Immediately flush dirty L0–L5 sections to Zstd `.smr` storage.

## Modules

- **`:core`**: Pure Java 25 voxel engine, 6-level 32x32x32 LOD hierarchy (L0–L5), off-heap FFM memory pools, 6-direction greedy mesher, Zstd/LZ4 + CRC32C `.smr` region storage, and metrics (zero Minecraft, Fabric, or LWJGL imports).
- **`:vulkan`**: Pure LWJGL 3.4.3 Vulkan / VMA / ShaderC GPU-driven renderer, SPIR-V 1.5 shader compiler, persistent ring staging, TLSF-style GPU Arena allocator with distance-aware VRAM eviction, 10-mip Reverse-Z Hi-Z pyramid, Compute culling, and MDI + `VK_EXT_mesh_shader` pipelines (zero Minecraft or Fabric imports).
- **`:fabric`**: Minecraft 26.3 Fabric mod integrating with RenderPearl's `VulkanDevice`, `VulkanCommandEncoder`, `LevelRenderer` Reverse-Z `D32_FLOAT` passes, live chunk/edit ingestion, read-only MC 26.3 Anvil `.mca` importer, `/seemore` client commands, F3 telemetry, and Vulkan Validation Client GameTests.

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

# SeeMore — Community & Ecosystem Technical Research

> **Date**: 2026-12-05
> **Target Platform**: Minecraft 26.3 (official unobfuscated) + Fabric Loader 0.19.5 + Fabric API 0.162.0+26.3 + Java 25
> **Graphics Baseline**: 100% Pure Vulkan (Minecraft 26.3 native RenderPearl Vulkan backend + LWJGL 3.4.3 Vulkan / VMA / ShaderC)

This document synthesizes primary-source findings from existing Minecraft distant-terrain, high-throughput chunk, and Vulkan rendering projects, together with a direct bytecode inspection of Minecraft 26.3's native RenderPearl Vulkan engine and its real 26.3 mod ecosystem (Sodium 0.9.2, Iris 1.11.7, Distant Horizons 3.3.4, Voxy 0.2.20-beta, and TerraVista 0.2.0).

---

## 1. Executive Summary of the Landscape

Across Minecraft 26.3's newly introduced native Vulkan backend (RenderPearl), **no existing LOD engine delivers true GPU-driven Vulkan rendering**:

| Project | Target API on MC 26.3 | Data Model | Persistent Storage | GPU Culling & Draw Path | Fundamental Limitation on MC 26.3 |
| --- | --- | --- | --- | --- | --- |
| **Voxy** (0.2.20-beta) | **OpenGL 4.6 only** (forces OpenGL fallback; rejects Vulkan) | 5-level (L0–L4) 32x32x32 `WorldSection` octree/MIP pyramid; 64-bit `Mapper` voxel IDs | RocksDB (`world_sections` / `id_mappings`), optional LMDB + Zstd | GPU `HierarchicalOcclusionTraverser` + `HiZBuffer2` + `glMultiDrawElementsIndirectCountARB` / optional `GL_NV_mesh_shader` | Hard-locked to OpenGL 4.6 DSA + ARB/NV extensions; explicitly disables MC 26.3 Vulkan (`voxy$forceOpenglDevice`); Windows RocksDB `.sst` file lock issues; GL global state leakage (e.g., `GL_PARAMETER_BUFFER` bug #765) |
| **Distant Horizons** (3.3.4-26.3) | OpenGL & Vulkan via **Blaze3D / RenderPearl** abstraction | `FullDataSourceV2` column/section hierarchy + `LodQuadTree` | SQLite (`sqlite-jdbc`) + LZ4 / Zstd / LZMA2 | CPU-driven per-section `RenderPass` draws (`BlazeDhTerrainRenderer`) + multi-pass post-processing (fog/SSAO/fade/sharpen/apply) | Portable to Vulkan, but bound by high-level RenderPearl `RenderPass` draw loops: no Vulkan Compute culling, no GPU Hi-Z, no `vkCmdDrawIndexedIndirectCount`, no mesh shaders; SQLite single-writer contention & higher JVM GC pressure |
| **Nvidium** | OpenGL + NVIDIA-only (`GL_NV_mesh_shader`) | Sodium `RenderRegion` + ultra-compact packed quads | Transient GPU arena (no LOD storage) | Task + Mesh shader frustum/chunklet culling on NVIDIA GTX 16xx+ | Vendor-locked to NVIDIA OpenGL; no multi-level LOD downsampling or persistent world cache; depends on Sodium GL backend |
| **Bobby / Farsight** | Vanilla / Sodium chunk renderer | Full vanilla chunk sections cached locally (Bobby: `.bobby` Anvil regions; Farsight: in-memory retention) | Bobby: Anvil region files; Farsight: none | Standard vanilla/Sodium chunk rendering | No geometric/voxel LOD simplification; VRAM, meshing CPU, and draw complexity grow quadratically with view distance (impractical past ~32–48 chunks) |
| **VulkanMod** | Custom Vulkan renderer replacing Blaze3D (pre-26.3 era) | Compressed 16-byte terrain vertices, `AreaBuffer` sub-allocation, face-grouped `DrawBuffers` | N/A (near terrain) | Indirect draw + CPU frustum/face culling + deferred frame-in-flight `MemoryManager` | Replaces Mojang's renderer wholesale; incompatible with MC 26.3's native RenderPearl architecture and mods built on it |
| **SeeMore (Target)** | **100% Native Vulkan on MC 26.3 RenderPearl** | 6-level (L0–L5) 32x32x32 voxel MIP pyramid + 64-bit packed voxel atoms in off-heap FFM memory | Region-sharded custom binary container + Zstd/LZ4 + CRC32C + atomic WAL recovery | Compute Frustum + Reverse-Z Hi-Z Occlusion + `vkCmdDrawIndexedIndirectCount` + optional `VK_EXT_mesh_shader` | Pure Vulkan only (no OpenGL fallback), unlocking zero-compromise GPU-driven architecture directly on MC 26.3 |

---

## 2. Project-by-Project Deep Analysis

### 2.1 Voxy (`MCRcortex/voxy`, inspected through `dev` branch & `0.2.20-beta`)

**What Voxy Gets Right:**
- **Hierarchical 32x32x32 Voxel Sections (`WorldSection` / `WorldEngine`)**: Instead of per-chunk columns, Voxy stores 3D sections of `32x32x32` voxels across mip levels `0..4` (each parent level covers `2x2x2` child sections, spanning up to `512^3` blocks per L4 section). This matches 3D spatial locality for high-verticality worlds (mountains, caves, floating islands, TerraVista ridges) far better than 2D heightmap/column stacks.
- **Incremental Bottom-Up MIP Propagation (`WorldUpdater`)**: When a vanilla chunk updates, `WorldUpdater.insertUpdate` writes the L0 section and propagates changes upward through parent mip levels `1..4`, stopping early whenever an upper-level voxel aggregation produces no change. Dirty sections are flagged independently for re-meshing.
- **GPU-Driven Hierarchical Traversal + Hi-Z Culling**: Voxy's `HierarchicalOcclusionTraverser` and `screenspace.glsl` project section bounding boxes into screen space, evaluate screen-space size (`shouldDecend()` comparing `_screenSize > minSSS`) to choose LOD descent depth on the GPU, and test conservative screen-space bounds against a hierarchical depth pyramid (`HiZBuffer2` / `hiz/blit.fsh`).
- **Compact Bit-Packed Quads + MDI / Mesh Shader Execution**: `MDICSectionRenderer` emits indirect draw commands executed via `glMultiDrawElementsIndirectCountARB`, while NVIDIA RTX setups can run a mesh shader backend.
- **Persistent KV Storage**: Uses RocksDB (`world_sections` and `id_mappings` column families, verified via Voxy issues and `voxy-map/TECHNICAL.md`) with optional LMDB and Zstd compression to decouple storage latency from Minecraft's chunk thread.

**Voxy's Pain Points & OpenGL Bottlenecks (Opportunities for SeeMore):**
1. **Hard OpenGL 4.6 Lock-In**: On Minecraft 26.3, Voxy's mixin forces Minecraft back to OpenGL 3.3/4.6 (`Voxy does not presently support vulkan`), completely losing MC 26.3's native Vulkan performance, Reverse-Z RenderPearl integration, and modern driver threading.
2. **Implicit Global OpenGL State Leaks**: Issue #765 documents `MDICSectionRenderer` leaving `GL_PARAMETER_BUFFER_ARB` bound after indirect draws, breaking Flywheel's subsequent draws on AMD GPUs. Explicit Vulkan command buffers and pipeline/descriptor bindings eliminate global state contamination by construction.
3. **OpenGL Driver Memory & Sparse/Buffer Ceilings**: Voxy discussions (e.g., Issue #180) highlight driver-imposed OpenGL buffer/VRAM ceilings (~4 GiB artifacts / LOD flickering when arenas fragment or hit GL driver limits). Explicit VMA sub-allocation + chunked SSBO arenas in Vulkan give deterministic memory budgets and zero driver guesswork.
4. **Native RocksDB Operational Friction on Windows**: Community issues document RocksDB `.sst` file handles remaining locked by `java.exe` on world unload on Windows, high JNI binary bloat, and compaction write amplification spikes during rapid elytra flight. A lean Java 25 FFM + region-sharded indexed binary store with Zstd/LZ4 avoids JNI file-lock leaks and compaction storms while staying portable and crash-safe.

---

### 2.2 Distant Horizons (`Distant-Horizons-Team/Distant-Horizons`, inspected through `3.3.4-26.3`)

**What Distant Horizons Gets Right:**
- **FullDataSourceV2 & Multi-Detail Column Compression**: Stores vertical spans (slices of contiguous block+light+biome runs) across detail levels in a quadtree (`LodQuadTree`), compressing efficiently via LZ4 / Zstd / LZMA2.
- **Distant World Generation & Backpressure**: Unlike Voxy (which primarily ingests already-loaded chunks or world saves), DH integrates a background world-generation scheduler with explicit CPU-load budgets, thread-pool isolation, and I/O throttling so exploring unvisited terrain still fills the horizon.
- **Near-Far Blending & Overdraw Prevention**: DH popularized near-clip / overdraw prevention (`overdrawPreventionRadius`), per-pixel vanilla depth comparison, and dithered/smooth cross-fade (`dh_fade.fsh` / `vanilla_fade.fsh`) to hide the seam where vanilla chunks end and LOD terrain begins. Notably, `distant-horizons-vulkanmod` roadmap lessons confirm that **modifying the projection near-plane for clipping breaks depth-buffer compatibility**, whereas shader-side radial clip/dithered fade with an uncorrupted depth projection preserves exact depth compositing.
- **Multiplayer Incremental Sync**: DH 2.3/3.x introduced server-assisted "sync on load" (timestamp/hash negotiation) plus real-time incremental LOD streaming, eliminating the "void horizon until manually visited" problem on multiplayer servers.
- **Shader-Pack Compatibility Surface**: Iris maintains explicit DH compatibility hooks (`DHCompat`, `IrisLodRenderProgram`, `LodRendererEvents`) exposing separate DH terrain/water/depth targets and uniforms.

**Distant Horizons' Pain Points (Opportunities for SeeMore):**
1. **High-Level RenderPearl Bottleneck on MC 26.3**: In `3.3.4-26.3`, DH replaced its raw OpenGL backend with `com.seibel.distanthorizons.common.render.blaze.*` (`BlazeDhTerrainRenderer`, `BlazeDhFarFadeRenderer`, `BlazeDhFogRenderer`, `BlazeDhSsaoRenderer`, `BlazeDhSharpenRenderer`, `BlazeDhApplyRenderer`). While this achieves cross-backend compatibility on MC 26.3 Vulkan, it submits terrain via CPU-iterated RenderPearl `RenderPass` draws without GPU compute frustum/Hi-Z culling, without `vkCmdDrawIndexedIndirectCount`, and without persistent GPU memory arenas.
2. **SQLite Contention & Heap Churn**: `sqlite-jdbc` serializes concurrent writes, adds JNI/JDBC object allocation overhead, and suffers from WAL checkpoint stalls and database lock contention under rapid chunk ingestion.
3. **Multi-Pass Framebuffer Overhead & State Leaks**: DH's multi-pass apply/copy/fade/fog/SSAO/sharpen chain consumes significant memory bandwidth and has triggered real MC 26.3 Iris bugs (e.g., Iris Issue #3366: alpha-channel corruption in deferred/composite reflections while DH renders).
4. **2D Column vs. 3D Section Granularity**: Column-oriented quadtrees struggle with extreme overhangs, multi-layer caves/Nether roofs, and tall modded cliffs (like TerraVista), where 3D `32x32x32` voxel sections naturally isolate vertical detail and allow empty air/underground sections to be skipped completely.

---

### 2.3 Nvidium (`MCRcortex/nvidium`)

**Key Architectural Lessons:**
- **Direct GPU Region Arena & Sub-Allocation**: Nvidium intercepts Sodium's compiled chunk geometry (`MixinRenderRegionManager`) and streams compact quads into large persistent GPU arenas organized into spatial regions, avoiding per-chunk buffer binding overhead.
- **Aggressive Quad Bit-Packing**: Packing each axis-aligned voxel face into a single compact record (position within section, quad width/height, normal/face index, texture/material ID, biome/light data) rather than 4 full 28–32 byte vertices cuts VRAM and memory bandwidth by **4x–8x**.
- **Task + Mesh Shader Culling**: On NVIDIA GPUs supporting mesh shaders, task shaders perform frustum and visibility culling per section/cluster and emit meshlet workgroups directly without round-tripping through an intermediate vertex/index fetch stage. NVIDIA's own mesh-shader engineering guidance notes an important caveat: task-shader culling adds overhead if a draw only spawns a tiny number of meshlets; batching whole regions or using Compute + `vkCmdDrawIndexedIndirectCount` as the universal baseline avoids under-populated task-shader launches.

**How SeeMore Evolves This:**
- Adopt ultra-compact **8-byte (64-bit) axis-aligned packed quads** stored in a single persistent Vulkan SSBO Arena (zero vertex-input attribute overhead; vertex shader pulls quad `gl_VertexIndex >> 2` from SSBO using a single shared static index buffer or hardware `VK_EXT_mesh_shader`).
- Make **Vulkan Compute Frustum + Hi-Z Culling + `vkCmdDrawIndexedIndirectCount`** the universal high-speed baseline for **all** Vulkan GPUs (NVIDIA, AMD, Intel, Apple/MoltenVK), and add **`VK_EXT_mesh_shader`** (standard cross-vendor Khronos/EXT spec, not legacy NVIDIA-only `GL_NV_mesh_shader`) as an optional accelerator on RTX 20/30/40/50, RDNA2/3/4, and Intel Arc.

---

### 2.4 Bobby (`Johni0702/bobby`) & Farsight

**Key Architectural Lessons:**
- **Zero-Server-Mod Requirement for Multiplayer**: Both Bobby and Farsight prove that intercepting incoming client chunk packets (`ClientboundLevelChunkWithLightPacket` / `ClientChunkCache`) lets players immediately enjoy extended view distance on **any** vanilla or modded server without server-side installation.
- **Why Fake Vanilla Chunks Do Not Scale**: Rendering cached chunks as full Minecraft chunk meshes scales quadratically ($O(R^2)$) in full-detail triangles, block states, and lighting arrays; beyond 32–48 chunks, VRAM and CPU section builds collapse.
- **SeeMore Synthesis**: Ingest every client-loaded chunk (singleplayer or multiplayer) seamlessly into SeeMore's persistent per-world/per-server LOD store at L0, and optionally import existing singleplayer Anvil `.mca` region files directly in the background without ever loading full Minecraft chunks onto the server thread.

---

### 2.5 C2ME (`RelativityMC/C2ME-fabric`, including `dev/26.3.0`)

**Key Architectural Lessons:**
- **Eliminate Thread Ping-Pong**: C2ME's scheduler redesign scales vanilla overworld generation across dozens of CPU cores by removing centralized scheduler-thread bottlenecks and avoiding main-thread/worker-thread ping-pong handoffs.
- **Avoid Full Chunk Copies on Hot Paths**: C2ME's 26.3 optimizations specifically highlight eliminating full chunk copies during unload serialization to reduce allocation pressure and latency spikes.
- **SeeMore Synthesis**:
  - When ingesting a loaded `LevelChunk`, capture a lightweight zero-allocation snapshot (direct read of `PalettedContainer` bit-storage / palette array + light nibbles) into a pooled off-heap `MemorySegment` staging buffer in microseconds, then hand off asynchronously to sharded worker lanes.
  - Separate background execution into **strictly bounded, stage-isolated pools** (Ingestion, MIP Downsampling, Greedy Meshing, Storage Compression/I/O, Optional Distant Worldgen) with priority queues sorted by camera distance and view-frustum weight, plus dynamic backpressure throttling.

---

### 2.6 VulkanMod (`xCollateral/VulkanMod`)

**Key Architectural Lessons:**
- **Deferred Frame-in-Flight Resource Retirement**: VulkanMod's `MemoryManager` queues freed GPU buffers/allocations and reclaims them only after all frames-in-flight referencing them have completed on the GPU fence. (On MC 26.3, RenderPearl provides `VulkanCommandEncoder.queueForDestroy(Destroyable)` backed by a Vulkan 1.2 timeline semaphore.)
- **Face-Direction Bucketed Geometry & Backface Culling**: Grouping quads by their 6 cardinal face normals (`+X, -X, +Y, -Y, +Z, -Z`) inside each section allows skipping up to 3 of 6 face buckets per section purely from the sign of `(cameraPos - sectionBounds)`, cutting rasterized quad volume by ~40–50% before fragment shading even starts.
- **Persistent Staging Ring Buffers**: Staging geometry uploads through a persistently mapped host-visible ring buffer eliminates per-upload `vkMapMemory`/`vkUnmapMemory` and avoids pipeline stalls.

---

## 3. Ground-Truth Audit: Minecraft 26.3 Native Vulkan (RenderPearl) & Mod Ecosystem

All API facts below were directly verified via bytecode inspection (`javap`) of Minecraft `26.3` (`minecraft-clientOnly-*-26.3.jar` and `minecraft-common-*-26.3.jar`) and the local MC 26.3 mod JARs.

### 3.1 RenderPearl Vulkan Backend Architecture (`com.mojang.renderpearl.backend.vulkan`)

1. **Vulkan Instance & API Version**:
   - `VulkanInstance` initializes Vulkan with **`VK12.VK_API_VERSION_1_2`** (LWJGL `3.4.3`).
   - Implication: Must call Vulkan 1.2 core entry points (`VK12.vkCmdDrawIndexedIndirectCount`, `VK12.vkWaitSemaphores`) and KHR extension entry points (`KHRDynamicRendering.vkCmdBeginRenderingKHR`, `KHRSynchronization2.vkCmdPipelineBarrier2KHR`, `KHRPushDescriptor.vkCmdPushDescriptorSetKHR`), **not** `VK13.*` aliases.
   - Supports `--vulkanValidation` (`VK_LAYER_KHRONOS_validation`) and `ENABLE_VULKAN_RENDERDOC_CAPTURE=1`.

2. **Required & Optional Device FeatureSets (`VulkanFeatureSets`)**:
   - **Always enabled on every MC 26.3 Vulkan device (`REQUIRED_FEATURESET`)**:
     - Extensions: `VK_KHR_dynamic_rendering`, `VK_KHR_push_descriptor`, `VK_KHR_synchronization2`, `VK_EXT_vertex_attribute_divisor`, `VK_KHR_swapchain`.
     - Features: `multiDrawIndirect`, `drawIndirectFirstInstance`, `samplerAnisotropy`, `shaderDrawParameters` (`gl_DrawID`, `gl_BaseInstance`, `gl_BaseVertex`), `timelineSemaphore`, `hostQueryReset`, `synchronization2`, `dynamicRendering`, `vertexAttributeInstanceRateDivisor`.
   - **Automatically enabled if supported (`optionalFeatureSets()`)**:
     - `VK_EXT_multi_draw` (`multiDraw`), `VK_EXT_calibrated_timestamps`, `fillModeNonSolid` (wireframe), `VK_NV_device_diagnostic_checkpoints` / `VK_AMD_buffer_marker`.
   - **Clean Extension Hook for SeeMore**:
     - `VulkanBackend.createDevice` queries `VulkanFeatureSets.optionalFeatureSets()` and tests `isSupported(physicalDevice, extensions)` before creating the `VkDevice`.
     - A minimal Mixin on `VulkanFeatureSets.optionalFeatureSets()` safely registers SeeMore's optional `FeatureSet`s:
       - `drawIndirectCount` (Vulkan 1.2 core feature in `VK12_FEATURES_STRUCT`)
       - `samplerFilterMinmax` (Vulkan 1.2 core feature in `VK12_FEATURES_STRUCT`, hardware MIN reduction for Hi-Z)
       - `shaderInt64` (Vulkan 1.0 feature in `VK10_FEATURES_STRUCT`)
       - `VK_EXT_mesh_shader` (`taskShader` + `meshShader` in `VkPhysicalDeviceMeshShaderFeaturesEXT`, optional acceleration path)
     - Because they are registered as **optional**, GPUs lacking mesh shaders (or any individual optional feature) still boot seamlessly and use SeeMore's universal Compute + MDI path.

3. **Queues, Allocator, and Direct Command Injection**:
   - `VulkanDevice` exposes public accessors for:
     - `vkDevice()` (`VkDevice`), `instance()` (`VulkanInstance`), `vma()` (VMA allocator handle),
     - `graphicsQueue()`, **`computeQueue()`**, and **`transferQueue()`** (`VulkanQueue(VkQueue, int queueFamilyIndex)`).
   - **Critical VMA catch**: `VulkanBackend.createVma` creates Mojang's VMA allocator with `flags = 0` (no `VMA_ALLOCATOR_CREATE_BUFFER_DEVICE_ADDRESS_BIT`). SeeMore creates its own dedicated `VmaAllocator` on the shared `VkDevice` (destroyed cleanly before device shutdown) to get isolated VRAM statistics (`vmaGetHeapBudgets` / `vmaCalculateStatistics`) without interfering with Mojang's VMA pools.
   - **First-class raw `VkCommandBuffer` interop**:
     - `FrontendCommandEncoder.backend()` returns `VulkanCommandEncoder`.
     - `VulkanCommandEncoder.allocateAndBeginTransientCommandBuffer()` allocates and begins a one-time primary `VkCommandBuffer` from the current in-flight frame's `VulkanCommandPool`.
     - `VulkanCommandEncoder.execute(VkCommandBuffer)` ends any pending RenderPearl command buffer and enqueues SeeMore's `VkCommandBuffer` directly into the active `VulkanQueue.Submission`.
     - `VulkanCommandEncoder.waitSemaphore(sem, val, stage)` and `signalSemaphore(sem, val, stage)` allow zero-stall timeline-semaphore handoffs with async transfer/compute queues.
     - `VulkanCommandEncoder.queueForDestroy(Destroyable)` integrates with RenderPearl's `MAX_SUBMITS_IN_FLIGHT` `DestructionQueue` for deterministic, validation-clean deferred destruction.

4. **Critical RenderPearl Coordinate, Layout, & Depth Invariants**:
   - **Global Texture Layout = `VK_IMAGE_LAYOUT_GENERAL`**: `VulkanGpuTexture.<init>` transitions every RenderPearl texture from `UNDEFINED` directly to `VK_IMAGE_LAYOUT_GENERAL` on creation, and `VulkanCommandEncoder.createRenderPass` binds color and depth attachments in `VK_IMAGE_LAYOUT_GENERAL`. Any SeeMore pass reading/writing Minecraft's `MainTarget` textures MUST respect `VK_IMAGE_LAYOUT_GENERAL` (either operate in `GENERAL` or restore `GENERAL` before returning to RenderPearl).
   - **Reverse-Z 32-Bit Floating-Point Depth**:
     - `MainTarget` uses `GpuFormat.RGBA8_UNORM` color + **`GpuFormat.D32_FLOAT`** (`VK_FORMAT_D32_SFLOAT`) depth.
     - `LevelRenderer` clears depth to **`0.0`** (`dconst_0`).
     - `DepthStencilState.DEFAULT` uses **`CompareOp.GREATER_THAN_OR_EQUAL`** (`VK_COMPARE_OP_GREATER_OR_EQUAL`, `writeDepth = true`).
     - `Projection.getMatrix` constructs Reverse-Z perspective via `matrix.setPerspective(fovRad, aspect, zFar, zNear, true)` (swapping `zFar` and `zNear`).
     - **Massive architectural win for SeeMore**: Reverse-Z `D32_FLOAT` eliminates traditional long-distance Z-fighting out to tens of thousands of blocks. Hi-Z reduction becomes conservative **`MIN`** (farthest depth in a 2x2 quad), and occlusion tests check `aabbMaxClipZ < hizMinZ`.
   - **Viewport & Winding Convention**:
     - `VulkanRenderPass` uses positive viewport `(0, 0, width, height)` with **`frontFace = VK_FRONT_FACE_CLOCKWISE`** and `cullMode = VK_CULL_MODE_BACK_BIT`. Matching this convention in SeeMore's dynamic rendering pass ensures 1:1 pixel and UV alignment with `MainTarget` and its depth buffer.
   - **MC 26.3 FrameGraph & OIT (Order-Independent Transparency)**:
     - `LevelRenderer.renderLevel` builds a `FrameGraphBuilder` executing:
       1. Clear `main` (`color = fog/sky`, `depth = 0.0`)
       2. `addSkyPass` (sky dome, sun, moon, stars)
       3. `addMainPass`:
          - `executeSolid`: opaque + cutout terrain (`ChunkSectionLayerGroup.OPAQUE`) + solid entities/block entities into `main` color + `D32_FLOAT` depth
          - Either `executeClassicTransparency` (classic alpha pass) OR **`executeOit`** (MC 26.3's new Order-Independent Transparency pipeline with `depthBounds`, `oitTerrainWithWaterPatchDepth`, `oitCloudDepth`, transmittance + accumulate targets)
          - `executeOutline`, `executeSeeThrough`, `executeAlwaysOnTop`
       4. `PostChain` post-processing effects.
     - **Cleanest SeeMore Injection Point**: Immediately after `executeSolid` closes its solid `RenderPass` (and BEFORE `executeOit` / `executeClassicTransparency`). At this exact moment:
       - All vanilla/Sodium opaque terrain has already populated `MainTarget` color and `D32_FLOAT` depth (providing a 100% accurate near-terrain depth buffer to seed Hi-Z and reject occluded far LODs before rasterizing).
       - Neither vanilla translucent water nor OIT clouds/particles have been drawn yet, so SeeMore's opaque LOD pass writes behind vanilla terrain, SeeMore's translucent water LOD pass composites cleanly in depth order, and vanilla translucent water/clouds/weather/particles still render cleanly in front of far terrain.

### 3.2 Real MC 26.3 Mod Ecosystem Verification

- **Sodium `0.9.2+mc26.3`**:
  - Runs natively on MC 26.3 Vulkan via `VKDrawContext`, `VKIndirectContext` (backed by `MappableRingBuffer`), `VKMultiDrawContext`, and `GpuDeviceAccessor.sodium$getBackend()`.
  - Hooks `LevelRenderer` via `LevelRendererMixin` (`getRenderState` / `sodium$replace`), still executing inside `LevelRenderer.addMainPass`'s `executeSolid` and `executeOit`/`executeClassicTransparency` flow.
  - Implication: Hooking at the `LevelRenderer` pass boundary after `executeSolid` (and inspecting loaded chunk availability via `ClientChunkCache` + optional Sodium `RenderSectionManager` visibility callback) works identically with both Vanilla MC 26.3 and Sodium 0.9.2+.
- **Iris `1.11.7+mc26.3`**:
  - Inspected `IrisVKOnly`: on MC 26.3's Vulkan backend, Iris 1.11.7 currently enters a placeholder mode (`ShaderPackScreenPlaceholder`) because Iris's shader-pack compiler/runtime is still migrating from OpenGL to Vulkan/Vitrail.
  - Implication: SeeMore must design a clean, decoupled **`SeeMoreRenderHooks` / `LodPassTargetProvider` interface** (abstracting target color/depth views, fog/sky parameters, shadow/gbuffer extension hooks, and custom shader overrides) so when Iris Vulkan / Vitrail shader packs arrive, SeeMore integrates without rewriting its core culling or mesh pipelines, and never leaks blend/color-mask state (avoiding DH+Iris Issue #3366).
- **TerraVista `0.2.0-alpha.28+26.3`**:
  - Multi-biome, high-relief terrain generator with deep valleys, steep mountain strata, rivers/lakes, and custom biome climate coloration.
  - Implication: SeeMore must avoid hardcoded Overworld `[-64, 320]` assumptions; support arbitrary world min/max Y (e.g., `[-2048, +2048]` via signed section Y coordinates), preserve per-voxel biome IDs at all LOD levels so biome grass/foliage/water tints remain smooth across mountain slopes, and handle dense vertical terrain gradients cleanly in 3D `32x32x32` sections.

---

## 4. Key Takeaways Driving SeeMore's Architecture

1. **Be 100% Pure Vulkan from Day 1**: Leverage MC 26.3's RenderPearl Vulkan 1.2 + `VK_KHR_dynamic_rendering` + `VK_KHR_synchronization2` + `VulkanCommandEncoder.execute(VkCommandBuffer)` + dedicated compute/transfer queues directly. Zero OpenGL compatibility shims.
2. **Exploit MC 26.3's Reverse-Z `D32_FLOAT`**: Match RenderPearl's Reverse-Z depth, positive viewport, and clockwise front-face conventions; use Infinite Reverse-Z for LOD projection to achieve zero Z-fighting past 512+ chunks and conservative `MIN` Hi-Z occlusion culling seeded directly from near-terrain depth.
3. **3D `32x32x32` Hierarchical Voxel Pyramid (6 Levels: L0–L5)**: Combine Voxy's 3D spatial locality (ideal for TerraVista cliffs, caves, and floating structures) with 64-bit packed voxel atoms and zero-GC off-heap FFM (`MemorySegment`) buffers.
4. **8-Byte Packed Quads + 6-Direction Buckets + Dual GPU Execution Paths**: Combine Nvidium's extreme quad compression with VulkanMod's face-direction culling; drive everything through Compute Frustum + Reverse-Z Hi-Z + `vkCmdDrawIndexedIndirectCount` universally, plus an optional `VK_EXT_mesh_shader` accelerator on supported GPUs.
5. **Custom Region-Sharded Binary Store (No SQLite Locks, No RocksDB Windows File Locks)**: Use region-sharded (`16x16` section tiles per LOD level) indexed containers with Zstd/LZ4 compression, CRC32C checksums, and atomic write-ahead/replace semantics for tiny disk footprint, fast cold loads, and crash immunity.
6. **Clean Near/Far Seam & Ecosystem Boundaries**: Place SeeMore's render hook between `executeSolid` and `executeOit`/`executeClassicTransparency`, use radial + per-chunk mask overdraw prevention with smooth dithered fade (never distorting the depth projection), and keep clean adapter boundaries for Sodium 0.9+ and future Vulkan Iris/Vitrail shaders.

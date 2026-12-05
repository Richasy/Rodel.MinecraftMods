# SeeMore — System Architecture & Engineering Roadmap

> **Status**: Phase 0 + Phase 1 + Phase 2 Verified (Live MC 26.3 Vulkan 1.4.341 + Validation Layers Passing on RTX 4090 with 0 Errors & 0 Leaks)
> **Target Platform**: Minecraft 26.3+ / Fabric Loader 0.19.5 / Fabric API 0.162.0+26.3 / Java 25
> **Graphics Policy**: 100% Pure Vulkan (Zero OpenGL Fallback)

---

## 1. Design Goals & Architectural Principles

SeeMore is architected to replace Distant Horizons and Voxy on Minecraft 26.3+ by eliminating legacy OpenGL compromises and designing every layer—from off-heap voxel storage to GPU indirect/mesh-shader submission—around modern Vulkan and Java 25:

1. **100% Pure Vulkan on MC 26.3 RenderPearl**: Directly drives MC 26.3's native `VulkanDevice`, `VulkanCommandEncoder`, `VK_KHR_dynamic_rendering`, `VK_KHR_synchronization2`, `VK12.vkCmdDrawIndexedIndirectCount`, dedicated async compute/transfer queues, and optional `VK_EXT_mesh_shader`.
2. **GPU-Driven Rendering**: Frustum culling, LOD selection, Reverse-Z Hi-Z occlusion culling, and face-direction culling run on the GPU. Rendering 64 to 512+ chunks emits a constant **O(1)** number of indirect draw calls (1 opaque + 1 translucent) rather than thousands of CPU-iterated `RenderPass` calls.
3. **Zero-GC CPU Hot Paths**: Voxel sections, chunk snapshots, greedy-mesh scratch buffers, and staging uploads reside in pooled Java 25 FFM (`MemorySegment`) and LWJGL native memory. Steady-state rendering and meshing avoid per-voxel and per-quad heap allocations.
4. **Crash-Safe, Compaction-Free Storage**: Region-sharded binary containers with palette pre-conditioning, Zstd/LZ4 off-heap compression, hardware `CRC32C` integrity checks, and atomic updates avoid both SQLite single-writer locks and RocksDB Windows file-handle leaks.
5. **Zero-Compromise Visual Continuity & Ecosystem Hygiene**: Native alignment with MC 26.3's Reverse-Z `D32_FLOAT` depth buffer and OIT `FrameGraphBuilder` yields zero Z-fighting, seamless near/far transitions, accurate TerraVista high-relief biome coloring, native Sodium 0.9.2+ coexistence, and a clean integration contract for future Vulkan Iris/Vitrail shader packs.

---

## 2. Module Boundaries & Dependency DAG

Strict compile-time layering is enforced continuously by **ArchUnit**, **Error Prone**, and **NullAway (`@NullMarked`)**:

```
  :fabric  (MC 26.3 + Fabric Loader + RenderPearl Vulkan Bridge + Mixins + GameTests)
     |
     +-------------------+
     v                   v
  :vulkan              :core
  (Pure LWJGL 3.4.3    (100% Pure Java 25 + FFM + FastUtil;
   Vulkan/VMA/ShaderC   zero MC, Fabric, or LWJGL imports)
   + JOML; zero MC/
   Fabric imports)
     |
     +------------------>+
```

| Module | Responsibilities | Hard Boundary Rules |
| --- | --- | --- |
| **`:core`** | `LodSectionKey`, `VoxelData`, 6-level 32x32x32 MIP pyramid & downsampler, off-heap FFM `SectionArenaPool`, zero-GC 6-face `GreedyMesher`, `PackedQuad`, `PaletteRegistry`, region-sharded `RegionStorageEngine`, backpressured worker pipelines, `EngineMetrics` | Zero imports from `net.minecraft..`, `com.mojang..`, `net.fabricmc..`, or `org.lwjgl..` |
| **`:vulkan`** | `VulkanContext`, `VulkanCapabilities`, `ShaderCompiler` (ShaderC GLSL 460 -> SPIR-V 1.5), dedicated `VmaAllocator`, persistent ring staging buffer, TLSF GPU Geometry Arena, Reverse-Z Hi-Z pyramid compute, GPU Frustum/Hi-Z/LOD compute culler, `vkCmdDrawIndexedIndirectCount` renderer, optional `VK_EXT_mesh_shader` accelerator, GPU timestamp profiler | Zero imports from `net.minecraft..`, `com.mojang..`, or `net.fabricmc..` |
| **`:fabric`** | `VulkanFeatureSetsMixin`, `VulkanDeviceMixin`, `LevelRendererMixin`, `ClientChunkCache` ingestion hooks, `RenderPearlVulkanContext`, `BlockColors`/biome/atlas material extractor, Sodium 0.9+ visibility bridge, Iris/Vitrail Vulkan render-target extension seam, config UI & debug HUD, `--vulkanValidation` Client GameTests | Zero imports from `org.lwjgl.opengl..` or `com.mojang.renderpearl.backend.opengl..` |

---

## 3. Verified Minecraft 26.3 Vulkan Integration Contract

Directly verified via bytecode inspection AND live RTX 4090 execution under `--graphicsBackend vulkan --vulkanValidation` (0 validation errors, 0 leaks):

### 3.1 Real Device Capabilities Negotiated on RTX 4090 (MC 26.3)
- **Vulkan Instance**: `VK_API_VERSION_1_2` (physical device driver `1.4.341 NVIDIA 610.88`)
- **Queues Created by RenderPearl**:
  - Graphics queue: family `0`
  - Dedicated Async Compute queue: family `2` (`hasDedicatedComputeQueue = true`)
  - Dedicated Async DMA Transfer queue: family `1` (`hasDedicatedTransferQueue = true`)
- **RenderPearl Required Extensions/Features**: `VK_KHR_dynamic_rendering`, `VK_KHR_synchronization2`, `VK_KHR_push_descriptor`, `VK_EXT_vertex_attribute_divisor`, `VK_KHR_swapchain`, `multiDrawIndirect`, `drawIndirectFirstInstance`, `shaderDrawParameters`, `timelineSemaphore`, `hostQueryReset`.
- **SeeMore Optional FeatureSets (injected via `VulkanFeatureSetsMixin`)**:
  - `SeeMore DrawIndirectCount` (`VK12_FEATURES_STRUCT.drawIndirectCount`) -> **Enabled**
  - `SeeMore SamplerFilterMinmax` (`VK12_FEATURES_STRUCT.samplerFilterMinmax`) -> **Enabled**
  - `SeeMore ShaderInt64` (`VK10_FEATURES_STRUCT.shaderInt64`) -> **Enabled**
  - `SeeMore EXT MeshShader` (`VK_EXT_mesh_shader`, `taskShader` + `meshShader`) -> **Enabled**
- **Hardware Limits**: `timestampPeriodNs = 1.0` (exact 1 ns resolution), `maxDrawIndirectCount = 4,294,967,295`.

### 3.2 RenderPearl Execution & Synchronization Protocol
1. **Entry Point**: Hook `LevelRenderer.addMainPass` immediately after the solid pass (`executeSolid`) closes its RenderPearl `RenderPass` and strictly before `executeOit` / `executeClassicTransparency`.
2. **Command Buffer Injection**:
   - Obtain a primary one-time `VkCommandBuffer` via `VulkanCommandEncoder.allocateAndBeginTransientCommandBuffer()`.
   - Record SeeMore's entire frame (staging copies or transfer semaphore wait -> Hi-Z compute -> Culling compute -> Opaque LOD Dynamic Rendering -> Translucent Water LOD Dynamic Rendering -> GPU timestamps).
   - Close with `vkEndCommandBuffer` and submit into RenderPearl's timeline-synchronized stream via `VulkanCommandEncoder.execute(cmd)`.
3. **Texture Layout Invariant**:
   - Every RenderPearl `VulkanGpuTexture` (including `MainTarget` color `RGBA8_UNORM` and depth `D32_FLOAT`) lives in **`VK_IMAGE_LAYOUT_GENERAL`** at rest.
   - SeeMore reads `MainTarget` depth and binds `MainTarget` color in `VK_IMAGE_LAYOUT_GENERAL` (using tightly scoped `vkCmdPipelineBarrier2KHR` execution/memory barriers), guaranteeing 0 layout mismatches under `--vulkanValidation`.
4. **Coordinate & Depth Invariant**:
   - Viewport: positive `(0, 0, width, height)`, depth range `[0.0, 1.0]`.
   - Rasterizer winding: `VK_FRONT_FACE_CLOCKWISE`, `VK_CULL_MODE_BACK_BIT`.
   - Depth convention: **Reverse-Z `D32_FLOAT`** (cleared to `0.0`, depth test `VK_COMPARE_OP_GREATER_THAN_OR_EQUAL`).
5. **Deterministic Teardown**:
   - Runtime resource swaps use `VulkanCommandEncoder.queueForDestroy(Destroyable)` synced to RenderPearl's `MAX_SUBMITS_IN_FLIGHT` timeline semaphore.
   - Full shutdown hooks `VulkanDevice.close()` at `@At("HEAD")` (`VulkanDeviceMixin`), idling the device and destroying all SeeMore pipelines, pools, buffers, images, and SeeMore's dedicated `VmaAllocator` before Mojang calls `vkDestroyDevice`.

---

## 4. Voxel & Multi-Level LOD Data Model

### 4.1 6-Level 3D `32x32x32` MIP Hierarchy

Every LOD level stores `32x32x32 = 32,768` voxels per section:

| LOD Level | Voxel Edge (Blocks) | Section Span (Blocks) | Chunks per Section Axis | Target Distance Band (Typical) |
| --- | --- | --- | --- | --- |
| **L0** | 1 | 32 | 2 chunks | Near-to-mid transition (vanilla RD to ~64 chunks) |
| **L1** | 2 | 64 | 4 chunks | ~48–128 chunks |
| **L2** | 4 | 128 | 8 chunks | ~96–256 chunks |
| **L3** | 8 | 256 | 16 chunks | ~192–512 chunks |
| **L4** | 16 | 512 | 32 chunks | ~384–1024 chunks |
| **L5** | 32 | 1024 | 64 chunks | ~768–2048+ chunks (extreme horizon) |

- **64-Bit `LodSectionKey`**: `[4b LOD (0..5) | 12b signed Y (-2048..+2047) | 24b signed Z | 24b signed X]`.
  - Supports vertical heights from `Y = -65,536` to `Y = +65,535` at L0 — trivially covering vanilla `[-64, 320]`, deep modded caves, and extreme TerraVista mountain presets.
  - O(1) parent computation: `parent = pack(lod + 1, x >> 1, y >> 1, z >> 1)`.
- **64-Bit `VoxelData` Atom** (256 KiB raw per dense off-heap section; empty/all-air sections occupy 0 bytes):
  - `bits 0..23`: 24-bit global `stateId` (`0 = AIR`, up to 16.7M block states)
  - `bits 24..39`: 16-bit global `biomeId` (up to 65,535 biomes)
  - `bits 40..43`: 4-bit `skyLight` (`0..15`)
  - `bits 44..47`: 4-bit `blockLight` (`0..15`)
  - `bits 48..51`: 4-bit classification flags (`OPAQUE`, `TRANSLUCENT`, `CUTOUT`, `FLUID`)
  - `bits 52..55`: 4-bit sub-voxel occupancy (`0..15`)
  - `bits 56..63`: 8-bit shading/metadata hints (foliage/grass/water tint mode, emissive, snow-covered).

### 4.2 Quality-Preserving `2x2x2` MIP Downsampling Kernel
Naive averaging turns distant forests, snowy peaks, and coastal cliffs into grey mush or makes thin foliage vanish. SeeMore's deterministic `2x2x2` reduction operates in off-heap scratch memory with zero allocations:
1. Count non-air children (`count = 0..8`). If `count == 0`, emit `AIR`.
2. Separate opaque/cutout solids from translucent fluids:
   - If solid occupancy meets threshold (e.g., `>= 2` solid children, or `>= 1` when top-exposed sky-lit surface), select the winning solid voxel via **surface-priority majority vote** (preferring sky-exposed top blocks and higher occupancy so grass/snow/foliage caps remain visible over underlying dirt/stone).
   - Otherwise, if translucent fluid children exist (`>= 1`), select dominant fluid voxel (preserving crisp rivers and coastlines).
3. Aggregate `skyLight = max(nonAirSkyLight)` (or weighted upper-hemisphere mean to prevent dark-spotting on tree canopies) and `blockLight = max(nonAirBlockLight)` so distant villages/torches glow naturally at night.
4. Record exact `occupancy = clamp(round(sumOccupancy / 8), 1, 15)`.
5. Propagate upward from L0 -> L5; **early-terminate** propagation on any parent cell whose new 64-bit `VoxelData` equals its previous value.

---

## 5. Persistent Storage Engine (`SeeMore Region Store v1`)

### 5.1 Selection Rationale
- **Rejected SQLite**: Single-writer lock contention, JDBC/JNI heap churn, and WAL checkpoint stalls under rapid chunk streaming.
- **Rejected RocksDB**: Native JNI binary bloat, Windows `.sst` file-handle lock bugs on world unload, and unpredictable background compaction I/O spikes.
- **Selected: Custom Sharded Binary Region Containers (`.smr`) + Off-Heap Zstd/LZ4**:
  - Per-world/per-dimension directory: `.minecraft/seemore/<world-or-server-id>/<dimension>/`
    - `palette.smp`: Append-versioned, CRC32C-verified bidirectional mapping for `stateId` <-> blockstate string + material properties and `biomeId` <-> biome identifier + tint colors.
    - `lod<0..5>/r.<rx>.<rz>.smr`: Region container holding a `16x16` horizontal tile of sections across all populated vertical `Y` slabs at that LOD level.

### 5.2 Container Layout, Compression & Crash Safety
- **Pre-Conditioned Section Encoding** (before compression):
  1. Build a section-local palette of distinct 64-bit `VoxelData` values (typically 4 to 128 entries in terrain sections).
  2. Pack 32,768 palette indices at minimal bit width (`ceil(log2(paletteSize))` bits, e.g., 2–7 bits/voxel -> 8–28 KiB raw).
  3. Compress via **Zstd** (level 3 default; optional **LZ4** fast-ingest tier for ultra-high-speed elytra flight) directly between pooled off-heap `ByteBuffer` / `MemorySegment` buffers — **zero `byte[]` heap allocations**.
  4. Typical compressed size per `32x32x32` section: **1.5–4.5 KiB** (~60:1 compression vs. raw 256 KiB).
- **Crash-Safe Atomic Persistence**:
  - Every section record carries a header with `sectionKey`, `dataVersion`, `codec`, `uncompressedLen`, `compressedLen`, and hardware-accelerated **`CRC32C`**.
  - Dirty regions are flushed in bounded async batches by the Storage I/O thread: write updated region blob to `r.<rx>.<rz>.smr.tmp`, `FileChannel.force(true)`, and atomically rename (`StandardCopyOption.ATOMIC_MOVE | REPLACE_EXISTING`). A crash mid-write leaves the previous intact `.smr` untouched; any truncated/corrupted entry fails `CRC32C` and gracefully triggers re-ingestion without corrupting neighboring sections.

---

## 6. Zero-GC CPU Pipeline & Greedy Meshing

### 6.1 Stage-Isolated Backpressured Worker Pools

```
  [MC Chunk Load / Block Edit / Offline .mca Importer]
        |  (<0.1ms zero-alloc PalettedContainer snapshot into pooled MemorySegment)
        v
  Stage 1: Ingest Pool (2 threads, bounded ring queue)
        |  Writes L0 off-heap section, triggers dirty parent list
        v
  Stage 2: MIP Propagation Pool (2 threads, coalesced dirty set)
        |  2x2x2 downsampling L0 -> L1 -> ... -> L5, marks dirty mesh keys
        v
  Stage 3: Greedy Meshing Pool (max(2, cores/2) threads, camera-priority heap)
        |  Bit-parallel face culling + 2D greedy merge -> pooled PackedQuad buffer
        v
  Stage 4: GPU Staging Upload (async transferQueue OR render-thread ring copy)
        |  Zero-stall persistent-mapped ring buffer -> GPU Arena SSBO
        v
  Stage 5: Async Region Storage I/O (1-2 threads, debounced dirty-region flusher)
           Zstd/LZ4 off-heap compress + CRC32C + atomic region replace
```

- **Backpressure Policy**: Each stage enforces a strict off-heap byte cap and queue depth ceiling. If meshing or I/O saturates during extreme flight speeds, distant lower-priority L0 tasks are deferred while L2–L5 horizon sections keep priority so the horizon never empties and main-thread FPS never stutters.

### 6.2 Bit-Parallel 6-Direction Greedy Mesher
- For each `32x32x32` section (plus 1-voxel neighbor border halo across the 6 adjacent sections to eliminate seams and cull hidden boundary faces):
  1. Build 32-bit occupancy bitmasks along X, Y, Z axes in thread-local `int[32 * 32]` / off-heap scratch.
  2. Extract exposed faces along both directions of each axis with single bitwise ops:
     - `posMask = solid & ~(solid >>> 1)`
     - `negMask = solid & ~(solid << 1)`
     (with neighbor halo bit shifted into bit 31 / bit 0).
  3. For each of the 6 cardinal faces (`+Y, -Y, +Z, -Z, +X, -X`), run 2D greedy rectangle merging per slice across identical `(materialId, skyLight, blockLight, shadingFlags)`, emitting **8-byte `PackedQuad`** records (`io.github.richasy.seemore.core.mesh.PackedQuad`) into 6 contiguous per-direction slices + 1 translucent slice.
  4. **Section Upload Payload**:
     - Contiguous array of `PackedQuad` (`8 * totalQuads` bytes)
     - Compact 64-byte `GpuSectionHeader` containing section world origin, LOD scale, tight AABB min/max (for tighter frustum/Hi-Z bounds than the full `32^3` cube), arena quad base offset, and 6+1 bucket counts/offsets.

---

## 7. 100% Pure Vulkan GPU-Driven Rendering Pipeline

### 7.1 GPU Memory Architecture (Zero-Stall)
- **Dedicated `VmaAllocator`**: Owned by SeeMore on the shared `VkDevice`, enabling exact live VRAM tracking (`vmaGetHeapBudgets`) and clean isolation from Mojang's VMA pools.
- **GPU Geometry Arena (Device-Local SSBO)**:
  - Backed by a **TLSF (Two-Level Segregated Fit)** sub-allocator managing large device-local Vulkan buffers (e.g., initial 256 MiB, dynamically growable in 256 MiB slabs or unified 1–2 GiB virtual SSBO, with deferred free-list recycling synchronized to RenderPearl's in-flight timeline semaphore).
  - At 8 bytes per greedy quad, **512 MiB holds 67.1 million live greedy quads** — enough for 512+ chunks of dense TerraVista terrain.
- **Persistent-Mapped Ring Staging Buffer**:
  - 32–64 MiB `HOST_VISIBLE | HOST_COHERENT` ring buffer permanently mapped via `VMA_ALLOCATION_CREATE_MAPPED_BIT`.
  - Section uploads write directly into the current frame's ring slice and issue `vkCmdCopyBuffer` (on `transferQueue` with timeline semaphore handoff via `VulkanCommandEncoder.waitSemaphore`, or inline before compute culling on unified queues) — **zero `vkMapMemory` calls per frame and zero GPU stalls**.
- **Global Persistent Descriptor Set (Set 0)**:
  - Bound once per frame:
    - `binding 0`: `QuadArenaSSBO` (`uvec2 quads[]`)
    - `binding 1`: `SectionTableSSBO` (`GpuSectionHeader sections[]`)
    - `binding 2`: `MaterialPaletteSSBO` (albedo RGB, emissive, foliage/water flags, atlas UV rect)
    - `binding 3`: `VisibleDrawSSBO` (output `VkDrawIndexedIndirectCommand[]` + per-draw `DrawMeta[]`)
    - `binding 4`: `DrawCountSSBO` (atomic counters for opaque & translucent indirect counts)
    - `binding 5`: `LoadedChunkMaskSSBO` (compact 2D bitset of currently rendered vanilla/Sodium chunks for exact overdraw culling)
    - `binding 6`: `FrameUniformUBO` (camera world pos split into `ivec3 blockPos + vec3 fracPos` to eliminate float jitter at large world coords, ViewProj Infinite Reverse-Z matrix, 6 frustum planes, vanilla near/far planes, fog parameters, Hi-Z dimensions)
    - `binding 7`: `VanillaDepthSampler` (`MainTarget` `D32_FLOAT` in `VK_IMAGE_LAYOUT_GENERAL`)
    - `binding 8`: `HiZPyramidSampler` (`R32_SFLOAT` mip chain with `VK_SAMPLER_REDUCTION_MODE_MIN` when available)
    - `binding 9`: `MinecraftLightmapSampler` + `BlockAtlasSampler` (for exact vanilla lighting curve & optional L0/L1 micro-detail texturing).

### 7.2 Per-Frame Execution Graph (Single `VkCommandBuffer` Injected via `VulkanCommandEncoder.execute`)

```
  [Vanilla/Sodium executeSolid closes] -- MainTarget color + D32_FLOAT depth ready (VK_IMAGE_LAYOUT_GENERAL)
        |
        v
  Step 1: Async Upload Sync & Inline Ring Copies
          - Copy pending section PackedQuads & GpuSectionHeaders into GPU Arena
          - Barrier2: COPY -> COMPUTE_SHADER | VERTEX_SHADER (or TASK/MESH_SHADER)
        |
        v
  Step 2: Reverse-Z Hi-Z Pyramid Generation (Compute)
          - Mip 0: copy/downsample Vanilla MainTarget D32_FLOAT (and previous-frame LOD depth reprojection in Phase 2)
          - Mips 1..N: conservative MIN reduction (farthest depth in Reverse-Z!)
          - Barrier2: COMPUTE_SHADER (IMAGE_WRITE) -> COMPUTE_SHADER (SAMPLED_READ)
        |
        v
  Step 3: GPU Culling & Indirect Command Generation (Compute — 64 threads/workgroup)
          - Reset opaque/translucent draw counts to 0
          - For each resident GpuSectionHeader:
              1. LOD band / Screen-Space Error check (select active LOD level cleanly)
              2. Frustum 6-plane AABB cull
              3. Vanilla chunk-mask cull (skip L0 sections fully covered by rendered vanilla chunks)
              4. Reverse-Z Hi-Z occlusion test: project tight AABB -> sample Hi-Z mip -> reject if aabbMaxZ < hizMinZ
              5. Cardinal 6-face bucket test: skip buckets whose normal faces away from camera relative to AABB
              6. Emit VkDrawIndexedIndirectCommand(indexCount = bucketQuads * 6, instanceCount = 1, firstIndex = 0, vertexOffset = 0, firstInstance = drawMetaIdx) via atomicAdd
          - Barrier2: COMPUTE_SHADER -> DRAW_INDIRECT | VERTEX_SHADER (or TASK_SHADER)
        |
        v
  Step 4: Opaque LOD Dynamic Rendering Pass (VK_KHR_dynamic_rendering)
          - Color attachment: MainTarget color (RGBA8_UNORM, GENERAL, LOAD_OP_LOAD, STORE_OP_STORE)
          - Depth attachment: SeeMore LodDepth (D32_FLOAT, DEPTH_ATTACHMENT_OPTIMAL, LOAD_OP_CLEAR = 0.0, STORE_OP_STORE)
          - Projection: Infinite Reverse-Z (z = near / viewZ), positive viewport, VK_FRONT_FACE_CLOCKWISE
          - Path A (Universal): VK12.vkCmdDrawIndexedIndirectCount (1 draw call for all opaque LODs!)
            * Vertex shader pulls PackedQuad via quadIdx = gl_VertexIndex >> 2 from QuadArenaSSBO
            * Fragment shader compares against VanillaDepthSampler: discard where vanilla opaque pixel is closer (or dither-fade across radial transition band!)
            * Applies directional shading, MC lightmap, biome tint, and MC 26.3 FogData atmospheric fog
          - Path B (Optional VK_EXT_mesh_shader on RTX/RDNA2+/Arc):
            * Single vkCmdDrawMeshTasksIndirectCountEXT dispatch: Task shader culls sections/buckets, Mesh shader emits 32-quad meshlets directly (zero index buffer fetch!)
        |
        v
  Step 5: Translucent Water / Glass LOD Dynamic Rendering Pass (VK_KHR_dynamic_rendering)
          - Same color attachment (alpha blending enabled), depth test GREATER_THAN_OR_EQUAL against LodDepth, depthWrite = false
          - 1 indirect draw call (or mesh shader dispatch) for distant oceans, lakes, rivers, and ice
        |
        v
  Step 6: Final Sync2 Barrier & Return to RenderPearl
          - Restore/confirm MainTarget color & depth are visible to RenderPearl in VK_IMAGE_LAYOUT_GENERAL
          - Write end GPU timestamp (vkCmdWriteTimestamp)
          - vkEndCommandBuffer -> VulkanCommandEncoder.execute(cmd)
        |
        v
  [Vanilla/Sodium executeOit / executeClassicTransparency -> Clouds -> Weather -> Particles -> PostChain]
```

### 7.3 Precision & Zero-Seam Mathematics
1. **Camera-Relative Precision (Zero Far-World Jitter)**:
   - Split camera double coordinates `(camX, camY, camZ)` into integer block anchor `ivec3 camOrigin` + fractional `vec3 camFrac`.
   - Section world offsets are computed in exact 32-bit integer blocks relative to `camOrigin` (`sectionOrigin - camOrigin`) before converting to `float`, keeping sub-millimeter precision even at `X = 10,000,000`.
2. **Zero Z-Fighting at 512+ Chunks**:
   - Infinite Reverse-Z matrix (`P[2][2] = 0, P[3][2] = near, P[2][3] = -1` in right-handed view space) maps `viewZ = near` to `1.0` and `viewZ = infinity` to `0.0`. In IEEE-754 `D32_FLOAT`, exponent steps double precision every halving toward `0.0`, maintaining **< 0.5 mm depth resolution at 16,384 blocks**.
3. **Vanilla-LOD Near/Far Seam Elimination**:
   - Never alter vanilla's projection matrix (respecting `distant-horizons-vulkanmod` lessons).
   - Linearize `vanillaDepth` using MC 26.3's exact finite Reverse-Z formula:
     `vanillaViewZ = (zNear * zFar) / (vanillaDepth * (zFar - zNear) + zNear)` (when `vanillaDepth > 0.0`).
   - Inside a configurable smooth transition band (e.g., `[RD - 1.5 chunks, RD - 0.25 chunks]`), apply Blue-Noise / Interleaved-Gradient-Noise dithered cross-fade so vanilla terrain transitions imperceptibly into LOD terrain with zero hard circular rings and zero overdraw holes.
   - Keep vanilla `MainTarget` depth unmodified so MC 26.3's `executeOit` water/clouds/particles and depth-bounds passes operate with 100% vanilla fidelity.

---

## 8. Ecosystem Compatibility Boundaries

### 8.1 Sodium `0.9.2+mc26.3` (Native Vulkan)
- Sodium hooks `LevelRenderer.prepareChunkRenders` and draws near chunks inside `LevelRenderer.addMainPass`'s `executeSolid` and translucent passes using RenderPearl's `VulkanDevice`.
- Because SeeMore injects cleanly **between** `executeSolid` and `executeOit`/`executeClassicTransparency` and reads `MainTarget` depth directly, SeeMore requires **zero invasive Sodium mixins** to function.
- Optional lightweight Sodium adapter (`SodiumVisibilityBridge`, loaded only if Sodium is present): queries exact compiled-and-visible near sections to tighten `LoadedChunkMaskSSBO` so LODs immediately fill unloaded chunk holes without waiting for slow chunks to mesh.

### 8.2 Future Vulkan Iris / Vitrail Shader Packs
- On MC 26.3 Vulkan, Iris `1.11.7` currently runs in `IrisVKOnly` placeholder mode; native Vulkan shader packs (Iris 2.x / Vitrail) are actively emerging.
- SeeMore defines a clean, zero-cost extension seam in `:fabric`:
  - `SeeMoreRenderTargetProvider`: supplies target color/depth `VkImageView`s, format info, and G-buffer attachments (defaults to `MainTarget` color + SeeMore `LodDepth`).
  - `SeeMoreShaderHook`: allows a Vulkan shader mod to override fragment outputs (e.g., writing albedo/normal/lightmap/material-ID into MRT G-buffers) while reusing 100% of SeeMore's GPU culling, Hi-Z, and geometry arena.
  - Strict state isolation: SeeMore always binds its own explicit Vulkan pipeline (blend state, color write mask, depth compare op) inside its own `vkCmdBeginRenderingKHR` scope, making cross-mod alpha/blend leaks (like DH+Iris #3366) structurally impossible.

### 8.3 High-Relief Custom Terrain Mods (TerraVista)
- Arbitrary Y bounds via 12-bit signed section Y (`±65,536` blocks at L0).
- 16-bit per-voxel biome ID preserved across all 6 LOD levels, resolving biome grass/foliage/water tints from Minecraft's live `ClientLevel` biome registry so TerraVista's multi-climate slopes and rivers match vanilla coloration seamlessly.
- 3D `32x32x32` sections naturally capture steep vertical cliffs, terraced strata, and overhangs without 2D heightmap stretching.

---

## 9. Phased Milestone Roadmap & MVP Acceptance Criteria

### Phase 0 — Research, Ecosystem Audit & Vulkan Foundation *(Completed)*
- [x] Community research on Voxy, Distant Horizons, Nvidium, Bobby/Farsight, C2ME, VulkanMod, and MC 26.3 ecosystem (`docs/RESEARCH.md`).
- [x] 3-module Gradle 9.7.1 + Loom 1.18.2 + Java 25 scaffold (`:core`, `:vulkan`, `:fabric`) with Spotless, Error Prone, NullAway, JUnit 6, and ArchUnit boundary tests.
- [x] Verified live MC 26.3 Vulkan 1.4.341 GameTest on RTX 4090 with `--vulkanValidation`: negotiated `drawIndirectCount`, `samplerFilterMinmax`, `shaderInt64`, `VK_EXT_mesh_shader`, dedicated compute/transfer queues, dedicated VMA allocator, Sync2 barriers, GPU timestamps, and **0 validation errors / 0 leaks**.

### Phase 1 — Runnable Pure-Vulkan MVP (64–256 Chunks)
**Status**: *Completed & Verified (`64306b0`)*
**Deliverables:**
1. **`:core`**:
   - Off-heap FFM `SectionArenaPool` & `VoxelSection` (32x32x32 `long`)
   - `PaletteRegistry` + deterministic `2x2x2` MIP downsampler (L0–L4)
   - Bit-parallel zero-GC 6-direction `GreedyMesher` outputting 8-byte `PackedQuad` + tight AABB
   - `RegionStorageEngine` (`.smr` region containers + Zstd/LZ4 off-heap compression + `CRC32C` + atomic flush)
   - Stage-isolated backpressured worker pools
2. **`:vulkan`**:
   - TLSF GPU Geometry Arena SSBO + persistent-mapped ring staging buffer
   - GLSL 460 -> SPIR-V 1.5 shaders: Compute Frustum + Face-Bucket + Chunk-Mask Culler; Vertex-Pulling Opaque & Translucent LOD graphics pipelines (Infinite Reverse-Z, vanilla depth comparison, dithered near-far fade, biome tint, lightmap, MC 26.3 fog)
   - `VK12.vkCmdDrawIndexedIndirectCount` single-call opaque + single-call translucent execution
   - Live GPU timestamp profiler + `EngineMetrics` collector
3. **`:fabric`**:
   - Real-time `ClientChunkCache` chunk/section/block-edit ingestion + `BlockColors`/biome material table sync
   - `LevelRenderer` post-`executeSolid` Vulkan pass injection + `FogData`/camera uniform extraction
   - Compact F3 / debug overlay showing live GPU pass time, culling stats, quad count, and VRAM usage
   - Automated Vulkan Client GameTest booting a real world, ingesting terrain, rendering LODs at 128–256 chunks, capturing real screenshots, and asserting benchmark gates.

**Concrete Phase 1 MVP Acceptance Criteria:**
- **Correctness & Hygiene**:
  - `0` Vulkan Validation Errors and `0` leaked handles/allocations under `--graphicsBackend vulkan --vulkanValidation`.
  - All offline unit tests, ArchUnit rules, Error Prone / NullAway, and Spotless checks green.
  - Visual screenshot verification: zero cracks between sections, zero Z-fighting at 256 chunks, seamless vanilla-to-LOD transition, accurate water & biome coloration, and proper vanilla cloud/OIT water/fog layering.
- **Performance Targets (RTX 4090, 1440p/4K, 128–256 Chunk LOD Distance)**:
  - SeeMore total GPU pass time (Compute cull + Opaque + Translucent): **`<= 1.5 ms`** at 256 chunks.
  - Sustained frame rate: **`>= 120 FPS`** with P99 frame-time jitter delta **`<= 2.0 ms`** during rapid camera rotation and elytra flight.
  - Draw calls emitted by SeeMore: **`<= 2`** indirect calls per frame (1 opaque + 1 translucent).
  - Steady-state SeeMore VRAM footprint at 256 chunks: **`<= 512 MiB`**.
  - CPU meshing throughput: **`>= 2,000`** L0–L4 sections/sec across worker threads with near-zero GC pauses (`< 1 MB/s` young-gen churn attributable to SeeMore hot paths).
- **Ecosystem Compatibility**:
  - Clean verification on both vanilla MC 26.3 Vulkan and the local RMCL modded profile with **Sodium 0.9.2+mc26.3** and **TerraVista 0.2.0** active.

### Phase 2 — Extreme Scale (512+ Chunks), Reverse-Z Hi-Z & `VK_EXT_mesh_shader`
**Status**: *Completed & Verified on RTX 4090 (0 Vulkan Validation Errors, 0 Leaks)*
- [x] Unified Reverse-Z Hi-Z `R32_SFLOAT` mip pyramid fusing Minecraft's `MainTarget` depth and SeeMore's opaque `LodDepth` with tight conservative 4x4 texel-fetch occlusion culling (`hizCulledSections` verified live on both open-air cliffs and underground caves).
- [x] Hardware `VK_EXT_mesh_shader` 32-quad meshlet pipelines (`vkCmdDrawMeshTasksIndirectCountEXT`) with runtime A/B toggling against Universal Compute+MDI (`0.10 ms` vs `0.11 ms` at 32K quads, pixel-identical output).
- [x] L0–L5 (`1024^3` block L5 sections) Zstd `.smr` persistence and instant cross-session disk hydration on world rejoin.
- [x] Strictly read-only MC 26.3 Anvil `.mca` fast-importer supporting MC 26.3 compact `StringTag` / `{id, properties}` palettes, legacy `{Name, Properties}` palettes, and unlit border-chunk skylight reconstruction (~1,590 chunks/sec).
- [x] Freecam-aware camera separation (vanilla near-fade ring anchored to server chunk-loading player XZ; culling, LOD split, Anvil import, and VRAM eviction anchored to active render camera).
- [x] Distance-over-scale VRAM section eviction keeping the 128 MiB `QuadArenaSSBO` and 65,536-slot section table bounded across infinite flights, plus `/seemore` client commands.

### Phase 3 — Distant World Generation, Multiplayer Sync & Vulkan Shader Ecosystem
- C2ME-friendly background distant world generation (supporting modded worldgen presets including TerraVista) with strict CPU/memory backpressure.
- Optional server-side incremental LOD sync protocol (chunk/section timestamp hashes + Zstd diff streaming over Fabric networking).
- Native integration bridge for Vulkan Iris / Vitrail shader packs using `SeeMoreRenderTargetProvider` & `SeeMoreShaderHook`.
- User-friendly in-game configuration screen (ModMenu / Cloth / Rodel UI integration).

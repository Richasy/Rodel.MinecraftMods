# AGENTS.md — SeeMore

> **SeeMore** is a 100% pure-Vulkan distant voxel / LOD rendering engine for **Minecraft 26.3+ / Fabric / Java 25**.

Read this file together with [`docs/RESEARCH.md`](docs/RESEARCH.md) and [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) at the start of every session.

## Hard Engineering Invariants

1. **100% Pure Vulkan — Zero OpenGL Fallback**:
   - Target Minecraft 26.3's native RenderPearl Vulkan backend exclusively. Never implement OpenGL fallback render paths.
   - If Minecraft launches with an OpenGL backend, log a clear diagnostic warning and cleanly disable SeeMore without crashing.
   - Minecraft 26.3 initializes Vulkan with `VK_API_VERSION_1_2`: always invoke `VK12.*` core functions and `KHRDynamicRendering` / `KHRSynchronization2` / `KHRPushDescriptor` KHR entry points (never `VK13.*` aliases).
2. **Strict Compile-Time Layering (Enforced by ArchUnit)**:
   - `:core`: 100% pure Java 25 (`@NullMarked` + NullAway + Error Prone); zero Minecraft, Fabric, or LWJGL imports.
   - `:vulkan`: Pure Java 25 + LWJGL 3.4.3 Vulkan/VMA/ShaderC + JOML (`@NullMarked` + NullAway + Error Prone); zero Minecraft or Fabric imports.
   - `:fabric`: Minecraft 26.3 / Fabric adapter, Mixins, AccessWidener, RenderPearl bridge, chunk ingestion, and Vulkan Client GameTests.
3. **Zero-GC Hot Paths & Off-Heap First**:
   - Voxel sections, MIP downsampling, greedy meshing, storage serialization, and per-frame command recording must use off-heap memory (Java 25 FFM `MemorySegment` / LWJGL `MemoryStack` / `MemoryUtil`) and pooled primitive buffers; avoid short-lived heap allocations in render and meshing hot paths.
4. **RenderPearl Vulkan Interop & Validation Hygiene**:
   - Every RenderPearl `VulkanGpuTexture` lives in `VK_IMAGE_LAYOUT_GENERAL` at rest; restore `VK_IMAGE_LAYOUT_GENERAL` before returning control to RenderPearl.
   - Minecraft 26.3 uses **Reverse-Z `D32_FLOAT`** (cleared to `0.0`, `VK_COMPARE_OP_GREATER_THAN_OR_EQUAL`), positive viewport `(0, 0, w, h)`, and `VK_FRONT_FACE_CLOCKWISE`.
   - Every allocated Vulkan object, VMA allocation, and off-heap arena must have deterministic owner-driven release (via `VulkanCommandEncoder.queueForDestroy` or explicit shutdown wait-idle). `--vulkanValidation` MUST report **0 validation errors and 0 leaks**.
5. **Verification Gates** (run from monorepo root; see [`../AGENTS.md`](../AGENTS.md)):
   - Offline fast gate: `.\gradlew.bat :seemore:core:spotlessCheck :seemore:vulkan:spotlessCheck :seemore:fabric:spotlessCheck :seemore:core:test :seemore:vulkan:test :seemore:fabric:test :seemore:fabric:jar`
   - Real Vulkan E2E gate: `.\gradlew.bat :seemore:fabric:runClientGameTest` (`--graphicsBackend vulkan --vulkanValidation`)

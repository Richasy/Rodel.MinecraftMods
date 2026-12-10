# Rodel BuildSim — In-Game Building Simulator Architecture

> **Status**: Cross-reviewed with `codex/gpt-6.2-astra` (xhigh) against live Minecraft 26.3 bytecode, `Rodel.MinecraftUI` (`:core`, `:fabric-runtime`, `:worldmap`), Launcher `build-studio` (`BUILD-PROJECT-FORMAT.md`, `artifact-blueprint`, `Building/Exchange`), and `minecraft-building-workflow`.

## 1. Product Goal & Community Benchmark Synthesis

**Rodel BuildSim** is a RenderPearl-native (Vulkan 1.4 & OpenGL 3.3), Java 25, Fabric in-game modeling viewport and architectural learning studio for **Minecraft 26.3+**. It lets players switch seamlessly between a free CAD/voxel modeling viewport and first-person walkthrough inside the live Minecraft world while authoring structured engineering projects that simultaneously serve:

1. **Interactive Architectural Learning & Authoring** — structured grammar tools, floor cutaways, reverse-engineered construction stages, and live vanilla-engine linting.
2. **AI 3D Architecture Datasets** — immutable project revisions storing exact blocks/NBT, 7-domain semantic hierarchy, clean parametric construction traces, terrain contracts, lint metrics, and deterministic multi-view Vulkan renders.
3. **Worldgen Structure Assets** — vanilla `.nbt` templates (`DataVersion >= 5006`), Jigsaw template pools, processor lists, terrain adaptation contracts, and biome palette swap rules.

### Mature Community Peer Benchmark

| Domain | Reference Peers | Table-Stakes Patterns Adopted | BuildSim Differentiation |
|---|---|---|---|
| **In-Game Modeling Viewport** | Axiom (Editor Mode, Gizmos, Masks, Gradient Painter), Blender / Blockbench / MagicaVoxel | Orbit/Pan/Zoom, Centered Orthographic views (Top/Front/Side/Iso), 3D Gizmos, real-time ghost preview, lossless undo/redo | Native Living Game UI perimeter studio over RenderPearl; seamless 1-key transition into live first-person room walk |
| **Building Modifiers & Grammar** | Effortless Building, WorldEdit / FAWE, Structurize (substitution & packs) | Symmetry axes, bay spacing, parametric roofs, block palette replacement | Structure-first architectural grammar (odd/even bay grids, gable/hip-and-gable/conical/shed roofs, layered wall recesses, shape-safe palette roles) recording semantic intent |
| **Holograms, Slicing & Verification** | Litematica (Render Layers, Verifier, Material List), Artifact Blueprint (OIT ghost, JCS ABP) | Layer/floor slicing, mismatch highlighting, real resource-pack translucent ghosts | Independent cutaway scene renderer (zero chunk-recompile storm, preserves exposed wall tops), 7-stage architectural phase decomposer, live vanilla-engine linter |
| **Worldgen & Interop Formats** | Vanilla Structure `.nbt` + Jigsaw + ProcessorList (MC 26.3), `.litematic`, Axiom `.bp` v1/v2, Sponge `.schem` | Exact `DataVersion >= 5006` `id`/`properties` handling, `terrain_adaptation` (`beard_thin`/`bury`/`encapsulate`), `liquid_settings` | Single authoritative `abp-package/2` container extended via `extensions/rodel-buildsim/` shared cleanly with `Rodel.MinecraftLauncher` Core |
| **AI Building Datasets** | 3D-Craft (human build order), MineAnyBuild (NeurIPS 2025 spatial planning), Dream-Cubed (2026 voxel generation) | Construction order traces, multi-view evaluation, semantic decomposition | Unified single-revision capture of exact voxels + semantic tree + parametric op trace + terrain carve contract + real Vulkan renders + engine lint scores |

---

## 2. Module Boundaries & Compile-Time Isolation

BuildSim adds **two** independent Gradle subprojects plus a minimal, strictly generic camera extension seam in `:fabric-runtime`:

```text
:core                         (Pure Java 25 UI engine; @NullMarked + NullAway + Error Prone + ArchUnit)
    ▲
    ├── :fabric-runtime       (Reusable MC 26.3 client SDK · mod id rodel_ui_runtime · environment: client;
    │                          adds generic api.camera.ViewportCameraExtension / CameraLease / CameraProjection
    │                          and Frustum/SectionOcclusionGraph ortho guards; ZERO BuildSim or WorldMap imports)
    │
    └── :buildsim-core        (Pure Java 25 · java-library · @NullMarked + NullAway + Error Prone + ArchUnit;
            ▲                  ZERO Minecraft, Fabric, LWJGL, or Taffy imports;
            │                  owns ABP v3-over-/2 domain model, RFC 8785 JCS codec, 7-domain SceneTree,
            │                  FloorSpec, ViewportProjectionMath, Parametric Grammar Generators,
            │                  Phase Decomposer, Exchange Codecs, and Pure-Java BuildSimState/BuildSimView)
            │
            └── :buildsim     (Standalone MC 26.3 Fabric mod · mod id rodel_buildsim · environment: *;
                               splitEnvironmentSourceSets():
                                 - src/main: Server/Common SiteBoxSessionManager, OriginalTerrainSnapshot,
                                   VanillaBlockPlacer, DeferredSiteTicks (Phase 2), Live Engine Linter (Phase 4),
                                   C2S/S2C Fabric networking; ZERO client or rodel_ui_runtime imports
                                 - src/client: ModelingCameraController, RenderPearl OIT Ghost & 3D Gizmo
                                   WorldRenderer, RodelBuildSimScreen, Cutaway Scene Renderer (Phase 3),
                                   Multi-View Vulkan Dataset Renderer (Phase 5)
                                 - src/gametest: Vulkan 1.4 & OpenGL 3.3 Client GameTests)
```

### Critical Cross-Reviewed Invariants

1. **Dedicated Server Safety (`environment: *`)**: Because `:fabric-runtime` (`rodel_ui_runtime`) declares `"environment": "client"`, `:buildsim` declares `"environment": "*"`, keeps `rodel_ui_runtime` out of unconditional server `depends` (declaring it in `recommends` while nesting via `include`), and strictly isolates all client/UI imports inside `src/client`. ArchUnit verifies `src/main` has zero `net.minecraft.client` or `io.github.richasy.rodel.ui.mc` references.
2. **`:fabric-runtime` Purity**: `ModuleBoundaryArchitectureTest` enforces that `:fabric-runtime` never depends on `..buildsim..` or `..worldmap..`.
3. **MC 26.3 Reversed-Z & Orthographic Frustum Safety**:
   - `Projection.getMatrix` in MC 26.3 uses **reversed-Z** (`zFar, zNear`) and `DeviceInfo.isZZeroToOne()` (true on Vulkan, false on OpenGL), while `Camera.createProjectionMatrixForCulling` uses **normal depth** (`zNear, zFar`). Both matrices are derived from the same `CameraProjection` record.
   - `Frustum.offsetToFullyIncludeCameraCube(8)` loops unconditionally along `-viewVector` until an 8-block cube fits inside the frustum; under tight orthographic zoom, moving backward never widens lateral bounds and causes an infinite hang. `FrustumMixin` detects orthographic frustums directly on the `Frustum` instance (`Math.abs(matrix.m33()) > 0.5f`) and exits in O(1) across both main and async occlusion threads.
   - `SectionOcclusionGraphMixin` invalidates visibility whenever `CameraOverrideCoordinator.projectionSignature()` changes (projection mode, ortho half-extents, or viewport aspect) even with a stationary camera.
   - `GameRendererMixin` suppresses `bobHurt` / `bobView` and switches `RenderSystem.setProjectionMatrix` to `ProjectionType.ORTHOGRAPHIC` when orthographic projection is active.
   - `HudMixin` suppresses the vanilla in-world HUD (crosshair, hotbar, overlays) whenever an active `ViewportCameraFrame` requests `suppressHud = true`, restoring automatically on lease close. `CameraOverrideCoordinator` guards lease transitions and post-`resolve()` publication atomically.
4. **Hybrid Live World + Independent Modeling Scene (Cutaway Architecture)**:
   - Live Site Mode renders directly in the real world with Site Box wireframe, 3D Gizmo, OIT ghost previews (normal-inset `Position - Normal * 0.001` to avoid coplanar z-fighting on slabs/stairs), and Linter markers without triggering vanilla chunk recompilation.
   - Precision Cutaway Mode (Phase 3) renders from the Site Box snapshot + active model in a dedicated color/depth target grouped by floor and component, preserving exposed faces at cut planes without mutating server blocks or causing chunk-mesh storms.
5. **Deferred Scheduled Ticks & 3-Snapshot Rollback (Physics Architecture)**:
   - `LevelTicks.runCollectedTicks` dequeues scheduled ticks before invoking `ServerLevel.tickBlock` / `tickFluid`; cancelling at HEAD drops ticks permanently. Phase 2 introduces server-side `DeferredSiteTicks` plus three distinct snapshots: `OriginalTerrainSnapshot`, `CommittedModelRevision`, and `TrialCheckpoint`.
6. **Server-Authoritative Safety & Cross-Reviewed Hardening (Round 2 `codex/gpt-6.2-astra`)**:
   - Authorization restricts singleplayer exemption strictly to `server.isSingleplayerOwner(player.nameAndId())`, blocking LAN survival guests, and verifies world bounds, chunk loading, `worldBorder`, `player.mayInteract`, and per-dimension Site Box overlap locking before reading or mutating any block.
   - Both `ColumnGridGenerator` and `SiteBoxSessionManager` use overflow-proof count-based loops and `Math.addExact`. Phase 1 protects all BlockEntities from overwrite/placement, tracks boundary-adjacent 6-neighbors on commit, preserves replaced `PlacedCell` identities across Undo/Redo, resumes existing sessions on viewport reopen, and exports verified `.abp` archives over server-thread C2S/S2C networking with atomic project-ID file writes.
   - `AbpCanonicalJson` implements RFC 8785 / ECMAScript shortest round-trip serialization via Java 25 Schubfach `Double.toString`, while `AbpProjectCodec` enforces authoritative path-to-role consistency, rejects unsupported required capabilities/extensions, and preserves third-party extensions, descriptors, `authoring-plan`, and `user-asset` payloads verbatim.

---

## 3. Unified ABP v3-over-`abp-package/2` Data Contract

To guarantee immediate compatibility with `Rodel.MinecraftLauncher` Core (`AbpProjectFile.cs`) and `artifact-blueprint` (`AuthoringAbp.java`), which enforce `"schema": "abp-package/2"` and `"schema": "blueprint-model/2"`, BuildSim keeps the canonical `/2` container and stores rich semantic structures under `extensions/rodel-buildsim/` declared with `role: "extension"`:

```text
abp.json                                   abp-package/2 manifest + project metadata + extensions descriptors + SHA-256 files list
content/models/main.json                   blueprint-model/2 expanded permanent cells, stable cell_ids, components table, block palette
content/editor/components.json             Component hierarchy metadata (id, name, origin, enabled)
content/plans/<plan-id>.json               Optional building-construction-plan/2 step sources
extensions/rodel-buildsim/scene.json       7-domain SceneTree (terrain, structures, interiors, landscape, circulation, husbandry, details),
                                           FloorSpecs (B1/1F/2F/Roof), ModulePorts, HostSlots, EntityAnchors
extensions/rodel-buildsim/grammar.json     Parametric GrammarOps & clean stage construction trace linked to stable cell_ids
extensions/rodel-buildsim/terrain.json     SiteBox bounds, TerrainContract, CarveMask, foundation adaptation hints, Jigsaw/Processor export hints
extensions/rodel-buildsim/palette-roles.json MaterialRole assignments (foundation, timber_frame, wall_infill, roof_cladding, accent, trim)
extensions/rodel-buildsim/linter.json      Cached Linter diagnostics summary (non-authoritative when stale; separated from geometry)
```

### Three Distinct Fingerprints
1. **Payload Byte Digest (`files[].sha256`)**: Raw uncompressed SHA-256 of each ZIP entry, validated against declared byte length.
2. **Canonical Authoring Revision (`project.revision_id`)**: `"sha256:" + SHA256(JCS(projection))` under profile `abp-authoring-revision/1`, hashing canonicalized `manifest` (minus `files`, `runtime`, timestamps, `thumbnail`, `authoring.view`) and sorted authoritative payloads (`authoring-model`, `authoring-components`, `authoring-plan`, `user-asset`, `extension`) using RFC 8785 JCS (`AbpCanonicalJson`).
3. **Semantic Runtime Fingerprint**: Derived solely from enabled cells and active construction plan semantics when compiling executable courses.

### Separation of Orthogonal Structures
- **`SceneTree`**: Spatial/functional ownership across the 7 canonical domains (`terrain`, `structures`, `interiors`, `landscape`, `circulation`, `husbandry`, `details`), components, floors, ports, host slots, and entity anchors.
- **`ConstructionGraph`**: Physical support, placement reach, click-face, temporary helper, and removal dependencies (Phase 4).
- **`LearningProjection`**: 7 architectural tutorial phases, exploded views, cutaway guides, and diff verification (Phase 4).

---

## 4. Five-Phase Vertical-Slice Delivery Plan

| Phase | Core Deliverables | Key Verification Gates |
|---|---|---|
| **Phase 1 (Current Vertical Slice)** | `:fabric-runtime` `api.camera` seam + ortho frustum/cull guards; `:buildsim-core` pure-Java domain model, `AbpCanonicalJson` + `AbpProjectCodec` (`abp-package/2` + `extensions/rodel-buildsim/*`), `ViewportProjectionMath`, `ColumnGridGenerator` (odd/even bay symmetry), `UndoRedoHistory`, `BuildSimState` + `BuildSimView`; `:buildsim` Fabric mod with `SiteBox` (`32x16x32` cross-chunk), `OriginalTerrainSnapshot`, Orbit/Pan/Zoom + Perspective & Centered Orthographic camera, RenderPearl OIT Ghost preview (legal + conflict states) & Site Box/Axis 3D overlays, server-authoritative Commit/Undo/Redo, Save/Reload `.abp`, seamless First-Person Walk switch | Full offline suite (`spotlessCheck`, ArchUnit, NullAway, Error Prone, JUnit 6 across all 6 modules); real Vulkan 1.4 & OpenGL 3.3 `:buildsim:runClientGameTest` (**0 Vulkan leaks**); `:fabric:runClientGameTest` `immersive_camera` regression; visual screenshot & 2x–3x crop audit across Dark/Light/High-Contrast + Perspective/Ortho + First-Person |
| **Phase 2 — Lossless Physics Sandbox & Server Integrity** | `DeferredSiteTicks` (block/fluid/random ticks, gravity, farmland, leaves, fire, immediate liquid reactions, precipitation, block entities), 3-snapshot `TrialCheckpoint` sandbox physics run + one-click rollback, CarveMask & adaptive foundation extension calculator, dedicated-server multi-player permission & lock verification | Server tick preservation tests (suspended sand resumes falling after unfreeze); multi-tick Trial Run + exact rollback GameTest; dedicated server boot smoke test |
| **Phase 3 — Precision Cutaway Scene, 3D Gizmos & Full Structural Grammar** | Dedicated offscreen/in-world Cutaway Modeling Scene renderer (floor hiding `B1/1F/2F/Roof` + hysteretic near-wall cutaway/translucency with zero chunk-recompile storms), interactive 3D Axis/Box Handle Gizmos, `RoofGenerator` (Gable, Overhanging Gable, Hip-and-Gable, Conical Spire, Shed + stair corner readback & ridge strategies), `WallOpeningGenerator` (layered recesses, lintels, window/door stamps), Smart Face Snapping, 90-degree Module Port/Slot Snapping | Cutaway frame-time & zero-chunk-rebuild telemetry; roof/stair corner & gable-infill geometry unit + live GameTests; 90-degree port connection & host-slot verification |
| **Phase 4 — Palette Roles, Reverse-Engineering Coach & Live Engine Linter** | `MaterialRolePalette` shape/gravity-safe skin swapper + deterministic `WeightedTextureBrush`, Reverse-Engineering 7-phase Decomposer (with confidence/explanations & manual overrides), Exploded/X-Ray Learning Ghost Coach + Diff Verifier, Live Engine Linter (real `VoxelShape` support/headroom/clearance, `ChestBlock.isChestBlockedAt`, `LevelLightEngine` mob-spawn light, `FarmlandBlock` +/-4 hydration, pasture BFS escape check) | Positive/negative fixture GameTests for every Linter rule (floating furniture, blocked chest, dark spawn tile, dry farmland, escaped pasture); phase decomposition accuracy suite |
| **Phase 5 — Full Community Exchange, Worldgen Export & Vulkan Dataset Pipeline** | Full Java codecs for `.litematic`, Axiom `.bp` v1/v2 (`DataVersion >= 5006` `id`/`properties`), Sponge `.schem` v2/v3, vanilla Structure `.nbt` + Jigsaw `template_pool` / `processor_list` / `structure` datapack emitter, cross-language C#<->Java golden ABP fixtures with `Rodel.MinecraftLauncher`, Automated Multi-View Vulkan Dataset Capture (turntable, elevations, isometric, interior, cutaway + camera pose JSON) | Bit-exact C#<->Java JCS revision round-trip; community format round-trip suite; Jigsaw datapack load verification in MC 26.3; multi-view Vulkan dataset capture with 0 leaks |

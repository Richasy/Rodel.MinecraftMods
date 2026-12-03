# Architecture — Rodel.MinecraftUI

## 1. Architectural Style (Strategic Boundaries, No Tactical DDD)

`Rodel.MinecraftUI` is a **60–240 FPS retained-mode GPU UI engine**, not an enterprise CRUD backend.

- **Adopt strategic boundaries & Anti-Corruption Layers (ACL)**:
  - Separate the reusable UI engine (`:core`), the RenderPearl/Fabric runtime SDK, pure-Java screen ViewModels/Views, and opinionated vanilla-screen overhauls.
  - Project Minecraft's real domain state (permissions, `OptionInstance`, `WorldList`, `AbstractContainerMenu`, `Slot`) through thin client adapters rather than cloning Minecraft's business models.
  - Wrap third-party libraries (`dev.vfyjxf:taffy`) behind framework-owned types so internals can be swapped without breaking consumers.
- **Reject tactical DDD**: Do **not** add Aggregates, Repositories, Domain Services, or Domain Event buses to scene graph traversal, spring physics, or vertex generation.
- **Canonical pattern**: **Layered Hexagonal Ports & Adapters + Retained Scene Graph + Immutable Display List (`DrawCommand`) + Unidirectional Presentation Model (`*State` → `*View`)**.

## 2. Current vs. Target 4-Module SDK Architecture

### Current Implemented Layout (v0.7.4)

```
:fabric (32 Java + 19 GLSL, 6 Mixins) ──▶ :screens (5 Java) ──▶ :core (43 Java) ──▶ taffy-java
```

### Target Production SDK Layout (Post-Foundation Refactor)

Split `:fabric` into an embeddable, zero-intrusion **SDK Runtime** vs. the optional **Vanilla Overhaul** mod so external MC 26.3 mods (such as `HearthAndHarvest`) can adopt the framework cleanly without inheriting Title Screen or Panorama Mixins:

```
:rodel-ui-core            (Pure Java 25; `implementation` taffy — ZERO Taffy types in public API!)
    ▲
    ├── :rodel-ui-fabric-runtime   (`api :rodel-ui-core`; RenderPearl Vulkan/OpenGL, FreeType + Fluent TTF,
    │                               SDL 3.4 InputMapper, `RodelScreen`, `RodelContainerScreen<T>`,
    │                               CustomEffectRegistry, GpuResourceRegistry; ZERO vanilla screen Mixins)
    │
    └── :rodel-ui-screens          (Pure Java 25; vanilla screen `*State` + `*View` + headless JUnit tests)
            ▲
            └── :rodel-ui-overhaul (Optional Fabric mod; depends on runtime + screens; owns RodelTitleScreen,
                                    3D Poster Title effect, 4K Vista backdrop, GuiMixin & PanoramaMixin)
```

## 3. Public API vs. Internal Package Discipline

- **`io.github.richasy.rodel.ui.api.*`** (`layout`, `theme`, `motion`, `scene`, `widget`, `state`): Stable public SDK surface (`FlexAlign`, `Justify`, `TrackSize`, `Size2f`, structured `UiTheme` token records + builder, unified token-driven `Button` styles, extensible `DrawCommand.Custom(EffectId, Object payload)`).
- **`io.github.richasy.rodel.ui.internal.*`**: Non-exported internals (`TaffyLayoutEngine`, `TaffyStyleMapper`, hit-testing internals). Enforced via ArchUnit.
- **`io.github.richasy.rodel.ui.fabric.api.*`**: Public client hosts (`RodelScreen`, `RodelContainerScreen<T>`, `CustomEffectHandler`, `RodelUiApi`).
- **`io.github.richasy.rodel.ui.fabric.internal.*`**: `GpuResourceRegistry`, RenderPearl SPIR-V pipelines, paged FreeType atlas, minimal `GuiRendererMixin`.

## 4. Dual-Reviewer Foundation Refactoring Backlog

Derived from independent architecture audits by `gemini-4-neon` and `gpt-6.2-astra` against v0.7.4:

### P0 — Close ABI Leaks, Resource Lifetimes & Correctness Bugs
1. **Encapsulate Taffy**: Replace `api "dev.vfyjxf:taffy"` with `implementation`, introduce framework-owned layout enums/value types, remove mutable `UiNode.style()` escape hatch.
2. **Decouple Title VFX from `:core` & reusable canvas**: Replace `DrawCommand.PosterTitle3D` & `Atmosphere` with extensible `DrawCommand.Custom(EffectId, payload)` + `CustomEffectRegistry`; keep ordinary screens independent of title-screen shaders.
3. **Fix FreeType atlas rollover & native cleanup**: Page-own `1024x1024 R8_UNORM` atlas textures so mid-frame rollover never closes an `atlasView` referenced by already-queued quads; release `FT_Face`, `FT_Library`, and `MemoryUtil` buffers cleanly on shutdown; add cross-platform font fallbacks beyond `WINDIR`.
4. **Unify paint & hit-testing geometry**: Apply `VisualStyle` transforms and clip bounds consistently across painting, hover, press, and pointer release without triggering layout.
5. **Project real Minecraft permissions & callbacks**: Reflect actual multiplayer/Realms enabled state and restriction tooltips in `RodelTitleScreen` rather than hardcoded `enabled = true`.

### P1 — Unify Theme/Widgets, Eliminate Static Singletons & Split SDK Runtime
1. **Structured `UiTheme` + Unified Token-Driven Button**: Split the 34-field flat `UiTheme` into semantic sub-records (`Palette`, `SurfaceTokens`, `SemanticTokens` including `critical`, `Metrics`) with a builder; unify `BevelButton` + `EditorialButton` interaction state machine and eliminate all hardcoded hex ARGB colors in widgets and `UiRoot` tooltips.
2. **Replace 5 static GPU singletons** (`RodelFontEngine`, `AcrylicBlurEngine`, `StylizedBackdropRenderer`, `PosterTitle3DRenderer`, `RodelPipelines`) with an instance-owned `GpuResourceRegistry` tied directly to `GuiRenderer` lifecycle.
3. **Extract `RodelScreen` & `RodelContainerScreen<T>` hosts** and split `:fabric` into `:rodel-ui-fabric-runtime` (embeddable SDK) + `:rodel-ui-overhaul` (optional vanilla overhaul).

### P2 — Automated Quality & Architecture Gates (Java 25 + Gradle 9 + Loom)
1. Promote compiler warnings (`-Xlint:all,-processing,-serial -Werror`).
2. Add **JSpecify (`@NullMarked`) + Error Prone + NullAway** on pure-Java modules and annotated SDK packages.
3. Add **ArchUnit** structural tests in JUnit enforcing zero Taffy leakage, zero MC imports in pure modules, zero `internal` leakage, and zero runtime-to-overhaul dependencies.
4. Add **Spotless** for deterministic formatting and `maven-publish` for external mod consumption.


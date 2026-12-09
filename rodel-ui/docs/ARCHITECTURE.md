# Architecture — Rodel.MinecraftUI

## 1. Architectural Style (Strategic Boundaries, No Tactical DDD)

`Rodel.MinecraftUI` is a **60–240 FPS retained-mode GPU UI engine**, not an enterprise CRUD backend.

- **Adopt strategic boundaries & Anti-Corruption Layers (ACL)**:
  - Separate the reusable UI engine (`:core`), the RenderPearl/Fabric runtime SDK, pure-Java screen ViewModels/Views, and opinionated vanilla-screen overhauls.
  - Project Minecraft's real domain state (permissions, `OptionInstance`, `WorldList`, `AbstractContainerMenu`, `Slot`) through thin client adapters rather than cloning Minecraft's business models.
  - Wrap third-party libraries (`dev.vfyjxf:taffy`) behind framework-owned types so internals can be swapped without breaking consumers.
- **Reject tactical DDD**: Do **not** add Aggregates, Repositories, Domain Services, or Domain Event buses to scene graph traversal, spring physics, or vertex generation.
- **Canonical pattern**: **Layered Hexagonal Ports & Adapters + Retained Scene Graph + Immutable Display List (`DrawCommand`) + Unidirectional Presentation Model (`*State` → `*View`)**.

## 2. Implemented 4-Module Production SDK Architecture

External MC 26.3 mods (such as `HearthAndHarvest`) depend solely on `:core` and `:fabric-runtime` (`rodel-minecraft-ui-runtime`, published via `maven-publish`) with **zero vanilla TitleScreen or Panorama mixins**, while `:fabric` remains an optional vanilla-interface overhaul:

```
:core                      (Pure Java 25 · @NullMarked + NullAway + Error Prone;
                            `implementation` taffy — ZERO Taffy types in public API; ArchUnit enforced)
    ▲
    ├── :fabric-runtime    (`api :core` · mod id `rodel_ui_runtime` · `maven-publish`;
    │                       RenderPearl Vulkan/OpenGL core pipelines, multi-page FreeType + Fluent TTF,
    │                       SDL 3.4 InputMapper, `RodelScreen`, `RodelScreenHost`,
    │                       CustomEffectRegistry, GpuResourceRegistry; ZERO vanilla screen Mixins)
    │
    └── :screens           (Pure Java 25 · @NullMarked + NullAway + Error Prone;
                            vanilla screen `*State` + `*View` + headless JUnit & ArchUnit tests)
            ▲
            └── :fabric    (Optional vanilla overhaul mod `rodel_ui`; depends on `:fabric-runtime` + `:screens`;
                            owns `RodelTitleScreen`, `TitlePipelines`, `TitleEffectsRegistrar`,
                            3D Poster Title effect, 4K Vista backdrop, `GuiMixin` & `PanoramaMixin`)
```

## 3. Package Boundaries & Automated Enforcement

- **`:core` (`io.github.richasy.rodel.ui.core.*`)**: Framework-owned layout types (`FlexAlign`, `Justify`, `TrackSize`, `Size2f`, `LayoutConstraint`) with ceiling-rounded intrinsic leaf measurements in `TaffyLayoutEngine` (preventing sub-pixel truncation), stacked `OverlayHost` (anchored popups with auto-flip, light-dismiss, modal scrim & focus-trapping), pure-Java `PlatformServices` (clipboard, hardware cursors, IME bounds) and `ShortcutRegistry`, desktop control library (`TextInput`/`SearchBox` with selection/clipboard/CJK IME, `SegmentedControl`, `ComboBox` with single left selection indicator, `Checkbox`, `NavRail`, `TabStrip` with flush-start editorial mode, `ModalDialog`, `Flyout`, `SettingRow` translucent floating cards, `SettingGroupCard`, `Badge`, `InfoBar`, `KeybindRecorder`, `ImageView`, `ProgressBar`, `EmptyState`, `Slider`, `ToggleSwitch`, critically-damped smooth inertial `ScrollArea`, `BevelButton` including `SUBTLE_CRITICAL` ghost destructive icons, `EditorialButton`, harmonized disabled-state grammar across all controls), structured `UiTheme` token records (`SemanticPalette`, `EditorialCtaPalette`, strict `0f` 90° corners, monochrome Warm Ivory Dark / Neutral-Cool Porcelain & Obsidian Light palettes), extensible `DrawCommand.Reveal` (Win10 Fluent Reveal Highlight), `DrawCommand.Custom` & `DrawCommand.Texture`, and unified transformed paint/hit-test geometry with live scroll-synced hover updates. `UiNode.taffyStyle()` is strictly package-private inside `core.layout`.
- **Additional v0.3 Theme Palettes in `:core`**: `HudPalette` (frosted HUD chrome, vitals, boss bars, telemetry), `DebugPalette` (F3 metric cards, 5 performance charts, profiler donut), and `ContainerPalette` (14 mineral/material tokens driving workstation-specific dual-tone ambient auras, inlaid top crown rails, and 1px SDF engraved motifs across Dark, Light, and High-Contrast themes).
- **`:fabric-runtime` (`io.github.richasy.rodel.ui.mc.api.*`, `render.*`, `font.*`, `config.*`, `adapter.*`)**: Public client hosts (`RodelScreen`, `RodelScreenHost` with frame-0 animation clock hygiene) with MC 26.3 SDL 3.4 `TextInputManager`/`PreeditEvent` IME, `CursorTypes`, `TextureRegistry`, single-draw-call batched `rodel_reveal` SPIR-V pipeline (`RevealRenderState`), 4-level Dual-Kawase progressive blur (`rodel_progressive_blur.fsh` supporting `FULLSCREEN_EXPAND` & `FULLSCREEN_DISSOLVE` bidirectional curtain transitions + deferred resize target retirement), `GpuResourceRegistry` tied to `GuiRenderer.close()`, `CustomEffectRegistry`, non-destructive multi-page FreeType 2 + Fluent TTF atlas (`RodelFontEngine`, `MAX_ATLAS_PAGES = 8`, local 3-weight **MiSans** discovery across `config/rodel-ui/fonts` and user/system font dirs without JAR bundling, `Segoe UI` + `msyh` + full 145-language script fallbacks) with deterministic native `FT_Done_*` / `MemoryUtil.memFree` cleanup, and engine-only mixins (`rodel_ui_runtime.mixins.json`).
- **`:fabric` (`io.github.richasy.rodel.ui.mc.*`)**: Optional vanilla-screen overhaul mod (`rodel_ui`) covering all **70 regular built-in MC 26.3 screens**, **all built-in UI-widget In-Game HUD overlays** (`mc/hud/*` + 3D micro-relief `mc/hud/vitals/*` registered via Fabric `HudElementRegistry` plus targeted mixins for `DebugScreenOverlay`, `ToastManager`, `NowPlayingToast`, and `Hud.extractSavingIndicator`), and **all 23 vanilla `AbstractContainerScreen` workstations** (`mc/container/*`, pluggable `ContainerCatalogRegistry` SPI, architectural `TooltipRenderUtilMixin`/`ClientTextTooltipMixin`, and zero-texture GPU SDF `ContainerOrnamentPipelines` / `ContainerOrnamentCustomEffect` / `rodel_container_ornament.fsh`), gated per-category via `RodelUiConfig` (`config/rodel-ui.json`) and `RodelOverhaulConfig` (`config/rodel-ui-screens.json`), alongside `FullscreenFrostedScreen`, `RodelBackdropScreen`, `RodelTitleScreen`, `render/diorama/*`, `TitlePipelines`, `TitleEffectsRegistrar`, `GuiMixin`, and `PanoramaMixin`.

## 4. Automated Quality & Architecture Gates (Completed P0–P2)

1. **P0 — ABI Encapsulation, Extensibility & Resource Lifetimes**: Taffy hidden behind `implementation` + framework enums/value types; `DrawCommand.Custom` + `CustomEffectRegistry`; unified transformed hit-testing & clipping; real MC multiplayer/Realms permission projection; non-destructive multi-page FreeType atlas with full native release + centralized `GpuResourceRegistry`.
2. **P1 — Token-Driven Design System & 4-Module SDK Split**: `SemanticPalette` + `EditorialCtaPalette` in `UiTheme` with zero hardcoded widget hex literals; shared `AbstractButtonNode`; `:fabric-runtime` (`rodel_ui_runtime`) split cleanly from `:fabric` (`rodel_ui`) with `RodelScreen`, `RodelScreenHost`, `TitlePipelines`, and `maven-publish`.
3. **P2 — Automated Static Analysis & Structural Guardrails**:
   - Strict compiler warnings as errors (`-Xlint:all,-processing,-serial,-classfile,-this-escape -Werror`) across all 4 modules.
   - **JSpecify (`@NullMarked` + `@Nullable`) + Error Prone 2.53.0 + NullAway 0.14.4** across every package in `:core` and `:screens`.
   - **ArchUnit 1.5.1** JUnit tests (`CoreArchitectureTest`, `ScreensArchitectureTest`, `ModuleBoundaryArchitectureTest`) enforcing zero Taffy leakage, pure-Java purity, MVVM separation, and `:fabric-runtime` isolation from vanilla overhaul code/mixins.
   - **Spotless 8.12.0** deterministic formatting hygiene (`spotlessCheck` / `spotlessApply`).


# Architecture — Rodel Minecraft UI

## Layered Dependency Rules (Enforced at Compile Time)

```
:fabric  ──▶  :screens  ──▶  :core  ──▶  dev.vfyjxf:taffy (pure Java Flexbox/Grid)
```

1. **`:core` (`io.github.richasy.rodel.ui.core.*`)**
   - **Never imports Minecraft, Fabric, LWJGL, or screen-specific types.**
   - Separates five orthogonal subsystems:
     - **Geometry & Layout (`layout`)**: `TaffyLayoutEngine` computes Flexbox/Grid rectangles only when `layoutDirty` or viewport dimensions change. Steady-state rendering performs zero layout work.
     - **Motion & Choreography (`motion`)**: `SpringMotion` (fixed-substep damped harmonic oscillator), `TweenMotion`, `ThemeTransition`, and `MotionController` drive compositor-only `VisualStyle` (`offsetX`, `offsetY`, `opacity`) and theme color interpolation without ever dirtying layout.
     - **Display List (`scene`)**: Widgets emit immutable `DrawCommand` values to `SceneCanvas`. Headless unit tests inspect `RecordingCanvas` commands directly without a GPU.
     - **Theme Tokens (`theme`)**: Immutable `UiTheme` records (`LIGHT`, `DARK`, `HIGH_CONTRAST`) support `.withAccent(...)` / `.withCornerRadius(...)` overrides for sibling mods and `UiTheme.lerp(...)` for smooth theme transitions.
     - **Reusable Widgets (`widget`)**: Pure self-contained controls composed via the `Ui` fluent DSL.

2. **`:screens` (`io.github.richasy.rodel.ui.screens.*`)**
   - **Never imports Minecraft or Fabric.**
   - Splits each screen into:
     - `*State` (ViewModel holding screen data, reactive `Signal`s, and action descriptors), and
     - `*View` (pure declarative composition across responsive density breakpoints + entrance choreography).
   - Every screen layout invariant (zero overlap, panel containment, responsive breakpoints, entrance settling) is verified in milliseconds via JUnit before launching Minecraft.

3. **`:fabric` (`io.github.richasy.rodel.ui.mc.*`)**
   - **L0 Vulkan Renderer (`render`)**:
     - `SurfaceSdfPipeline` (`rodel_surface.{vsh,fsh}`): single-quad SDF rounded/sharp surface with vertical material sheen, crisp border, RMCL 4-edge shallow micro-bevel, and top-left architectural glint. All shape attributes travel in vertex attributes so `GuiRenderer` automatically batches every surface on screen into one Vulkan draw call.
     - `ShadowSdfPipeline` (`rodel_shadow.{vsh,fsh}`): Evan Wallace analytical Gaussian outer/inset box shadow with cutout interior and zero extra FBOs.
     - `GradientRenderState`: horizontal/vertical 4-corner backdrop readability gradients on vanilla `RenderPipelines.GUI`.
     - `RenderPearlCanvas`: translates `DrawCommand`s (including nested `PushTransform` offset/opacity stacks and scissor clipping) into `GuiElementRenderState` submissions, with automatic vanilla-quad fallback if shader compilation fails.
   - **Thin Vanilla Adapters (`adapter` + `mixin`)**:
     - Kept to the bare minimum (currently 4 Mixins total).
     - Preserves original Minecraft `Button` callbacks, enabled states, tooltips, and permissions; falls back cleanly to vanilla screens whenever third-party mods inject incompatible non-button widgets or custom renderables.

## Extending to New Screens & Sibling Mods

- **Adding a new vanilla screen overhaul** (e.g., Settings, Worlds, Workstations):
  1. Add a pure-Java `*State` + `*View` + JUnit layout tests under `:screens`.
  2. Add a thin `*Adapter` under `:fabric/adapter` that binds real Minecraft data (`OptionInstance<?>`, `WorldList`, `AbstractContainerMenu` + real `Slot` coordinates) to `*State`.
- **Reusing the framework from another mod** (e.g., `HearthAndHarvest`, `Rodel AI`, `BetterTools`):
  - Depend on `:core` and `RenderPearlCanvas` without enabling vanilla screen adapters, optionally deriving a custom `UiTheme` via `RodelThemes.DARK.withAccent(...)`.

# Rodel Minecraft UI

A Vulkan-first, declarative Minecraft UI framework and RMCL-aligned interface overhaul for **Minecraft 26.3+ / Fabric / Java 25**.

## Design Goals

- **Vulkan-native rendering on Mojang RenderPearl**: Built strictly on `com.mojang.renderpearl` (`RenderPipeline`, ShaderC GLSL → SPIR-V, `GuiElementRenderState`), with zero OpenGL calls and zero native binary bloat (~350 KB total JAR).
- **Strict layered architecture**: Framework core (`:core`), screen presentation (`:screens`), and Minecraft/Vulkan integration (`:fabric`) are isolated at compile time so business logic, layout calculation, animation, and GPU rendering never couple.
- **First-class motion & animations**: Interruptible damped-spring physics (`SpringMotion`), Fluent easing curves (`TweenMotion`), smooth `ThemeTransition` color cross-fades, and compositor-only `VisualStyle` offsets/opacity that never trigger layout recomputation.
- **RMCL visual language**: Light, Dark, and High-Contrast semantic palettes matching Rodel Minecraft Launcher (Sprout) — crisp 1px borders, shallow 4-edge micro-bevels, top-left architectural glints, analytical Gaussian drop shadows, continuous-line vector icons, and 8× oversampled linear-filtered system typography.

## Module Structure

```
Rodel.MinecraftUI/
├── core/      Pure Java 25 UI framework (zero Minecraft imports)
│              ├── scene/    Backend-agnostic Display List (DrawCommand, SceneCanvas)
│              ├── theme/    Immutable RMCL Design Tokens + live theme interpolation
│              ├── state/    Reactive Signal<T>
│              ├── motion/   Easing, SpringMotion, TweenMotion, ThemeTransition, MotionController, VisualStyle
│              ├── layout/   Taffy-Java (CSS Flexbox & Grid) engine, UiNode, UiRoot
│              ├── input/    Pointer/keyboard focus routing & InputMode discipline
│              └── widget/   Reusable controls (Box, SurfacePanel, BevelButton, Label, IconView, ToggleSwitch, Slider, ScrollArea, Divider, Ui DSL)
├── screens/   Pure Java 25 screen ViewModels & declarative Views (zero Minecraft imports)
│              └── title/    TitleAction, TitleScreenState, TitleScreenView (wide / compact / dense + entrance choreography)
└── fabric/    Minecraft 26.3 Fabric client mod (only 4 thin Mixins)
               ├── render/   RenderPearl Vulkan SDF Surface & Shadow pipelines (GLSL -> SPIR-V), GradientRenderState, RodelIcons, RenderPearlCanvas
               ├── font/     System font bridge & linear-filtered atlas sampling
               ├── config/   Atomic config/rodel-ui.json persistence
               └── adapter/  Thin Vanilla TitleScreen adapter with graceful third-party fallback
```

## Building & Verification

Requires **JDK 25** (`JAVA_HOME` set to JDK 25):

```powershell
# 1. Run pure-Java headless unit tests (:core + :screens) and build the Fabric mod JAR
.\gradlew.bat :core:test :screens:test :fabric:jar

# 2. Run real Minecraft 26.3 Vulkan E2E Client GameTest (with Vulkan validation layers)
.\gradlew.bat :fabric:runClientGameTest

# 3. Launch interactive Minecraft 26.3 Vulkan client
.\gradlew.bat :fabric:runClient
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for full architectural boundaries and extension points.

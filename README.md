# Rodel Minecraft UI

A Vulkan-first, declarative Minecraft UI framework and RMCL-aligned interface overhaul for **Minecraft 26.3+ / Fabric / Java 25**.

## Design Goals

- **Vulkan-native rendering on Mojang RenderPearl**: Built strictly on `com.mojang.renderpearl` (7 custom GLSL → SPIR-V `RenderPipeline`s, zero OpenGL calls, zero native binary bloat, zero Vulkan object leaks verified under `--vulkanValidation`).
- **Device-pixel FreeType 2 Vulkan font engine**: Uses Minecraft's bundled LWJGL FreeType 2 + a dynamic 1024×1024 `R8_UNORM` Vulkan atlas with Light Auto-Hinting, horizontal kerning, multi-weight faces (`Regular` / `SemiBold` / `Bold`), and unified Latin + CJK baseline alignment.
- **True Dual-Kawase frosted glass & analytic SDF vector icons**: Offscreen 3-pass Vulkan Dual-Kawase blur blurs the live 3D Panorama/world behind Acrylic panels while keeping the open world sharp; icons use analytic SDF capsules/rings with resolution-independent `fwidth` antialiasing.
- **Real-time procedural 3D sculpted stone poster title**: Generates a 7,668-vertex beveled stone & moss 3D mesh for `MINECRAFT` (with carved Creeper-face `'A'` and 3D `JAVA EDITION` plaque) rendered live into a 2× supersampled Vulkan target with `D32_FLOAT` depth, directional sunlight, golden specular sweep, and spring cursor parallax.
- **Strict layered architecture + first-class motion + DevTools**: Compile-time isolated `:core`, `:screens`, and `:fabric` modules; interruptible `SpringMotion` / `TweenMotion` / `ThemeTransition` / compositor-only `VisualStyle`; hot-reloadable `config/rodel-ui-tokens.json`; `F8` live layout variant switching (`CINEMATIC_HORIZON` / `EDITORIAL_GLASS_RAIL` / `ARCHITECTURAL_DOCK`) and `F9` built-in visual box-model Inspector.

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

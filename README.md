# Rodel Minecraft UI

A Vulkan-first, declarative Minecraft UI framework and typography-driven interface overhaul for **Minecraft 26.3+ / Fabric / Java 25**.

## Design Goals

- **Vulkan-native rendering on Mojang RenderPearl**: Built strictly on `com.mojang.renderpearl` (11 custom GLSL → SPIR-V `RenderPipeline`s, zero OpenGL calls, zero native binary bloat, zero Vulkan object leaks verified under `--vulkanValidation`).
- **Device-pixel FreeType 2 Vulkan font & Microsoft Fluent Icons engine**: Uses Minecraft's bundled LWJGL FreeType 2 + a dynamic 1024×1024 `R8_UNORM` Vulkan atlas with Light Auto-Hinting, horizontal kerning, multi-weight faces (`Regular` / `SemiBold` / `Bold`), cross-platform MIT-licensed **Microsoft Fluent System Icons** (`FluentSystemIcons-Regular.ttf` / `FluentSystemIcons-Filled.ttf`), and real glyph ink-span (`capTop`/`descBot`) vertical centering for 0.0 px optical icon-text alignment across Latin and CJK scripts.
- **4-Level Progressive Variable-Radius Blur & 4K Living Parallax Vista**: Computes a 4-level Dual-Kawase pyramid (`0px → 4px → 12px → 30px`) composited via a quintic variable-radius shader (`rodel_progressive_blur`) that smoothly transitions from creamy frosted glass behind the left sidebar to razor-sharp 4K (`3840×2560`, 4-tap RGSS filtered) stylized alpine-fjord key art (`F7` toggles between 4K stylized vista and vanilla 3D panorama).
- **Bold-Cracked 16× SSAA Beveled 3D Carved-Stone Poster Title**: Generates a 13,614-vertex watertight 45°-beveled 3D limestone mesh for `MINECRAFT` (with carved Creeper-face `'A'`, chunky Minecraft stone-brick cracks, textured dark-basalt 3D extrusions with contact AO, and floating 3D `JAVA EDITION` letters) rendered into a `2880×840` Vulkan target with `D32_FLOAT` depth and resolved via pure 16-tap RGSS supersampling (`rodel_poster_resolve`, zero fake drop-shadow, zero jaggies).
- **Two Curated Title Styles + Rich Spring Choreography + DevTools**: Compile-time isolated `:core`, `:screens`, and `:fabric` modules; interruptible `SpringMotion` / `TweenMotion` / `ThemeTransition` / `EditorialNavGroup` magnetic gliding active rail / staggered entrance choreography; hot-reloadable `config/rodel-ui-tokens.json`; `F7` backdrop switch, `F8` / utility-button switch between **`SIDEBAR`** (top-anchored logo, 100% open 4K vista) and **`CENTERED`** (giant monument logo), and `F9` visual box-model Inspector.

## Module Structure

```
Rodel.MinecraftUI/
├── core/      Pure Java 25 UI framework (zero Minecraft imports)
│              ├── scene/    Backend-agnostic Display List (DrawCommand, SceneCanvas)
│              ├── theme/    Immutable Design Tokens + live theme interpolation
│              ├── state/    Reactive Signal<T>
│              ├── motion/   Easing, SpringMotion, TweenMotion, ThemeTransition, MotionController, VisualStyle
│              ├── layout/   Taffy-Java (CSS Flexbox & Grid) engine, UiNode, UiRoot
│              ├── input/    Pointer/keyboard focus routing & InputMode discipline
│              └── widget/   Reusable controls (Box, SurfacePanel, BevelButton, EditorialButton, Label, IconView, ToggleSwitch, Slider, ScrollArea, Divider, Ui DSL)
├── screens/   Pure Java 25 screen ViewModels & declarative Views (zero Minecraft imports)
│              └── title/    TitleAction, TitleLayoutVariant, TitleScreenState, TitleScreenView (MONUMENT_CENTER / SWISS_EDITORIAL / GALLERY_STAGE + entrance choreography)
└── fabric/    Minecraft 26.3 Fabric client mod (minimal Mixins)
               ├── render/   RenderPearl Vulkan SDF Surface/Shadow/Icon/Atmosphere/Dual-Kawase Acrylic & 3D Poster pipelines (GLSL -> SPIR-V), RenderPearlCanvas
               ├── font/     Device-pixel FreeType 2 Vulkan font engine & optical cap-height centering
               ├── config/   Atomic config/rodel-ui.json & hot-reloadable config/rodel-ui-tokens.json
               └── adapter/  Thin Vanilla TitleScreen adapter with graceful third-party fallback & F9 Inspector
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

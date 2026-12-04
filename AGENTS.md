# AGENTS.md — Rodel.MinecraftUI

> **Rodel.MinecraftUI** is a long-term maintained, RenderPearl-native (Vulkan 1.4 & OpenGL 3.3), declarative Java 25 UI framework and vanilla interface overhaul for **Minecraft 26.3+ / Fabric**.

Read this file first at the start of every session. Detailed operating commands live in the single canonical runbook [`docs/RUNBOOK.md`](docs/RUNBOOK.md); architecture contracts live in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md); visual & interaction craft rules live in [`docs/DESIGN_PRINCIPLES.md`](docs/DESIGN_PRINCIPLES.md); hard-won MC 26.3 / RenderPearl / SDL 3.4 pitfalls live in [`.github/instructions/pitfalls.instructions.md`](.github/instructions/pitfalls.instructions.md).

## Architectural Paradigm (Settled — Do Not Re-litigate)

- **Strategic boundaries yes; tactical DDD no**: Use **Layered Hexagonal Ports & Adapters + Retained Scene Graph + Immutable Display List (`DrawCommand`) + Unidirectional Presentation Model (`*State` → `*View`)**. Do NOT introduce DDD aggregates, repositories, domain services, or event buses into the 60–240 FPS UI render loop.
- **Anti-Corruption Ownership**:
  - Minecraft owns world saves, permissions, multiplayer policy, `OptionInstance`, `AbstractContainerMenu`, and `Slot`s; thin client adapters project real enabled states, tooltips, and callbacks into pure-Java `*State` ViewModels.
  - Third-party layout libraries (`dev.vfyjxf:taffy`) are **internal implementation details** of `:core` layout solving; never leak third-party types into public framework APIs.
  - Reusable framework runtime (`:core` + `:fabric-runtime` target) must remain completely decoupled from opinionated vanilla-screen overhauls (Title Screen, 3D Poster Logo, Panorama replacement, vanilla screen Mixins).

## Hard Engineering Invariants

1. **RenderPearl-only GPU baseline**: Target Minecraft 26.3+ `com.mojang.renderpearl` exclusively (all GLSL `#version 330` shaders with `GL_ARB_separate_shader_objects` and explicit `layout(location = N)` compiled through Mojang's ShaderC SPIR-V pipeline). Never introduce raw `GL11`/`GL30`, NanoVG, Skia, or CEF binaries. Every shader and offscreen pass must work identically across **both Vulkan and OpenGL RenderPearl backends**.
2. **Strict compile-time layering (enforced by ArchUnit)**:
   - `:core`: 100% pure Java 25 (`@NullMarked` + NullAway + Error Prone); `dev.vfyjxf:taffy` is `implementation`-scoped and strictly encapsulated inside `io.github.richasy.rodel.ui.core.layout`; zero Minecraft, Fabric, LWJGL, or screen-specific imports.
   - `:screens`: 100% pure Java 25 (`@NullMarked` + NullAway + Error Prone); zero Minecraft, Fabric, or Taffy imports; separate `*State` (ViewModel) from `*View` (declarative composition).
   - `:fabric-runtime`: Reusable embeddable MC 26.3 / Fabric SDK (`rodel_ui_runtime`, `maven-publish`); owns `RodelScreen`, `RodelScreenHost`, core RenderPearl SPIR-V pipelines (`RodelPipelines`), `GpuResourceRegistry`, `CustomEffectRegistry`, multi-page FreeType 2 + Fluent icon atlas (`RodelFontEngine`), SDL 3.4 `InputMapper`, atomic config, and engine-only mixins (ZERO vanilla TitleScreen / Panorama mixins).
   - `:fabric`: Optional vanilla-screen overhaul mod (`rodel_ui`) depending on `:fabric-runtime` + `:screens`; owns `RodelTitleScreen`, `TitlePipelines`, `TitleEffectsRegistrar`, 3D Poster Title, 4K Vista backdrop, `GuiMixin`, and `PanoramaMixin`.
3. **Zero-recompute motion & unified geometry**:
   - Never trigger Taffy layout recomputation during per-frame animations; drive motion via `core.motion` (`SpringMotion`, `TweenMotion`, `ThemeTransition`, `VisualStyle`).
   - Paint and pointer hit-testing must agree on transformed bounds and clipping.
   - Always snap animations instantaneously in High-Contrast or reduced-motion mode.
4. **Theme-token purity**:
   - Never hardcode literal ARGB hex colors inside reusable widgets (`:core/widget`) or `UiRoot` tooltips; all visual colors, surfaces, borders, semantic accents (`critical`/`danger`), and corner radii must resolve from `UiTheme` so `.withAccent(...)`, Light/Dark transitions, High-Contrast, and `config/rodel-ui-tokens.json` hot-reload work universally.
5. **GPU & native resource hygiene**:
   - Every allocated `GpuTexture`, `GpuTextureView`, `GpuBuffer`, FreeType `FT_Face`/`FT_Library`, and `MemoryUtil` direct buffer must have an explicit owner and deterministic release on shutdown (`--vulkanValidation` must report **0 leaks**).
   - Never close or recreate an atlas texture/view mid-frame while queued `GuiElementRenderState` draws in the same frame still reference it.
6. **Input fidelity**:
   - Never assume GLFW constants in MC 26.3; all mouse buttons and keyboard scancodes must pass through `InputMapper` (MC 26.3 uses **SDL 3.4**: `MOUSE_BUTTON_LEFT = 1`, USB HID scancodes `KEY_F7 = 64`, `KEY_F8 = 65`, `KEY_F9 = 66`, `MOD_SHIFT = 3`).
7. **Design fidelity**:
   - Follow [`docs/DESIGN_PRINCIPLES.md`](docs/DESIGN_PRINCIPLES.md) strictly: Living Game UI cohesion (never sterile boxed admin panels), monochrome Warm Ivory (Dark) / Deep Obsidian (Light) accents (zero arbitrary green), strict unified **90° sharp corners (`cornerRadius = 0`) everywhere**, pixel-exact left plumb-line alignment, edge-flush scrollbars (`right(0f)`), inline `←` Back icon beside page titles, borderless expanding/retracting full-screen progressive blur over a shared continuous vista clock, translucent floating cards with tightly localized Win10 Fluent Reveal (`64–76px` adjacent-only borders), zero duplicate row icons, overflow-only multi-line tooltips, critically-damped smooth inertial scrolling, modpack-ready single-row filter toolbars (never wrapping chip walls), Selection Indicator bars reserved strictly for `selected == true` items, and zero-latency per-item hover animations (never cross-item rolling bars).

## Workflow, Verification & Branch Rules

- **Offline fast gate (run after every code change)**:
  `.\gradlew.bat spotlessCheck :core:test :screens:test :fabric:test :fabric-runtime:jar :fabric:jar` (JDK 25; `-Xlint:all -Werror`, Error Prone + NullAway `@NullMarked`, ArchUnit module-boundary guardrails, Spotless formatting, 0 errors/warnings).
- **Real Vulkan E2E gate (run before pushing or installing a trial JAR)**:
  `.\gradlew.bat :fabric:runClientGameTest` (runs with `--graphicsBackend vulkan --vulkanValidation`, verifies all SPIR-V pipelines, real SDL 3.4 input, and **0 Vulkan shutdown leaks**).
- **Visual inspection gate**: Any rendering, shader, font, icon, or layout change must be visually inspected via real rendered screenshots and zoomed pixel crops before sign-off.
- **Integration gate**: Never merge directly into `main` without explicit user behavior review and approval. Work on feature branches and keep commits clean and atomic.
- **Continuous improvement**: Whenever a real run reveals a non-obvious MC 26.3, RenderPearl, GLSL, FreeType, or SDL 3.4 failure mode, fix the root cause, add a focused regression test, and append a concise DO/DON'T rule to `.github/instructions/pitfalls.instructions.md`.
- **Language**: Write all repository source code, comments, commit messages, and repository documentation in **English**; communicate with the user and author user-facing review HTML reports in **Chinese**.


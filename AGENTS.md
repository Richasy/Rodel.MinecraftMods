# AGENTS.md — Rodel.MinecraftUI

## Core Architectural Invariants

1. **Vulkan-only rendering baseline**: Target Minecraft 26.3+ `com.mojang.renderpearl` exclusively. Never introduce OpenGL (`GL11`/`GL30`, NanoVG, `GlTexture`) or heavy native UI binaries (Skia/CEF). All custom GUI shaders must be GLSL `#version 330` with `GL_ARB_separate_shader_objects` and explicit `layout(location = N)` compiled via RenderPearl's ShaderC SPIR-V pipeline.
2. **Strict compile-time layering**:
   - `:core` must remain 100% pure Java with zero Minecraft/Fabric/screen-specific imports.
   - `:screens` must remain 100% pure Java with zero Minecraft/Fabric imports; keep business ViewModels (`*State`) separate from declarative composition (`*View`).
   - `:fabric` owns only the RenderPearl Vulkan backend (`render`), font/config bridges, and thin Vanilla Screen adapters (`adapter`, minimal Mixins).
3. **Motion discipline**: Never trigger Taffy layout recomputation during per-frame animations. Drive entrances, micro-interactions, and theme cross-fades through `core.motion` (`SpringMotion`, `TweenMotion`, `ThemeTransition`, `VisualStyle` compositor transforms). Always snap instantly in High-Contrast or reduced-motion mode.
4. **Vanilla compatibility**: Never duplicate Minecraft's business models (`OptionInstance`, `WorldList`, `AbstractContainerMenu`, `Slot`). Project real vanilla data/callbacks into `:screens` ViewModels and gracefully fall back to vanilla rendering when third-party mods attach unsupported controls.
5. **Verification gates**:
   - Offline fast gate: `.\gradlew.bat :core:test :screens:test :fabric:jar` (0 warnings, 0 errors).
   - Real Vulkan E2E gate: `.\gradlew.bat :fabric:runClientGameTest` (runs with `--graphicsBackend vulkan --vulkanValidation`, verifies SPIR-V pipelines, layout containment, real callbacks, and captures visual screenshots).
6. **Language**: Keep all repository source code, comments, commit messages, and documentation in English.

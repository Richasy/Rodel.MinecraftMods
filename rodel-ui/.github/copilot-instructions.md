# GitHub Copilot Instructions — Rodel.MinecraftUI

Follow [`AGENTS.md`](../AGENTS.md) as the authoritative engineering constitution for this repository.

## Mandatory Pre-Edit Checks

1. Read `docs/ARCHITECTURE.md` before adding new modules, public APIs, widgets, or RenderPearl pipelines.
2. Read `docs/DESIGN_PRINCIPLES.md` before changing any layout, button style, typography, tooltip, blur, icon, or 3D logo shader.
3. Read `.github/instructions/pitfalls.instructions.md` before touching GLSL shaders, FreeType atlas packing, RenderPearl UVs, or MC 26.3 input handlers.
4. Use `docs/RUNBOOK.md` as the single source of truth for JDK 25 environment setup, Gradle commands, Vulkan validation checks, and RMCL trial deployment.

## Non-Negotiable Rules

- **Zero Minecraft/Fabric imports** in `:core` and `:screens`.
- **No third-party type leakage**: Do not expose `dev.vfyjxf.taffy.*` types in new public APIs (migrate existing signatures behind framework-owned layout types).
- **No hardcoded widget colors**: Resolve all colors, surfaces, borders, critical accents, and radii through `UiTheme`.
- **No raw GLFW constants**: Translate all MC 26.3 SDL 3.4 mouse/key codes through `InputMapper`.
- **No unverified visual claims**: Inspect real Vulkan-rendered screenshots and zoomed crops for every visual/shader change and confirm `0` Vulkan shutdown leaks under `--vulkanValidation`.
- **English in repository artifacts**: Keep all Java code, GLSL shaders, comments, docs, and commit messages in English.

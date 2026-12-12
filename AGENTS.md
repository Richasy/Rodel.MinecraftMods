# Rodel.MinecraftMods Contributor Instructions

> Follow `eng-core` for workflow, review, and worktree gates. This is a Java/Gradle Minecraft mod monorepo (not a Sprout desktop app); in-game UI craft lives in [`rodel-ui/AGENTS.md`](rodel-ui/AGENTS.md) and [`rodel-ui/docs/DESIGN_PRINCIPLES.md`](rodel-ui/docs/DESIGN_PRINCIPLES.md).

## Monorepo Map

| Subproject | Gradle Modules | Mod ID(s) / Role | Key Docs & Local Rules |
|---|---|---|---|
| `rodel-ui/` | `:rodel-ui:{core,screens,fabric-runtime,fabric,worldmap,buildsim-core,buildsim}` | `rodel_ui_runtime`, `rodel_ui`, `rodel_worldmap`, `rodel_buildsim` (`internal`) | [`rodel-ui/AGENTS.md`](rodel-ui/AGENTS.md), [`rodel-ui/.github/instructions/pitfalls.instructions.md`](rodel-ui/.github/instructions/pitfalls.instructions.md), [`rodel-ui/docs/RUNBOOK.md`](rodel-ui/docs/RUNBOOK.md) |
| `hearth-and-harvest/` | `:hearth-and-harvest` | `hearthharvest` (`internal`) — culinary, farming, fishing & aquaculture | [`hearth-and-harvest/docs/ARCHITECTURE.md`](hearth-and-harvest/docs/ARCHITECTURE.md) |
| `seemore/` | `:seemore:{core,vulkan,fabric}` | `seemore` — pure-Vulkan distant voxel & LOD engine | [`seemore/AGENTS.md`](seemore/AGENTS.md), [`seemore/docs/ARCHITECTURE.md`](seemore/docs/ARCHITECTURE.md) |
| `terravista/` | `:terravista` | `terravista` — realistic worldgen & preset cartography | [`terravista/README.md`](terravista/README.md) |
| `launcher-mods/` | `:launcher-mods:{rodel-ai,world-reroll,bettertools}` + `loader-build/` | Companion mods (`rodel_ai`, `worldreroll`, `bettertools`) + multi-loader matrix | [`launcher-mods/COMPATIBILITY.md`](launcher-mods/COMPATIBILITY.md), [`launcher-mods/bundled-targets.props`](launcher-mods/bundled-targets.props), [`launcher-mods/world-reroll/docs/VALIDATION.md`](launcher-mods/world-reroll/docs/VALIDATION.md) |
| `buildSrc/`, `catalog/`, `scripts/` | `buildSrc` (`GenerateCatalogTask`) | Release staging (`stagePrimary264`), external catalog (`Iris-Vulkan`, `Sodium`, `Rodel.Material`, `Fabric API`), `catalog.json` | [`README.md`](README.md), [`catalog/monorepo-entries.json`](catalog/monorepo-entries.json) |

## Shared Toolchain & Gradle Conventions

- **Primary target** (`gradle.properties`): Minecraft `26.4`, Fabric Loader `0.20.1`, Fabric API `0.169.2+26.4`, Fabric Loom `1.19.7`, **JDK 25** (`org.gradle.parallel=true`, `org.gradle.configuration-cache=false`, `-Xmx4G`).
- **Root wrapper only**: Invoke Gradle from the monorepo root (`.\gradlew.bat` / `./gradlew`) using fully qualified module paths (`:rodel-ui:*`, `:seemore:*`, `:launcher-mods:*`).
- **Multi-version/loader matrix**: `launcher-mods/` also compiles historical Fabric/Quilt/Forge/NeoForge targets registered in `launcher-mods/bundled-targets.props`, requiring JDK 21 (ForgeGradle 6 runner) and JDK 17 (Forge 1.20.1 bytecode); `scripts/build-release-matrix.ps1` resolves JDK 25 and JDK 21 automatically.

## Standard Verification Gates

```powershell
# Primary MC 26.4 Fabric offline gate (Spotless, ArchUnit, unit tests, terravista checks, stagePrimary264)
.\gradlew.bat verifyAll --no-daemon --console=plain

# buildSrc catalog generator tests
.\gradlew.bat -p buildSrc test --no-daemon --console=plain

# Targeted RenderPearl Vulkan E2E + leak gates (--graphicsBackend vulkan --vulkanValidation -> 0 leaks)
.\gradlew.bat :rodel-ui:fabric:runClientGameTest --console=plain
.\gradlew.bat :seemore:fabric:runClientGameTest --console=plain

# Full multi-version release matrix & build/release-dist/catalog.json
.\scripts\build-release-matrix.ps1 -ReleaseTag v0.1.0
```

- **Text-only fast path**: Prose-only documentation edits require diff review and `git diff --check`, not Gradle builds or GameTests.

## Hard Monorepo Boundaries

1. **Internal catalog gate**: Entries marked `"internal": true` in `catalog/monorepo-entries.json` (`rodel_buildsim`, `hearthharvest`) stay compiled and tested in `verifyAll` but are excluded from `stagePrimary264` and `generateCatalog`; published entries must never depend on an internal entry.
2. **Subproject constitutions**: Read [`rodel-ui/AGENTS.md`](rodel-ui/AGENTS.md) and [`rodel-ui/.github/instructions/pitfalls.instructions.md`](rodel-ui/.github/instructions/pitfalls.instructions.md) before modifying `rodel-ui/`; read [`seemore/AGENTS.md`](seemore/AGENTS.md) (100% pure-Vulkan, zero OpenGL fallback) before modifying `seemore/`.
3. **Compile-time layering & JAR hygiene**: Preserve ArchUnit module boundaries (`:rodel-ui:core`, `:rodel-ui:screens`, `:seemore:core`, `:seemore:vulkan` stay free of Minecraft/Fabric imports). Never ship test sources, fixtures, or local machine paths inside product JARs; never overwrite JARs inside a running Minecraft instance.
4. **Independent companion mods**: `rodel_ai`, `worldreroll`, and `bettertools` own their own theme settings and compatibility matrix (`launcher-mods/bundled-targets.props`); never add undocumented dependencies or break singleplayer/LAN safety boundaries.
5. **Worktree & integration discipline**: Develop on feature branches or isolated worktrees, keep primary `main` clean, and wait for explicit human behavior review before merging.

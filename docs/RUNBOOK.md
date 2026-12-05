# Runbook — Rodel.MinecraftUI (Canonical Operating Standard)

This is the **single canonical runbook** for building, testing, visually verifying, and trial-deploying `Rodel.MinecraftUI`. Keep it strictly synchronized with actual build commands and paths.

## 1. Environment Prerequisites

- **Target**: Minecraft `26.3`, Fabric Loader `0.19.5`, Fabric API `0.162.0+26.3`, **Java 25**.
- On hosts where the default `JAVA_HOME` is an older JDK, always set JDK 25 explicitly before invoking Gradle:

```powershell
$env:JAVA_HOME = "C:\Users\zrich\.rmcl\dependencies\java\java-runtime-epsilon-windows-x64-b374544c680d\runtime"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
```

## 2. Offline Fast Gate (Quality Gates + 4-Module Packaging)

Run after every code edit across `:core`, `:screens`, `:fabric-runtime`, or `:fabric`:

```powershell
.\gradlew.bat spotlessCheck :core:test :screens:test :fabric:test :fabric-runtime:jar :fabric:jar --console=plain
```

Expected:
- Exit code `0`, zero compiler warnings (`-Xlint:all -Werror`), zero Error Prone / NullAway (`@NullMarked`) violations, zero Spotless formatting violations.
- All unit + ArchUnit architecture guardrail tests pass (`CoreArchitectureTest`, `ScreensArchitectureTest`, `ModuleBoundaryArchitectureTest`).
- Produces both artifacts cleanly:
  - Reusable SDK JAR: `fabric-runtime\build\libs\rodel-minecraft-ui-runtime-0.1.0+26.3.jar` (`rodel_ui_runtime`, `maven-publish`, zero vanilla screen mixins)
  - Vanilla Overhaul JAR: `fabric\build\libs\rodel-minecraft-ui-fabric-0.1.0+26.3.jar` (`rodel_ui`, bundling `:fabric-runtime`, `:core`, `:screens`, `taffy`, Fluent Icons TTFs, and 4K vista asset)

## 3. Real Vulkan 1.4 E2E & Leak Gate

Run before pushing or deploying any rendering, shader, font, icon, input, or screen change:

```powershell
$shotsDir = "fabric\build\run\clientGameTest\screenshots"
if (Test-Path $shotsDir) { Remove-Item "$shotsDir\*" -Force }
.\gradlew.bat :fabric:runClientGameTest --console=plain
```

Immediately verify zero Vulkan object leaks on shutdown:

```powershell
$leaks = Get-Content "fabric\build\run\clientGameTest\logs\latest.log" | Select-String "has not been destroyed"
Write-Output "Vulkan shutdown leak lines: $($leaks.Count)"
```

Acceptance criteria:
- Exit code `0` (`--graphicsBackend vulkan --vulkanValidation` configured in `fabric/build.gradle`).
- All 12 custom RenderPearl SPIR-V pipelines (including `reveal=true`) report `true` in log.
- `RodelFontEngine` initializes with `fluentIcons=true`.
- Real SDL 3.4 left-click (`InputConstants.MOUSE_BUTTON_LEFT`) and keyboard (`KEY_F8`) navigation pass.
- **`Vulkan shutdown leak lines: 0`**.
- Visually inspect captured screenshots in `fabric\build\run\clientGameTest\screenshots\` (including 2×–3× nearest-neighbor zoomed crops for text, Fluent icons, shadows, tooltips, and 3D title contours).

## 4. Interactive Client Launch

```powershell
.\gradlew.bat :fabric:runClient --console=plain
```

In-game controls & diagnostics:
- `F7`: Toggle between 4K Stylized Living Vista (`STYLIZED_VISTA`) and Vanilla 3D Panorama (`VANILLA_PANORAMA`).
- `F8` (or bottom-left Layout Fluent icon): Switch between `SIDEBAR` and `CENTERED` home styles.
- `F9`: Toggle built-in `UiInspector` box-model & GPU pipeline telemetry overlay.
- `Shift+F9` (on Title Screen): Open the built-in interactive **Desktop Widget Gallery** (`RodelWidgetGalleryScreen`) showcasing all `:core` controls, overlays, and themes.
- `config/rodel-ui.json`: Persists framework theme mode, layout variant, and backdrop mode atomically.
- `config/rodel-ui-screens.json`: Persists per-screen vanilla overhaul toggles (`settingsWorkbenchEnabled`, `pauseMenuEnabled`, `worldHubEnabled`, `multiplayerHubEnabled`, `packManagerEnabled`, `worldOptionsEnabled`, `systemDialogsEnabled`, `loadingScreensEnabled`, `deathScreenEnabled`, `infoScreensEnabled`, `worldCustomizersEnabled`, `progressionScreensEnabled`, `socialScreensEnabled`, `serverDialogsEnabled`, `reportingScreensEnabled`, `recoveryScreensEnabled`, `onboardingAndCreditsEnabled`).
- `config/rodel-ui-tokens.json`: Hot-reloads theme token overrides live while the game is running.
- Focused Vulkan GameTest modes (`-Drodel.gametest.focus=<mode>`): supports `worlds` (Singleplayer World Hub), `batch1` (all Batch 1 screens + live 3D world rules/death checks), `batch2` (all 8 Batch 2 info, world-customizer, stats & interactive advancements screens), `batch3` (all 10 Batch 3 social & MC 26.3 server dialog screens across frontend + live in-world 3D items), `batch4` (all 15 Batch 4 recovery, onboarding, End Poem / Credits & in-world abuse-reporting screens including live 3D skin preview and discard modal), and `loading_gif` (49-frame 0%→100% Dark/Light 3D progressive loading sequence capture + real fresh-world creation frame count verification).

## 5. Local RMCL Trial Deployment (Behavior Review)

When deploying a freshly built trial JAR to a local RMCL Fabric 26.3 instance (e.g., `原版玩玩`):

```powershell
Copy-Item "fabric\build\libs\rodel-minecraft-ui-fabric-0.1.0+26.3.jar" "<RMCL_INSTANCE>\game\mods\rodel-minecraft-ui-fabric-0.1.0+26.3.jar" -Force
```

Notes:
- Instances with Sodium + Iris + Voxy run RenderPearl on **OpenGL 3.3** (Voxy `0.2.20-beta` explicitly rejects Vulkan via `voxy$forceOpenglDevice` even when `preferredGraphicsBackend:"vulkan"` is saved in `options.txt`); vanilla/Vulkan instances run **Vulkan 1.4**. Both backends use the exact same GLSL → SPIR-V pipelines and Y-up texture convention, and the UI metadata badge always reports the real active backend.
- Never merge into `main` until the user completes live behavior review on real hardware and explicitly approves integration.

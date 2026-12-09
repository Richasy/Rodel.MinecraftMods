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
.\gradlew.bat spotlessApply spotlessCheck :core:test :screens:test :fabric:test :fabric-runtime:jar :fabric:jar :fabric:compileGametestJava --console=plain
```

Expected:
- Exit code `0`, zero compiler warnings (`-Xlint:all -Werror`), zero Error Prone / NullAway (`@NullMarked`) violations, zero Spotless formatting violations.
- All unit + ArchUnit architecture guardrail tests pass (`CoreArchitectureTest`, `ScreensArchitectureTest`, `ModuleBoundaryArchitectureTest`).
- Produces both artifacts cleanly:
  - Reusable SDK JAR: `fabric-runtime\build\libs\rodel-minecraft-ui-runtime-0.1.0+26.3.jar` (`rodel_ui_runtime`, `maven-publish`, zero vanilla screen mixins)
  - Vanilla Overhaul JAR: `fabric\build\libs\rodel-minecraft-ui-fabric-0.1.0+26.3.jar` (`rodel_ui`, bundling `:fabric-runtime`, `:core`, `:screens`, `taffy`, Fluent Icons TTFs, and 4K vista asset)

## 3. Real Dual-Backend (Vulkan 1.4 & OpenGL 3.3) E2E & Leak Gate

Run before pushing or deploying any rendering, shader, font, icon, input, or screen change:

```powershell
# Clean prior screenshots safely (without -Force wildcards)
$shotsDir = Join-Path (Get-Location).Path "fabric\build\run\clientGameTest\screenshots"
if (Test-Path -LiteralPath $shotsDir) {
  Get-ChildItem -LiteralPath $shotsDir -File | ForEach-Object { Remove-Item -LiteralPath $_.FullName }
}
# Vulkan 1.4 (with --vulkanValidation enabled by default)
.\gradlew.bat :fabric:runClientGameTest '-Drodel.gametest.focus=containers_all' --console=plain
# OpenGL 3.3 parity run (always single-quote -D flags in PowerShell)
.\gradlew.bat :fabric:runClientGameTest '-Drodel.gametest.backend=opengl' '-Drodel.gametest.focus=containers_all' --console=plain
```

Immediately verify zero Vulkan object leaks on shutdown:

```powershell
$leaks = Get-Content "fabric\build\run\clientGameTest\logs\latest.log" | Select-String "has not been destroyed"
Write-Output "Vulkan shutdown leak lines: $($leaks.Count)"
```

Acceptance criteria:
- Exit code `0` (`--graphicsBackend vulkan --vulkanValidation` configured in `fabric/build.gradle`; pass `'-Drodel.gametest.backend=opengl'` for OpenGL 3.3 verification).
- All core RenderPearl pipelines, 3D HUD vitals atlas pipelines, and `Rodel UI container ornament pipeline compiled (available=true)` report `true` in log.
- `RodelFontEngine` initializes with `fluentIcons=true`.
- Real SDL 3.4 left-click (`InputConstants.MOUSE_BUTTON_LEFT`) and keyboard (`KEY_F8`) navigation pass.
- **`Vulkan shutdown leak lines: 0`** and `vkCmdCopyBufferToImage = 0`.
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
- `config/rodel-ui.json`: Persists framework theme mode, layout variant, backdrop mode, and `ingameHudEnabled` / `hudTelemetryEnabled` toggles atomically.
- `config/rodel-ui-screens.json`: Persists per-screen vanilla overhaul toggles (`settingsWorkbenchEnabled`, `pauseMenuEnabled`, `worldHubEnabled`, `multiplayerHubEnabled`, `packManagerEnabled`, `worldOptionsEnabled`, `systemDialogsEnabled`, `loadingScreensEnabled`, `deathScreenEnabled`, `infoScreensEnabled`, `worldCustomizersEnabled`, `progressionScreensEnabled`, `socialScreensEnabled`, `serverDialogsEnabled`, `reportingScreensEnabled`, `recoveryScreensEnabled`, `onboardingAndCreditsEnabled`, `containerScreensEnabled`, `realmsScreensEnabled`).
- In-game remaining screens & edge polish toggles in `config/rodel-ui-screens.json`: `debugOverlaysEnabled` (`GameModeSwitcherScreen`, `DebugOptionsScreen`), `booksAndSignsEnabled` (`BookViewScreen`, `BookEditScreen`, `BookSignScreen`, `LecternScreen`, `SignEditScreen`, `HangingSignEditScreen`), `technicalBlocksEnabled` (`CommandBlockEditScreen`, `MinecartCommandBlockEditScreen`, `StructureBlockEditScreen`, `JigsawBlockEditScreen`, `TestBlockEditScreen`, `TestInstanceBlockEditScreen`), and `edgePolishEnabled` (`LoadingOverlay`, `ClientBundleTooltip`).
- Third-party mod direct sub-screen routes & Realms coverage: direct routes for all 7 newly added vanilla settings sub-screens (`VideoSettingsScreen`, `SoundOptionsScreen`, `ControlsScreen`, `KeyBindsScreen`, `MouseSettingsScreen`, `FontOptionsScreen`, `SkinCustomizationScreen`, completing all 10 vanilla settings sub-screens), standalone `DirectJoinServerScreen`, `ManageServerScreen`, `WorldCreationGameRulesScreen`, `ConfirmExperimentalFeaturesScreen$DetailsScreen`, and `IMEPreeditOverlay`, plus the complete Minecraft 26.3 Realms suite (27 Realms screen classes + `ClientActivePlayersTooltip`, gated by `realmsScreensEnabled`).
- `config/rodel-ui-tokens.json`: Hot-reloads theme token overrides live while the game is running.
- Focused GameTest modes (`'-Drodel.gametest.focus=<mode>'`, runnable on both Vulkan 1.4 and `'-Drodel.gametest.backend=opengl'`): supports `worlds`, `batch1`, `batch2`, `batch3`, `batch4`, `loading_gif`, `hud_foundation`, `hud`, `hud_batch1`, `hud_batch2`, `hud_batch3`, `hud_batch4`, `hud_b123`, `hud_all`, `containers` (Batch 1 Inventory + Crafting prototype), `containers_all` (full 23/23 vanilla containers across Dark, Light, and High-Contrast themes, 37 screenshots per backend), `remaining_ingame` (remaining 14 in-game vanilla screens plus `LoadingOverlay` and `ClientBundleTooltip` across Dark, Light, and High-Contrast themes, 38 screenshots per backend), `realms_and_routes` (all Module A direct sub-screen routes + `IMEPreeditOverlay` + all 27 Realms screens + `ClientActivePlayersTooltip` across Dark, Light, and High-Contrast themes, 41 screenshots per backend), `pregame_ornaments` (unified `FrostedOrnamentSlab` + selective non-HUD ambient aura & SDF motifs across `MultiplayerHub`, `WorldHub`, `DeathScreen`, `Stats`, and `Advancements`, 10 screenshots per backend), and `popup_and_death_confirm` (`RodelPopupScreen` + `RodelDeathTitleConfirmScreen` completing 119/119 MC 26.3 concrete screen coverage across Dark, Light, and High-Contrast themes, 8 screenshots per backend).

## 5. Local RMCL Trial Deployment (Behavior Review)

When deploying a freshly built trial JAR to a local RMCL Fabric 26.3 instance (e.g., `原版玩玩`):

```powershell
Copy-Item "fabric\build\libs\rodel-minecraft-ui-fabric-0.1.0+26.3.jar" "<RMCL_INSTANCE>\game\mods\rodel-minecraft-ui-fabric-0.1.0+26.3.jar" -Force
```

Notes:
- Instances with Sodium + Iris + Voxy run RenderPearl on **OpenGL 3.3** (Voxy `0.2.20-beta` explicitly rejects Vulkan via `voxy$forceOpenglDevice` even when `preferredGraphicsBackend:"vulkan"` is saved in `options.txt`); vanilla/Vulkan instances run **Vulkan 1.4**. Both backends use the exact same GLSL → SPIR-V pipelines and Y-up texture convention, and the UI metadata badge always reports the real active backend.
- Never merge into `main` until the user completes live behavior review on real hardware and explicitly approves integration.

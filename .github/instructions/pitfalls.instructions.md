---
applyTo: "**"
---
# Hard-Won Pitfalls — Rodel.MinecraftUI (MC 26.3 / RenderPearl / SDL 3.4 / FreeType)

Every item below was hit and root-caused in real runs on Minecraft 26.3 (Vulkan 1.4 & OpenGL 3.3). Do NOT repeat any of them.

## 1. Minecraft 26.3 Input (SDL 3.4 Breaking Change)
- **DO NOT** compare raw `MouseButtonEvent.button()` against `0` for left click or use GLFW key constants (`256..298`).
- **DO**: Minecraft 26.3 runs on **SDL 3.4**. `InputConstants.MOUSE_BUTTON_LEFT` is **`1`** (`MIDDLE = 2`, `RIGHT = 3`), `MOD_SHIFT` is **`3`**, `MOD_CONTROL` is **`192`**, and keys use USB HID scancodes (`KEY_RETURN = 40`, `KEY_ESCAPE = 41`, `KEY_BACKSPACE = 42`, `KEY_TAB = 43`, `KEY_SPACE = 44`, `KEY_F7 = 64`, `KEY_F8 = 65`, `KEY_F9 = 66`, `KEY_UP = 82`, `KEY_DOWN = 81`, `KEY_LEFT = 80`, `KEY_RIGHT = 79`, `KEY_LSHIFT = 225`). Always route mouse & keyboard events through `InputMapper`, and always pass `InputConstants.MOUSE_BUTTON_LEFT` / `InputConstants.KEY_*` in Client GameTests.
- **DO NOT** call Fabric ClientGameTest `context.getInput().holdShift()` / `releaseShift()` in MC 26.3 — Fabric API's `TestInputImpl.holdShift()` still hardcodes GLFW `340` instead of SDL `InputConstants.KEY_LSHIFT` (`225`). Use `holdKey(InputConstants.KEY_LSHIFT)` / `releaseKey(InputConstants.KEY_LSHIFT)` and check `KeyCode.hasShift(coreMod) || minecraft.hasShiftDown()`.
- **DO**: Inside Fabric ClientGameTest, `MinecraftMixin.deferDisconnect` defers `disconnect(GenericMessageScreen)` past `disconnectFromWorld()`'s synchronous `TitleScreen` call. In Client GameTests, wait for `mc.level == null && !mc.hasSingleplayerServer()` and transition back to `new TitleScreen()` if `GenericMessageScreen` remains active (mirroring Fabric's `TestSingleplayerContextImpl.close()`).
- **DO**: `TextInputManager.setTextInputArea(x0, y0, x1, y1)` expects GUI-scaled `(left, top, right, bottom)` (NOT width/height) and scales internally by `guiScale / pixelDensity`. For custom cursors, call `graphics.requestCursor(...)` inside `extractRenderState` because MC's `Gui` calls `graphics.applyCursor(window)` at frame end.

## 2. RenderPearl Dual-Backend Coordinate & Texture Orientation
- **DO NOT** negate `proj.m11` under `if (zZeroToOne)` for offscreen 3D passes — that silently renders textures upside-down on OpenGL while looking upright on Vulkan.
- **DO**: RenderPearl normalizes offscreen `RenderPass` NDC to Y-up (`NDC +Y` → `V = 1` top, `NDC -Y` → `V = 0` bottom) on **both** Vulkan and OpenGL. Keep standard `Matrix4f.perspective(..., zZeroToOne)` and sample offscreen targets with `vTop = 1f`, `vBottom = 0f` (`1f - sy / guiHeight` for screen-space UVs). For CPU-uploaded PNG textures (`NativeImage` row 0 = top), invert `sampleUv.y = 1.0 - texCoord.y` when drawing via `minecraft:core/screenquad`.

## 3. RenderPearl Vulkan API & Validation Hygiene
- `CommandEncoder.writeToTexture(tex, buf, mipLevel, depthOrLayer, destX, destY, w, h)` takes **`depthOrLayer` BEFORE `destX, destY`**.
- `TransientMemory.uploadStaging(buf, 256L, GpuBuffer.USAGE_UNIFORM)` must use alignment `>= 256L` (`minUniformBufferOffsetAlignment` on NVIDIA/AMD/Intel).
- Access the main framebuffer via `Minecraft.getInstance().gameRenderer.mainRenderTarget()` and active screen/overlay via `mc.gui.screen()` / `mc.gui.overlay()`.
- Every `GpuTexture`, `GpuTextureView`, and `GpuBuffer` must be closed inside `GuiRenderer.close()` (hooked via `GuiRendererMixin`). Always verify `Vulkan shutdown leak lines: 0` under `--vulkanValidation`.

## 4. GLSL Shaders on NVIDIA/Vulkan/OpenGL
- **DO NOT** use floating-point `mod(float, N)` or float-based `hash21()` on integer-stepped world coordinates (e.g., procedural stone blocks): hardware float reciprocal rounding causes `mod(5.0, 5.0)` to flip randomly between `0.0` and `4.9999`, producing severe TV-snow flickering.
- **DO**: Use exact GLSL 330 integer arithmetic (`ivec2`, `imod(int a, int m)`, deterministic `uint` PCG hash) for discrete procedural patterns.
- **DO NOT** sample a high-res (`2880x840` or `3840x2560`) non-mipmapped offscreen texture down >2x with a single bilinear tap (`RenderPipelines.GUI_TEXTURED`); use a derivative-driven RGSS supersampling resolve (`dFdx`/`dFdy`, 4-tap for 4K backdrops, 16-tap premultiplied for 3D silhouettes).
- **DO NOT** output constant opaque `alpha = cov` from `rodel_acrylic.fsh` while modulating `tintColor.a` for fade-in animations — that flashes raw blurred bright sky on early fade frames. Pass `layerOpacity` explicitly and multiply `cov * layerOpacity`.
- **DO NOT** apply `cutout` using the offset shadow's own `localPos` in `rodel_shadow.fsh` — that punches a hollow hole inside the drop shadow and leaves a sharp semi-transparent offset tray underneath buttons and tooltips.

## 5. FreeType 2 Optical Alignment & Atlas Lifetime
- **DO NOT** vertically center Windows Segoe UI / Microsoft YaHei text using FreeType's global `ascender` metric (Windows CJK `ascender` includes large internal leading and drops text 4–5 px below icons).
- **DO**: Measure real glyph ink spans (`bitmap_top` and `rows - bitmap_top`) from `'H'` (Latin) and `'中'` (CJK) and center `[baseline - capTop, baseline + descBot]`; center Fluent icon glyphs using their exact rasterized ink box `bw × bh`.
- **DO NOT** close/recreate the FreeType `atlasView` mid-frame while earlier `TextGlyphRenderState` entries in the same frame still hold references to it; use explicit page ownership and defer old-page retirement until after frame submission.

## 6. Standalone Screen Replacement & Zero Panorama Flash
- **DO NOT** call `extractBackground(graphics, mouseX, mouseY, partialTick)` inside `Screen.extractRenderState(...)` in MC 26.3 — `Screen.extractRenderStateWithTooltipAndSubtitles` ALREADY calls `extractBackground(...)` on its own stratum before `extractRenderState(...)`. Calling it twice triggers `IllegalStateException: Can only blur once per frame` inside `GuiRenderState.blurBeforeThisStratum`.
- When replacing vanilla `TitleScreen`, extend `TitleScreen` (preserving `screen instanceof TitleScreen` for Fabric Client GameTest and third-party mods like Iris/ModMenu) without calling `super.init()` or `super.extractRenderState()`.
- Intercept `Gui.setScreen(Screen)` at `@At("HEAD")` for **both** `screen.getClass() == TitleScreen.class` **and** `screen == null && !clientLevelTeardownInProgress && minecraft.level == null` (otherwise `Gui.setScreen(null)` instantiates a vanilla `TitleScreen` internally).
- Intercept `Panorama.extractRenderState` globally (`PanoramaMixin`) so menu sub-screens and shutdown `ProgressScreen` frames never flash vanilla's oak/dirt panorama on exit.

## 7. Layout (`taffy-java`) & Scissor Quirk
- When setting `.grow(n)` on a flex child, explicitly set `flexBasis = ZERO` when proportional widths are desired so intrinsic text lengths do not skew column proportions, and set `.minWidth(0f)` on flex text columns (with `.widthPercent(1f)` on child `Label`s) so long strings truncate with ellipsis rather than overflowing their container.
- **DO NOT** pre-multiply `graphics.pose()` before calling `GuiGraphicsExtractor.enableScissor(x0, y0, x1, y1)` in MC 26.3 — `enableScissor` already transforms the rectangle by `graphics.pose()`. Pre-transforming scales clipping rects by `DESIGN_SCALE^2` (`0.25x`), silently clipping `ScrollArea` and `TextInput` content to the top-left quarter!

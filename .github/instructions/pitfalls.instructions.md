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
- **DO NOT** return unrounded fractional widths from `measureIntrinsic` directly into Taffy without ceiling rounding or breathing slack — Taffy's pixel-grid rounding can shave `0.5–1.3px` off intrinsic leaf bounds, causing random phantom CJK truncation (e.g., `按键绑定` → `按键绑...` or `创造模式` → `创造模...`) right next to empty space. `TaffyLayoutEngine` MUST `Math.ceil` all intrinsic leaf dimensions, and text-measuring widgets (`TabStrip`, `BevelButton`, etc.) MUST measure `Math.max(UI_BOLD, UI_SEMIBOLD)` with `+2f` safety slack.

## 8. Screen Transitions, Shared Backdrop Clock & Shader Pitfalls
- **DO NOT** keep separate per-screen `elapsedSeconds` / parallax clocks for the 4K stylized vista, and **DO NOT** let heavy `Screen.init()` (e.g. loading 80 MC options) leak a `100ms` first-frame `dt` into opening animations — that snaps the background camera back to `t=0` and skips the first 70–85% of blur expansion on frame 0.
- **DO**: Reset `RodelScreenHost`'s frame clock in `attachTree(...)` (rendering frame 0 at `dt = 0.001f`), route all stylized vista screens through `RodelBackdropScreen.requestLivingStylizedBackdrop(...)`'s shared monotonic clock & parallax, match `FULLSCREEN_EXPAND` alpha (`0xC6`/`0xCC`) identically to Title `SIDEBAR` at `curtain = 0`, avoid double-easing (`Spring` + GLSL `quintic`), and hand off live `curtainProgress` on `onClose()` back to `RodelTitleScreen` / `RodelPauseScreen` for seamless leftward blur retraction with zero input lag.
- **DO NOT** hardcode opaque jet-black (`0xFF000000`) bottom bevel stripes in `rodel_surface.fsh` or mix hardcoded rounded radii (`4f`–`6f`) in widgets — always derive shading and `cornerRadius` (`0f`) from `UiTheme`.
- **DO NOT** close `AcrylicBlurEngine` offscreen textures immediately on window resize mid-frame while queued render states still reference them — defer retirement to `retiredViews`/`retiredTextures` and drain at the start of the next frame (and unconditionally on shutdown).
- **DO**: Keep Fluent Reveal (`rodel_reveal.fsh`) border radius tightly localized (`64–76px`, `pow(b, 2.5)`) so illumination reaches only the hovered card and immediately adjacent neighbor borders — never spilling 2 rows away. Pack `pointerLocal` in quarter-pixel `UV1` (`RG16_SINT`) and radius/bloom in `Normal` (`RGBA8_SNORM`) to batch all Reveal cards into 1 draw call.

## 9. Smooth Inertial Scrolling & Hover Synchronization
- **DO NOT** teleport `ScrollArea.scrollY` by a large fraction (e.g., `45%`) inside `onScroll` with tiny `36px` wheel steps — that produces choppy staircase stuttering.
- **DO**: Update only `targetScrollY` (using a desktop `96px` stride) plus a gentle velocity impulse (`< SCROLL_OMEGA`) and integrate exact closed-form critically-damped spring physics (`ω = 13.5`, mathematically zero overshoot, framerate-independent across 30–240Hz). Inside `UiRoot.refreshLayoutOffsets()`, run re-entrancy-guarded `updateHover(lastPointerX, lastPointerY)` so hover and Fluent Reveal track smoothly as cards glide beneath a stationary cursor.

## 10. Real-World Modded MC 26.3 Compatibility Pitfalls
- **Keybind conflicts (`KeyMapping.Category.DEBUG`)**: MC 26.3 registers F3 debug chords (`F3+A/S/D/T`) that share default keys with movement (`WASD`). Match vanilla `KeyBindsList$KeyEntry` (`!target.isDefault() || !other.isDefault()`) or 30+ false-positive red conflicts appear.
- **Modpack category explosion**: Vanilla has ~8 keybind categories, but real modpacks (JEI, Xaero, Iris, Jade, Traveler's Backpack, etc.) register 35–100+ categories. Never use wrapping chip walls for extensible categories; use a single-row `34px` toolbar with a searchable `ComboBox` + local filter `SearchBox`.
- **Voxy / Sodium / Iris forced OpenGL 3.3 fallback**: In MC 26.3 modpacks containing Voxy (`voxy$forceOpenglDevice`), Vulkan device creation is deliberately rejected (`Voxy does not presently support vulkan`) and Minecraft falls back to OpenGL 3.3 even if `options.txt` specifies `preferredGraphicsBackend:"vulkan"`. Always display the real active `RenderSystem.getDevice().getDeviceInfo().backendName()` in UI badges, and verify all pipelines on both Vulkan and OpenGL.
- **Windows multilingual fallback glyphs (all 145 MC 26.3 languages)**: Windows `msyh.ttc` omits Hangul, Indic (Tamil `ta_in`, Hindi `hi_in`, Kannada `kn_in`), Thai/Lao (`th_th`, `lo_la`), upside-down Latin (`en_ud` `U+15E1`), and Historic Gothic (`got_de` SMP `U+10330..`). Always load `malgun.ttf`/`malgunbd.ttf`, `Nirmala.ttc` (face 0/1, fallback `Nirmala.ttf`/`NirmalaB.ttf`), `LeelawUI.ttf`/`LeelaUIb.ttf`, `gadugi.ttf`/`gadugib.ttf`, `seguisym.ttf`, and `seguihis.ttf` in `RodelFontEngine` (sharing cached native buffers per file path) so all 145 languages render with zero `?` tofu glyphs.
- **Vanilla `OptionInstance` deferred sliders & sub-screen ellipses**: Sliders with `applyValueImmediately() == false` (e.g., mipmaps/audio) must debounce commits (`~600ms`) and flush on tick/close; strip trailing ASCII `...`, `U+2026 (…)`, and Classical Chinese (`lzh`) `U+22EF (⋯)` via `RodelBackdropScreen.cleanCaption(...)` when promoting vanilla button strings into headings, titles, or tooltips.
- **Tooltip fractional-width rounding**: Always `Math.ceil` tooltip `boxW` / `boxH` with `+1f` horizontal slack inside `UiRoot.renderTooltip(...)` (never `Math.round`), preventing sub-pixel rounding from shaving width off short labels and triggering phantom `…` truncation.

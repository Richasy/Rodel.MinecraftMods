# Design Principles & Visual Constitution — Rodel.MinecraftUI

These principles were forged through iterative live 4K hardware review and are **mandatory** for all current and future screens in `Rodel.MinecraftUI`.

## 1. Visual Philosophy — Living Minecraft Architecture, Typography & Proportion First

- **Impact comes from scale, hierarchy, negative space, and crisp craft — NEVER from tacky gamer bling or sterile SaaS admin boxes.**
- **Living Game UI, never rigid enterprise panels**: Every screen must feel like a direct visual sibling of the Title Screen — alive over the 4K Alpine Fjord vista or live 3D Minecraft world, never walled off behind opaque dark panels or hard vertical split lines.
- **Forbidden visual clutter**: No neon glow outlines, no floating firefly/sparkle particles, no laser/sunbeam overlays, no 45° sci-fi cyber chamfers, no noisy gradient fills, no grass-green / candy highlight colors, and no stacked walls of horizontal divider lines.
- **Strict Monochrome Architectural Palette**:
  - **Dark theme primary highlight**: Warm Alabaster Ivory (`#E6E0D4`, ink `#14181D`), 100% unified with the Title Screen primary CTA (`Singleplayer`).
  - **Light theme primary highlight**: Deep Architectural Obsidian Slate (`#22303F`, ink `#F5F3EE`).
  - Reserve chromatic colors strictly for **meaning** (Critical Red for destructive actions & conflicts, Warning Amber for restart/caution banners, Success/Info tones for status badges) — never decorative green/blue highlights on active controls.
- **Strict Unified 90° Sharp Corners (`cornerRadius = 0` everywhere)**:
  - Minecraft is a voxel world; NEVER mix rounded corners (`4px`–`6px`) with sharp rectangles.
  - Every surface — navigation rails, cards, icon buttons, toggles, sliders, segmented controls, `3px` vertical selection bars, tabs, tooltips, popovers, modals, and inspector HUDs — MUST resolve `theme.cornerRadius()` (`0f`) with crisp 90° architectural corners.
- **Let the world breathe**: Every screen must reserve generous unobstructed negative space for the 4K stylized vista or live Minecraft world.

## 2. Typography, Alignment & Iconography Craft

- **Device-pixel typography**: Always render UI text via `RodelFontEngine` (FreeType 2 rasterized at exact physical framebuffer DPI with Light Auto-Hinting, kerning, and CJK/Hangul/Symbol fallbacks) — never upscale Minecraft's 9px bitmap font for UI prose.
- **0.0 px optical alignment**: Align text vertically to icons using real measured FreeType glyph ink spans (`'H'` for Latin, `'中'` for CJK), never global font `ascender`.
- **Pixel-exact left plumb-line alignment**: Every vertical tier within a page column (eyebrow, page headline, subtitle, `flushStart(true)` tabs & active underline, hairline rule, section heading, toolbar, and card outer left borders) MUST align to one razor-straight `x = 0px` axis — zero staggered `2px` / `6px` / `8px` / `14px` indentation staircases.
- **Microsoft Fluent System Icons — Strict Icon Economy**:
  - All UI icons come from the bundled MIT-licensed `FluentSystemIcons-Regular.ttf` / `FluentSystemIcons-Filled.ttf` rendered at device pixels and optically centered on their ink bounding box.
  - **Selected = Filled Icon Discipline**: Every selectable item that displays an icon (`NavRail`, `TabStrip`, `SegmentedControl`, `ComboBox` options, `EditorialButton`, and mode choice cards) MUST automatically switch its icon from `Regular` (outlined) when unselected to `Filled` (solid) when `selected == true`, via `DrawCommand.Icon(..., boolean filled)`.
  - **Title-Screen-Only Corner Theme Toggle**: Keep the quick sun/moon theme toggle icon strictly on the main Title Screen (and the developer Widget Gallery) — never duplicate corner theme-toggle buttons onto sub-screens (Settings provides the explicit Appearance theme selector row).
  - **Zero duplicate row icons**: Never stamp the same generic icon down every row of a list (e.g., identical monitor/keyboard icons on every setting or keybind row). Reserve icons strictly for distinct identity (left navigation categories, unique action entries, status semantics, and icon-only controls).
- **Clean metadata & captions**:
  - Display only essential, honest runtime metadata (e.g., `26.3 · FABRIC · VULKAN` or `OPENGL` reflecting the real active RenderPearl backend, under a thin hairline rule).
  - Strip vanilla sub-screen trailing ellipses (`...` / `…` `U+2026` / `⋯` `U+22EF`, including `lzh` Classical Chinese) via `RodelBackdropScreen.cleanCaption(...)` when promoting vanilla button strings (such as `options.mouse_settings` or `options.language`) into section headers, titles, or tooltips.

## 3. Spatial Continuity, Cards, Fluent Reveal & Control Craftsmanship

- **Title-Screen Axis Continuity & Inline Back Icon**:
  - Left-rail workbenches share the Title Screen's exact left architectural axis (`left = 44px`, `top = 34px`, `bottom = 28px`, `colW = 304px` on wide viewports).
  - Place the Back control as a compact **inline `MINIMAL_ICON` (`←`, `34×34px`) directly left of the page headline** on one single horizontal row (`[ ← ] Options`) — never waste a full dedicated row above the title.
  - Keep right-hand content stages **borderless** directly over the expanded full-screen progressive blur (no enclosing rectangular frame or vertical box wall).
- **Edge-Flush Scrollbars with Breathable Content Cap**:
  - Page `ScrollArea` containers extend strictly flush to the window's right edge (`right(0f)`), keeping the scrollbar anchored on the viewport rim while inner content caps cleanly (e.g., `maxWidth = 860px`) with generous right breathing padding (`44px`).
- **Translucent Floating Cards over Divider Clutter**:
  - Prefer calm **semi-translucent sharp floating cards** (`SettingRow.cardStyle(true)`, `6px` vertical gap, delicate `1px` border, zero row divider lines) over dense tables of horizontal separator rules.
- **Windows 10 Fluent Reveal Highlight (Localized Pointer Light Source)**:
  - Interactive floating cards (`SettingRow`, `LanguageRowNode`, future World/Server/Pack cards) and frameless navigation rows (`EditorialButton`, `NavRail`) emit native single-pass SPIR-V `DrawCommand.Reveal` (`rodel_reveal.fsh`): subtle radial interior spotlight + diffused perimeter border highlight.
  - **Strict Adjacent-Only Spread Discipline**: Keep border light radius tightly calibrated (`74–76px` on setting/list cards, `64–66px` on compact nav buttons, with steep `pow(b, 2.5)` falloff; interior spotlight `110–125px`) so light illuminates ONLY the hovered surface and **immediately adjacent** neighbor boundaries — NEVER spilling two rows away onto distant cards.
  - Suppress Reveal 100% in High-Contrast, reduced-motion, and behind active modal overlays.
- **Primary & Secondary Action Buttons** (inspired by `Rodel.MinecraftLauncher`'s `BevelWidget`):
  - Crisp **90° architectural geometry** (`cornerRadius = 0`) with a 1px structural frame.
  - **Connected 4-sided raised bevel rim** directly integrated inside the frame (theme-derived bright top/left rim + subtle grounded bottom/right lip — NEVER hardcoded opaque jet-black bottom stripes); flips cleanly to a **recessed/inset bevel** with `+1px` downward content shift when pressed.
  - Signature **top-left L-shaped specular corner highlight (`┌`)** on enabled resting/hovered surfaces (hidden when pressed).
  - Use `.flat(true)` crisp architectural buttons for compact filter/toolbar controls.
  - `EditorialButton.Variant.TYPO_HORIZONTAL` omits any bottom hover underline by default (opt-in `.hoverUnderline(true)` strictly reserved for centered horizontal nav docks).
- **Micro-Control Craft**:
  - **`ToggleSwitch`**: Place `"On / Off"` state text strictly to the **LEFT** of the track (right-aligned against the switch) so vertical columns of switches align cleanly along the right card margin.
  - **`Slider`**: Borderless right-aligned direct numeric readout (no boxed pill around numbers).
  - **`TabStrip`**: Use `.flushStart(true)` editorial tabs under headlines (zero left box indent; active `2.5px` flush 90° underline).
- **Semantic Color Roles (Theme-Driven)**:
  - Destructive / Exit actions (`Quit Game`, delete world, reset) use the theme's **Critical Red** semantic token on their icon and subtle hover wash (dark & light theme adapted).
  - Never hardcode literal hex colors inside widgets; always resolve through `UiTheme`.
- **Fluent Selection Indicator Discipline**:
  - A sharp 3px vertical left bar is **strictly a Selection Indicator** — render it ONLY on genuinely `selected == true` navigation/list items, **NEVER** on non-selected hover buttons or search highlights.
- **Overflow-Only Multi-Line Tooltips**:
  - Sharp 90° smoked-glass tooltips (`cornerRadius = 0`) with 1px hairline borders, soft grounded drop shadows, and critically damped non-overshooting reveal (zero Acrylic bright-flash).
  - Show hover tooltips **ONLY** when text genuinely truncates/overflows, on icon-only controls, or for explicit disabled/conflict explanations — NEVER show redundant tooltips when full text already fits. Wrap long tooltips cleanly across CJK & Latin lines and suppress when clipped outside a `ScrollArea` or occluded by overlays. Always localize tooltip text.

## 4. Motion Choreography, Bidirectional Blur & Smooth Scrolling

- **Never sacrifice pointer accuracy for flashy animation**:
  - **Forbidden**: Cross-item rolling/chasing hover bars that visibly drag across intermediate rows and introduce interaction latency.
  - **Required**: Independent, fast, critically-damped per-item hover transitions (`~100ms`, zero overshoot) animating background wash, border clarity, contrast bloom, localized Reveal, and subtle `+3px` micro-glide right under the pointer.
- **Bidirectional Full-Screen Progressive Blur & Shared Vista Continuity**:
  - **Continuous shared vista clock**: All screens (`RodelTitleScreen` + every `RodelBackdropScreen` subclass) share one monotonic clock and smooth pointer parallax so the 4K Alpine Fjord vista NEVER snaps or teleports when switching screens.
  - **Enter transition (`FULLSCREEN_EXPAND`)**: Reset `RodelScreenHost` frame clock on `attachTree` so frame 0 renders at `curtain = 0` (pixel-identical to Title Screen's left rail with matched `0xC6`/`0xCC` alpha — zero flash), then sweep full-screen progressive blur rightward across the vista over `0.46s` (cubic ease-out, no double-quintic in GLSL) as borderless details glide subtly into place.
  - **Return transition (zero input lag)**: Closing a full-screen workbench hands its live `curtainProgress` back to `RodelTitleScreen` or `RodelPauseScreen`, immediately restoring interactivity while smoothly retracting the full-screen blur leftward back into the sidebar/drawer (`0.40s`, or `FULLSCREEN_DISSOLVE` for centered layouts).
- **Restrained In-Screen Transitions**:
  - Category and sub-tab switches use a subtle, zero-layout-recompute upward float (`+4px` header / `+10px` content, `~160–200ms`). Never animate while typing into search fields.
- **Fluid Inertial Desktop Scrolling (`ScrollArea`)**:
  - Never teleport scroll offsets on discrete mouse-wheel notches. Use exact framerate-independent critically-damped smooth scrolling (`96px` desktop stride, `ω = 13.5`, zero overshoot, continuous momentum across rapid wheel clicks) and refresh hover/Reveal continuously as items glide under a stationary cursor.
- **Theme & Ambient Motion**:
  - Smooth `ThemeTransition` cross-fade (`220ms`) between Light & Dark progressive frosted glass.
  - Subtle living Ken-Burns breathing & 2.5D opposite-direction pointer parallax on the 4K scenic vista.
- **Accessibility**: Honor High-Contrast and reduced-motion modes unconditionally (instant state snaps, crisp solid contrast borders, zero shadows/blur/Reveal/parallax).

## 5. Materials, Blur & 3D Title Identity

- **True Progressive Variable-Radius Blur**: Left sidebar overlays and full-screen expanding backdrops use a 4-level Dual-Kawase blur pyramid (`30px → 12px → 4px → 0px`) interpolated smoothly with vibrancy lift and `1/255` IGN micro-dithering — zero hard edge, zero 8-bit banding.
- **3D Sculpted `MINECRAFT: JAVA EDITION` Title**:
  - Clean, stately carved limestone upper crown with sparse straight-lined (`横平竖直`) mid/lower cut-stone masonry joints (exact integer GLSL math, zero flicker).
  - Burnished metallic gold-amber gradient floating 3D `JAVA EDITION` letters beneath (zero background box).
  - Bold, uniform, aspect-corrected solid jet-black graphic outer contour (`rodel_poster_resolve`, 16-tap RGSS supersampling) — zero fake blurry drop shadow, zero jagged edges.
  - Placement: Anchored cleanly atop the left column in `SIDEBAR` style (leaving 100% of the right 4K vista open); monumental upper-center hero in `CENTERED` style.

## 6. Desktop-First Control Modernization & Modpack-Ready Workflows

- **Never clone legacy vanilla Minecraft controls**:
  - Vanilla Minecraft's click-to-cycle buttons (`Graphics: Fancy` → click → `Fabulous` → click → `Fast`, or `Fullscreen: ON/OFF` rendered as a generic button) are a poor desktop UX pattern and are **explicitly forbidden** in redesigned screens.
  - Map every setting and command to its authentic desktop UI control:
    - Boolean options → **`ToggleSwitch`** (left-aligned state text, immediate visual state).
    - Small mutually exclusive sets (2–4 options, e.g., Difficulty, Gamemode, Graphics Quality) → **`SegmentedControl`**.
    - Larger discrete option lists (5+ options, languages, audio devices, resolutions, mod keybind categories) → **`ComboBox`** (frosted Acrylic dropdown with automatic search filtering).
    - Continuous numeric values → **`Slider`** with borderless direct numeric readout & keyboard stepping.
    - Search/filter/naming → native **`TextInput` / `SearchBox`** with selection, clipboard, and SDL 3.4 CJK IME support.
- **Design for Real Modpacks, Not Just Vanilla**:
  - Never build wrapping pill/chip walls for dynamic or mod-extensible category sets (e.g., Key Binds expand from ~8 vanilla categories to 35+ in modpacks with JEI/Xaero/Iris/Traveler's Backpack). Use a **single-row `34px` desktop filter bar**: searchable `ComboBox` (with per-category counts) + inline local `SearchBox` + right-aligned action button.
- **First-class reusable & extensible widget library**:
  - `:core` must provide a complete, composable desktop control library (`BevelButton`, `EditorialButton`, `ToggleSwitch`, `Slider`, `ComboBox`, `SegmentedControl`, `Checkbox`, `TextInput`, `TabStrip`, `NavRail`, `ScrollArea`, `ModalDialog`, `Flyout`, `Badge`, `InfoBar`, `SettingRow`, `SettingGroupCard`, `KeybindRecorder`, `ImageView`, `ProgressBar`, `EmptyState`) plus clean extension points (`UiNode`, `UiTheme`, `MotionController`, `DrawCommand.Reveal`, `DrawCommand.Custom`, `DrawCommand.Texture`).
- **Rethink Minecraft screen hierarchy & workflows (do NOT blindly replicate vanilla navigation)**:
  - Consolidate deeply nested vanilla modal grids into shallow, high-clarity desktop workbenches (unified **Settings Workbench**, Master-Detail **Singleplayer World Hub** & **Multiplayer Hub**, flattened single-page **Create World**, left progressive-blur **Pause Drawer**, dual-pane **Resource Pack Manager**) — always minimizing clicks while staying 100% bound to real Minecraft `OptionInstance`, `WorldList`, `ServerList`, and third-party mod hooks.

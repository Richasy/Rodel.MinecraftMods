# Design Principles & Visual Constitution — Rodel.MinecraftUI

These principles were forged through iterative live 4K hardware review and are **mandatory** for all current and future screens in `Rodel.MinecraftUI`.

## 1. Visual Philosophy — Typography & Proportion First

- **Impact comes from scale, hierarchy, negative space, and crisp craft — NEVER from tacky gamer bling.**
- **Forbidden visual clutter**: No neon glow outlines, no floating firefly/sparkle particles, no laser/sunbeam overlays, no 45° sci-fi cyber chamfers, no noisy gradient fills competing with content.
- **Let the world breathe**: Every screen must reserve generous unobstructed negative space for the 4K stylized vista or live Minecraft world.

## 2. Typography & Iconography Craft

- **Device-pixel typography**: Always render UI text via `RodelFontEngine` (FreeType 2 rasterized at exact physical framebuffer DPI with Light Auto-Hinting and kerning) — never upscale Minecraft's 9px bitmap font for UI prose.
- **0.0 px optical alignment**: Align text vertically to icons using real measured FreeType glyph ink spans (`'H'` for Latin, `'中'` for CJK), never global font `ascender`.
- **Microsoft Fluent System Icons**: All UI icons come from the bundled MIT-licensed `FluentSystemIcons-Regular.ttf` / `FluentSystemIcons-Filled.ttf` rendered at device pixels and optically centered on their ink bounding box.
- **Clean metadata**: Display only essential, concise metadata (e.g., `26.3 · FABRIC · VULKAN`, centered under a hairline rule). Avoid filler welcome slogans or redundant decorative badges.

## 3. Control Semantics & RMCL Tactile Craftsmanship

- **Primary & Secondary Action Buttons** (inspired by `Rodel.MinecraftLauncher`'s `BevelWidget`):
  - Crisp **90° architectural geometry** (`cornerRadius = 0`) with a 1px structural frame.
  - **Connected 4-sided raised bevel rim** directly integrated inside the frame (bright top/left rim + thicker grounded bottom/right structural lip); flips cleanly to a **recessed/inset bevel** with `+1px` downward content shift when pressed.
  - Signature **top-left L-shaped specular corner highlight (`┌`)** on enabled resting/hovered surfaces (hidden when pressed).
  - Tight, soft grounded contact shadow (`cutout = false`) — never a hollow or hard-edged offset tray.
- **Semantic Color Roles (Theme-Driven)**:
  - Destructive / Exit actions (`Quit Game`, delete world, reset) use the theme's **Critical Red** semantic token on their icon and subtle hover wash (dark & light theme adapted).
  - Never hardcode literal hex colors inside widgets; always resolve through `UiTheme`.
- **Fluent Selection Indicator Discipline**:
  - A 3px vertical left pill indicator is **strictly a Selection Indicator** — render it ONLY on genuinely `selected == true` navigation tabs/items, **NEVER** on non-selected hover action buttons.
- **Tooltips**:
  - **Strict unified 90° sharp corners (`cornerRadius = 0`) everywhere** — matching Minecraft's voxel architecture. Never mix rounded corners (`4px`–`6px`) with sharp rectangles across navigation rails, icon buttons, cards, selection bars, tooltips, popovers, or inspector HUDs.
  - Sharp 90° smoked-glass tooltips with 1px hairline borders, soft grounded drop shadows, and critically damped non-overshooting reveal (zero Acrylic bright-flash or strobe when moving between adjacent icons). Always localize tooltip text.

## 4. Motion Choreography & Interaction Responsiveness

- **Never sacrifice pointer accuracy for flashy animation**:
  - **Forbidden**: Cross-item rolling/chasing hover bars that visibly drag across intermediate rows and introduce interaction latency.
  - **Required**: Independent, fast, critically-damped per-item hover transitions (`~100ms`, zero overshoot) animating background wash, border clarity, contrast bloom, and subtle `+3px` micro-glide right under the pointer.
- **Purposeful ambient & entrance motion**:
  - Staggered entrance choreography (`35–55ms` stagger) when opening a screen.
  - Smooth `ThemeTransition` cross-fade (`220ms`) between Light & Dark progressive frosted glass.
  - Subtle living Ken-Burns breathing & 2.5D opposite-direction pointer parallax on the 4K scenic vista.
- **Accessibility**: Honor High-Contrast and reduced-motion modes unconditionally (instant state snaps, crisp solid contrast borders, zero shadows/blur).

## 5. Materials, Blur & 3D Title Identity

- **True Progressive Variable-Radius Blur**: Left sidebar overlays use a 4-level Dual-Kawase blur pyramid (`30px → 12px → 4px → 0px`) interpolated smoothly with quintic easing, subtle vibrancy lift, and `1/255` IGN micro-dithering — zero hard edge, zero 8-bit banding.
- **3D Sculpted `MINECRAFT: JAVA EDITION` Title**:
  - Clean, stately carved limestone upper crown with sparse straight-lined (`横平竖直`) mid/lower cut-stone masonry joints (exact integer GLSL math, zero flicker).
  - Burnished metallic gold-amber gradient floating 3D `JAVA EDITION` letters beneath (zero background box).
  - Bold, uniform, aspect-corrected solid jet-black graphic outer contour (`rodel_poster_resolve`, 16-tap RGSS supersampling) — zero fake blurry drop shadow, zero jagged edges.
  - Placement: Anchored cleanly atop the left column in `SIDEBAR` style (leaving 100% of the right 4K vista open); monumental upper-center hero in `CENTERED` style.

## 6. Desktop-First Control Modernization & Workflow Rethinking

- **Never clone legacy vanilla Minecraft controls**:
  - Vanilla Minecraft's click-to-cycle buttons (`Graphics: Fancy` → click → `Fabulous` → click → `Fast`, or `Fullscreen: ON/OFF` rendered as a generic button) are a poor desktop UX pattern and are **explicitly forbidden** in redesigned screens.
  - Map every setting and command to its authentic desktop UI control:
    - Boolean options → **`ToggleSwitch`** (immediate visual state, zero guessing).
    - Small mutually exclusive sets (2–4 options, e.g., Difficulty, Gamemode, Graphics Quality) → **`SegmentedControl`** or radio strip.
    - Larger discrete option lists (5+ options, languages, audio devices, resolutions, shaders) → **`ComboBox`** (dropdown popup with search/scroll).
    - Continuous numeric values → **`Slider`** with crisp direct numeric readout & keyboard stepping.
    - Search/filter/naming → native **`TextInput` / `SearchBox`** with selection, clipboard, and IME awareness.
- **First-class reusable & extensible widget library**:
  - `:core` must provide a complete, composable desktop control library (`Button`, `ToggleSwitch`, `Slider`, `ComboBox`, `SegmentedControl`, `TextInput`, `Tabs`/`NavRail`, `ListView`/`ScrollArea`, `Dialog`/`Flyout`/`Drawer`, `Badge`, `Card`) plus clean extension points so external mods can build custom controls on top of `UiNode`, `UiTheme`, `MotionController`, and `DrawCommand.Custom`.
- **Rethink Minecraft screen hierarchy & workflows (do NOT blindly replicate vanilla navigation)**:
  - Treat vanilla's deeply nested modal button grids (e.g., `Options → Video Settings / Music & Sounds / Controls → Key Binds / Mouse Settings / Accessibility / Language`) as legacy debt, not a blueprint.
  - Consolidate related tasks into shallow, high-clarity desktop workflows (e.g., a unified **Settings Workbench** with left category navigation rail + live search bar + instant-apply sections; streamlined **Singleplayer / Multiplayer Hub** with search, sort, quick-launch, and inline world/server details; clean **Create World** workspace without redundant nested sub-screens) — always minimizing clicks while keeping full compatibility with Minecraft's underlying `OptionInstance`, `WorldList`, `ServerList`, and Mod Menu / third-party mod hooks.

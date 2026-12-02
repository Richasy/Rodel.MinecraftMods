#!/usr/bin/env python3
"""
Unified Artisan GUI Texture Generator for Hearth & Harvest (Minecraft 26.3).

Generates ALL mod GUI textures under one cohesive handcrafted aesthetic:
  - Stitched warm saddle-leather & walnut outer frames with burnished brass corner clasps
  - Textured cream-vellum parchment interiors with subtle sepia vignette & copper-ink hairlines
  - Warm recessed sepia-vellum inventory slots (with optional burnished-gold hero rims)
  - Deep ocean-slate / walnut-brass recessed gauges and crisp pixel-art HUD sprites
"""

from __future__ import annotations

from pathlib import Path
from typing import Dict, List, Tuple
from PIL import Image

RGBA = Tuple[int, int, int, int]
ROOT = Path(__file__).resolve().parent.parent
GUI_DIR = ROOT / "src/main/resources/assets/hearthharvest/textures/gui"


def hex_rgba(code: str, alpha: int = 255) -> RGBA:
    c = code.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), alpha)


def blit_sprite(img: Image.Image, ox: int, oy: int, grid: List[str], pal: Dict[str, RGBA]) -> None:
    px = img.load()
    for dy, row in enumerate(grid):
        for dx, ch in enumerate(row):
            if ch != "." and ch in pal:
                px[ox + dx, oy + dy] = pal[ch]


# Shared Artisan Palette
OUTER_DARK = hex_rgba("#381F0E")
LEATHER_HI = hex_rgba("#8A5630")
LEATHER_MID = hex_rgba("#6B3F20")
LEATHER_DARK = hex_rgba("#4E2C15")
LEATHER_STITCH = hex_rgba("#9E6B40")
INNER_BEVEL = hex_rgba("#523118")

PAPER_BASE = (245, 233, 211)
RULE_DARK = hex_rgba("#B89566")
RULE_SOFT = hex_rgba("#D6BC94")
COPPER_LINE = hex_rgba("#9E6E3E")
COPPER_HI = hex_rgba("#D99B52")

GOLD_HI = hex_rgba("#F2CA6B")
GOLD_MID = hex_rgba("#C9923A")
GOLD_DARK = hex_rgba("#754B17")
BRASS_RIVET = hex_rgba("#FFF4C2")

SLOT_SHADOW = hex_rgba("#96744E")
SLOT_SHADOW_DEEP = hex_rgba("#7D5B37")
SLOT_FILL = hex_rgba("#E1CEB0")
SLOT_LIGHT = hex_rgba("#FCF5E8")
SLOT_CORNER = hex_rgba("#C9B08D")


def draw_artisan_panel(
    canvas_w: int,
    canvas_h: int,
    panel_w: int,
    panel_h: int,
    *,
    border_thick: int = 4,
    large_clasps: bool = False,
    double_rule: bool = False,
) -> Image.Image:
    """Renders a stitched saddle-leather, brass-clasped, warm vellum parchment panel."""
    img = Image.new("RGBA", (canvas_w, canvas_h), (0, 0, 0, 0))
    px = img.load()

    cut = 2 if large_clasps else 1
    for y in range(panel_h):
        for x in range(panel_w):
            dist_tl = x + y
            dist_tr = (panel_w - 1 - x) + y
            dist_bl = x + (panel_h - 1 - y)
            dist_br = (panel_w - 1 - x) + (panel_h - 1 - y)
            min_corner = min(dist_tl, dist_tr, dist_bl, dist_br)
            if min_corner < cut:
                continue

            edge = min(x, y, panel_w - 1 - x, panel_h - 1 - y)
            if edge == 0 or min_corner == cut:
                px[x, y] = OUTER_DARK
                continue
            if edge == 1:
                px[x, y] = LEATHER_HI if (x < panel_w - 2 and y < panel_h - 2) else LEATHER_DARK
                continue
            if edge < border_thick - 1:
                # Subtle saddle-stitch highlights along leather binding
                if border_thick >= 6 and edge == 3 and ((x + y) % 6 in (0, 1)) and (14 < x < panel_w - 15 or 14 < y < panel_h - 15):
                    px[x, y] = LEATHER_STITCH
                elif border_thick == 4 and edge == 2 and ((x + y) % 7 == 0) and (8 < x < panel_w - 9 or 8 < y < panel_h - 9):
                    px[x, y] = LEATHER_STITCH
                else:
                    px[x, y] = LEATHER_MID if ((x * 7 + y * 13) & 7) != 0 else LEATHER_DARK
                continue
            if edge == border_thick - 1:
                px[x, y] = INNER_BEVEL
                continue

            # Warm textured vellum parchment interior
            ix = x - border_thick
            iy = y - border_thick
            iw = panel_w - border_thick * 2
            ih = panel_h - border_thick * 2
            iedge = min(ix, iy, iw - 1 - ix, ih - 1 - iy)

            vig_span = 8 if large_clasps else 5
            vig = max(0, vig_span - iedge) * (2 if large_clasps else 2)
            hval = ((x * 374761393 + y * 668265263) ^ (x * 1274126177)) & 0xFF
            grain = -5 if hval < 22 else (3 if hval > 235 else 0)
            r = max(0, min(255, PAPER_BASE[0] - vig + grain))
            g = max(0, min(255, PAPER_BASE[1] - int(vig * 1.15) + grain))
            b = max(0, min(255, PAPER_BASE[2] - int(vig * 1.35) + grain))
            px[x, y] = (r, g, b, 255)

            if double_rule:
                if iedge == 3:
                    px[x, y] = RULE_DARK
                elif iedge == 5 and ix >= 5 and iy >= 5 and ix <= iw - 6 and iy <= ih - 6:
                    px[x, y] = RULE_SOFT
            elif iedge == 0:
                px[x, y] = RULE_DARK

    # Burnished brass corner clasps
    clasp_pal = {
        "O": OUTER_DARK,
        "Y": GOLD_HI,
        "G": GOLD_MID,
        "D": GOLD_DARK,
        "R": BRASS_RIVET,
    }
    if large_clasps:
        clasp_shape = [
            "..OOOOOOO",
            ".OGYYYYGO",
            "OGYGGGGDO",
            "OGGRDGGDO",
            "OGGDDDOOO",
            "OGGGDO...",
            "OGGGDO...",
            "OGDDO....",
            "OOOO.....",
        ]
    else:
        clasp_shape = [
            ".OOOOO",
            "OGYYGO",
            "OYRGDO",
            "OGDDOO",
            "OGDO..",
            "OOO...",
        ]

    for dy, row in enumerate(clasp_shape):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            c = clasp_pal[ch]
            px[dx, dy] = c
            px[panel_w - 1 - dx, dy] = c
            px[dx, panel_h - 1 - dy] = c
            px[panel_w - 1 - dx, panel_h - 1 - dy] = c

    return img


def draw_artisan_slot(img: Image.Image, slot_x: int, slot_y: int, *, accent: bool = False) -> None:
    """Draws a warm recessed 18x18 sepia-vellum slot around item pos (slot_x, slot_y)."""
    px = img.load()
    x0, y0 = slot_x - 1, slot_y - 1
    shadow = SLOT_SHADOW_DEEP if accent else SLOT_SHADOW
    for dy in range(18):
        for dx in range(18):
            x, y = x0 + dx, y0 + dy
            if (dx == 0 and dy == 17) or (dx == 17 and dy == 0):
                px[x, y] = SLOT_CORNER
            elif dx == 0 or dy == 0:
                px[x, y] = shadow
            elif dx == 17 or dy == 17:
                px[x, y] = SLOT_LIGHT
            else:
                px[x, y] = SLOT_FILL
    if accent:
        # Subtle burnished brass outer highlight around hero/output slots
        for dx in range(18):
            if 0 <= x0 + dx < img.width:
                if y0 - 1 >= 0:
                    px[x0 + dx, y0 - 1] = GOLD_MID
                if y0 + 18 < img.height:
                    px[x0 + dx, y0 + 18] = RULE_DARK
        for dy in range(18):
            if 0 <= y0 + dy < img.height:
                if x0 - 1 >= 0:
                    px[x0 - 1, y0 + dy] = GOLD_MID
                if x0 + 18 < img.width:
                    px[x0 + 18, y0 + dy] = RULE_DARK


def draw_artisan_inventory(img: Image.Image) -> None:
    """Draws the 3x9 player inventory + 1x9 hotbar plus a refined header rule next to the Inventory label."""
    px = img.load()
    # Delicate copper-ink divider rule to the right of the Inventory label (clears both ZH & EN labels)
    for x in range(60, 169):
        px[x, 76] = RULE_SOFT
    px[60, 76] = GOLD_MID
    px[168, 76] = GOLD_MID

    for row in range(3):
        for col in range(9):
            draw_artisan_slot(img, 8 + col * 18, 84 + row * 18)
    for col in range(9):
        draw_artisan_slot(img, 8 + col * 18, 142)


def draw_recessed_trough(
    img: Image.Image,
    x0: int,
    y0: int,
    x1: int,
    y1: int,
    *,
    bed: RGBA = hex_rgba("#3D2614"),
    rim: RGBA = hex_rgba("#8C6338"),
    inner_top: RGBA = hex_rgba("#29180B"),
) -> None:
    """Draws a warm walnut-and-brass recessed progress/gauge bed."""
    px = img.load()
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if x == x0 or x == x1 or y == y0 or y == y1:
                px[x, y] = rim
            elif x == x0 + 1 or y == y0 + 1:
                px[x, y] = inner_top
            else:
                px[x, y] = bed


def draw_small_arrow(img: Image.Image, x: int, y: int) -> None:
    """Draws a crisp 11x9 warm copper-ink right arrow."""
    grid = [
        "......O....",
        "......OO...",
        "OOOOOOOCO..",
        "OCCCCCCCCO.",
        "OCCCCCCCCCO",
        "OCCCCCCCCO.",
        "OOOOOOOCO..",
        "......OO...",
        "......O....",
    ]
    blit_sprite(img, x, y, grid, {"O": hex_rgba("#7A522C"), "C": hex_rgba("#C79E68")})


# ============================================================================
# 1. COOKING POT (cooking_pot.png)
# ============================================================================
def generate_cooking_pot_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    px = img.load()

    # 3x2 input slots
    for row in range(2):
        for col in range(3):
            draw_artisan_slot(img, 30 + col * 18, 17 + row * 18)

    # Meal slot framed inside an artisan copper-trimmed pot silhouette around (124, 26)
    draw_artisan_slot(img, 124, 26, accent=True)
    # Pot lid above meal slot (y=19..24, x=122..141)
    lid_grid = [
        "........OOOO........",
        ".......OYYYYO.......",
        "..OOOOOOGGGGOOOOOO..",
        ".OYYYYYYYYYYYYYYYYO.",
        ".OGGGGGGGGGGGGGGGGO.",
        "..OOOOOOOOOOOOOOOO..",
    ]
    blit_sprite(img, 122, 19, lid_grid, {
        "O": OUTER_DARK,
        "Y": GOLD_HI,
        "G": COPPER_LINE,
    })
    # Little pouring indicator triangle below pot toward output slot (x=129..135, y=47..50)
    pour_grid = [
        "OOOOO",
        ".OCO.",
        "..O..",
    ]
    blit_sprite(img, 129, 47, pour_grid, {"O": hex_rgba("#8A5F36"), "C": COPPER_HI})

    # Container slot (92, 55) & Output slot (124, 55) + warm sepia ladle between them
    draw_artisan_slot(img, 92, 55)
    draw_artisan_slot(img, 124, 55, accent=True)
    ladle_grid = [
        "OO........",
        ".OO.......",
        "..O.......",
        "..O.......",
        "..O.......",
        "..O.......",
        "..O.......",
        "..O...OOO.",
        "..OO.OCCC.",
        "...OOCCCCO",
        "....OOOOO.",
    ]
    blit_sprite(img, 111, 58, ladle_grid, {"O": hex_rgba("#7D5631"), "C": hex_rgba("#C49C6A")})

    # Unlit hearth flame silhouette at (47, 55) 17x15
    unlit_flame = [
        "........S........",
        ".......SSS.......",
        ".......SSS.......",
        "..S....SSS....S..",
        "..SS..SSCSS..SS..",
        "..SS..SSCSS..SS..",
        "...SS.SSCSS.SS...",
        "...SSSSCCCSSSS...",
        "....SSCCCCCSS....",
        ".....SCCCCCS.....",
        ".................",
        "..SSSSSSSSSSSSS..",
        ".SSCCCCCCCCCCCSS.",
        ".SSSSSSSSSSSSSSS.",
        ".................",
    ]
    blit_sprite(img, 47, 55, unlit_flame, {"S": hex_rgba("#B59369"), "C": hex_rgba("#D6BA92")})

    # Unfilled cooking arrow at (89, 25) 24x17
    arrow_empty = [
        "..............O.........",
        "..............OO........",
        "..............OCO.......",
        "..............OCCO......",
        "..............OCCCO.....",
        ".OOOOOOOOOOOOOOCCCCO....",
        ".OCCCCCCCCCCCCCCCCCCO...",
        ".OCCCCCCCCCCCCCCCCCCCO..",
        ".OCCCCCCCCCCCCCCCCCCCCO.",
        ".OCCCCCCCCCCCCCCCCCCCO..",
        ".OCCCCCCCCCCCCCCCCCCO...",
        ".OOOOOOOOOOOOOOCCCCO....",
        "..............OCCCO.....",
        "..............OCCO......",
        "..............OCO.......",
        "..............OO........",
        "..............O.........",
    ]
    blit_sprite(img, 89, 25, arrow_empty, {"O": hex_rgba("#A8845A"), "C": hex_rgba("#DFC9A6")})

    draw_artisan_inventory(img)

    # Sprite 1: Lit campfire flame at (176, 0) 17x15 (transparent background!)
    lit_flame = [
        "........O........",
        ".......OYO.......",
        ".......OYO.......",
        "..O....OYO....O..",
        "..YO..OYYYO..OY..",
        "..YO..OYWYO..OY..",
        "...YO.OYWYO.OY...",
        "...YOOYWWWYOOY...",
        "....OYYWWWYYO....",
        ".....OYYYYYO.....",
        "....DDLLLLLDD....",
        "..DDLLLLLLLLLDD..",
        ".DLLLLDDDDDLLLLD.",
        ".DDDDDDDDDDDDDDD.",
        ".................",
    ]
    blit_sprite(img, 176, 0, lit_flame, {
        "O": hex_rgba("#D94E1F"),
        "Y": hex_rgba("#FF9B26"),
        "W": hex_rgba("#FFF08A"),
        "L": hex_rgba("#8C5428"),
        "D": hex_rgba("#4A2710"),
    })

    # Sprite 2: Filled honey-gold cooking arrow at (176, 15) 24x17 (transparent background!)
    arrow_full = [
        "..............O.........",
        "..............OO........",
        "..............OYO.......",
        "..............OYYO......",
        "..............OYYYO.....",
        ".OOOOOOOOOOOOOOYYYYO....",
        ".OYYYYYYYYYYYYYYYYYYO...",
        ".OGGGGGGGGGGGGGGGGGGG0..",
        ".OGGGGGGGGGGGGGGGGGGGGO.",
        ".OGGGGGGGGGGGGGGGGGGG0..",
        ".ODDDDDDDDDDDDDDDDDDO...",
        ".OOOOOOOOOOOOOODDDDO....",
        "..............ODDDO.....",
        "..............ODDO......",
        "..............ODO.......",
        "..............OO........",
        "..............O.........",
    ]
    blit_sprite(img, 176, 15, arrow_full, {
        "O": hex_rgba("#6E3F16"),
        "Y": hex_rgba("#FFE278"),
        "G": hex_rgba("#E6A02E"),
        "0": hex_rgba("#E6A02E"),
        "D": hex_rgba("#BA731A"),
    })

    return img


# ============================================================================
# 2. FERMENTATION KEG (keg.png)
# ============================================================================
def generate_keg_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    for row in range(2):
        for col in range(2):
            draw_artisan_slot(img, 34 + col * 18, 17 + row * 18)
    draw_artisan_slot(img, 74, 26)  # Fluid base
    draw_artisan_slot(img, 128, 22, accent=True)  # Fermented brew
    draw_artisan_slot(img, 96, 55)  # Serving container
    draw_artisan_slot(img, 128, 55, accent=True)  # Output

    draw_recessed_trough(img, 33, 58, 89, 67)  # 5-tier thermometer frame
    draw_recessed_trough(img, 95, 26, 120, 35)  # Fermentation progress trough
    draw_small_arrow(img, 114, 58)  # Container -> Output arrow
    draw_artisan_inventory(img)
    return img


# ============================================================================
# 3. COPPER KETTLE (kettle.png)
# ============================================================================
def generate_kettle_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    px = img.load()
    draw_artisan_slot(img, 42, 22)
    draw_artisan_slot(img, 60, 22)
    draw_artisan_slot(img, 124, 22, accent=True)  # Brew preview
    draw_artisan_slot(img, 92, 55)  # Cup slot
    draw_artisan_slot(img, 124, 55, accent=True)  # Output

    # 3-dose vertical copper water sight-glass at (23..34, 45..70)
    draw_recessed_trough(img, 23, 45, 34, 70, bed=hex_rgba("#122634"), rim=hex_rgba("#9E6838"), inner_top=hex_rgba("#09151E"))
    for mark_y in (53, 61):
        px[24, mark_y] = GOLD_MID
        px[33, mark_y] = GOLD_MID

    # Recessed hearth indicator at (51..68, 52..65) with subtle unlit ember motif
    draw_recessed_trough(img, 51, 52, 68, 65, bed=hex_rgba("#382314"), rim=hex_rgba("#8C6338"), inner_top=hex_rgba("#24150B"))
    unlit_mini = [
        "......S.....",
        "..S..SSS..S.",
        "..SS.SSS.SS.",
        "...SSSSSSS..",
        "....SSSSS...",
        "..SSSSSSSSS.",
    ]
    blit_sprite(img, 54, 56, unlit_mini, {"S": hex_rgba("#6E4B2E")})

    # Brewing progress trough at (87..112, 25..34)
    draw_recessed_trough(img, 87, 25, 112, 34)
    draw_small_arrow(img, 110, 58)
    draw_artisan_inventory(img)

    # Kettle Sprite 1: Warm hearth flame (16x12 at 176, 0)
    warm_flame = [
        ".......O........",
        "......OYO.......",
        "..O...OYO....O..",
        "..YO.OYWYO..OY..",
        "...YOOYWYOOOY...",
        "...OYYWWWYYYO...",
        "....OYWWWWYO....",
        ".....OYYYYO.....",
        "..DDLLLLLLLLDD..",
        ".DLLDDDDDDDDLLD.",
        "..DDDDDDDDDDDD..",
        "................",
    ]
    blit_sprite(img, 176, 0, warm_flame, {
        "O": hex_rgba("#D94E1F"),
        "Y": hex_rgba("#FFA22B"),
        "W": hex_rgba("#FFF294"),
        "L": hex_rgba("#8C5428"),
        "D": hex_rgba("#4A2710"),
    })

    # Kettle Sprite 2: Scorching soul-flame (16x12 at 176, 16)
    soul_flame = [
        ".......O........",
        "......OYO.......",
        "..O...OYO....O..",
        "..YO.OYWYO..OY..",
        "...YOOYWYOOOY...",
        "...OYYWWWYYYO...",
        "....OYWWWWYO....",
        ".....OYYYYO.....",
        "..DDLLLLLLLLDD..",
        ".DLLDDDDDDDDLLD.",
        "..DDDDDDDDDDDD..",
        "................",
    ]
    blit_sprite(img, 176, 16, soul_flame, {
        "O": hex_rgba("#1C7C9C"),
        "Y": hex_rgba("#4AD8F5"),
        "W": hex_rgba("#D6FFFF"),
        "L": hex_rgba("#5A4A42"),
        "D": hex_rgba("#2E241E"),
    })
    return img


# ============================================================================
# 4. CRAB TRAP (crab_trap.png)
# ============================================================================
def generate_crab_trap_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    draw_artisan_slot(img, 38, 35)  # Bait slot
    draw_recessed_trough(img, 62, 38, 87, 47)  # Catch progress trough
    draw_recessed_trough(img, 62, 53, 85, 64, bed=hex_rgba("#122634"))  # Submerged status badge
    for i in range(3):
        draw_artisan_slot(img, 96 + i * 18, 35)
    draw_artisan_inventory(img)
    return img


# ============================================================================
# 5. TACKLE BOX (tackle_box.png)
# ============================================================================
def generate_tackle_box_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    px = img.load()

    draw_artisan_slot(img, 26, 35, accent=True)  # Rod dock
    draw_artisan_slot(img, 62, 17)  # Hook
    draw_artisan_slot(img, 62, 35)  # Bobber
    draw_artisan_slot(img, 62, 53)  # Bait

    # Burnished copper-brass rigging connectors from Rod -> Hook / Bobber / Bait
    for x in range(45, 61):
        px[x, 42] = COPPER_HI
        px[x, 43] = COPPER_LINE
    for y in range(25, 62):
        px[52, y] = COPPER_HI
        px[53, y] = COPPER_LINE
    for x in range(52, 61):
        px[x, 25] = COPPER_HI
        px[x, 26] = COPPER_LINE
        px[x, 60] = COPPER_HI
        px[x, 61] = COPPER_LINE
    # Tiny brass junction rivets
    for ry in (25, 42, 60):
        px[52, ry] = GOLD_HI

    # Subtle vertical divider between rigging area & 3x3 spare tackle organizer
    for y in range(18, 69):
        px[88, y] = RULE_SOFT
    px[88, 18] = GOLD_MID
    px[88, 68] = GOLD_MID

    for row in range(3):
        for col in range(3):
            draw_artisan_slot(img, 98 + col * 18, 17 + row * 18)

    draw_artisan_inventory(img)
    return img


# ============================================================================
# 6. ECOLOGY POND CORE (pond_core.png)
# ============================================================================
def generate_pond_core_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    px = img.load()

    draw_artisan_slot(img, 26, 35)  # Fish feed slot

    # Copper-riveted ocean-slate ecology viewport at (50..112, 17..68)
    # Clean 2px vellum breathing room before the 3x2 harvest grid at x=115!
    x0, y0, x1, y1 = 50, 17, 112, 68
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if x == x0 or x == x1 or y == y0 or y == y1:
                px[x, y] = OUTER_DARK
            elif x == x0 + 1 or x == x1 - 1 or y == y0 + 1 or y == y1 - 1:
                px[x, y] = COPPER_HI if (x == x0 + 1 or y == y0 + 1) else COPPER_LINE
            else:
                t = (y - (y0 + 2)) / max(1, (y1 - y0 - 4))
                r = int(17 - t * 6)
                g = int(42 - t * 14)
                b = int(56 - t * 16)
                px[x, y] = (r, g, b, 255)
    # Brass rivets at 4 corners of the ecology viewport
    for rx in (x0 + 1, x1 - 1):
        for ry in (y0 + 1, y1 - 1):
            px[rx, ry] = GOLD_HI

    for row in range(2):
        for col in range(3):
            draw_artisan_slot(img, 116 + col * 18, 26 + row * 18)

    draw_artisan_inventory(img)
    return img


# ============================================================================
# 7. AQUACULTURE CAGE (aquaculture_cage.png)
# ============================================================================
def generate_aquaculture_cage_texture() -> Image.Image:
    img = draw_artisan_panel(256, 256, 176, 166)
    draw_artisan_slot(img, 26, 26, accent=True)  # Broodstock fish
    draw_artisan_slot(img, 26, 48)  # Fish feed
    # Properly aligned progress trough (62..87, 38..47) & water status badge (62..85, 53..64)
    draw_recessed_trough(img, 62, 38, 87, 47)
    draw_recessed_trough(img, 62, 53, 85, 64, bed=hex_rgba("#122634"))
    for i in range(3):
        draw_artisan_slot(img, 112 + i * 18, 35)
    draw_artisan_inventory(img)
    return img


# ============================================================================
# 8. TASTE JOURNAL (taste_journal.png) - 268x224 in 512x256
# ============================================================================
def generate_taste_journal_texture() -> Image.Image:
    pw, ph = 268, 224
    img = draw_artisan_panel(512, 256, pw, ph, border_thick=6, large_clasps=True, double_rule=True)
    px = img.load()
    # Decorative top header flourishes flanking title at y=17
    for ox in range(26, 84):
        px[ox, 17] = RULE_SOFT
        px[pw - 1 - ox, 17] = RULE_SOFT
    for cx in (86, pw - 87):
        px[cx, 17] = GOLD_MID
        px[cx - 1, 17] = GOLD_MID
        px[cx + 1, 17] = GOLD_MID
        px[cx, 16] = GOLD_HI
        px[cx, 18] = GOLD_DARK
    return img


# ============================================================================
# 9. WORKSTATION RECIPE GUIDE DRAWER (recipe_guide_panel.png) - 148x166 in 256x256
# ============================================================================
def generate_recipe_guide_texture() -> Image.Image:
    return draw_artisan_panel(256, 256, 148, 166, border_thick=4, large_clasps=False, double_rule=False)


def generate_all_unified_guis() -> int:
    GUI_DIR.mkdir(parents=True, exist_ok=True)
    generate_cooking_pot_texture().save(GUI_DIR / "cooking_pot.png")
    generate_keg_texture().save(GUI_DIR / "keg.png")
    generate_kettle_texture().save(GUI_DIR / "kettle.png")
    generate_crab_trap_texture().save(GUI_DIR / "crab_trap.png")
    generate_tackle_box_texture().save(GUI_DIR / "tackle_box.png")
    generate_pond_core_texture().save(GUI_DIR / "pond_core.png")
    generate_aquaculture_cage_texture().save(GUI_DIR / "aquaculture_cage.png")
    generate_taste_journal_texture().save(GUI_DIR / "taste_journal.png")
    generate_recipe_guide_texture().save(GUI_DIR / "recipe_guide_panel.png")
    return 9


if __name__ == "__main__":
    count = generate_all_unified_guis()
    print(f"Generated {count} unified artisan GUI textures.")


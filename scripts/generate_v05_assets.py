#!/usr/bin/env python3
"""
Deterministic v0.5.0 visual asset & fish species JSON generator for Hearth & Harvest.
Generates:
  - 90 crisp 16x16 RGBA pixel-art item textures
  - 34 crisp 16x16 RGBA pixel-art block textures
  - 3 Minecraft-faithful 256x256 RGBA GUI textures
  - 22 data-driven fish species JSON files matching FishSpeciesCatalog.java
"""

from __future__ import annotations

import json
from pathlib import Path
from typing import Dict, List, Optional, Tuple
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ITEM_DIR = ROOT / "src/main/resources/assets/hearthharvest/textures/item"
BLOCK_DIR = ROOT / "src/main/resources/assets/hearthharvest/textures/block"
GUI_DIR = ROOT / "src/main/resources/assets/hearthharvest/textures/gui"
SPECIES_DIR = ROOT / "src/main/resources/data/hearthharvest/fishing/species"

RGBA = Tuple[int, int, int, int]
TRANSPARENT: RGBA = (0, 0, 0, 0)


def hex_rgba(h: str, a: int = 255) -> RGBA:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c: RGBA, factor: float) -> RGBA:
    r, g, b, a = c
    return (
        max(0, min(255, int(round(r * factor)))),
        max(0, min(255, int(round(g * factor)))),
        max(0, min(255, int(round(b * factor)))),
        a,
    )


def render_grid(grid: List[str], palette: Dict[str, RGBA]) -> Image.Image:
    assert len(grid) == 16, f"Expected 16 rows, got {len(grid)}"
    img = Image.new("RGBA", (16, 16), TRANSPARENT)
    px = img.load()
    for y, row in enumerate(grid):
        assert len(row) == 16, f"Row {y} has length {len(row)}, expected 16"
        for x, ch in enumerate(row):
            if ch != "." and ch != " ":
                px[x, y] = palette[ch]
    return img


def auto_outline(img: Image.Image, outline_color: Optional[RGBA] = None) -> Image.Image:
    """Adds a crisp 1px dark-tinted outline around opaque pixels on transparent neighbors."""
    out = img.copy()
    src = img.load()
    dst = out.load()
    for y in range(16):
        for x in range(16):
            if src[x, y][3] == 0:
                neighbors = []
                for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 16 and 0 <= ny < 16 and src[nx, ny][3] > 200:
                        neighbors.append(src[nx, ny])
                if neighbors:
                    if outline_color is not None:
                        dst[x, y] = outline_color
                    else:
                        avg_r = sum(c[0] for c in neighbors) // len(neighbors)
                        avg_g = sum(c[1] for c in neighbors) // len(neighbors)
                        avg_b = sum(c[2] for c in neighbors) // len(neighbors)
                        dst[x, y] = (
                            max(18, int(avg_r * 0.35)),
                            max(14, int(avg_g * 0.32)),
                            max(18, int(avg_b * 0.38)),
                            255,
                        )
    return out


# ============================================================================
# 1. ITEM SPRITE TEMPLATES (16x16 Pixel Art)
# ============================================================================

FISH_CLASSIC = [
    "................",
    "................",
    "......fff.......",
    ".....fHHHf......",
    "....HBBBBBH.....",
    "...HBMMeBBBH..t.",
    "..HBBMMBBBBBHtt.",
    "..BBBBBBBBBBttt.",
    "..BBBBBBBBBBttt.",
    "...SSBBBBBBStt..",
    "....SSBBBBSS..t.",
    ".....fSSSSf.....",
    "......ff........",
    "................",
    "................",
    "................",
]

FISH_SLENDER = [
    "................",
    "................",
    "................",
    "......ffff......",
    "....HHBBBBHH....",
    "...HBMMeBBBBH.t.",
    "..HBBBBBBBBBBtt.",
    "..BBBBBBBBBBBtt.",
    "...SSBBBBBBBS.t.",
    "....SSSSSSSS....",
    "......ff..ff....",
    "................",
    "................",
    "................",
    "................",
    "................",
]

FISH_EEL = [
    "................",
    "................",
    ".......HHHH.....",
    ".....HHBBBBH....",
    "....HBBBBBBBH...",
    "...HBBH...HBBH..",
    "...HBBH...HBBH..",
    "..HBMMe...HBBH..",
    "..HBBBB...HBBH..",
    "...SSSS...HBBH..",
    "..........HBBH..",
    ".........HBBH...",
    "........HBBH....",
    ".......ttt......",
    "................",
    "................",
]

FISH_FLAT = [
    "................",
    "................",
    ".....fffff......",
    "....fHHHHHf.....",
    "...HBBBBBBBH....",
    "..HBBMMeBBBBH...",
    "..HBBBBBBBBBH.t.",
    "..HBBBBBBBBBBtt.",
    "..HBBBBBBBBBBtt.",
    "..HBBBBBBBBBH.t.",
    "...SSBBBBBBSS...",
    "....fSSSSSf.....",
    ".....fffff......",
    "................",
    "................",
    "................",
]

FISH_URCHIN = [
    "................",
    ".......t........",
    "...t...t...t....",
    "....t.fHf.t.....",
    "....fHHHHHf.....",
    "..ttHBBBBBHtt...",
    "...tHBMMeBHt....",
    ".tttBBBBBBBttt..",
    "...tHBBBBBHt....",
    "..ttHSSSSSHtt...",
    "....fSSSSSf.....",
    "....t.fSf.t.....",
    "...t...t...t....",
    ".......t........",
    "................",
    "................",
]

FISH_JELLY = [
    "................",
    ".....HHHHH......",
    "...HHBBBBBH.....",
    "..HBBMMMMBBH....",
    "..HBBBBBBBBH....",
    "..HBMMeMeBBH....",
    "..HBBBBBBBBH....",
    "...SSSSSSSS.....",
    "...t..t..t.t....",
    "..t...t..t..t...",
    "..t..t...t..t...",
    "...t.t..t..t....",
    "...t..t.t..t....",
    "....t...t.......",
    "................",
    "................",
]

FISH_RAY = [
    "................",
    ".......HH.......",
    "......HBBH......",
    ".....HBBBBH.....",
    "...HHBBBBBBHH...",
    "..HBBMMeMeBBBH..",
    ".HBBBBBBBBBBBBH.",
    "..HBBBBBBBBBBH..",
    "...SSBBBBBBSS...",
    ".....SSBBSS.....",
    "......SSSS......",
    ".......tt.......",
    ".......t........",
    "........t.......",
    "........t.......",
    "................",
]

FISH_LANTERN = [
    "................",
    "..LL............",
    ".L..f..fff......",
    "....f.fHHHf.....",
    "....fHBBBBBH....",
    "...HBBMMeBBBH.t.",
    "..HBBBBBBBBBBtt.",
    "..HBBBBBBBBBBtt.",
    "...SSBBBBBBBS.t.",
    "....fSSSSSSf....",
    "......ffff......",
    "................",
    "................",
    "................",
    "................",
    "................",
]


def make_fish(template: List[str], base: str, hi: str, shade_c: str, fin: str, mark: str, eye: str = "#1B1B24", glow: str = "#80FFFF") -> Image.Image:
    pal = {
        "B": hex_rgba(base),
        "H": hex_rgba(hi),
        "S": hex_rgba(shade_c),
        "f": hex_rgba(fin),
        "t": shade(hex_rgba(fin), 0.9),
        "M": hex_rgba(mark),
        "e": hex_rgba(eye),
        "L": hex_rgba(glow),
    }
    return auto_outline(render_grid(template, pal))


def generate_item_textures() -> int:
    ITEM_DIR.mkdir(parents=True, exist_ok=True)
    items: Dict[str, Image.Image] = {}

    # 1. 18 New Fish Species
    items["koi"] = make_fish(FISH_CLASSIC, "#F26D3D", "#FF9A68", "#C84B24", "#FFF5E8", "#FFFFFF")
    items["river_trout"] = make_fish(FISH_SLENDER, "#72A68C", "#9BC9B1", "#4C7561", "#D89A78", "#E38B82")
    items["swamp_catfish"] = make_fish(FISH_SLENDER, "#616B4A", "#838F66", "#3F472F", "#4A5238", "#9CA67A")
    items["bluefin_tuna"] = make_fish(FISH_CLASSIC, "#2F5F99", "#5289C7", "#1B3B66", "#E8C547", "#B8D0E8")
    items["red_snapper"] = make_fish(FISH_CLASSIC, "#DF5C4B", "#F58676", "#A63A2E", "#F2A088", "#FFD1B8")
    items["coral_butterflyfish"] = make_fish(FISH_FLAT, "#F5D042", "#FFE97D", "#C49E23", "#FFFFFF", "#2B2D3A")
    items["frost_salmon"] = make_fish(FISH_SLENDER, "#9CD6F5", "#CBEBFF", "#5C9DC2", "#F28D80", "#E3F6FF")
    items["glacial_lanternfish"] = make_fish(FISH_LANTERN, "#387C9E", "#65B2D4", "#1F4B66", "#5EE8FF", "#A6F6FF", glow="#7CF7FF")
    items["sea_urchin"] = make_fish(FISH_URCHIN, "#5B2E6E", "#854A9E", "#381A45", "#2B1236", "#F2A649")
    items["crystal_cavefish"] = make_fish(FISH_LANTERN, "#B882F5", "#D9B3FF", "#7B4BB8", "#E6C7FF", "#FFFFFF", glow="#E3B3FF")
    items["moss_eel"] = make_fish(FISH_EEL, "#5E9E47", "#87C76B", "#3A6B2A", "#9ED977", "#C8E899")
    items["abyssal_flounder"] = make_fish(FISH_FLAT, "#1E5E6E", "#34899E", "#103540", "#4DE0D6", "#7AF2E8")
    items["magma_carp"] = make_fish(FISH_CLASSIC, "#F06824", "#FFA047", "#A33610", "#FFE066", "#422520")
    items["basalt_eel"] = make_fish(FISH_EEL, "#4A444F", "#6F6775", "#2C2730", "#F06824", "#FF9A3D")
    items["soul_lanternfish"] = make_fish(FISH_LANTERN, "#2D7A8A", "#57B8C9", "#1B4B57", "#3FD6E6", "#8CF5FF", glow="#5CF2FF")
    items["chorus_koi"] = make_fish(FISH_CLASSIC, "#C675E8", "#E6A6FF", "#8743A6", "#F5E6FF", "#FFFFFF")
    items["void_jelly"] = make_fish(FISH_JELLY, "#9B52FF", "#C694FF", "#5F24B8", "#D9B3FF", "#FFE680")
    items["starlight_ray"] = make_fish(FISH_RAY, "#3B3159", "#645494", "#211B36", "#E8D878", "#FFF2A6")

    # 2. Tools, Containers & Books
    rod_grid = [
        "..............CC",
        ".............CC.",
        "............BB.L",
        "...........BB..L",
        "..........BB...L",
        ".........CC....L",
        "........BB.....L",
        ".......BB......L",
        "......BB.......L",
        ".....CC........H",
        "....BB........HH",
        "...BB...........",
        "..GG............",
        ".GG.............",
        ".G..............",
        "................",
    ]
    rod_cast_grid = [
        "..............CC",
        ".............CC.",
        "............BB..",
        "...........BB...",
        "..........BB....",
        ".........CC.....",
        "........BB......",
        ".......BB.......",
        "......BB........",
        ".....CC.........",
        "....BB..........",
        "...BB...........",
        "..GG............",
        ".GG.............",
        ".G..............",
        "................",
    ]
    rod_pal = {
        "B": hex_rgba("#9EBF5E"),
        "C": hex_rgba("#D67D4B"),
        "G": hex_rgba("#6E472B"),
        "L": hex_rgba("#DCE8EE"),
        "H": hex_rgba("#D9483B"),
    }
    items["bamboo_copper_rod"] = auto_outline(render_grid(rod_grid, rod_pal))
    items["bamboo_copper_rod_cast"] = auto_outline(render_grid(rod_cast_grid, rod_pal))

    bucket_grid = [
        ".....MMMMMM.....",
        "....M......M....",
        "...M..FFF...M...",
        "...MMFWWFFMMM...",
        "...MGGGGGGGGM...",
        "...MGGWWWWGGM...",
        "...MGWWFFWWGM...",
        "...MGWWWWWWGM...",
        "....MGGGGGGM....",
        "....MGGGGGGM....",
        "....MSSSSSSM....",
        ".....MSSSSM.....",
        "......MMMM......",
        "................",
        "................",
        "................",
    ]
    items["live_fish_bucket"] = auto_outline(render_grid(bucket_grid, {
        "M": hex_rgba("#9BA3AB"),
        "G": hex_rgba("#767E87"),
        "S": hex_rgba("#525A63"),
        "W": hex_rgba("#4CA6E0"),
        "F": hex_rgba("#F26D3D"),
    }))

    keepnet_grid = [
        ".....RRRRRR.....",
        "....R......R....",
        "...RRRRRRRRRR...",
        "...N.N.N.N.NN...",
        "...NNNNNNNNNN...",
        "....N.NFFN.N....",
        "....NNNNNNNN....",
        "....N.NFFN.N....",
        "....NNNNNNNN....",
        ".....N.NN.N.....",
        ".....NNNNNN.....",
        "......NNNN......",
        "................",
        "................",
        "................",
        "................",
    ]
    items["woven_keepnet"] = auto_outline(render_grid(keepnet_grid, {
        "R": hex_rgba("#B8894B"),
        "N": hex_rgba("#D9C08B"),
        "F": hex_rgba("#72A68C"),
    }))

    journal_grid = [
        "................",
        "....BBBBBBBB....",
        "...BCCCCCCCCB...",
        "...BCGGGGGGCB...",
        "...BCGFFFFGCB...",
        "...BCGFGGFGCB...",
        "...BCGGGGGGCB...",
        "...BCCCCCCCCB...",
        "...BCCCCCCCCB...",
        "...BCCCCCCCCB...",
        "...BCCCCCCCCB...",
        "...BPPPPPPPPB...",
        "....BBBBBBBB....",
        "................",
        "................",
        "................",
    ]
    items["angler_journal"] = auto_outline(render_grid(journal_grid, {
        "B": hex_rgba("#5C3721"),
        "C": hex_rgba("#8C5432"),
        "G": hex_rgba("#E8C252"),
        "F": hex_rgba("#4FA3C7"),
        "P": hex_rgba("#F2E5C6"),
    }))

    # 3. Hooks (5)
    hook_grid = [
        "................",
        "........OO......",
        "........O.O.....",
        ".........MM.....",
        ".........MM.....",
        ".........MM.....",
        ".........MM.....",
        "....BB...MM.....",
        "...B.MM..MM.....",
        ".....MM..MM.....",
        ".....MM..MM.....",
        "......MMMM......",
        ".......MM.......",
        "................",
        "................",
        "................",
    ]
    for name, m_col, b_col, o_col in [
        ("barbed_steady_hook", "#B4BDC4", "#E6EEF5", "#D67D4B"),
        ("live_catch_hook", "#8FC98A", "#D4F5CE", "#E8C252"),
        ("dredge_claw_hook", "#C78B46", "#F2C47E", "#8A5628"),
        ("obsidian_lava_hook", "#3D2B4F", "#F06824", "#FFAA47"),
        ("void_resonance_hook", "#8D52E8", "#E6B8FF", "#FFE680"),
    ]:
        items[name] = auto_outline(render_grid(hook_grid, {
            "M": hex_rgba(m_col),
            "B": hex_rgba(b_col),
            "O": hex_rgba(o_col),
        }))

    # 4. Bobbers (4)
    bobber_grid = [
        "................",
        ".......MM.......",
        ".......MM.......",
        "......TTTT......",
        ".....TTTTTT.....",
        "....TTTHHTTT....",
        "....TTTTTTTT....",
        "....BBBBBBBB....",
        "....BBBBBBBB....",
        ".....BBBBBB.....",
        "......BBBB......",
        ".......MM.......",
        ".......MM.......",
        "................",
        "................",
        "................",
    ]
    for name, top_c, bot_c, hi_c, m_c in [
        ("cork_wide_bobber", "#D9483B", "#C99A63", "#FF8578", "#8A5B36"),
        ("copper_bell_bobber", "#D67D4B", "#E8C252", "#FFB580", "#734226"),
        ("luminous_jelly_bobber", "#5EE8FF", "#9B52FF", "#D4FFFF", "#465873"),
        ("trophy_lure_bobber", "#F2C446", "#3E8EDE", "#FFF2A6", "#B88425"),
    ]:
        items[name] = auto_outline(render_grid(bobber_grid, {
            "T": hex_rgba(top_c),
            "B": hex_rgba(bot_c),
            "H": hex_rgba(hi_c),
            "M": hex_rgba(m_c),
        }))

    # 5. Baits (5), Feeds (3), Chum (1)
    worm_grid = [
        "................",
        "................",
        ".....HHH........",
        "....HBBBH.......",
        "....HBBBH.......",
        ".....SBBH.......",
        "......SBBH......",
        ".......SBBH.....",
        ".......HBBH.....",
        "......HBBBH.....",
        ".....HBBBS......",
        "....HBBBS.......",
        "....SSSS........",
        "................",
        "................",
        "................",
    ]
    items["garden_worm"] = auto_outline(render_grid(worm_grid, {
        "B": hex_rgba("#D97A73"),
        "H": hex_rgba("#F2A69E"),
        "S": hex_rgba("#A34E49"),
    }))

    pouch_grid = [
        "................",
        "......TTTT......",
        ".....TGGGG......",
        "......TTTT......",
        "....BBBBBBBB....",
        "...BBHHHHHHBB...",
        "...BBMMMMMMBB...",
        "...BBMMMMMMBB...",
        "...BBBBBBBBBB...",
        "...BBSSSSSSBB...",
        "....SSSSSSSS....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, bag, hi, sh, mark, tie in [
        ("grain_bait", "#D9B871", "#F2DA9B", "#A68646", "#E8C858", "#8C5432"),
        ("shrimp_bait", "#E88468", "#FFB096", "#B5553C", "#FFF0E6", "#8C5432"),
        ("spicy_lava_bait", "#C43B2B", "#F06824", "#7D1E14", "#FFE066", "#3B2828"),
        ("chorus_void_bait", "#8F4EC4", "#C68CFF", "#572882", "#FFE680", "#4A2E6B"),
        ("grain_fish_feed", "#C9A663", "#E8C987", "#8F6F36", "#78A84C", "#6E472B"),
        ("shrimp_fish_feed", "#D67A63", "#F5A58E", "#9C4A38", "#F5D042", "#6E472B"),
        ("mystic_fish_feed", "#4A8FC4", "#7EC2F5", "#2B5B85", "#C675E8", "#E8C252"),
    ]:
        items[name] = auto_outline(render_grid(pouch_grid, {
            "B": hex_rgba(bag),
            "H": hex_rgba(hi),
            "S": hex_rgba(sh),
            "M": hex_rgba(mark),
            "T": hex_rgba(tie),
            "G": hex_rgba("#E8C252"),
        }))

    chum_grid = [
        "................",
        "................",
        ".....BBBBBB.....",
        "....BHHMMHBB....",
        "...BBHMMMMBBB...",
        "...BMMBBBBMMB...",
        "...BBBBMMBBBB...",
        "...BMMBBBBSSB...",
        "....BBSSSSBB....",
        ".....SSSSSS.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["chum_ball"] = auto_outline(render_grid(chum_grid, {
        "B": hex_rgba("#B86B52"),
        "H": hex_rgba("#E09379"),
        "S": hex_rgba("#7D3E2C"),
        "M": hex_rgba("#E8C496"),
    }))

    # 6. Blind-Box Pearls, Shells, Relics, Bottle & Order Slip
    oyster_grid = [
        "................",
        ".....SSSSSS.....",
        "...SSHHHHHHSS...",
        "..SHHBBBBBBHHS..",
        "..SBBPPPPPPBBS..",
        "..SBPWWWWWWPBS..",
        "..SBPWPPPPWPBS..",
        "...SBBPPPPBBS...",
        "....SSBBBBSS....",
        ".....SSSSSS.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["pearl_oyster"] = auto_outline(render_grid(oyster_grid, {
        "S": hex_rgba("#596270"),
        "H": hex_rgba("#9AA4B3"),
        "B": hex_rgba("#7A8494"),
        "P": hex_rgba("#F5EFE6"),
        "W": hex_rgba("#FFFFFF"),
    }))

    orb_grid = [
        "................",
        "................",
        ".....HHHHHH.....",
        "....HHWWWWBB....",
        "...HHWWBBBBBB...",
        "...HBBBBBBBBB...",
        "...BBBBBBBBBS...",
        "...BBBBBBBBSS...",
        "....BBBBBBSS....",
        ".....SSSSSS.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, base_c, hi_c, sh_c, w_c in [
        ("white_pearl", "#E8E3DA", "#FAF8F2", "#B5ADA0", "#FFFFFF"),
        ("black_pearl", "#343045", "#6B638C", "#1A1724", "#C4B8FF"),
        ("neptune_pearl", "#38C2C9", "#8CF5FA", "#1B7A85", "#E6FFFF"),
        ("glass_fishing_float", "#5EC4A8", "#A6F2DC", "#2F7D69", "#FFFFFF"),
    ]:
        items[name] = auto_outline(render_grid(orb_grid, {
            "B": hex_rgba(base_c),
            "H": hex_rgba(hi_c),
            "S": hex_rgba(sh_c),
            "W": hex_rgba(w_c),
        }))

    conch_grid = [
        "................",
        ".......HH.......",
        "......HBBH......",
        ".....HBBBBH.....",
        "....HBBPPBBH....",
        "...HBBPPPPBBH...",
        "..HBBPPSSPPBBH..",
        "..HBBPPSSPPBBH..",
        "...SSBBBBBBSS...",
        "....SSSSSSSS....",
        ".....SSSSSS.....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["conch_shell"] = auto_outline(render_grid(conch_grid, {
        "B": hex_rgba("#E8BFA8"),
        "H": hex_rgba("#FFF0E6"),
        "S": hex_rgba("#B8856C"),
        "P": hex_rgba("#F08A78"),
    }))
    items["scallop_shell"] = auto_outline(render_grid(conch_grid, {
        "B": hex_rgba("#F2D9B3"),
        "H": hex_rgba("#FFF5E0"),
        "S": hex_rgba("#C29E6E"),
        "P": hex_rgba("#E8B478"),
    }))
    items["nautilus_shard"] = auto_outline(render_grid(conch_grid, {
        "B": hex_rgba("#D6C7B2"),
        "H": hex_rgba("#F5EDE0"),
        "S": hex_rgba("#8C7A65"),
        "P": hex_rgba("#6E9E9E"),
    }))

    compass_grid = [
        "................",
        ".......GG.......",
        ".....GGGGGG.....",
        "....GWWWWWGG....",
        "...GWWWRRWWWG...",
        "...GWWWRRWWWG...",
        "...GWWWBBWWWG...",
        "...GWWWBBWWWG...",
        "....GWWWWWGG....",
        ".....GGGGGG.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["brass_compass_relic"] = auto_outline(render_grid(compass_grid, {
        "G": hex_rgba("#D6A246"),
        "W": hex_rgba("#F2E8D5"),
        "R": hex_rgba("#D9483B"),
        "B": hex_rgba("#38588A"),
    }))

    anchor_grid = [
        "................",
        ".......RR.......",
        "......R..R......",
        ".......RR.......",
        "....RRRRRRRR....",
        ".......RR.......",
        ".......RR.......",
        "..R....RR....R..",
        "..RR...RR...RR..",
        "...RR..RR..RR...",
        "....RRRRRRRR....",
        "......RRRR......",
        "................",
        "................",
        "................",
        "................",
    ]
    items["rusty_anchor_charm"] = auto_outline(render_grid(anchor_grid, {
        "R": hex_rgba("#9E5B3C"),
    }))

    pottery_grid = [
        "................",
        ".....BBBBBB.....",
        "......BBBB......",
        ".....BCCCCB.....",
        "....BCGGGGCB....",
        "...BCCBBBBCCB...",
        "...BCCCCCCCCB...",
        "...BCGGGGGGCB...",
        "....BCCCCCCB....",
        ".....BBBBBB.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["shipwreck_pottery"] = auto_outline(render_grid(pottery_grid, {
        "B": hex_rgba("#8C4B32"),
        "C": hex_rgba("#BA6B49"),
        "G": hex_rgba("#4CA6A6"),
    }))

    bottle_grid = [
        "................",
        ".......CC.......",
        ".......CC.......",
        "......GGGG......",
        "......GGGG......",
        ".....GWWWWG.....",
        "....GWPPPPWG....",
        "....GWPPPPWG....",
        "....GWPPPPWG....",
        "....GWWWWWWG....",
        ".....GGGGGG.....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["drift_bottle"] = auto_outline(render_grid(bottle_grid, {
        "C": hex_rgba("#B8844B"),
        "G": hex_rgba("#7AC9B8"),
        "W": hex_rgba("#BCEBE0"),
        "P": hex_rgba("#F2E5C6"),
    }))

    order_grid = [
        "................",
        "...PPPPPPPPPP...",
        "...PTTTTTTTTP...",
        "...PPPPPPPPPP...",
        "...PTTTTTTPPP...",
        "...PPPPPPPPPP...",
        "...PTTTTTTRRP...",
        "...PPPPPPPRRP...",
        "...PTTTTTTPPP...",
        "...PPPPPPPPPP...",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["seasonal_catch_order"] = auto_outline(render_grid(order_grid, {
        "P": hex_rgba("#F2E3C2"),
        "T": hex_rgba("#7A5A3E"),
        "R": hex_rgba("#C93B3B"),
    }))

    # 7. Byproducts, Fillets & Condiments
    roe_grid = [
        "................",
        "................",
        "......HHHH......",
        "....HHBBBBHH....",
        "...HBHBBBBHBB...",
        "...BBBBHHBBBB...",
        "...BBBHBBBBBB...",
        "....BBSSSSBB....",
        ".....SSSSSS.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, b_c, h_c, s_c in [
        ("fish_roe", "#E86A38", "#FFA073", "#B03E1A"),
        ("golden_roe", "#F2BC38", "#FFE885", "#BA8218"),
        ("koi_scale", "#F2794B", "#FFD4B8", "#B84725"),
        ("frost_gel", "#7AE0F5", "#D4F9FF", "#3F9AB5"),
        ("void_gel", "#9B52FF", "#D9B3FF", "#5B21B5"),
        ("sea_salt", "#E8EEF2", "#FFFFFF", "#B8C4CC"),
    ]:
        items[name] = auto_outline(render_grid(roe_grid, {
            "B": hex_rgba(b_c),
            "H": hex_rgba(h_c),
            "S": hex_rgba(s_c),
        }))

    # Bottles: ember_fish_oil, fish_sauce, glacial_berry_fizz
    for name, liq, hi, cork in [
        ("ember_fish_oil", "#F07824", "#FFC466", "#8C5432"),
        ("fish_sauce", "#6E3A24", "#A66142", "#B8844B"),
        ("glacial_berry_fizz", "#5ED6F5", "#C4F6FF", "#D95278"),
    ]:
        items[name] = auto_outline(render_grid(bottle_grid, {
            "C": hex_rgba(cork),
            "G": hex_rgba("#D4E8F0"),
            "W": hex_rgba(hi),
            "P": hex_rgba(liq),
        }))

    # Fillets (10)
    fillet_grid = [
        "................",
        "................",
        ".....HHHHHH.....",
        "...HHBBBBBBHH...",
        "..HBBMMBBMMBBH..",
        "..HBBBBBBBBBBH..",
        "..HBBMMBBMMBBH..",
        "...SSBBBBBBSS...",
        "....SSSSSSSS....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, b_c, h_c, s_c, m_c in [
        ("white_fish_fillet", "#EDE6DC", "#FFFFFF", "#C4B9AB", "#D9CFC3"),
        ("cooked_white_fish_fillet", "#E3B878", "#F7DA9E", "#A8793E", "#C49558"),
        ("fatty_fish_fillet", "#E87A64", "#FFA894", "#B54D3A", "#FFF0E6"),
        ("cooked_fatty_fish_fillet", "#C95B3C", "#EB8A68", "#8A331E", "#E8B899"),
        ("eel_cut", "#6E8562", "#9CB58E", "#46593C", "#E8DFD1"),
        ("grilled_eel", "#9E5128", "#CC7945", "#612C12", "#E8B868"),
        ("magma_fish_cut", "#E85D2A", "#FF9A57", "#9C2F12", "#FFE066"),
        ("seared_magma_fish", "#A83B1E", "#E06A38", "#5C1B0D", "#FFAA47"),
        ("void_fish_fillet", "#A66BE8", "#D4B3FF", "#6B38A6", "#F0E6FF"),
        ("chilled_void_sashimi", "#82C4E8", "#C4ECFF", "#467FA6", "#D9B3FF"),
    ]:
        items[name] = auto_outline(render_grid(fillet_grid, {
            "B": hex_rgba(b_c),
            "H": hex_rgba(h_c),
            "S": hex_rgba(s_c),
            "M": hex_rgba(m_c),
        }))

    # Aged Caviar tin
    jar_grid = [
        "................",
        ".....LLLLLL.....",
        "....LGGGGGG.....",
        "...BCCCCCCCCB...",
        "...BCMMMMMMCB...",
        "...BCMMMMMMCB...",
        "...BCMMMMMMCB...",
        "...BCCCCCCCCB...",
        "....BBBBBBBB....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["aged_caviar"] = auto_outline(render_grid(jar_grid, {
        "L": hex_rgba("#D6A246"),
        "G": hex_rgba("#F2D078"),
        "B": hex_rgba("#2B3445"),
        "C": hex_rgba("#465570"),
        "M": hex_rgba("#1E1E28"),
    }))

    # 8. 15 New Seafood & Tri-Realm Dishes + Feast/Quiche item icons
    bowl_grid = [
        "................",
        "................",
        "....FFFFFFFF....",
        "...FHHMMMMHHF...",
        "..FFMMMMMMMMFF..",
        "..BBBBBBBBBBBB..",
        "..BCCCCCCCCCCB..",
        "...BCCCCCCCCB...",
        "....BSSSSSSB....",
        ".....BBBBBB.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    plate_grid = [
        "................",
        "................",
        ".....FFFFFF.....",
        "...FFHHMMHHFF...",
        "..FMMMMMMMMMMF..",
        "..PPPPPPPPPPPP..",
        "...PSSSSSSSSP...",
        "....PPPPPPPP....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, grid, main_c, hi_c, garnish_c, dish_c, dish_s in [
        ("lemon_butter_snapper", plate_grid, "#DF5C4B", "#F5D042", "#78A84C", "#F0ECE4", "#C4BDB2"),
        ("unagi_don", bowl_grid, "#9E5128", "#E8B868", "#F2EDE4", "#3B2828", "#241717"),
        ("sea_urchin_pasta", plate_grid, "#F2C452", "#FFE694", "#E88B38", "#F0ECE4", "#C4BDB2"),
        ("garlic_butter_shrimp", plate_grid, "#E87A5C", "#F5D882", "#6EA64C", "#F0ECE4", "#C4BDB2"),
        ("swamp_catfish_chowder", bowl_grid, "#E8D9B8", "#FFF5E0", "#618A4A", "#8C5432", "#5C351E"),
        ("spicy_magma_fish_soup", bowl_grid, "#E84B24", "#FFA047", "#FFE066", "#3D2B2E", "#24181A"),
        ("fish_ochazuke", bowl_grid, "#A6C978", "#F2EDE4", "#E88A68", "#4A6E7A", "#2E4752"),
        ("chorus_sashimi_plate", plate_grid, "#C675E8", "#F0D4FF", "#7AC9B8", "#3B3159", "#241D38"),
        ("caviar_toast", plate_grid, "#D69E58", "#F2C882", "#262630", "#F0ECE4", "#C4BDB2"),
        ("void_jelly_parfait", bowl_grid, "#9B52FF", "#E6B8FF", "#FFE680", "#D4E8F0", "#9CB8C4"),
        ("tuna_sashimi_bowl", bowl_grid, "#D94B4B", "#F2EDE4", "#78A84C", "#2B3A52", "#1A2436"),
        ("harbor_seafood_platter", plate_grid, "#E87A5C", "#F2C446", "#5EC4A8", "#B8844B", "#7D542B"),
        ("harbor_seafood_platter_block", plate_grid, "#DF5C4B", "#F5D042", "#72A68C", "#A67542", "#6E472B"),
    ]:
        items[name] = auto_outline(render_grid(grid, {
            "F": hex_rgba(main_c),
            "H": hex_rgba(hi_c),
            "M": hex_rgba(garnish_c),
            "B": hex_rgba(dish_c),
            "C": shade(hex_rgba(dish_c), 1.1),
            "P": hex_rgba(dish_c),
            "S": hex_rgba(dish_s),
        }))

    skewer_grid = [
        "................",
        ".............SS.",
        "...........HHSS.",
        "..........HBB...",
        ".........HBB....",
        "........GGG.....",
        ".......HBB......",
        "......HBB.......",
        ".....GGG........",
        "....HBB.........",
        "...SS...........",
        "..SS............",
        "................",
        "................",
        "................",
        "................",
    ]
    items["grilled_seafood_skewer"] = auto_outline(render_grid(skewer_grid, {
        "S": hex_rgba("#C9A66B"),
        "B": hex_rgba("#E06D46"),
        "H": hex_rgba("#FFA073"),
        "G": hex_rgba("#78A84C"),
    }))

    quiche_slice_grid = [
        "................",
        "................",
        "......CCCC......",
        ".....CYYYYC.....",
        "....CYYRRYYC....",
        "...CYYYYYYYYC...",
        "..CYYRRYYRRYYC..",
        "..CCCCCCCCCCCC..",
        "...SSSSSSSSSS...",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["golden_roe_quiche_slice"] = auto_outline(render_grid(quiche_slice_grid, {
        "C": hex_rgba("#C98E46"),
        "Y": hex_rgba("#F2D06B"),
        "R": hex_rgba("#E88224"),
        "S": hex_rgba("#946229"),
    }))

    quiche_whole_grid = [
        "................",
        "................",
        "....CCCCCCCC....",
        "...CYYYYYYYYC...",
        "..CYYRRYYRRYYC..",
        "..CYYYYYYYYYYC..",
        "..CYYRRYYRRYYC..",
        "...CYYYYYYYYC...",
        "....CCCCCCCC....",
        ".....SSSSSS.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    items["golden_roe_quiche"] = auto_outline(render_grid(quiche_whole_grid, {
        "C": hex_rgba("#C98E46"),
        "Y": hex_rgba("#F2D06B"),
        "R": hex_rgba("#E88224"),
        "S": hex_rgba("#946229"),
    }))

    for name, img in items.items():
        img.save(ITEM_DIR / f"{name}.png")
    return len(items)


# ============================================================================
# 2. BLOCK TEXTURES (16x16 Pixel Art)
# ============================================================================

def make_wood_planks(base: str, dark: str, light: str, border: Optional[str] = None, horizontal: bool = True) -> Image.Image:
    img = Image.new("RGBA", (16, 16), hex_rgba(base))
    px = img.load()
    b_c, d_c, l_c = hex_rgba(base), hex_rgba(dark), hex_rgba(light)
    for y in range(16):
        for x in range(16):
            u, v = (x, y) if horizontal else (y, x)
            if v in (0, 4, 8, 12):
                px[x, y] = d_c
            elif v in (1, 5, 9, 13):
                px[x, y] = l_c if (u + v) % 3 != 0 else b_c
            elif (u * 7 + v * 13) % 11 == 0:
                px[x, y] = shade(b_c, 0.92)
    if border:
        br = hex_rgba(border)
        for i in range(16):
            px[i, 0] = br
            px[i, 15] = br
            px[0, i] = br
            px[15, i] = br
    return img


def add_straps(img: Image.Image, strap_c: str, rivet_c: str, vertical: bool = False) -> Image.Image:
    out = img.copy()
    px = out.load()
    sc, rc = hex_rgba(strap_c), hex_rgba(rivet_c)
    for y in range(16):
        for x in range(16):
            if (not vertical and y in (2, 3, 12, 13)) or (vertical and x in (2, 3, 12, 13)):
                px[x, y] = sc
    for cx in (2, 13):
        for cy in (2, 13):
            px[cx, cy] = rc
    return out


def generate_block_textures() -> int:
    BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    blocks: Dict[str, Image.Image] = {}

    # Tackle Box (warm oak + copper latch)
    tb_base = make_wood_planks("#A67546", "#6E4726", "#C49360", border="#52331A")
    blocks["tackle_box_bottom"] = tb_base
    tb_top = add_straps(tb_base, "#B86B3B", "#E8C252")
    px = tb_top.load()
    for x in range(6, 10):
        px[x, 7] = hex_rgba("#D67D4B")
        px[x, 8] = hex_rgba("#8A4B26")
    blocks["tackle_box_top"] = tb_top
    blocks["tackle_box_side"] = add_straps(tb_base, "#B86B3B", "#E8C252")
    tb_front = add_straps(tb_base, "#B86B3B", "#E8C252")
    px = tb_front.load()
    for x in range(6, 10):
        for y in range(6, 10):
            px[x, y] = hex_rgba("#E8C252") if y in (6, 7) else hex_rgba("#A67824")
    blocks["tackle_box_front"] = tb_front

    # Pond Core (carved prismarine / mossy aerator stone)
    def make_pond_core(active: bool = False, top: bool = False) -> Image.Image:
        img = make_wood_planks("#5C8C82", "#385C55", "#7AB5A8", border="#2C4A44")
        px = img.load()
        for y in range(3, 13):
            for x in range(3, 13):
                if x in (3, 12) or y in (3, 12):
                    px[x, y] = hex_rgba("#385C55")
                else:
                    if top:
                        px[x, y] = hex_rgba("#4CA6C9" if not active else "#6EF2FF")
                    else:
                        px[x, y] = hex_rgba("#46756D" if (x + y) % 2 == 0 else "#5C8C82")
        if active or top:
            for bx, by in ((6, 6), (9, 7), (7, 9), (10, 10)):
                px[bx, by] = hex_rgba("#D4FFFF" if active else "#8CF0FF")
        return img

    blocks["pond_core_top"] = make_pond_core(active=False, top=True)
    blocks["pond_core_side"] = make_pond_core(active=False, top=False)
    blocks["pond_core_active"] = make_pond_core(active=True, top=True)

    # Aquaculture Cage (bamboo/wood slatted underwater net cage)
    def make_cage(is_top: bool = False) -> Image.Image:
        img = Image.new("RGBA", (16, 16), hex_rgba("#3B6E75", 90))
        px = img.load()
        frame = hex_rgba("#9EBF5E")
        frame_d = hex_rgba("#6E8A3B")
        rope = hex_rgba("#D9C08B")
        for y in range(16):
            for x in range(16):
                if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
                    px[x, y] = frame_d if (x in (0, 15) or y in (0, 15)) else frame
                elif (x % 3 == 0) or (y % 3 == 0):
                    px[x, y] = rope if is_top else frame
        return img

    blocks["aquaculture_cage_top"] = make_cage(True)
    blocks["aquaculture_cage_side"] = make_cage(False)
    blocks["aquaculture_cage_bottom"] = make_wood_planks("#8A6E46", "#5C472B", "#B09264", border="#4A3820")

    # Modular Aquarium Tank
    aq_frame = Image.new("RGBA", (16, 16), hex_rgba("#7AE0F5", 56))
    px = aq_frame.load()
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                px[x, y] = hex_rgba("#8C5432")
            elif (x in (1, 14) and y in (1, 2, 13, 14)) or (y in (1, 14) and x in (1, 2, 13, 14)):
                px[x, y] = hex_rgba("#D67D4B")
            elif (x, y) in ((3, 3), (4, 3), (3, 4)):
                px[x, y] = hex_rgba("#FFFFFF", 180)
    blocks["aquarium_tank_frame"] = aq_frame

    aq_glass = Image.new("RGBA", (16, 16), hex_rgba("#7AE0F5", 48))
    px = aq_glass.load()
    for i in range(16):
        px[i, 0] = hex_rgba("#BCEFF5", 130)
        px[i, 15] = hex_rgba("#BCEFF5", 130)
        px[0, i] = hex_rgba("#BCEFF5", 130)
        px[15, i] = hex_rgba("#BCEFF5", 130)
    for gx, gy in ((3, 3), (4, 3), (3, 4), (11, 12), (12, 11)):
        px[gx, gy] = hex_rgba("#FFFFFF", 160)
    blocks["aquarium_tank_glass"] = aq_glass

    # Fish Trophy Plaque & Curio Display Shelf
    blocks["fish_trophy_plaque_wood"] = make_wood_planks("#8C5432", "#5C351E", "#B07046", border="#422414")
    blocks["fish_trophy_plaque_gilded"] = make_wood_planks("#8C5432", "#5C351E", "#B07046", border="#E8C252")
    blocks["curio_shelf_wood"] = make_wood_planks("#A87A4B", "#734F2C", "#C99A68", border="#593B1F")
    blocks["curio_shelf_trim"] = make_wood_planks("#734F2C", "#4A311A", "#966B40", border="#382412")

    # 3 Blind-Box Crates
    sunken = make_wood_planks("#6E786A", "#485246", "#8C9988", border="#353D34")
    blocks["sunken_crate_bottom"] = sunken
    blocks["sunken_crate_top"] = add_straps(sunken, "#B88C46", "#E8C252")
    blocks["sunken_crate_side"] = add_straps(sunken, "#B88C46", "#E8C252")

    magma = make_wood_planks("#38323B", "#211D24", "#524A57", border="#17141A")
    blocks["magma_lockbox_bottom"] = magma
    blocks["magma_lockbox_top"] = add_straps(magma, "#C94E1E", "#FFA847")
    blocks["magma_lockbox_side"] = add_straps(magma, "#C94E1E", "#FFA847")

    void = make_wood_planks("#5C4278", "#3B2852", "#7E5FA3", border="#281A38")
    blocks["void_coffer_bottom"] = void
    blocks["void_coffer_top"] = add_straps(void, "#C675E8", "#FFE680")
    blocks["void_coffer_side"] = add_straps(void, "#C675E8", "#FFE680")

    # Driftwood Log
    blocks["driftwood_log_side"] = make_wood_planks("#B8ADA0", "#8C8275", "#D6CCC0", horizontal=False)
    dw_top = Image.new("RGBA", (16, 16), hex_rgba("#D6C7B2"))
    px = dw_top.load()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if d > 6.8:
                px[x, y] = hex_rgba("#8C8275")
            elif int(d) % 2 == 0:
                px[x, y] = hex_rgba("#B8A894")
    blocks["driftwood_log_top"] = dw_top

    # Harbor Seafood Platter Block
    platter_top = Image.new("RGBA", (16, 16), hex_rgba("#B8844B"))
    px = platter_top.load()
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                px[x, y] = hex_rgba("#7D542B")
            elif 3 <= x <= 12 and 3 <= y <= 12:
                if (x + y) % 3 == 0:
                    px[x, y] = hex_rgba("#E87A5C")
                elif (x * y) % 4 == 0:
                    px[x, y] = hex_rgba("#F5D042")
                else:
                    px[x, y] = hex_rgba("#72A68C")
    blocks["harbor_seafood_platter_top"] = platter_top
    blocks["harbor_seafood_platter_side"] = make_wood_planks("#B8844B", "#7D542B", "#D6A268", border="#5C3C1D")
    blocks["harbor_seafood_platter_bottom"] = make_wood_planks("#9C6D3B", "#6E4A24", "#B8844B")

    # Golden Roe Quiche Block
    q_top = Image.new("RGBA", (16, 16), hex_rgba("#F2D06B"))
    px = q_top.load()
    for y in range(16):
        for x in range(16):
            if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
                px[x, y] = hex_rgba("#C98E46")
            elif (x in (4, 5, 10, 11) and y in (4, 5, 10, 11)) or (x in (7, 8) and y in (7, 8)):
                px[x, y] = hex_rgba("#E88224")
    blocks["golden_roe_quiche_top"] = q_top
    blocks["golden_roe_quiche_side"] = make_wood_planks("#C98E46", "#946229", "#E3AA62", border="#7A4E1E")
    blocks["golden_roe_quiche_inner"] = make_wood_planks("#F2D06B", "#E88224", "#FFE694", border="#C98E46")
    blocks["golden_roe_quiche_bottom"] = make_wood_planks("#B07A38", "#855824", "#C98E46")

    for name, img in blocks.items():
        img.save(BLOCK_DIR / f"{name}.png")
    return len(blocks)


# ============================================================================
# 3. GUI TEXTURES (256x256 RGBA, 176x166 panel matching crab_trap.png)
# ============================================================================

def draw_mc_panel(w: int = 176, h: int = 166) -> Image.Image:
    img = Image.new("RGBA", (256, 256), TRANSPARENT)
    px = img.load()
    black = (0, 0, 0, 255)
    white = (255, 255, 255, 255)
    bg = (198, 198, 198, 255)
    dark = (85, 85, 85, 255)

    for y in range(h):
        for x in range(w):
            # Rounded 2px corners matching crab_trap.png
            if (x == 0 and y in (0, 1, h - 2, h - 1)) or (x == 1 and y in (0, h - 1)):
                continue
            if (x == w - 1 and y in (0, 1, h - 2, h - 1)) or (x == w - 2 and y in (0, h - 1)):
                continue
            if x == 0 or y == 0 or x == w - 1 or y == h - 1:
                px[x, y] = black
            elif (x == 1 and y in (1, h - 2)) or (x == w - 2 and y in (1, h - 2)):
                px[x, y] = black
            elif x <= 2 or y <= 2:
                px[x, y] = white
            elif x >= w - 3 or y >= h - 3:
                px[x, y] = dark
            else:
                px[x, y] = bg
    return img


def draw_slot(img: Image.Image, slot_x: int, slot_y: int) -> None:
    """Draws a standard 18x18 Minecraft inventory slot centered around item pos (slot_x, slot_y)."""
    px = img.load()
    x0, y0 = slot_x - 1, slot_y - 1
    dark = (55, 55, 55, 255)
    mid = (139, 139, 139, 255)
    light = (255, 255, 255, 255)
    for dy in range(18):
        for dx in range(18):
            x, y = x0 + dx, y0 + dy
            if dx == 0 and dy == 17 or dx == 17 and dy == 0:
                px[x, y] = mid
            elif dx == 0 or dy == 0:
                px[x, y] = dark
            elif dx == 17 or dy == 17:
                px[x, y] = light
            else:
                px[x, y] = mid


def draw_player_inventory(img: Image.Image) -> None:
    for row in range(3):
        for col in range(9):
            draw_slot(img, 8 + col * 18, 84 + row * 18)
    for col in range(9):
        draw_slot(img, 8 + col * 18, 142)


def draw_recessed_box(img: Image.Image, x0: int, y0: int, x1: int, y1: int, fill: RGBA) -> None:
    px = img.load()
    dark = (55, 55, 55, 255)
    light = (255, 255, 255, 255)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if x == x0 or y == y0:
                px[x, y] = dark
            elif x == x1 or y == y1:
                px[x, y] = light
            else:
                px[x, y] = fill


def generate_gui_textures() -> int:
    GUI_DIR.mkdir(parents=True, exist_ok=True)

    from generate_unified_guis import generate_all_unified_guis

    unified = generate_all_unified_guis()

    # fishing_reel_hud.png (128x128 handcrafted bamboo-copper gauge + crisp fish & chest sprites)
    generate_fishing_reel_hud_texture().save(GUI_DIR / "fishing_reel_hud.png")

    # angler_journal.png (512x256 warm leather-bound parchment field journal, 292x236 panel)
    generate_angler_journal_texture().save(GUI_DIR / "angler_journal.png")

    return unified + 2


def _hex_rgba(code: str, alpha: int = 255) -> RGBA:
    c = code.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), alpha)


def _blit_pixel_sprite(img: Image.Image, ox: int, oy: int, grid: List[str], pal: Dict[str, RGBA]) -> None:
    px = img.load()
    for dy, row in enumerate(grid):
        for dx, ch in enumerate(row):
            if ch != "." and ch in pal:
                px[ox + dx, oy + dy] = pal[ch]


def generate_fishing_reel_hud_texture() -> Image.Image:
    """Creates a 128x128 sprite atlas for the crosshair fishing tension gauge."""
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    px = img.load()

    # Palette: warm bamboo-oak, burnished copper, deep slate water
    outline = _hex_rgba("#2B170C")
    copper_hi = _hex_rgba("#DE9758")
    copper_mid = _hex_rgba("#B56C38")
    copper_dark = _hex_rgba("#733E1D")
    brass_rivet = _hex_rgba("#F7D472")
    wood_hi = _hex_rgba("#BF8C52")
    wood_mid = _hex_rgba("#916236")
    wood_dark = _hex_rgba("#59381C")
    wood_node = _hex_rgba("#6E4623")

    # 1. Unified vertical Bamboo-Copper Gauge Frame (30x96 at 0, 0)
    #    Water well: x=3..18 (16x80), y=8..87
    #    Divider:    x=19..21 (3px)
    #    Progress:   x=22..26 (5x80), y=8..87
    w, h = 30, 96
    for y in range(h):
        for x in range(w):
            # Bevel 1px outer corners
            if (x == 0 or x == w - 1) and (y == 0 or y == h - 1):
                continue
            # Outer outline border
            if x == 0 or x == w - 1 or y == 0 or y == h - 1:
                px[x, y] = outline
                continue
            if (x == 1 or x == w - 2) and (y == 1 or y == h - 2):
                px[x, y] = outline
                continue

            # Top & bottom burnished copper end-caps (y=1..7 and y=88..94)
            if y <= 7 or y >= 88:
                local_y = y if y <= 7 else (h - 1 - y)
                if local_y == 1:
                    c = copper_hi if x < w - 3 else copper_mid
                elif local_y == 2:
                    c = copper_hi if x <= 3 else copper_mid
                elif local_y == 6:
                    c = copper_dark
                elif local_y == 7:
                    c = outline
                else:
                    c = copper_mid if x < w - 2 else copper_dark
                px[x, y] = c
                continue

            # Interior channels (y=8..87)
            if 3 <= x <= 18:
                # Deep ocean-slate water well with subtle vertical depth gradient
                t = (y - 8) / 79.0
                r = int(17 - t * 8)
                g = int(42 - t * 17)
                b = int(58 - t * 20)
                c = (r, g, b, 232)
                if y == 8 or x == 3:
                    c = (7, 18, 27, 242)
                elif y == 87 or x == 18:
                    c = (24, 54, 72, 232)
                elif (y - 8) % 16 == 0 and (x == 4 or x == 5 or x == 16 or x == 17):
                    c = (44, 88, 110, 220)
                elif ((x + y) % 19 == 0) and 5 <= x <= 16:
                    c = (r + 5, g + 10, b + 12, 224)
                px[x, y] = c
            elif 22 <= x <= 26:
                # Recessed dark progress channel with subtle quarter ticks
                c = (26, 18, 13, 238)
                if y == 8 or x == 22:
                    c = (13, 9, 6, 245)
                elif y == 87 or x == 26:
                    c = (46, 33, 22, 238)
                elif (y - 8) in (20, 40, 60) and x in (23, 25):
                    c = (74, 52, 34, 230)
                px[x, y] = c
            else:
                # Side bamboo-oak rails & center divider pillar
                is_node = ((y - 8) % 20 == 0)
                if x == 1:
                    c = wood_node if is_node else wood_hi
                elif x == 2:
                    c = wood_dark
                elif x == 19:
                    c = wood_hi if not is_node else wood_mid
                elif x == 20:
                    c = wood_node if is_node else wood_mid
                elif x == 21:
                    c = wood_dark
                elif x == 27:
                    c = wood_hi if not is_node else wood_mid
                else:
                    c = wood_dark
                px[x, y] = c

    # Copper cap brass rivets & subtle center inlay bar
    for ry in (3, 91):
        for rx in (3, 18, 25):
            px[rx, ry] = brass_rivet
            px[rx, ry + 1] = copper_dark
        for rx in range(7, 15):
            px[rx, ry] = copper_hi
            px[rx, ry + 1] = copper_dark

    # 2. Catch Zone Bar (14x16) - State A: Catching / Locked (UV 36, 0)
    #    Top cap 3px (v=0..2), middle stretch 10px (v=3..12), bottom cap 3px (v=13..15)
    def draw_catch_bar(ox: int, oy: int, outer_c: RGBA, hi_c: RGBA, mid_c: RGBA, fill_c: RGBA, corner_c: RGBA) -> None:
        bw, bh = 14, 16
        for dy in range(bh):
            for dx in range(bw):
                if dx == 0 or dx == bw - 1 or dy == 0 or dy == bh - 1:
                    px[ox + dx, oy + dy] = outer_c
                elif (dx in (1, 2) or dx in (bw - 3, bw - 2)) and (dy == 1 or dy == bh - 2):
                    px[ox + dx, oy + dy] = corner_c
                elif (dx == 1 or dx == bw - 2) and (dy == 2 or dy == bh - 3):
                    px[ox + dx, oy + dy] = corner_c
                elif dy == 1 or dx == 1:
                    px[ox + dx, oy + dy] = hi_c
                elif dy == bh - 2 or dx == bw - 2:
                    px[ox + dx, oy + dy] = mid_c
                else:
                    # Translucent interior with delicate left highlight stripe so fish stays crystal clear
                    px[ox + dx, oy + dy] = (fill_c[0], fill_c[1], fill_c[2], min(255, fill_c[3] + 24)) if dx == 2 else fill_c

    draw_catch_bar(
        36, 0,
        _hex_rgba("#1E5932", 248),
        _hex_rgba("#8CF59E", 245),
        _hex_rgba("#46B363", 235),
        _hex_rgba("#48C76E", 108),
        _hex_rgba("#FFE278", 255),
    )

    # 3. Catch Zone Bar (14x16) - State B: Draining / Missed (UV 54, 0)
    draw_catch_bar(
        54, 0,
        _hex_rgba("#5E2D1A", 242),
        _hex_rgba("#E8A364", 230),
        _hex_rgba("#B36636", 220),
        _hex_rgba("#C46D3B", 78),
        _hex_rgba("#F2C078", 235),
    )

    # 4. Crisp Pixel-Art Golden-Coral Fish Icon (14x10) - Two tail-wag frames at (36, 24) and (54, 24)
    fish_pal = {
        "O": _hex_rgba("#1D1008"),
        "H": _hex_rgba("#FFE27A"),  # Sunlit gold dorsal
        "B": _hex_rgba("#FF8B33"),  # Vivid coral-tangerine body
        "L": _hex_rgba("#FFF2C6"),  # Warm cream belly highlight
        "D": _hex_rgba("#CC491D"),  # Rich vermilion shade
        "W": _hex_rgba("#FFFFFF"),  # Bright white eye glint
        "E": _hex_rgba("#140B06"),  # Deep pupil
    }
    fish_frame_a = [
        ".....OOOO.....",
        "OO..OHHHHOO...",
        "OHOOHHBBBBHO..",
        "OBHBBBBBBWEBO.",
        ".OBBBBBBBBBBBO",
        ".OBBBBBLLBBBBO",
        "OBDBBBBBLLDDO.",
        "ODO.ODDDDDDO..",
        "OO...OODDO....",
        "......OO......",
    ]
    fish_frame_b = [
        ".....OOOO.....",
        ".OO.OHHHHOO...",
        "OHOOHHBBBBHO..",
        "OBBBBBBBBWEBO.",
        ".OBBBBBBBBBBBO",
        "OBDBBBBLLBBBBO",
        "ODOBBBBBLLDDO.",
        ".OO.ODDDDDDO..",
        ".....OODDO....",
        "......OO......",
    ]
    _blit_pixel_sprite(img, 36, 24, fish_frame_a, fish_pal)
    _blit_pixel_sprite(img, 54, 24, fish_frame_b, fish_pal)

    # 5. Crisp Pixel-Art Treasure Chest Icon (12x10) - Normal (36, 40) & Gleaming (54, 40)
    chest_pal = {
        "O": _hex_rgba("#241207"),
        "G": _hex_rgba("#F5C442"),  # Bright gold strap
        "Y": _hex_rgba("#FFF2A6"),  # Gold specular glint
        "K": _hex_rgba("#7A4E0D"),  # Lock dark recess
        "L": _hex_rgba("#B36B30"),  # Lit oak lid
        "M": _hex_rgba("#8A4E20"),  # Mid oak plank
        "D": _hex_rgba("#5E3212"),  # Shaded oak plank
    }
    chest_normal = [
        ".OOOOOOOOOO.",
        "OYYLLLLLLGGO",
        "OGGMMMMMMGGO",
        "OOOOOGYGOOOO",
        "OGMMMGKGMMGO",
        "OGMMMGKGMMGO",
        "OGDDDDDDDDGO",
        "OGMMMMMMMMGO",
        "OGGGGGGGGGGO",
        ".OOOOOOOOOO.",
    ]
    chest_gleam = [
        "YOOOOOOOOOO.",
        "OYYLLLLLLGGO",
        "OGGMMMMMMGGO",
        "OOOOOYYGOOOO",
        "OGMMMGYGMMGO",
        "OGMMMGKGMMGO",
        "OGDDDDDDDDGO",
        "OGMMMMMMMMGO",
        "OGGGGGGGGGGY",
        ".OOOOOOOOOO.",
    ]
    _blit_pixel_sprite(img, 36, 40, chest_normal, chest_pal)
    _blit_pixel_sprite(img, 54, 40, chest_gleam, chest_pal)

    # 6. Relaxed-mode Mini Bobber Icon (10x10) at (36, 56)
    bobber_pal = {
        "O": _hex_rgba("#241207"),
        "C": _hex_rgba("#D69349"),  # Brass top loop
        "R": _hex_rgba("#DE4938"),  # Red bobber cap
        "P": _hex_rgba("#FF8470"),  # Red specular highlight
        "W": _hex_rgba("#FAF2E1"),  # Cream bottom half
        "S": _hex_rgba("#D9C5A3"),  # Cream shade
    }
    bobber_grid = [
        "....OO....",
        "...OCCO...",
        "..OORROO..",
        ".ORPRRRRO.",
        ".ORRRRRRO.",
        ".OWWWWWWO.",
        ".OWWWSSWO.",
        "..OOSSOO..",
        "...OCCO...",
        "....OO....",
    ]
    _blit_pixel_sprite(img, 36, 56, bobber_grid, bobber_pal)

    return img


def generate_angler_journal_texture() -> Image.Image:
    """Creates a 512x256 warm saddle-leather & parchment field journal atlas (292x236 panel at 0,0)."""
    img = Image.new("RGBA", (512, 256), (0, 0, 0, 0))
    px = img.load()

    pw, ph = 292, 236
    outer_dark = _hex_rgba("#381F0E")
    leather_hi = _hex_rgba("#8A5630")
    leather_mid = _hex_rgba("#6B3F20")
    leather_dark = _hex_rgba("#4E2C15")
    leather_stitch = _hex_rgba("#9E6B40")
    inner_bevel = _hex_rgba("#523118")

    # Paper base tones
    paper_base = (245, 233, 211)
    rule_dark = _hex_rgba("#B89566")
    rule_soft = _hex_rgba("#D6BC94")
    gold_hi = _hex_rgba("#F2CA6B")
    gold_mid = _hex_rgba("#C9923A")
    gold_dark = _hex_rgba("#754B17")

    for y in range(ph):
        for x in range(pw):
            # Beveled outer book corners (2px cut)
            dist_tl = x + y
            dist_tr = (pw - 1 - x) + y
            dist_bl = x + (ph - 1 - y)
            dist_br = (pw - 1 - x) + (ph - 1 - y)
            if min(dist_tl, dist_tr, dist_bl, dist_br) <= 1:
                continue

            # Outer leather cover frame (6px thick)
            edge = min(x, y, pw - 1 - x, ph - 1 - y)
            if edge == 0 or min(dist_tl, dist_tr, dist_bl, dist_br) == 2:
                px[x, y] = outer_dark
                continue
            if edge == 1:
                px[x, y] = leather_hi if (y < ph - 3 and x < pw - 3) else leather_dark
                continue
            if edge in (2, 3, 4):
                # Subtle stitched leather texture
                if edge == 3 and ((x + y) % 6 in (0, 1)) and (14 < x < pw - 15 or 14 < y < ph - 15):
                    px[x, y] = leather_stitch
                else:
                    px[x, y] = leather_mid if ((x * 7 + y * 13) & 7) != 0 else leather_dark
                continue
            if edge == 5:
                px[x, y] = inner_bevel
                continue

            # Warm parchment page interior (x=6..285, y=6..229)
            ix = x - 6
            iy = y - 6
            iw = pw - 12
            ih = ph - 12
            iedge = min(ix, iy, iw - 1 - ix, ih - 1 - iy)

            # Gentle warm vignette near the leather binding + deterministic fine paper grain
            vig = max(0, 8 - iedge) * 2
            hval = ((x * 374761393 + y * 668265263) ^ (x * 1274126177)) & 0xFF
            grain = 0
            if hval < 22:
                grain = -5
            elif hval > 235:
                grain = 3
            r = max(0, min(255, paper_base[0] - vig + grain))
            g = max(0, min(255, paper_base[1] - int(vig * 1.15) + grain))
            b = max(0, min(255, paper_base[2] - int(vig * 1.35) + grain))
            px[x, y] = (r, g, b, 255)

            # Delicate double-line copper-ink page border at inset 3px and 5px
            if iedge == 3:
                px[x, y] = rule_dark
            elif iedge == 5 and ix >= 5 and iy >= 5 and ix <= iw - 6 and iy <= ih - 6:
                px[x, y] = rule_soft

    # Subtle top header ornamental divider flourishes flanking the title area (y=17)
    for ox in range(28, 92):
        px[ox, 17] = rule_soft
        px[pw - 1 - ox, 17] = rule_soft
    for cx in (94, pw - 95):
        px[cx, 17] = gold_mid
        px[cx - 1, 17] = gold_mid
        px[cx + 1, 17] = gold_mid
        px[cx, 16] = gold_hi
        px[cx, 18] = gold_dark

    # Ornate burnished brass corner clasps (all 4 corners)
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
    clasp_pal = {
        "O": outer_dark,
        "Y": gold_hi,
        "G": gold_mid,
        "D": gold_dark,
        "R": _hex_rgba("#FFF4C2"),  # Bright brass rivet
    }
    for dy, row in enumerate(clasp_shape):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            c = clasp_pal[ch]
            px[dx, dy] = c
            px[pw - 1 - dx, dy] = c
            px[dx, ph - 1 - dy] = c
            px[pw - 1 - dx, ph - 1 - dy] = c

    return img


# ============================================================================
# 4. 22 FISH SPECIES JSON FILES (matching FishSpeciesCatalog.java)
# ============================================================================

SPECIES_DEFS = [
    ("koi", "hearthharvest:koi", "hearthharvest:koi", "FRESHWATER", "WATER", "CHILLY", "WARM", "SMOOTH", 2, 28, 78, 22, False, False, False, "WHITE_FILLET", "hearthharvest:golden_roe", "hearthharvest:koi_scale", "VEGETATION", 0xF26D3D, True),
    ("river_trout", "hearthharvest:river_trout", "hearthharvest:river_trout", "FRESHWATER", "WATER", "CHILLY", "AMBIENT", "SMOOTH", 1, 24, 65, 36, False, False, False, "WHITE_FILLET", "hearthharvest:fish_roe", "hearthharvest:white_pearl", "VEGETATION", 0x72A68C, False),
    ("swamp_catfish", "hearthharvest:swamp_catfish", "hearthharvest:swamp_catfish", "FRESHWATER", "WATER", "AMBIENT", "WARM", "SINKER", 3, 45, 130, 24, True, True, False, "WHITE_FILLET", "hearthharvest:fish_roe", "hearthharvest:driftwood_log", "VEGETATION", 0x616B4A, False),
    ("bluefin_tuna", "hearthharvest:bluefin_tuna", "hearthharvest:bluefin_tuna", "OCEAN", "WATER", "CHILLY", "AMBIENT", "DART", 4, 85, 220, 14, False, False, False, "FATTY_FILLET", "hearthharvest:golden_roe", "hearthharvest:black_pearl", "CORAL", 0x2F5F99, False),
    ("red_snapper", "hearthharvest:red_snapper", "hearthharvest:red_snapper", "OCEAN", "WATER", "AMBIENT", "WARM", "SMOOTH", 2, 30, 82, 32, False, False, False, "WHITE_FILLET", "hearthharvest:fish_roe", "hearthharvest:sea_salt", "CORAL", 0xDF5C4B, False),
    ("coral_butterflyfish", "hearthharvest:coral_butterflyfish", "hearthharvest:coral_butterflyfish", "OCEAN", "WATER", "WARM", "WARM", "FLOATER", 2, 12, 34, 26, False, False, False, "WHITE_FILLET", "hearthharvest:fish_roe", "hearthharvest:white_pearl", "CORAL", 0xF5D042, True),
    ("frost_salmon", "hearthharvest:frost_salmon", "hearthharvest:frost_salmon", "COLD_SEA", "WATER", "FRIGID", "CHILLY", "DART", 3, 45, 115, 28, False, False, False, "FATTY_FILLET", "hearthharvest:golden_roe", "hearthharvest:sea_salt", "ICE", 0x9CD6F5, False),
    ("glacial_lanternfish", "hearthharvest:glacial_lanternfish", "hearthharvest:glacial_lanternfish", "COLD_SEA", "WATER", "FRIGID", "CHILLY", "FLOATER", 3, 18, 46, 20, True, False, True, "WHITE_FILLET", "hearthharvest:fish_roe", "hearthharvest:frost_gel", "ICE", 0x5EE8FF, True),
    ("sea_urchin", "hearthharvest:sea_urchin", "hearthharvest:sea_urchin", "COLD_SEA", "WATER", "FRIGID", "CHILLY", "SINKER", 2, 10, 26, 22, False, False, False, "NONE", "hearthharvest:golden_roe", "hearthharvest:white_pearl", "ICE", 0x5B2E6E, False),
    ("crystal_cavefish", "hearthharvest:crystal_cavefish", "hearthharvest:crystal_cavefish", "CAVE", "WATER", "CHILLY", "AMBIENT", "FLOATER", 2, 16, 44, 28, False, False, True, "WHITE_FILLET", "hearthharvest:fish_roe", "minecraft:amethyst_shard", "CRYSTAL", 0xB882F5, True),
    ("moss_eel", "hearthharvest:moss_eel", "hearthharvest:moss_eel", "CAVE", "WATER", "CHILLY", "AMBIENT", "SINKER", 3, 55, 145, 26, False, False, False, "EEL_CUT", "hearthharvest:fish_roe", "minecraft:moss_block", "VEGETATION", 0x5E9E47, False),
    ("abyssal_flounder", "hearthharvest:abyssal_flounder", "hearthharvest:abyssal_flounder", "CAVE", "WATER", "FRIGID", "CHILLY", "ELUSIVE", 5, 60, 165, 12, True, False, True, "WHITE_FILLET", "hearthharvest:golden_roe", "hearthharvest:black_pearl", "CRYSTAL", 0x1E5E6E, False),
    ("magma_carp", "hearthharvest:magma_carp", "hearthharvest:magma_carp", "NETHER_LAVA", "LAVA", "SCORCHING", "SCORCHING", "SMOOTH", 3, 35, 95, 34, False, False, True, "MAGMA_CUT", "hearthharvest:golden_roe", "hearthharvest:ember_fish_oil", "VOLCANIC", 0xF06824, False),
    ("basalt_eel", "hearthharvest:basalt_eel", "hearthharvest:basalt_eel", "NETHER_LAVA", "LAVA", "SCORCHING", "SCORCHING", "DART", 4, 70, 185, 22, False, False, False, "EEL_CUT", "hearthharvest:fish_roe", "hearthharvest:ember_fish_oil", "VOLCANIC", 0x4A444F, False),
    ("soul_lanternfish", "hearthharvest:soul_lanternfish", "hearthharvest:soul_lanternfish", "NETHER_LAVA", "LAVA", "SCORCHING", "SCORCHING", "ELUSIVE", 4, 22, 60, 18, False, False, True, "MAGMA_CUT", "hearthharvest:golden_roe", "minecraft:quartz", "VOLCANIC", 0x3FD6E6, True),
    ("chorus_koi", "hearthharvest:chorus_koi", "hearthharvest:chorus_koi", "END_VOID", "VOID", "FRIGID", "AMBIENT", "FLOATER", 3, 32, 92, 32, False, False, True, "VOID_FILLET", "hearthharvest:golden_roe", "minecraft:chorus_fruit", "END", 0xC675E8, True),
    ("void_jelly", "hearthharvest:void_jelly", "hearthharvest:void_jelly", "END_VOID", "VOID", "FRIGID", "AMBIENT", "FLOATER", 4, 25, 70, 24, False, False, True, "VOID_FILLET", "hearthharvest:fish_roe", "hearthharvest:void_gel", "END", 0x9B52FF, True),
    ("starlight_ray", "hearthharvest:starlight_ray", "hearthharvest:starlight_ray", "END_VOID", "VOID", "FRIGID", "AMBIENT", "ELUSIVE", 5, 110, 260, 10, False, False, True, "VOID_FILLET", "hearthharvest:golden_roe", "hearthharvest:neptune_pearl", "END", 0xE8D878, True),
    ("cod", "minecraft:cod", "minecraft:cod", "OCEAN", "WATER", "CHILLY", "AMBIENT", "SMOOTH", 1, 25, 70, 40, False, False, False, "COD_SLICE", "hearthharvest:fish_roe", "hearthharvest:sea_salt", "VEGETATION", 0xB8A684, False),
    ("salmon", "minecraft:salmon", "minecraft:salmon", "FRESHWATER", "WATER", "CHILLY", "AMBIENT", "DART", 2, 35, 95, 34, False, False, False, "SALMON_SLICE", "hearthharvest:fish_roe", "hearthharvest:white_pearl", "VEGETATION", 0xC95948, False),
    ("tropical_fish", "minecraft:tropical_fish", "minecraft:tropical_fish", "OCEAN", "WATER", "AMBIENT", "WARM", "FLOATER", 1, 10, 28, 30, False, False, False, "WHITE_FILLET", "hearthharvest:fish_roe", "hearthharvest:conch_shell", "CORAL", 0xF08A38, True),
    ("pufferfish", "minecraft:pufferfish", "minecraft:pufferfish", "OCEAN", "WATER", "AMBIENT", "WARM", "SINKER", 3, 18, 45, 20, False, False, False, "NONE", "hearthharvest:fish_roe", "hearthharvest:scallop_shell", "CORAL", 0xE6C85A, True),
]


def generate_species_json() -> int:
    SPECIES_DIR.mkdir(parents=True, exist_ok=True)
    for row in SPECIES_DEFS:
        (
            filename, sid, item, habitat, fluid, min_t, max_t, behavior,
            diff, min_len, max_len, weight, night, rain, lum,
            fillet, roe, gift, substrate, rgb, orn
        ) = row
        payload = {
            "id": sid,
            "item": item,
            "habitat": habitat,
            "fluid": fluid,
            "min_thermal": min_t,
            "max_thermal": max_t,
            "behavior": behavior,
            "difficulty": diff,
            "min_length_cm": min_len,
            "max_length_cm": max_len,
            "base_catch_weight": weight,
            "prefers_night": night,
            "prefers_rain": rain,
            "luminous_in_tank": lum,
            "fillet_kind": fillet,
            "roe_item": roe,
            "rare_gift_item": gift,
            "preferred_substrate": substrate,
            "accent_rgb": f"#{rgb:06X}",
            "ornamental_primary": orn,
        }
        (SPECIES_DIR / f"{filename}.json").write_text(
            json.dumps(payload, indent=2) + "\n",
            encoding="utf-8",
        )
    return len(SPECIES_DEFS)


def main() -> None:
    item_count = generate_item_textures()
    block_count = generate_block_textures()
    gui_count = generate_gui_textures()
    species_count = generate_species_json()
    print(f"Generated {item_count} item PNGs, {block_count} block PNGs, {gui_count} GUI PNGs, {species_count} species JSONs.")


if __name__ == "__main__":
    main()


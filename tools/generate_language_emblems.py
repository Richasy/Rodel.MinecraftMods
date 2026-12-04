#!/usr/bin/env python3
"""
Deterministic 4x-supersampled special/conlang/classical language emblem atlas generator
for Rodel.MinecraftUI (Minecraft 26.3 — zero political/national flags).

Standard and regional languages render crisp theme-native 90-degree architectural code
plates directly in Java/FreeType (W3C / Windows 11 politically neutral practice), while
Minecraft's 17 bespoke novelty, constructed, and classical languages display curated
3:2 geometric emblems from this compact 512x256 GPU atlas.

Output:
  fabric/src/main/resources/assets/rodel_ui/textures/ui/language_emblems.png
    - Canvas: 512 x 256 RGBA PNG (power-of-two GPU texture)
    - Grid:   8 columns x 4 rows (cell stride 64 x 48 px)
    - Inner:  60 x 40 px (exact 3:2 aspect ratio) at offset (+2, +4) inside each cell
    - Gutter: 1 px edge-extruded border around each 60 x 40 tile to prevent linear filter bleed
"""

from __future__ import annotations

import argparse
import math
import os
from typing import Callable

from PIL import Image, ImageDraw

ATLAS_W = 512
ATLAS_H = 256
COLS = 8
ROWS = 4
CELL_W = 64
CELL_H = 48
TILE_W = 60
TILE_H = 40
INNER_X = 2
INNER_Y = 4
SS = 4  # 4x supersampling (240 x 160 -> 60 x 40)
W = TILE_W * SS
H = TILE_H * SS

WHITE = (246, 245, 242, 255)
CREAM = (240, 232, 212, 255)
BLACK = (22, 25, 30, 255)
CHARCOAL = (36, 41, 50, 255)
SLATE = (66, 76, 94, 255)
RED = (204, 38, 46, 255)
CRIMSON = (168, 28, 40, 255)
GOLD = (240, 196, 52, 255)
AMBER = (232, 168, 54, 255)
BRONZE = (166, 126, 72, 255)
ESPERANTO_GREEN = (28, 150, 58, 255)
DARK_GREEN = (20, 102, 54, 255)
AZURE = (36, 126, 208, 255)
BLUE = (28, 82, 174, 255)
ROYAL = (30, 58, 138, 255)
INDIGO = (34, 48, 118, 255)
SILVER = (214, 220, 228, 255)
PINK = (238, 136, 130, 255)


def new_canvas(bg: tuple[int, int, int, int] = WHITE) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    img = Image.new("RGBA", (W, H), bg)
    return img, ImageDraw.Draw(img)


def star_poly(
    cx: float,
    cy: float,
    r_outer: float,
    r_inner: float | None = None,
    points: int = 5,
    angle_deg: float = -90.0,
) -> list[tuple[float, float]]:
    if r_inner is None:
        if points == 5:
            r_inner = r_outer * 0.381966
        elif points == 6:
            r_inner = r_outer * 0.57735
        elif points == 8:
            r_inner = r_outer * 0.40
        else:
            r_inner = r_outer * 0.45
    pts = []
    for i in range(points * 2):
        r = r_outer if i % 2 == 0 else r_inner
        a = math.radians(angle_deg + i * (180.0 / points))
        pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
    return pts


def draw_star(
    draw: ImageDraw.ImageDraw,
    cx: float,
    cy: float,
    r_outer: float,
    fill: tuple[int, int, int, int],
    points: int = 5,
    angle_deg: float = -90.0,
    r_inner: float | None = None,
) -> None:
    draw.polygon(star_poly(cx, cy, r_outer, r_inner, points, angle_deg), fill=fill)


def draw_circle(
    draw: ImageDraw.ImageDraw,
    cx: float,
    cy: float,
    r: float,
    fill: tuple[int, int, int, int] | None,
    outline: tuple[int, int, int, int] | None = None,
    width: int = 0,
) -> None:
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=fill, outline=outline, width=width)


# =============================================================================
# 17 APOLITICAL NOVELTY, CONLANG & CLASSICAL LANGUAGE EMBLEMS
# =============================================================================

def emblem_en_pt() -> Image.Image:
    """Pirate Speak — Jolly Roger bone-white skull & crossbones on matte obsidian."""
    img, d = new_canvas(BLACK)
    cx, cy = W * 0.5, H * 0.44
    bw = max(3, int(H * 0.08))
    d.line([(W * 0.22, H * 0.22), (W * 0.78, H * 0.78)], fill=CREAM, width=bw)
    d.line([(W * 0.78, H * 0.22), (W * 0.22, H * 0.78)], fill=CREAM, width=bw)
    for ex, ey in [(0.22, 0.22), (0.78, 0.78), (0.78, 0.22), (0.22, 0.78)]:
        draw_circle(d, W * ex, H * ey, H * 0.055, CREAM)
    draw_circle(d, cx, cy, H * 0.21, WHITE)
    d.rectangle([cx - H * 0.12, cy + H * 0.10, cx + H * 0.12, cy + H * 0.28], fill=WHITE)
    draw_circle(d, cx - H * 0.08, cy, H * 0.058, BLACK)
    draw_circle(d, cx + H * 0.08, cy, H * 0.058, BLACK)
    d.rectangle([cx - H * 0.02, cy + H * 0.09, cx + H * 0.02, cy + H * 0.15], fill=BLACK)
    for tx in (-0.06, 0.0, 0.06):
        d.rectangle([cx + tx * H - 2, cy + H * 0.20, cx + tx * H + 2, cy + H * 0.29], fill=BLACK)
    return img


def emblem_lol_us() -> Image.Image:
    """LOLCAT — Warm amber geometric cat portrait with ears, eyes & whiskers."""
    img, d = new_canvas(AMBER)
    cx, cy = W * 0.5, H * 0.56
    d.polygon([(cx - H * 0.27, cy - H * 0.08), (cx - H * 0.25, H * 0.14), (cx - H * 0.06, cy - H * 0.22)], fill=CHARCOAL)
    d.polygon([(cx + H * 0.27, cy - H * 0.08), (cx + H * 0.25, H * 0.14), (cx + H * 0.06, cy - H * 0.22)], fill=CHARCOAL)
    d.ellipse([cx - H * 0.30, cy - H * 0.24, cx + H * 0.30, cy + H * 0.28], fill=CHARCOAL)
    d.polygon([(cx - H * 0.21, cy - H * 0.12), (cx - H * 0.21, H * 0.22), (cx - H * 0.11, cy - H * 0.18)], fill=PINK)
    d.polygon([(cx + H * 0.21, cy - H * 0.12), (cx + H * 0.21, H * 0.22), (cx + H * 0.11, cy - H * 0.18)], fill=PINK)
    draw_circle(d, cx - H * 0.11, cy - H * 0.03, H * 0.062, CREAM)
    draw_circle(d, cx + H * 0.11, cy - H * 0.03, H * 0.062, CREAM)
    d.rectangle([cx - H * 0.125, cy - H * 0.08, cx - H * 0.095, cy + H * 0.02], fill=BLACK)
    d.rectangle([cx + H * 0.095, cy - H * 0.08, cx + H * 0.125, cy + H * 0.02], fill=BLACK)
    d.polygon([(cx - H * 0.045, cy + H * 0.06), (cx + H * 0.045, cy + H * 0.06), (cx, cy + H * 0.12)], fill=PINK)
    bw = max(2, int(H * 0.028))
    for sign in (-1, 1):
        d.line([(cx + sign * H * 0.22, cy + H * 0.05), (cx + sign * H * 0.44, cy + H * 0.02)], fill=CHARCOAL, width=bw)
        d.line([(cx + sign * H * 0.22, cy + H * 0.12), (cx + sign * H * 0.44, cy + H * 0.16)], fill=CHARCOAL, width=bw)
    return img


def emblem_en_ud() -> Image.Image:
    """Upside-down English — Apolitical architectural inverted ∀ glyph with flip chevrons."""
    img, d = new_canvas(CHARCOAL)
    # Split diagonal slate backdrop + sharp gold frame
    d.polygon([(0, H), (W, 0), (W, H)], fill=SLATE)
    d.rectangle([0, 0, W - 1, H - 1], outline=GOLD, width=int(H * 0.055))
    cx, cy = W * 0.5, H * 0.5
    bw = max(3, int(H * 0.075))
    # Inverted 'A' (∀)
    d.line([(cx - H * 0.22, cy - H * 0.22), (cx, cy + H * 0.26)], fill=CREAM, width=bw)
    d.line([(cx + H * 0.22, cy - H * 0.22), (cx, cy + H * 0.26)], fill=CREAM, width=bw)
    d.line([(cx - H * 0.14, cy - H * 0.01), (cx + H * 0.14, cy - H * 0.01)], fill=CREAM, width=bw)
    # Subtle side flip indicators (up on left, down on right)
    d.polygon([(W * 0.16, H * 0.34), (W * 0.23, H * 0.52), (W * 0.09, H * 0.52)], fill=GOLD)
    d.polygon([(W * 0.84, H * 0.66), (W * 0.91, H * 0.48), (W * 0.77, H * 0.48)], fill=GOLD)
    return img


def emblem_enws() -> Image.Image:
    """Shakespearean English — Tudor Rose literary emblem."""
    img, d = new_canvas(DARK_GREEN)
    d.rectangle([0, 0, W // 2, H], fill=CREAM)
    cx, cy = W * 0.5, H * 0.5
    for i in range(5):
        a = math.radians(-90 + i * 72)
        draw_circle(d, cx + math.cos(a) * H * 0.18, cy + math.sin(a) * H * 0.18, H * 0.13, RED)
    for i in range(5):
        a = math.radians(-54 + i * 72)
        draw_circle(d, cx + math.cos(a) * H * 0.105, cy + math.sin(a) * H * 0.105, H * 0.082, WHITE)
    draw_circle(d, cx, cy, H * 0.068, GOLD)
    return img


def emblem_enp() -> Image.Image:
    """Anglish — Crimson & gold Anglo-Saxon lozenge shield emblem."""
    img, d = new_canvas(CRIMSON)
    d.rectangle([0, 0, W - 1, H - 1], outline=GOLD, width=int(H * 0.065))
    cx, cy = W * 0.5, H * 0.5
    d.polygon([(cx, cy - H * 0.30), (cx + H * 0.30, cy), (cx, cy + H * 0.30), (cx - H * 0.30, cy)], fill=GOLD)
    d.polygon([(cx, cy - H * 0.18), (cx + H * 0.18, cy), (cx, cy + H * 0.18), (cx - H * 0.18, cy)], fill=CRIMSON)
    draw_star(d, cx, cy, H * 0.12, GOLD, points=4)
    return img


def emblem_eo_uy() -> Image.Image:
    """Esperanto — Official green star conlang emblem."""
    img, d = new_canvas(ESPERANTO_GREEN)
    sq = int(H * 0.52)
    d.rectangle([0, 0, sq, sq], fill=WHITE)
    draw_star(d, sq * 0.5, sq * 0.5, sq * 0.36, ESPERANTO_GREEN, points=5)
    return img


def emblem_io_en() -> Image.Image:
    """Ido — Cobalt field with white 6-pointed star."""
    img, d = new_canvas(AZURE)
    draw_star(d, W * 0.5, H * 0.5, H * 0.32, WHITE, points=6)
    return img


def emblem_isv() -> Image.Image:
    """Interslavic — Official four-triangle geometric conlang emblem."""
    img, d = new_canvas()
    cx, cy = W * 0.5, H * 0.5
    d.polygon([(0, 0), (W, 0), (cx, cy)], fill=BLUE)
    d.polygon([(0, H), (W, H), (cx, cy)], fill=WHITE)
    d.polygon([(0, 0), (0, H), (cx, cy)], fill=GOLD)
    d.polygon([(W, 0), (W, H), (cx, cy)], fill=RED)
    return img


def emblem_jbo_en() -> Image.Image:
    """Lojban — White field with blue crosshair arrows and twin red rings."""
    img, d = new_canvas(WHITE)
    cx, cy = W * 0.5, H * 0.5
    bw = max(3, int(H * 0.055))
    d.line([(W * 0.14, cy), (W * 0.86, cy)], fill=BLUE, width=bw)
    d.line([(cx, H * 0.12), (cx, H * 0.88)], fill=BLUE, width=bw)
    r = H * 0.24
    draw_circle(d, cx - H * 0.10, cy, r, None, outline=RED, width=bw)
    draw_circle(d, cx + H * 0.10, cy, r, None, outline=RED, width=bw)
    d.polygon([(W * 0.88, cy), (W * 0.78, cy - H * 0.08), (W * 0.78, cy + H * 0.08)], fill=BLUE)
    d.polygon([(cx, H * 0.10), (cx - H * 0.08, H * 0.22), (cx + H * 0.08, H * 0.22)], fill=BLUE)
    return img


def emblem_qya_aa() -> Image.Image:
    """Quenya / Elvish — Midnight indigo starfield with silver 8-point Elven star."""
    img, d = new_canvas(INDIGO)
    cx, cy = W * 0.5, H * 0.5
    draw_star(d, cx, cy, H * 0.34, SILVER, points=8, r_inner=H * 0.11)
    draw_circle(d, cx, cy, H * 0.10, INDIGO, outline=WHITE, width=max(2, int(H * 0.03)))
    for sx, sy in [(0.18, 0.24), (0.82, 0.24), (0.18, 0.76), (0.82, 0.76)]:
        draw_star(d, W * sx, H * sy, H * 0.055, GOLD, points=4)
    return img


def emblem_tlh_aa() -> Image.Image:
    """Klingon — Crimson field with white disc and bold black trefoil blade."""
    img, d = new_canvas(CRIMSON)
    cx, cy = W * 0.5, H * 0.52
    draw_circle(d, cx, cy, H * 0.36, WHITE)
    d.polygon([(cx, cy - H * 0.38), (cx + H * 0.12, cy + H * 0.06), (cx, cy - H * 0.03), (cx - H * 0.12, cy + H * 0.06)], fill=BLACK)
    d.polygon([(cx - H * 0.03, cy - H * 0.04), (cx - H * 0.37, cy + H * 0.27), (cx - H * 0.06, cy + H * 0.15)], fill=BLACK)
    d.polygon([(cx + H * 0.03, cy - H * 0.04), (cx + H * 0.37, cy + H * 0.27), (cx + H * 0.06, cy + H * 0.15)], fill=BLACK)
    draw_circle(d, cx, cy + H * 0.03, H * 0.085, BLACK)
    return img


def emblem_tok() -> Image.Image:
    """Toki Pona — Golden sitelen pona smiling sun glyph."""
    img, d = new_canvas((244, 214, 72, 255))
    cx, cy, r = W * 0.5, H * 0.54, H * 0.24
    bw = max(3, int(H * 0.055))
    d.line([(cx, cy - r - H * 0.03), (cx, H * 0.10)], fill=INDIGO, width=bw)
    d.line([(cx - H * 0.16, cy - r + H * 0.02), (cx - H * 0.28, H * 0.14)], fill=INDIGO, width=bw)
    d.line([(cx + H * 0.16, cy - r + H * 0.02), (cx + H * 0.28, H * 0.14)], fill=INDIGO, width=bw)
    draw_circle(d, cx, cy, r, (244, 214, 72, 255), outline=INDIGO, width=bw)
    d.arc([cx - r * 0.58, cy - r * 0.45, cx + r * 0.58, cy + r * 0.55], start=15, end=165, fill=INDIGO, width=bw)
    return img


def emblem_vp_vl() -> Image.Image:
    """Viossa — Royal blue & white geometric bird emblem."""
    img, d = new_canvas(ROYAL)
    d.polygon([(0, H), (W * 0.5, H * 0.18), (W, H)], fill=WHITE)
    cx, cy = W * 0.5, H * 0.62
    d.polygon([
        (cx - H * 0.30, cy - H * 0.08),
        (cx - H * 0.04, cy - H * 0.02),
        (cx, cy - H * 0.16),
        (cx + H * 0.04, cy - H * 0.02),
        (cx + H * 0.30, cy - H * 0.08),
        (cx + H * 0.06, cy + H * 0.12),
        (cx, cy + H * 0.24),
        (cx - H * 0.06, cy + H * 0.12),
    ], fill=ROYAL)
    return img


def emblem_lzh() -> Image.Image:
    """Classical Chinese (文言) — Warm ivory parchment + cinnabar square seal with 文."""
    img, d = new_canvas(CREAM)
    d.rectangle([0, 0, W - 1, H - 1], outline=BRONZE, width=int(H * 0.055))
    cx, cy = W * 0.5, H * 0.5
    sr = H * 0.34
    d.rectangle([cx - sr, cy - sr, cx + sr, cy + sr], fill=CRIMSON)
    d.rectangle([cx - sr + int(H * 0.045), cy - sr + int(H * 0.045), cx + sr - int(H * 0.045), cy + sr - int(H * 0.045)], outline=CREAM, width=max(2, int(H * 0.028)))
    bw = max(3, int(H * 0.052))
    d.line([(cx, cy - H * 0.23), (cx, cy - H * 0.15)], fill=CREAM, width=bw)
    d.line([(cx - H * 0.20, cy - H * 0.11), (cx + H * 0.20, cy - H * 0.11)], fill=CREAM, width=bw)
    d.line([(cx + H * 0.12, cy - H * 0.10), (cx - H * 0.18, cy + H * 0.21)], fill=CREAM, width=bw)
    d.line([(cx - H * 0.12, cy - H * 0.10), (cx + H * 0.18, cy + H * 0.21)], fill=CREAM, width=bw)
    return img


def emblem_la_la() -> Image.Image:
    """Latin (Latium) — Classical crimson & golden laurel SPQR bar."""
    img, d = new_canvas(CRIMSON)
    d.rectangle([H * 0.08, H * 0.08, W - H * 0.08, H - H * 0.08], outline=GOLD, width=int(H * 0.045))
    cx, cy = W * 0.5, H * 0.5
    draw_circle(d, cx, cy, H * 0.25, CRIMSON, outline=GOLD, width=max(3, int(H * 0.048)))
    d.rectangle([cx - H * 0.28, cy - H * 0.075, cx + H * 0.28, cy + H * 0.075], fill=GOLD)
    for ox in (-0.18, -0.06, 0.06, 0.18):
        d.rectangle([cx + ox * H - H * 0.024, cy - H * 0.042, cx + ox * H + H * 0.024, cy + H * 0.042], fill=CRIMSON)
    return img


def emblem_got_de() -> Image.Image:
    """Gothic — Weathered slate-bronze with ancient Gothic rune spear."""
    img, d = new_canvas(SLATE)
    d.rectangle([0, 0, W - 1, H - 1], outline=BRONZE, width=int(H * 0.06))
    cx, cy = W * 0.5, H * 0.5
    bw = max(3, int(H * 0.065))
    d.line([(cx, H * 0.16), (cx, H * 0.84)], fill=CREAM, width=bw)
    d.line([(cx - H * 0.20, H * 0.34), (cx, H * 0.16), (cx + H * 0.20, H * 0.34)], fill=GOLD, width=bw)
    d.line([(cx - H * 0.18, H * 0.54), (cx + H * 0.18, H * 0.54)], fill=GOLD, width=bw)
    return img


def emblem_rpr() -> Image.Image:
    """Pre-reform Russian — Literary obsidian & gold historic Cyrillic Yat (Ѣ) badge."""
    img, d = new_canvas(CHARCOAL)
    d.rectangle([0, 0, W - 1, H - 1], outline=BRONZE, width=int(H * 0.06))
    cx, cy = W * 0.5, H * 0.52
    bw = max(3, int(H * 0.065))
    # Crisp geometric Cyrillic Yat (Ѣ): vertical stem, top cross-bar, lower right bowl
    stem_x = cx - H * 0.08
    d.line([(stem_x, H * 0.20), (stem_x, H * 0.80)], fill=GOLD, width=bw)
    d.line([(stem_x - H * 0.14, H * 0.28), (stem_x + H * 0.16, H * 0.28)], fill=GOLD, width=bw)
    # Lower bowl of Ѣ
    d.arc([stem_x - H * 0.16, H * 0.44, stem_x + H * 0.28, H * 0.80], start=-90, end=90, fill=CREAM, width=bw)
    d.line([(stem_x, H * 0.44), (stem_x + H * 0.06, H * 0.44)], fill=CREAM, width=bw)
    d.line([(stem_x, H * 0.80), (stem_x + H * 0.06, H * 0.80)], fill=CREAM, width=bw)
    return img


TILES: list[tuple[str, Callable[[], Image.Image]]] = [
    ("en_pt", emblem_en_pt),
    ("lol_us", emblem_lol_us),
    ("en_ud", emblem_en_ud),
    ("enws", emblem_enws),
    ("enp", emblem_enp),
    ("eo_uy", emblem_eo_uy),
    ("io_en", emblem_io_en),
    ("isv", emblem_isv),
    ("jbo_en", emblem_jbo_en),
    ("qya_aa", emblem_qya_aa),
    ("tlh_aa", emblem_tlh_aa),
    ("tok", emblem_tok),
    ("vp_vl", emblem_vp_vl),
    ("lzh", emblem_lzh),
    ("la_la", emblem_la_la),
    ("got_de", emblem_got_de),
    ("rpr", emblem_rpr),
]


def extrude_tile(tile: Image.Image) -> Image.Image:
    padded = Image.new("RGBA", (TILE_W + 2, TILE_H + 2), (0, 0, 0, 0))
    padded.paste(tile, (1, 1))
    padded.paste(tile.crop((0, 0, TILE_W, 1)), (1, 0))
    padded.paste(tile.crop((0, TILE_H - 1, TILE_W, TILE_H)), (1, TILE_H + 1))
    padded.paste(tile.crop((0, 0, 1, TILE_H)), (0, 1))
    padded.paste(tile.crop((TILE_W - 1, 0, TILE_W, TILE_H)), (TILE_W + 1, 1))
    padded.putpixel((0, 0), tile.getpixel((0, 0)))
    padded.putpixel((TILE_W + 1, 0), tile.getpixel((TILE_W - 1, 0)))
    padded.putpixel((0, TILE_H + 1), tile.getpixel((0, TILE_H - 1)))
    padded.putpixel((TILE_W + 1, TILE_H + 1), tile.getpixel((TILE_W - 1, TILE_H - 1)))
    return padded


def generate(output_path: str, contact_sheet_path: str | None = None) -> None:
    assert len(TILES) <= COLS * ROWS
    atlas = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    sheet = None
    sheet_draw = None
    if contact_sheet_path:
        sheet = Image.new("RGBA", (COLS * 88 + 24, 3 * 76 + 24), (20, 24, 30, 255))
        sheet_draw = ImageDraw.Draw(sheet)

    for idx, (key, fn) in enumerate(TILES):
        col = idx % COLS
        row = idx // COLS
        tile = fn().resize((TILE_W, TILE_H), Image.Resampling.LANCZOS)
        padded = extrude_tile(tile)
        atlas.paste(padded, (col * CELL_W + INNER_X - 1, row * CELL_H + INNER_Y - 1))
        if sheet is not None and sheet_draw is not None:
            sx = 12 + col * 88
            sy = 12 + row * 76
            sheet.paste(tile, (sx + 10, sy + 6))
            sheet_draw.rectangle([sx + 9, sy + 5, sx + 10 + TILE_W, sy + 6 + TILE_H], outline=(110, 118, 130, 255), width=1)
            sheet_draw.text((sx + 10, sy + 50), f"{idx}:{key}", fill=(228, 224, 214, 255))

    os.makedirs(os.path.dirname(os.path.abspath(output_path)), exist_ok=True)
    atlas.save(output_path, "PNG", optimize=True)
    print(f"Generated {len(TILES)} special emblems -> {output_path} ({os.path.getsize(output_path)} bytes)")
    if contact_sheet_path and sheet is not None:
        os.makedirs(os.path.dirname(os.path.abspath(contact_sheet_path)), exist_ok=True)
        sheet.save(contact_sheet_path, "PNG")
        print(f"Generated contact sheet -> {contact_sheet_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate Rodel.MinecraftUI special language emblem atlas")
    default_out = os.path.join(
        os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
        "fabric", "src", "main", "resources", "assets", "rodel_ui", "textures", "ui", "language_emblems.png",
    )
    parser.add_argument("--out", default=default_out)
    parser.add_argument("--contact-sheet", default=None)
    args = parser.parse_args()
    generate(args.out, args.contact_sheet)


if __name__ == "__main__":
    main()

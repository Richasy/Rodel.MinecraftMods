"""Render visual verification sheets for TerraVista vNext:
1. v5 vs v6 island coastline comparison across all 4 coastal families (with sea caves & sea arches).
2. v5 LEGACY_HELIX vs v6 4 deep-cave archetypes planform comparison.
3. Real Minecraft 26.3 FULL-chunk renders (surface hillshade + vertical block cross-sections)
   directly from GameTest Anvil .mca regions (wonders + sea arch + strata).
"""
import argparse
import io
import json
import struct
import zlib
from functools import lru_cache
from pathlib import Path

import nbtlib
import numpy as np
from PIL import Image, ImageDraw, ImageFont


def get_font(size):
    for p in (r"C:\Windows\Fonts\segoeui.ttf", r"C:\Windows\Fonts\msyh.ttc", r"C:\Windows\Fonts\arial.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def render_islands(raw_dir: Path, out_dir: Path):
    meta = json.loads((raw_dir / "islands.json").read_text(encoding="utf-8"))
    by_pair = {}
    for item in meta:
        by_pair.setdefault(item["idx"], {})[item["version"]] = item
    rows = len(by_pair)
    tile = 341
    pad = 24
    header = 44
    w = pad * 3 + tile * 2
    h = pad + rows * (tile + header + 16) + 28
    canvas = Image.new("RGB", (w, h), "#f4f5f0")
    draw = ImageDraw.Draw(canvas)
    font = get_font(15)
    small = get_font(12)

    for row, idx in enumerate(sorted(by_pair)):
        y0 = pad + row * (tile + header + 16)
        for col, ver in enumerate((5, 6)):
            info = by_pair[idx][ver]
            data = (raw_dir / f"island_{idx}_v{ver}.bin").read_bytes()
            n, step, cx, cz = struct.unpack_from(">4i", data, 0)
            arr = np.frombuffer(data, dtype=np.dtype([("h", ">f4"), ("skin", "u1")]), offset=16).reshape(n, n)
            heights = arr["h"]
            skins = arr["skin"]
            dz, dx = np.gradient(np.maximum(heights, 62.0))
            light = np.clip(0.86 + (dx - dz) * 0.085, 0.45, 1.18)
            elev = np.clip((heights - 64.0) / 95.0, 0.0, 1.0)
            rgb = np.array([104, 146, 86]) + elev[..., None] * np.array([92, 42, 74])
            # Skin accents: 1=SAND, 2=CLIFF, 3=VOLCANIC, 4=KARST, 5=HOLLOW
            rgb[skins == 1] = [224, 209, 157]
            rgb[skins == 2] = [148, 152, 149]
            rgb[skins == 3] = [84, 82, 88]
            rgb[skins == 4] = [194, 184, 152]
            rgb[skins == 5] = [88, 128, 78]
            rgb = np.clip(rgb * light[..., None], 0, 255).astype(np.uint8)
            # Shallow turquoise lagoons vs deep ocean
            sea_mask = heights <= 62.0
            depth = np.clip((62.0 - heights) / 28.0, 0.0, 1.0)
            water_rgb = (np.array([76, 166, 174]) * (1 - depth[..., None]) + np.array([28, 72, 108]) * depth[..., None]).astype(np.uint8)
            rgb[sea_mask] = water_rgb[sea_mask]

            img = Image.fromarray(rgb)
            x0 = pad + col * (tile + pad)
            canvas.paste(img, (x0, y0 + header))
            seed_s = str(info["seed"])
            if len(seed_s) > 10:
                seed_s = seed_s[:8] + ".."
            title = f"{info['kind']} (seed={seed_s}) v{ver}"
            if info["seaArch"] is not None:
                title += " [Arch]"
            draw.text((x0, y0 + 12), title, font=font, fill="#1f3128")
            if info["seaCave"] is not None:
                px = x0 + int((info["seaCave"][0] + 340) / step)
                py = y0 + header + int((info["seaCave"][1] + 340) / step)
                draw.ellipse((px - 4, py - 4, px + 4, py + 4), fill="#33c4ff", outline="#102530")
            if info["seaArch"] is not None:
                px = x0 + int((info["seaArch"][0] + 340) / step)
                py = y0 + header + int((info["seaArch"][1] + 340) / step)
                draw.ellipse((px - 5, py - 5, px + 5, py + 5), fill="#ff6b35", outline="#2a1008")
                draw.text((px + 7, py - 9), "Arch", font=small, fill="#fff6eb", stroke_width=2, stroke_fill="#3b180b")
    draw.text((pad, h - 22), "Left: alpha.25 (v5) | Right: v6 organic fjords, spits, skerries & sea arches (orange = Arch, cyan = SeaCave).", font=small, fill="#35493e")
    out_path = out_dir / "island-coastline-v5-vs-v6.png"
    canvas.save(out_path, optimize=True)
    print("Saved", out_path)


def render_caves(raw_dir: Path, out_dir: Path):
    meta = json.loads((raw_dir / "caves.json").read_text(encoding="utf-8"))
    order = ["LEGACY_HELIX", "SWITCHBACK_RIFT", "KARST_TIERED_GALLERY", "COLLAPSED_SINK_VAULT", "BASALT_LAVA_TUBE"]
    items = [next(m for m in meta if m["archetype"] == k) for k in order if any(m["archetype"] == k for m in meta)]
    tile = 220
    pad = 18
    header = 54
    w = pad + len(items) * (tile + pad)
    h = pad * 2 + header + tile + 26
    canvas = Image.new("RGB", (w, h), "#14181c")
    draw = ImageDraw.Draw(canvas)
    font = get_font(14)
    small = get_font(12)

    for idx, info in enumerate(items):
        data = (raw_dir / f"cave_{info['archetype']}.bin").read_bytes()
        (n,) = struct.unpack_from(">i", data, 0)
        arr = np.frombuffer(data, dtype=">f4", offset=4).reshape(n, n, 2)
        thick = arr[..., 0]
        floor = arr[..., 1]
        rgb = np.full((n, n, 3), [22, 26, 32], dtype=np.uint8)
        carved = thick > 0.1
        depth_t = np.clip((floor + 42.0) / 85.0, 0.0, 1.0)
        bright = np.clip(0.35 + thick / 30.0, 0.35, 1.0)
        # Warm amber for upper descent ramp -> cyan-indigo for deep vaulted cavern
        c_rgb = np.zeros((n, n, 3), dtype=float)
        c_rgb[..., 0] = (46 + 195 * depth_t) * bright
        c_rgb[..., 1] = (175 + 45 * depth_t) * bright
        c_rgb[..., 2] = (230 - 140 * depth_t) * bright
        rgb[carved] = np.clip(c_rgb[carved], 0, 255).astype(np.uint8)
        x0 = pad + idx * (tile + pad)
        canvas.paste(Image.fromarray(rgb), (x0, pad + header))
        label = "v5 " + info["archetype"] if info["archetype"] == "LEGACY_HELIX" else "v6 " + info["archetype"]
        draw.text((x0, pad + 4), label, font=font, fill="#e8f1f5")
        sub = f"arms={info['arms']} pillars={info['pillars']} hubY={info['hubY']:.0f} H={info['hubH']:.0f}"
        draw.text((x0, pad + 26), sub, font=small, fill="#9cb3c0")
    draw.text((pad, h - 22), "Amber = upper walkable descent spine; Cyan/Blue = deep cavern vault, pillars & breakout arms (240x240 block footprint per panel).", font=small, fill="#b0c4cf")
    out_path = out_dir / "deep-cave-archetypes.png"
    canvas.save(out_path, optimize=True)
    print("Saved", out_path)


# ---- Real Minecraft 26.3 Anvil Region Reader ----
GROUND_BLOCKS = set((
    "stone granite diorite andesite tuff calcite deepslate dirt grass_block coarse_dirt podzol "
    "rooted_dirt mud packed_mud moss_block mossy_cobblestone cobblestone sand red_sand sandstone "
    "smooth_sandstone red_sandstone smooth_red_sandstone gravel clay snow_block terracotta basalt "
    "smooth_basalt blackstone bedrock limestone weathered_limestone alluvial_silt peat"
).split())


def bname(entry):
    if not isinstance(entry, str):
        entry = next((entry[k] for k in ("Name", "", "id") if k in entry), "air")
    return str(entry).split(":")[-1]


class RegionReader:
    def __init__(self, region_dir: Path):
        self.region_dir = region_dir

    @lru_cache(maxsize=32)
    def region_bytes(self, rx, rz):
        p = self.region_dir / f"r.{rx}.{rz}.mca"
        return p.read_bytes() if p.exists() else None

    @lru_cache(maxsize=256)
    def chunk(self, cx, cz):
        data = self.region_bytes(cx // 32, cz // 32)
        if data is None:
            return None
        idx = 4 * ((cz % 32) * 32 + cx % 32)
        off = int.from_bytes(data[idx:idx + 3], "big") * 4096
        if not off:
            return None
        length = int.from_bytes(data[off:off + 4], "big")
        raw = zlib.decompressobj().decompress(data[off + 5:off + 4 + length], 4_000_001)
        doc = nbtlib.File.parse(io.BytesIO(raw))
        sections = {}
        for sec in doc["sections"]:
            if "block_states" not in sec:
                continue
            bs = sec["block_states"]
            pal = [bname(e) for e in bs["palette"]]
            if len(pal) == 1:
                arr = np.zeros((16, 16, 16), dtype=np.uint16)
            else:
                bits = max(4, (len(pal) - 1).bit_length())
                per = 64 // bits
                indices = np.arange(4096, dtype=np.uint64)
                packed = np.asarray(bs["data"]).astype(np.uint64)
                arr = ((packed[indices // per] >> ((indices % per) * bits)) & ((1 << bits) - 1)).reshape(16, 16, 16)
            sections[int(sec["Y"])] = (pal, arr)
        return sections

    def block(self, x, y, z):
        ch = self.chunk(x // 16, z // 16)
        if ch is None:
            return None
        sec = ch.get(y // 16)
        if sec is None:
            return "air"
        pal, arr = sec
        return pal[int(arr[y % 16, z % 16, x % 16])]


def block_rgb(name):
    if name is None:
        return (180, 184, 182)
    if "air" in name:
        return (226, 238, 248)
    if name == "water":
        return (44, 142, 186)
    if name == "lava":
        return (224, 108, 38)
    if name == "calcite":
        return (236, 234, 226)
    if "limestone" in name:
        return (198, 190, 152)
    if "red_sandstone" in name or "terracotta" in name:
        return (182, 104, 72)
    if "sandstone" in name or name == "sand":
        return (218, 200, 146)
    if name in ("basalt", "smooth_basalt", "blackstone", "deepslate"):
        return (68, 70, 78)
    if name == "diorite":
        return (206, 208, 208)
    if name in ("andesite", "tuff", "cobblestone", "gravel"):
        return (132, 136, 134)
    if name == "mossy_cobblestone":
        return (104, 134, 92)
    if name == "moss_block" or name == "moss_carpet":
        return (92, 146, 62)
    if "vine" in name:
        return (62, 134, 56)
    if "leaves" in name:
        return (72, 118, 60)
    if "log" in name or "wood" in name:
        return (118, 84, 54)
    if name == "grass_block":
        return (106, 152, 78)
    if name in ("dirt", "coarse_dirt", "podzol", "alluvial_silt", "peat", "packed_mud"):
        return (138, 108, 76)
    if "snow" in name or "ice" in name:
        return (240, 246, 250)
    if "_ore" in name:
        return (230, 194, 78)
    return (116, 122, 124)


def render_slice_panel(reader: RegionReader, cx: int, cz: int, y_min: int, y_max: int, half_x: int, title: str):
    w = half_x * 2 + 1
    h = y_max - y_min + 1
    scale = 3
    img = Image.new("RGB", (w * scale, h * scale), (226, 238, 248))
    px = img.load()
    for iy, y in enumerate(range(y_max, y_min - 1, -1)):
        for ix, x in enumerate(range(cx - half_x, cx + half_x + 1)):
            c = block_rgb(reader.block(x, y, cz))
            for dy in range(scale):
                for dx in range(scale):
                    px[ix * scale + dx, iy * scale + dy] = c
    return img


def render_topdown_panel(reader: RegionReader, cx: int, cz: int, half: int, y_max: int = 230, y_min: int = 20):
    size = half * 2 + 1
    scale = 2
    heights = np.full((size, size), float(y_min), dtype=float)
    colors = np.full((size, size, 3), [180, 184, 182], dtype=np.uint8)
    for iz, z in enumerate(range(cz - half, cz + half + 1)):
        for ix, x in enumerate(range(cx - half, cx + half + 1)):
            found = False
            for y in range(y_max, y_min - 1, -1):
                b = reader.block(x, y, z)
                if b is None:
                    break
                if "air" not in b:
                    heights[iz, ix] = y
                    colors[iz, ix] = block_rgb(b)
                    found = True
                    break
            if not found:
                heights[iz, ix] = y_min
    dz, dx = np.gradient(heights)
    shade = np.clip(0.88 + (dx - dz) * 0.09, 0.50, 1.18)
    shaded = np.clip(colors.astype(float) * shade[..., None], 0, 255).astype(np.uint8)
    img = Image.fromarray(shaded).resize((size * scale, size * scale), Image.NEAREST)
    return img


def render_real_chunks(region_dir: Path, out_path: Path, specs):
    readers = {}
    def get_reader(p: Path):
        key = str(p.resolve())
        if key not in readers:
            readers[key] = RegionReader(p)
        return readers[key]

    font = get_font(14)
    small = get_font(12)
    panels = []
    for spec in specs:
        rdir = Path(spec["region"]) if "region" in spec and spec["region"] else region_dir
        reader = get_reader(rdir)
        axis = spec.get("axis", "x")
        if axis == "z":
            w = spec["half"] * 2 + 1
            h = spec["ymax"] - spec["ymin"] + 1
            scale = 3
            slice_img = Image.new("RGB", (w * scale, h * scale), (226, 238, 248))
            px = slice_img.load()
            for iy, y in enumerate(range(spec["ymax"], spec["ymin"] - 1, -1)):
                for iz, z in enumerate(range(spec["z"] - spec["half"], spec["z"] + spec["half"] + 1)):
                    c = block_rgb(reader.block(spec["x"], y, z))
                    for dy in range(scale):
                        for dx in range(scale):
                            px[iz * scale + dx, iy * scale + dy] = c
        else:
            slice_img = render_slice_panel(reader, spec["x"], spec["z"], spec["ymin"], spec["ymax"], spec["half"], spec["title"])
        if spec.get("topdown"):
            top_half = int(spec.get("top_half", min(spec["half"], 56)))
            top_img = render_topdown_panel(reader, spec["x"], spec["z"], top_half, y_max=spec["ymax"] + 10, y_min=max(spec["ymin"] - 10, -40))
            gap = 14
            comb_w = slice_img.width + gap + top_img.width
            comb_h = max(slice_img.height, top_img.height)
            comb = Image.new("RGB", (comb_w, comb_h), "#f4f5f0")
            comb.paste(slice_img, (0, (comb_h - slice_img.height) // 2))
            comb.paste(top_img, (slice_img.width + gap, (comb_h - top_img.height) // 2))
            panels.append((spec["title"], comb, spec))
        else:
            panels.append((spec["title"], slice_img, spec))
    pad = 20
    header = 34
    total_w = max(p[1].width for p in panels) + pad * 2
    total_h = pad + sum(p[1].height + header + 16 for p in panels) + 20
    canvas = Image.new("RGB", (total_w, total_h), "#f4f5f0")
    draw = ImageDraw.Draw(canvas)
    y_cur = pad
    for title, img, spec in panels:
        coord = f"X={spec['x']}" if spec.get("axis") == "z" else f"Z={spec['z']}"
        draw.text((pad, y_cur + 6), f"{title}  [{coord}, Y={spec['ymin']}..{spec['ymax']}]", font=font, fill="#1d2f27")
        canvas.paste(img, (pad, y_cur + header))
        y_cur += header + img.height + 16
    draw.text((pad, total_h - 19), "Sky=blue | Water=teal | Calcite=ivory | Limestone=tan | Sandstone=buff | Basalt=charcoal | Moss/Vines=green", font=small, fill="#35493e")
    canvas.save(out_path, optimize=True)
    print("Saved", out_path)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--raw", type=Path)
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--region", type=Path)
    p.add_argument("--slices", type=str, help="JSON list of {title,x,z,ymin,ymax,half}")
    args = p.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    if args.raw:
        render_islands(args.raw, args.out)
        render_caves(args.raw, args.out)
    if args.slices:
        render_real_chunks(args.region if args.region else Path("."), args.out / "real-26_3-cross-sections.png", json.loads(args.slices))


if __name__ == "__main__":
    main()


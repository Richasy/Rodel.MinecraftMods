"""Render the reported seed (-6879726259017187849) from saved FULL chunks.

Requires the existing survey dependencies: nbtlib, numpy and Pillow.
Missing chunks remain grey. Surface charts omit vegetation; sections retain all blocks.
"""
import argparse
import io
import json
import zlib
from functools import lru_cache
from pathlib import Path

import nbtlib
import numpy as np
from PIL import Image, ImageDraw, ImageFont


GROUND = set(("stone granite diorite andesite tuff calcite deepslate dirt grass_block "
              "coarse_dirt podzol rooted_dirt mud moss_block clay sand red_sand sandstone "
              "gravel snow_block terracotta basalt blackstone bedrock").split())


def block_name(entry):
    if not isinstance(entry, str):
        entry = next((entry[k] for k in ("Name", "", "id") if k in entry), None)
    if not entry:
        raise ValueError("Missing block name in native palette")
    return str(entry).split(":")[-1]


def natural_ground(name):
    return name in GROUND or "limestone" in name or name.endswith(("_ore", "_terracotta", "_sandstone"))


class Survey:
    def __init__(self, region):
        self.region = region

    @lru_cache(maxsize=16)
    def region_bytes(self, rx, rz):
        path = self.region / f"r.{rx}.{rz}.mca"
        return path.read_bytes() if path.exists() else None

    @lru_cache(maxsize=16)
    def chunk(self, cx, cz):
        data = self.region_bytes(cx // 32, cz // 32)
        if data is None:
            return None
        index = 4 * ((cz % 32) * 32 + cx % 32)
        start = int.from_bytes(data[index:index + 3], "big") * 4096
        if not start:
            return None
        length = int.from_bytes(data[start:start + 4], "big")
        if data[start + 4] != 2 or length > 2_000_000 or start + 4 + length > len(data):
            raise ValueError(f"Unsupported chunk entry: {cx},{cz}")
        raw = zlib.decompressobj().decompress(data[start + 5:start + 4 + length], 4_000_001)
        if len(raw) > 4_000_000:
            raise ValueError("Chunk exceeds survey limits")
        doc = nbtlib.File.parse(io.BytesIO(raw))
        if str(doc["Status"]).split(":")[-1] != "full":
            return None
        if (int(doc["xPos"]), int(doc["zPos"])) != (cx, cz):
            raise ValueError("Chunk coordinates do not match region entry")
        sections = {}
        for section in doc["sections"]:
            if "block_states" not in section:
                continue
            states = section["block_states"]
            palette = [block_name(e) for e in states["palette"]]
            if len(palette) == 1:
                blocks = np.zeros((16, 16, 16), dtype=np.uint16)
            else:
                bits = max(4, (len(palette) - 1).bit_length())
                per = 64 // bits
                indices = np.arange(4096, dtype=np.uint64)
                packed = np.asarray(states["data"]).astype(np.uint64)
                blocks = ((packed[indices // per] >> ((indices % per) * bits)) & ((1 << bits) - 1)).reshape(16, 16, 16)
            sections[int(section["Y"])] = (palette, blocks)
        return sections

    def block(self, x, y, z):
        chunk = self.chunk(x // 16, z // 16)
        if chunk is None:
            return None
        section = chunk.get(y // 16)
        if section is None:
            return "air"
        palette, blocks = section
        return palette[int(blocks[y % 16, z % 16, x % 16])]

    def heights(self, span):
        heights = np.full((span * 2, span * 2), -999, dtype=np.int16)
        count = 0
        for cz in range(-span // 16, span // 16):
            for cx in range(-span // 16, span // 16):
                chunk = self.chunk(cx, cz)
                if chunk is None:
                    continue
                count += 1
                sub = heights[span + cz * 16:span + (cz + 1) * 16, span + cx * 16:span + (cx + 1) * 16]
                for sy, (palette, blocks) in sorted(chunk.items(), reverse=True):
                    mask = np.asarray([natural_ground(p) for p in palette])[blocks]
                    valid = (sub == -999) & mask.any(axis=0)
                    sub[valid] = sy * 16 + 15 - mask[::-1].argmax(axis=0)[valid]
        return heights, count


def surface_chart(heights):
    valid = heights != -999
    surface = np.maximum(heights.astype(float), 62)
    dz, dx = np.gradient(surface)
    light = np.clip(0.88 + (dx - dz) * 0.075, 0.48, 1.15)
    elevation = np.clip((surface - 68) / 95, 0, 1)
    rgb = np.array([110, 148, 91]) + elevation[..., None] * np.array([76, 29, 63])
    rgb = np.clip(rgb * light[..., None], 0, 255).astype(np.uint8)
    rgb[heights <= 62] = [46, 111, 142]
    rgb[(heights > 62) & (heights <= 64)] = [216, 203, 156]
    rgb[~valid] = [191, 194, 192]
    return Image.fromarray(rgb)


def section_color(name):
    if name is None:
        return "#bfc2c0"
    if "air" in name:
        return "#edf1ec"
    if name == "water":
        return "#367da3"
    if name == "lava":
        return "#cf7639"
    if "limestone" in name:
        return "#c6b88b"
    if any(k in name for k in ("leaves", "flower", "grass", "moss", "bush", "fern")) and name != "grass_block":
        return "#668866"
    if "log" in name or "wood" in name:
        return "#826345"
    if name in ("dirt", "grass_block", "gravel", "clay", "sand"):
        return "#ac9974"
    return "#717b77"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("region", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--previous", type=Path, required=True)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    font = ImageFont.truetype("C:\\Windows\\Fonts\\segoeui.ttf", 20)
    small = ImageFont.truetype("C:\\Windows\\Fonts\\segoeui.ttf", 16)
    span = 320
    metrics = {}
    chart = Image.new("RGB", (1332, 752), "#f5f5ef")
    draw = ImageDraw.Draw(chart)
    for i, (label, path) in enumerate((("alpha.22", args.previous), ("alpha.23", args.region))):
        heights, chunks = Survey(path).heights(span)
        chart.paste(surface_chart(heights), (20 + 672 * i, 52))
        draw.text((20 + 672 * i, 16), f"{label}: actual natural ground, X/Z -320..319", font=font, fill="#263b32")
        metrics[label] = {"fullChunks": chunks, "peakY": int(heights.max()),
                          "groundColumnsAboveY64": int((heights > 64).sum()), "missingColumns": int((heights == -999).sum())}
    for name, x, z in (("Spawn", -152, -136), ("Cave", 0, -76), ("Pit", 51, -27)):
        px, pz = 692 + span + x, 52 + span + z
        draw.ellipse((px-3, pz-3, px+3, pz+3), fill="#f8f8ee", outline="#253b30")
        draw.text((px+6, pz-12), name, font=small, fill="#f8f8ee", stroke_width=2, stroke_fill="#33483c")
    draw.text((20, 706), "Blue: ground at or below sea level. Grey: ungenerated chunks. North is up; both maps use one pixel per block.", font=small, fill="#35493e")
    chart.save(args.output / "surface-comparison.png", optimize=True)
    survey = Survey(args.region)
    chart = Image.new("RGB", (1056, 662), "#f5f5ef")
    draw = ImageDraw.Draw(chart)
    draw.text((24, 16), "Pit-wall gallery: actual block cross-section", font=font, fill="#263b32")
    for y in range(65, 108):
        for t in range(-16, 58):
            x, z = round(45.079 - 0.7792526 * t), round(-31.762 - 0.62671 * t)
            left, top = 76 + (t + 16) * 12, 72 + (107 - y) * 12
            draw.rectangle((left, top, left + 11, top + 11), fill=section_color(survey.block(x, y, z)))
    for y in range(65, 108, 5):
        draw.text((24, 72 + (107 - y) * 12), str(y), font=small, fill="#35493e")
    for t in range(-10, 58, 10):
        draw.text((76 + (t + 16) * 12, 596), str(t), font=small, fill="#35493e")
    draw.text((24, 626), "Y / distance along gallery (blocks). Pale: air; grey-green: rock; tan: soil/limestone; green: vegetation.", font=small, fill="#35493e")
    chart.save(args.output / "pit-gallery-section.png", optimize=True)
    (args.output / "chunk-survey.json").write_text(json.dumps(metrics, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(metrics, indent=2))


if __name__ == "__main__":
    main()

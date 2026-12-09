"""Measure uphill continuity on real block surfaces. Reads saves; never opens them in Minecraft.

save: Java 1.14.4/1.16.4 (mixed chunks), 36 fixed windows on the 3072-square authored islands.
grid: Terra Vista's gzipped big-endian x,z,width,depth/int16 ground-Y surveys, one block per column.
Only aggregate statistics are emitted. Requires nbtlib and numpy.
"""
import argparse
import gzip
import io
import json
import struct
import zlib
from pathlib import Path
from zipfile import ZipFile

import nbtlib
import numpy as np


STEP = 4
NODATA = -32768
SOIL = set(("stone granite diorite andesite tuff calcite deepslate dirt grass_block coarse_dirt "
            "podzol rooted_dirt grass_path dirt_path farmland mycelium moss_block mossy_cobblestone "
            "sand red_sand sandstone red_sandstone gravel clay snow_block packed_ice blue_ice ice "
            "terracotta basalt smooth_basalt blackstone obsidian bedrock mud").split())
NATURAL_WATER = {"water", "lava", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "bubble_column"}
COL = (np.arange(0, 16, STEP)[:, None] * 16 + np.arange(0, 16, STEP)).ravel()
INDICES = np.arange(16)[:, None] * 256 + COL


def ground_code(name):
    b = name.removeprefix("minecraft:")
    if b in NATURAL_WATER:
        return 2
    return int(b in SOIL or b.endswith(("_terracotta", "_ore")))


def sample_chunk(region, cx, cz):
    pos = (cz % 32 * 32 + cx % 32) * 4
    at = int.from_bytes(region[pos:pos+3], "big") * 4096
    result = np.full(COL.size, NODATA, dtype=np.int16)
    if not at:
        return result
    length, kind = struct.unpack_from(">IB", region, at)
    if kind != 2 or length > 2_000_000 or at + 4 + length > len(region):
        raise ValueError(f"Unsupported region entry at {cx},{cz}")
    raw = zlib.decompressobj().decompress(region[at+5:at+4+length], 4_000_001)
    if len(raw) > 4_000_000:
        raise ValueError("Chunk exceeds survey limits")
    doc = nbtlib.File.parse(io.BytesIO(raw))
    level = doc["Level"]
    if int(doc["DataVersion"]) not in (1976, 2584) or (int(level["xPos"]), int(level["zPos"])) != (cx, cz):
        raise ValueError("Unexpected Anvil data version or chunk coordinates")
    if str(level["Status"]).removeprefix("minecraft:") != "full":
        return result
    pending = np.ones(COL.size, dtype=bool)
    for section in sorted(level["Sections"], key=lambda s: int(s["Y"]), reverse=True):
        if "Palette" not in section:
            continue
        palette = np.array([ground_code(str(p["Name"])) for p in section["Palette"]], dtype=np.uint8)
        if not palette.any():
            continue
        if len(palette) == 1:
            codes = np.full(INDICES.shape, palette[0], dtype=np.uint8)
        else:
            bits = max(4, (len(palette)-1).bit_length())
            n = 64 // bits
            packed = np.asarray(section["BlockStates"]).astype(np.uint64)
            if len(packed) == (4096+n-1)//n:
                indices = packed[INDICES//n] >> ((INDICES % n) * bits).astype(np.uint64)
            elif len(packed) == 4096*bits//64:
                # The older WorldPainter chunks pack across word boundaries; upgraded ones don't.
                word, shift = np.divmod(INDICES*bits, 64)
                indices = packed[word] >> shift.astype(np.uint64)
                cross = shift + bits > 64
                indices[cross] |= packed[word[cross]+1] << (64-shift[cross]).astype(np.uint64)
            else:
                raise ValueError("Unsupported block-state word count")
            codes = palette[indices & ((1 << bits)-1)]
        hit = pending & (codes != 0).any(axis=0)
        k = 15 - (codes[::-1] != 0).argmax(axis=0)
        ground = hit & (codes[k, np.arange(COL.size)] == 1)
        result[ground] = int(section["Y"]) * 16 + k[ground]
        pending[hit] = False
        if not pending.any():
            break
    return result


def from_save(path, folder):
    with ZipFile(path) as archive:
        for rz in range(6):
            for rx in range(6):
                name = f"{folder}/region/r.{rx}.{rz}.mca"
                if archive.getinfo(name).file_size > 64_000_000:
                    raise ValueError("Region exceeds survey limits")
                region = archive.read(name)
                a = np.empty((64, 64), dtype=np.int16)
                for j in range(16):
                    for i in range(16):
                        h = sample_chunk(region, rx*32+8+i, rz*32+8+j)
                        a[4*j:4*j+4, 4*i:4*i+4] = h.reshape(4, 4)
                yield a


def from_grid(path):
    with gzip.open(path, "rb") as f:
        x, z, w, d = struct.unpack(">4i", f.read(16))
        if not (0 < w <= 8192 and 0 < d <= 8192):
            raise ValueError("Invalid grid dimensions")
        # Align the sampling lattice to world coordinates, not each file's corner.
        return np.frombuffer(f.read(w*d*2), ">i2").reshape(d, w)[(-z)%STEP::STEP, (-x)%STEP::STEP]


def measure(windows, sea):
    count = dry = 0
    buckets = {grade: [] for grade in (0.25, 0.5)}
    for a in windows:
        count += 1
        dry += int((a != NODATA).sum())
        for axis in (a, a.T):
            # Five ground heights 16 blocks apart. Compare like inclines, not cliffs with plains.
            width = axis.shape[1] - 16
            if width <= 0:
                continue
            h = np.stack([axis[:, k:k+width] for k in (0, 4, 8, 12, 16)]).astype(float)
            good = (h.min(axis=0) >= sea+12) & (h[2] >= sea+30)
            net = h[-1]-h[0]
            rise = np.diff(h, axis=0)*np.sign(net)
            for grade in buckets:
                ok = good & (np.abs(net) >= grade*64) & (np.abs(net) < (grade+0.25)*64)
                if ok.any():
                    # Permit one block of rounding at a step. Backtracking measures actual Y lost.
                    buckets[grade].append(np.column_stack(((rise[:, ok].min(axis=0) >= -1),
                        np.maximum(0, -rise[:, ok]).sum(axis=0),
                        np.abs(h[2, ok]-(h[0, ok]+h[-1, ok])/2))))
    out = {"windows": count, "drySampledColumns": dry, "bands": {}}
    for grade, chunks in buckets.items():
        if not chunks:
            continue
        v = np.concatenate(chunks)
        out["bands"][str(grade)] = {"transects": len(v), "continuousPct": round(100*v[:, 0].mean(), 2),
            "backtrackP90": float(np.percentile(v[:, 1], 90)), "midChordOffsetP50": float(np.median(v[:, 2]))}
    return out


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("source", type=Path)
    p.add_argument("--save-folder", help="Exact archive-relative Java world folder; omit for Terra Vista ground grids")
    p.add_argument("--sea", type=int, default=62, help="Sea surface block Y (not first air)")
    args = p.parse_args()
    data = from_save(args.source, args.save_folder) if args.save_folder else [from_grid(args.source)]
    print(json.dumps(measure(data, args.sea), indent=2))

"""Compare matched, already saved FULL overworld chunks. Requires nbtlib and numpy; never writes saves."""
import argparse
import collections
import io
import json
import zlib
from pathlib import Path

import nbtlib
import numpy as np


def read_chunk(directory, x, z, optional=False):
    region = directory / f"r.{x // 32}.{z // 32}.mca"
    if optional and not region.exists():
        return None
    with region.open("rb") as stream:
        stream.seek(4 * (x % 32 + 32 * (z % 32)))
        offset = int.from_bytes(stream.read(3), "big") * 4096
        if not offset:
            if optional:
                return None
            raise ValueError(f"No saved chunk at {x},{z}")
        stream.seek(offset)
        length = int.from_bytes(stream.read(4), "big")
        kind = int.from_bytes(stream.read(1), "big")
        data = stream.read(length - 1)
        if kind in (1, 2):
            data = zlib.decompress(data, 31 if kind == 1 else 15)
        elif kind != 3:
            raise ValueError(f"Unsupported region compression {kind}")
        return nbtlib.File.parse(io.BytesIO(data))


def block_name(entry):
    if isinstance(entry, str):
        return str(entry)
    return str(entry["id"] if "id" in entry else entry[""] if "" in entry else entry["Name"])


def census(world, x, z, radius):
    overworld = world / "dimensions" / "minecraft" / "overworld"
    cx, cz = x // 16, z // 16
    # One extra chunk on each side so exposure of ore on a sample edge is counted correctly.
    halo = radius + 1
    size = 16 * (2 * halo + 1)
    ox, oz = (cx - halo) * 16, (cz - halo) * 16
    names = {"minecraft:air": 0}
    voxels = np.zeros((384, size, size), dtype=np.uint16)
    animals = collections.Counter()
    indices = np.arange(4096, dtype=np.uint64)
    for dz in range(-halo, halo + 1):
        for dx in range(-halo, halo + 1):
            xx, zz = cx + dx, cz + dz
            chunk = read_chunk(overworld / "region", xx, zz)
            if (str(chunk["Status"]), int(chunk["xPos"]), int(chunk["zPos"]), int(chunk["yPos"])) != (
                    "minecraft:full", xx, zz, -4):
                raise ValueError(f"Expected a full 26.3 Perfect World chunk at {xx},{zz}")
            for sec in chunk["sections"]:
                sy = (int(sec["Y"]) + 4) * 16
                states = sec["block_states"]
                palette = [block_name(b) for b in states["palette"]]
                lookup = np.array([names.setdefault(b, len(names)) for b in palette], dtype=np.uint16)
                area = voxels[sy:sy+16, (halo+dz)*16:(halo+dz+1)*16, (halo+dx)*16:(halo+dx+1)*16]
                if len(palette) == 1:
                    area[:] = lookup[0]
                else:
                    bits = max(4, (len(palette)-1).bit_length())
                    per_long = 64 // bits
                    longs = np.asarray(states["data"]).astype(np.uint64)
                    packed = longs[indices // per_long] >> ((indices % per_long) * bits)
                    area[:] = lookup[packed & ((1 << bits)-1)].reshape(16, 16, 16)
            if abs(dx) <= radius and abs(dz) <= radius:
                group = read_chunk(overworld / "entities", xx, zz, optional=True)
                for mob in group.get("Entities", ()) if group else ():
                    species = str(mob["id"]).removeprefix("minecraft:")
                    if species in ("cow", "pig", "chicken", "sheep", "rabbit", "cod", "salmon"):
                        animals[species] += 1

    def mask(predicate):
        lookup = np.zeros(len(names), dtype=bool)
        for name, value in names.items():
            lookup[value] = predicate(name)
        return lookup[voxels]

    center = (slice(None), slice(16, -16), slice(16, -16))
    air = mask(lambda b: b in {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"})
    adjacent = np.zeros_like(air)
    for axis in range(3):
        for step in (1, -1):
            shifted = np.roll(air, step, axis=axis)
            if axis == 0:
                shifted[0 if step == 1 else -1] = False
            adjacent |= shifted
    bands = {"below0": slice(0, 64), "0to63": slice(64, 128), "64up": slice(128, 384)}
    ores = {}
    for mineral in ("coal", "copper", "iron", "gold", "diamond", "redstone", "lapis", "emerald"):
        ore = mask(lambda b: b in (f"minecraft:{mineral}_ore", f"minecraft:deepslate_{mineral}_ore"))[center]
        ores[mineral] = {band: [int(ore[ys].sum()), int((ore[ys] & adjacent[center][ys]).sum())]
                         for band, ys in bands.items()}
    logs = mask(lambda b: b.endswith("_log"))
    rooted = mask(lambda b: b in {"minecraft:"+t for t in ("grass_block", "dirt", "rooted_dirt", "podzol",
                                                           "coarse_dirt", "mycelium", "mud", "snow_block")})
    stems = (logs & np.roll(logs, -1, 0) & np.roll(rooted, 1, 0))[center]
    stems[:124] = False  # exclude Y < 60
    _, zz, xx = stems.nonzero()
    nearest = float(np.hypot(xx+ox+16-x, zz+oz+16-z).min()) if len(xx) else None
    counts = collections.Counter()
    totals = np.bincount(voxels[center].ravel(), minlength=len(names))
    for name, i in names.items():
        if name in {"minecraft:"+t for t in ("clay", "sand", "gravel", "short_grass", "tall_grass", "sugar_cane",
                                              "wheat", "carrots", "potatoes", "sweet_berry_bush", "bush", "fern", "leaf_litter")}:
            counts[name.removeprefix("minecraft:")] = int(totals[i])
    return {"world": world.name, "fullChunks": (2*radius+1)**2, "oreBandsTotalAndAirExposed": ores,
            "rootedTrunkColumns": len(xx), "nearestRootedTrunkXZ": round(nearest, 1) if nearest is not None else None,
            "blockCounts": dict(sorted(counts.items())), "foodAnimalsAtSave": dict(sorted(animals.items()))}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("x", type=int)
    parser.add_argument("z", type=int)
    parser.add_argument("--radius-chunks", type=int, default=3, choices=range(1, 7))
    args = parser.parse_args()
    result = {"centerXZ": [args.x, args.z], "chunkRadius": args.radius_chunks}
    for key in ("baseline", "candidate"):
        result[key] = census(getattr(args, key), args.x, args.z, args.radius_chunks)
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()

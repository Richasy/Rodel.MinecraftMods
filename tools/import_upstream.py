"""Import the licensed FreeTerraForged numerical sources without rewriting algorithms."""

import argparse
import hashlib
import json
from pathlib import Path

PREFIX = "dev.richasy.terravista.upstream"
AREAS = (
    ("world", "worldgen", "cell"),
    ("world", "worldgen", "noise"),
    ("world", "worldgen", "densityfunction", "tile"),
    ("data", "worldgen", "preset", "settings"),
    ("world", "worldgen", "util"),
    ("concurrent",),
)
EXTRAS = (
    ("world", "worldgen", "GeneratorContext.java"),
    ("world", "worldgen", "WorldFilters.java"),
    ("world", "worldgen", "WorldErosion.java"),
    ("world", "worldgen", "ChunkFlowField.java"),
    ("data", "worldgen", "preset", "PresetClimateNoise.java"),
    ("data", "worldgen", "preset", "PresetTerrainTypeNoise.java"),
)
BIOME_ENUMS = ("BiomeParameter", "Continentalness", "Erosion", "Humidity", "Temperature", "Weirdness")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path, help="Upstream etcodehome/freeterraforged source directory")
    parser.add_argument("project", type=Path)
    parser.add_argument("--include", action="append", default=[], help="Additional source file or directory")
    args = parser.parse_args()
    destination = args.project / "src" / "main" / "java" / Path(*PREFIX.split("."))
    if destination.exists() and not args.include:
        raise SystemExit("Destination exists; refusing to overwrite an adapted port")
    files = set()
    if args.include:
        for entry in args.include:
            path = args.source / entry
            if path.is_dir():
                files.update(path.rglob("*.java"))
            elif path.is_file():
                files.add(path)
            else:
                raise SystemExit(f"Missing upstream input: {path}")
    else:
        for area in AREAS:
            files.update(args.source.joinpath(*area).rglob("*.java"))
        files.update(args.source.joinpath(*extra) for extra in EXTRAS)
        files.update(args.source / "world" / "worldgen" / "biome" / f"{name}.java" for name in BIOME_ENUMS)
    files = [file for file in sorted(files) if "SpawnFinderFix" not in file.name]
    output = args.project / "src" / "main" / "resources" / "terravista-upstream-sources.json"
    manifest = json.loads(output.read_text(encoding="utf-8")) if output.exists() else {
        "source": "FreeTerraForged 0.0.6006", "license": "MIT", "package": PREFIX, "files": []
    }
    if any((destination / file.relative_to(args.source)).exists() for file in files):
        raise SystemExit("An imported destination exists; refusing to overwrite adapted source")
    for file in files:
        original = file.read_bytes()
        relative = file.relative_to(args.source)
        text = original.decode("utf-8-sig").replace("etcodehome.freeterraforged", PREFIX)
        text = text.replace("BootstapContext", "BootstrapContext")
        text = text.replace("ResourceLocation", "Identifier")
        # The 26.3 dispatch contract consumes MapCodec directly.
        text = text.replace("mc -> mc.codec()", "mc -> mc")
        target = destination / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text, encoding="utf-8", newline="\n")
        manifest["files"].append({
            "upstream": str(relative),
            "sha256": hashlib.sha256(original).hexdigest(),
            "ported": str(target.relative_to(args.project)),
        })
    output.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Imported {len(files)} upstream source files with source hashes")


if __name__ == "__main__":
    main()

"""Add read-only provenance labels to the independent reference engine."""

import argparse
from pathlib import Path
import subprocess
import sys


parser = argparse.ArgumentParser()
parser.add_argument("source", type=Path)
parser.add_argument("project", type=Path)
args = parser.parse_args()
subprocess.run([sys.executable, str(args.project / "tools" / "prepare_reference_engine.py"),
                str(args.source), str(args.project)], check=True)
root = args.project / "build" / "reference" / "src" / "dev" / "richasy" / "terravista" / "reference"
catalogue = "dev.richasy.terravista.reference.ReferenceSceneCatalogue"
provider = root / "world" / "worldgen" / "cell" / "terrain" / "provider" / "TerrainProvider.java"
text = provider.read_text(encoding="utf-8")
anchor = "mixable = mixable.stream().filter"
if text.count(anchor) != 1:
    raise RuntimeError("Unexpected terrain-provider source")
text = text.replace(anchor, f"{catalogue}.labelMixable(mixable);\n        " + anchor)
anchor = "unmixable.add(new VolcanoPopulator(terrainSeed, config, levels, settings.volcano.weight));"
if text.count(anchor) != 1:
    raise RuntimeError("Unexpected unmixable terrain source")
text = text.replace(anchor, anchor + f"\n        {catalogue}.labelUnmixable(unmixable);")
provider.write_text(text, encoding="utf-8")
heightmap = root / "world" / "worldgen" / "cell" / "heightmap" / "Heightmap.java"
text = heightmap.read_text(encoding="utf-8")
anchor = "CellPopulator terrainRegionBorders = "
if text.count(anchor) != 1:
    raise RuntimeError("Unexpected heightmap source")
text = text.replace(anchor, f"{catalogue}.bind((RegionSelector) terrainRegions, mountainShape);\n        " + anchor)
heightmap.write_text(text, encoding="utf-8")
print("Added provenance-only labels; no terrain mathematics or production classes changed")

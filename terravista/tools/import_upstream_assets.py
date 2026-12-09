"""Copy the MIT-licensed upstream tree/mushroom templates without altering their NBT."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil


parser = argparse.ArgumentParser()
parser.add_argument("source", type=Path)
parser.add_argument("project", type=Path)
args = parser.parse_args()
source = args.source / "data" / "freeterraforged" / "structures"
destination = args.project / "src" / "main" / "resources" / "data" / "terravista" / "structures"
manifest = []
for template in sorted(source.rglob("*.nbt")):
    relative = template.relative_to(source)
    target = destination / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    if target.exists() and target.read_bytes() != template.read_bytes():
        raise RuntimeError(f"Refusing to overwrite a modified template: {target}")
    shutil.copyfile(template, target)
    manifest.append({"source": str(relative), "sha256": hashlib.sha256(template.read_bytes()).hexdigest()})
output = args.project / "src" / "main" / "resources" / "terravista-upstream-templates.json"
output.write_text(json.dumps({"license": "MIT", "templates": manifest}, indent=2) + "\n", encoding="utf-8")
print(f"Imported {len(manifest)} unchanged upstream templates")

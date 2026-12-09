"""Compile untouched upstream mathematics separately from the production package."""

import argparse
import hashlib
import json
from pathlib import Path


parser = argparse.ArgumentParser()
parser.add_argument("source", type=Path)
parser.add_argument("project", type=Path)
args = parser.parse_args()
ported_package = "dev.richasy.terravista.upstream"
reference_package = "dev.richasy.terravista.reference"
ported = args.project / "src" / "main" / "java" / Path(*ported_package.split("."))
destination = args.project / "build" / "reference" / "src" / Path(*reference_package.split("."))
manifest = json.loads((args.project / "src" / "main" / "resources" / "terravista-upstream-sources.json").read_text())
expected = {entry["upstream"]: entry["sha256"] for entry in manifest["files"]}
math_prefixes = (
    Path("world") / "worldgen" / "cell",
    Path("world") / "worldgen" / "noise",
    Path("world") / "worldgen" / "densityfunction" / "tile" / "generation",
)
math_files = {Path("world") / "worldgen" / "WorldFilters.java"}
hashes = []
for file in sorted(ported.rglob("*.java")):
    relative = file.relative_to(ported)
    original = args.source / relative
    numerical = relative in math_files or any(relative.is_relative_to(prefix) for prefix in math_prefixes)
    if numerical and original.exists():
        raw = original.read_bytes()
        digest = hashlib.sha256(raw).hexdigest()
        if expected.get(str(relative)) != digest:
            raise RuntimeError(f"Upstream source changed since import: {relative}")
        hashes.append((str(relative), digest))
        text = raw.decode("utf-8-sig").replace("etcodehome.freeterraforged", ported_package)
        text = text.replace("BootstapContext", "BootstrapContext").replace("ResourceLocation", "Identifier")
        text = text.replace("mc -> mc.codec()", "mc -> mc")
        text = text.replace("net.minecraft.resources.RegistryFileCodec", "net.minecraft.core.registries.codec.RegistryFileCodec")
        text = text.replace("RegistryFileCodec.create(FTFRegistries.NOISE, DIRECT_CODEC)", "RegistryFileCodec.create(FTFRegistries.NOISE, DIRECT_CODEC, true)")
        text = text.replace("new Holder.Direct<>(noise)", "Holder.direct(noise)")
    else:
        text = file.read_text(encoding="utf-8-sig")
    target = destination / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text.replace(ported_package, reference_package), encoding="utf-8", newline="\n")
receipt = args.project / "build" / "reference" / "source-hashes.json"
receipt.write_text(json.dumps(hashes, indent=2) + "\n", encoding="utf-8")
print(f"Prepared {len(hashes)} original mathematical sources with separate reference codecs and API/lifecycle glue")

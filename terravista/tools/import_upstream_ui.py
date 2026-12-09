"""Retain upstream translations and extract authored numeric editor bounds."""

import argparse
import json
from pathlib import Path
import re


parser = argparse.ArgumentParser()
parser.add_argument("source", type=Path)
parser.add_argument("project", type=Path)
args = parser.parse_args()
resources = args.project / "src" / "main" / "resources"
for locale in ("en_us", "zh_cn"):
    original = json.loads((args.source / "resources" / "assets" / "freeterraforged" / "lang" / f"{locale}.json").read_text(encoding="utf-8"))
    target = resources / "assets" / "terravista" / "lang" / f"{locale}.json"
    values = json.loads(target.read_text(encoding="utf-8"))
    for key, value in original.items():
        values[key.replace("freeterraforged.", "terravista.upstream.", 1)] = value.replace("FreeTerraForged", "Terra Vista")
    target.write_text(json.dumps(values, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

java = args.source / "java" / "etcodehome" / "freeterraforged"
translation_source = (java / "client" / "data" / "FTFTranslationKeys.java").read_text(encoding="utf-8")
keys = dict(re.findall(r'String\s+(\w+)\s*=\s*resolve\("([^"]+)"\)', translation_source))
number = r"(-?\d+(?:\.\d+)?(?:[Ee][+-]?\d+)?[FfDd]?)"
pattern = re.compile(
    r"create(?:Int|Float)Slider\(\s*([\w.]+)\s*,\s*" + number + r"\s*,\s*" + number
    + r"\s*,\s*FTFTranslationKeys\.(\w+)"
)
hints = []
for page in sorted((java / "client" / "gui" / "screen" / "presetconfig").glob("*.java")):
    for expression, minimum, maximum, key in pattern.findall(page.read_text(encoding="utf-8")):
        hints.append({
            "field": expression,
            "min": float(minimum.rstrip("fFdD")),
            "max": float(maximum.rstrip("fFdD")),
            "label": "terravista.upstream." + keys.get(key, key),
        })
(resources / "assets" / "terravista" / "parameter-hints.json").write_text(
    json.dumps(hints, indent=2) + "\n", encoding="utf-8")
print(f"Imported two upstream locales and {len(hints)} authored parameter bounds")

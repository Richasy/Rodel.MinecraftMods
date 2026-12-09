"""Apply mechanical Minecraft 26.3 API moves to newly imported upstream sources."""

from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1] / "src" / "main" / "java" / "dev" / "richasy" / "terravista" / "upstream"
COMPAT = "dev.richasy.terravista.worldgen.compat"
CONFIGS = ("FeatureConfiguration", "NoneFeatureConfiguration", "DiskConfiguration",
           "RandomFeatureConfiguration", "RandomPatchConfiguration", "SimpleBlockConfiguration")

for path in ROOT.rglob("*.java"):
    original = path.read_text(encoding="utf-8")
    value = original.replace("net.minecraft.world.level.levelgen.feature.FeaturePlaceContext", f"{COMPAT}.FeaturePlaceContext")
    value = value.replace("import net.minecraft.world.level.levelgen.feature.Feature;", f"import {COMPAT}.Feature;")
    for name in CONFIGS:
        value = value.replace(f"net.minecraft.world.level.levelgen.feature.configurations.{name}", f"{COMPAT}.{name}")
    value = value.replace("import net.minecraft.data.worldgen.features.FeatureUtils;", f"import {COMPAT}.FeatureUtils;")
    value = value.replace("net.minecraft.world.level.levelgen.feature.stateproviders.RuleBasedBlockStateProvider",
                          f"{COMPAT}.RuleBasedBlockStateProvider")
    value = value.replace("import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;\n", "")
    value = re.sub(r"ConfiguredFeature<\?,\s*\?>", "net.minecraft.world.level.levelgen.feature.Feature", value)
    value = value.replace("new ConfiguredFeature<>(feature, featureConfiguration)", "feature.configured(featureConfiguration)")
    value = value.replace("Registries.CONFIGURED_FEATURE", "Registries.FEATURE")
    value = re.sub(r"(?<!\w)BlockStateProvider\.simple\(", "BlockStateProvider.of(", value)
    value = value.replace("Blocks.GRASS,", "Blocks.SHORT_GRASS,")
    value = value.replace("SpreadingSnowyDirtBlock", "SpreadingSnowyBlock")
    value = value.replace(".registryOrThrow(", ".lookupOrThrow(")
    value = value.replace("getMinBuildHeight()", "getMinY()")
    value = value.replace(".getMaxBuildHeight() - 1", ".getMaxY()")
    value = value.replace(".location()", ".identifier()")
    value = re.sub(r"\bchunkPos\.([xz])\b(?!\s*\()", r"chunkPos.\1()", value)
    value = value.replace("new ChunkPos(placeContext.origin())", "ChunkPos.containing(placeContext.origin())")
    value = value.replace("new ChunkPos(origin)", "ChunkPos.containing(origin)")
    value = re.sub(r"(\.setBlockState\([^\n]*), false\)", r"\1, 0)", value)
    value = value.replace("net.minecraft.world.level.levelgen.DensityFunction;", "net.minecraft.world.level.levelgen.densityfunction.DensityFunction;")
    if value != original:
        path.write_text(value, encoding="utf-8", newline="\n")
        print(path.relative_to(ROOT))

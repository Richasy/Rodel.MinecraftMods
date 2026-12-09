# Rodel.MinecraftMods

Unified open-source Gradle monorepo for Rodel Minecraft mods targeting Minecraft 26.4 (Fabric) alongside the multi-version / multi-loader compatibility matrix for launcher companion mods.

## Modules

- `rodel-ui/` — Declarative RenderPearl (Vulkan & OpenGL) UI framework (`rodel_ui_runtime`), vanilla screen overhaul (`rodel_ui`), and 3D miniature world map (`rodel_worldmap`).
- `hearth-and-harvest/` — Culinary and farming mod (`hearthharvest`) for Minecraft 26.4 Fabric.
- `seemore/` — Pure-Vulkan GPU-driven distant voxel & LOD rendering engine (`seemore`).
- `terravista/` — Realistic world generation & preset cartography mod (`terravista`).
- `launcher-mods/` — Launcher companion mods (`rodel_ai`, `worldreroll`, `bettertools`) with MC 26.4 Fabric monorepo integration and verified historical Fabric / Quilt / Forge / NeoForge build matrix.

## External Catalog Entries

The generated `catalog.json` published on GitHub Releases also indexes official releases of:

- [Iris-Vulkan](https://github.com/Richasy/Iris-Vulkan) (with official [Sodium](https://github.com/CaffeineMC/sodium) runtime dependency)
- [Rodel.Material](https://github.com/Richasy/Rodel.Material) (32x + 128x LabPBR resource pack)
- [Fabric API](https://github.com/FabricMC/fabric-api)

## Commands

- Verify primary MC 26.4 Fabric workspace (Spotless, ArchUnit, unit tests, all 9 JARs):
  `./gradlew verifyAll`
- Build full release matrix and generate `build/release-dist/catalog.json`:
  `./scripts/build-release-matrix.ps1 -ReleaseTag v0.1.0` (Windows) or `./scripts/build-release-matrix.sh v0.1.0` (Linux/macOS)

# Rodel.MinecraftMods

Unified open-source Gradle monorepo for Rodel Minecraft mods targeting Minecraft 26.4 (Fabric) alongside the multi-version / multi-loader compatibility matrix for launcher companion mods.

## Modules

- `rodel-ui/` — Declarative RenderPearl (Vulkan & OpenGL) UI framework (`rodel_ui_runtime`), vanilla screen overhaul (`rodel_ui`), 3D miniature world map (`rodel_worldmap`), and in-game architectural build simulator (`rodel_buildsim`, currently internal).
- `hearth-and-harvest/` — Culinary and farming mod (`hearthharvest`) for Minecraft 26.4 Fabric.
- `seemore/` — Pure-Vulkan GPU-driven distant voxel & LOD rendering engine (`seemore`).
- `terravista/` — Realistic world generation & preset cartography (`terravista`) for Fabric 26.3 and 26.4. The 26.3 build uses the native preset editor without Rodel UI Runtime.
- `launcher-mods/` — Launcher companion mods (`rodel_ai`, `worldreroll`, `bettertools`) with MC 26.4 Fabric monorepo integration and verified historical Fabric / Quilt / Forge / NeoForge build matrix.

## External Catalog Entries

The generated `catalog.json` published on GitHub Releases also indexes official releases of:

- [Iris-Vulkan](https://github.com/Richasy/Iris-Vulkan) (with official [Sodium](https://github.com/CaffeineMC/sodium) runtime dependency)
- [Rodel.Material](https://github.com/Richasy/Rodel.Material) (32x + 128x LabPBR resource pack)
- [Fabric API](https://github.com/FabricMC/fabric-api)

## Commands

- Verify the primary MC 26.4 Fabric workspace and Terra Vista for MC 26.3:
  `./gradlew verifyAll`
- Build just the two Terra Vista JARs: `./gradlew :terravista:verifyModJar :terravista:mc263:verifyModJar`.
  The 26.3 target applies `terravista/mc263/26.3.patch` to a build copy of the shared sources and data, not to the checkout. Keep version-specific API, Mixin and worldgen changes in that patch and run `./gradlew :terravista:mc263:runGameTest` after updating it.
- Build full release matrix and generate `build/release-dist/catalog.json`:
  `./scripts/build-release-matrix.ps1 -ReleaseTag v0.1.0` (Windows) or `./scripts/build-release-matrix.sh v0.1.0` (Linux/macOS)

## Internal / Unfinished Entries

Any entry in `catalog/monorepo-entries.json` or `catalog/external-entries.json` can be marked with `"internal": true` while still under active development. Internal entries remain compiled and tested by `./gradlew verifyAll`, but are skipped by `stagePrimary264` and `generateCatalog` so neither their release archives/icons nor their `catalog.json` entries are emitted. Publishing an entry that depends on an internal entry fails catalog generation explicitly.

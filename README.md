# Hearth & Harvest

A clean-architecture, ground-up **Minecraft 26.3 / Fabric / Java 25** rewrite of [Farmer's Delight](https://github.com/vectorwing/FarmersDelight) with modular layered design, public add-on APIs, typed external configuration, native 26.3 data-pack systems, and full feature parity verified directly against the original MIT-licensed source code.

## Highlights

- **Target Runtime**: Minecraft `26.3` (unobfuscated), Fabric Loader `0.19.5`, Fabric API `0.162.0+26.3`, Java `25`.
- **Complete Content Parity**:
  - **131 blocks** and **184 items** spanning kitchen workstations (Stove, Cooking Pot, Skillet, Cutting Board, Bamboo & Wooden Baskets, 11 Wood/Nether Cabinets), soils and crops (Organic Compost, Rich Soil, Rich Soil Farmland, Brown & Red Mushroom Colonies, Cabbage, Onion, Budding/Vine Tomatoes with rope climbing, Rice & Rice Panicles, 7 Wild Crops, Sandy Shrub, 7 Storage Crates/Bags), building utilities (Climbable Rope with downward extension & bell ringing, Rope Fence & Rope Fence Gate, Safety Net, Straw & Rice Bales with campfire signal smoke, Tatami blocks/mats, Canvas Rug, all 17 Standing/Wall Canvas Signs & 17 Ceiling/Wall Hanging Canvas Signs repacked for 26.3 32×32 sign models), pies (Apple, Sweet Berry Cheesecake, Chocolate, sneak-placeable Vanilla Pumpkin Pie + slice), multi-serving feasts (Roast Chicken, Stuffed Pumpkin, Honey Glazed Ham, Shepherd's Pie, Rice Roll Medley, light-emitting Gleaming Salad), 5 Knives, Rotten Tomato projectile, Dog Food, Horse Feed, and 70+ foods and drinks.
  - **Data-Driven Recipes**: 28 Cooking Pot recipes, 93 Cutting Board recipes, custom `hearthharvest:food_serving` crafting recipe for serving directly from carried Cooking Pots, and full crafting/smelting/campfire/smoking sets.
  - **Native Minecraft 26.3 Systems**: `worldgen/feature` & `worldgen/placed_feature` wild crop generation across overworld biomes, data-driven `villager_trade` definitions (Farmer Level 1/2 + Wandering Trader), native `ContextIntProviders` compostable and cooking-fuel item components, `copy_components` meal preservation on broken Cooking Pots, and all 21 survival advancements in 26.3 schema.
  - **Gameplay Integrations & Mixins**: 14 vanilla structure chest loot injections, knife mob scavenging (raw/smoked ham, leather, feathers, rabbit hide, shulker shells, string), zombie/illager onion drops, dispenser cutting-board automation, dispenser rotten-tomato throwing, farmer villager AI targeting Rich Soil Farmland, rich-soil protection from tree conversion & trampling, Nourishment exhaustion suppression + eat-while-full, Comfort hunger-independent regeneration, vanilla soup effects, Melon Popsicle fire extinguishing, and handheld offhand Skillet frying.
- **Public Add-on Extension Points**: `HeatSourceRegistry`, `CulinaryEvents`, `SoilGrowthHook`, and `HearthTags` (see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)).
- **Typed External Config**: Automatically generated and validated at `config/hearthharvest-common.json`.
- **Bilingual Localization**: Full English (`en_us`) and Simplified Chinese (`zh_cn`) translations covering blocks, items, UI, subtitles, effects, and all 21 advancements.

## Building & Verification

Set `JAVA_HOME` to a JDK 25 installation before running Gradle:

```powershell
# Compile main & client sources and run offline domain + resource integrity tests
.\gradlew.bat test

# Run full Minecraft 26.3 client + integrated-server GameTest
.\gradlew.bat runClientGameTest

# Build release mod JAR (build/libs/hearthharvest-0.1.0+26.3.jar)
.\gradlew.bat jar
```

## License & Attribution

Licensed under the [MIT License](LICENSE). Textures, audio clips, and original Farmer's Delight gameplay design concepts are attributed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

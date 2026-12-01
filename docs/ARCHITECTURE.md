# Hearth & Harvest Architecture

## Layered Package Layout

```text
io.github.richasy.hearthharvest
├── api/                  # Stable public extension points for add-on mods
│   ├── HearthHarvestApi  # Mod ID constants & Identifier helper
│   ├── event/            # CulinaryEvents (MEAL_COOKED, ITEM_CUT, FEAST_SERVED)
│   ├── soil/             # SoilGrowthHook (custom crop growth multipliers on Rich Soil)
│   ├── tag/              # HearthTags (block & item TagKeys)
│   └── thermal/          # HeatLevel, HeatSourceResolver, HeatSourceRegistry
├── config/               # Typed HearthConfig record + JSON loader with clamping & recovery
├── core/                 # Pure, Minecraft-independent domain logic (unit-tested offline)
│   ├── ChanceMath        # Fortune-scaled chance calculation
│   ├── CompostCalculator # Organic Compost progression probability & comparator signals
│   ├── ShapelessMatcher  # Exact backtracking bipartite ingredient matcher
│   ├── ItemDelivery      # Safe inventory-or-drop delivery helper
│   └── RegistryHelper    # 26.3 ResourceKey-first block & item registration
├── content/
│   ├── registry/         # Domain-split catalogs: WorkstationBlocks, AgricultureBlocks,
│   │                     # CulinaryBlocks, BuildingBlocks, HearthBlocks, HearthItems, HearthCreativeTab
│   ├── workstation/      # Stove, CookingPot (+ CookingPotItem), Skillet, CuttingBoard, Cabinet, Basket
│   ├── agriculture/      # OrganicCompost, RichSoil, RichSoilFarmland, crops, wild flora, MushroomColony
│   ├── culinary/         # HearthFoods, ConsumableFoodItem, PieBlock, FeastBlock, GleamingSaladBlock, feeds
│   ├── building/         # Rope, RopeFence, RopeFenceGate, SafetyNet, Bales, Tatami, CanvasRug, Canvas Signs
│   ├── tool/             # KnifeItem, SkilletItem, RottenTomatoItem, RottenTomatoProjectile, HearthEntities
│   ├── effect/           # NourishmentEffect, ComfortEffect, HearthEffects
│   ├── recipe/           # CookingPotRecipe, CuttingBoardRecipe, FoodServingRecipe, HearthRecipes
│   ├── advancement/      # CuttingBoardTrigger, HearthAdvancements
│   └── sound/            # HearthSounds
├── integration/          # LootTableIntegration, WorldGenIntegration, FlammabilityIntegration,
│                         # VillagerInteractionIntegration, DispenserIntegration
├── mixin/                # 9 focused mixins targeting vanilla hooks
└── client/               # Split-environment client entrypoint, CookingPotScreen,
                          # 26.3 render-state BERs (Stove, CuttingBoard, Skillet, Signs)
```

## Public Add-on APIs

### 1. Custom Thermal Sources (`HeatSourceRegistry`)

Add-on mods can register custom dynamic heat sources or heat conductors without overriding tags:

```java
HeatSourceRegistry.registerResolver((level, pos, state) -> {
    if (state.is(MyBlocks.SOUL_BRAZIER) && state.getValue(LIT)) {
        return HeatLevel.SUPERHEATED;
    }
    return HeatLevel.COLD;
});
```

### 2. Culinary Lifecycle Events (`CulinaryEvents`)

- `CulinaryEvents.MEAL_COOKED`: fired when a Cooking Pot finishes a meal.
- `CulinaryEvents.ITEM_CUT`: fired after a Cutting Board recipe completes (player or Dispenser).
- `CulinaryEvents.FEAST_SERVED`: fired when a player scoops a serving from any `FeastBlock`.

### 3. Custom Soil Growth Modifiers (`SoilGrowthHook`)

Register custom growth-rate hooks for crops growing atop Rich Soil or Rich Soil Farmland via `SoilGrowthHook.register(...)`.

## Minecraft 26.3 Technical Adaptations

| Subsystem | Minecraft 26.3 Design Used |
| --- | --- |
| Item Models | Every item ships both `models/item/*.json` and `items/*.json` (`minecraft:model`). |
| Block Entity Renderers | Split `BlockEntityRenderState` extraction + `SubmitNodeCollector` submission using `PoseStack.rotateDegrees(Axis, float)`. |
| Canvas Signs (34 variants) | Repacked 64×32 entity textures into exact 32×32 UV layouts matching vanilla `template_sign_rot_0..3`, `template_wall_sign`, `template_hanging_sign_rot_0..3`, `template_attached_hanging_sign_rot_0..3`, and `template_wall_hanging_sign`, paired with `StandingSignRenderer` / `HangingSignRenderer` and `Item.Properties.signText()`. |
| Cooking Pot Preservation | `collectImplicitComponents` / `applyImplicitComponents` backed by `DataComponents.CONTAINER` (`ItemContainerContents`) and `minecraft:copy_components` block loot modifier. |
| Compostables & Fuels | Native `Item.Properties.compostable(ContextIntProviders.COMPOSTABLE_*)` and `cookingFuel(ContextIntProviders.COOKING_TIME_*)`. |
| Villager & Trader Trades | Data-driven `data/hearthharvest/villager_trade/*.json` referenced by `data/minecraft/tags/villager_trade/{farmer/level_1,farmer/level_2,wandering_trader/common}.json`. |
| Worldgen | Placed features in `worldgen/placed_feature/` referencing `worldgen/feature/` (`simple_block` with `to_place.id`), injected via Fabric `BiomeModifications`. |
| Advancements | All 21 survival advancements authored in 26.3 predicate syntax (`match_block`, `location_check`, `minecraft:entity_type`, `#minecraft:is_projectile`, custom `hearthharvest:use_cutting_board`). |

## Farmer's Delight Source Parity Matrix

| Category | Coverage |
| --- | --- |
| Workstations & Storage | Stove, Cooking Pot (+ carried meal bar & crafting serving), Skillet (placed + handheld offhand frying + Fire Aspect boost), Cutting Board (+ Dispenser automation), Bamboo & Wooden Baskets, all 11 Wood/Nether Cabinets |
| Agriculture & Soils | Organic Compost, Rich Soil (tree & mushroom growth boost), Rich Soil Farmland (untrampleable, Farmer villager AI target), Brown/Red Mushroom Colonies, Cabbage, Onion, Budding & Ropelogged Tomato Vines, Waterlogged Rice & Rice Panicles, 7 Wild Crops, Sandy Shrub, 7 Crates/Bags |
| Building & Signs | Rope (climb, extend, retract, ring bell), Rope Fence & Rope Fence Gate (custom sounds & fence separation), Safety Net (66% bounce), Straw & Rice Bales (campfire signal smoke), Tatami block/full/half mats, Canvas Rug, 17 Standing/Wall Canvas Signs, 17 Hanging Canvas Signs |
| Culinary & Combat | 4 Placeable Pies (including sneak-placed Vanilla Pumpkin Pie), 6 Multi-Serving Feasts (including light-emitting Gleaming Salad), 5 Knives (with scavenging loot), Rotten Tomato projectile (+ Dispenser), Melon Popsicle fire extinguish, Milk Bottle / Hot Cocoa / Apple Cider / Melon Juice, Vanilla Soup effects, Dog Food, Horse Feed, Nourishment & Comfort effects |
| Progression & World | 21 Survival Advancements, 8 Villager/Wandering Trader Trades, 14 Vanilla Structure Chest Loot Injections, 7 Overworld Wild Crop Biome Patches |

## Multi-Tier Verification

1. **Offline Unit & Resource Integrity Suite** (`.\gradlew.bat test`): validates pure domain math (`CompostCalculator`, `ChanceMath`, `ShapelessMatcher`, `HeatLevel`, `HearthConfig`) and exhaustively verifies all 131 blockstates, 184 item definitions, 131 loot tables, 200+ recipes, 21 advancements + bilingual keys, 8 villager trades, 7 worldgen features, and 15+ sound entries.
2. **Live Minecraft 26.3 Client + Server GameTest** (`.\gradlew.bat runClientGameTest`): boots Minecraft 26.3 with Indigo OpenGL rendering, exercises every workstation, GUI, mixin, advancement trigger, recipe, and crop mechanic, and captures rendered screenshots for visual inspection.
3. **Packaged-JAR Real Launcher Acceptance** (`src/nativetest/`): packages `hearthharvest-0.1.0+26.3.jar` + `fabric-api.jar` into a clean isolated instance via `rodel-mc.exe` in Simplified Chinese (`zh_cn`), verifies live mod loading, Chinese localization, mixins, and 3D rendering with zero mod warnings.

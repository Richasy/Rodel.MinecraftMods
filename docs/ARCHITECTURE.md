# Hearth & Harvest Architecture

## Layered Package Layout

```text
io.github.richasy.hearthharvest
├── api/                  # Stable public extension points for add-on mods
│   ├── HearthHarvestApi  # Mod ID constants & Identifier helper
│   ├── aquaculture/      # PondSubstrateKind, PondStatusSnapshot
│   ├── culinary/         # PlatingForm, ConsumeMotionStyle, CulinaryCategory, FoodSpecialEffect,
│   │                     # CulinaryFoodMetadata, CulinaryRegistry (declarative catalog + fallback)
│   ├── event/            # CulinaryEvents (MEAL_COOKED, ITEM_CUT, FEAST_SERVED,
│   │                     # FOOD_CONSUMED, FOOD_TASTED, WORKSTATION_INTERACTED)
│   ├── fishing/          # FishHabitat, FluidMedium, FishGrade, FishVariant, FishBehavior, FishFilletKind,
│   │                     # BlindBoxRarity, FishSpeciesDef, FishSpeciesCatalog, FishRecord, RodTackleSpec, FishingEvents
│   ├── soil/             # SoilGrowthHook (custom crop growth multipliers on Rich Soil)
│   ├── tag/              # HearthTags (block/item TagKeys + Conventional c: interop bridges)
│   ├── thermal/          # Bidirectional 5-tier ThermalTier/ThermalSample/ThermalRegistry
│   │                     # (+ backward-compatible HeatLevel / HeatSourceRegistry adapters)
│   └── workstation/      # ServingContainerContract, ServingContainerRegistry, WorkstationMotionState
├── config/               # Domain-grouped HearthConfig (8 nested records incl. BrewingConfig & FishingConfig)
│                         # + JsonObject loader with defaults, clamping, v0.1/v0.2 migration & recovery
├── core/                 # Pure, Minecraft-independent domain logic (unit-tested offline)
│   ├── AnglerJournalCalculator # Angler's Field Guide species/curio/home-bred milestone progression
│   ├── AquariumTopology  # Multi-block BFS aquarium bounds, capacity & luminous state calculation
│   ├── BackstabbingCalculator # Rear-hemisphere angle check & level-scaled knife backstab multiplier
│   ├── ChanceMath        # Fortune-scaled chance calculation
│   ├── CompostCalculator # Organic Compost progression probability & comparator signals
│   ├── ConsumeAnimationMath # Pure first-/third-person bite & drink pose curves
│   ├── CrabTrapCalculator # Submerged crab trap eligibility, timing & weighted coastal rolls
│   ├── FermentationCalculator # Keg 5-tier thermal windows, cheese aging & Tipsy math
│   ├── FishFilletCalculator # Grade-scaled fish filleting & roe bonus yield math
│   ├── FishingLootCalculator # Habitat/fluid/weather/bait weighted fish, length, grade & blind-box math
│   ├── FishPondCalculator # Ecology Pond basin scoring, thermal compatibility & breeding/roe yields
│   ├── FruitTreeCalculator # 3-stage fruit tree leaf maturation & Fortune shear harvest math
│   ├── HarvestCalculator # 3x3 scythe sweep offsets, straw chance & replant resolution
│   ├── IrrigationCalculator # 9x9 sprinkler hydration, water-supply & watering-can charge math
│   ├── RecipeGuideFilter # Recipe Book search tokenization, backtracking craftability & pagination
│   ├── ReelTensionCalculator # Interactive reeling sweet-spot physics, fish AI & treasure pip capture
│   ├── ShapelessMatcher  # Exact backtracking bipartite ingredient matcher
│   ├── SlotLockState     # Persistent input-slot lock bitmask & ghost filter contract
│   ├── TasteJournalCalculator # Milestone progression & permanent heart bonus math
│   ├── TeaBushCalculator # Perennial Tea Bush 3-variety maturity & Kettle steeping math
│   ├── ThermalCalculator # Unified 5-tier neighborhood sampling & cook-time math
│   ├── TrellisTopology   # Single-block Wooden Trellis auto-connection & canopy/light topology
│   ├── WorkstationInteractionMath # Stirring vortex, chop squash & skillet toss curves
│   ├── ItemDelivery      # Safe inventory-or-drop delivery helper
│   └── RegistryHelper    # 26.3 ResourceKey-first block & item registration
├── content/
│   ├── registry/         # Domain-split catalogs: WorkstationBlocks, AgricultureBlocks, FishingBlocks,
│   │                     # CulinaryBlocks, BuildingBlocks, HearthBlocks, HearthItems, HearthCreativeTab
│   ├── aquaculture/      # TackleBox, SunkenCrate (3 blind-box crates), PondCore + FishPondScanner,
│   │                     # AquacultureCage, AquariumTank, FishTrophyPlaque, CurioShelf
│   ├── fishing/          # BambooCopperRod, TackleAccessory, ChumBall, LiveFishBucket, WovenKeepnet,
│   │                     # PearlOyster, DriftBottle, SeasonalOrder, AnglerJournal, FishingSession/Shoal/Networking
│   ├── workstation/      # AbstractProcessingWorkstationBlockEntity, Stove (Overworld & Nether),
│   │                     # CookingPot, Keg, Kettle, CrabTrap, Skillet, CuttingBoard, Cabinet, Basket
│   ├── agriculture/      # OrganicCompost, RichSoil, CopperSprinkler (+ BE), WoodenTrellis, PlanterBox,
│   │                     # Scarecrow (+ BE), FruitTreeLeaves/Growers, Corn/Grape/Perennial bushes, TeaBush, crops, wild flora
│   ├── culinary/         # CulinaryMetadataCatalog, CulinaryConsumptionService, PlatedDishBlock (+ BE/Handler),
│   │                     # HearthComponents, FilledCopperCupItem, UnripeCheeseWheel, CheeseWheel,
│   │                     # TasteJournal, HearthFoods, ConsumableFoodItem, PieBlock, FeastBlock, feeds
│   ├── building/         # Rope, RopeFence, RopeFenceGate, SafetyNet, Bales, Tatami, CanvasRug, Canvas Signs
│   ├── tool/             # KnifeItem, HarvestScytheItem, CopperWateringCanItem, RightClickHarvestHandler,
│   │                     # BackstabbingEnchantment, SkilletItem, RottenTomato*, HearthEntities
│   ├── effect/           # NourishmentEffect, ComfortEffect, TipsyEffect, CaffeinatedEffect, HearthEffects
│   ├── recipe/           # CookingPot, CuttingBoard, Fermenting, Kettle, FoodServing, CopperCupPouring, KitchenRecipeSync
│   ├── worldgen/         # HearthStructure, HearthStructurePiece, HearthStructures (4 exploration builds)
│   ├── advancement/      # CuttingBoardTrigger, HearthAdvancements
│   └── sound/            # HearthSounds
├── integration/          # ChefVillagerIntegration, LootTableIntegration, WorldGenIntegration,
│                         # FlammabilityIntegration, VillagerInteractionIntegration, DispenserIntegration
├── mixin/                # 12 focused common mixins (incl. FishingHookMixin, ConsumableHooksMixin, BackstabbingDamageMixin & FarmlandSprinklerHydrationMixin)
└── client/               # Split-environment client entrypoint, 3 client-only consume animation mixins,
                          # FishingReelHudOverlay (crosshair tension gauge & blind-box reveal banner),
                          # CookingPot/Keg/Kettle/CrabTrap/TackleBox/PondCore/AquacultureCage screens,
                          # WorkstationRecipeGuidePanel & ClientRecipeBookCache, TasteJournalScreen, AnglerJournalScreen,
                          # FoodTooltipHandler, FishTooltipHandler, 14 26.3 BERs (incl. PondCore, AquacultureCage,
                          # AquariumTank, FishTrophyPlaque, CurioShelf, SunkenCrate)
```

## Core Architectural Abstractions (Phase 1 Foundation)

### 1. Bidirectional 5-Tier Thermal Model (`api/thermal/` + `ThermalCalculator`)

All cooking workstations, handheld skillets, and future cold-processing appliances resolve thermal state through a single 5-tier signed scale (`ThermalTier`: `FRIGID(-2)`, `CHILLY(-1)`, `AMBIENT(0)`, `WARM(1)`, `SCORCHING(2)`).

- `ThermalRegistry.sampleForAppliance(level, pos)` resolves direct beneath-block sources and conducted heat through `#hearthharvest:heat_conductors`, returning a structured `ThermalSample`.
- `ThermalRegistry.sampleNeighborhood(level, pos)` evaluates surrounding 3x3 thermal influences (supporting cold storage / chilling cells as well as hot-vs-cold cancellation).
- `ThermalRegistry.hasNearbyHeat(level, pos)` replaces ad-hoc scans in `SkilletItem` and respects `BlockStateProperties.LIT`.
- `ThermalCalculator.computeCookTicks(...)` centralizes speed multipliers across Stove, Cooking Pot, and Skillet.
- Legacy `HeatLevel` and `HeatSourceRegistry` remain binary-compatible adapters delegating directly into `ThermalRegistry`.

```java
ThermalRegistry.registerResolver((level, pos, state) -> {
    if (state.is(MyBlocks.SOUL_BRAZIER) && state.getValue(LIT)) {
        return ThermalTier.SCORCHING;
    }
    return ThermalTier.AMBIENT;
});
```

### 2. Generic Lockable Workstation & Container Contract (`api/workstation/` + `AbstractProcessingWorkstationBlockEntity`)

Processing workstations share a reusable base class and contracts instead of duplicating slot, sync, and container plumbing:

- `SlotLockState` stores a persistent bitmask + pinned item filter ID per input slot. Filters survive when a slot drains to empty so hoppers and automation continue routing only the pinned ingredient (or remain blocked when locked empty).
- `ServingContainerContract` and `ServingContainerRegistry` unify container matching, consumption, and reverse empty-container lookup across bowls, bottles, and future Phase 2 vessels (e.g., copper mugs, jars).
- `WorkstationMotionState` records lightweight server-timestamped action pulses (`startGameTime`, `durationTicks`, `actionId`) synced once via standard BE update packets, eliminating per-tick animation packets while driving smooth client BER curves.
- `CookingPotBlockEntity` extends `AbstractProcessingWorkstationBlockEntity`, and `CookingPotMenu` syncs 10 `ContainerData` ints (cook progress, thermal tier, lock mask, and 6 raw item filter IDs) with server-validated `clickMenuButton` actions.

### 3. Declarative Culinary Metadata & Unified Consumption Pipeline (`api/culinary/` + `CulinaryConsumptionService`)

`CulinaryMetadataCatalog` populates `CulinaryRegistry` once per item with `PlatingForm`, `ConsumeMotionStyle`, `CulinaryCategory`, optional declarative bonus status effects (replacing hardcoded vanilla-soup mixins), `FoodSpecialEffect`, and Taste Journal eligibility—with automatic component-based fallback inference for vanilla and third-party foods.

- `mixin/ConsumableHooksMixin` hooks `Consumable.canConsume` (full-hunger untasted tasting) and `Consumable.onConsume` (delegating into `CulinaryConsumptionService`).
- Direct table eating on `PlatedDishBlock` invokes the exact same `CulinaryConsumptionService.handleFoodConsumed(..., fromTable = true)` path so bonuses, special actions, Taste Journal progression, and events never diverge.
- `TasteJournalAttachment` persists per-player tasted dish history via Fabric Data Attachment API (`copyOnDeath`, `syncWith(..., targetOnly())`) and applies a permanent gentle `Attributes.MAX_HEALTH` modifier synchronized on join and respawn.

### 4. Culinary Lifecycle Events (`CulinaryEvents`) & Soil Growth Hooks (`SoilGrowthHook`)

- `CulinaryEvents.MEAL_COOKED`: fired when a Cooking Pot finishes a meal.
- `CulinaryEvents.ITEM_CUT`: fired after a Cutting Board recipe completes (player or Dispenser).
- `CulinaryEvents.FEAST_SERVED`: fired when a player scoops a serving from any `FeastBlock`.
- `CulinaryEvents.FOOD_CONSUMED`: fired whenever a player finishes eating/drinking (handheld or directly from a plated table dish).
- `CulinaryEvents.FOOD_TASTED`: fired when a player records a newly tasted dish in the Taste Journal (including milestone heart unlock flag).
- `CulinaryEvents.WORKSTATION_INTERACTED`: fired on active in-world workstation interactions (`POT_STIR`, `BOARD_CHOP`, `SKILLET_FLIP`).
- `SoilGrowthHook.register(...)`: registers custom growth-rate hooks for crops atop Rich Soil or Rich Soil Farmland.

### 5. Domain-Grouped External Configuration (`config/HearthConfig`)

`HearthConfig` organizes tuning knobs into eight nested records (`WorldConfig`, `FarmingConfig`, `CookingConfig`, `BrewingConfig`, `CulinaryConfig`, `TasteJournalConfig`, `FishingConfig`, `ClientVisualConfig`). `HearthConfigLoader` parses via `JsonObject` so missing fields always fall back to explicit defaults, clamps all numeric ranges, migrates older JSON schemas automatically, and recovers cleanly to `HearthConfig.DEFAULTS` on corrupt files.

## Minecraft 26.3 Technical Adaptations

| Subsystem | Minecraft 26.3 Design Used |
| --- | --- |
| Item Models | Every item ships both `models/item/*.json` and `items/*.json` (`minecraft:model`). |
| Block Entity Renderers | Split `BlockEntityRenderState` extraction + `SubmitNodeCollector` submission using `PoseStack.rotateDegrees(Axis, float)` across Stove, Cooking Pot, Cutting Board, Skillet, Plated Dish, and Canvas Signs. |
| Universal 3D Food Plating | Single `hearthharvest:plated_dish` block (`FACING`, `FORM`, `WATERLOGGED`) with 5 replaceable resource-pack vessel models (`bowl`, `plate`, `handheld`, `bottle`, `cup`) paired with `PlatedDishBlockEntityRenderer`. |
| Client Consume Animations | Dedicated client-only mixin config (`hearthharvest.client.mixins.json`) targeting `FirstPersonHandsAndItemsRenderer`, `HumanoidModel`, and `ItemInHandLayer` backed by pure `ConsumeAnimationMath`. |
| Taste Journal Persistence | Fabric Data Attachment (`hearthharvest:taste_journal`) with codec persistence, `copyOnDeath()`, and player-scoped sync, paired with permanent `Attributes.MAX_HEALTH` modifier management. |
| Canvas Signs (34 variants) | Repacked 64×32 entity textures into exact 32×32 UV layouts matching vanilla `template_sign_rot_0..3`, `template_wall_sign`, `template_hanging_sign_rot_0..3`, `template_attached_hanging_sign_rot_0..3`, and `template_wall_hanging_sign`, paired with `StandingSignRenderer` / `HangingSignRenderer` and `Item.Properties.signText()`. |
| Cooking Pot Preservation | `collectImplicitComponents` / `applyImplicitComponents` backed by `DataComponents.CONTAINER` (`ItemContainerContents`) and `minecraft:copy_components` block loot modifier. |
| Compostables & Fuels | Native `Item.Properties.compostable(ContextIntProviders.COMPOSTABLE_*)` and `cookingFuel(ContextIntProviders.COOKING_TIME_*)`. |
| Villager & Trader Trades | Data-driven `data/hearthharvest/villager_trade/*.json` referenced by `data/minecraft/tags/villager_trade/{farmer/level_1,farmer/level_2,wandering_trader/common}.json`. |
| Enchantments & Conventional Tags | Native data-driven `data/hearthharvest/enchantment/backstabbing.json` hooked via `BackstabbingDamageMixin` + `BackstabbingCalculator`, plus 40 Fabric Conventional Tags v2 (`data/c/tags/`) bridges exposed in `HearthTags.Conventional`. |
| Workstation Recipe Book | Native S2C/C2S networking (`KitchenRecipeSync`) pushing live `RecipeManager` entries on join/reload into `ClientRecipeBookCache`, rendered via reusable `WorkstationRecipeGuidePanel` with server-authoritative quick-fill across Cooking Pot, Keg, and Kettle. |
| Worldgen | Placed features in `worldgen/placed_feature/` referencing `worldgen/feature/` (`simple_block` with `to_place.id`), injected via Fabric `BiomeModifications`. |
| Advancements | All 30 survival advancements authored in 26.3 predicate syntax (`match_block`, `location_check`, `minecraft:entity_type`, `#minecraft:is_projectile`, custom `hearthharvest:use_cutting_board`). |

## Feature Matrix (Base Parity + Phase 1 Extensions)

| Category | Coverage |
| --- | --- |
| Workstations & Storage | Stove, Nether Stove, Cooking Pot (carried meal bar, crafting serving, built-in Recipe Book drawer + quick-fill, slot locking + ghost filters, 5-tier thermal HUD, in-world stirring + simmering BER), Fermentation Keg, Copper Kettle, Submerged Crab Trap, Skillet (placed + handheld offhand frying + Fire Aspect + in-world flip/toss double-sided sear), Cutting Board (multi-chop tactile feedback + blade strike BER + immediate Dispenser automation), Bamboo & Wooden Baskets, all 12 Wood/Nether Cabinets (incl. Pale Oak) |
| Dining, Plating & Progression | Universal 3D Table Plating (`PlatedDishBlock`, stack/pickup/direct sneak-eat across 5 vessel forms), First-/Third-person Eating & Drinking Animations, 《味蕾手账》 Taste Journal (craftable book, category/milestone screen, full-hunger untasted tasting, gentle permanent max-health rewards), Native Food Tooltips (effects, special actions, plating & journal status) |
| Agriculture & Soils | Organic Compost, Rich Soil (tree & mushroom growth boost), Rich Soil Farmland (untrampleable, Farmer villager AI target), Copper Sprinkler (9×9 hydration + growth pulse + animated BER), 16-charge Copper Watering Can, Wooden Trellis (160-state post/wall/cross/canopy for Grapes, Tomatoes & light-14 Glow Berries), Planter Box, Scarecrow (trample guard + growth aura), Lemon & Peach Fruit Trees (3-stage flowering/fruiting canopies), Brown/Red Mushroom Colonies, Cabbage, Onion, Budding & Ropelogged Tomato Vines, Waterlogged Rice & Rice Panicles, 2-high Corn, Grapes, Soybeans, Bell Peppers, Cucumbers, Garlic, Sweet Potatoes, Perennial Strawberry, Coffee & 5-Stage Tea Bushes, Cave Carrots, Chili Peppers, 19 Wild Crops + 2 Orchard Trees, Sandy Shrub, 17 Crates/Bags |
| Building & Signs | Rope (climb, extend, retract, ring bell), Rope Fence & Rope Fence Gate (custom sounds & fence separation), Safety Net (66% bounce), Straw & Rice Bales (campfire signal smoke), Tatami block/full/half mats, Canvas Rug, 17 Standing/Wall Canvas Signs, 17 Hanging Canvas Signs |
| Culinary & Combat | 6 Placeable Pies (including Strawberry Cream Pie, Sweet Potato Pie & sneak-placed Vanilla Pumpkin Pie), 7 Multi-Serving Feasts (including Orchard Harvest Feast & light-emitting Gleaming Salad), 5 Knives (with scavenging loot & native `Backstabbing` enchantment), 4-tier Harvest Scythes (Copper/Iron/Diamond/Netherite 3×3 harvest/replant & mowing), Rotten Tomato projectile (+ Dispenser), Melon Popsicle fire extinguish, 12 Cellar Wines/Ales/Pickles, 10 Kettle Teas/Coffees/Soy Milk, Vanilla Soup effects, Dog Food, Horse Feed, Nourishment, Comfort, Tipsy & Caffeinated effects |
| Progression & World | 30 Survival Advancements, 30 Villager/Chef/Wandering Trader Trades + 5 Chef `TradeSet` tiers, 14 Vanilla Structure + 3 Culinary Structure Chest Loot Injections, 21 Worldgen Features (19 Wild Flora Patches + Lemon & Peach Trees), 3 Overworld Culinary Structures |

## Phase 2 Extension Layer (`0.3.0+26.3`)

Every Phase 2 system plugs directly into Phase 1's abstractions with zero duplicated plumbing:

- **Fermentation Keg & Cheese Aging**: `KegBlockEntity` extends `AbstractProcessingWorkstationBlockEntity`, overrides `sampleThermal()` to call `ThermalRegistry.sampleNeighborhood(level, pos)`, and serves finished brews through `ServingContainerRegistry`. `UnripeCheeseWheelBlock` queries the same neighborhood thermal model to accelerate Flaxen (`CHILLY`) and Scarlet (`WARM`) aging before transforming into sliceable `CheeseWheelBlock`.
- **Tea Bush & Copper Kettle**: `KettleBlockEntity` extends `AbstractProcessingWorkstationBlockEntity` atop a 3-dose water reservoir, reusing `ThermalRegistry.sampleForAppliance` (including `Nether Stove` `SCORCHING` speedup) and `ServingContainerRegistry`.
- **Miner's Copper Cup**: `FilledCopperCupItem` stores the underlying soup ID in `HearthComponents.CUP_SOUP` (`DataComponentType<Identifier>`), registers a `ServingContainerContract` so Cooking Pots and crafting serve directly into cups, and delegates effects, tooltips, and Taste Journal tracking via `FilledCopperCupItem.resolveIdentityStack(...)`.
- **Tri-Dimensional Ecology, Chef Villager & Structures**: `StoveBlock` gains a zero-duplication `scorching` flag for `Nether Stove`, `CrabTrapBlock` adds waterlogged coastal harvesting with a 26.3 `CrabTrapBlockEntityRenderer`, `ChefVillagerIntegration` registers `hearthharvest:chef` POI + `VillagerProfession` backed by 5 data-driven `TradeSet` tiers, and `HearthStructures` registers 3 procedural overworld exploration structures.

## Phase 3 Overworld Homestead & Harvest Expansion (`0.4.0+26.3`)

Phase 3 deepens Overworld homestead agriculture, orchard cultivation, and pantry culinary breadth without bloating block IDs or breaking 26.3 architectural boundaries:

- **Harvest Scythes & Universal Right-Click Harvest**: `HarvestScytheItem` (Copper/Iron/Diamond/Netherite) pairs with `RightClickHarvestHandler` and pure `HarvestCalculator` to harvest & replant mature crops in a 3×3 sweep (and mow 3×3 grass/crops for high-yield Straw), while empty hand and vanilla hoes perform single-cell right-click harvest/replant.
- **Irrigation & Field Guardian Layer**: `CopperSprinklerBlock` + `CopperSprinklerBlockEntity` + `FarmlandSprinklerHydrationMixin` keep a configurable 9×9 farmstead hydrated and pulsed when water sits beneath/adjacent (with redstone override and animated 26.3 `CopperSprinklerBlockEntityRenderer`), complemented by 16-charge `CopperWateringCanItem` (`HearthComponents.WATER_CHARGES`), `PlanterBoxBlock` (registered in `#minecraft:supports_crops` and `#minecraft:supports_vegetation`), and 2-block `ScarecrowBlock` / `ScarecrowBlockEntity` (trample prevention + growth aura).
- **Single-Block Wooden Trellis & Fruit Orchards**: `WoodenTrellisBlock` uses `TrellisTopology` across 160 blockstates (`SHAPE` × `VINE` × `AGE` × `TRIMMED`) to auto-form posts, walls, crosses, and overhead canopies supporting Grapes, Tomatoes, and light-14 Glow Berries. `FruitTreeLeavesBlock` + `FruitTreeGrowers` power weighted 3-stage Lemon & Peach orchard trees (`cube_all` untinted leaves for vivid blossoms and ripe fruit + Shears Fortune harvesting).
- **Overworld Crops & Culinary Expansion**: Adds 9 Overworld crops/perennial bushes (2-high `Corn`, `Grapes`, `Soybean`, `Bell Pepper`, `Cucumber`, `Garlic`, `Sweet Potato`, perennial `Strawberry Bush`, and revitalized plantable `Coffee Beans` → `Coffee Bush`), 10 new Crates/Bags, 13 Cooking Pot dishes (`Tofu`, `Mapo Tofu`, `Teriyaki Tofu Rice`, `Miso Tofu Soup`, `Corn Chowder`, `Peach Braised Chicken`, etc.), 4 Keg recipes (`Red/White/Peach Wine`, `Pickled Cucumber`), 4 Kettle recipes (`Honey Lemon Tea`, `Peach Oolong Tea`, `Strawberry Fruit Tea`, `Warm Soy Milk`), 2 new Placeable Pies, and `Orchard Harvest Feast`.

## Phase 4 Fishing, Aquaculture & Blind-Box Expansion (`0.5.0+26.3`)

Phase 4 applies a "negentropy" design—replacing redundant item/block proliferation with modular components, reusable thermal & cutting-board mechanics, and high-tactility in-world rituals:

- **Single Modular Rod & Tackle Box**: One `BambooCopperRodItem` stores its equipped Hook Core, Bobber, and Bait in `HearthComponents.ROD_TACKLE` (`RodTackleSpec`), customized in the `TackleBoxBlock` / `TackleBoxMenu` with atomic dock/undock transfer (zero duplication) and automatic bait refills via `TackleAutoBaitHelper`.
- **Interactive Reeling, Chum Shoals & Multi-Medium Angling**: `FishingHookMixin` + `FishingSessionManager` + `FishingReelHudOverlay` deliver a non-blocking crosshair sweet-spot tension gauge (with golden treasure pip and `relaxedFishingMode` accessibility option), live `FishingShoalManager` fish schools triggered by `ChumBallItem`, and multi-medium fishing across Overworld water, Nether lava, and End void.
- **22 Fish Species, Components & Tactile Blind-Boxes**: `FishSpeciesCatalog` registers 18 new + 4 vanilla fish backed by `FISH_GRADE`, `FISH_RECORD`, and `KEEPNET_FISH` data components. `PearlOysterItem` shucks directly on the `CuttingBoardBlockEntity` (4 pearl tiers), `DriftBottleItem` unlocks Angler's Field Guide clues and `SeasonalOrderItem` bounties, and `SunkenCrateBlock` (`sunken_crate`, `magma_lockbox`, `void_coffer`) performs a 24-tick in-world physical unboxing ritual with animated lid-lift BER, particle bursts, item fountain, and rarity toast banner.
- **Private Ecology Ponds, Aquaculture Cages & Connected Display**: `PondCoreBlockEntity` + `FishPondScanner` + `FishPondCalculator` reuse `ThermalRegistry`'s 5-tier model to evaluate Water, Blue-Ice Cold, Nether Lava, and End Void ponds for breeding, roe harvests, and Home-Bred journal stamps; `AquacultureCageBlockEntity` enables passive submerged fish farming; `AquariumTankBlock` + `AquariumTopology` form seamless multi-block tanks (up to 45 cells, light-12 luminous glow); `FishTrophyPlaqueBlock` and `CurioShelfBlock` provide zero-GUI display with gilded frames and comparator output; and `ANGLER_WHARF` adds a 4th overworld exploration structure.
- **Seafood Culinary Closure**: Grade-aware filleting on the Cutting Board yields 5 universal cuts (`white_fish_fillet`, `fatty_fish_fillet`, `eel_cut`, `magma_fish_cut`, `void_fish_fillet`) plus `fish_roe` / `golden_roe`, driving 15 new seafood dishes, Aged Caviar, Glacial Berry Fizz, Void Jelly Parfait, `Golden Roe Quiche`, and the multi-serving `Harbor Seafood Platter`.

## Multi-Tier Verification

1. **Offline Unit & Resource Integrity Suite** (`.\gradlew.bat test`): validates all 24 pure domain calculators (`CompostCalculator`, `ChanceMath`, `ShapelessMatcher`, `ThermalCalculator`, `HeatLevel`, `SlotLockState`, `WorkstationInteractionMath`, `ConsumeAnimationMath`, `TasteJournalCalculator`, `FermentationCalculator`, `CrabTrapCalculator`, `TeaBushCalculator`, `BackstabbingCalculator`, `RecipeGuideFilter`, `HarvestCalculator`, `IrrigationCalculator`, `TrellisTopology`, `FruitTreeCalculator`, `FishingLootCalculator`, `ReelTensionCalculator`, `FishFilletCalculator`, `FishPondCalculator`, `AquariumTopology`, `AnglerJournalCalculator`, `HearthConfig`) and exhaustively verifies all 199 blockstates, 434 item definitions, 199 block + 4 chest loot tables, 534 recipes, 22 fish species JSONs, 40 advancements, `backstabbing` enchantment & vanilla tags, 60+ Fabric `c:` conventional tags, all 919 bilingual localization keys, 34 villager trades & 5 Chef trade sets, 21 worldgen features, 4 structures + 1 structure set, Chef profession textures, MobEffect icons, synced brand icon, and 15+ sound entries.
2. **Live Minecraft 26.3 Client + Server GameTest** (`.\gradlew.bat runClientGameTest`): boots Minecraft 26.3 with Indigo OpenGL rendering, exercises every Phase 1–4 system—including Tackle Box zero-duplication rod customization, Chum Shoals, interactive catch & Woven Keepnet, Cutting Board Pearl Oyster shucking & Trophy fish filleting, Drift Bottle clues, 24-tick physical Sunken Crate unboxing ritual, Blue-Ice Cold Pond & Nether Lava Pond thermal ecology, Submerged Aquaculture Cage, 3×2 connected luminous Aquarium, Gilded Fish Trophy Plaque, Curio Display Shelf, Phase 4 Cooking Pot / Keg / Kettle recipe sync, and all earlier workstations/orchards/structures/villagers—capturing rendered screenshots (`hearthharvest-v05-fishery`, `hearthharvest-v05-gallery`, etc.) with zero mod warnings.
3. **Packaged-JAR Real Launcher Acceptance** (`src/nativetest/`): packages `hearthharvest-0.5.0+26.3.jar` + `fabric-api.jar` into an isolated Minecraft 26.3 Fabric 0.19.5 launcher instance in Simplified Chinese (`zh_cn`), verifying live mod loading (199 blocks / 434 items / 40 advancements / 34 trades), Chinese localization, workstations, fishing & aquaculture blocks, and 3D + Chinese GUI rendering with zero mod warnings.

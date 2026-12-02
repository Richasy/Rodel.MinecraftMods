package io.github.richasy.hearthharvest.config;

/**
 * Immutable, domain-grouped runtime configuration snapshot governing Hearth & Harvest gameplay,
 * workstations, culinary features, Taste Journal progression, and client visuals.
 */
public record HearthConfig(
    WorldConfig world,
    FarmingConfig farming,
    CookingConfig cooking,
    BrewingConfig brewing,
    CulinaryConfig culinary,
    TasteJournalConfig tasteJournal,
    ClientVisualConfig visuals,
    FishingConfig fishing
) {
    /**
     * Interactive fishing tension, dynamic shoals, blind-box rituals, and private fishery tuning.
     * {@code reelMode} accepts {@code "interactive"}, {@code "relaxed"}, or {@code "vanilla"}.
     */
    public record FishingConfig(
        String reelMode,
        boolean enableWaterShoals,
        float shoalSpawnChance,
        float rareVariantBaseChance,
        float treasureBubbleChance,
        int pondScanMaxBlocks,
        int pondCycleTicks,
        int aquariumMaxVisualFish,
        boolean enableCrateUnboxingRitual
    ) {
        public static final FishingConfig DEFAULTS = new FishingConfig(
            "interactive",
            true,
            0.35F,
            0.06F,
            0.22F,
            128,
            1200,
            12,
            true
        );

        public FishingConfig validated() {
            String mode = sanitizeReelMode(reelMode);
            return new FishingConfig(
                mode,
                enableWaterShoals,
                clamp01(shoalSpawnChance, DEFAULTS.shoalSpawnChance),
                clamp(rareVariantBaseChance, 0.0F, 0.5F, DEFAULTS.rareVariantBaseChance),
                clamp01(treasureBubbleChance, DEFAULTS.treasureBubbleChance),
                clampInt(pondScanMaxBlocks, 16, 256),
                clampInt(pondCycleTicks, 100, 24000),
                clampInt(aquariumMaxVisualFish, 2, 24),
                enableCrateUnboxingRitual
            );
        }

        private static String sanitizeReelMode(String value) {
            if (value == null) {
                return DEFAULTS.reelMode;
            }
            String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
            return switch (normalized) {
                case "interactive", "relaxed", "vanilla" -> normalized;
                default -> DEFAULTS.reelMode;
            };
        }
    }
    /** World generation, villager economy, and loot integration toggles. */
    public record WorldConfig(
        boolean enableWildCropWorldGen,
        boolean enableFarmerVillagerTrades,
        boolean enableChestLootInjection,
        boolean enableKnifeStrawDrops,
        boolean enableKnifeMobDrops,
        boolean enableCulinaryStructures,
        boolean enableChefVillager,
        int crabTrapBaseCatchTicks
    ) {
        public static final WorldConfig DEFAULTS = new WorldConfig(true, true, true, true, true, true, true, 600);

        public WorldConfig validated() {
            return new WorldConfig(
                enableWildCropWorldGen,
                enableFarmerVillagerTrades,
                enableChestLootInjection,
                enableKnifeStrawDrops,
                enableKnifeMobDrops,
                enableCulinaryStructures,
                enableChefVillager,
                clampInt(crabTrapBaseCatchTicks, 60, 12000)
            );
        }
    }

    /** Soil fertility, organic compost maturation, right-click harvest, irrigation, and scarecrow aura tuning. */
    public record FarmingConfig(
        float richSoilBonusGrowthChance,
        float richSoilFarmlandBonusGrowthChance,
        float organicCompostBaseChance,
        boolean enableRightClickHarvest,
        int sprinklerRadius,
        int sprinklerGrowthIntervalTicks,
        float sprinklerGrowthChance,
        int scarecrowRadius,
        float scarecrowGrowthChance,
        float wateringCanGrowthChance
    ) {
        public static final FarmingConfig DEFAULTS = new FarmingConfig(
            0.20F,
            0.25F,
            0.05F,
            true,
            4,
            60,
            0.25F,
            6,
            0.25F,
            0.30F
        );

        public FarmingConfig validated() {
            return new FarmingConfig(
                clamp01(richSoilBonusGrowthChance, DEFAULTS.richSoilBonusGrowthChance),
                clamp01(richSoilFarmlandBonusGrowthChance, DEFAULTS.richSoilFarmlandBonusGrowthChance),
                clamp01(organicCompostBaseChance, DEFAULTS.organicCompostBaseChance),
                enableRightClickHarvest,
                clampInt(sprinklerRadius, 1, 8),
                clampInt(sprinklerGrowthIntervalTicks, 20, 600),
                clamp01(sprinklerGrowthChance, DEFAULTS.sprinklerGrowthChance),
                clampInt(scarecrowRadius, 2, 12),
                clamp01(scarecrowGrowthChance, DEFAULTS.scarecrowGrowthChance),
                clamp01(wateringCanGrowthChance, DEFAULTS.wateringCanGrowthChance)
            );
        }
    }

    /** Workstation speed, hands-on cooking interactions, dispenser automation, and slot locking. */
    public record CookingConfig(
        float cookingSpeedMultiplier,
        boolean enableDispenserCuttingBoard,
        boolean enableInWorldWorkstationInteractions,
        int cuttingBoardChopsRequired,
        float potStirProgressBoostRatio,
        int potStirCooldownTicks,
        float skilletFlipSpeedBonusMultiplier,
        boolean enableWorkstationSlotLocking
    ) {
        public static final CookingConfig DEFAULTS = new CookingConfig(
            1.0F,
            true,
            true,
            2,
            0.15F,
            10,
            1.35F,
            true
        );

        public CookingConfig validated() {
            return new CookingConfig(
                clamp(cookingSpeedMultiplier, 0.1F, 10.0F, DEFAULTS.cookingSpeedMultiplier),
                enableDispenserCuttingBoard,
                enableInWorldWorkstationInteractions,
                clampInt(cuttingBoardChopsRequired, 1, 5),
                clamp(potStirProgressBoostRatio, 0.0F, 0.5F, DEFAULTS.potStirProgressBoostRatio),
                clampInt(potStirCooldownTicks, 2, 100),
                clamp(skilletFlipSpeedBonusMultiplier, 1.0F, 3.0F, DEFAULTS.skilletFlipSpeedBonusMultiplier),
                enableWorkstationSlotLocking
            );
        }
    }

    /** Fermentation Keg, cheese aging, Kettle tea steeping, Tipsy potency, and Copper Cup pouring settings. */
    public record BrewingConfig(
        float kegFermentSpeedMultiplier,
        float cheeseAgingChance,
        boolean enableTipsyEffect,
        float kettleBrewSpeedMultiplier,
        boolean enableCopperCupPouring
    ) {
        public static final BrewingConfig DEFAULTS = new BrewingConfig(1.0F, 0.08F, true, 1.0F, true);

        public BrewingConfig validated() {
            return new BrewingConfig(
                clamp(kegFermentSpeedMultiplier, 0.1F, 10.0F, DEFAULTS.kegFermentSpeedMultiplier),
                clamp01(cheeseAgingChance, DEFAULTS.cheeseAgingChance),
                enableTipsyEffect,
                clamp(kettleBrewSpeedMultiplier, 0.1F, 10.0F, DEFAULTS.kettleBrewSpeedMultiplier),
                enableCopperCupPouring
            );
        }
    }

    /** Culinary behaviors including vanilla soup buffs, sneak-placed pies, and 3D table plating. */
    public record CulinaryConfig(
        boolean enableVanillaSoupEffects,
        boolean enablePumpkinPieSneakPlace,
        boolean enableFoodTablePlating,
        boolean enableDirectEatFromTable
    ) {
        public static final CulinaryConfig DEFAULTS = new CulinaryConfig(true, true, true, true);

        public CulinaryConfig validated() {
            return this;
        }
    }

    /** Taste Journal culinary variety tracking and gentle permanent health milestone rewards. */
    public record TasteJournalConfig(
        boolean enabled,
        boolean allowEatUntastedWhenFull,
        int dishesPerBonusHeart,
        int maxBonusHearts,
        boolean announceNewDishes
    ) {
        public static final TasteJournalConfig DEFAULTS = new TasteJournalConfig(true, true, 5, 5, true);

        public TasteJournalConfig validated() {
            return new TasteJournalConfig(
                enabled,
                allowEatUntastedWhenFull,
                clampInt(dishesPerBonusHeart, 1, 50),
                clampInt(maxBonusHearts, 0, 20),
                announceNewDishes
            );
        }
    }

    /** Client-side tooltip enrichment and first/third-person consumption motion controls. */
    public record ClientVisualConfig(
        boolean enableFoodEffectTooltips,
        boolean enableEatingAnimations,
        float eatingAnimationIntensity
    ) {
        public static final ClientVisualConfig DEFAULTS = new ClientVisualConfig(true, true, 1.0F);

        public ClientVisualConfig validated() {
            return new ClientVisualConfig(
                enableFoodEffectTooltips,
                enableEatingAnimations,
                clamp(eatingAnimationIntensity, 0.0F, 2.0F, DEFAULTS.eatingAnimationIntensity)
            );
        }
    }

    /** Default balanced configuration for Hearth & Harvest. */
    public static final HearthConfig DEFAULTS = new HearthConfig(
        WorldConfig.DEFAULTS,
        FarmingConfig.DEFAULTS,
        CookingConfig.DEFAULTS,
        BrewingConfig.DEFAULTS,
        CulinaryConfig.DEFAULTS,
        TasteJournalConfig.DEFAULTS,
        ClientVisualConfig.DEFAULTS,
        FishingConfig.DEFAULTS
    );

    /** Returns a sanitized copy filling null sections and clamping all numeric values into safe bounds. */
    public HearthConfig validated() {
        return new HearthConfig(
            (world == null ? WorldConfig.DEFAULTS : world).validated(),
            (farming == null ? FarmingConfig.DEFAULTS : farming).validated(),
            (cooking == null ? CookingConfig.DEFAULTS : cooking).validated(),
            (brewing == null ? BrewingConfig.DEFAULTS : brewing).validated(),
            (culinary == null ? CulinaryConfig.DEFAULTS : culinary).validated(),
            (tasteJournal == null ? TasteJournalConfig.DEFAULTS : tasteJournal).validated(),
            (visuals == null ? ClientVisualConfig.DEFAULTS : visuals).validated(),
            (fishing == null ? FishingConfig.DEFAULTS : fishing).validated()
        );
    }

    /** Returns a copy with updated world section. */
    public HearthConfig withWorld(WorldConfig next) {
        return new HearthConfig(next, farming, cooking, brewing, culinary, tasteJournal, visuals, fishing).validated();
    }

    /** Returns a copy with updated farming section. */
    public HearthConfig withFarming(FarmingConfig next) {
        return new HearthConfig(world, next, cooking, brewing, culinary, tasteJournal, visuals, fishing).validated();
    }

    /** Returns a copy with updated cooking section. */
    public HearthConfig withCooking(CookingConfig next) {
        return new HearthConfig(world, farming, next, brewing, culinary, tasteJournal, visuals, fishing).validated();
    }

    /** Returns a copy with updated brewing section. */
    public HearthConfig withBrewing(BrewingConfig next) {
        return new HearthConfig(world, farming, cooking, next, culinary, tasteJournal, visuals, fishing).validated();
    }

    /** Returns a copy with updated culinary section. */
    public HearthConfig withCulinary(CulinaryConfig next) {
        return new HearthConfig(world, farming, cooking, brewing, next, tasteJournal, visuals, fishing).validated();
    }

    /** Returns a copy with updated Taste Journal section. */
    public HearthConfig withTasteJournal(TasteJournalConfig next) {
        return new HearthConfig(world, farming, cooking, brewing, culinary, next, visuals, fishing).validated();
    }

    /** Returns a copy with updated client visuals section. */
    public HearthConfig withVisuals(ClientVisualConfig next) {
        return new HearthConfig(world, farming, cooking, brewing, culinary, tasteJournal, next, fishing).validated();
    }

    /** Returns a copy with updated fishing and private fishery section. */
    public HearthConfig withFishing(FishingConfig next) {
        return new HearthConfig(world, farming, cooking, brewing, culinary, tasteJournal, visuals, next).validated();
    }

    /** Returns a copy overriding cooking speed multiplier while preserving all other settings. */
    public HearthConfig withCookingSpeedMultiplier(float multiplier) {
        CookingConfig c = cooking == null ? CookingConfig.DEFAULTS : cooking;
        return withCooking(new CookingConfig(
            multiplier,
            c.enableDispenserCuttingBoard(),
            c.enableInWorldWorkstationInteractions(),
            c.cuttingBoardChopsRequired(),
            c.potStirProgressBoostRatio(),
            c.potStirCooldownTicks(),
            c.skilletFlipSpeedBonusMultiplier(),
            c.enableWorkstationSlotLocking()
        ));
    }

    private static float clamp01(float value, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return fallback;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static float clamp(float value, float min, float max, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}

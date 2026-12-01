package io.github.richasy.hearthharvest.config;

/**
 * Immutable runtime configuration snapshot governing Hearth & Harvest gameplay tuning.
 */
public record HearthConfig(
    boolean enableKnifeStrawDrops,
    boolean enableKnifeMobDrops,
    boolean enableWildCropWorldGen,
    boolean enableFarmerVillagerTrades,
    boolean enableVanillaSoupEffects,
    boolean enableDispenserCuttingBoard,
    boolean enablePumpkinPieSneakPlace,
    boolean enableChestLootInjection,
    float richSoilBonusGrowthChance,
    float richSoilFarmlandBonusGrowthChance,
    float organicCompostBaseChance,
    float cookingSpeedMultiplier
) {
    /** Default balanced configuration matching classic Farmer's Delight gameplay. */
    public static final HearthConfig DEFAULTS = new HearthConfig(
        true,
        true,
        true,
        true,
        true,
        true,
        true,
        true,
        0.20F,
        0.25F,
        0.05F,
        1.0F
    );

    /** Convenience constructor preserving prior 8-argument call sites with parity defaults enabled. */
    public HearthConfig(
        boolean enableKnifeStrawDrops,
        boolean enableKnifeMobDrops,
        boolean enableWildCropWorldGen,
        boolean enableFarmerVillagerTrades,
        float richSoilBonusGrowthChance,
        float richSoilFarmlandBonusGrowthChance,
        float organicCompostBaseChance,
        float cookingSpeedMultiplier
    ) {
        this(
            enableKnifeStrawDrops,
            enableKnifeMobDrops,
            enableWildCropWorldGen,
            enableFarmerVillagerTrades,
            true,
            true,
            true,
            true,
            richSoilBonusGrowthChance,
            richSoilFarmlandBonusGrowthChance,
            organicCompostBaseChance,
            cookingSpeedMultiplier
        );
    }

    /** Returns a sanitized copy clamping numeric multipliers and probabilities into safe bounds. */
    public HearthConfig validated() {
        return new HearthConfig(
            enableKnifeStrawDrops,
            enableKnifeMobDrops,
            enableWildCropWorldGen,
            enableFarmerVillagerTrades,
            enableVanillaSoupEffects,
            enableDispenserCuttingBoard,
            enablePumpkinPieSneakPlace,
            enableChestLootInjection,
            clamp01(richSoilBonusGrowthChance),
            clamp01(richSoilFarmlandBonusGrowthChance),
            clamp01(organicCompostBaseChance),
            Math.max(0.1F, Math.min(10.0F, cookingSpeedMultiplier))
        );
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}

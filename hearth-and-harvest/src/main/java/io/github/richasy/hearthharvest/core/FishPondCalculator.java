package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.aquaculture.PondStatusSnapshot;
import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

/**
 * Pure Ecology Pond evaluation, cycle-timing, breeding, roe, surplus-fish, and morning
 * blind-box gift math.
 */
public final class FishPondCalculator {
    private static final int MIN_CYCLE_TICKS = 60;

    /** Feed quality tiers influencing pond cycle speed, breeding odds, and morning surprise gifts. */
    public enum FeedTier {
        NONE(0, 1.0F, 0.0F),
        GRAIN(1, 0.78F, 0.05F),
        SHRIMP(2, 0.58F, 0.14F),
        MYSTIC(3, 0.45F, 0.25F);

        private final int tier;
        private final float cycleMultiplier;
        private final float bonusChance;

        FeedTier(int tier, float cycleMultiplier, float bonusChance) {
            this.tier = tier;
            this.cycleMultiplier = cycleMultiplier;
            this.bonusChance = bonusChance;
        }

        public int tier() {
            return tier;
        }

        public float cycleMultiplier() {
            return cycleMultiplier;
        }

        public float bonusChance() {
            return bonusChance;
        }

        /** Maps an item ID into its corresponding pond {@link FeedTier}. */
        public static FeedTier fromItemId(String itemId) {
            if (itemId == null || itemId.isBlank()) {
                return NONE;
            }
            String id = itemId.trim();
            if ("hearthharvest:mystic_fish_feed".equals(id)
                || "hearthharvest:chorus_void_bait".equals(id)
                || "hearthharvest:spicy_lava_bait".equals(id)) {
                return MYSTIC;
            }
            if ("hearthharvest:shrimp_fish_feed".equals(id)
                || "hearthharvest:shrimp_bait".equals(id)
                || "hearthharvest:shrimp".equals(id)) {
                return SHRIMP;
            }
            if ("hearthharvest:grain_fish_feed".equals(id)
                || "hearthharvest:grain_bait".equals(id)
                || "hearthharvest:garden_worm".equals(id)
                || "minecraft:wheat".equals(id)
                || "minecraft:wheat_seeds".equals(id)) {
                return GRAIN;
            }
            return NONE;
        }
    }

    /** Deterministic output of a single Ecology Pond production cycle. */
    public record PondCycleResult(
        boolean bredNewFish,
        int roeCount,
        boolean producedSurplusFish,
        FishGrade surplusGrade,
        boolean spawnedRareGift,
        BlindBoxRarity giftRarity
    ) {
        public static final PondCycleResult EMPTY = new PondCycleResult(
            false, 0, false, FishGrade.STANDARD, false, BlindBoxRarity.COMMON
        );
    }

    private FishPondCalculator() {}

    /**
     * Evaluates scanned basin telemetry against a stocked species' fluid, thermal, and substrate
     * requirements to compute ecology level and fish capacity.
     */
    public static PondStatusSnapshot evaluatePond(
        boolean enclosedValid,
        boolean overflowed,
        FluidMedium fluid,
        int volume,
        int maxDepth,
        ThermalTier thermal,
        FishSpeciesDef species,
        int matchedSubstrate,
        int lightingDecor
    ) {
        FluidMedium safeFluid = fluid == null ? FluidMedium.WATER : fluid;
        ThermalTier safeThermal = thermal == null ? ThermalTier.AMBIENT : thermal;
        int safeVolume = Math.max(0, volume);
        int safeDepth = Math.max(0, maxDepth);
        int safeSubstrate = Math.max(0, matchedSubstrate);
        int safeLighting = Math.max(0, lightingDecor);

        if (!enclosedValid || overflowed || safeVolume < 6) {
            return new PondStatusSnapshot(
                enclosedValid,
                overflowed,
                safeFluid,
                safeVolume,
                safeDepth,
                safeThermal,
                safeSubstrate,
                safeLighting,
                0,
                0,
                false
            );
        }

        if (species == null) {
            int capacity = safeVolume >= 24 ? 7 : 4;
            return new PondStatusSnapshot(
                true,
                false,
                safeFluid,
                safeVolume,
                safeDepth,
                safeThermal,
                safeSubstrate,
                safeLighting,
                1,
                capacity,
                true
            );
        }

        boolean fluidMatched = species.fluid() == safeFluid;
        boolean thermalMatched = species.acceptsThermal(safeThermal);
        if (!fluidMatched || !thermalMatched) {
            return new PondStatusSnapshot(
                true,
                false,
                safeFluid,
                safeVolume,
                safeDepth,
                safeThermal,
                safeSubstrate,
                safeLighting,
                0,
                0,
                thermalMatched
            );
        }

        int ecologyLevel = 1;
        int maxCapacity = 4;
        if (safeVolume >= 20 && safeSubstrate >= 2) {
            ecologyLevel = 2;
            maxCapacity = 7;
            if (safeVolume >= 40 && safeSubstrate >= 4 && safeLighting >= 1) {
                ecologyLevel = 3;
                maxCapacity = 10;
            }
        }

        return new PondStatusSnapshot(
            true,
            false,
            safeFluid,
            safeVolume,
            safeDepth,
            safeThermal,
            safeSubstrate,
            safeLighting,
            ecologyLevel,
            maxCapacity,
            true
        );
    }

    /** Computes ticks per Ecology Pond cycle based on ecology level and active feed tier. */
    public static int computeCycleTicks(int baseTicks, int ecologyLevel, FeedTier feedTier) {
        int safeBase = Math.max(MIN_CYCLE_TICKS, baseTicks);
        FeedTier safeFeed = feedTier == null ? FeedTier.NONE : feedTier;
        float levelMultiplier = switch (ecologyLevel) {
            case 2 -> 0.90F;
            case 3 -> 0.80F;
            default -> ecologyLevel > 3 ? 0.80F : 1.0F;
        };
        return Math.max(MIN_CYCLE_TICKS, Math.round(safeBase * safeFeed.cycleMultiplier() * levelMultiplier));
    }

    /**
     * Resolves breeding, roe production, surplus culinary fish, and morning blind-box gifts
     * for one Ecology Pond cycle.
     */
    public static PondCycleResult rollCycle(
        PondStatusSnapshot status,
        FishSpeciesDef species,
        int currentPopulation,
        FeedTier feedTier,
        float rollBreed,
        float rollSurplus,
        float rollGift
    ) {
        if (status == null || species == null || status.ecologyLevel() <= 0 || currentPopulation <= 0) {
            return PondCycleResult.EMPTY;
        }

        FeedTier safeFeed = feedTier == null ? FeedTier.NONE : feedTier;
        int level = status.ecologyLevel();
        float rBreed = clampUnit(rollBreed);
        float rSurplus = clampUnit(rollSurplus);
        float rGift = clampUnit(rollGift);

        boolean bredNewFish = false;
        if (currentPopulation < status.maxFishCapacity()) {
            if (currentPopulation >= 2) {
                float breedChance = Math.min(0.95F, 0.45F + level * 0.15F + safeFeed.bonusChance());
                bredNewFish = rBreed < breedChance;
            } else if (safeFeed == FeedTier.MYSTIC) {
                bredNewFish = rBreed < 0.15F;
            }
        }

        int roeCount;
        if (level >= 3 && safeFeed != FeedTier.NONE) {
            roeCount = 2;
        } else if (level >= 2) {
            roeCount = rSurplus < 0.50F ? 2 : 1;
        } else {
            roeCount = 1;
        }

        boolean producedSurplusFish = currentPopulation >= status.maxFishCapacity();
        FishGrade surplusGrade = FishGrade.STANDARD;
        if (producedSurplusFish) {
            if (level >= 3 && safeFeed == FeedTier.MYSTIC && rSurplus < 0.20F) {
                surplusGrade = FishGrade.TROPHY;
            } else if (safeFeed == FeedTier.SHRIMP || safeFeed == FeedTier.MYSTIC) {
                surplusGrade = FishGrade.PLUMP;
            }
        }

        boolean spawnedRareGift = false;
        BlindBoxRarity giftRarity = BlindBoxRarity.COMMON;
        if (level >= 2) {
            float giftChance = Math.min(0.90F, (level >= 3 ? 0.45F : 0.22F) + safeFeed.bonusChance());
            if (rGift < giftChance) {
                spawnedRareGift = true;
                float normalized = rGift / giftChance;
                if (level >= 3 && normalized < 0.18F) {
                    giftRarity = BlindBoxRarity.LEGENDARY;
                } else if (normalized < (level >= 3 ? 0.55F : 0.35F)) {
                    giftRarity = BlindBoxRarity.RARE;
                } else {
                    giftRarity = BlindBoxRarity.UNCOMMON;
                }
            }
        }

        return new PondCycleResult(bredNewFish, roeCount, producedSurplusFish, surplusGrade, spawnedRareGift, giftRarity);
    }

    private static float clampUnit(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(0.999999F, value));
    }
}

package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishHabitat;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure, Minecraft-bootstrap-independent fishing loot, bite-timing, pearl-shucking,
 * crate blind-box, and drift-bottle calculator for v0.5.0.
 */
public final class FishingLootCalculator {
    private static final int MIN_BITE_WAIT_TICKS = 20;

    /** Environmental and tackle context for a single fishing catch roll. */
    public record CatchContext(
        FishHabitat habitat,
        FluidMedium fluid,
        boolean isNight,
        boolean isRaining,
        boolean isFullMoon,
        boolean inShoal,
        boolean inDredgeSpot,
        boolean openWater,
        int luckLevel,
        RodTackleSpec tackle
    ) {
        public CatchContext {
            habitat = habitat == null ? FishHabitat.FRESHWATER : habitat;
            fluid = fluid == null ? habitat.fluidMedium() : fluid;
            luckLevel = Math.max(0, luckLevel);
            tackle = tackle == null ? RodTackleSpec.EMPTY : tackle;
        }
    }

    /** Deterministic outcome of a fishing catch roll. */
    public record CatchOutcome(
        boolean isNonFishDredge,
        String speciesId,
        FishGrade grade,
        int lengthCm,
        FishVariant variant,
        boolean hasTreasureBubble
    ) {}

    /** Outcome of shucking a Pearl Oyster blind-box. */
    public record PearlShuckOutcome(String itemId, int count, BlindBoxRarity rarity) {}

    /** Single drop entry from an unboxed crate or lockbox. */
    public record BlindBoxDrop(String itemId, int count, BlindBoxRarity rarity, boolean isLiveSpecimenEgg) {}

    /** Outcome of opening a Drift Bottle containing a species clue and bonus gift. */
    public record DriftBottleOutcome(
        String clueSpeciesId,
        String bonusItemId,
        int bonusCount,
        BlindBoxRarity rarity
    ) {}

    private FishingLootCalculator() {}

    /** Returns true if the equipped tackle permits fishing in the given fluid medium. */
    public static boolean canFishInFluid(FluidMedium fluid, RodTackleSpec tackle) {
        FluidMedium safeFluid = fluid == null ? FluidMedium.WATER : fluid;
        RodTackleSpec safeTackle = tackle == null ? RodTackleSpec.EMPTY : tackle;
        return switch (safeFluid) {
            case WATER -> true;
            case LAVA -> safeTackle.canFishLava();
            case VOID -> safeTackle.canFishVoid();
        };
    }

    /**
     * Computes bite wait ticks after applying tackle multiplier, rain, shoal, and Lure enchantment,
     * clamped to at least {@value #MIN_BITE_WAIT_TICKS} ticks.
     */
    public static int computeBiteWaitTicks(
        int baseTicks,
        int lureLevel,
        boolean inShoal,
        boolean isRaining,
        RodTackleSpec tackle
    ) {
        int safeBase = Math.max(MIN_BITE_WAIT_TICKS, baseTicks);
        int safeLure = Math.max(0, lureLevel);
        RodTackleSpec safeTackle = tackle == null ? RodTackleSpec.EMPTY : tackle;

        float ticks = safeBase * safeTackle.biteWaitMultiplier();
        if (isRaining) {
            ticks *= 0.85F;
        }
        if (inShoal) {
            ticks *= 0.58F;
        }
        ticks -= safeLure * 45.0F;
        return Math.max(MIN_BITE_WAIT_TICKS, Math.round(ticks));
    }

    /**
     * Deterministically resolves a full fishing catch roll from normalized {@code [0, 1)} random rolls.
     */
    public static CatchOutcome rollCatch(
        CatchContext ctx,
        float rareVariantBaseChance,
        float treasureBubbleBaseChance,
        float rollCategory,
        float rollSpecies,
        float rollGrade,
        float rollLength,
        float rollVariant,
        float rollTreasure
    ) {
        CatchContext safeCtx = ctx == null
            ? new CatchContext(FishHabitat.FRESHWATER, FluidMedium.WATER, false, false, false, false, false, true, 0, RodTackleSpec.EMPTY)
            : ctx;

        float dredgeChance = safeCtx.inDredgeSpot()
            ? 0.72F
            : (safeCtx.tackle().isDredgeHook() ? 0.42F : 0.14F);
        boolean isNonFishDredge = clampUnit(rollCategory) < dredgeChance;

        FishSpeciesDef species = selectSpecies(safeCtx, clampUnit(rollSpecies));
        FishGrade grade = rollFishGrade(safeCtx, clampUnit(rollGrade));
        int lengthCm = rollFishLength(species, grade, clampUnit(rollLength));
        FishVariant variant = rollFishVariant(safeCtx, clampChance(rareVariantBaseChance), clampUnit(rollVariant));

        float treasureChance = clampChance(
            clampChance(treasureBubbleBaseChance)
                + safeCtx.luckLevel() * 0.04F
                + (safeCtx.tackle().isDredgeHook() ? 0.15F : 0.0F)
                + (safeCtx.inShoal() ? 0.08F : 0.0F)
        );
        boolean hasTreasureBubble = clampUnit(rollTreasure) < treasureChance;

        return new CatchOutcome(isNonFishDredge, species.id(), grade, lengthCm, variant, hasTreasureBubble);
    }

    /**
     * Resolves a 4-tier Pearl Oyster shucking blind-box roll, with Fortune shifting probability
     * upward toward {@link BlindBoxRarity#RARE} and {@link BlindBoxRarity#LEGENDARY}.
     */
    public static PearlShuckOutcome rollPearlOyster(float roll01, int fortuneLevel) {
        float r = clampUnit(roll01);
        int fortune = Math.max(0, Math.min(5, fortuneLevel));

        float legendary = 0.05F + fortune * 0.03F;
        float rare = 0.15F + fortune * 0.05F;
        float uncommon = 0.35F + fortune * 0.02F;
        float common = Math.max(0.05F, 1.0F - legendary - rare - uncommon);
        float total = common + uncommon + rare + legendary;
        float scaled = r * total;

        if (scaled < common) {
            return new PearlShuckOutcome("hearthharvest:clam_meat", 2, BlindBoxRarity.COMMON);
        }
        scaled -= common;
        if (scaled < uncommon) {
            return new PearlShuckOutcome("hearthharvest:white_pearl", 1, BlindBoxRarity.UNCOMMON);
        }
        scaled -= uncommon;
        if (scaled < rare) {
            return new PearlShuckOutcome("hearthharvest:black_pearl", 1, BlindBoxRarity.RARE);
        }
        return new PearlShuckOutcome("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY);
    }

    /**
     * Rolls thematic drops plus 1 mystery blind-box slot for Sunken Crates, Magma Lockboxes,
     * and Void Coffers.
     */
    public static List<BlindBoxDrop> rollCrateLoot(String crateId, float roll1, float roll2, float rollMystery) {
        String id = crateId == null ? "" : crateId.trim();
        float r1 = clampUnit(roll1);
        float r2 = clampUnit(roll2);
        float rm = clampUnit(rollMystery);

        List<BlindBoxDrop> drops = new ArrayList<>(4);
        if ("hearthharvest:magma_lockbox".equals(id)) {
            drops.add(r1 < 0.50F
                ? new BlindBoxDrop("minecraft:gold_ingot", 3, BlindBoxRarity.COMMON, false)
                : new BlindBoxDrop("minecraft:quartz", 5, BlindBoxRarity.COMMON, false));
            drops.add(r2 < 0.55F
                ? new BlindBoxDrop("minecraft:blaze_powder", 3, BlindBoxRarity.UNCOMMON, false)
                : new BlindBoxDrop("hearthharvest:spicy_lava_bait", 4, BlindBoxRarity.UNCOMMON, false));
            drops.add(rollMysterySlot(rm,
                new BlindBoxDrop("hearthharvest:ember_fish_oil", 2, BlindBoxRarity.COMMON, false),
                new BlindBoxDrop("hearthharvest:obsidian_lava_hook", 1, BlindBoxRarity.UNCOMMON, false),
                new BlindBoxDrop("hearthharvest:black_pearl", 1, BlindBoxRarity.RARE, false),
                new BlindBoxDrop("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY, false)));
        } else if ("hearthharvest:void_coffer".equals(id)) {
            drops.add(r1 < 0.50F
                ? new BlindBoxDrop("minecraft:chorus_fruit", 4, BlindBoxRarity.COMMON, false)
                : new BlindBoxDrop("minecraft:amethyst_shard", 4, BlindBoxRarity.COMMON, false));
            drops.add(r2 < 0.55F
                ? new BlindBoxDrop("minecraft:ender_pearl", 2, BlindBoxRarity.UNCOMMON, false)
                : new BlindBoxDrop("hearthharvest:chorus_void_bait", 4, BlindBoxRarity.UNCOMMON, false));
            drops.add(rollMysterySlot(rm,
                new BlindBoxDrop("hearthharvest:drift_bottle", 1, BlindBoxRarity.COMMON, false),
                new BlindBoxDrop("hearthharvest:void_resonance_hook", 1, BlindBoxRarity.UNCOMMON, false),
                new BlindBoxDrop("hearthharvest:luminous_jelly_bobber", 1, BlindBoxRarity.RARE, false),
                new BlindBoxDrop("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY, true)));
        } else {
            drops.add(r1 < 0.50F
                ? new BlindBoxDrop("hearthharvest:driftwood_log", 4, BlindBoxRarity.COMMON, false)
                : new BlindBoxDrop("minecraft:copper_ingot", 3, BlindBoxRarity.COMMON, false));
            drops.add(r2 < 0.50F
                ? new BlindBoxDrop("minecraft:prismarine_crystals", 3, BlindBoxRarity.UNCOMMON, false)
                : new BlindBoxDrop("hearthharvest:pearl_oyster", 2, BlindBoxRarity.UNCOMMON, false));
            drops.add(rollMysterySlot(rm,
                new BlindBoxDrop("hearthharvest:drift_bottle", 1, BlindBoxRarity.COMMON, false),
                new BlindBoxDrop("hearthharvest:white_pearl", 1, BlindBoxRarity.UNCOMMON, false),
                new BlindBoxDrop("hearthharvest:brass_compass_relic", 1, BlindBoxRarity.RARE, false),
                new BlindBoxDrop("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY, false)));
        }
        return List.copyOf(drops);
    }

    /**
     * Resolves a Drift Bottle into a species clue (preferring undiscovered species when available)
     * and a surprise companion gift.
     */
    public static DriftBottleOutcome rollDriftBottle(
        List<String> undiscoveredSpeciesIds,
        float rollClue,
        float rollBonus
    ) {
        float rc = clampUnit(rollClue);
        float rb = clampUnit(rollBonus);

        String clueSpeciesId;
        if (undiscoveredSpeciesIds != null && !undiscoveredSpeciesIds.isEmpty()) {
            int idx = Math.min(undiscoveredSpeciesIds.size() - 1, (int) (rc * undiscoveredSpeciesIds.size()));
            clueSpeciesId = undiscoveredSpeciesIds.get(idx);
        } else {
            List<FishSpeciesDef> all = FishSpeciesCatalog.all();
            int idx = Math.min(all.size() - 1, (int) (rc * all.size()));
            clueSpeciesId = all.get(idx).id();
        }

        if (rb < 0.28F) {
            return new DriftBottleOutcome(clueSpeciesId, "hearthharvest:seasonal_catch_order", 1, BlindBoxRarity.COMMON);
        }
        if (rb < 0.52F) {
            return new DriftBottleOutcome(clueSpeciesId, "hearthharvest:shrimp_bait", 3, BlindBoxRarity.COMMON);
        }
        if (rb < 0.72F) {
            return new DriftBottleOutcome(clueSpeciesId, "hearthharvest:pearl_oyster", 1, BlindBoxRarity.UNCOMMON);
        }
        if (rb < 0.86F) {
            return new DriftBottleOutcome(clueSpeciesId, "hearthharvest:glass_fishing_float", 1, BlindBoxRarity.UNCOMMON);
        }
        if (rb < 0.96F) {
            return new DriftBottleOutcome(clueSpeciesId, "hearthharvest:brass_compass_relic", 1, BlindBoxRarity.RARE);
        }
        return new DriftBottleOutcome(clueSpeciesId, "hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY);
    }

    private static FishSpeciesDef selectSpecies(CatchContext ctx, float rollSpecies) {
        List<FishSpeciesDef> candidates = FishSpeciesCatalog.byFluid(ctx.fluid());
        if (candidates.isEmpty()) {
            candidates = FishSpeciesCatalog.all();
        }

        float[] weights = new float[candidates.size()];
        float totalWeight = 0.0F;
        for (int i = 0; i < candidates.size(); i++) {
            FishSpeciesDef def = candidates.get(i);
            float weight = Math.max(1.0F, def.baseCatchWeight());
            if (def.habitat() != ctx.habitat()) {
                weight *= 0.15F;
            }
            if (ctx.isNight() && def.prefersNight()) {
                weight *= 1.85F;
            }
            if (ctx.isRaining() && def.prefersRain()) {
                weight *= 1.75F;
            }
            weight *= baitWeightMultiplier(ctx.tackle().baitId(), def.habitat());
            weights[i] = weight;
            totalWeight += weight;
        }

        float cursor = rollSpecies * totalWeight;
        for (int i = 0; i < candidates.size(); i++) {
            cursor -= weights[i];
            if (cursor < 0.0F) {
                return candidates.get(i);
            }
        }
        return candidates.getLast();
    }

    private static float baitWeightMultiplier(String baitId, FishHabitat habitat) {
        if (baitId == null || baitId.isEmpty()) {
            return 1.0F;
        }
        return switch (baitId) {
            case RodTackleSpec.BAIT_WORM -> 1.25F;
            case RodTackleSpec.BAIT_GRAIN -> habitat == FishHabitat.FRESHWATER ? 1.85F : 1.0F;
            case RodTackleSpec.BAIT_SHRIMP -> (habitat == FishHabitat.OCEAN || habitat == FishHabitat.COLD_SEA) ? 1.90F : 1.0F;
            case RodTackleSpec.BAIT_LAVA -> habitat == FishHabitat.NETHER_LAVA ? 2.10F : 1.0F;
            case RodTackleSpec.BAIT_VOID -> habitat == FishHabitat.END_VOID ? 2.10F : 1.0F;
            default -> 1.0F;
        };
    }

    private static FishGrade rollFishGrade(CatchContext ctx, float rollGrade) {
        float trophyChance = clampChance(
            0.08F
                + (ctx.inShoal() ? 0.10F : 0.0F)
                + ctx.tackle().trophyChanceBonus()
                + ctx.luckLevel() * 0.03F
                + (ctx.openWater() ? 0.04F : 0.0F)
        );
        float plumpChance = clampChance(0.28F + (ctx.inShoal() ? 0.08F : 0.0F) + ctx.luckLevel() * 0.02F);

        if (rollGrade < trophyChance) {
            return FishGrade.TROPHY;
        }
        if (rollGrade < Math.min(0.95F, trophyChance + plumpChance)) {
            return FishGrade.PLUMP;
        }
        return FishGrade.STANDARD;
    }

    private static int rollFishLength(FishSpeciesDef species, FishGrade grade, float rollLength) {
        int min = Math.max(1, species.minLengthCm());
        int max = Math.max(min, species.maxLengthCm());
        int span = max - min;

        float factor = switch (grade) {
            case STANDARD -> rollLength * 0.55F;
            case PLUMP -> 0.55F + rollLength * 0.30F;
            case TROPHY -> 0.85F + rollLength * 0.25F;
        };
        return Math.max(min, Math.round(min + span * factor));
    }

    private static FishVariant rollFishVariant(CatchContext ctx, float baseChance, float rollVariant) {
        float triggerChance = clampChance(
            baseChance
                + (ctx.isNight() ? 0.03F : 0.0F)
                + (ctx.isFullMoon() ? 0.04F : 0.0F)
                + (ctx.isRaining() ? 0.02F : 0.0F)
                + ctx.tackle().variantChanceBonus()
                + (ctx.inShoal() ? 0.03F : 0.0F)
        );
        if (rollVariant >= triggerChance || triggerChance <= 0.0F) {
            return FishVariant.NORMAL;
        }

        float subRoll = rollVariant / triggerChance;
        boolean boostAberrant = ctx.habitat() == FishHabitat.CAVE
            || ctx.habitat() == FishHabitat.END_VOID
            || ctx.isNight();
        float aberrantWeight = boostAberrant ? 0.40F : 0.18F;
        float luminousWeight = boostAberrant ? 0.25F : 0.32F;
        float goldenWeight = 1.0F - aberrantWeight - luminousWeight;

        if (subRoll < goldenWeight) {
            return FishVariant.GOLDEN;
        }
        if (subRoll < goldenWeight + luminousWeight) {
            return FishVariant.LUMINOUS;
        }
        return FishVariant.ABERRANT;
    }

    private static BlindBoxDrop rollMysterySlot(
        float rollMystery,
        BlindBoxDrop common,
        BlindBoxDrop uncommon,
        BlindBoxDrop rare,
        BlindBoxDrop legendary
    ) {
        if (rollMystery < 0.45F) {
            return common;
        }
        if (rollMystery < 0.78F) {
            return uncommon;
        }
        if (rollMystery < 0.94F) {
            return rare;
        }
        return legendary;
    }

    private static float clampUnit(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(0.999999F, value));
    }

    private static float clampChance(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}

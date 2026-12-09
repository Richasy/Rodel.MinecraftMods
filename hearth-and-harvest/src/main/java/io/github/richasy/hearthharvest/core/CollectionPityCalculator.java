package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.core.FishingLootCalculator.BlindBoxDrop;
import io.github.richasy.hearthharvest.core.FishingLootCalculator.PearlShuckOutcome;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure, deterministic shuffle-bag and soft-pity calculator preventing duplicate fatigue across
 * Sunken Crates / Magma Lockboxes / Void Coffers, Pearl Oyster shucking, Dredge hauls, and rare
 * fish variants without compromising blind-box excitement.
 */
public final class CollectionPityCalculator {
    /** Per-player persisted pity streaks and per-crate shuffle-bag cycle history. */
    public record PityState(
        int pearlDryStreak,
        int crateDryStreak,
        int variantDryStreak,
        List<String> crateCycleDrawn
    ) {
        public static final PityState EMPTY = new PityState(0, 0, 0, List.of());

        public PityState {
            pearlDryStreak = Math.max(0, pearlDryStreak);
            crateDryStreak = Math.max(0, crateDryStreak);
            variantDryStreak = Math.max(0, variantDryStreak);
            if (crateCycleDrawn == null || crateCycleDrawn.isEmpty()) {
                crateCycleDrawn = List.of();
            } else {
                LinkedHashSet<String> clean = new LinkedHashSet<>();
                for (String s : crateCycleDrawn) {
                    if (s != null && !s.isBlank()) {
                        clean.add(s);
                    }
                }
                crateCycleDrawn = List.copyOf(clean);
            }
        }
    }

    /** Result of a shuffle-bag + soft-pity crate mystery roll. */
    public record CratePityOutcome(BlindBoxDrop mysteryDrop, PityState nextState, boolean pityTriggered) {}

    /** Result of a soft-pity Pearl Oyster shuck roll. */
    public record PearlPityOutcome(PearlShuckOutcome outcome, PityState nextState, boolean pityTriggered) {}

    private CollectionPityCalculator() {}

    /** Returns the canonical 4-item mystery pool for a crate ID (aligned with {@link FishingLootCalculator}). */
    public static List<BlindBoxDrop> crateMysteryPool(String crateId) {
        String id = crateId == null ? "" : crateId.trim();
        if ("hearthharvest:magma_lockbox".equals(id)) {
            return List.of(
                new BlindBoxDrop("hearthharvest:ember_fish_oil", 2, BlindBoxRarity.COMMON, false),
                new BlindBoxDrop("hearthharvest:obsidian_lava_hook", 1, BlindBoxRarity.UNCOMMON, false),
                new BlindBoxDrop("hearthharvest:black_pearl", 1, BlindBoxRarity.RARE, false),
                new BlindBoxDrop("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY, false)
            );
        }
        if ("hearthharvest:void_coffer".equals(id)) {
            return List.of(
                new BlindBoxDrop("hearthharvest:drift_bottle", 1, BlindBoxRarity.COMMON, false),
                new BlindBoxDrop("hearthharvest:void_resonance_hook", 1, BlindBoxRarity.UNCOMMON, false),
                new BlindBoxDrop("hearthharvest:luminous_jelly_bobber", 1, BlindBoxRarity.RARE, false),
                new BlindBoxDrop("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY, true)
            );
        }
        return List.of(
            new BlindBoxDrop("hearthharvest:drift_bottle", 1, BlindBoxRarity.COMMON, false),
            new BlindBoxDrop("hearthharvest:white_pearl", 1, BlindBoxRarity.UNCOMMON, false),
            new BlindBoxDrop("hearthharvest:brass_compass_relic", 1, BlindBoxRarity.RARE, false),
            new BlindBoxDrop("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY, false)
        );
    }

    /**
     * Rolls a crate's mystery blind-box slot through a per-crate non-repeating shuffle bag:
     * every item in the 4-entry pool is guaranteed to appear once per cycle before repeating,
     * uncollected curios receive priority weighting, and dry streaks guarantee a rare/legendary pull.
     */
    public static CratePityOutcome rollCrateMysteryWithPity(
        String crateId,
        float roll01,
        PityState currentState,
        Set<String> collectedCurios,
        boolean enablePity,
        int pityThreshold
    ) {
        String normCrate = crateId == null || crateId.isBlank() ? "hearthharvest:sunken_crate" : crateId.trim();
        PityState state = currentState == null ? PityState.EMPTY : currentState;
        Set<String> collected = collectedCurios == null ? Set.of() : collectedCurios;
        List<BlindBoxDrop> pool = crateMysteryPool(normCrate);

        if (!enablePity) {
            List<BlindBoxDrop> raw = FishingLootCalculator.rollCrateLoot(normCrate, 0.5F, 0.5F, clampUnit(roll01));
            BlindBoxDrop mystery = raw.isEmpty() ? pool.getFirst() : raw.getLast();
            return new CratePityOutcome(mystery, state, false);
        }

        int threshold = Math.max(3, Math.min(25, pityThreshold));
        String prefix = normCrate + "|";
        Set<String> drawnForCrate = new LinkedHashSet<>();
        List<String> otherCrateEntries = new ArrayList<>();
        for (String entry : state.crateCycleDrawn()) {
            if (entry.startsWith(prefix)) {
                drawnForCrate.add(entry.substring(prefix.length()));
            } else {
                otherCrateEntries.add(entry);
            }
        }

        List<BlindBoxDrop> remaining = new ArrayList<>();
        for (BlindBoxDrop drop : pool) {
            if (!drawnForCrate.contains(drop.itemId())) {
                remaining.add(drop);
            }
        }
        if (remaining.isEmpty()) {
            // Shuffle cycle exhausted -> start a fresh cycle cleanly
            drawnForCrate.clear();
            remaining.addAll(pool);
        }

        boolean hardPity = state.crateDryStreak() >= threshold;
        BlindBoxDrop chosen = null;
        if (hardPity) {
            // Guarantee highest-rarity remaining entry (preferring uncollected rare/legendary)
            for (BlindBoxDrop d : remaining) {
                if ((d.rarity() == BlindBoxRarity.LEGENDARY || d.rarity() == BlindBoxRarity.RARE)
                    && !collected.contains(d.itemId())) {
                    chosen = d;
                    break;
                }
            }
            if (chosen == null) {
                for (BlindBoxDrop d : remaining) {
                    if (d.rarity() == BlindBoxRarity.LEGENDARY || d.rarity() == BlindBoxRarity.RARE) {
                        chosen = d;
                        break;
                    }
                }
            }
        }

        if (chosen == null) {
            float[] weights = new float[remaining.size()];
            float total = 0.0F;
            for (int i = 0; i < remaining.size(); i++) {
                BlindBoxDrop d = remaining.get(i);
                float baseWeight = switch (d.rarity()) {
                    case COMMON -> 1.8F;
                    case UNCOMMON -> 1.4F;
                    case RARE -> 1.0F + state.crateDryStreak() * 0.20F;
                    case LEGENDARY -> 0.55F + state.crateDryStreak() * 0.25F;
                };
                if (!collected.contains(d.itemId()) && d.rarity() != BlindBoxRarity.COMMON) {
                    baseWeight *= 2.2F;
                }
                weights[i] = baseWeight;
                total += baseWeight;
            }
            float cursor = clampUnit(roll01) * total;
            chosen = remaining.getLast();
            for (int i = 0; i < remaining.size(); i++) {
                cursor -= weights[i];
                if (cursor < 0.0F) {
                    chosen = remaining.get(i);
                    break;
                }
            }
        }

        drawnForCrate.add(chosen.itemId());
        List<String> nextCycle = new ArrayList<>(otherCrateEntries);
        if (drawnForCrate.size() < pool.size()) {
            for (String itemId : drawnForCrate) {
                nextCycle.add(prefix + itemId);
            }
        }

        boolean isRareHit = chosen.rarity() == BlindBoxRarity.RARE || chosen.rarity() == BlindBoxRarity.LEGENDARY;
        int nextCrateDry = isRareHit ? 0 : state.crateDryStreak() + 1;
        PityState nextState = new PityState(state.pearlDryStreak(), nextCrateDry, state.variantDryStreak(), nextCycle);
        return new CratePityOutcome(chosen, nextState, hardPity && isRareHit);
    }

    /**
     * Rolls Pearl Oyster shucking with progressive soft pity and hard guarantee so collectors
     * steadily obtain Black Pearls and mythic Neptune Pearls without infinite dry streaks.
     */
    public static PearlPityOutcome rollPearlOysterWithPity(
        float roll01,
        int fortuneLevel,
        PityState currentState,
        Set<String> collectedCurios,
        boolean enablePity,
        int pityThreshold
    ) {
        PityState state = currentState == null ? PityState.EMPTY : currentState;
        if (!enablePity) {
            PearlShuckOutcome raw = FishingLootCalculator.rollPearlOyster(roll01, fortuneLevel);
            return new PearlPityOutcome(raw, state, false);
        }

        Set<String> collected = collectedCurios == null ? Set.of() : collectedCurios;
        int threshold = Math.max(3, Math.min(25, pityThreshold));
        int dry = state.pearlDryStreak();
        boolean hardPity = dry >= threshold;

        PearlShuckOutcome shuck;
        if (hardPity) {
            boolean needNeptune = !collected.contains("hearthharvest:neptune_pearl");
            boolean needBlack = !collected.contains("hearthharvest:black_pearl");
            if (needNeptune && (!needBlack || dry >= threshold + 2 || clampUnit(roll01) >= 0.55F)) {
                shuck = new PearlShuckOutcome("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY);
            } else if (needBlack) {
                shuck = new PearlShuckOutcome("hearthharvest:black_pearl", 1, BlindBoxRarity.RARE);
            } else {
                shuck = clampUnit(roll01) < 0.40F
                    ? new PearlShuckOutcome("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY)
                    : new PearlShuckOutcome("hearthharvest:black_pearl", 1, BlindBoxRarity.RARE);
            }
        } else {
            int fortune = Math.max(0, Math.min(5, fortuneLevel));
            float pityBoost = dry * 0.032F;
            float legendary = Math.min(0.45F, 0.05F + fortune * 0.03F + pityBoost * 0.45F);
            float rare = Math.min(0.45F, 0.15F + fortune * 0.05F + pityBoost * 0.55F);
            float uncommon = Math.max(0.05F, 0.35F + fortune * 0.02F - pityBoost * 0.25F);
            float common = Math.max(0.05F, 1.0F - legendary - rare - uncommon);
            float total = common + uncommon + rare + legendary;
            float scaled = clampUnit(roll01) * total;

            if (scaled < common) {
                shuck = new PearlShuckOutcome("hearthharvest:clam_meat", 2, BlindBoxRarity.COMMON);
            } else if ((scaled -= common) < uncommon) {
                shuck = new PearlShuckOutcome("hearthharvest:white_pearl", 1, BlindBoxRarity.UNCOMMON);
            } else if ((scaled -= uncommon) < rare) {
                shuck = new PearlShuckOutcome("hearthharvest:black_pearl", 1, BlindBoxRarity.RARE);
            } else {
                shuck = new PearlShuckOutcome("hearthharvest:neptune_pearl", 1, BlindBoxRarity.LEGENDARY);
            }
        }

        boolean isRareHit = shuck.rarity() == BlindBoxRarity.RARE || shuck.rarity() == BlindBoxRarity.LEGENDARY;
        int nextPearlDry = isRareHit ? 0 : dry + 1;
        PityState nextState = new PityState(nextPearlDry, state.crateDryStreak(), state.variantDryStreak(), state.crateCycleDrawn());
        return new PearlPityOutcome(shuck, nextState, hardPity && isRareHit);
    }

    /** Computes effective rare fish variant probability factoring in soft pity after consecutive normal catches. */
    public static float effectiveRareVariantChance(
        float baseChance,
        int variantDryStreak,
        boolean enablePity,
        int pityThreshold
    ) {
        float safeBase = Float.isFinite(baseChance) ? Math.max(0.0F, Math.min(1.0F, baseChance)) : 0.06F;
        if (!enablePity) {
            return safeBase;
        }
        int dry = Math.max(0, variantDryStreak);
        int hardLimit = Math.max(6, Math.min(40, pityThreshold * 2));
        if (dry >= hardLimit) {
            return 1.0F;
        }
        int rampSteps = Math.max(0, dry - 3);
        return Math.min(1.0F, safeBase + rampSteps * 0.025F);
    }

    /** Advances or resets the rare-variant dry streak based on a landed catch's variant. */
    public static PityState recordVariantCatch(PityState currentState, FishVariant caughtVariant) {
        PityState state = currentState == null ? PityState.EMPTY : currentState;
        int nextVariantDry = (caughtVariant != null && caughtVariant.isRare()) ? 0 : state.variantDryStreak() + 1;
        return new PityState(state.pearlDryStreak(), state.crateDryStreak(), nextVariantDry, state.crateCycleDrawn());
    }

    /** Picks from a dredge pool giving 3x weight to uncollected curios when pity is enabled. */
    public static String pickDredgeWithUncollectedPriority(
        List<String> pool,
        Set<String> collectedCurios,
        float roll01,
        boolean enablePity
    ) {
        if (pool == null || pool.isEmpty()) {
            return "";
        }
        if (!enablePity || collectedCurios == null) {
            int idx = Math.min(pool.size() - 1, (int) (clampUnit(roll01) * pool.size()));
            return pool.get(idx);
        }
        float[] weights = new float[pool.size()];
        float total = 0.0F;
        for (int i = 0; i < pool.size(); i++) {
            String id = pool.get(i);
            float w = !collectedCurios.contains(id) ? 3.0F : 1.0F;
            weights[i] = w;
            total += w;
        }
        float cursor = clampUnit(roll01) * total;
        for (int i = 0; i < pool.size(); i++) {
            cursor -= weights[i];
            if (cursor < 0.0F) {
                return pool.get(i);
            }
        }
        return pool.getLast();
    }

    private static float clampUnit(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(0.999999F, value));
    }
}

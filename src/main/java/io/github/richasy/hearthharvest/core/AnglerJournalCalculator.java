package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;

import java.util.Map;

/**
 * Pure Angler's Field Guide progress tracking, stamp counting, milestone tiers,
 * and shoal-detection utility bonus calculator.
 */
public final class AnglerJournalCalculator {
    /** Total collectible coastal curios (3 shells + 3 pearls + 4 relics). */
    public static final int TOTAL_CURIOS = 10;

    /** Per-species journal completion state supporting up to 4 stamps. */
    public record SpeciesProgress(
        boolean caught,
        int bestLengthCm,
        boolean rareVariantUnlocked,
        boolean homeBred
    ) {
        public static final SpeciesProgress EMPTY = new SpeciesProgress(false, 0, false, false);

        public SpeciesProgress {
            bestLengthCm = Math.max(0, bestLengthCm);
        }

        /** Counts earned completion stamps in {@code [0, 4]}. */
        public int stampCount() {
            int stamps = 0;
            if (caught) {
                stamps++;
            }
            if (bestLengthCm > 0) {
                stamps++;
            }
            if (rareVariantUnlocked) {
                stamps++;
            }
            if (homeBred) {
                stamps++;
            }
            return stamps;
        }
    }

    /** Aggregate completion summary across all cataloged species and curios. */
    public record JournalSummary(
        int speciesCaught,
        int totalSpecies,
        int totalStamps,
        int maxStamps,
        int curiosCollected,
        int totalCurios,
        int homeBredSpecies,
        int rareVariantsFound,
        int milestoneTier
    ) {}

    private AnglerJournalCalculator() {}

    /** Summarizes journal progress against {@link FishSpeciesCatalog#size()} and computes milestone tier. */
    public static JournalSummary summarize(Map<String, SpeciesProgress> progressMap, int curiosCollected) {
        int totalSpecies = FishSpeciesCatalog.size();
        int maxStamps = totalSpecies * 4;
        int speciesCaught = 0;
        int totalStamps = 0;
        int homeBredSpecies = 0;
        int rareVariantsFound = 0;

        if (progressMap != null) {
            for (SpeciesProgress progress : progressMap.values()) {
                if (progress == null) {
                    continue;
                }
                if (progress.caught()) {
                    speciesCaught++;
                }
                if (progress.homeBred()) {
                    homeBredSpecies++;
                }
                if (progress.rareVariantUnlocked()) {
                    rareVariantsFound++;
                }
                totalStamps += progress.stampCount();
            }
        }

        int safeCurios = Math.max(0, Math.min(TOTAL_CURIOS, curiosCollected));
        int milestoneTier;
        if (speciesCaught >= 22) {
            milestoneTier = 4;
        } else if (speciesCaught >= 16) {
            milestoneTier = 3;
        } else if (speciesCaught >= 10) {
            milestoneTier = 2;
        } else if (speciesCaught >= 4) {
            milestoneTier = 1;
        } else {
            milestoneTier = 0;
        }

        return new JournalSummary(
            speciesCaught,
            totalSpecies,
            totalStamps,
            maxStamps,
            safeCurios,
            TOTAL_CURIOS,
            homeBredSpecies,
            rareVariantsFound,
            milestoneTier
        );
    }

    /** Returns a gentle non-OP shoal-detection utility bonus for the given milestone tier. */
    public static float milestoneShoalBonus(int milestoneTier) {
        return switch (milestoneTier) {
            case 1 -> 0.04F;
            case 2 -> 0.08F;
            case 3 -> 0.12F;
            default -> milestoneTier >= 4 ? 0.18F : 0.0F;
        };
    }

    /** Merges a newly caught {@link FishRecord} into the species' existing journal progress. */
    public static SpeciesProgress mergeCatch(SpeciesProgress current, FishRecord record) {
        SpeciesProgress base = current == null ? SpeciesProgress.EMPTY : current;
        if (record == null) {
            return base;
        }
        return new SpeciesProgress(
            true,
            Math.max(base.bestLengthCm(), record.lengthCm()),
            base.rareVariantUnlocked() || record.variant().isRare(),
            base.homeBred()
        );
    }

    /** Marks a species as home-bred in an Ecology Pond while preserving prior catch progress. */
    public static SpeciesProgress mergeHomeBred(SpeciesProgress current) {
        SpeciesProgress base = current == null ? SpeciesProgress.EMPTY : current;
        return new SpeciesProgress(base.caught(), base.bestLengthCm(), base.rareVariantUnlocked(), true);
    }
}

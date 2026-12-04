package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.FishBehavior;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;

/**
 * Pure state-machine math for the non-blocking crosshair reeling tension gauge.
 * All positions and progress values are normalized in {@code [0.0F, 1.0F]}.
 */
public final class ReelTensionCalculator {
    public static final float INITIAL_PROGRESS = 0.28F;
    public static final int DEFAULT_MAX_TICKS = 120;

    /** Immutable per-tick snapshot of an active reeling minigame. */
    public record ReelState(
        float fishPos,
        float fishVelocity,
        float barPos,
        float barWidth,
        float progress,
        float treasurePos,
        float treasureProgress,
        boolean hasTreasure,
        boolean treasureCaptured,
        boolean perfectSoFar,
        int ticksElapsed,
        int maxTicks
    ) {}

    /** Lifecycle status of a reeling session. */
    public enum ReelStatus {
        ACTIVE,
        CAUGHT,
        ESCAPED
    }

    /** Result of advancing the reeling state machine by one tick. */
    public record StepResult(
        ReelState nextState,
        ReelStatus status,
        boolean inSweetZone,
        boolean onTreasure
    ) {}

    private ReelTensionCalculator() {}

    /** Creates the initial reeling state for a hooked fish. */
    public static ReelState createInitial(
        FishSpeciesDef species,
        RodTackleSpec tackle,
        boolean hasTreasure,
        float initialSeed01
    ) {
        return createInitial(species, tackle, hasTreasure, initialSeed01, 0.0F);
    }

    /** Creates the initial reeling state for a hooked fish with optional extra sweet-zone bonus (e.g. Angler's Instinct). */
    public static ReelState createInitial(
        FishSpeciesDef species,
        RodTackleSpec tackle,
        boolean hasTreasure,
        float initialSeed01,
        float extraSweetZoneBonus
    ) {
        int difficulty = species == null ? 1 : Math.max(1, Math.min(5, species.difficulty()));
        RodTackleSpec safeTackle = tackle == null ? RodTackleSpec.EMPTY : tackle;
        float seed = clampUnit(initialSeed01);
        float safeExtra = Float.isFinite(extraSweetZoneBonus) ? Math.max(0.0F, extraSweetZoneBonus) : 0.0F;

        float barWidth = clamp(0.28F - (difficulty - 1) * 0.025F + safeTackle.sweetZoneWidthBonus() + safeExtra, 0.16F, 0.54F);
        float fishPos = 0.35F + seed * 0.30F;
        float treasurePos = hasTreasure ? (seed < 0.5F ? 0.72F + seed * 0.18F : 0.12F + (seed - 0.5F) * 0.22F) : 0.5F;

        return new ReelState(
            fishPos,
            0.0F,
            fishPos,
            barWidth,
            INITIAL_PROGRESS,
            treasurePos,
            0.0F,
            hasTreasure,
            false,
            true,
            0,
            DEFAULT_MAX_TICKS
        );
    }

    /**
     * Advances the reeling state machine by one tick.
     *
     * @param randomUnit normalized value in {@code [0, 1)} used to perturb fish motion deterministically
     */
    public static StepResult step(
        ReelState current,
        FishSpeciesDef species,
        RodTackleSpec tackle,
        boolean pulling,
        float randomUnit
    ) {
        FishBehavior behavior = species == null ? FishBehavior.SMOOTH : species.behavior();
        int difficulty = species == null ? 1 : Math.max(1, Math.min(5, species.difficulty()));
        RodTackleSpec safeTackle = tackle == null ? RodTackleSpec.EMPTY : tackle;
        float r = clampUnit(randomUnit);

        float nextVel = computeNextFishVelocity(current.fishPos(), current.fishVelocity(), behavior, difficulty, r);
        float nextFishPos = current.fishPos() + nextVel;
        if (nextFishPos < 0.04F) {
            nextFishPos = 0.04F;
            nextVel = Math.abs(nextVel) * 0.5F;
        } else if (nextFishPos > 0.96F) {
            nextFishPos = 0.96F;
            nextVel = -Math.abs(nextVel) * 0.5F;
        }

        float barDelta = pulling ? 0.048F : -0.036F;
        float halfWidth = current.barWidth() * 0.5F;
        float nextBarPos = clamp(current.barPos() + barDelta, halfWidth, 1.0F - halfWidth);

        boolean inSweetZone = Math.abs(nextFishPos - nextBarPos) <= halfWidth;
        float nextProgress = inSweetZone
            ? current.progress() + 0.020F
            : current.progress() - 0.011F * safeTackle.escapeDecayMultiplier();
        nextProgress = clamp(nextProgress, 0.0F, 1.0F);

        boolean onTreasure = current.hasTreasure()
            && !current.treasureCaptured()
            && Math.abs(current.treasurePos() - nextBarPos) <= halfWidth;
        float nextTreasureProgress = current.treasureProgress();
        boolean nextTreasureCaptured = current.treasureCaptured();
        if (current.hasTreasure() && !nextTreasureCaptured) {
            if (onTreasure) {
                nextTreasureProgress = clamp(nextTreasureProgress + 0.045F, 0.0F, 1.0F);
                if (nextTreasureProgress >= 1.0F) {
                    nextTreasureCaptured = true;
                }
            } else {
                nextTreasureProgress = Math.max(0.0F, nextTreasureProgress - 0.008F);
            }
        }

        boolean nextPerfect = current.perfectSoFar() && nextProgress >= 0.22F;
        int nextTicks = current.ticksElapsed() + 1;

        ReelStatus status;
        if (nextProgress >= 1.0F) {
            status = ReelStatus.CAUGHT;
        } else if (nextProgress <= 0.0F || nextTicks >= current.maxTicks()) {
            status = ReelStatus.ESCAPED;
        } else {
            status = ReelStatus.ACTIVE;
        }

        ReelState nextState = new ReelState(
            nextFishPos,
            nextVel,
            nextBarPos,
            current.barWidth(),
            nextProgress,
            current.treasurePos(),
            nextTreasureProgress,
            current.hasTreasure(),
            nextTreasureCaptured,
            nextPerfect,
            nextTicks,
            current.maxTicks()
        );
        return new StepResult(nextState, status, inSweetZone, onTreasure);
    }

    /** Returns true if the player reacted within the generous relaxed timing window after a bite. */
    public static boolean isRelaxedTimingHit(int ticksSinceBite, int maxWindowTicks) {
        int clampedWindow = Math.max(10, Math.min(40, maxWindowTicks));
        return ticksSinceBite >= 0 && ticksSinceBite <= clampedWindow;
    }

    /** Upgrades the caught fish grade by one tier when the reel was completed cleanly. */
    public static FishGrade applyReelGradeBonus(FishGrade baseGrade, boolean perfectReel) {
        FishGrade safe = baseGrade == null ? FishGrade.STANDARD : baseGrade;
        return perfectReel ? safe.upgraded() : safe;
    }

    private static float computeNextFishVelocity(
        float fishPos,
        float currentVel,
        FishBehavior behavior,
        int difficulty,
        float randomUnit
    ) {
        float signed = (randomUnit * 2.0F) - 1.0F;
        float diffScale = 0.65F + difficulty * 0.15F;

        return switch (behavior) {
            case SMOOTH -> clamp(currentVel * 0.82F + signed * 0.012F * diffScale, -0.025F, 0.025F);
            case SINKER -> clamp(currentVel * 0.80F + (signed * 0.014F - 0.0045F) * diffScale, -0.032F, 0.024F);
            case FLOATER -> clamp(currentVel * 0.80F + (signed * 0.014F + 0.0045F) * diffScale, -0.024F, 0.032F);
            case DART -> {
                float burst = Math.abs(signed) > 0.72F ? signed * 0.034F * diffScale : signed * 0.010F * diffScale;
                yield clamp(currentVel * 0.72F + burst, -0.045F, 0.045F);
            }
            case ELUSIVE -> {
                float centerPull = (0.5F - fishPos) * 0.012F;
                float juke = signed * 0.028F * diffScale;
                yield clamp(currentVel * 0.68F + juke + centerPull, -0.048F, 0.048F);
            }
        };
    }

    private static float clamp(float value, float min, float max) {
        if (!Float.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static float clampUnit(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(0.999999F, value));
    }
}

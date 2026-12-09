package io.github.richasy.hearthharvest.core;

/**
 * Pure, deterministic interaction and animation curves shared across in-world workstations
 * (Cooking Pot stirring, Cutting Board chopping, Skillet flipping).
 */
public final class WorkstationInteractionMath {
    private WorkstationInteractionMath() {}

    /**
     * Computes normalized animation progress in {@code [0, 1]} given current world time,
     * partial tick, action start tick, and duration. Returns {@code 1.0F} once elapsed or inactive.
     */
    public static float animationProgress(long gameTime, float partialTick, long startGameTime, int durationTicks) {
        if (startGameTime < 0L || durationTicks <= 0) {
            return 1.0F;
        }
        double elapsed = (gameTime - startGameTime) + Math.max(0.0F, Math.min(1.0F, partialTick));
        if (elapsed <= 0.0) {
            return 0.0F;
        }
        if (elapsed >= durationTicks) {
            return 1.0F;
        }
        return (float) (elapsed / durationTicks);
    }

    /** Returns true when enough ticks have elapsed since {@code lastActionTick} to allow another action. */
    public static boolean canTrigger(long gameTime, long lastActionTick, int cooldownTicks) {
        if (lastActionTick < 0L) {
            return true;
        }
        return (gameTime - lastActionTick) >= Math.max(1, cooldownTicks);
    }

    /** Computes bounded progress ticks awarded by a single Cooking Pot stir. */
    public static int computeStirBoostTicks(int totalCookTicks, float boostRatio) {
        if (totalCookTicks <= 0 || boostRatio <= 0.0F || Float.isNaN(boostRatio)) {
            return 0;
        }
        float clamped = Math.min(0.5F, boostRatio);
        return Math.max(1, Math.round(totalCookTicks * clamped));
    }

    /** Parabolic toss arc {@code 4 * peakHeight * t * (1 - t)} for Skillet flipping. */
    public static float skilletTossHeight(float normalizedT, float peakHeight) {
        float t = clamp01(normalizedT);
        return 4.0F * Math.max(0.0F, peakHeight) * t * (1.0F - t);
    }

    /** Smooth 180-degree flip rotation curve for Skillet food tossing. */
    public static float skilletFlipAngleDegrees(float normalizedT, boolean flipped) {
        float t = clamp01(normalizedT);
        float smooth = t * t * (3.0F - 2.0F * t);
        float base = flipped ? 0.0F : 180.0F;
        return base + smooth * 180.0F;
    }

    /**
     * Snappy impact impulse peaking near {@code t = 0.25} and decaying smoothly to {@code 0}
     * for Cutting Board knife strikes and ingredient squash.
     */
    public static float cuttingChopImpulse(float normalizedT) {
        float t = clamp01(normalizedT);
        if (t >= 1.0F) {
            return 0.0F;
        }
        if (t < 0.25F) {
            return t / 0.25F;
        }
        float decay = (t - 0.25F) / 0.75F;
        return (1.0F - decay) * (1.0F - decay);
    }

    /**
     * Computes continuous orbital angle (in degrees) for simmering ingredients inside a Cooking Pot,
     * accelerating cleanly during active stirring.
     */
    public static float potOrbitDegrees(long gameTime, float partialTick, float stirProgress) {
        double baseAngle = ((gameTime % 720L) + clamp01(partialTick)) * 2.5;
        float stirT = clamp01(stirProgress);
        double stirSurge = stirT < 1.0F ? (1.0 - (1.0 - stirT) * (1.0 - stirT)) * 360.0 : 0.0;
        return (float) ((baseAngle + stirSurge) % 360.0);
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}

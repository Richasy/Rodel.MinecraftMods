package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle;

/**
 * Pure mathematical model computing progressive bite stages, first-person offsets/rotations,
 * and third-person arm poses for eating and drinking animations.
 */
public final class ConsumeAnimationMath {
    /** Immutable computed pose frame for a consuming hand/item. */
    public record ConsumePose(
        float progress,
        int biteStage,
        float itemScale,
        float offsetX,
        float offsetY,
        float offsetZ,
        float rotXDegrees,
        float rotYDegrees,
        float rotZDegrees,
        float thirdPersonArmPitchRadians,
        float thirdPersonArmYawRadians
    ) {
        public static final ConsumePose IDENTITY = new ConsumePose(0.0F, 0, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    private ConsumeAnimationMath() {}

    /**
     * Computes an interpolated consumption pose from remaining use ticks and total item duration.
     *
     * @param remainingTicks remaining ticks in the active use cycle
     * @param totalDurationTicks total ticks required to finish consumption
     * @param partialTick client frame interpolation factor in {@code [0, 1]}
     * @param style declarative motion style for this food or beverage
     * @param rightHand true when held in the right hand
     * @param intensity configured animation scale in {@code [0, 2]}
     * @return computed pose frame
     */
    public static ConsumePose computePose(
        float remainingTicks,
        int totalDurationTicks,
        float partialTick,
        ConsumeMotionStyle style,
        boolean rightHand,
        float intensity
    ) {
        if (totalDurationTicks <= 0 || intensity <= 0.0F || Float.isNaN(intensity)) {
            return ConsumePose.IDENTITY;
        }
        float clampedIntensity = Math.min(2.0F, intensity);
        float smoothRemaining = Math.max(0.0F, remainingTicks - Math.max(0.0F, Math.min(1.0F, partialTick)) + 1.0F);
        float progress = Math.max(0.0F, Math.min(1.0F, 1.0F - (smoothRemaining / totalDurationTicks)));
        float sign = rightHand ? 1.0F : -1.0F;

        // Opening 18% smoothly lifts/inspects item before rhythmic bites or pouring
        float liftPhase = Math.min(1.0F, progress / 0.18F);
        float liftSmooth = liftPhase * liftPhase * (3.0F - 2.0F * liftPhase);
        float activePhase = progress <= 0.18F ? 0.0F : (progress - 0.18F) / 0.82F;

        if (style.isDrinking()) {
            float pourTilt = style == ConsumeMotionStyle.BOTTLE_DRINK ? 52.0F : 38.0F;
            float sipWave = (float) Math.sin(activePhase * Math.PI * 4.0) * 0.5F + 0.5F;
            float tiltNow = (liftSmooth * 18.0F + activePhase * pourTilt + sipWave * 4.0F) * clampedIntensity;
            float ox = -sign * 0.04F * liftSmooth * clampedIntensity;
            float oy = (0.08F * liftSmooth + 0.03F * sipWave) * clampedIntensity;
            float oz = -0.06F * liftSmooth * clampedIntensity;
            float armPitch = -1.35F - 0.25F * activePhase * clampedIntensity;
            float armYaw = -sign * 0.42F;
            return new ConsumePose(
                progress,
                0,
                1.0F,
                ox,
                oy,
                oz,
                tiltNow,
                sign * 10.0F * liftSmooth * clampedIntensity,
                sign * (14.0F + 18.0F * activePhase) * clampedIntensity,
                armPitch,
                armYaw
            );
        }

        int biteStage = Math.min(3, (int) Math.floor(activePhase * 4.0F));
        float chewFreq = style == ConsumeMotionStyle.CRISP_BITE ? 5.0F : 4.0F;
        float chewPulse = (float) Math.abs(Math.sin(activePhase * Math.PI * chewFreq));
        float shrinkPerBite = switch (style) {
            case HEARTY_BOWL -> 0.06F;
            case FROZEN_LICK -> 0.09F;
            case CRISP_BITE -> 0.13F;
            default -> 0.11F;
        };
        float itemScale = Math.max(0.55F, 1.0F - biteStage * shrinkPerBite * Math.min(1.25F, clampedIntensity));
        float ox = -sign * (0.03F * liftSmooth + 0.02F * chewPulse) * clampedIntensity;
        float oy = (0.05F * liftSmooth + 0.035F * chewPulse) * clampedIntensity;
        float oz = -0.04F * liftSmooth * clampedIntensity;
        float rotX = (style == ConsumeMotionStyle.HEARTY_BOWL ? 16.0F : 12.0F) * liftSmooth * clampedIntensity
            + chewPulse * 10.0F * clampedIntensity;
        float rotY = sign * (8.0F * liftSmooth + 6.0F * chewPulse) * clampedIntensity;
        float rotZ = sign * (style == ConsumeMotionStyle.FROZEN_LICK ? -14.0F : 10.0F) * liftSmooth * clampedIntensity;
        float armPitch = -1.25F - 0.22F * chewPulse * clampedIntensity;
        float armYaw = -sign * 0.48F;
        return new ConsumePose(
            progress,
            biteStage,
            itemScale,
            ox,
            oy,
            oz,
            rotX,
            rotY,
            rotZ,
            armPitch,
            armYaw
        );
    }
}

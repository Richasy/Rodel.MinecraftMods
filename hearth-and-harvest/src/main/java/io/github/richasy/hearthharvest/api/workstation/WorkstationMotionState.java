package io.github.richasy.hearthharvest.api.workstation;

import io.github.richasy.hearthharvest.core.WorkstationInteractionMath;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Lightweight, server-authoritative motion pulse snapshot synced via BlockEntity update tags
 * so client {@code BlockEntityRenderState} renderers can interpolate workstation actions at
 * full frame rate without per-tick network traffic.
 */
public final class WorkstationMotionState {
    private long lastActionGameTime = -1L;
    private int actionDurationTicks;
    private int actionKind;
    private int progressStep;

    /** Records a new server-validated interaction pulse at {@code gameTime}. */
    public void trigger(long gameTime, int durationTicks, int actionKind, int progressStep) {
        this.lastActionGameTime = gameTime;
        this.actionDurationTicks = Math.max(1, durationTicks);
        this.actionKind = actionKind;
        this.progressStep = Math.max(0, progressStep);
    }

    /** Resets progress steps while preserving the latest completed motion pulse. */
    public void resetProgressStep() {
        this.progressStep = 0;
    }

    /** Clears all motion state. */
    public void clear() {
        this.lastActionGameTime = -1L;
        this.actionDurationTicks = 0;
        this.actionKind = 0;
        this.progressStep = 0;
    }

    public long lastActionGameTime() {
        return lastActionGameTime;
    }

    public int actionDurationTicks() {
        return actionDurationTicks;
    }

    public int actionKind() {
        return actionKind;
    }

    public int progressStep() {
        return progressStep;
    }

    /** Computes normalized {@code [0, 1]} progress for the active client render frame. */
    public float progressAt(long currentGameTime, float partialTick) {
        return WorkstationInteractionMath.animationProgress(currentGameTime, partialTick, lastActionGameTime, actionDurationTicks);
    }

    /** Returns true while the last action animation is still in progress. */
    public boolean isAnimating(long currentGameTime, float partialTick) {
        return progressAt(currentGameTime, partialTick) < 1.0F;
    }

    /** Persists motion fields under a dedicated prefix in {@link ValueOutput}. */
    public void save(ValueOutput output) {
        output.putLong("MotionStartTick", lastActionGameTime);
        output.putInt("MotionDuration", actionDurationTicks);
        output.putInt("MotionKind", actionKind);
        output.putInt("MotionStep", progressStep);
    }

    /** Restores motion fields from {@link ValueInput}. */
    public void load(ValueInput input) {
        this.lastActionGameTime = input.getLongOr("MotionStartTick", -1L);
        this.actionDurationTicks = input.getIntOr("MotionDuration", 0);
        this.actionKind = input.getIntOr("MotionKind", 0);
        this.progressStep = input.getIntOr("MotionStep", 0);
    }
}

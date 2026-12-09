package io.github.richasy.rodel.ui.core.motion;

/**
 * Duration + delay + easing value transition suitable for staggered entrances,
 * opacity fades, and theme cross-fades.
 */
public final class TweenMotion {
    private float from;
    private float to;
    private float duration;
    private float delay;
    private float elapsed;
    private Easing easing = Easing.FLUENT_DECELERATE;
    private boolean active;

    public TweenMotion(float initial) {
        this.from = initial;
        this.to = initial;
        this.duration = 0f;
        this.delay = 0f;
        this.elapsed = 0f;
        this.active = false;
    }

    public void start(float from, float to, float durationSeconds, float delaySeconds, Easing easing) {
        this.from = from;
        this.to = to;
        this.duration = Math.max(0f, durationSeconds);
        this.delay = Math.max(0f, delaySeconds);
        this.elapsed = 0f;
        this.easing = easing != null ? easing : Easing.FLUENT_DECELERATE;
        this.active = this.duration > 0f || this.delay > 0f;
    }

    public void retarget(float nextTarget, float durationSeconds, Easing easing) {
        start(value(), nextTarget, durationSeconds, 0f, easing);
    }

    public void snap(float exactValue) {
        this.from = exactValue;
        this.to = exactValue;
        this.duration = 0f;
        this.delay = 0f;
        this.elapsed = 0f;
        this.active = false;
    }

    public boolean isActive() {
        return active;
    }

    public float target() {
        return to;
    }

    public float value() {
        if (!active) {
            return to;
        }
        if (elapsed <= delay) {
            return from;
        }
        if (duration <= 0f) {
            return to;
        }
        float progress = Math.max(0f, Math.min(1f, (elapsed - delay) / duration));
        return from + (to - from) * easing.apply(progress);
    }

    public boolean advance(float deltaSeconds, boolean instant) {
        if (!active) {
            return false;
        }
        if (instant) {
            snap(to);
            return true;
        }
        elapsed += Math.max(0f, Math.min(deltaSeconds, 0.1f));
        if (elapsed >= delay + duration) {
            active = false;
        }
        return true;
    }
}

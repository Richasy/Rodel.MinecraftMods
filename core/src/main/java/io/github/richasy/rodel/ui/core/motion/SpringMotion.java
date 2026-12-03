package io.github.richasy.rodel.ui.core.motion;

/**
 * Interruptible, velocity-preserving damped spring animation using fixed sub-steps
 * so motion stays numerically stable across variable frame rates.
 */
public final class SpringMotion {
    private static final float MAX_SUBSTEP = 1f / 120f;
    private static final float MAX_FRAME_DT = 0.1f;

    private final SpringSpec spec;
    private float value;
    private float velocity;
    private float target;
    private boolean active;

    public SpringMotion(float initial, SpringSpec spec) {
        this.spec = spec != null ? spec : SpringSpec.SNAPPY;
        this.value = initial;
        this.target = initial;
        this.velocity = 0f;
        this.active = false;
    }

    public float value() {
        return value;
    }

    public float velocity() {
        return velocity;
    }

    public float target() {
        return target;
    }

    public boolean isActive() {
        return active;
    }

    public void setTarget(float nextTarget) {
        if (Math.abs(nextTarget - this.target) > spec.restThreshold() * 0.25f) {
            this.target = nextTarget;
            this.active = true;
        } else {
            this.target = nextTarget;
        }
    }

    public void snap(float exactValue) {
        this.value = exactValue;
        this.target = exactValue;
        this.velocity = 0f;
        this.active = false;
    }

    public boolean advance(float deltaSeconds, boolean instant) {
        if (!active && Math.abs(target - value) <= spec.restThreshold()) {
            return false;
        }
        if (instant) {
            boolean changed = value != target || velocity != 0f;
            snap(target);
            return changed;
        }
        float remaining = Math.max(0f, Math.min(deltaSeconds, MAX_FRAME_DT));
        if (remaining <= 0f) {
            return active;
        }
        float k = spec.stiffness();
        float c = spec.dampingCoefficient();
        while (remaining > 0f) {
            float step = Math.min(remaining, MAX_SUBSTEP);
            float force = -k * (value - target) - c * velocity;
            velocity += force * step;
            value += velocity * step;
            remaining -= step;
        }
        if (Math.abs(target - value) <= spec.restThreshold() && Math.abs(velocity) <= spec.restThreshold() * 10f) {
            snap(target);
        } else {
            active = true;
        }
        return true;
    }
}

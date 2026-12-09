package io.github.richasy.rodel.ui.core.motion;

import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Smoothly cross-fades between two immutable {@link UiTheme} snapshots,
 * snapping immediately when high-contrast or reduced-motion is active.
 */
public final class ThemeTransition {
    private UiTheme from;
    private UiTheme target;
    private UiTheme resolved;
    private final TweenMotion tween = new TweenMotion(1f);

    public ThemeTransition(UiTheme initial) {
        this.from = initial;
        this.target = initial;
        this.resolved = initial;
    }

    public UiTheme target() {
        return target;
    }

    public UiTheme current() {
        return resolved;
    }

    public boolean isActive() {
        return tween.isActive();
    }

    public void transitionTo(UiTheme next, float durationSeconds, boolean instant) {
        if (next == null || next.equals(target)) {
            return;
        }
        if (instant || next.isHighContrast() || target.isHighContrast() || durationSeconds <= 0f) {
            snapTo(next);
            return;
        }
        this.from = this.resolved;
        this.target = next;
        this.tween.start(0f, 1f, durationSeconds, 0f, Easing.FLUENT_DECELERATE);
    }

    public void snapTo(UiTheme next) {
        this.from = next;
        this.target = next;
        this.resolved = next;
        this.tween.snap(1f);
    }

    public boolean advance(float deltaSeconds, boolean instant) {
        if (!tween.isActive()) {
            return false;
        }
        tween.advance(deltaSeconds, instant);
        float t = tween.value();
        this.resolved = t >= 0.999f ? target : UiTheme.lerp(from, target, t);
        return true;
    }
}

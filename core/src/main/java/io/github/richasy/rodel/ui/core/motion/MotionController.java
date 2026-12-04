package io.github.richasy.rodel.ui.core.motion;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Centralized frame scheduler for entrance choreography and custom node animations,
 * strictly decoupled from layout computation and renderer backends.
 */
public final class MotionController {
    @FunctionalInterface
    public interface AnimationTask {
        /** Advances the task; returns {@code true} while still active. */
        boolean tick(float deltaSeconds, boolean instant);
    }

    private record ScheduledTask(@Nullable UiNode<?> owner, AnimationTask task) {}

    private final List<ScheduledTask> tasks = new ArrayList<>();
    private boolean reducedMotion;

    public boolean isReducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean reducedMotion) {
        this.reducedMotion = reducedMotion;
    }

    public boolean isAnimating() {
        return !tasks.isEmpty();
    }

    public void clear() {
        tasks.clear();
    }

    public void schedule(AnimationTask task) {
        if (task != null) {
            tasks.add(new ScheduledTask(null, task));
        }
    }

    /**
     * Animates a node's visual offset and opacity smoothly into place without triggering layout.
     * Replaces any in-flight entrance task already targeting the same node.
     */
    public void animateEntrance(
        @Nullable UiNode<?> node,
        float fromOffsetX,
        float fromOffsetY,
        float durationSeconds,
        float delaySeconds
    ) {
        if (node == null) {
            return;
        }
        tasks.removeIf(entry -> Objects.equals(entry.owner, node));
        if (reducedMotion || durationSeconds <= 0f) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
            return;
        }
        TweenMotion progress = new TweenMotion(0f);
        progress.start(0f, 1f, durationSeconds, delaySeconds, Easing.FLUENT_DECELERATE);
        node.visual().offsetX(fromOffsetX).offsetY(fromOffsetY).opacity(0f);
        tasks.add(new ScheduledTask(node, (dt, instant) -> {
            progress.advance(dt, instant || reducedMotion);
            float p = progress.value();
            float inv = 1f - p;
            node.visual()
                .offsetX(fromOffsetX * inv)
                .offsetY(fromOffsetY * inv)
                .opacity(p);
            return progress.isActive();
        }));
    }

    public boolean tick(float deltaSeconds, boolean instant) {
        if (tasks.isEmpty()) {
            return false;
        }
        boolean effectiveInstant = instant || reducedMotion;
        boolean anyActive = false;
        Iterator<ScheduledTask> it = tasks.iterator();
        while (it.hasNext()) {
            ScheduledTask entry = it.next();
            if (entry.task.tick(deltaSeconds, effectiveInstant)) {
                anyActive = true;
            } else {
                it.remove();
            }
        }
        return anyActive;
    }
}

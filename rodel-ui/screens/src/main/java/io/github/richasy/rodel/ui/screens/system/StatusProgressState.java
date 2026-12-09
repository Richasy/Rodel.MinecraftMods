package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java presentation model shared by transient status, progress, connection, reconfiguration,
 * and waiting screens ({@code GenericMessageScreen}, {@code ProgressScreen},
 * {@code GenericWaitingScreen}, {@code ConnectScreen}, and {@code ServerReconfigScreen}).
 */
public final class StatusProgressState {
    public enum Mode {
        INDETERMINATE,
        DETERMINATE,
        COMPLETED
    }

    private final IconId icon;
    private final String eyebrow;
    private final Signal<String> title;
    private final Signal<String> stage;
    private final Signal<String> message;
    private final Signal<Mode> mode;
    private final Signal<Float> progress;
    private final Signal<Boolean> actionVisible;
    private final Signal<String> actionLabel;
    private final Signal<Boolean> actionEnabled;
    private final Signal<String> actionHint;
    private final boolean allowEscape;
    private final Runnable onAction;

    private @Nullable Runnable viewSyncCallback;

    public StatusProgressState(
        IconId icon,
        String eyebrow,
        String initialTitle,
        @Nullable String initialStage,
        @Nullable String initialMessage,
        Mode initialMode,
        float initialProgress,
        boolean actionVisible,
        @Nullable String actionLabel,
        boolean actionEnabled,
        @Nullable String initialActionHint,
        boolean allowEscape,
        @Nullable Runnable onAction
    ) {
        this.icon = Objects.requireNonNull(icon, "icon");
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = new Signal<>(initialTitle != null ? initialTitle : "");
        this.stage = new Signal<>(initialStage != null ? initialStage : "");
        this.message = new Signal<>(initialMessage != null ? initialMessage : "");
        this.mode = new Signal<>(Objects.requireNonNull(initialMode, "initialMode"));
        this.progress = new Signal<>(clamp01(initialProgress));
        this.actionVisible = new Signal<>(actionVisible);
        this.actionLabel = new Signal<>(actionLabel != null ? actionLabel : "");
        this.actionEnabled = new Signal<>(actionEnabled);
        this.actionHint = new Signal<>(initialActionHint != null ? initialActionHint : "");
        this.allowEscape = allowEscape;
        this.onAction = onAction != null ? onAction : () -> {};
    }

    public IconId icon() {
        return icon;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public Signal<String> title() {
        return title;
    }

    public Signal<String> stage() {
        return stage;
    }

    public Signal<String> message() {
        return message;
    }

    public Signal<Mode> mode() {
        return mode;
    }

    public Signal<Float> progress() {
        return progress;
    }

    public Signal<Boolean> actionVisible() {
        return actionVisible;
    }

    public Signal<String> actionLabel() {
        return actionLabel;
    }

    public Signal<Boolean> actionEnabled() {
        return actionEnabled;
    }

    public Signal<String> actionHint() {
        return actionHint;
    }

    public boolean allowEscape() {
        return allowEscape;
    }

    public void updateStatus(
        @Nullable String nextTitle,
        @Nullable String nextStage,
        Mode nextMode,
        float nextProgress
    ) {
        boolean changed = false;
        if (nextTitle != null && !nextTitle.equals(title.get())) {
            title.set(nextTitle);
            changed = true;
        }
        String cleanStage = nextStage != null ? nextStage : "";
        if (!cleanStage.equals(stage.get())) {
            stage.set(cleanStage);
            changed = true;
        }
        if (nextMode != null && nextMode != mode.get()) {
            mode.set(nextMode);
            changed = true;
        }
        float clamped = clamp01(nextProgress);
        if (Math.abs(clamped - progress.get()) > 0.0005f) {
            progress.set(clamped);
            changed = true;
        }
        if (changed) {
            syncView();
        }
    }

    public void updateAction(boolean enabled, @Nullable String hint) {
        updateAction(actionVisible.get(), enabled, null, hint);
    }

    public void updateAction(
        boolean visible,
        boolean enabled,
        @Nullable String label,
        @Nullable String hint
    ) {
        boolean changed = false;
        if (actionVisible.get() != visible) {
            actionVisible.set(visible);
            changed = true;
        }
        if (actionEnabled.get() != enabled) {
            actionEnabled.set(enabled);
            changed = true;
        }
        if (label != null && !label.equals(actionLabel.get())) {
            actionLabel.set(label);
            changed = true;
        }
        String cleanHint = hint != null ? hint : "";
        if (!cleanHint.equals(actionHint.get())) {
            actionHint.set(cleanHint);
            changed = true;
        }
        if (changed) {
            syncView();
        }
    }

    public void invokeAction() {
        if (actionVisible.get() && actionEnabled.get()) {
            onAction.run();
        }
    }

    public void invokeEscape() {
        if (allowEscape && actionVisible.get() && actionEnabled.get()) {
            onAction.run();
        }
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value)) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, value));
    }
}

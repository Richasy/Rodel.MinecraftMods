package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java presentation state for the live World Optimization progress screen.
 * Decoupled from widgets and layout nodes (enforced by ArchUnit).
 */
public final class OptimizeWorldState {
    private final Signal<String> statusText;
    private final Signal<Float> progress = new Signal<>(0f);
    private final Signal<Integer> convertedChunks = new Signal<>(0);
    private final Signal<Integer> skippedChunks = new Signal<>(0);
    private final Signal<Integer> totalChunks = new Signal<>(0);
    private final Signal<Boolean> finished = new Signal<>(false);
    private final @Nullable Runnable onCancel;
    private final OptimizeWorldStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public OptimizeWorldState(
        String initialStatus,
        @Nullable Runnable onCancel,
        OptimizeWorldStrings strings
    ) {
        this.statusText = new Signal<>(initialStatus != null ? initialStatus : "");
        this.onCancel = onCancel;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public Signal<String> statusText() {
        return statusText;
    }

    public Signal<Float> progress() {
        return progress;
    }

    public Signal<Integer> convertedChunks() {
        return convertedChunks;
    }

    public Signal<Integer> skippedChunks() {
        return skippedChunks;
    }

    public Signal<Integer> totalChunks() {
        return totalChunks;
    }

    public Signal<Boolean> finished() {
        return finished;
    }

    public OptimizeWorldStrings strings() {
        return strings;
    }

    public void updateProgress(
        String status,
        float totalProgress,
        int converted,
        int skipped,
        int total,
        boolean isFinished
    ) {
        statusText.set(status != null ? status : "");
        progress.set(Math.max(0f, Math.min(1f, totalProgress)));
        convertedChunks.set(Math.max(0, converted));
        skippedChunks.set(Math.max(0, skipped));
        totalChunks.set(Math.max(0, total));
        finished.set(isFinished);
        syncView();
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

    public void invokeCancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }
}

package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

/**
 * Pure-Java presentation state for {@link FileFixerProgressView}, replacing vanilla
 * {@code FileFixerProgressScreen} with live dual-tier world-file upgrade telemetry.
 */
public final class FileFixerProgressState {
    private final String eyebrow;
    private final String title;
    private final String scanningText;
    private final String upgradedMetricLabel;
    private final String totalMetricLabel;
    private final String stageMetricLabel;
    private final String cancelLabel;
    private final Runnable onCancel;

    private final Signal<Boolean> scanning = new Signal<>(true);
    private final Signal<Float> totalProgress = new Signal<>(0f);
    private final Signal<Integer> totalFinished = new Signal<>(0);
    private final Signal<Integer> totalOperations = new Signal<>(0);
    private final Signal<Integer> stageCurrent = new Signal<>(0);
    private final Signal<Integer> stageTotal = new Signal<>(0);
    private final Signal<String> typeLabel = new Signal<>("");
    private final Signal<Float> typeProgress = new Signal<>(0f);
    private final Signal<Boolean> cancelEnabled = new Signal<>(true);

    private @Nullable Runnable viewSyncCallback;

    public FileFixerProgressState(
        String eyebrow,
        String title,
        String scanningText,
        String upgradedMetricLabel,
        String totalMetricLabel,
        String stageMetricLabel,
        String cancelLabel,
        Runnable onCancel
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.scanningText = scanningText != null ? scanningText : "";
        this.upgradedMetricLabel = upgradedMetricLabel != null ? upgradedMetricLabel : "";
        this.totalMetricLabel = totalMetricLabel != null ? totalMetricLabel : "";
        this.stageMetricLabel = stageMetricLabel != null ? stageMetricLabel : "";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "";
        this.onCancel = onCancel != null ? onCancel : () -> {};
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String scanningText() {
        return scanningText;
    }

    public String upgradedMetricLabel() {
        return upgradedMetricLabel;
    }

    public String totalMetricLabel() {
        return totalMetricLabel;
    }

    public String stageMetricLabel() {
        return stageMetricLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public Signal<Boolean> scanning() {
        return scanning;
    }

    public Signal<Float> totalProgress() {
        return totalProgress;
    }

    public Signal<Integer> totalFinished() {
        return totalFinished;
    }

    public Signal<Integer> totalOperations() {
        return totalOperations;
    }

    public Signal<Integer> stageCurrent() {
        return stageCurrent;
    }

    public Signal<Integer> stageTotal() {
        return stageTotal;
    }

    public Signal<String> typeLabel() {
        return typeLabel;
    }

    public Signal<Float> typeProgress() {
        return typeProgress;
    }

    public Signal<Boolean> cancelEnabled() {
        return cancelEnabled;
    }

    public void updateProgress(
        boolean isScanning,
        float overallProgress,
        int finishedOps,
        int totalOps,
        int currentStage,
        int totalStages,
        @Nullable String currentTypeLabel,
        float currentTypeProgress,
        boolean canCancel
    ) {
        scanning.set(isScanning);
        totalProgress.set(Math.max(0f, Math.min(1f, overallProgress)));
        totalFinished.set(Math.max(0, finishedOps));
        totalOperations.set(Math.max(0, totalOps));
        stageCurrent.set(Math.max(0, currentStage));
        stageTotal.set(Math.max(0, totalStages));
        typeLabel.set(currentTypeLabel != null ? currentTypeLabel : "");
        typeProgress.set(Math.max(0f, Math.min(1f, currentTypeProgress)));
        cancelEnabled.set(canCancel);
        syncView();
    }

    public void invokeCancel() {
        if (!cancelEnabled.get()) {
            return;
        }
        cancelEnabled.set(false);
        syncView();
        onCancel.run();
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
}

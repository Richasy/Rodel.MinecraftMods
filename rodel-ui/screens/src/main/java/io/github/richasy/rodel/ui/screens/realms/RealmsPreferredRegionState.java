package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Reactive presentation model for {@code RealmsPreferredRegionSelectionScreen}.
 */
public final class RealmsPreferredRegionState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String automaticHeading;
    private final String manualHeading;
    private final String qualityGreat;
    private final String qualityGood;
    private final String qualityOkay;
    private final String qualityPoor;
    private final String qualityUnknown;
    private final String doneLabel;
    private final String cancelLabel;

    private final List<RealmsModels.RegionOption> options;
    private final Signal<String> selectedId;

    private @Nullable Consumer<String> onDone;
    private @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncCallback;

    public RealmsPreferredRegionState(
        String eyebrow,
        String title,
        String backTooltip,
        String automaticHeading,
        String manualHeading,
        String qualityGreat,
        String qualityGood,
        String qualityOkay,
        String qualityPoor,
        String qualityUnknown,
        String doneLabel,
        String cancelLabel,
        List<RealmsModels.RegionOption> options,
        String initialSelectedId
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.automaticHeading = automaticHeading;
        this.manualHeading = manualHeading;
        this.qualityGreat = qualityGreat;
        this.qualityGood = qualityGood;
        this.qualityOkay = qualityOkay;
        this.qualityPoor = qualityPoor;
        this.qualityUnknown = qualityUnknown;
        this.doneLabel = doneLabel;
        this.cancelLabel = cancelLabel;
        this.options = List.copyOf(options);
        this.selectedId = new Signal<>(initialSelectedId != null ? initialSelectedId : "");
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String automaticHeading() { return automaticHeading; }
    public String manualHeading() { return manualHeading; }
    public String doneLabel() { return doneLabel; }
    public String cancelLabel() { return cancelLabel; }
    public List<RealmsModels.RegionOption> options() { return options; }
    public Signal<String> selectedId() { return selectedId; }

    public String qualityLabel(RealmsModels.RegionQuality q) {
        return switch (q) {
            case GREAT -> qualityGreat;
            case GOOD -> qualityGood;
            case OKAY -> qualityOkay;
            case POOR -> qualityPoor;
            case UNKNOWN -> qualityUnknown;
        };
    }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnDone(@Nullable Consumer<String> cb) { this.onDone = cb; }
    public void setOnCancel(@Nullable Runnable cb) { this.onCancel = cb; }

    public void select(String id) {
        selectedId.set(id != null ? id : "");
        if (viewSyncCallback != null) viewSyncCallback.run();
    }

    public void done() {
        if (onDone != null) onDone.accept(selectedId.get());
    }

    public void cancel() {
        if (onCancel != null) onCancel.run();
    }
}

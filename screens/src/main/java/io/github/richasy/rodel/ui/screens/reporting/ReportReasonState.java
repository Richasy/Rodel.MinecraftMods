package io.github.richasy.rodel.ui.screens.reporting;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for {@link ReportReasonView}, replacing vanilla
 * {@code ReportReasonSelectionScreen}.
 */
public final class ReportReasonState {
    public record ReasonOption(String id, String title, String description) {
        public ReasonOption {
            Objects.requireNonNull(id, "id");
            title = title != null ? title : "";
            description = description != null ? description : "";
        }
    }

    private final String eyebrow;
    private final String title;
    private final String descriptionHeading;
    private final String readInfoLabel;
    private final String cancelLabel;
    private final String doneLabel;
    private final List<ReasonOption> reasons;
    private final Signal<String> selectedReasonId;
    private final Runnable onReadInfo;
    private final Consumer<String> onConfirm;
    private final Runnable onCancel;

    private @Nullable Runnable viewSyncCallback;

    public ReportReasonState(
        String eyebrow,
        String title,
        String descriptionHeading,
        String readInfoLabel,
        String cancelLabel,
        String doneLabel,
        List<ReasonOption> reasons,
        @Nullable String initialSelectedId,
        Runnable onReadInfo,
        Consumer<String> onConfirm,
        Runnable onCancel
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.descriptionHeading = descriptionHeading != null ? descriptionHeading : "";
        this.readInfoLabel = readInfoLabel != null ? readInfoLabel : "";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "";
        this.doneLabel = doneLabel != null ? doneLabel : "";
        this.reasons = reasons != null ? List.copyOf(reasons) : List.of();
        this.selectedReasonId = new Signal<>(initialSelectedId != null ? initialSelectedId : "");
        this.onReadInfo = onReadInfo != null ? onReadInfo : () -> {};
        this.onConfirm = onConfirm != null ? onConfirm : ignored -> {};
        this.onCancel = onCancel != null ? onCancel : () -> {};
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String descriptionHeading() {
        return descriptionHeading;
    }

    public String readInfoLabel() {
        return readInfoLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public String doneLabel() {
        return doneLabel;
    }

    public List<ReasonOption> reasons() {
        return reasons;
    }

    public Signal<String> selectedReasonId() {
        return selectedReasonId;
    }

    public @Nullable ReasonOption selectedReason() {
        String id = selectedReasonId.get();
        if (id.isBlank()) {
            return null;
        }
        for (ReasonOption opt : reasons) {
            if (opt.id().equals(id)) {
                return opt;
            }
        }
        return null;
    }

    public void selectReason(String id) {
        if (id == null || id.equals(selectedReasonId.get())) {
            return;
        }
        selectedReasonId.set(id);
        syncView();
    }

    public void invokeReadInfo() {
        onReadInfo.run();
    }

    public void invokeConfirm() {
        ReasonOption selected = selectedReason();
        if (selected != null) {
            onConfirm.accept(selected.id());
        }
    }

    public void invokeCancel() {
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

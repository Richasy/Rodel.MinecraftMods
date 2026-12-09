package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Reactive presentation model for {@code RealmsEditInviteCodeScreen}.
 */
public final class RealmsEditInviteCodeState {
    private final String eyebrow;
    private final String title;
    private final @Nullable String existingCode;
    private final String activeLabel;
    private final String expirationLabel;
    private final List<String> expirationOptions;
    private final String saveLabel;
    private final String cancelLabel;

    private final Signal<Boolean> active;
    private final Signal<Integer> expirationIndex;

    private @Nullable Runnable onSave;
    private @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncCallback;

    public RealmsEditInviteCodeState(
        String eyebrow,
        String title,
        @Nullable String existingCode,
        String activeLabel,
        String expirationLabel,
        List<String> expirationOptions,
        String saveLabel,
        String cancelLabel,
        boolean initialActive,
        int initialExpirationIndex
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.existingCode = existingCode;
        this.activeLabel = activeLabel;
        this.expirationLabel = expirationLabel;
        this.expirationOptions = List.copyOf(expirationOptions);
        this.saveLabel = saveLabel;
        this.cancelLabel = cancelLabel;
        this.active = new Signal<>(initialActive);
        int clamped = this.expirationOptions.isEmpty()
            ? 0
            : Math.max(0, Math.min(this.expirationOptions.size() - 1, initialExpirationIndex));
        this.expirationIndex = new Signal<>(clamped);
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public @Nullable String existingCode() { return existingCode; }
    public String activeLabel() { return activeLabel; }
    public String expirationLabel() { return expirationLabel; }
    public List<String> expirationOptions() { return expirationOptions; }
    public String saveLabel() { return saveLabel; }
    public String cancelLabel() { return cancelLabel; }
    public Signal<Boolean> active() { return active; }
    public Signal<Integer> expirationIndex() { return expirationIndex; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnSave(@Nullable Runnable cb) { this.onSave = cb; }
    public void setOnCancel(@Nullable Runnable cb) { this.onCancel = cb; }

    public void updateActive(boolean v) {
        active.set(v);
        if (viewSyncCallback != null) viewSyncCallback.run();
    }

    public void updateExpirationIndex(int idx) {
        expirationIndex.set(idx);
        if (viewSyncCallback != null) viewSyncCallback.run();
    }

    public void save() { if (onSave != null) onSave.run(); }
    public void cancel() { if (onCancel != null) onCancel.run(); }
}

package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Reusable centered frosted form presentation model powering {@code RealmsInviteScreen},
 * {@code RealmsJoinRealmWithCodeScreen}, and {@code RealmsCreateRealmScreen}.
 */
public final class RealmsFormDialogState {
    private final IconId icon;
    private final String eyebrow;
    private final String title;
    private final String subtitle;
    private final List<RealmsModels.FormField> fields;
    private final String submitLabel;
    private final String cancelLabel;

    private final Map<String, String> values = new LinkedHashMap<>();
    private final Signal<String> errorMessage = new Signal<>("");
    private final Signal<Boolean> busy = new Signal<>(false);

    private @Nullable Consumer<Map<String, String>> onSubmit;
    private @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncCallback;

    public RealmsFormDialogState(
        IconId icon,
        String eyebrow,
        String title,
        String subtitle,
        List<RealmsModels.FormField> fields,
        String submitLabel,
        String cancelLabel
    ) {
        this.icon = icon;
        this.eyebrow = eyebrow;
        this.title = title;
        this.subtitle = subtitle;
        this.fields = List.copyOf(fields);
        this.submitLabel = submitLabel;
        this.cancelLabel = cancelLabel;
        for (RealmsModels.FormField f : this.fields) {
            values.put(f.key(), f.initialValue());
        }
    }

    public IconId icon() { return icon; }
    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String subtitle() { return subtitle; }
    public List<RealmsModels.FormField> fields() { return fields; }
    public String submitLabel() { return submitLabel; }
    public String cancelLabel() { return cancelLabel; }
    public Signal<String> errorMessage() { return errorMessage; }
    public Signal<Boolean> busy() { return busy; }

    public String value(String key) {
        return values.getOrDefault(key, "");
    }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnSubmit(@Nullable Consumer<Map<String, String>> cb) { this.onSubmit = cb; }
    public void setOnCancel(@Nullable Runnable cb) { this.onCancel = cb; }

    public void updateField(String key, String value) {
        values.put(key, value != null ? value : "");
        errorMessage.set("");
        notifySync();
    }

    public void setError(@Nullable String error) {
        errorMessage.set(error != null ? error : "");
        notifySync();
    }

    public void setBusy(boolean isBusy) {
        busy.set(isBusy);
        notifySync();
    }

    public boolean isSubmitReady() {
        if (busy.get()) {
            return false;
        }
        for (RealmsModels.FormField f : fields) {
            if (f.required() && values.getOrDefault(f.key(), "").trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public void submit() {
        if (isSubmitReady() && onSubmit != null) {
            onSubmit.accept(Map.copyOf(values));
        }
    }

    public void cancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }

    private void notifySync() {
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }
}

package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Reactive presentation model for {@code RealmsSelectFileToUploadScreen}.
 */
public final class RealmsUploadSelectState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String searchPlaceholder;
    private final String uploadLabel;
    private final String cancelLabel;
    private final String hardcoreBadge;
    private final String incompatibleBadge;
    private final String emptyTitle;

    private final Signal<List<RealmsModels.UploadWorldItem>> worlds = new Signal<>(List.of());
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<String> selectedLevelId = new Signal<>("");

    private @Nullable Consumer<String> onUpload;
    private @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncCallback;

    public RealmsUploadSelectState(
        String eyebrow,
        String title,
        String backTooltip,
        String searchPlaceholder,
        String uploadLabel,
        String cancelLabel,
        String hardcoreBadge,
        String incompatibleBadge,
        String emptyTitle
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.searchPlaceholder = searchPlaceholder;
        this.uploadLabel = uploadLabel;
        this.cancelLabel = cancelLabel;
        this.hardcoreBadge = hardcoreBadge;
        this.incompatibleBadge = incompatibleBadge;
        this.emptyTitle = emptyTitle;
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String searchPlaceholder() { return searchPlaceholder; }
    public String uploadLabel() { return uploadLabel; }
    public String cancelLabel() { return cancelLabel; }
    public String hardcoreBadge() { return hardcoreBadge; }
    public String incompatibleBadge() { return incompatibleBadge; }
    public String emptyTitle() { return emptyTitle; }
    public Signal<List<RealmsModels.UploadWorldItem>> worlds() { return worlds; }
    public Signal<String> selectedLevelId() { return selectedLevelId; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnUpload(@Nullable Consumer<String> cb) { this.onUpload = cb; }
    public void setOnCancel(@Nullable Runnable cb) { this.onCancel = cb; }

    public void updateWorlds(List<RealmsModels.UploadWorldItem> items) {
        this.worlds.set(List.copyOf(items));
        if (selectedLevelId.get().isEmpty()) {
            for (RealmsModels.UploadWorldItem w : items) {
                if (!w.incompatible()) {
                    selectedLevelId.set(w.levelId());
                    break;
                }
            }
        }
        notifySync();
    }

    public void updateSearch(String q) {
        searchQuery.set(q != null ? q : "");
        notifySync();
    }

    public void select(String levelId) {
        selectedLevelId.set(levelId != null ? levelId : "");
        notifySync();
    }

    public List<RealmsModels.UploadWorldItem> filtered() {
        String q = searchQuery.get().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return worlds.get();
        List<RealmsModels.UploadWorldItem> out = new ArrayList<>();
        for (RealmsModels.UploadWorldItem w : worlds.get()) {
            if (w.name().toLowerCase(Locale.ROOT).contains(q)
                || w.levelId().toLowerCase(Locale.ROOT).contains(q)) {
                out.add(w);
            }
        }
        return out;
    }

    public boolean canUploadSelected() {
        String id = selectedLevelId.get();
        for (RealmsModels.UploadWorldItem w : worlds.get()) {
            if (w.levelId().equals(id)) {
                return !w.incompatible();
            }
        }
        return false;
    }

    public void uploadSelected() {
        if (canUploadSelected() && onUpload != null) {
            onUpload.accept(selectedLevelId.get());
        }
    }

    public void cancel() { if (onCancel != null) onCancel.run(); }

    private void notifySync() {
        if (viewSyncCallback != null) viewSyncCallback.run();
    }
}

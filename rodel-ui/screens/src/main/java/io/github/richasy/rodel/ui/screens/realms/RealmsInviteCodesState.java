package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Reactive presentation model for {@code RealmsInviteCodesScreen}.
 */
public final class RealmsInviteCodesState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String createCodeLabel;
    private final String copyLabel;
    private final String copiedLabel;
    private final String editLabel;
    private final String deleteLabel;
    private final String activeBadge;
    private final String inactiveBadge;
    private final String emptyTitle;
    private final String loadingLabel;

    private final Signal<List<RealmsModels.InviteCodeItem>> codes = new Signal<>(List.of());
    private final Signal<Boolean> loading = new Signal<>(true);
    private final Signal<String> recentlyCopiedCode = new Signal<>("");

    private @Nullable Runnable onBack;
    private @Nullable Runnable onCreate;
    private @Nullable Consumer<String> onCopy;
    private @Nullable Consumer<String> onEdit;
    private @Nullable Consumer<String> onDelete;
    private @Nullable Runnable viewSyncCallback;

    public RealmsInviteCodesState(
        String eyebrow,
        String title,
        String backTooltip,
        String createCodeLabel,
        String copyLabel,
        String copiedLabel,
        String editLabel,
        String deleteLabel,
        String activeBadge,
        String inactiveBadge,
        String emptyTitle,
        String loadingLabel
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.createCodeLabel = createCodeLabel;
        this.copyLabel = copyLabel;
        this.copiedLabel = copiedLabel;
        this.editLabel = editLabel;
        this.deleteLabel = deleteLabel;
        this.activeBadge = activeBadge;
        this.inactiveBadge = inactiveBadge;
        this.emptyTitle = emptyTitle;
        this.loadingLabel = loadingLabel;
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String createCodeLabel() { return createCodeLabel; }
    public String copyLabel() { return copyLabel; }
    public String copiedLabel() { return copiedLabel; }
    public String editLabel() { return editLabel; }
    public String deleteLabel() { return deleteLabel; }
    public String activeBadge() { return activeBadge; }
    public String inactiveBadge() { return inactiveBadge; }
    public String emptyTitle() { return emptyTitle; }
    public String loadingLabel() { return loadingLabel; }

    public Signal<List<RealmsModels.InviteCodeItem>> codes() { return codes; }
    public Signal<Boolean> loading() { return loading; }
    public Signal<String> recentlyCopiedCode() { return recentlyCopiedCode; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnBack(@Nullable Runnable cb) { this.onBack = cb; }
    public void setOnCreate(@Nullable Runnable cb) { this.onCreate = cb; }
    public void setOnCopy(@Nullable Consumer<String> cb) { this.onCopy = cb; }
    public void setOnEdit(@Nullable Consumer<String> cb) { this.onEdit = cb; }
    public void setOnDelete(@Nullable Consumer<String> cb) { this.onDelete = cb; }

    public void updateCodes(List<RealmsModels.InviteCodeItem> items, boolean isLoading) {
        this.codes.set(List.copyOf(items));
        this.loading.set(isLoading);
        notifySync();
    }

    public void back() { if (onBack != null) onBack.run(); }
    public void createCode() { if (onCreate != null) onCreate.run(); }
    public void copyCode(String code) {
        recentlyCopiedCode.set(code);
        if (onCopy != null) onCopy.accept(code);
        notifySync();
    }
    public void editCode(String code) { if (onEdit != null) onEdit.accept(code); }
    public void deleteCode(String code) { if (onDelete != null) onDelete.accept(code); }

    private void notifySync() {
        if (viewSyncCallback != null) viewSyncCallback.run();
    }
}

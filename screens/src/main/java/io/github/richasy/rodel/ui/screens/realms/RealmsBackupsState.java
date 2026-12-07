package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Reactive presentation model for {@code RealmsBackupScreen}.
 */
public final class RealmsBackupsState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String downloadLatestLabel;
    private final String restoreLabel;
    private final String inspectLabel;
    private final String uploadedBadgeLabel;
    private final String changesCountPattern;
    private final String emptyTitle;
    private final String emptyDescription;
    private final String loadingLabel;

    private final Signal<List<RealmsModels.BackupItem>> backups = new Signal<>(List.of());
    private final Signal<Boolean> loading = new Signal<>(true);

    private @Nullable Runnable onBack;
    private @Nullable Runnable onDownloadLatest;
    private @Nullable Consumer<String> onRestore;
    private @Nullable Consumer<String> onInspect;
    private @Nullable Runnable viewSyncCallback;

    public RealmsBackupsState(
        String eyebrow,
        String title,
        String backTooltip,
        String downloadLatestLabel,
        String restoreLabel,
        String inspectLabel,
        String uploadedBadgeLabel,
        String changesCountPattern,
        String emptyTitle,
        String emptyDescription,
        String loadingLabel
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.downloadLatestLabel = downloadLatestLabel;
        this.restoreLabel = restoreLabel;
        this.inspectLabel = inspectLabel;
        this.uploadedBadgeLabel = uploadedBadgeLabel;
        this.changesCountPattern = changesCountPattern;
        this.emptyTitle = emptyTitle;
        this.emptyDescription = emptyDescription;
        this.loadingLabel = loadingLabel;
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String downloadLatestLabel() { return downloadLatestLabel; }
    public String restoreLabel() { return restoreLabel; }
    public String inspectLabel() { return inspectLabel; }
    public String uploadedBadgeLabel() { return uploadedBadgeLabel; }
    public String emptyTitle() { return emptyTitle; }
    public String emptyDescription() { return emptyDescription; }
    public String loadingLabel() { return loadingLabel; }
    public String formatChangesCount(int count) { return String.format(Locale.ROOT, changesCountPattern, count); }

    public Signal<List<RealmsModels.BackupItem>> backups() { return backups; }
    public Signal<Boolean> loading() { return loading; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnBack(@Nullable Runnable cb) { this.onBack = cb; }
    public void setOnDownloadLatest(@Nullable Runnable cb) { this.onDownloadLatest = cb; }
    public void setOnRestore(@Nullable Consumer<String> cb) { this.onRestore = cb; }
    public void setOnInspect(@Nullable Consumer<String> cb) { this.onInspect = cb; }

    public void updateBackups(List<RealmsModels.BackupItem> items, boolean isLoading) {
        this.backups.set(List.copyOf(items));
        this.loading.set(isLoading);
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }

    public void back() { if (onBack != null) onBack.run(); }
    public void downloadLatest() { if (onDownloadLatest != null) onDownloadLatest.run(); }
    public void restore(String backupId) { if (onRestore != null) onRestore.accept(backupId); }
    public void inspect(String backupId) { if (onInspect != null) onInspect.accept(backupId); }
}

package io.github.richasy.rodel.ui.screens.system;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java presentation state for {@link RecoverWorldDataView}, replacing vanilla
 * {@code RecoverWorldDataScreen} with structured diagnostic rows for {@code level.dat} and
 * {@code level.dat_old}.
 */
public final class RecoverWorldDataState {
    public enum FileHealth {
        OK,
        MISSING,
        CORRUPTED
    }

    public record DiagnosticFile(
        String id,
        String fileName,
        String timestampLabel,
        String statusBadge,
        FileHealth health,
        @Nullable String detail
    ) {
        public DiagnosticFile {
            Objects.requireNonNull(id, "id");
            fileName = fileName != null ? fileName : "";
            timestampLabel = timestampLabel != null ? timestampLabel : "";
            statusBadge = statusBadge != null ? statusBadge : "";
            health = health != null ? health : FileHealth.CORRUPTED;
            detail = (detail != null && !detail.isBlank()) ? detail.strip() : null;
        }
    }

    private final String eyebrow;
    private final String title;
    private final String message;
    private final List<DiagnosticFile> files;
    private final String bugTrackerLabel;
    private final String restoreLabel;
    private final @Nullable String noFallbackTooltip;
    private final String backLabel;
    private final boolean canRestore;
    private final Runnable onReportBug;
    private final Runnable onRestore;
    private final Runnable onBack;

    public RecoverWorldDataState(
        String eyebrow,
        String title,
        String message,
        List<DiagnosticFile> files,
        String bugTrackerLabel,
        String restoreLabel,
        @Nullable String noFallbackTooltip,
        String backLabel,
        boolean canRestore,
        Runnable onReportBug,
        Runnable onRestore,
        Runnable onBack
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.files = files != null ? List.copyOf(files) : List.of();
        this.bugTrackerLabel = bugTrackerLabel != null ? bugTrackerLabel : "";
        this.restoreLabel = restoreLabel != null ? restoreLabel : "";
        this.noFallbackTooltip = (noFallbackTooltip != null && !noFallbackTooltip.isBlank()) ? noFallbackTooltip : null;
        this.backLabel = backLabel != null ? backLabel : "";
        this.canRestore = canRestore;
        this.onReportBug = onReportBug != null ? onReportBug : () -> {};
        this.onRestore = onRestore != null ? onRestore : () -> {};
        this.onBack = onBack != null ? onBack : () -> {};
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String message() {
        return message;
    }

    public List<DiagnosticFile> files() {
        return files;
    }

    public String bugTrackerLabel() {
        return bugTrackerLabel;
    }

    public String restoreLabel() {
        return restoreLabel;
    }

    public @Nullable String noFallbackTooltip() {
        return noFallbackTooltip;
    }

    public String backLabel() {
        return backLabel;
    }

    public boolean canRestore() {
        return canRestore;
    }

    public void invokeReportBug() {
        onReportBug.run();
    }

    public void invokeRestore() {
        if (canRestore) {
            onRestore.run();
        }
    }

    public void invokeBack() {
        onBack.run();
    }
}

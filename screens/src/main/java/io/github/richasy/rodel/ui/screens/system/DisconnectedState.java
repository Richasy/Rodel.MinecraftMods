package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Pure-Java presentation model for the Server Disconnected screen.
 * Projects {@code DisconnectionDetails} (reason, optional bug report link, optional report file)
 * plus copy-to-clipboard and primary navigation actions without Minecraft imports.
 */
public final class DisconnectedState {
    private final String eyebrow;
    private final String title;
    private final String reason;
    private final String backButtonLabel;
    private final String copyErrorLabel;
    private final String copiedErrorLabel;
    private final @Nullable String reportLinkLabel;
    private final @Nullable String openReportDirLabel;
    private final Signal<Boolean> copied = new Signal<>(false);
    private final Runnable onBack;
    private final @Nullable Runnable onReportLink;
    private final @Nullable Runnable onOpenReportDir;
    private final @Nullable Consumer<String> onCopyOverride;

    private @Nullable Runnable viewSyncCallback;

    public DisconnectedState(
        String eyebrow,
        String title,
        String reason,
        String backButtonLabel,
        String copyErrorLabel,
        String copiedErrorLabel,
        @Nullable String reportLinkLabel,
        @Nullable String openReportDirLabel,
        Runnable onBack,
        @Nullable Runnable onReportLink,
        @Nullable Runnable onOpenReportDir,
        @Nullable Consumer<String> onCopyOverride
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "CONNECTION INTERRUPTED";
        this.title = title != null ? title : "Disconnected";
        this.reason = reason != null ? reason : "";
        this.backButtonLabel = backButtonLabel != null ? backButtonLabel : "Back to Server List";
        this.copyErrorLabel = copyErrorLabel != null ? copyErrorLabel : "Copy Error";
        this.copiedErrorLabel = copiedErrorLabel != null ? copiedErrorLabel : "Copied";
        this.reportLinkLabel = reportLinkLabel;
        this.openReportDirLabel = openReportDirLabel;
        this.onBack = onBack != null ? onBack : () -> {};
        this.onReportLink = onReportLink;
        this.onOpenReportDir = onOpenReportDir;
        this.onCopyOverride = onCopyOverride;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String reason() {
        return reason;
    }

    public String backButtonLabel() {
        return backButtonLabel;
    }

    public String copyErrorLabel() {
        return copyErrorLabel;
    }

    public String copiedErrorLabel() {
        return copiedErrorLabel;
    }

    public @Nullable String reportLinkLabel() {
        return reportLinkLabel;
    }

    public @Nullable String openReportDirLabel() {
        return openReportDirLabel;
    }

    public boolean hasReportLink() {
        return onReportLink != null && reportLinkLabel != null && !reportLinkLabel.isBlank();
    }

    public boolean hasOpenReportDir() {
        return onOpenReportDir != null && openReportDirLabel != null && !openReportDirLabel.isBlank();
    }

    public Signal<Boolean> copied() {
        return copied;
    }

    public @Nullable Consumer<String> onCopyOverride() {
        return onCopyOverride;
    }

    public void markCopied() {
        copied.set(true);
        syncView();
    }

    public void invokeBack() {
        onBack.run();
    }

    public void invokeReportLink() {
        if (onReportLink != null) {
            onReportLink.run();
        }
    }

    public void invokeOpenReportDir() {
        if (onOpenReportDir != null) {
            onOpenReportDir.run();
        }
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

package io.github.richasy.rodel.ui.screens.reporting;

import org.jspecify.annotations.Nullable;

/**
 * Pure-Java presentation state for {@link ReportPlayerView}, replacing vanilla
 * {@code ReportPlayerScreen} with full-row architectural report type selection.
 */
public final class ReportPlayerState {
    private final String eyebrow;
    private final String title;
    private final String message;
    private final String playerName;
    private final String playerSubtitle;
    private final String chatTitle;
    private final String chatSubtitle;
    private final boolean chatEnabled;
    private final @Nullable String chatDisabledReason;
    private final String skinTitle;
    private final String skinSubtitle;
    private final String nameTitle;
    private final String nameSubtitle;
    private final String cancelLabel;
    private final Runnable onReportChat;
    private final Runnable onReportSkin;
    private final Runnable onReportName;
    private final Runnable onCancel;

    public ReportPlayerState(
        String eyebrow,
        String title,
        String message,
        String playerName,
        String playerSubtitle,
        String chatTitle,
        String chatSubtitle,
        boolean chatEnabled,
        @Nullable String chatDisabledReason,
        String skinTitle,
        String skinSubtitle,
        String nameTitle,
        String nameSubtitle,
        String cancelLabel,
        Runnable onReportChat,
        Runnable onReportSkin,
        Runnable onReportName,
        Runnable onCancel
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.playerName = playerName != null ? playerName : "";
        this.playerSubtitle = playerSubtitle != null ? playerSubtitle : "";
        this.chatTitle = chatTitle != null ? chatTitle : "";
        this.chatSubtitle = chatSubtitle != null ? chatSubtitle : "";
        this.chatEnabled = chatEnabled;
        this.chatDisabledReason = (chatDisabledReason != null && !chatDisabledReason.isBlank())
            ? chatDisabledReason.strip()
            : null;
        this.skinTitle = skinTitle != null ? skinTitle : "";
        this.skinSubtitle = skinSubtitle != null ? skinSubtitle : "";
        this.nameTitle = nameTitle != null ? nameTitle : "";
        this.nameSubtitle = nameSubtitle != null ? nameSubtitle : "";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "";
        this.onReportChat = onReportChat != null ? onReportChat : () -> {};
        this.onReportSkin = onReportSkin != null ? onReportSkin : () -> {};
        this.onReportName = onReportName != null ? onReportName : () -> {};
        this.onCancel = onCancel != null ? onCancel : () -> {};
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

    public String playerName() {
        return playerName;
    }

    public String playerSubtitle() {
        return playerSubtitle;
    }

    public String chatTitle() {
        return chatTitle;
    }

    public String chatSubtitle() {
        return chatSubtitle;
    }

    public boolean chatEnabled() {
        return chatEnabled;
    }

    public @Nullable String chatDisabledReason() {
        return chatDisabledReason;
    }

    public String skinTitle() {
        return skinTitle;
    }

    public String skinSubtitle() {
        return skinSubtitle;
    }

    public String nameTitle() {
        return nameTitle;
    }

    public String nameSubtitle() {
        return nameSubtitle;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public void invokeReportChat() {
        if (chatEnabled) {
            onReportChat.run();
        }
    }

    public void invokeReportSkin() {
        onReportSkin.run();
    }

    public void invokeReportName() {
        onReportName.run();
    }

    public void invokeCancel() {
        onCancel.run();
    }
}

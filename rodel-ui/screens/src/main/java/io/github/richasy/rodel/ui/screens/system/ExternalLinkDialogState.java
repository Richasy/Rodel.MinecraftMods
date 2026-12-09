package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model shared by {@code ConfirmLinkScreen},
 * {@code PrivacyConfirmLinkScreen}, and {@code NoticeWithLinkScreen}.
 *
 * <p>Keeps the target URL isolated inside a dedicated copyable well, pairs optional semantic
 * notices (untrusted-link warning or Xbox privacy propagation note), and provides live
 * {@code Copy -> Copied} clipboard feedback without closing the dialog prematurely.
 */
public final class ExternalLinkDialogState {
    public enum Tone {
        TRUSTED,
        UNTRUSTED,
        PRIVACY,
        NOTICE
    }

    private final Tone tone;
    private final IconId icon;
    private final String eyebrow;
    private final String title;
    private final @Nullable String message;
    private final String url;
    private final @Nullable String noticeTitle;
    private final @Nullable String noticeMessage;
    private final String openLabel;
    private final String copyLabel;
    private final String copiedLabel;
    private final String cancelLabel;
    private final boolean allowEscapeDismiss;
    private final Signal<Boolean> copied = new Signal<>(false);
    private final Runnable onOpen;
    private final Runnable onCancel;
    private final @Nullable Consumer<String> onCopyOverride;

    private @Nullable Runnable viewSyncCallback;

    public ExternalLinkDialogState(
        Tone tone,
        IconId icon,
        String eyebrow,
        String title,
        @Nullable String message,
        String url,
        @Nullable String noticeTitle,
        @Nullable String noticeMessage,
        String openLabel,
        String copyLabel,
        String copiedLabel,
        String cancelLabel,
        boolean allowEscapeDismiss,
        Runnable onOpen,
        Runnable onCancel,
        @Nullable Consumer<String> onCopyOverride
    ) {
        this.tone = Objects.requireNonNull(tone, "tone");
        this.icon = Objects.requireNonNull(icon, "icon");
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.message = (message != null && !message.isBlank()) ? message : null;
        this.url = url != null ? url : "";
        this.noticeTitle = (noticeTitle != null && !noticeTitle.isBlank()) ? noticeTitle : null;
        this.noticeMessage = (noticeMessage != null && !noticeMessage.isBlank()) ? noticeMessage : null;
        this.openLabel = openLabel != null ? openLabel : "Open in Browser";
        this.copyLabel = copyLabel != null ? copyLabel : "Copy Link";
        this.copiedLabel = copiedLabel != null ? copiedLabel : "Copied";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "Cancel";
        this.allowEscapeDismiss = allowEscapeDismiss;
        this.onOpen = onOpen != null ? onOpen : () -> {};
        this.onCancel = onCancel != null ? onCancel : () -> {};
        this.onCopyOverride = onCopyOverride;
    }

    public Tone tone() {
        return tone;
    }

    public IconId icon() {
        return icon;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public @Nullable String message() {
        return message;
    }

    public String url() {
        return url;
    }

    public @Nullable String noticeTitle() {
        return noticeTitle;
    }

    public @Nullable String noticeMessage() {
        return noticeMessage;
    }

    public boolean hasNotice() {
        return noticeTitle != null || noticeMessage != null;
    }

    public String openLabel() {
        return openLabel;
    }

    public String copyLabel() {
        return copyLabel;
    }

    public String copiedLabel() {
        return copiedLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public boolean allowEscapeDismiss() {
        return allowEscapeDismiss;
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

    public void invokeOpen() {
        onOpen.run();
    }

    public void invokeCancel() {
        onCancel.run();
    }

    public void invokeEscape() {
        if (allowEscapeDismiss) {
            onCancel.run();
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

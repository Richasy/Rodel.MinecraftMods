package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java presentation model for the Unified Confirmation Screen.
 * Supports optional eyebrows, warning/info banners, opt-in checkboxes (e.g. "Do not show again"),
 * critical destructive styling, and vanilla-compatible confirmation delay countdowns without any
 * Minecraft or widget dependencies.
 */
public final class ConfirmDialogState {
    public enum NoticeTone {
        INFO,
        WARNING,
        CRITICAL
    }

    public record LinkAction(String id, String label, Runnable onClick) {
        public LinkAction {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
            onClick = onClick != null ? onClick : () -> {};
        }
    }

    private final IconId icon;
    private final @Nullable String eyebrow;
    private final String title;
    private final String message;
    private final List<LinkAction> links;
    private final NoticeTone warningTone;
    private final @Nullable String warningTitle;
    private final @Nullable String warningMessage;
    private final @Nullable String checkboxLabel;
    private final Signal<Boolean> checkboxChecked;
    private final String confirmLabel;
    private final @Nullable String cancelLabel;
    private final boolean critical;
    private final boolean allowEscapeDismiss;
    private final Signal<Boolean> actionsEnabled;
    private final Signal<Integer> remainingDelayTicks;
    private final Runnable onConfirm;
    private final Runnable onCancel;

    private @Nullable Runnable viewSyncCallback;

    public ConfirmDialogState(
        IconId icon,
        String title,
        String message,
        @Nullable String warningTitle,
        @Nullable String warningMessage,
        String confirmLabel,
        @Nullable String cancelLabel,
        boolean critical,
        int initialDelayTicks,
        Runnable onConfirm,
        Runnable onCancel
    ) {
        this(
            icon,
            title,
            message,
            warningTitle,
            warningMessage,
            confirmLabel,
            cancelLabel,
            critical,
            true,
            initialDelayTicks,
            onConfirm,
            onCancel
        );
    }

    public ConfirmDialogState(
        IconId icon,
        String title,
        String message,
        @Nullable String warningTitle,
        @Nullable String warningMessage,
        String confirmLabel,
        @Nullable String cancelLabel,
        boolean critical,
        boolean allowEscapeDismiss,
        int initialDelayTicks,
        Runnable onConfirm,
        Runnable onCancel
    ) {
        this(
            icon,
            null,
            title,
            message,
            NoticeTone.WARNING,
            warningTitle,
            warningMessage,
            null,
            false,
            confirmLabel,
            cancelLabel,
            critical,
            allowEscapeDismiss,
            initialDelayTicks,
            onConfirm,
            onCancel
        );
    }

    public ConfirmDialogState(
        IconId icon,
        @Nullable String eyebrow,
        String title,
        String message,
        NoticeTone warningTone,
        @Nullable String warningTitle,
        @Nullable String warningMessage,
        @Nullable String checkboxLabel,
        boolean initialCheckboxChecked,
        String confirmLabel,
        @Nullable String cancelLabel,
        boolean critical,
        boolean allowEscapeDismiss,
        int initialDelayTicks,
        Runnable onConfirm,
        Runnable onCancel
    ) {
        this(
            icon,
            eyebrow,
            title,
            message,
            List.of(),
            warningTone,
            warningTitle,
            warningMessage,
            checkboxLabel,
            initialCheckboxChecked,
            confirmLabel,
            cancelLabel,
            critical,
            allowEscapeDismiss,
            initialDelayTicks,
            onConfirm,
            onCancel
        );
    }

    public ConfirmDialogState(
        IconId icon,
        @Nullable String eyebrow,
        String title,
        String message,
        List<LinkAction> links,
        NoticeTone warningTone,
        @Nullable String warningTitle,
        @Nullable String warningMessage,
        @Nullable String checkboxLabel,
        boolean initialCheckboxChecked,
        String confirmLabel,
        @Nullable String cancelLabel,
        boolean critical,
        boolean allowEscapeDismiss,
        int initialDelayTicks,
        Runnable onConfirm,
        Runnable onCancel
    ) {
        this.icon = Objects.requireNonNull(icon, "icon");
        this.eyebrow = (eyebrow != null && !eyebrow.isBlank()) ? eyebrow : null;
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.links = links != null ? List.copyOf(links) : List.of();
        this.warningTone = warningTone != null ? warningTone : NoticeTone.WARNING;
        this.warningTitle = warningTitle;
        this.warningMessage = warningMessage;
        this.checkboxLabel = (checkboxLabel != null && !checkboxLabel.isBlank()) ? checkboxLabel : null;
        this.checkboxChecked = new Signal<>(initialCheckboxChecked);
        this.confirmLabel = confirmLabel != null ? confirmLabel : "Confirm";
        this.cancelLabel = (cancelLabel != null && !cancelLabel.isBlank()) ? cancelLabel : null;
        this.critical = critical;
        this.allowEscapeDismiss = allowEscapeDismiss;
        int delay = Math.max(0, initialDelayTicks);
        this.remainingDelayTicks = new Signal<>(delay);
        this.actionsEnabled = new Signal<>(delay == 0);
        this.onConfirm = onConfirm != null ? onConfirm : () -> {};
        this.onCancel = onCancel != null ? onCancel : () -> {};
    }

    public static ConfirmDialogState simple(
        String title,
        String message,
        String confirmLabel,
        String cancelLabel,
        boolean critical,
        Runnable onConfirm,
        Runnable onCancel
    ) {
        return new ConfirmDialogState(
            critical ? IconId.WARNING : IconId.INFO,
            title,
            message,
            null,
            null,
            confirmLabel,
            cancelLabel,
            critical,
            0,
            onConfirm,
            onCancel
        );
    }

    public IconId icon() {
        return icon;
    }

    public @Nullable String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String message() {
        return message;
    }

    public List<LinkAction> links() {
        return links;
    }

    public NoticeTone warningTone() {
        return warningTone;
    }

    public @Nullable String warningTitle() {
        return warningTitle;
    }

    public @Nullable String warningMessage() {
        return warningMessage;
    }

    public boolean hasWarning() {
        return (warningTitle != null && !warningTitle.isBlank())
            || (warningMessage != null && !warningMessage.isBlank());
    }

    public @Nullable String checkboxLabel() {
        return checkboxLabel;
    }

    public boolean hasCheckbox() {
        return checkboxLabel != null;
    }

    public Signal<Boolean> checkboxChecked() {
        return checkboxChecked;
    }

    public boolean isCheckboxChecked() {
        return checkboxChecked.get();
    }

    public void setCheckboxChecked(boolean checked) {
        checkboxChecked.set(checked);
    }

    public String confirmLabel() {
        return confirmLabel;
    }

    public @Nullable String cancelLabel() {
        return cancelLabel;
    }

    public boolean hasCancel() {
        return cancelLabel != null;
    }

    public boolean allowEscapeDismiss() {
        return allowEscapeDismiss;
    }

    public boolean isCritical() {
        return critical;
    }

    public Signal<Boolean> actionsEnabled() {
        return actionsEnabled;
    }

    public Signal<Integer> remainingDelayTicks() {
        return remainingDelayTicks;
    }

    public void setDelayTicks(int ticks) {
        int clamped = Math.max(0, ticks);
        remainingDelayTicks.set(clamped);
        actionsEnabled.set(clamped == 0);
        syncView();
    }

    public void tickDelay() {
        int cur = remainingDelayTicks.get();
        if (cur <= 0) {
            return;
        }
        int next = cur - 1;
        remainingDelayTicks.set(next);
        if (next == 0) {
            actionsEnabled.set(true);
            syncView();
        }
    }

    public void invokeConfirm() {
        if (actionsEnabled.get()) {
            onConfirm.run();
        }
    }

    public void invokeCancel() {
        if (actionsEnabled.get()) {
            onCancel.run();
        }
    }

    public void invokeEscape() {
        if (!allowEscapeDismiss || !actionsEnabled.get()) {
            return;
        }
        if (hasCancel()) {
            onCancel.run();
        } else {
            onConfirm.run();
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

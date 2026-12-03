package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java presentation model for the Unified Confirmation Screen.
 * Supports optional warning banners, critical destructive styling, and vanilla-compatible
 * confirmation delay countdowns without any Minecraft or widget dependencies.
 */
public final class ConfirmDialogState {
    private final IconId icon;
    private final String title;
    private final String message;
    private final @Nullable String warningTitle;
    private final @Nullable String warningMessage;
    private final String confirmLabel;
    private final String cancelLabel;
    private final boolean critical;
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
        String cancelLabel,
        boolean critical,
        int initialDelayTicks,
        Runnable onConfirm,
        Runnable onCancel
    ) {
        this.icon = Objects.requireNonNull(icon, "icon");
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.warningTitle = warningTitle;
        this.warningMessage = warningMessage;
        this.confirmLabel = confirmLabel != null ? confirmLabel : "Confirm";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "Cancel";
        this.critical = critical;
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

    public String title() {
        return title;
    }

    public String message() {
        return message;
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

    public String confirmLabel() {
        return confirmLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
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

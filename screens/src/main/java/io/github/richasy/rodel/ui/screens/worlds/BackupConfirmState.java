package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * Pure-Java presentation state for the World Backup &amp; Proceed confirmation dialog replacing
 * vanilla {@code BackupConfirmScreen}. Decoupled from widgets and layout nodes.
 */
public final class BackupConfirmState {
    private final String title;
    private final String description;
    private final String backupAndProceedLabel;
    private final String skipAndProceedLabel;
    private final String cancelLabel;
    private final boolean promptForCacheErase;
    private final String eraseCacheLabel;
    private final Signal<Boolean> eraseCache = new Signal<>(false);
    private final @Nullable BiConsumer<Boolean, Boolean> onProceed;
    private final @Nullable Runnable onCancel;

    public BackupConfirmState(
        String title,
        String description,
        String backupAndProceedLabel,
        String skipAndProceedLabel,
        String cancelLabel,
        boolean promptForCacheErase,
        String eraseCacheLabel,
        @Nullable BiConsumer<Boolean, Boolean> onProceed,
        @Nullable Runnable onCancel
    ) {
        this.title = title != null ? title : "";
        this.description = description != null ? description : "";
        this.backupAndProceedLabel = backupAndProceedLabel != null ? backupAndProceedLabel : "Backup & Continue";
        this.skipAndProceedLabel = skipAndProceedLabel != null ? skipAndProceedLabel : "Continue Without Backup";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "Cancel";
        this.promptForCacheErase = promptForCacheErase;
        this.eraseCacheLabel = eraseCacheLabel != null ? eraseCacheLabel : "Erase cached data";
        this.onProceed = onProceed;
        this.onCancel = onCancel;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public String backupAndProceedLabel() {
        return backupAndProceedLabel;
    }

    public String skipAndProceedLabel() {
        return skipAndProceedLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public boolean promptForCacheErase() {
        return promptForCacheErase;
    }

    public String eraseCacheLabel() {
        return eraseCacheLabel;
    }

    public Signal<Boolean> eraseCache() {
        return eraseCache;
    }

    public void setEraseCache(boolean value) {
        eraseCache.set(value);
    }

    public void invokeBackupAndProceed() {
        if (onProceed != null) {
            onProceed.accept(true, promptForCacheErase && eraseCache.get());
        }
    }

    public void invokeSkipAndProceed() {
        if (onProceed != null) {
            onProceed.accept(false, promptForCacheErase && eraseCache.get());
        }
    }

    public void invokeCancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }
}

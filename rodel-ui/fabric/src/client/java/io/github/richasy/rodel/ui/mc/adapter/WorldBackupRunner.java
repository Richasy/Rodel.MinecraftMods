package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;

/**
 * Runs Minecraft's native {@link LevelStorageSource.LevelStorageAccess#makeWorldBackup()} on
 * {@link Util#backgroundExecutor()} while presenting a non-dismissible frosted Rodel UI progress
 * {@link ModalDialog} directly on the active screen — avoiding vanilla {@code GenericWaitingScreen}
 * flashes and preserving live 3D world dioramas without tearing down the host screen.
 */
final class WorldBackupRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final String MODAL_ID = "world-backup-progress-modal";

    @FunctionalInterface
    interface CompletionHandler {
        void onComplete(boolean success, long sizeBytes, @Nullable String errorMessage);
    }

    private WorldBackupRunner() {}

    static void run(
        Minecraft minecraft,
        @Nullable UiRoot uiRoot,
        LevelStorageSource.LevelStorageAccess access,
        String worldDisplayName,
        boolean closeAccessWhenDone,
        @Nullable CompletionHandler onComplete
    ) {
        String title = Component.translatable("selectWorld.waitingForBackup.title").getString();
        String message = Component.translatable("selectWorld.waitingForBackup.message").getString();

        ModalDialog progressModal = null;
        if (uiRoot != null) {
            uiRoot.overlays().dismiss(MODAL_ID);
            Box body = Ui.column()
                .widthPercent(1f)
                .gap(12f)
                .children(
                    Ui.label(message)
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(13f)
                        .muted()
                        .widthPercent(1f),
                    Ui.indeterminateProgressBar()
                        .id("world-backup-progress-bar")
                        .widthPercent(1f)
                        .barHeight(6f)
                );

            progressModal = Ui.modalDialog(title)
                .id(MODAL_ID)
                .icon(IconId.BACKUP)
                .subtitle(worldDisplayName != null && !worldDisplayName.isBlank() ? worldDisplayName : access.getLevelId())
                .body(body);
            progressModal.openOn(uiRoot, MODAL_ID, false, null);
        }

        final ModalDialog mountedModal = progressModal;
        CompletableFuture
            .supplyAsync(() -> {
                try {
                    return access.makeWorldBackup();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }, Util.backgroundExecutor())
            .whenCompleteAsync((sizeBytes, error) -> {
                if (mountedModal != null) {
                    mountedModal.dismiss();
                }
                if (closeAccessWhenDone) {
                    access.safeClose();
                }
                if (error != null) {
                    Throwable cause = error.getCause() != null ? error.getCause() : error;
                    LOGGER.error("Failed to create backup for world {}", access.getLevelId(), cause);
                    String errMsg = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
                    minecraft.gui.toastManager().addToast(new SystemToast(
                        SystemToast.SystemToastId.WORLD_BACKUP,
                        Component.translatable("selectWorld.edit.backupFailed"),
                        Component.literal(errMsg)
                    ));
                    if (onComplete != null) {
                        onComplete.onComplete(false, 0L, errMsg);
                    }
                    return;
                }

                long bytes = sizeBytes != null ? sizeBytes : 0L;
                int sizeMb = Mth.ceil(bytes / 1048576.0);
                Component toastTitle = Component.translatable("selectWorld.edit.backupCreated", access.getLevelId());
                Component toastBody = Component.translatable("selectWorld.edit.backupSize", sizeMb);
                minecraft.gui.toastManager().addToast(new SystemToast(
                    SystemToast.SystemToastId.WORLD_BACKUP,
                    toastTitle,
                    toastBody
                ));
                if (onComplete != null) {
                    onComplete.onComplete(true, bytes, null);
                }
            }, minecraft);
    }

    static void showAlertModal(
        @Nullable UiRoot uiRoot,
        String id,
        IconId icon,
        String title,
        String message,
        String okLabel
    ) {
        if (uiRoot == null) {
            return;
        }
        uiRoot.overlays().dismiss(id);
        Box body = Ui.column()
            .widthPercent(1f)
            .gap(8f)
            .children(
                Ui.label(message)
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(13f)
                    .widthPercent(1f)
            );
        Ui.modalDialog(title)
            .id(id)
            .icon(icon)
            .body(body)
            .primaryAction(okLabel, null)
            .openOn(uiRoot, id, true, null);
    }
}

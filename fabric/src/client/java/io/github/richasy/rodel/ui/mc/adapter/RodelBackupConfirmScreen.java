package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.worlds.BackupConfirmState;
import io.github.richasy.rodel.ui.screens.worlds.BackupConfirmView;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link BackupConfirmScreen} with the
 * frosted Rodel UI backup confirmation dialog.
 */
public final class RodelBackupConfirmScreen extends RodelBackdropScreen {
    private final Runnable onCancel;
    private final BackupConfirmScreen.Listener onProceed;
    private final Component description;
    private final Component confirmation;
    private final boolean promptForCacheErase;

    private BackupConfirmState state;
    private boolean shortcutsRegistered;

    private RodelBackupConfirmScreen(
        Component title,
        Component description,
        Component confirmation,
        boolean promptForCacheErase,
        BackupConfirmScreen.Listener onProceed,
        Runnable onCancel
    ) {
        super(title);
        this.description = description != null ? description : CommonComponents.EMPTY;
        this.confirmation = confirmation != null ? confirmation : BackupConfirmScreen.BACKUP_AND_JOIN;
        this.promptForCacheErase = promptForCacheErase;
        this.onProceed = onProceed;
        this.onCancel = onCancel != null ? onCancel : () -> {};
    }

    public static RodelBackupConfirmScreen fromVanilla(BackupConfirmScreen vanilla) {
        return new RodelBackupConfirmScreen(
            vanilla.getTitle(),
            vanilla.description,
            vanilla.confirmation,
            vanilla.promptForCacheErase,
            vanilla.onProceed,
            vanilla.onCancel
        );
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState();
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return BackupConfirmView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            BackupConfirmView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        BackupConfirmView.playEntrance(root, uiRoot().motion(), isHighContrast(), true);
    }

    private BackupConfirmState buildState() {
        return new BackupConfirmState(
            getTitle().getString(),
            description.getString(),
            confirmation.getString(),
            Component.translatable("selectWorld.backupJoinSkipButton").getString(),
            CommonComponents.GUI_CANCEL.getString(),
            promptForCacheErase,
            Component.translatable("selectWorld.backupEraseCache").getString(),
            (backup, eraseCache) -> {
                playClickSound();
                if (onProceed != null) {
                    onProceed.proceed(backup, eraseCache);
                }
            },
            () -> {
                playClickSound();
                onCancel.run();
            }
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}

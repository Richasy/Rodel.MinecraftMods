package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.Backup;
import com.mojang.realmsclient.gui.screens.configuration.RealmsBackupInfoScreen;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsBackupInfoState;
import io.github.richasy.rodel.ui.screens.realms.RealmsBackupInfoView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Rodel adapter for {@link RealmsBackupInfoScreen}.
 */
public final class RodelRealmsBackupInfoScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsBackupInfoScreen vanilla;
    private final @Nullable Screen parentScreen;
    private final Backup backup;
    private @Nullable RealmsBackupInfoState state;
    private boolean shortcutsRegistered;

    public RodelRealmsBackupInfoScreen(RealmsBackupInfoScreen vanilla) {
        super(Component.translatable("mco.backup.info.title"), vanilla.lastScreen);
        this.vanilla = vanilla;
        this.parentScreen = vanilla.lastScreen;
        this.backup = vanilla.backup;
    }

    public static RodelRealmsBackupInfoScreen fromVanilla(RealmsBackupInfoScreen vanilla) {
        return new RodelRealmsBackupInfoScreen(vanilla);
    }

    @Override
    protected void init() {
        if (state == null) {
            List<RealmsModels.KeyValueRow> meta = new ArrayList<>();
            if (backup != null && backup.metadata != null) {
                for (Map.Entry<String, String> e : backup.metadata.entrySet()) {
                    Component formatted = vanilla.checkForSpecificMetadata(e.getKey(), e.getValue());
                    meta.add(new RealmsModels.KeyValueRow(e.getKey(), formatted.getString()));
                }
            }
            List<RealmsModels.KeyValueRow> changes = new ArrayList<>();
            if (backup != null && backup.changeList != null) {
                for (Map.Entry<String, String> e : backup.changeList.entrySet()) {
                    Component formatted = vanilla.checkForSpecificMetadata(e.getKey(), e.getValue());
                    changes.add(new RealmsModels.KeyValueRow(e.getKey(), formatted.getString()));
                }
            }
            state = new RealmsBackupInfoState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.backups.eyebrow"),
                RodelRealmsHostHelper.tr("mco.backup.info.title"),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.backups.metadata_title"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.backups.changelist_title"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.none"),
                meta,
                changes
            );
            state.setOnBack(this::onClose);
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsBackupInfoView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsBackupInfoView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsBackupInfoView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-backup-info-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }
}

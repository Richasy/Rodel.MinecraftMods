package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.dto.Backup;
import com.mojang.realmsclient.dto.BackupList;
import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoTaskScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsBackupInfoScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsBackupScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import com.mojang.realmsclient.util.task.DownloadTask;
import com.mojang.realmsclient.util.task.RestoreTask;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsBackupsState;
import io.github.richasy.rodel.ui.screens.realms.RealmsBackupsView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel adapter for {@link RealmsBackupScreen}.
 */
public final class RodelRealmsBackupScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsBackupScreen vanilla;
    private final RealmsConfigureWorldScreen parentScreen;
    private final RealmsServer serverData;
    private final int slotId;
    private final Map<String, Backup> backupMap = new LinkedHashMap<>();
    private @Nullable RealmsBackupsState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;
    private int lastBackupCount = -1;

    public RodelRealmsBackupScreen(RealmsBackupScreen vanilla) {
        super(Component.translatable("mco.configure.world.backup"), vanilla.lastScreen);
        this.vanilla = vanilla;
        this.parentScreen = vanilla.lastScreen;
        this.serverData = vanilla.serverData;
        this.slotId = vanilla.slotId;
    }

    public static RodelRealmsBackupScreen fromVanilla(RealmsBackupScreen vanilla) {
        return new RodelRealmsBackupScreen(vanilla);
    }

    public @Nullable RealmsBackupsState state() { return state; }

    public void injectFixtureBackups(List<Backup> items) {
        this.fixtureOverride = true;
        pushBackups(items, false);
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new RealmsBackupsState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.backups.eyebrow"),
                RodelRealmsHostHelper.tr("mco.configure.world.backup"),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("mco.backup.button.download"),
                RodelRealmsHostHelper.tr("mco.backup.button.restore"),
                RodelRealmsHostHelper.tr("mco.backup.changes.tooltip"),
                RodelRealmsHostHelper.tr("mco.backup.button.upload"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.backups.changes_count"),
                RodelRealmsHostHelper.tr("mco.backup.nobackups"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.none"),
                RodelRealmsHostHelper.tr("mco.selectServer.loading")
            );
            state.setOnBack(this::onClose);
            state.setOnDownloadLatest(() -> {
                if (minecraft != null && serverData != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    String worldName = serverData.getName() + "-" + serverData.slots.get(slotId).options.getSlotName(slotId);
                    minecraft.gui.setScreen(new RealmsLongRunningMcoTaskScreen(this, new DownloadTask(serverData.id, slotId, worldName, this)));
                }
            });
            state.setOnInspect(id -> {
                Backup b = backupMap.get(id);
                if (b != null && minecraft != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    minecraft.gui.setScreen(new RealmsBackupInfoScreen(this, b));
                }
            });
            state.setOnRestore(id -> {
                Backup b = backupMap.get(id);
                if (b != null && minecraft != null && serverData != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    minecraft.gui.setScreen(new RealmsLongRunningMcoTaskScreen(parentScreen, new RestoreTask(b, serverData.id, parentScreen)));
                }
            });
            if (!fixtureOverride && (vanilla.backups == null || vanilla.backups.isEmpty())) {
                fetchBackupsAsync();
            } else if (vanilla.backups != null && !vanilla.backups.isEmpty()) {
                pushBackups(vanilla.backups, false);
            }
        }
        super.init();
    }

    @Override
    public void tick() {
        super.tick();
        if (!fixtureOverride && vanilla.backups != null && vanilla.backups.size() != lastBackupCount) {
            lastBackupCount = vanilla.backups.size();
            pushBackups(vanilla.backups, false);
        }
    }

    private void fetchBackupsAsync() {
        if (serverData == null) return;
        long id = serverData.id;
        CompletableFuture.supplyAsync(() -> {
            try {
                BackupList list = RealmsClient.getOrCreate().backupsFor(id);
                return list != null && list.backups() != null ? list.backups() : List.<Backup>of();
            } catch (Exception e) {
                return List.<Backup>of();
            }
        }, Util.ioPool()).thenAcceptAsync(items -> {
            if (fixtureOverride) return;
            vanilla.backups = new ArrayList<>(items);
            lastBackupCount = items.size();
            pushBackups(items, false);
        }, runnable -> {
            if (minecraft != null) minecraft.execute(runnable);
        });
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsBackupsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsBackupsView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsBackupsView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-backups-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void pushBackups(List<Backup> items, boolean isLoading) {
        if (state == null) return;
        backupMap.clear();
        List<RealmsModels.BackupItem> out = new ArrayList<>(items.size());
        for (Backup b : items) {
            backupMap.put(b.backupId, b);
            String ts = b.lastModifiedDate() != null ? RealmsBackupScreen.SHORT_DATE_FORMAT.format(b.lastModifiedDate()) : b.backupId;
            String size = formatBytes(b.size);
            out.add(new RealmsModels.BackupItem(
                b.backupId,
                ts,
                size,
                b.uploadedVersion,
                b.changeList != null ? b.changeList.size() : 0,
                b.metadata != null ? b.metadata : Map.of(),
                b.changeList != null ? b.changeList : Map.of()
            ));
        }
        state.updateBackups(out, isLoading);
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        double mb = bytes / (1024.0 * 1024.0);
        if (mb >= 1.0) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
    }
}

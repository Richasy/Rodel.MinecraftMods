package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.Blaze3D;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaRenderer;
import io.github.richasy.rodel.ui.screens.worlds.EditWorldState;
import io.github.richasy.rodel.ui.screens.worlds.EditWorldStrings;
import io.github.richasy.rodel.ui.screens.worlds.EditWorldView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.NbtException;
import net.minecraft.nbt.ReportedNbtException;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FileUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.apache.commons.io.FileUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link EditWorldScreen} with the
 * frosted Rodel UI World Edit &amp; Maintenance workbench. Handles inline world renaming, icon
 * reset, in-place Rodel progress backup, save/backup folder opening, and Rodel optimization flow
 * without ever flashing or falling back to vanilla Minecraft UI.
 */
public final class RodelEditWorldScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final LevelStorageSource.LevelStorageAccess levelAccess;
    private final BooleanConsumer callback;
    private final String initialWorldName;
    private final String subtitleLine;
    private final boolean preserveBackdropCurtain;

    private EditWorldState state;
    private boolean anyMutationPerformed;
    private boolean handedOffToOptimize;

    private RodelEditWorldScreen(
        LevelStorageSource.LevelStorageAccess levelAccess,
        String initialWorldName,
        @Nullable String subtitleLine,
        BooleanConsumer callback,
        boolean preserveBackdropCurtain
    ) {
        super(Component.translatable("selectWorld.edit.title"));
        this.levelAccess = levelAccess;
        this.initialWorldName = initialWorldName != null ? initialWorldName : levelAccess.getLevelId();
        this.subtitleLine = subtitleLine != null ? subtitleLine : "";
        this.callback = callback != null ? callback : edited -> {};
        this.preserveBackdropCurtain = preserveBackdropCurtain;
    }

    public static RodelEditWorldScreen open(
        LevelStorageSource.LevelStorageAccess levelAccess,
        @Nullable String subtitleLine,
        BooleanConsumer callback,
        boolean preserveBackdropCurtain
    ) throws IOException {
        LevelSummary summary = levelAccess.fixAndGetSummary();
        return new RodelEditWorldScreen(
            levelAccess,
            summary.getLevelName(),
            subtitleLine,
            callback,
            preserveBackdropCurtain
        );
    }

    public static RodelEditWorldScreen fromVanilla(Minecraft minecraft, EditWorldScreen vanilla) {
        String name = vanilla.nameEdit != null ? vanilla.nameEdit.getValue() : vanilla.levelAccess.getLevelId();
        boolean preserveBlur = minecraft != null && minecraft.gui.screen() instanceof RodelBackdropScreen;
        return new RodelEditWorldScreen(
            vanilla.levelAccess,
            name,
            "",
            vanilla.callback,
            preserveBlur
        );
    }

    public EditWorldState state() {
        return state;
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        saveConfigQuietly(cfg);
        if (state != null) {
            state.themeMode().set(mode);
        }
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        if (state != null) {
            state.syncView();
        }
    }

    @Override
    protected ThemeMode themeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState(RodelUiConfig.get().preferredThemeMode());
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState(RodelUiConfig.get().preferredThemeMode());
        }
        return EditWorldView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        EditWorldView.playEntrance(root, uiRoot().motion(), isHighContrast(), preserveBackdropCurtain);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return state == null || !state.busy().get();
    }

    @Override
    public void onClose() {
        if (state != null && state.busy().get()) {
            return;
        }
        playClickSound();
        callback.accept(anyMutationPerformed);
    }

    @Override
    protected String inspectorTelemetry() {
        return "RodelEditWorldScreen · Level: " + levelAccess.getLevelId() + " · Theme: " + themeMode();
    }

    private EditWorldState buildState(ThemeMode themeMode) {
        boolean hasIcon = levelAccess.getIconFile().filter(Files::isRegularFile).isPresent();
        return new EditWorldState(
            levelAccess.getLevelId(),
            initialWorldName,
            subtitleLine,
            hasIcon,
            themeMode,
            this::onClose,
            this::persistWorldName,
            this::resetWorldIcon,
            this::runBackup,
            this::openWorldFolder,
            this::openBackupsFolder,
            this::startOptimization,
            buildStrings()
        );
    }

    private void persistWorldName(String newName) {
        playClickSound();
        try {
            levelAccess.renameLevel(newName);
            anyMutationPerformed = true;
            if (state != null) {
                state.markNameSaved(newName);
            }
        } catch (IOException | NbtException | ReportedNbtException e) {
            LOGGER.error("Failed to rename world '{}'", levelAccess.getLevelId(), e);
            if (minecraft != null) {
                SystemToast.onWorldAccessFailure(minecraft, levelAccess.getLevelId());
            }
            if (state != null) {
                state.setBanner(
                    EditWorldState.StatusTone.CRITICAL,
                    tr("selectWorld.access_failure"),
                    e.getMessage() != null ? e.getMessage() : levelAccess.getLevelId(),
                    false
                );
            }
        }
    }

    private void resetWorldIcon() {
        playClickSound();
        levelAccess.getIconFile().ifPresent(path -> FileUtils.deleteQuietly(path.toFile()));
        anyMutationPerformed = true;
        WorldDioramaRenderer.get().releaseSessionResources();
        if (state != null) {
            state.markIconReset();
        }
    }

    private void runBackup() {
        if (minecraft == null || state == null || state.busy().get()) {
            return;
        }
        playClickSound();
        state.setBusy(true);
        WorldBackupRunner.run(
            minecraft,
            uiRoot(),
            levelAccess,
            state.savedWorldName().get(),
            false,
            (success, sizeBytes, errorMessage) -> {
                if (state == null) {
                    return;
                }
                state.setBusy(false);
                if (success) {
                    int sizeMb = Mth.ceil(sizeBytes / 1048576.0);
                    state.setBanner(
                        EditWorldState.StatusTone.SUCCESS,
                        Component.translatable("selectWorld.edit.backupCreated", levelAccess.getLevelId()).getString(),
                        Component.translatable("selectWorld.edit.backupSize", sizeMb).getString(),
                        true
                    );
                } else {
                    state.setBanner(
                        EditWorldState.StatusTone.CRITICAL,
                        tr("selectWorld.edit.backupFailed"),
                        errorMessage != null ? errorMessage : "",
                        false
                    );
                }
            }
        );
    }

    private void openWorldFolder() {
        playClickSound();
        Blaze3D.openPath(levelAccess.getLevelPath(LevelResource.ROOT));
    }

    private void openBackupsFolder() {
        if (minecraft == null) {
            return;
        }
        playClickSound();
        Path backupPath = minecraft.getLevelSource().getBackupPath();
        try {
            FileUtil.createDirectoriesSafe(backupPath);
        } catch (IOException e) {
            LOGGER.error("Failed to create backups directory {}", backupPath, e);
            if (state != null) {
                state.setBanner(
                    EditWorldState.StatusTone.CRITICAL,
                    tr("selectWorld.edit.backupFolder"),
                    e.getMessage() != null ? e.getMessage() : backupPath.toString(),
                    false
                );
            }
            return;
        }
        Blaze3D.openPath(backupPath);
    }

    private void startOptimization(boolean makeBackup, boolean eraseCache) {
        if (minecraft == null || state == null || state.busy().get()) {
            return;
        }
        playClickSound();
        Runnable launchOptimize = () -> {
            RodelOptimizeWorldScreen optimizeScreen = RodelOptimizeWorldScreen.create(
                minecraft,
                completed -> callback.accept(true),
                minecraft.getFixerUpper(),
                levelAccess,
                eraseCache,
                true
            );
            if (optimizeScreen == null) {
                if (state != null) {
                    state.setBusy(false);
                    state.setBanner(
                        EditWorldState.StatusTone.CRITICAL,
                        tr("rodel_ui.worlds.edit.optimize.error_title"),
                        tr("rodel_ui.worlds.edit.optimize.error_desc"),
                        false
                    );
                }
                return;
            }
            handedOffToOptimize = true;
            minecraft.gui.setScreen(optimizeScreen);
        };

        if (makeBackup) {
            state.setBusy(true);
            WorldBackupRunner.run(
                minecraft,
                uiRoot(),
                levelAccess,
                state.savedWorldName().get(),
                false,
                (success, sizeBytes, errorMessage) -> {
                    if (state != null) {
                        state.setBusy(false);
                    }
                    if (!success) {
                        if (state != null) {
                            state.setBanner(
                                EditWorldState.StatusTone.CRITICAL,
                                tr("selectWorld.edit.backupFailed"),
                                errorMessage != null ? errorMessage : "",
                                false
                            );
                        }
                        return;
                    }
                    launchOptimize.run();
                }
            );
        } else {
            launchOptimize.run();
        }
    }

    public boolean isHandedOffToOptimize() {
        return handedOffToOptimize;
    }

    private static EditWorldStrings buildStrings() {
        return new EditWorldStrings(
            tr("selectWorld.edit.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_CANCEL.getString(),
            tr("rodel_ui.worlds.edit.save_and_back"),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.worlds.folder_path"),
            tr("rodel_ui.worlds.edit.group.identity"),
            tr("rodel_ui.worlds.edit.group.identity.subtitle"),
            tr("selectWorld.enterName"),
            tr("rodel_ui.worlds.edit.name.desc"),
            tr("rodel_ui.worlds.rename.placeholder"),
            tr("rodel_ui.worlds.rename.empty_error"),
            tr("selectWorld.edit.save"),
            tr("selectWorld.edit.resetIcon"),
            tr("rodel_ui.worlds.edit.reset_icon.desc"),
            tr("rodel_ui.worlds.edit.reset_icon.missing"),
            tr("selectWorld.edit.resetIcon"),
            tr("rodel_ui.worlds.edit.group.storage"),
            tr("rodel_ui.worlds.edit.group.storage.subtitle"),
            tr("selectWorld.edit.backup"),
            tr("rodel_ui.worlds.edit.backup.desc"),
            tr("selectWorld.edit.backup"),
            tr("selectWorld.edit.openFolder"),
            tr("rodel_ui.worlds.edit.open_folder.desc"),
            tr("selectWorld.edit.openFolder"),
            tr("selectWorld.edit.backupFolder"),
            tr("rodel_ui.worlds.edit.open_backups.desc"),
            tr("selectWorld.edit.backupFolder"),
            tr("rodel_ui.worlds.edit.group.maintenance"),
            tr("rodel_ui.worlds.edit.group.maintenance.subtitle"),
            tr("selectWorld.edit.optimize"),
            tr("rodel_ui.worlds.edit.optimize.desc"),
            tr("selectWorld.edit.optimize"),
            tr("optimizeWorld.confirm.title"),
            tr("optimizeWorld.confirm.description"),
            tr("selectWorld.backupEraseCache"),
            tr("optimizeWorld.confirm.proceed"),
            tr("rodel_ui.worlds.edit.optimize.skip_backup"),
            tr("rodel_ui.worlds.edit.status.clean"),
            tr("rodel_ui.worlds.edit.status.unsaved_name"),
            tr("rodel_ui.worlds.edit.status.saved_name"),
            tr("rodel_ui.worlds.edit.status.icon_reset")
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }
}

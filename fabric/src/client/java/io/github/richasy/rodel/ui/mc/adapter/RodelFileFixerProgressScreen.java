package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.FileFixerProgressState;
import io.github.richasy.rodel.ui.screens.system.FileFixerProgressView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.FileFixerProgressScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.worldupdate.UpgradeProgress;
import org.jspecify.annotations.Nullable;

/**
 * Architectural world-file upgrade progress screen replacing vanilla
 * {@link FileFixerProgressScreen}, polling live {@link UpgradeProgress} counters every render
 * frame and keeping the single Cancel action aligned to WinUI 3 right half width.
 */
public final class RodelFileFixerProgressScreen extends RodelBackdropScreen {
    private final UpgradeProgress upgradeProgress;
    private final @Nullable Screen previousScreen;
    private @Nullable FileFixerProgressState state;

    private RodelFileFixerProgressScreen(UpgradeProgress upgradeProgress, @Nullable Screen previousScreen) {
        super(Component.translatable("upgradeWorld.title"));
        this.upgradeProgress = upgradeProgress;
        this.previousScreen = previousScreen;
    }

    public static RodelFileFixerProgressScreen fromVanilla(
        FileFixerProgressScreen vanilla,
        @Nullable Screen previousScreen
    ) {
        return new RodelFileFixerProgressScreen(vanilla.upgradeProgress, previousScreen);
    }

    public @Nullable FileFixerProgressState state() {
        return state;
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
        syncFromProgress();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
            syncFromProgress();
        }
        return FileFixerProgressView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        FileFixerProgressView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(previousScreen)
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        syncFromProgress();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private FileFixerProgressState buildState() {
        return new FileFixerProgressState(
            Component.translatable("rodel_ui.file_fixer.eyebrow").getString(),
            cleanCaption(Component.translatable("upgradeWorld.title").getString()),
            Component.translatable("upgradeWorld.info.scanning").getString(),
            Component.translatable("rodel_ui.file_fixer.metric.upgraded").getString(),
            Component.translatable("rodel_ui.file_fixer.metric.total").getString(),
            Component.translatable("rodel_ui.file_fixer.metric.stage").getString(),
            CommonComponents.GUI_CANCEL.getString(),
            () -> {
                playClickSound();
                upgradeProgress.setCanceled();
            }
        );
    }

    private void syncFromProgress() {
        if (state == null) {
            return;
        }
        UpgradeProgress.FileFixStats totalStats = upgradeProgress.getTotalFileFixStats();
        UpgradeProgress.FileFixStats typeStats = upgradeProgress.getTypeFileFixStats();
        UpgradeProgress.FileFixStats stageStats = upgradeProgress.getRunningFileFixerStats();
        boolean scanning = totalStats.totalOperations() <= 0;
        UpgradeProgress.Type type = upgradeProgress.getType();
        String typeLabel = type != null ? type.label().getString() : "";
        state.updateProgress(
            scanning,
            totalStats.getProgress(),
            totalStats.finishedOperations(),
            totalStats.totalOperations(),
            stageStats.finishedOperations(),
            stageStats.totalOperations(),
            typeLabel,
            typeStats.getProgress(),
            !upgradeProgress.isCanceled()
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}

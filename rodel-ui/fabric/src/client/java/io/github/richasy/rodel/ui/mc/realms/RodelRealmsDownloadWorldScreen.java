package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.gui.screens.RealmsDownloadLatestWorldScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

/**
 * Rodel adapter for {@link RealmsDownloadLatestWorldScreen} reusing {@link StatusProgressView}.
 */
public final class RodelRealmsDownloadWorldScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsDownloadLatestWorldScreen vanilla;
    private @Nullable StatusProgressState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;
    private boolean started;

    public RodelRealmsDownloadWorldScreen(RealmsDownloadLatestWorldScreen vanilla) {
        super(vanilla.downloadTitle, vanilla.lastScreen);
        this.vanilla = vanilla;
    }

    public static RodelRealmsDownloadWorldScreen fromVanilla(RealmsDownloadLatestWorldScreen vanilla) {
        return new RodelRealmsDownloadWorldScreen(vanilla);
    }

    public @Nullable StatusProgressState state() { return state; }

    public void injectFixtureProgress(String stage, float progress, boolean completed) {
        this.fixtureOverride = true;
        if (state != null) {
            state.updateStatus(null, stage, completed ? StatusProgressState.Mode.COMPLETED : StatusProgressState.Mode.DETERMINATE, progress);
        }
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new StatusProgressState(
                IconId.CLOUD,
                RodelRealmsHostHelper.tr("rodel_ui.realms.download.eyebrow"),
                vanilla.downloadTitle != null ? vanilla.downloadTitle.getString() : RodelRealmsHostHelper.tr("mco.download.title"),
                null,
                vanilla.worldName,
                StatusProgressState.Mode.INDETERMINATE,
                0f,
                true,
                CommonComponents.GUI_CANCEL.getString(),
                true,
                null,
                true,
                this::onClose
            );
            if (!fixtureOverride && !started && vanilla.worldDownload != null && vanilla.worldDownload.downloadLink() != null && !vanilla.worldDownload.downloadLink().isBlank()) {
                started = true;
                vanilla.checkDownloadSize();
            }
        }
        super.init();
    }

    @Override
    public void tick() {
        super.tick();
        if (fixtureOverride || state == null) return;
        vanilla.tick();
        String stageText = vanilla.status != null ? vanilla.status.getString() : "";
        if (vanilla.errorMessage != null) {
            state.updateStatus(null, vanilla.errorMessage.getString(), StatusProgressState.Mode.COMPLETED, 1f);
            state.updateAction(true, true, CommonComponents.GUI_BACK.getString(), null);
        } else if (vanilla.finished) {
            state.updateStatus(null, stageText, StatusProgressState.Mode.COMPLETED, 1f);
            state.updateAction(true, true, CommonComponents.GUI_DONE.getString(), null);
        } else if (vanilla.downloadStatus != null && vanilla.downloadStatus.totalBytes > 0L) {
            float pct = (float) Math.max(0.0, Math.min(1.0, (double) vanilla.downloadStatus.bytesWritten / vanilla.downloadStatus.totalBytes));
            state.updateStatus(null, stageText, StatusProgressState.Mode.DETERMINATE, pct);
        } else {
            state.updateStatus(null, stageText, StatusProgressState.Mode.INDETERMINATE, 0f);
        }
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return StatusProgressView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            StatusProgressView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        StatusProgressView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(vanilla.lastScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        if (!fixtureOverride) {
            vanilla.downloadCancelled();
        }
        handoffFullscreenBlurReturn(vanilla.lastScreen, "status-progress-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(vanilla.lastScreen);
        }
    }
}

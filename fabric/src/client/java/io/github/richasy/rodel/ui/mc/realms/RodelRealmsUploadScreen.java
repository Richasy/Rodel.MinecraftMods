package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.gui.screens.RealmsUploadScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Rodel adapter for {@link RealmsUploadScreen} reusing {@link StatusProgressView} and delegating
 * upload lifecycle directly to the wrapped vanilla screen.
 */
public final class RodelRealmsUploadScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsUploadScreen vanilla;
    private @Nullable StatusProgressState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;

    public RodelRealmsUploadScreen(RealmsUploadScreen vanilla) {
        super(Component.translatable("mco.upload.preparing"), vanilla.lastScreen);
        this.vanilla = vanilla;
    }

    public static RodelRealmsUploadScreen fromVanilla(RealmsUploadScreen vanilla) {
        return new RodelRealmsUploadScreen(vanilla);
    }

    public @Nullable StatusProgressState state() { return state; }

    public void injectFixtureProgress(String stage, float progress, boolean completed) {
        this.fixtureOverride = true;
        if (state != null) {
            if (completed) {
                state.updateStatus(null, stage, StatusProgressState.Mode.COMPLETED, 1f);
            } else {
                state.updateStatus(null, stage, StatusProgressState.Mode.DETERMINATE, progress);
            }
        }
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new StatusProgressState(
                IconId.CLOUD,
                RodelRealmsHostHelper.tr("rodel_ui.realms.upload.eyebrow"),
                RodelRealmsHostHelper.tr("mco.upload.preparing"),
                null,
                vanilla.selectedLevel != null ? vanilla.selectedLevel.getLevelName() : null,
                StatusProgressState.Mode.INDETERMINATE,
                0f,
                true,
                CommonComponents.GUI_CANCEL.getString(),
                true,
                null,
                true,
                this::handleAction
            );
            if (!fixtureOverride && !vanilla.uploadStarted && vanilla.selectedLevel != null) {
                vanilla.uploadStarted = true;
                vanilla.upload();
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
        if (vanilla.errorMessage != null && vanilla.errorMessage.length > 0 && vanilla.errorMessage[0] != null) {
            state.updateStatus(null, vanilla.errorMessage[0].getString(), StatusProgressState.Mode.COMPLETED, 1f);
            state.updateAction(true, true, CommonComponents.GUI_BACK.getString(), null);
        } else if (vanilla.uploadFinished) {
            state.updateStatus(null, stageText, StatusProgressState.Mode.COMPLETED, 1f);
            state.updateAction(true, true, CommonComponents.GUI_BACK.getString(), null);
        } else if (vanilla.uploadStatus != null && vanilla.uploadStatus.uploadStarted()) {
            float pct = (float) Math.max(0.0, Math.min(1.0, vanilla.uploadStatus.getPercentage()));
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

    private void handleAction() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        if (fixtureOverride) {
            if (minecraft != null) minecraft.gui.setScreen(vanilla.lastScreen);
            return;
        }
        if (vanilla.uploadFinished || vanilla.errorMessage != null) {
            vanilla.onBack();
        } else {
            vanilla.onCancel();
        }
    }
}

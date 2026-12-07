package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoTaskScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

/**
 * Rodel adapter wrapping an already-started {@link RealmsLongRunningMcoTaskScreen} so no duplicate
 * background task thread is ever spawned.
 */
public final class RodelRealmsLongRunningTaskScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsLongRunningMcoTaskScreen vanilla;
    private @Nullable StatusProgressState state;
    private boolean shortcutsRegistered;

    public RodelRealmsLongRunningTaskScreen(RealmsLongRunningMcoTaskScreen vanilla) {
        super(vanilla.title != null ? vanilla.title : CommonComponents.EMPTY, vanilla.lastScreen);
        this.vanilla = vanilla;
    }

    public static RodelRealmsLongRunningTaskScreen fromVanilla(RealmsLongRunningMcoTaskScreen vanilla) {
        return new RodelRealmsLongRunningTaskScreen(vanilla);
    }

    @Override
    public boolean canInterruptWithAnotherScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (state == null) {
            String titleStr = vanilla.title != null ? vanilla.title.getString() : RodelRealmsHostHelper.tr("mco.selectServer.loading");
            state = new StatusProgressState(
                IconId.SYNC,
                RodelRealmsHostHelper.tr("rodel_ui.realms.task.eyebrow"),
                titleStr,
                null,
                null,
                StatusProgressState.Mode.INDETERMINATE,
                0f,
                true,
                CommonComponents.GUI_CANCEL.getString(),
                true,
                null,
                true,
                this::cancelTask
            );
        }
        super.init();
    }

    @Override
    public void tick() {
        super.tick();
        if (state != null && vanilla.title != null) {
            state.updateStatus(vanilla.title.getString(), null, StatusProgressState.Mode.INDETERMINATE, 0f);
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

    private void cancelTask() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        vanilla.cancel();
    }
}

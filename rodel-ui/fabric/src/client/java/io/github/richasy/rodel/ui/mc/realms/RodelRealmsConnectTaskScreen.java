package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.RealmsJoinInformation;
import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoConnectTaskScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Rodel adapter wrapping {@link RealmsLongRunningMcoConnectTaskScreen} while polling its live task
 * and displaying resolved region routing metadata without spawning a duplicate thread.
 */
public final class RodelRealmsConnectTaskScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsLongRunningMcoConnectTaskScreen vanilla;
    private @Nullable StatusProgressState state;
    private boolean shortcutsRegistered;

    public RodelRealmsConnectTaskScreen(RealmsLongRunningMcoConnectTaskScreen vanilla) {
        super(vanilla.title != null ? vanilla.title : CommonComponents.EMPTY, vanilla.lastScreen);
        this.vanilla = vanilla;
    }

    public static RodelRealmsConnectTaskScreen fromVanilla(RealmsLongRunningMcoConnectTaskScreen vanilla) {
        return new RodelRealmsConnectTaskScreen(vanilla);
    }

    @Override
    public boolean canInterruptWithAnotherScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (state == null) {
            String titleStr = vanilla.title != null ? vanilla.title.getString() : RodelRealmsHostHelper.tr("mco.connect.connecting");
            String regionHint = formatRegionHint(vanilla.serverAddress);
            state = new StatusProgressState(
                IconId.PLUG,
                RodelRealmsHostHelper.tr("rodel_ui.realms.task.eyebrow"),
                titleStr,
                null,
                regionHint,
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
        if (vanilla.task != null) {
            vanilla.task.tick();
        }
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

    private static @Nullable String formatRegionHint(@Nullable RealmsJoinInformation info) {
        if (info == null || info.regionData() == null || info.regionData().region() == null) {
            return null;
        }
        return Component.translatable(info.regionData().region().translationKey).getString();
    }
}

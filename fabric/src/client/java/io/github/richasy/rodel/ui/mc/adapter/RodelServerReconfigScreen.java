package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Architectural server reconfiguration screen replacing vanilla {@link ServerReconfigScreen},
 * continuing to drive {@link Connection#tick()} / {@link Connection#handleDisconnection()} every
 * tick and unlocking Disconnect cleanly after Minecraft's 600-tick (30-second) window.
 */
public final class RodelServerReconfigScreen extends RodelBackdropScreen {
    private static final int DISCONNECT_UNLOCK_TICKS = 600;

    private final Connection connection;
    private StatusProgressState state;
    private int delayTicker;

    public RodelServerReconfigScreen(Component title, Connection connection) {
        super(title);
        this.connection = connection;
    }

    public static RodelServerReconfigScreen fromVanilla(ServerReconfigScreen vanilla) {
        return new RodelServerReconfigScreen(vanilla.getTitle(), vanilla.connection);
    }

    public StatusProgressState state() {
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
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return StatusProgressView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        StatusProgressView.playEntrance(root, uiRoot().motion(), isHighContrast(), true);
    }

    @Override
    public void tick() {
        super.tick();
        delayTicker++;
        if (state != null) {
            if (delayTicker >= DISCONNECT_UNLOCK_TICKS) {
                state.updateAction(true, "");
            } else {
                int remainingSeconds = Math.max(1, (DISCONNECT_UNLOCK_TICKS - delayTicker + 19) / 20);
                state.updateAction(
                    false,
                    Component.translatable("rodel_ui.status.reconfig.disconnect_in", remainingSeconds).getString()
                );
            }
        }
        if (connection != null) {
            if (connection.isConnected()) {
                connection.tick();
            } else {
                connection.handleDisconnection();
            }
        }
    }

    private StatusProgressState buildState() {
        int initialSeconds = Math.max(1, (DISCONNECT_UNLOCK_TICKS - delayTicker + 19) / 20);
        boolean unlocked = delayTicker >= DISCONNECT_UNLOCK_TICKS;
        return new StatusProgressState(
            IconId.SYNC,
            Component.translatable("rodel_ui.status.eyebrow.reconfig").getString(),
            cleanCaption(getTitle().getString()),
            null,
            null,
            StatusProgressState.Mode.INDETERMINATE,
            0f,
            true,
            CommonComponents.GUI_DISCONNECT.getString(),
            unlocked,
            unlocked ? "" : Component.translatable("rodel_ui.status.reconfig.disconnect_in", initialSeconds).getString(),
            false,
            () -> {
                playClickSound();
                if (connection != null) {
                    connection.disconnect(ConnectScreen.ABORT_CONNECTION);
                }
            }
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}

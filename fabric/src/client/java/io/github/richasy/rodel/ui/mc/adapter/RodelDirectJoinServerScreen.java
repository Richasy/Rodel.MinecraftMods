package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.screens.multiplayer.DirectJoinServerState;
import io.github.richasy.rodel.ui.screens.multiplayer.DirectJoinServerView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Standalone Rodel architectural route for {@link DirectJoinServerScreen} when opened directly by
 * third-party mods or shortcuts.
 */
public final class RodelDirectJoinServerScreen extends RodelBackdropScreen {
    private final @Nullable Screen parentScreen;
    private final BooleanConsumer callback;
    private final ServerData serverData;
    private DirectJoinServerState state;
    private boolean shortcutsRegistered;

    public RodelDirectJoinServerScreen(
        @Nullable Screen lastScreen,
        BooleanConsumer callback,
        ServerData serverData
    ) {
        super(Component.translatable("selectServer.direct"), lastScreen);
        this.parentScreen = lastScreen;
        this.callback = callback != null ? callback : accepted -> {};
        this.serverData = serverData;
    }

    public static RodelDirectJoinServerScreen fromVanilla(DirectJoinServerScreen vanilla) {
        return new RodelDirectJoinServerScreen(vanilla.lastScreen, vanilla.callback, vanilla.serverData);
    }

    public DirectJoinServerState state() {
        return state;
    }

    @Override
    protected void init() {
        if (state == null) {
            String initialIp = minecraft != null && minecraft.options != null && minecraft.options.lastMpIp != null
                ? minecraft.options.lastMpIp
                : (serverData != null && serverData.ip != null ? serverData.ip : "");
            state = new DirectJoinServerState(
                Component.translatable("multiplayer.title").getString(),
                Component.translatable("selectServer.direct").getString(),
                Component.translatable("rodel_ui.multiplayer.direct_subtitle").getString(),
                Component.translatable("manageServer.enterIp").getString(),
                Component.translatable("rodel_ui.multiplayer.address_placeholder").getString(),
                Component.translatable("rodel_ui.multiplayer.address_required").getString(),
                Component.translatable("selectServer.select").getString(),
                CommonComponents.GUI_CANCEL.getString(),
                initialIp,
                ServerAddress::isValidAddress,
                this::onSubmitAddress,
                this::onCancelButton,
                this::onClose
            );
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return DirectJoinServerView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            DirectJoinServerView.registerShortcuts(uiRoot(), state);
        }
        if (firstInit && uiRoot().findById("direct-join-input") instanceof TextInput input) {
            uiRoot().focus(input);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        DirectJoinServerView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parentScreen)
        );
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void onClose() {
        persistLastIp();
        handoffFullscreenBlurReturn(parentScreen, "direct-join-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    @Override
    public void removed() {
        persistLastIp();
        super.removed();
    }

    private void onSubmitAddress(String address) {
        playClickSound();
        if (serverData != null) {
            serverData.ip = address;
        }
        persistLastIp();
        callback.accept(true);
    }

    private void onCancelButton() {
        playClickSound();
        persistLastIp();
        callback.accept(false);
    }

    private void persistLastIp() {
        if (minecraft != null && minecraft.options != null && state != null) {
            minecraft.options.lastMpIp = state.address().get();
            minecraft.options.save();
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}

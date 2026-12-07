package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.screens.multiplayer.ManageServerState;
import io.github.richasy.rodel.ui.screens.multiplayer.ManageServerView;
import io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Standalone Rodel architectural route for {@link ManageServerScreen} when opened directly by
 * third-party mods or shortcuts.
 */
public final class RodelManageServerScreen extends RodelBackdropScreen {
    private final @Nullable Screen parentScreen;
    private final BooleanConsumer callback;
    private final ServerData serverData;
    private ManageServerState state;
    private boolean shortcutsRegistered;

    public RodelManageServerScreen(
        @Nullable Screen lastScreen,
        Component title,
        BooleanConsumer callback,
        ServerData serverData
    ) {
        super(title != null ? title : Component.translatable("manageServer.add.title"), lastScreen);
        this.parentScreen = lastScreen;
        this.callback = callback != null ? callback : accepted -> {};
        this.serverData = serverData;
    }

    public static RodelManageServerScreen fromVanilla(ManageServerScreen vanilla) {
        return new RodelManageServerScreen(
            vanilla.lastScreen,
            vanilla.getTitle(),
            vanilla.callback,
            vanilla.serverData
        );
    }

    public ManageServerState state() {
        return state;
    }

    @Override
    protected void init() {
        if (state == null) {
            boolean editing = serverData != null && serverData.ip != null && !serverData.ip.isBlank();
            String subtitle = Component.translatable(
                editing ? "rodel_ui.multiplayer.edit_subtitle" : "rodel_ui.multiplayer.add_subtitle"
            ).getString();
            String initialName = serverData != null && serverData.name != null ? serverData.name : "";
            String initialIp = serverData != null && serverData.ip != null ? serverData.ip : "";
            String initialPolicy = fromPackStatus(serverData != null ? serverData.getResourcePackStatus() : null);

            state = new ManageServerState(
                Component.translatable("multiplayer.title").getString(),
                getTitle().getString(),
                subtitle,
                Component.translatable("manageServer.enterName").getString(),
                Component.translatable("rodel_ui.multiplayer.name_placeholder").getString(),
                Component.translatable("manageServer.enterIp").getString(),
                Component.translatable("rodel_ui.multiplayer.address_placeholder").getString(),
                Component.translatable("rodel_ui.multiplayer.resource_packs").getString(),
                ServerData.ServerPackStatus.PROMPT.getName().getString(),
                ServerData.ServerPackStatus.ENABLED.getName().getString(),
                ServerData.ServerPackStatus.DISABLED.getName().getString(),
                Component.translatable("rodel_ui.multiplayer.address_required").getString(),
                CommonComponents.GUI_DONE.getString(),
                CommonComponents.GUI_CANCEL.getString(),
                initialName,
                initialIp,
                initialPolicy,
                ServerAddress::isValidAddress,
                this::onSaveServer,
                this::onCancelButton,
                this::onClose
            );
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return ManageServerView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ManageServerView.registerShortcuts(uiRoot(), state);
        }
        if (firstInit && uiRoot().findById("manage-server-name") instanceof TextInput input) {
            uiRoot().focus(input);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ManageServerView.playEntrance(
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
        handoffFullscreenBlurReturn(parentScreen, "manage-server-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void onSaveServer(String name, String address, String packPolicy) {
        playClickSound();
        if (serverData != null) {
            String resolvedName = name.isBlank()
                ? Component.translatable("selectServer.defaultName").getString()
                : name;
            serverData.name = resolvedName;
            serverData.ip = address;
            serverData.setResourcePackStatus(toPackStatus(packPolicy));
        }
        callback.accept(true);
    }

    private void onCancelButton() {
        playClickSound();
        callback.accept(false);
    }

    private static String fromPackStatus(ServerData.@Nullable ServerPackStatus status) {
        if (status == ServerData.ServerPackStatus.ENABLED) {
            return ServerEntryModel.PACK_POLICY_ENABLED;
        }
        if (status == ServerData.ServerPackStatus.DISABLED) {
            return ServerEntryModel.PACK_POLICY_DISABLED;
        }
        return ServerEntryModel.PACK_POLICY_PROMPT;
    }

    private static ServerData.ServerPackStatus toPackStatus(String policy) {
        if (ServerEntryModel.PACK_POLICY_ENABLED.equalsIgnoreCase(policy)) {
            return ServerData.ServerPackStatus.ENABLED;
        }
        if (ServerEntryModel.PACK_POLICY_DISABLED.equalsIgnoreCase(policy)) {
            return ServerData.ServerPackStatus.DISABLED;
        }
        return ServerData.ServerPackStatus.PROMPT;
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}

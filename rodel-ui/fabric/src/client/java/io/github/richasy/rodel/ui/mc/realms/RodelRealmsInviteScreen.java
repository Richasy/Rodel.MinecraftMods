package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsFormDialogState;
import io.github.richasy.rodel.ui.screens.realms.RealmsFormDialogView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel adapter for {@link RealmsInviteScreen}.
 */
public final class RodelRealmsInviteScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsConfigureWorldScreen parentScreen;
    private final RealmsServer serverData;
    private @Nullable RealmsFormDialogState state;
    private boolean shortcutsRegistered;

    public RodelRealmsInviteScreen(RealmsConfigureWorldScreen parentScreen, RealmsServer serverData) {
        super(Component.translatable("mco.configure.world.buttons.invite"), parentScreen);
        this.parentScreen = parentScreen;
        this.serverData = serverData;
    }

    public static RodelRealmsInviteScreen fromVanilla(RealmsInviteScreen vanilla) {
        return new RodelRealmsInviteScreen(vanilla.configureScreen, vanilla.serverData);
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new RealmsFormDialogState(
                IconId.PEOPLE,
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite.eyebrow"),
                RodelRealmsHostHelper.tr("mco.configure.world.buttons.invite"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite.subtitle"),
                List.of(new RealmsModels.FormField(
                    "player",
                    RodelRealmsHostHelper.tr("mco.configure.world.invite.profile.name"),
                    RodelRealmsHostHelper.tr("rodel_ui.realms.invite.placeholder"),
                    "",
                    true,
                    32
                )),
                RodelRealmsHostHelper.tr("mco.configure.world.buttons.invite"),
                CommonComponents.GUI_CANCEL.getString()
            );
            state.setOnCancel(this::onClose);
            state.setOnSubmit(values -> {
                String name = values.getOrDefault("player", "").trim();
                if (name.isEmpty() || state == null) return;
                RodelRealmsHostHelper.playClickSound(minecraft);
                state.setBusy(true);
                CompletableFuture.supplyAsync(() -> parentScreen.invitePlayer(serverData.id, name), Util.ioPool())
                    .thenAcceptAsync(ok -> {
                        if (state == null) return;
                        state.setBusy(false);
                        if (Boolean.TRUE.equals(ok)) {
                            onClose();
                        } else {
                            state.setError(RodelRealmsHostHelper.tr("mco.configure.world.players.error"));
                        }
                    }, runnable -> {
                        if (minecraft != null) minecraft.execute(runnable);
                    });
            });
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsFormDialogView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsFormDialogView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsFormDialogView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-form-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }
}

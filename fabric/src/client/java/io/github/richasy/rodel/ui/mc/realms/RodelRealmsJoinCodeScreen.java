package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.gui.screens.RealmsJoinRealmWithCodeScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsFormDialogState;
import io.github.richasy.rodel.ui.screens.realms.RealmsFormDialogView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel adapter for {@link RealmsJoinRealmWithCodeScreen}.
 */
public final class RodelRealmsJoinCodeScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final @Nullable Screen parentScreen;
    private final Runnable onJoin;
    private @Nullable RealmsFormDialogState state;
    private boolean shortcutsRegistered;

    public RodelRealmsJoinCodeScreen(@Nullable Screen parentScreen, Runnable onJoin) {
        super(Component.translatable("mco.selectServer.joinCode.title"), parentScreen);
        this.parentScreen = parentScreen;
        this.onJoin = onJoin != null ? onJoin : () -> {};
    }

    public static RodelRealmsJoinCodeScreen fromVanilla(RealmsJoinRealmWithCodeScreen vanilla) {
        return new RodelRealmsJoinCodeScreen(vanilla.lastScreen, vanilla.onJoin);
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new RealmsFormDialogState(
                IconId.LINK,
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite.eyebrow"),
                RodelRealmsHostHelper.tr("mco.selectServer.joinCode.title"),
                RodelRealmsHostHelper.tr("mco.selectServer.joinCode.hint"),
                List.of(new RealmsModels.FormField(
                    "code",
                    RodelRealmsHostHelper.tr("mco.selectServer.joinCode"),
                    "ABCD-EFGH-IJKL",
                    "",
                    true,
                    32
                )),
                RodelRealmsHostHelper.tr("mco.selectServer.joinCode.select"),
                CommonComponents.GUI_CANCEL.getString()
            );
            state.setOnCancel(this::onClose);
            state.setOnSubmit(values -> {
                String code = values.getOrDefault("code", "").trim();
                if (code.isEmpty() || state == null) return;
                RodelRealmsHostHelper.playClickSound(minecraft);
                state.setBusy(true);
                CompletableFuture.supplyAsync(() -> {
                    try {
                        RealmsClient.getOrCreate().redeemInviteCode(code);
                        return true;
                    } catch (Exception e) {
                        return false;
                    }
                }, Util.ioPool()).thenAcceptAsync(ok -> {
                    if (state == null) return;
                    state.setBusy(false);
                    if (Boolean.TRUE.equals(ok)) {
                        onJoin.run();
                        onClose();
                    } else {
                        state.setError(RodelRealmsHostHelper.tr("mco.selectServer.joinCode.invalid"));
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

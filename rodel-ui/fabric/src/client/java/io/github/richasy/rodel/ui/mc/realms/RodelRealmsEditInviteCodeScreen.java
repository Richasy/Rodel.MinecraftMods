package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.dto.InviteCode;
import com.mojang.realmsclient.gui.screens.configuration.InviteCodeExpiration;
import com.mojang.realmsclient.gui.screens.configuration.RealmsEditInviteCodeScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteCodesScreen;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsEditInviteCodeState;
import io.github.richasy.rodel.ui.screens.realms.RealmsEditInviteCodeView;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel adapter for {@link RealmsEditInviteCodeScreen}.
 */
public final class RodelRealmsEditInviteCodeScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsInviteCodesScreen parentScreen;
    private final long realmId;
    private final @Nullable InviteCode existing;
    private final boolean initialActive;
    private final InviteCodeExpiration initialExpiration;
    private @Nullable RealmsEditInviteCodeState state;
    private boolean shortcutsRegistered;

    public RodelRealmsEditInviteCodeScreen(
        RealmsInviteCodesScreen parentScreen,
        long realmId,
        @Nullable InviteCode existing,
        boolean initialActive,
        InviteCodeExpiration initialExpiration
    ) {
        super(Component.translatable("mco.configure.world.invite_codes.edit.title"), parentScreen);
        this.parentScreen = parentScreen;
        this.realmId = realmId;
        this.existing = existing;
        this.initialActive = initialActive;
        this.initialExpiration = initialExpiration != null ? initialExpiration : InviteCodeExpiration.NEVER;
    }

    public static RodelRealmsEditInviteCodeScreen fromVanilla(RealmsEditInviteCodeScreen vanilla) {
        return new RodelRealmsEditInviteCodeScreen(
            vanilla.parentScreen,
            vanilla.realmId,
            vanilla.inviteCode,
            vanilla.active,
            vanilla.expiration
        );
    }

    @Override
    protected void init() {
        if (state == null) {
            InviteCodeExpiration[] values = InviteCodeExpiration.values();
            List<String> labels = Arrays.stream(values).map(v -> v.getLabel().getString()).toList();
            int initialIdx = Arrays.asList(values).indexOf(initialExpiration);
            state = new RealmsEditInviteCodeState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite.eyebrow"),
                RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.edit.title"),
                existing != null ? existing.code() : null,
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite_codes.active"),
                RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.edit.expiration_date"),
                labels,
                CommonComponents.GUI_DONE.getString(),
                CommonComponents.GUI_CANCEL.getString(),
                initialActive,
                Math.max(0, initialIdx)
            );
            state.setOnCancel(this::onClose);
            state.setOnSave(this::saveAndClose);
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsEditInviteCodeView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsEditInviteCodeView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsEditInviteCodeView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-edit-code-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void saveAndClose() {
        if (state == null) return;
        RodelRealmsHostHelper.playClickSound(minecraft);
        InviteCodeExpiration[] values = InviteCodeExpiration.values();
        int idx = Math.max(0, Math.min(values.length - 1, state.expirationIndex().get()));
        InviteCodeExpiration chosen = values[idx];
        boolean active = state.active().get();
        Instant existingExp = existing != null ? existing.expirationDate() : null;
        Instant resolved = InviteCodeExpiration.resolveExpirationDate(existingExp, chosen, chosen != initialExpiration, Instant.now());
        CompletableFuture.runAsync(() -> {
            try {
                if (existing == null) {
                    RealmsClient.getOrCreate().createInviteCode(realmId, active, resolved);
                } else {
                    RealmsClient.getOrCreate().updateInviteCode(realmId, existing.code(), active, resolved);
                }
            } catch (Exception ignored) {}
        }, Util.ioPool()).thenRunAsync(() -> {
            if (parentScreen != null) {
                parentScreen.refreshInviteCodes();
            }
            onClose();
        }, runnable -> {
            if (minecraft != null) minecraft.execute(runnable);
        });
    }
}

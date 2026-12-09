package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.dto.PendingInvite;
import com.mojang.realmsclient.gui.screens.RealmsPendingInvitesScreen;
import com.mojang.realmsclient.util.RealmsUtil;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.realms.RealmsPendingInvitesState;
import io.github.richasy.rodel.ui.screens.realms.RealmsPendingInvitesView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel adapter for {@link RealmsPendingInvitesScreen}, reusing the vanilla screen's
 * {@code pendingInvites} future without spawning a second fetch request.
 */
public final class RodelRealmsPendingInvitesScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final @Nullable Screen parentScreen;
    private final CompletableFuture<List<PendingInvite>> pendingInvitesFuture;
    private final List<PendingInvite> loaded = new ArrayList<>();
    private @Nullable RealmsPendingInvitesState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;

    public RodelRealmsPendingInvitesScreen(
        @Nullable Screen lastScreen,
        Component title,
        CompletableFuture<List<PendingInvite>> pendingInvitesFuture
    ) {
        super(title, lastScreen);
        this.parentScreen = lastScreen;
        this.pendingInvitesFuture = pendingInvitesFuture;
    }

    public static RodelRealmsPendingInvitesScreen fromVanilla(RealmsPendingInvitesScreen vanilla) {
        return new RodelRealmsPendingInvitesScreen(vanilla.lastScreen, vanilla.getTitle(), vanilla.pendingInvites);
    }

    public @Nullable RealmsPendingInvitesState state() { return state; }

    public void injectFixtureInvites(List<PendingInvite> items) {
        this.fixtureOverride = true;
        this.loaded.clear();
        this.loaded.addAll(items);
        pushLoaded(false);
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new RealmsPendingInvitesState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.eyebrow"),
                getTitle().getString(),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("mco.invites.button.accept"),
                RodelRealmsHostHelper.tr("mco.invites.button.reject"),
                RodelRealmsHostHelper.tr("mco.invites.nopending"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.none"),
                RodelRealmsHostHelper.tr("mco.selectServer.loading"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.owner_label")
            );
            state.setOnBack(this::onClose);
            state.setOnAccept(id -> respond(id, true));
            state.setOnReject(id -> respond(id, false));
            if (fixtureOverride) {
                pushLoaded(false);
            } else {
                pendingInvitesFuture.thenAcceptAsync(list -> {
                    loaded.clear();
                    if (list != null) loaded.addAll(list);
                    pushLoaded(false);
                }, runnable -> {
                    if (minecraft != null) minecraft.execute(runnable);
                });
            }
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsPendingInvitesView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsPendingInvitesView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsPendingInvitesView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-invites-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void respond(String invitationId, boolean accept) {
        RodelRealmsHostHelper.playClickSound(minecraft);
        loaded.removeIf(i -> invitationId.equals(i.invitationId()));
        pushLoaded(false);
        if (!fixtureOverride) {
            CompletableFuture.runAsync(() -> {
                try {
                    if (accept) {
                        RealmsClient.getOrCreate().acceptInvitation(invitationId);
                        RealmsMainScreen.refreshServerList();
                    } else {
                        RealmsClient.getOrCreate().rejectInvitation(invitationId);
                    }
                    RealmsMainScreen.refreshPendingInvites();
                } catch (Exception ignored) {
                }
            }, Util.ioPool());
        }
    }

    private void pushLoaded(boolean isLoading) {
        if (state == null) return;
        List<RealmsModels.PendingInviteItem> items = new ArrayList<>(loaded.size());
        for (PendingInvite p : loaded) {
            String dateText = p.date() != null ? RealmsUtil.convertToAgePresentationFromInstant(p.date()).getString() : "";
            items.add(new RealmsModels.PendingInviteItem(p.invitationId(), p.realmName(), p.realmOwnerName(), dateText));
        }
        state.updateInvites(items, isLoading);
    }
}

package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.dto.RealmsNotification;
import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.dto.RealmsServerPlayerLists;
import com.mojang.realmsclient.gui.screens.RealmsCreateRealmScreen;
import com.mojang.realmsclient.gui.screens.RealmsJoinRealmWithCodeScreen;
import com.mojang.realmsclient.gui.screens.RealmsPdpScreen;
import com.mojang.realmsclient.gui.screens.RealmsPendingInvitesScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.FullscreenFrostedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.realms.RealmsHubState;
import io.github.richasy.rodel.ui.screens.realms.RealmsHubView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;
import net.minecraft.util.Util;
import net.minecraft.world.item.component.ResolvableProfile;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel Living Game UI hub adapter for {@link RealmsMainScreen}, extending the vanilla class to
 * preserve parent-screen type contracts across {@code RealmsConfigureWorldScreen} and
 * {@code RealmsCreateRealmScreen}.
 */
public final class RodelRealmsMainScreen extends RealmsMainScreen implements FullscreenFrostedScreen, RodelRealmsScreenMarker {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parentScreen;
    private final Map<Long, RealmsServer> serverIndex = new LinkedHashMap<>();
    private final Map<String, RealmsNotification> notificationIndex = new LinkedHashMap<>();

    private @Nullable RealmsHubState state;
    private boolean playedEntrance;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;
    private int pendingInvitesCount;
    private boolean unreadNews;
    private @Nullable URI newsLink;
    private int pollCooldown;

    public RodelRealmsMainScreen(@Nullable Screen lastScreen) {
        super(lastScreen);
        this.parentScreen = lastScreen;
    }

    public static RodelRealmsMainScreen fromVanilla(RealmsMainScreen vanilla) {
        RodelRealmsMainScreen screen = new RodelRealmsMainScreen(vanilla.lastScreen);
        if (vanilla.serverList != null) {
            screen.serverList = vanilla.serverList;
        }
        if (vanilla.onlinePlayersPerRealm != null) {
            screen.onlinePlayersPerRealm = vanilla.onlinePlayersPerRealm;
        }
        if (vanilla.notifications != null && !vanilla.notifications.isEmpty()) {
            screen.notifications.addAll(vanilla.notifications);
        }
        screen.trialAvailable = vanilla.trialAvailable;
        return screen;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable RealmsHubState state() {
        return state;
    }

    /**
     * Injects deterministic client-side fixtures for offline visual verification and GameTests.
     */
    public void injectFixtureData(
        List<RealmsServer> servers,
        @Nullable RealmsServerPlayerLists onlinePlayers,
        List<RealmsNotification> notifs,
        int pendingInvites,
        boolean hasUnreadNews,
        boolean isTrialAvailable
    ) {
        this.fixtureOverride = true;
        this.pendingInvitesCount = Math.max(0, pendingInvites);
        this.unreadNews = hasUnreadNews;
        this.trialAvailable = isTrialAvailable;
        if (onlinePlayers != null) {
            this.onlinePlayersPerRealm = onlinePlayers;
        }
        this.notifications.clear();
        if (notifs != null) {
            this.notifications.addAll(notifs);
        }
        if (this.serverList != null) {
            this.serverList.updateServersList(servers != null ? servers : List.of());
        } else {
            this.serverIndex.clear();
            if (servers != null) {
                for (RealmsServer s : servers) {
                    this.serverIndex.put(s.id, s);
                }
            }
        }
        if (state != null) {
            syncFromModel(servers != null ? servers : List.of(), false);
        }
    }

    @Override
    public void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildState();
            if (fixtureOverride) {
                syncFromModel(List.copyOf(serverIndex.values()), false);
            } else {
                pullFromMinecraftFetcher(true);
            }
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = RealmsHubView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, RodelRealmsHostHelper.preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            RealmsHubView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            RealmsHubView.playEntrance(
                tree,
                host.uiRoot().motion(),
                RodelRealmsHostHelper.isHighContrast(minecraft),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }
    }

    @Override
    protected void repositionElements() {}

    @Override
    protected void setInitialFocus() {}

    @Override
    public Component getNarrationMessage() {
        return getTitle();
    }

    @Override
    public void tick() {
        if (fixtureOverride) {
            return;
        }
        if (dataSubscription != null) {
            dataSubscription.tick();
        }
        if (--pollCooldown <= 0) {
            pollCooldown = 20;
            pullFromMinecraftFetcher(false);
        }
    }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "realms-hub-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        RodelRealmsHostHelper.extractLivingBackdrop(
            minecraft, host, graphics, width, height, mouseX, mouseY, () -> extractPanorama(graphics)
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (state == null) {
            init();
        }
        RealmsHubState current = state;
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            RodelRealmsHostHelper.preferredThemeMode(),
            () -> "RodelRealmsMainScreen · realms=" + serverIndex.size(),
            (w, h) -> RealmsHubView.compose(current, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return host.mouseClicked(event); }
    @Override
    public boolean mouseReleased(MouseButtonEvent event) { return host.mouseReleased(event); }
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return host.mouseDragged(event); }
    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) { return host.mouseScrolled(mx, my, sx, sy); }
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) return true;
        if (event.isEscape()) {
            onClose();
            return true;
        }
        return false;
    }
    @Override
    public boolean keyReleased(KeyEvent event) { return host.keyReleased(event) || super.keyReleased(event); }
    @Override
    public boolean charTyped(CharacterEvent event) { return host.charTyped(event) || super.charTyped(event); }
    @Override
    public boolean preeditUpdated(PreeditEvent event) { return host.preeditUpdated(event) || super.preeditUpdated(event); }
    @Override
    public boolean capturesInput() { return host.capturesTextInput() || super.capturesInput(); }
    @Override
    public boolean isInputCaptured() { return host.capturesTextInput() || super.isInputCaptured(); }

    private RealmsHubState buildState() {
        RealmsHubState.Strings strings = new RealmsHubState.Strings(
            RodelRealmsHostHelper.tr("rodel_ui.realms.eyebrow"),
            RodelRealmsHostHelper.tr("menu.online"),
            CommonComponents.GUI_BACK.getString(),
            RodelRealmsHostHelper.tr("rodel_ui.realms.search_placeholder"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.filter.all"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.filter.owned"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.filter.invited"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.filter.snapshot"),
            RodelRealmsHostHelper.tr("mco.selectServer.joinCode"),
            RodelRealmsHostHelper.tr("mco.invites.title"),
            RodelRealmsHostHelper.tr("mco.news"),
            RodelRealmsHostHelper.tr("mco.selectServer.purchase"),
            RodelRealmsHostHelper.tr("selectServer.refresh"),
            RodelRealmsHostHelper.tr("mco.selectServer.play"),
            RodelRealmsHostHelper.tr("mco.selectServer.configure"),
            RodelRealmsHostHelper.tr("mco.selectServer.expiredRenew"),
            RodelRealmsHostHelper.tr("mco.selectServer.leave"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.learn_more"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.owner_label"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.status.open"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.status.closed"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.status.expired"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.status.uninitialized"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.hardcore"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.minigame"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.snapshot"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.online_count"),
            RodelRealmsHostHelper.tr("mco.selectServer.loading"),
            RodelRealmsHostHelper.tr("mco.selectServer.noRealms"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.select_prompt.desc"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.no_matches.title"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.no_matches.desc"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.select_prompt.title"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.select_prompt.desc"),
            RodelRealmsHostHelper.tr("mco.compatibility.incompatible.popup.title"),
            RodelRealmsHostHelper.tr("mco.compatibility.incompatible.releaseType.popup.message"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.online_players_label")
        );

        RealmsHubState st = new RealmsHubState(strings);
        st.setOnBack(this::onClose);
        st.setOnRefresh(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (!fixtureOverride) {
                RealmsMainScreen.refreshServerList();
                RealmsMainScreen.refreshPendingInvites();
                pullFromMinecraftFetcher(true);
            }
        });
        st.setOnOpenJoinCode(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (minecraft != null) {
                minecraft.gui.setScreen(new RealmsJoinRealmWithCodeScreen(this, RealmsMainScreen::refreshServerList));
            }
        });
        st.setOnOpenPendingInvites(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (minecraft != null) {
                minecraft.gui.setScreen(new RealmsPendingInvitesScreen(this, Component.translatable("mco.invites.title")));
            }
        });
        st.setOnOpenNews(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (minecraft != null && newsLink != null) {
                ConfirmLinkScreen.confirmLinkNow(this, newsLink);
            } else if (minecraft != null) {
                ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.BUY_REALMS);
            }
        });
        st.setOnAddRealm(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (minecraft != null) {
                minecraft.gui.setScreen(new RealmsPdpScreen(this, trialAvailable, () -> {}));
            }
        });
        st.setOnLearnMore(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (minecraft != null) {
                minecraft.gui.setScreen(new RealmsPdpScreen(this, trialAvailable, () -> {}));
            }
        });
        st.setOnPlay(id -> {
            RealmsServer server = serverIndex.get(id);
            if (server != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (server.state == RealmsServer.State.UNINITIALIZED) {
                    minecraft.gui.setScreen(new RealmsCreateRealmScreen(this, server, server.isSnapshotRealm()));
                } else {
                    RealmsMainScreen.play(server, this);
                }
            }
        });
        st.setOnConfigure(id -> {
            RealmsServer server = serverIndex.get(id);
            if (server != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsConfigureWorldScreen(this, server.id));
            }
        });
        st.setOnRenew(id -> {
            RealmsServer server = serverIndex.get(id);
            if (server != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                URI uri = CommonLinks.extendRealms(
                    server.remoteSubscriptionId != null ? server.remoteSubscriptionId : "",
                    minecraft.getUser().getProfileId(),
                    server.expiredTrial ? CommonLinks.ExtensionReference.EXPIRED_TRIAL : CommonLinks.ExtensionReference.EXPIRED_REALM
                );
                ConfirmLinkScreen.confirmLinkNow(this, uri);
            }
        });
        st.setOnLeave(id -> {
            RealmsServer server = serverIndex.get(id);
            if (server != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                CompletableFuture.runAsync(() -> {
                    try {
                        RealmsClient.getOrCreate().uninviteMyselfFrom(server.id);
                        RealmsMainScreen.refreshServerList();
                    } catch (Exception ignored) {
                    }
                }, Util.ioPool());
            }
        });
        st.setOnDismissNotification(id -> {
            RealmsNotification notif = notificationIndex.remove(id);
            notifications.remove(notif);
            if (state != null) {
                state.updateNotifications(buildNotificationModels());
            }
            if (notif != null && !fixtureOverride) {
                UUID uuid = notif.uuid();
                CompletableFuture.runAsync(() -> {
                    try {
                        RealmsClient.getOrCreate().notificationsDismiss(List.of(uuid));
                    } catch (Exception ignored) {
                    }
                }, Util.ioPool());
            }
        });
        st.setOnOpenNotification(id -> {
            RealmsNotification notif = notificationIndex.get(id);
            if (notif instanceof RealmsNotification.VisitUrl visit && visit.url != null && minecraft != null) {
                ConfirmLinkScreen.confirmLinkNow(this, visit.url);
            } else if (notif instanceof RealmsNotification.InfoPopup popup && popup.urlButton != null && minecraft != null) {
                ConfirmLinkScreen.confirmLinkNow(this, popup.urlButton.url());
            }
        });
        return st;
    }

    private void pullFromMinecraftFetcher(boolean initial) {
        if (minecraft == null || state == null) {
            return;
        }
        List<RealmsServer> servers = new ArrayList<>();
        if (serverList != null) {
            for (RealmsServer s : serverList) {
                servers.add(s);
            }
        }
        if (availableSnapshotServers != null) {
            servers.addAll(availableSnapshotServers);
        }
        var fetcher = minecraft.realmsDataFetcher();
        if (fetcher != null) {
            if (dataSubscription == null) {
                dataSubscription = fetcher.dataFetcher.createSubscription();
                dataSubscription.subscribe(fetcher.serverListUpdateTask, data -> {
                    List<RealmsServer> list = new ArrayList<>();
                    if (data.serverList() != null) list.addAll(data.serverList());
                    if (data.availableSnapshotServers() != null) list.addAll(data.availableSnapshotServers());
                    syncFromModel(list, false);
                });
                dataSubscription.subscribe(fetcher.pendingInvitesTask, count -> {
                    pendingInvitesCount = count != null ? count : 0;
                    if (state != null) {
                        state.updateIndicators(pendingInvitesCount, unreadNews, trialAvailable, RealmsMainScreen.isSnapshot());
                    }
                });
                dataSubscription.subscribe(fetcher.newsTask, news -> {
                    fetcher.newsManager.updateUnreadNews(news);
                    unreadNews = fetcher.newsManager.hasUnreadNews();
                    newsLink = fetcher.newsManager.newsLink();
                    if (state != null) {
                        state.updateIndicators(pendingInvitesCount, unreadNews, trialAvailable, RealmsMainScreen.isSnapshot());
                    }
                });
                dataSubscription.subscribe(fetcher.notificationsTask, list -> {
                    notifications.clear();
                    if (list != null) notifications.addAll(list);
                    if (state != null) state.updateNotifications(buildNotificationModels());
                });
                dataSubscription.subscribe(fetcher.onlinePlayersTask, players -> {
                    onlinePlayersPerRealm = players;
                    syncFromModel(List.copyOf(serverIndex.values()), false);
                });
                dataSubscription.subscribe(fetcher.trialAvailabilityTask, avail -> {
                    trialAvailable = Boolean.TRUE.equals(avail);
                    if (state != null) {
                        state.updateIndicators(pendingInvitesCount, unreadNews, trialAvailable, RealmsMainScreen.isSnapshot());
                    }
                });
            }
            dataSubscription.forceUpdate();
        }
        syncFromModel(servers, initial && servers.isEmpty());
    }

    private void syncFromModel(List<RealmsServer> servers, boolean loading) {
        if (state == null) {
            return;
        }
        serverIndex.clear();
        List<RealmsModels.RealmSummary> summaries = new ArrayList<>(servers.size());
        for (RealmsServer s : servers) {
            serverIndex.put(s.id, s);
            boolean selfOwned = isSelfOwnedServer(s);
            RealmsModels.RealmStatus status = s.expired
                ? RealmsModels.RealmStatus.EXPIRED
                : switch (s.state) {
                    case OPEN -> RealmsModels.RealmStatus.OPEN;
                    case UNINITIALIZED -> RealmsModels.RealmStatus.UNINITIALIZED;
                    default -> RealmsModels.RealmStatus.CLOSED;
                };
            List<String> onlineNames = new ArrayList<>();
            if (onlinePlayersPerRealm != null) {
                List<ResolvableProfile> profiles = onlinePlayersPerRealm.getProfileResultsFor(s.id);
                if (profiles != null) {
                    for (ResolvableProfile p : profiles) {
                        p.name().ifPresent(onlineNames::add);
                    }
                }
            }
            summaries.add(new RealmsModels.RealmSummary(
                s.id,
                s.getName() != null ? s.getName() : "",
                s.getDescription() != null ? s.getDescription() : "",
                s.owner != null ? s.owner : "",
                selfOwned,
                status,
                s.expiredTrial,
                s.daysLeft,
                s.isHardcore,
                s.isMinigameActive(),
                s.getMinigameName() != null ? s.getMinigameName() : "",
                s.isSnapshotRealm(),
                s.activeVersion != null ? s.activeVersion : "",
                s.isCompatible(),
                s.needsUpgrade(),
                s.needsDowngrade(),
                onlineNames.size(),
                onlineNames,
                s.state == RealmsServer.State.UNINITIALIZED || (!s.expired && s.state == RealmsServer.State.OPEN),
                selfOwned && !s.expired && s.state != RealmsServer.State.UNINITIALIZED,
                selfOwned && s.expired,
                !selfOwned
            ));
        }
        state.updateIndicators(pendingInvitesCount, unreadNews, trialAvailable, RealmsMainScreen.isSnapshot());
        state.updateNotifications(buildNotificationModels());
        state.updateRealms(summaries, loading);
    }

    private List<RealmsModels.NotificationItem> buildNotificationModels() {
        notificationIndex.clear();
        List<RealmsModels.NotificationItem> out = new ArrayList<>();
        for (RealmsNotification n : notifications) {
            String id = n.uuid() != null ? n.uuid().toString() : String.valueOf(out.size());
            notificationIndex.put(id, n);
            if (n instanceof RealmsNotification.VisitUrl v) {
                String msg = v.getMessage() != null ? v.getMessage().getString() : "";
                String btn = v.buttonText != null ? v.buttonText.createComponent(Component.translatable("mco.notification.visitUrl.buttonText.default")).getString() : null;
                out.add(new RealmsModels.NotificationItem(id, RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.title"), msg, btn, v.dismissable()));
            } else if (n instanceof RealmsNotification.InfoPopup p) {
                String title = p.title != null ? p.title.createComponent(Component.translatable("rodel_ui.realms.notifications.title")).getString() : RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.title");
                String msg = p.message != null ? p.message.createComponent(CommonComponents.EMPTY).getString() : "";
                String btn = p.urlButton != null && p.urlButton.urlText() != null ? p.urlButton.urlText().createComponent(CommonComponents.GUI_CONTINUE).getString() : null;
                out.add(new RealmsModels.NotificationItem(id, title, msg, btn, p.dismissable()));
            }
        }
        return out;
    }
}

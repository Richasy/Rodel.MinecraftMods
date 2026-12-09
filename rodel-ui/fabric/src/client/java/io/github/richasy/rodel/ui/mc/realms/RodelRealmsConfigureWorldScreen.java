package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.dto.PlayerInfo;
import com.mojang.realmsclient.dto.PreferredRegionsDto;
import com.mojang.realmsclient.dto.RealmTierConfigurationDto;
import com.mojang.realmsclient.dto.RealmsRegion;
import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.dto.RealmsSlot;
import com.mojang.realmsclient.dto.RegionDataDto;
import com.mojang.realmsclient.dto.RegionSelectionPreference;
import com.mojang.realmsclient.dto.RegionSelectionPreferenceDto;
import com.mojang.realmsclient.dto.Subscription;
import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoTaskScreen;
import com.mojang.realmsclient.gui.screens.RealmsResetWorldScreen;
import com.mojang.realmsclient.gui.screens.RealmsSelectWorldTemplateScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsBackupScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteCodesScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsPreferredRegionSelectionScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsSettingsTab;
import com.mojang.realmsclient.gui.screens.configuration.RealmsSlotOptionsScreen;
import com.mojang.realmsclient.util.task.SwitchMinigameTask;
import com.mojang.realmsclient.util.task.SwitchSlotTask;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.FullscreenFrostedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.realms.RealmsConfigureState;
import io.github.richasy.rodel.ui.screens.realms.RealmsConfigureView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Unified 4-tab Rodel workbench for {@link RealmsConfigureWorldScreen}, extending the vanilla
 * class to preserve parent-screen type contracts across all configuration child screens.
 */
public final class RodelRealmsConfigureWorldScreen extends RealmsConfigureWorldScreen implements FullscreenFrostedScreen, RodelRealmsScreenMarker {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);

    private final RodelScreenHost host = new RodelScreenHost();
    private @Nullable RealmsConfigureState state;
    private boolean playedEntrance;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;
    private RegionSelectionPreference selectedRegionPreference = RegionSelectionPreference.DEFAULT_SELECTION;
    private @Nullable RealmsRegion selectedRegion;

    public RodelRealmsConfigureWorldScreen(
        RealmsMainScreen lastScreen,
        long serverId,
        @Nullable RealmsServer serverData,
        @Nullable PreferredRegionsDto regions
    ) {
        super(lastScreen, serverId, serverData, regions);
    }

    public static RodelRealmsConfigureWorldScreen fromVanilla(RealmsConfigureWorldScreen vanilla) {
        RodelRealmsConfigureWorldScreen screen = new RodelRealmsConfigureWorldScreen(
            vanilla.lastScreen,
            vanilla.serverId,
            vanilla.serverData,
            vanilla.regions
        );
        screen.subscription = vanilla.subscription;
        screen.tierConfiguration = vanilla.tierConfiguration;
        screen.tierConfigurationFetched = vanilla.tierConfigurationFetched;
        return screen;
    }

    public UiRoot uiRoot() { return host.uiRoot(); }
    public @Nullable RealmsConfigureState state() { return state; }

    public void injectFixtureData(
        RealmsServer server,
        @Nullable PreferredRegionsDto preferredRegions,
        @Nullable Subscription sub,
        @Nullable RealmTierConfigurationDto tier
    ) {
        this.fixtureOverride = true;
        this.serverData = server;
        this.regions = preferredRegions;
        this.subscription = sub;
        this.tierConfiguration = tier;
        this.tierConfigurationFetched = tier != null;
        this.regionServiceQuality.clear();
        if (preferredRegions != null && preferredRegions.regionData() != null) {
            for (RegionDataDto dto : preferredRegions.regionData()) {
                this.regionServiceQuality.put(dto.region(), dto.serviceQuality());
            }
        }
        pushServerState();
    }

    @Override
    public void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildState();
            if (!fixtureOverride) {
                fetchMissingDataAsync();
            }
            pushServerState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = RealmsConfigureView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, RodelRealmsHostHelper.preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            RealmsConfigureView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            RealmsConfigureView.playEntrance(
                tree,
                host.uiRoot().motion(),
                RodelRealmsHostHelper.isHighContrast(minecraft),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(lastScreen)
            );
        }
    }

    @Override
    public void repositionElements() {}
    @Override
    protected void setInitialFocus() {}

    @Override
    public Component getNarrationMessage() {
        return getTitle();
    }

    @Override
    public void tick() {
        if (!fixtureOverride && state != null && serverData != null && state.slots().get().isEmpty()) {
            pushServerState();
        }
    }

    private void fetchMissingDataAsync() {
        boolean needServer = serverData == null;
        boolean needRegions = regions == null;
        boolean needSub = subscription == null;
        boolean needTier = !tierConfigurationFetched;
        if (!needServer && !needRegions && !needSub && !needTier) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            RealmsClient client = RealmsClient.getOrCreate();
            RealmsServer fetchedServer = null;
            PreferredRegionsDto fetchedRegions = null;
            Subscription fetchedSub = null;
            RealmTierConfigurationDto fetchedTier = null;
            boolean fetchedTierDone = false;
            try {
                if (needServer) fetchedServer = client.getOwnRealm(serverId);
            } catch (Exception ignored) {
            }
            try {
                if (needRegions) fetchedRegions = client.getPreferredRegionSelections();
            } catch (Exception ignored) {
            }
            try {
                if (needSub) fetchedSub = client.subscriptionFor(serverId);
            } catch (Exception ignored) {
            }
            try {
                if (needTier) {
                    fetchedTier = client.getRealmTierConfiguration(serverId);
                    fetchedTierDone = true;
                }
            } catch (Exception ignored) {
            }
            final RealmsServer s = fetchedServer;
            final PreferredRegionsDto r = fetchedRegions;
            final Subscription sub = fetchedSub;
            final RealmTierConfigurationDto tier = fetchedTier;
            final boolean tierDone = fetchedTierDone;
            if (minecraft != null) {
                minecraft.execute(() -> {
                    if (fixtureOverride) return;
                    if (s != null && serverData == null) serverData = s;
                    if (r != null && regions == null) {
                        regions = r;
                        regionServiceQuality.clear();
                        if (r.regionData() != null) {
                            for (RegionDataDto dto : r.regionData()) {
                                regionServiceQuality.put(dto.region(), dto.serviceQuality());
                            }
                        }
                    }
                    if (sub != null && subscription == null) subscription = sub;
                    if (tierDone && !tierConfigurationFetched) {
                        tierConfiguration = tier;
                        tierConfigurationFetched = true;
                    }
                    pushServerState();
                });
            }
        }, Util.ioPool());
    }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), lastScreen, "realms-configure-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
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
        if (state == null) init();
        RealmsConfigureState cur = state;
        host.render(minecraft, font, graphics, width, height, mouseX, mouseY,
            RodelRealmsHostHelper.preferredThemeMode(),
            () -> "RodelRealmsConfigureWorldScreen · id=" + serverId,
            (w, h) -> RealmsConfigureView.compose(cur, w, h));
    }

    @Override
    public void clearFocus() { host.clearFocus(); super.clearFocus(); }
    @Override
    public void removed() { host.onRemoved(minecraft); super.removed(); }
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
        if (event.isEscape()) { onClose(); return true; }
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

    private RealmsConfigureState buildState() {
        RealmsConfigureState.Strings strings = new RealmsConfigureState.Strings(
            RodelRealmsHostHelper.tr("rodel_ui.realms.eyebrow"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.configure.eyebrow"),
            CommonComponents.GUI_BACK.getString(),
            RodelRealmsHostHelper.tr("mco.configure.worlds.title"),
            RodelRealmsHostHelper.tr("mco.configure.world.players.title"),
            RodelRealmsHostHelper.tr("mco.configure.world.settings.title"),
            RodelRealmsHostHelper.tr("mco.configure.world.subscription.tab"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.active"),
            RodelRealmsHostHelper.tr("mco.configure.world.slot.empty"),
            RodelRealmsHostHelper.tr("mco.configure.world.slot.tooltip"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.options"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.resetworld"),
            RodelRealmsHostHelper.tr("mco.configure.world.backup"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.switchminigame"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.configure.player_search"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.invite"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.invite_codes"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.configure.no_players"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.operator"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.online"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.badge.offline"),
            RodelRealmsHostHelper.tr("mco.configure.world.invites.ops.tooltip"),
            RodelRealmsHostHelper.tr("mco.configure.world.invites.remove.tooltip"),
            RodelRealmsHostHelper.tr("mco.configure.world.name"),
            RodelRealmsHostHelper.tr("mco.configure.world.description"),
            RodelRealmsHostHelper.tr("mco.configure.world.status"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.open"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.close"),
            RodelRealmsHostHelper.tr("mco.configure.world.region_preference"),
            RodelRealmsHostHelper.tr("mco.configure.world.region_preference.title"),
            RodelRealmsHostHelper.tr("options.renderDistance"),
            RodelRealmsHostHelper.tr("options.simulationDistance"),
            RodelRealmsHostHelper.tr("mco.configure.world.buttons.done"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.configure.saved"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.configure.unsaved"),
            RodelRealmsHostHelper.tr("mco.configure.world.subscription.start"),
            RodelRealmsHostHelper.tr("mco.configure.world.subscription.timeleft"),
            RodelRealmsHostHelper.tr("mco.configure.world.subscription.tab"),
            RodelRealmsHostHelper.tr("mco.configure.world.subscription.extend"),
            RodelRealmsHostHelper.tr("rodel_ui.realms.configure.danger_zone"),
            RodelRealmsHostHelper.tr("mco.configure.world.delete.button")
        );
        RealmsConfigureState st = new RealmsConfigureState(strings);
        st.setOnBack(this::onClose);
        st.setOnActivateSlot(slotId -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsLongRunningMcoTaskScreen(this, new SwitchSlotTask(serverData.id, slotId, () -> minecraft.execute(() -> minecraft.gui.setScreen(getNewScreen())))));
            }
        });
        st.setOnSlotOptions(slotId -> {
            if (serverData != null && serverData.slots != null && minecraft != null) {
                RealmsSlot slot = serverData.slots.get(slotId);
                if (slot != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    minecraft.gui.setScreen(new RealmsSlotOptionsScreen(this, slot.copy(), serverData.worldType, serverData.activeSlot));
                }
            }
        });
        st.setOnResetSlot(slotId -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(RealmsResetWorldScreen.forEmptySlot(this, slotId, serverData, () -> minecraft.execute(() -> minecraft.gui.setScreen(getNewScreen()))));
            }
        });
        st.setOnOpenBackups(() -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsBackupScreen(this, serverData.copy(), serverData.activeSlot));
            }
        });
        st.setOnSwitchMinigame(() -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsSelectWorldTemplateScreen(
                    Component.translatable("mco.template.title.minigame"),
                    template -> {
                        if (template != null) {
                            minecraft.gui.setScreen(new RealmsLongRunningMcoTaskScreen(this, new SwitchMinigameTask(serverData.id, template, getNewScreen())));
                        } else {
                            minecraft.gui.setScreen(this);
                        }
                    },
                    RealmsServer.WorldType.MINIGAME,
                    null
                ));
            }
        });
        st.setOnInvitePlayer(() -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsInviteScreen(this, serverData));
            }
        });
        st.setOnOpenInviteCodes(() -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsInviteCodesScreen(this, serverData));
            }
        });
        st.setOnToggleOp(uuidStr -> {
            if (serverData == null || serverData.players == null) return;
            UUID target = UUID.fromString(uuidStr);
            for (PlayerInfo p : serverData.players) {
                if (target.equals(p.uuid)) {
                    boolean nextOp = !p.operator;
                    p.operator = nextOp;
                    pushServerState();
                    if (!fixtureOverride) {
                        CompletableFuture.runAsync(() -> {
                            try {
                                if (nextOp) RealmsClient.getOrCreate().op(serverData.id, target);
                                else RealmsClient.getOrCreate().deop(serverData.id, target);
                            } catch (Exception ignored) {}
                        }, Util.ioPool());
                    }
                    break;
                }
            }
        });
        st.setOnRemovePlayer(uuidStr -> {
            if (serverData == null || serverData.players == null) return;
            UUID target = UUID.fromString(uuidStr);
            serverData.players.removeIf(p -> target.equals(p.uuid));
            pushServerState();
            if (!fixtureOverride) {
                CompletableFuture.runAsync(() -> {
                    try {
                        RealmsClient.getOrCreate().uninvite(serverData.id, target);
                    } catch (Exception ignored) {}
                }, Util.ioPool());
            }
        });
        st.setOnToggleOpenClose(() -> {
            if (serverData == null) return;
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (fixtureOverride) {
                serverData.state = serverData.state == RealmsServer.State.OPEN ? RealmsServer.State.CLOSED : RealmsServer.State.OPEN;
                pushServerState();
                return;
            }
            if (serverData.state == RealmsServer.State.OPEN) {
                closeTheWorld();
            } else {
                openTheWorld(false);
            }
        });
        st.setOnOpenRegionSelection(() -> {
            if (minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                minecraft.gui.setScreen(new RealmsPreferredRegionSelectionScreen(
                    this,
                    (pref, reg) -> {
                        selectedRegionPreference = pref;
                        selectedRegion = reg;
                        if (serverData != null) {
                            serverData.regionSelectionPreference = new RegionSelectionPreferenceDto(pref, reg);
                        }
                        pushServerState();
                    },
                    regionServiceQuality,
                    new RealmsSettingsTab.RegionSelection(selectedRegionPreference, selectedRegion)
                ));
            }
        });
        st.setOnSaveSettings(() -> {
            RodelRealmsHostHelper.playClickSound(minecraft);
            if (fixtureOverride && serverData != null) {
                serverData.setName(st.realmName().get());
                serverData.setDescription(st.realmDescription().get());
                return;
            }
            if (!fixtureOverride) {
                Integer rd = st.tierDistanceConfigurable().get() ? st.renderDistance().get() : null;
                Integer sd = st.tierDistanceConfigurable().get() ? st.simulationDistance().get() : null;
                saveSettings(st.realmName().get(), st.realmDescription().get(), selectedRegionPreference, selectedRegion, rd, sd);
            }
        });
        st.setOnExtendSubscription(() -> {
            if (serverData != null && minecraft != null) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                URI uri = CommonLinks.extendRealms(
                    serverData.remoteSubscriptionId != null ? serverData.remoteSubscriptionId : "",
                    minecraft.getUser().getProfileId(),
                    CommonLinks.ExtensionReference.NONE
                );
                ConfirmLinkScreen.confirmLinkNow(this, uri);
            }
        });
        st.setOnDeleteRealm(() -> {
            if (serverData != null && !fixtureOverride) {
                RodelRealmsHostHelper.playClickSound(minecraft);
                CompletableFuture.runAsync(() -> {
                    try {
                        RealmsClient.getOrCreate().deleteRealm(serverData.id);
                        RealmsMainScreen.refreshServerList();
                    } catch (Exception ignored) {}
                }, Util.ioPool());
                onClose();
            }
        });
        return st;
    }

    private void pushServerState() {
        if (state == null || serverData == null) {
            return;
        }
        if (serverData.regionSelectionPreference != null) {
            selectedRegionPreference = serverData.regionSelectionPreference.regionSelectionPreference;
            selectedRegion = serverData.regionSelectionPreference.preferredRegion;
        }
        String regionText = selectedRegionPreference == RegionSelectionPreference.MANUAL && selectedRegion != null
            ? Component.translatable(selectedRegion.translationKey).getString()
            : Component.translatable(selectedRegionPreference.translationKey).getString();

        int rd = 12;
        int sd = 10;
        boolean distEditable = false;
        if (tierConfiguration != null) {
            if (tierConfiguration.renderDistance() != null) {
                Integer c = tierConfiguration.renderDistance().current();
                rd = c != null ? c : tierConfiguration.renderDistance().defaultValue();
                distEditable = true;
            }
            if (tierConfiguration.simDistance() != null) {
                Integer c = tierConfiguration.simDistance().current();
                sd = c != null ? c : tierConfiguration.simDistance().defaultValue();
                distEditable = true;
            }
        }

        state.updateOverview(
            serverData.getName() != null ? serverData.getName() : "",
            serverData.getDescription() != null ? serverData.getDescription() : "",
            serverData.state == RealmsServer.State.OPEN,
            serverData.expired,
            regionText,
            rd,
            sd,
            distEditable,
            serverData.expired || serverData.isSnapshotRealm()
        );

        List<RealmsModels.SlotSummary> slotModels = new ArrayList<>();
        if (serverData.slots != null) {
            for (Map.Entry<Integer, RealmsSlot> e : serverData.slots.entrySet()) {
                int slotId = e.getKey();
                RealmsSlot slot = e.getValue();
                boolean isMinigame = slotId == 4;
                String gm = GameType.byId(slot.options.gameMode).getLongDisplayName().getString();
                int dIdx = Math.max(0, Math.min(RealmsSlotOptionsScreen.DIFFICULTIES.size() - 1, slot.options.difficulty));
                String diff = RealmsSlotOptionsScreen.DIFFICULTIES.get(dIdx).getDisplayName().getString();
                slotModels.add(new RealmsModels.SlotSummary(
                    slotId,
                    isMinigame
                    ? (serverData.minigameName != null && !serverData.minigameName.isBlank() ? serverData.minigameName : RodelRealmsHostHelper.tr("rodel_ui.realms.badge.minigame"))
                        : slot.options.getSlotName(slotId),
                    gm,
                    diff,
                    serverData.activeSlot == slotId,
                    slot.options.empty,
                    slot.isHardcore(),
                    isMinigame,
                    slot.options.version != null ? slot.options.version : ""
                ));
            }
        }
        state.updateSlots(slotModels);

        List<RealmsModels.PlayerSummary> playerModels = new ArrayList<>();
        if (serverData.players != null) {
            for (PlayerInfo p : serverData.players) {
                playerModels.add(new RealmsModels.PlayerSummary(
                    p.uuid != null ? p.uuid.toString() : p.name,
                    p.name != null ? p.name : "",
                    p.operator,
                    p.accepted,
                    p.online
                ));
            }
        }
        state.updatePlayers(playerModels);

        if (subscription != null) {
            String start = subscription.startDate() != null
                ? DATE_FMT.format(subscription.startDate().atZone(ZoneId.systemDefault()).toLocalDate())
                : "-";
            String days = subscription.daysLeft() + " d";
            String type = subscription.type() == Subscription.SubscriptionType.RECURRING
                ? RodelRealmsHostHelper.tr("mco.configure.world.subscription.recurring.daysleft")
                : RodelRealmsHostHelper.tr("mco.configure.world.subscription.timeleft");
            state.updateSubscription(start, days, type);
        }
    }
}

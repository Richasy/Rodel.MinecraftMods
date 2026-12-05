package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerHubState;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerHubView;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerStrings;
import io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel;
import io.github.richasy.rodel.ui.screens.multiplayer.ServerFilterMode;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.server.LanServer;
import net.minecraft.client.server.LanServerDetection;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.server.players.NameAndId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thin Minecraft 26.3 Fabric client adapter powering the Multiplayer Hub Master-Detail workbench.
 * Manages real {@link ServerList}, {@link ServerStatusPinger}, {@link LanServerDetection},
 * {@link ConnectScreen}, and deterministic {@link FaviconTexture} GPU lifecycle cleanup.
 */
public final class RodelMultiplayerScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final AtomicInteger PING_THREAD_ID = new AtomicInteger();

    private final Screen parentScreen;
    private volatile ServerStatusPinger pinger = new ServerStatusPinger();
    private volatile long pingGeneration;
    private final Map<ServerData, String> stableSavedIds = new IdentityHashMap<>();
    private final Map<String, ServerData> savedById = new LinkedHashMap<>();
    private final Map<String, LanServer> lanById = new LinkedHashMap<>();
    private final List<LanServer> discoveredLanServers = new ArrayList<>();
    private final Map<String, TrackedFavicon> favicons = new LinkedHashMap<>();

    private ServerList serverList;
    private LanServerDetection.LanServerList lanServerList;
    private LanServerDetection.LanServerDetector lanServerDetector;
    private ExecutorService pingExecutor;
    private MultiplayerHubState state;
    private int nextSavedIdSeq;
    private int lastSnapshotHash;
    private volatile boolean needsModelSync;
    private boolean backendInitialized;
    private boolean disposed;
    private boolean shortcutsRegistered;

    public RodelMultiplayerScreen(Screen parent) {
        super(Component.translatable("multiplayer.title"), parent);
        this.parentScreen = parent;
    }

    public MultiplayerHubState state() {
        return state;
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        saveConfigQuietly(cfg);
        if (state != null) {
            state.themeMode().set(mode);
        }
        if (parentScreen instanceof RodelTitleScreen titleScreen) {
            titleScreen.setThemeMode(mode, false);
        }
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        if (state != null) {
            state.syncView();
        }
    }

    public void toggleTheme() {
        ThemeMode cur = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
        setThemeMode(cur == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK);
    }

    @Override
    protected ThemeMode themeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        disposed = false;
        String preservedSelection = state != null ? state.selectedServerId().get() : null;
        String preservedSearch = state != null ? state.searchQuery().get() : "";
        ServerFilterMode preservedFilter = state != null ? state.filterMode().get() : ServerFilterMode.ALL;
        ThemeMode preservedTheme = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();

        if (!backendInitialized) {
            startBackendServices();
        }

        state = buildState(preservedSelection, preservedTheme);
        state.searchQuery().set(preservedSearch);
        state.filterMode().set(preservedFilter);
        syncServerModelsToState(false);

        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            if (!backendInitialized) {
                startBackendServices();
            }
            state = buildState(null, RodelUiConfig.get().preferredThemeMode());
            syncServerModelsToState(false);
        }
        return MultiplayerHubView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        MultiplayerHubView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parentScreen)
        );
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            uiRoot().shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> {
                if (uiRoot().findById("mp-search") instanceof TextInput search) {
                    uiRoot().focus(search);
                    search.selectAll();
                }
            });
            uiRoot().shortcuts().register(KeyCode.F5, 0, this::refreshServerList);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (disposed) {
            return;
        }
        if (lanServerList != null) {
            List<LanServer> dirty = lanServerList.takeDirtyServers();
            if (dirty != null) {
                discoveredLanServers.clear();
                discoveredLanServers.addAll(dirty);
                needsModelSync = true;
            }
        }
        pinger.tick();

        int snapshotHash = computeLiveSnapshotHash();
        if (needsModelSync || snapshotHash != lastSnapshotHash) {
            needsModelSync = false;
            lastSnapshotHash = snapshotHash;
            syncAllFavicons();
            syncServerModelsToState(true);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            if (state != null && !state.searchQuery().get().isEmpty()) {
                if (uiRoot().findById("mp-search") instanceof TextInput search) {
                    search.clear();
                }
                state.searchQuery().set("");
                state.syncView();
                return true;
            }
            if (shouldCloseOnEsc()) {
                onClose();
                return true;
            }
        }
        return false;
    }

    @Override
    public void removed() {
        disposed = true;
        stopBackendServices();
        super.removed();
    }

    @Override
    public void onClose() {
        handoffFullscreenBlurReturn(parentScreen, "mp-backdrop");
        super.onClose();
    }

    @Override
    protected String inspectorTelemetry() {
        int saved = serverList != null ? serverList.size() : 0;
        return "RodelMultiplayerScreen · Saved: " + saved
            + " · LAN: " + discoveredLanServers.size()
            + " · Theme: " + themeMode();
    }

    private void startBackendServices() {
        backendInitialized = true;
        serverList = new ServerList(minecraft);
        serverList.load();
        stableSavedIds.clear();
        discoveredLanServers.clear();

        pingExecutor = Executors.newFixedThreadPool(4, runnable -> {
            Thread t = new Thread(runnable, "RodelUI-ServerPinger-" + PING_THREAD_ID.incrementAndGet());
            t.setDaemon(true);
            return t;
        });

        startLanDetector();
        triggerInitialPings();
        syncAllFavicons();
    }

    private void stopBackendServices() {
        stopLanDetector();
        pingGeneration++;
        ServerStatusPinger oldPinger = pinger;
        pinger = new ServerStatusPinger();
        oldPinger.removeAll();
        if (pingExecutor != null) {
            pingExecutor.shutdownNow();
            pingExecutor = null;
        }
        releaseAllFavicons();
        discoveredLanServers.clear();
        savedById.clear();
        lanById.clear();
        stableSavedIds.clear();
        backendInitialized = false;
    }

    private void startLanDetector() {
        stopLanDetector();
        lanServerList = new LanServerDetection.LanServerList();
        try {
            lanServerDetector = new LanServerDetection.LanServerDetector(lanServerList);
            lanServerDetector.start();
        } catch (Exception e) {
            LOGGER.warn("Unable to start LAN server detection", e);
            lanServerDetector = null;
        }
    }

    private void stopLanDetector() {
        if (lanServerDetector != null) {
            lanServerDetector.interrupt();
            lanServerDetector = null;
        }
        lanServerList = null;
    }

    private void releaseAllFavicons() {
        for (TrackedFavicon tracked : favicons.values()) {
            TextureRegistry.unregister(tracked.registryKey);
            if (!tracked.favicon.isClosed()) {
                tracked.favicon.close();
            }
        }
        favicons.clear();
    }

    private void releaseFavicon(String id) {
        TrackedFavicon tracked = favicons.remove(id);
        if (tracked != null) {
            TextureRegistry.unregister(tracked.registryKey);
            if (!tracked.favicon.isClosed()) {
                tracked.favicon.close();
            }
        }
    }

    private void refreshServerList() {
        if (minecraft == null || disposed) {
            return;
        }
        pingGeneration++;
        ServerStatusPinger oldPinger = pinger;
        pinger = new ServerStatusPinger();
        oldPinger.removeAll();
        releaseAllFavicons();
        discoveredLanServers.clear();
        startLanDetector();

        if (serverList == null) {
            serverList = new ServerList(minecraft);
        }
        serverList.load();
        stableSavedIds.clear();

        for (int i = 0; i < serverList.size(); i++) {
            ServerData data = serverList.get(i);
            data.setState(ServerData.State.INITIAL);
        }
        triggerInitialPings();
        syncAllFavicons();
        if (state != null) {
            state.scanningLan().set(lanServerDetector != null);
        }
        syncServerModelsToState(true);
    }

    private void triggerInitialPings() {
        if (serverList == null) {
            return;
        }
        for (int i = 0; i < serverList.size(); i++) {
            ServerData data = serverList.get(i);
            if (data.state() == ServerData.State.INITIAL) {
                pingSingleServer(data);
            }
        }
    }

    private void pingSingleServer(ServerData data) {
        if (minecraft == null || pingExecutor == null || pingExecutor.isShutdown() || disposed) {
            return;
        }
        data.setState(ServerData.State.PINGING);
        data.motd = CommonComponents.EMPTY;
        data.status = CommonComponents.EMPTY;
        data.ping = -1L;

        EventLoopGroupHolder eventLoopGroup = EventLoopGroupHolder.remote(minecraft.options.useNativeTransport());
        final long round = pingGeneration;
        final ServerStatusPinger roundPinger = pinger;
        pingExecutor.submit(() -> {
            if (disposed || round != pingGeneration) {
                return;
            }
            try {
                roundPinger.pingServer(
                    data,
                    () -> {
                        if (minecraft != null && !disposed && round == pingGeneration) {
                            minecraft.execute(() -> {
                                if (!disposed && round == pingGeneration && serverList != null) {
                                    serverList.save();
                                    needsModelSync = true;
                                }
                            });
                        }
                    },
                    () -> {
                        if (disposed || round != pingGeneration) {
                            return;
                        }
                        int currentProtocol = SharedConstants.getCurrentVersion().protocolVersion();
                        data.setState(
                            data.protocol == currentProtocol
                                ? ServerData.State.SUCCESSFUL
                                : ServerData.State.INCOMPATIBLE
                        );
                        needsModelSync = true;
                    },
                    eventLoopGroup
                );
            } catch (UnknownHostException e) {
                data.setState(ServerData.State.UNREACHABLE);
                data.motd = Component.translatable("multiplayer.status.cannot_resolve");
                needsModelSync = true;
            } catch (Exception e) {
                data.setState(ServerData.State.UNREACHABLE);
                data.motd = Component.translatable("multiplayer.status.cannot_connect");
                needsModelSync = true;
            } finally {
                if (disposed || round != pingGeneration) {
                    roundPinger.removeAll();
                }
            }
        });
    }

    private void syncAllFavicons() {
        if (minecraft == null || serverList == null || disposed) {
            return;
        }
        Map<String, ServerData> active = new LinkedHashMap<>();
        for (int i = 0; i < serverList.size(); i++) {
            ServerData data = serverList.get(i);
            String id = stableIdFor(data);
            active.put(id, data);
        }

        List<String> staleIds = new ArrayList<>();
        for (String existingId : favicons.keySet()) {
            if (!active.containsKey(existingId)) {
                staleIds.add(existingId);
            }
        }
        for (String staleId : staleIds) {
            releaseFavicon(staleId);
        }

        for (Map.Entry<String, ServerData> entry : active.entrySet()) {
            syncFaviconForServer(entry.getKey(), entry.getValue());
        }
    }

    private void syncFaviconForServer(String serverId, ServerData data) {
        if (minecraft == null || disposed) {
            return;
        }
        byte[] iconBytes = data.getIconBytes();
        TrackedFavicon existing = favicons.get(serverId);
        if (iconBytes == null || iconBytes.length == 0) {
            if (existing != null) {
                releaseFavicon(serverId);
            }
            return;
        }
        if (existing != null && Arrays.equals(existing.lastBytes, iconBytes)) {
            return;
        }

        releaseFavicon(serverId);
        FaviconTexture favicon = FaviconTexture.forServer(minecraft.getTextureManager(), data.ip + "#" + serverId);
        try {
            NativeImage image = NativeImage.read(iconBytes);
            favicon.upload(image);
            String registryKey = "rodel_server_favicon:" + serverId + ":" + Arrays.hashCode(iconBytes);
            TextureRegistry.register(registryKey, favicon.textureLocation());
            favicons.put(
                serverId,
                new TrackedFavicon(
                    registryKey,
                    favicon,
                    Arrays.copyOf(iconBytes, iconBytes.length),
                    new TextureHandle(registryKey, 64, 64)
                )
            );
        } catch (Exception e) {
            LOGGER.warn("Invalid favicon for server {} ({})", data.name, data.ip, e);
            if (!favicon.isClosed()) {
                favicon.close();
            }
            data.setIconBytes(null);
            if (serverList != null) {
                serverList.save();
            }
        }
    }

    private String stableIdFor(ServerData data) {
        return stableSavedIds.computeIfAbsent(data, ignored -> "saved-" + (++nextSavedIdSeq));
    }

    private int computeLiveSnapshotHash() {
        int hash = discoveredLanServers.size() * 31;
        if (serverList != null) {
            for (int i = 0; i < serverList.size(); i++) {
                ServerData data = serverList.get(i);
                hash = 31 * hash + System.identityHashCode(data);
                hash = 31 * hash + data.state().ordinal();
                hash = 31 * hash + Long.hashCode(data.ping);
                hash = 31 * hash + (data.motd != null ? data.motd.getString().hashCode() : 0);
                hash = 31 * hash + (data.status != null ? data.status.getString().hashCode() : 0);
                hash = 31 * hash + (data.players != null ? (data.players.online() * 17 + data.players.max()) : -1);
                byte[] iconBytes = data.getIconBytes();
                hash = 31 * hash + (iconBytes != null ? iconBytes.length : 0);
            }
        }
        for (LanServer lan : discoveredLanServers) {
            hash = 31 * hash + lan.getAddress().hashCode();
            hash = 31 * hash + lan.getMotd().hashCode();
        }
        return hash;
    }

    private void syncServerModelsToState(boolean triggerViewSync) {
        if (state == null) {
            return;
        }
        savedById.clear();
        lanById.clear();

        List<ServerEntryModel> models = new ArrayList<>();
        String cantConnectText = stripFormatting(Component.translatable("multiplayer.status.cannot_connect").getString());

        if (serverList != null) {
            for (int i = 0; i < serverList.size(); i++) {
                ServerData data = serverList.get(i);
                String id = stableIdFor(data);
                savedById.put(id, data);

                String motd = data.motd != null ? stripFormatting(data.motd.getString()) : "";
                String status = data.status != null ? stripFormatting(data.status.getString()) : "";
                String version = data.version != null ? stripFormatting(data.version.getString()) : "";

                ServerEntryModel.PingState pingState = mapPingState(data.state());
                if (pingState == ServerEntryModel.PingState.PINGING && !cantConnectText.isEmpty() && cantConnectText.equals(motd)) {
                    pingState = ServerEntryModel.PingState.UNREACHABLE;
                }

                int online = data.players != null ? data.players.online() : -1;
                int max = data.players != null ? data.players.max() : -1;
                List<String> sampleNames = extractPlayerSample(data);
                TrackedFavicon tracked = favicons.get(id);
                TextureHandle iconHandle = tracked != null ? tracked.handle : null;

                models.add(new ServerEntryModel(
                    id,
                    data.name != null ? data.name : "",
                    data.ip != null ? data.ip : "",
                    motd,
                    status,
                    version,
                    false,
                    pingState,
                    pingState == ServerEntryModel.PingState.SUCCESSFUL ? data.ping : -1L,
                    online,
                    max,
                    sampleNames,
                    fromPackStatus(data.getResourcePackStatus()),
                    i,
                    iconHandle,
                    (data.name != null ? data.name : "") + " " + (data.ip != null ? data.ip : "") + " " + version
                ));
            }
        }

        int lanIdx = 0;
        for (LanServer lan : discoveredLanServers) {
            String lanId = "lan-" + (++lanIdx) + "-" + lan.getAddress();
            lanById.put(lanId, lan);
            String title = stripFormatting(lan.getMotd());
            models.add(new ServerEntryModel(
                lanId,
                title.isBlank() ? tr("lanServer.title", "LAN World") : title,
                lan.getAddress(),
                tr("lanServer.title", "LAN World"),
                "",
                SharedConstants.getCurrentVersion().name(),
                true,
                ServerEntryModel.PingState.SUCCESSFUL,
                0L,
                -1,
                -1,
                List.of(),
                ServerEntryModel.PACK_POLICY_PROMPT,
                -1,
                null,
                "lan local " + title + " " + lan.getAddress()
            ));
        }

        state.servers().set(models);
        state.scanningLan().set(lanServerDetector != null);
        if (triggerViewSync) {
            state.syncView();
        }
    }

    private MultiplayerHubState buildState(String initialSelection, ThemeMode initialTheme) {
        String lastIp = minecraft != null && minecraft.options.lastMpIp != null ? minecraft.options.lastMpIp : "";
        return new MultiplayerHubState(
            List.of(),
            initialSelection,
            lastIp,
            lanServerDetector != null,
            initialTheme,
            this::onClose,
            this::toggleTheme,
            this::refreshServerList,
            this::handleJoinServer,
            this::handleDirectConnect,
            this::handleAddServer,
            this::handleEditServer,
            this::handleDeleteServer,
            this::handleChangePackPolicy,
            this::handleReorderServer,
            buildLocalizedStrings()
        );
    }

    private void handleJoinServer(String id) {
        if (minecraft == null || id == null) {
            return;
        }
        ServerData saved = savedById.get(id);
        if (saved != null) {
            ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(saved.ip), saved, false, null);
            return;
        }
        LanServer lan = lanById.get(id);
        if (lan != null) {
            ServerData lanData = new ServerData(lan.getMotd(), lan.getAddress(), ServerData.Type.LAN);
            ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(lan.getAddress()), lanData, false, null);
        }
    }

    private void handleDirectConnect(String ip) {
        if (minecraft == null || ip == null || ip.isBlank()) {
            return;
        }
        String trimmed = ip.trim();
        minecraft.options.lastMpIp = trimmed;
        minecraft.options.save();

        ServerData existing = serverList != null ? serverList.get(trimmed) : null;
        ServerData target;
        if (existing != null) {
            target = existing;
        } else {
            target = new ServerData(
                Component.translatable("selectServer.defaultName").getString(),
                trimmed,
                ServerData.Type.OTHER
            );
            if (serverList != null) {
                serverList.add(target, true);
                serverList.save();
            }
        }
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(target.ip), target, false, null);
    }

    private void handleAddServer(MultiplayerHubState.ServerFormInput form) {
        if (serverList == null || form == null || form.ip().isBlank()) {
            return;
        }
        ServerData created = new ServerData(form.name(), form.ip(), ServerData.Type.OTHER);
        created.setResourcePackStatus(toPackStatus(form.resourcePackPolicy()));

        ServerData target;
        ServerData unhidden = serverList.unhide(form.ip());
        if (unhidden != null) {
            unhidden.copyNameIconFrom(created);
            unhidden.setResourcePackStatus(created.getResourcePackStatus());
            unhidden.setState(ServerData.State.INITIAL);
            target = unhidden;
        } else {
            serverList.add(created, false);
            target = created;
        }
        serverList.save();

        String newId = stableIdFor(target);
        if (state != null) {
            state.selectedServerId().set(newId);
        }
        pingSingleServer(target);
        syncAllFavicons();
        syncServerModelsToState(true);
    }

    private void handleEditServer(MultiplayerHubState.EditServerInput form) {
        if (serverList == null || form == null) {
            return;
        }
        ServerData target = savedById.get(form.id());
        if (target == null) {
            return;
        }
        target.name = form.name();
        target.ip = form.ip();
        target.setResourcePackStatus(toPackStatus(form.resourcePackPolicy()));
        target.setState(ServerData.State.INITIAL);
        serverList.save();

        pingSingleServer(target);
        syncAllFavicons();
        syncServerModelsToState(true);
    }

    private void handleDeleteServer(String id) {
        if (serverList == null || id == null) {
            return;
        }
        ServerData target = savedById.get(id);
        if (target == null) {
            return;
        }
        serverList.remove(target);
        serverList.save();
        stableSavedIds.remove(target);
        releaseFavicon(id);

        if (state != null && id.equals(state.selectedServerId().get())) {
            state.selectedServerId().set("");
        }
        syncServerModelsToState(true);
    }

    private void handleChangePackPolicy(String id, String policy) {
        if (serverList == null || id == null) {
            return;
        }
        ServerData target = savedById.get(id);
        if (target == null) {
            return;
        }
        target.setResourcePackStatus(toPackStatus(policy));
        serverList.save();
        syncServerModelsToState(true);
    }

    private void handleReorderServer(String id, int delta) {
        if (serverList == null || id == null || delta == 0) {
            return;
        }
        ServerData target = savedById.get(id);
        if (target == null) {
            return;
        }
        int currentIndex = -1;
        for (int i = 0; i < serverList.size(); i++) {
            if (serverList.get(i) == target) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex < 0) {
            return;
        }
        int swapIndex = currentIndex + delta;
        if (swapIndex < 0 || swapIndex >= serverList.size()) {
            return;
        }
        serverList.swap(currentIndex, swapIndex);
        serverList.save();
        if (state != null) {
            state.selectedServerId().set(id);
        }
        syncServerModelsToState(true);
    }

    private static List<String> extractPlayerSample(ServerData data) {
        List<String> names = new ArrayList<>();
        if (data.players != null && data.players.sample() != null && !data.players.sample().isEmpty()) {
            for (NameAndId entry : data.players.sample()) {
                String clean = stripFormatting(entry.name());
                if (!clean.isBlank()) {
                    names.add(clean);
                }
            }
        } else if (data.playerList != null && !data.playerList.isEmpty()) {
            for (Component line : data.playerList) {
                String clean = stripFormatting(line.getString());
                if (!clean.isBlank()) {
                    names.add(clean);
                }
            }
        }
        return names;
    }

    private static ServerEntryModel.PingState mapPingState(ServerData.State state) {
        if (state == null) {
            return ServerEntryModel.PingState.INITIAL;
        }
        return switch (state) {
            case INITIAL -> ServerEntryModel.PingState.INITIAL;
            case PINGING -> ServerEntryModel.PingState.PINGING;
            case SUCCESSFUL -> ServerEntryModel.PingState.SUCCESSFUL;
            case UNREACHABLE -> ServerEntryModel.PingState.UNREACHABLE;
            case INCOMPATIBLE -> ServerEntryModel.PingState.INCOMPATIBLE;
        };
    }

    private static String fromPackStatus(ServerData.ServerPackStatus status) {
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

    private static String stripFormatting(String raw) {
        if (raw == null) {
            return "";
        }
        String stripped = ChatFormatting.stripFormatting(raw);
        return stripped != null ? stripped : "";
    }

    private static String tr(String key, String fallback) {
        return Component.translatableWithFallback(key, fallback).getString();
    }

    private static MultiplayerStrings buildLocalizedStrings() {
        return new MultiplayerStrings(
            Component.translatable("multiplayer.title").getString(),
            CommonComponents.GUI_BACK.getString(),
            tr("rodel_ui.multiplayer.search_placeholder", "Search servers…"),
            Component.translatable("selectServer.refresh").getString(),
            Component.translatable("selectServer.direct").getString(),
            Component.translatable("selectServer.add").getString(),
            tr("rodel_ui.multiplayer.filter.all", "All"),
            tr("rodel_ui.multiplayer.filter.saved", "Saved"),
            tr("rodel_ui.multiplayer.filter.lan", "LAN"),
            Component.translatable("lanServer.scanning").getString(),
            Component.translatable("multiplayer.status.pinging").getString(),
            tr("rodel_ui.multiplayer.status.offline", "Offline"),
            tr("rodel_ui.multiplayer.status.incompatible", "Incompatible"),
            tr("rodel_ui.multiplayer.badge.lan", "LAN"),
            tr("rodel_ui.multiplayer.ping_ms", "%d ms"),
            "%d / %d",
            Component.translatable("selectServer.select").getString(),
            tr("rodel_ui.multiplayer.move_up", "Move Up"),
            tr("rodel_ui.multiplayer.move_down", "Move Down"),
            Component.translatable("selectServer.edit").getString(),
            Component.translatable("selectServer.delete").getString(),
            Component.translatable("manageServer.enterName").getString(),
            Component.translatable("manageServer.enterIp").getString(),
            Component.translatable("selectServer.defaultName").getString(),
            tr("rodel_ui.multiplayer.motd_section", "Message of the Day"),
            tr("rodel_ui.multiplayer.no_motd", "No server description available."),
            tr("rodel_ui.multiplayer.players_section", "Online Players"),
            tr("rodel_ui.multiplayer.resource_packs", "Server Resource Packs"),
            ServerData.ServerPackStatus.PROMPT.getName().getString(),
            ServerData.ServerPackStatus.ENABLED.getName().getString(),
            ServerData.ServerPackStatus.DISABLED.getName().getString(),
            Component.translatable("selectServer.direct").getString(),
            tr("rodel_ui.multiplayer.direct_subtitle", "Connect to any server address immediately without saving"),
            tr("rodel_ui.multiplayer.address_placeholder", "play.example.com or 127.0.0.1:25565"),
            Component.translatable("selectServer.select").getString(),
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString(),
            Component.translatable("manageServer.add.title").getString(),
            tr("rodel_ui.multiplayer.add_subtitle", "Save a multiplayer server to your server list"),
            Component.translatable("manageServer.edit.title").getString(),
            tr("rodel_ui.multiplayer.edit_subtitle", "Update server display name, address, or resource pack policy"),
            tr("rodel_ui.multiplayer.name_placeholder", "My Survival Server"),
            tr("rodel_ui.multiplayer.address_required", "Please enter a valid server address."),
            Component.translatable("selectServer.deleteQuestion").getString(),
            tr("rodel_ui.multiplayer.delete_confirm_message", "Are you sure you want to remove \"%s\" from your server list?"),
            tr("rodel_ui.multiplayer.empty.title", "No Servers Yet"),
            tr("rodel_ui.multiplayer.empty.desc", "Add a server or use Direct Connect to jump into multiplayer."),
            tr("rodel_ui.multiplayer.no_results.title", "No Matching Servers"),
            tr("rodel_ui.multiplayer.no_results.desc", "Try a different search query or switch the server filter."),
            tr("rodel_ui.settings.clear_search", "Clear Search"),
            tr("rodel_ui.multiplayer.select_prompt.title", "Select a Server"),
            tr("rodel_ui.multiplayer.select_prompt.desc", "Choose a saved or LAN server on the left to inspect status and join."),
            tr("rodel_ui.multiplayer.version_label", "Version"),
            tr("rodel_ui.theme.light", "Switch to light theme"),
            tr("rodel_ui.theme.dark", "Switch to dark theme")
        );
    }

    private static void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI theme preference", e);
        }
    }

    private record TrackedFavicon(
        String registryKey,
        FaviconTexture favicon,
        byte[] lastBytes,
        TextureHandle handle
    ) {}
}

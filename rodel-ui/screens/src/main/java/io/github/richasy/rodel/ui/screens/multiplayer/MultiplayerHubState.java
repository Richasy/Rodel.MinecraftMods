package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Multiplayer Hub master-detail workbench.
 * Intentionally decoupled from layout and widget nodes (enforced by ArchUnit).
 */
public final class MultiplayerHubState {
    public record ServerFormInput(String name, String ip, String resourcePackPolicy) {
        public ServerFormInput {
            name = name != null ? name.trim() : "";
            ip = ip != null ? ip.trim() : "";
            resourcePackPolicy = ServerEntryModel.normalizePackPolicy(resourcePackPolicy);
        }
    }

    public record EditServerInput(String id, String name, String ip, String resourcePackPolicy) {
        public EditServerInput {
            Objects.requireNonNull(id, "id");
            name = name != null ? name.trim() : "";
            ip = ip != null ? ip.trim() : "";
            resourcePackPolicy = ServerEntryModel.normalizePackPolicy(resourcePackPolicy);
        }
    }

    private final Signal<List<ServerEntryModel>> servers;
    private final Signal<String> selectedServerId;
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<ServerFilterMode> filterMode = new Signal<>(ServerFilterMode.ALL);
    private final Signal<String> lastDirectIp;
    private final Signal<Boolean> scanningLan;
    private final Signal<ThemeMode> themeMode;

    private final @Nullable Runnable onBack;
    private final @Nullable Runnable onToggleTheme;
    private final @Nullable Runnable onRefresh;
    private final @Nullable Consumer<String> onJoinServer;
    private final @Nullable Consumer<String> onDirectConnect;
    private final @Nullable Consumer<ServerFormInput> onAddServer;
    private final @Nullable Consumer<EditServerInput> onEditServer;
    private final @Nullable Consumer<String> onDeleteServer;
    private final @Nullable BiConsumer<String, String> onChangePackPolicy;
    private final @Nullable BiConsumer<String, Integer> onReorderServer;
    private final MultiplayerStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public MultiplayerHubState(
        List<ServerEntryModel> initialServers,
        @Nullable String initialSelectedServerId,
        String initialLastDirectIp,
        boolean initialScanningLan,
        ThemeMode initialTheme,
        @Nullable Runnable onBack,
        @Nullable Runnable onToggleTheme,
        @Nullable Runnable onRefresh,
        @Nullable Consumer<String> onJoinServer,
        @Nullable Consumer<String> onDirectConnect,
        @Nullable Consumer<ServerFormInput> onAddServer,
        @Nullable Consumer<EditServerInput> onEditServer,
        @Nullable Consumer<String> onDeleteServer,
        @Nullable BiConsumer<String, String> onChangePackPolicy,
        @Nullable BiConsumer<String, Integer> onReorderServer,
        MultiplayerStrings strings
    ) {
        List<ServerEntryModel> copy = initialServers != null ? List.copyOf(initialServers) : List.of();
        this.servers = new Signal<>(copy);
        String resolvedSelection = initialSelectedServerId != null ? initialSelectedServerId : "";
        if (resolvedSelection.isEmpty() && !copy.isEmpty()) {
            resolvedSelection = copy.getFirst().id();
        }
        this.selectedServerId = new Signal<>(resolvedSelection);
        this.lastDirectIp = new Signal<>(initialLastDirectIp != null ? initialLastDirectIp : "");
        this.scanningLan = new Signal<>(initialScanningLan);
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);
        this.onBack = onBack;
        this.onToggleTheme = onToggleTheme;
        this.onRefresh = onRefresh;
        this.onJoinServer = onJoinServer;
        this.onDirectConnect = onDirectConnect;
        this.onAddServer = onAddServer;
        this.onEditServer = onEditServer;
        this.onDeleteServer = onDeleteServer;
        this.onChangePackPolicy = onChangePackPolicy;
        this.onReorderServer = onReorderServer;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public Signal<List<ServerEntryModel>> servers() {
        return servers;
    }

    public Signal<String> selectedServerId() {
        return selectedServerId;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<ServerFilterMode> filterMode() {
        return filterMode;
    }

    public Signal<String> lastDirectIp() {
        return lastDirectIp;
    }

    public Signal<Boolean> scanningLan() {
        return scanningLan;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public MultiplayerStrings strings() {
        return strings;
    }

    public List<ServerEntryModel> filteredServers() {
        List<ServerEntryModel> all = servers.get();
        ServerFilterMode mode = filterMode.get();
        String query = searchQuery.get().trim().toLowerCase(Locale.ROOT);
        List<ServerEntryModel> result = new ArrayList<>(all.size());
        for (ServerEntryModel entry : all) {
            if (entry.matchesFilter(mode) && entry.matchesQuery(query)) {
                result.add(entry);
            }
        }
        return result;
    }

    public @Nullable ServerEntryModel selectedServer() {
        String id = selectedServerId.get();
        if (id.isEmpty()) {
            return null;
        }
        for (ServerEntryModel entry : servers.get()) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    public int savedServerCount() {
        int count = 0;
        for (ServerEntryModel entry : servers.get()) {
            if (!entry.lan()) {
                count++;
            }
        }
        return count;
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }

    public void invokeBack() {
        if (onBack != null) {
            onBack.run();
        }
    }

    public void invokeToggleTheme() {
        if (onToggleTheme != null) {
            onToggleTheme.run();
        } else {
            ThemeMode next = themeMode.get() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK;
            themeMode.set(next);
            syncView();
        }
    }

    public void invokeRefresh() {
        if (onRefresh != null) {
            onRefresh.run();
        }
    }

    public void invokeJoinServer(String id) {
        if (onJoinServer != null && id != null && !id.isBlank()) {
            onJoinServer.accept(id);
        }
    }

    public void invokeDirectConnect(String ip) {
        if (ip == null) {
            return;
        }
        String trimmed = ip.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        lastDirectIp.set(trimmed);
        if (onDirectConnect != null) {
            onDirectConnect.accept(trimmed);
        }
    }

    public void invokeAddServer(String name, String ip, String packPolicy) {
        if (ip == null || ip.trim().isEmpty()) {
            return;
        }
        String resolvedName = (name == null || name.trim().isEmpty()) ? strings.defaultServerName() : name.trim();
        if (onAddServer != null) {
            onAddServer.accept(new ServerFormInput(resolvedName, ip.trim(), packPolicy));
        }
    }

    public void invokeEditServer(String id, String name, String ip, String packPolicy) {
        if (id == null || id.isBlank() || ip == null || ip.trim().isEmpty()) {
            return;
        }
        String resolvedName = (name == null || name.trim().isEmpty()) ? strings.defaultServerName() : name.trim();
        if (onEditServer != null) {
            onEditServer.accept(new EditServerInput(id, resolvedName, ip.trim(), packPolicy));
        }
    }

    public void invokeDeleteServer(String id) {
        if (onDeleteServer != null && id != null && !id.isBlank()) {
            onDeleteServer.accept(id);
        }
    }

    public void invokeChangePackPolicy(String id, String policy) {
        if (onChangePackPolicy != null && id != null && !id.isBlank()) {
            onChangePackPolicy.accept(id, ServerEntryModel.normalizePackPolicy(policy));
        }
    }

    public void invokeReorderServer(String id, int delta) {
        if (onReorderServer != null && id != null && !id.isBlank() && delta != 0) {
            onReorderServer.accept(id, delta);
        }
    }
}

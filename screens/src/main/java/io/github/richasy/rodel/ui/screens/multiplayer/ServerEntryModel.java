package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure-Java immutable presentation snapshot for a saved or LAN Minecraft multiplayer server.
 */
public record ServerEntryModel(
    String id,
    String name,
    String ip,
    String motd,
    String statusText,
    String versionText,
    boolean lan,
    PingState state,
    long pingMs,
    int onlinePlayers,
    int maxPlayers,
    List<String> playerSample,
    String resourcePackPolicy,
    int savedIndex,
    @Nullable TextureHandle iconHandle,
    String searchKeywords
) {
    public static final String PACK_POLICY_PROMPT = "prompt";
    public static final String PACK_POLICY_ENABLED = "enabled";
    public static final String PACK_POLICY_DISABLED = "disabled";

    public enum PingState {
        INITIAL,
        PINGING,
        SUCCESSFUL,
        UNREACHABLE,
        INCOMPATIBLE
    }

    public ServerEntryModel {
        Objects.requireNonNull(id, "id");
        name = name != null ? name : "";
        ip = ip != null ? ip : "";
        motd = motd != null ? motd : "";
        statusText = statusText != null ? statusText : "";
        versionText = versionText != null ? versionText : "";
        state = state != null ? state : PingState.INITIAL;
        playerSample = playerSample != null ? List.copyOf(playerSample) : List.of();
        resourcePackPolicy = normalizePackPolicy(resourcePackPolicy);
        savedIndex = lan ? -1 : Math.max(-1, savedIndex);
        searchKeywords = searchKeywords != null ? searchKeywords : "";
    }

    public static String normalizePackPolicy(@Nullable String policy) {
        if (PACK_POLICY_ENABLED.equalsIgnoreCase(policy)) {
            return PACK_POLICY_ENABLED;
        }
        if (PACK_POLICY_DISABLED.equalsIgnoreCase(policy)) {
            return PACK_POLICY_DISABLED;
        }
        return PACK_POLICY_PROMPT;
    }

    public boolean hasPlayerCount() {
        return onlinePlayers >= 0 && maxPlayers >= 0;
    }

    public boolean matchesFilter(ServerFilterMode filterMode) {
        if (filterMode == null || filterMode == ServerFilterMode.ALL) {
            return true;
        }
        return filterMode == ServerFilterMode.LAN ? lan : !lan;
    }

    public boolean matchesQuery(String lowerQuery) {
        if (lowerQuery == null || lowerQuery.isEmpty()) {
            return true;
        }
        return name.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || ip.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || motd.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || versionText.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || searchKeywords.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    public String singleLineMotd() {
        if (motd.isBlank()) {
            return "";
        }
        return motd.replace('\r', ' ').replace('\n', ' ').trim().replaceAll("\\s{2,}", " ");
    }
}

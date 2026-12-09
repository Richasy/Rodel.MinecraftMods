package io.github.richasy.rodel.ui.screens.multiplayer;

import java.util.Locale;

/**
 * Localized static UI chrome strings supplied by the host platform for the Multiplayer Hub.
 */
public record MultiplayerStrings(
    String title,
    String backLabel,
    String searchPlaceholder,
    String refreshLabel,
    String directConnectLabel,
    String addServerLabel,
    String filterAllLabel,
    String filterSavedLabel,
    String filterLanLabel,
    String scanningLanLabel,
    String pingingLabel,
    String offlineLabel,
    String incompatibleLabel,
    String lanBadgeLabel,
    String pingMsFormat,
    String playersOnlineFormat,
    String joinServerLabel,
    String moveUpTooltip,
    String moveDownTooltip,
    String editLabel,
    String removeLabel,
    String serverNameLabel,
    String serverAddressLabel,
    String defaultServerName,
    String motdSectionLabel,
    String noMotdPlaceholder,
    String playersSectionLabel,
    String resourcePacksLabel,
    String packPolicyPrompt,
    String packPolicyEnabled,
    String packPolicyDisabled,
    String directConnectTitle,
    String directConnectSubtitle,
    String directConnectPlaceholder,
    String connectActionLabel,
    String cancelLabel,
    String saveLabel,
    String addServerTitle,
    String addServerSubtitle,
    String editServerTitle,
    String editServerSubtitle,
    String serverNamePlaceholder,
    String addressRequiredError,
    String deleteConfirmTitle,
    String deleteConfirmMessageFormat,
    String emptyServersTitle,
    String emptyServersDescription,
    String noSearchResultsTitle,
    String noSearchResultsDescription,
    String clearSearchLabel,
    String selectServerTitle,
    String selectServerDescription,
    String versionLabel,
    String themeToLightTooltip,
    String themeToDarkTooltip
) {
    public String formatPingMs(long pingMs) {
        return String.format(Locale.ROOT, pingMsFormat, pingMs);
    }

    public String formatPlayersOnline(int online, int max) {
        return String.format(Locale.ROOT, playersOnlineFormat, online, max);
    }

    public String formatDeleteConfirmMessage(String serverName) {
        return String.format(Locale.ROOT, deleteConfirmMessageFormat, serverName);
    }

    public static MultiplayerStrings englishDefaults() {
        return new MultiplayerStrings(
            "Play Multiplayer",
            "Back",
            "Search servers…",
            "Refresh",
            "Direct Connect",
            "Add Server",
            "All",
            "Saved",
            "LAN",
            "Scanning LAN…",
            "Pinging…",
            "Offline",
            "Incompatible",
            "LAN",
            "%d ms",
            "%d / %d",
            "Join Server",
            "Move Up",
            "Move Down",
            "Edit",
            "Remove",
            "Server Name",
            "Server Address",
            "Minecraft Server",
            "Message of the Day",
            "No server description available.",
            "Online Players",
            "Server Resource Packs",
            "Prompt",
            "Enabled",
            "Disabled",
            "Direct Connection",
            "Connect to any server address immediately without saving",
            "play.example.com or 127.0.0.1:25565",
            "Connect",
            "Cancel",
            "Save",
            "Add Server",
            "Save a multiplayer server to your server list",
            "Edit Server",
            "Update server display name, address, or resource pack policy",
            "My Survival Server",
            "Please enter a valid server address.",
            "Remove Server",
            "Are you sure you want to remove \"%s\" from your server list?",
            "No Servers Yet",
            "Add a server or use Direct Connect to jump into multiplayer.",
            "No Matching Servers",
            "Try a different search query or switch the server filter.",
            "Clear Search",
            "Select a Server",
            "Choose a saved or LAN server on the left to inspect status and join.",
            "Version",
            "Switch to light theme",
            "Switch to dark theme"
        );
    }
}

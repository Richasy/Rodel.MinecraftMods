package io.github.richasy.rodel.ui.screens.pause;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Localized static UI chrome strings for the World Options screen supplied by the host platform.
 */
public record WorldOptionsStrings(
    String title,
    String backLabel,
    String cancelLabel,
    String applyChangesLabel,
    String generalCardTitle,
    String generalCardSubtitle,
    String multiplayerCardTitle,
    String multiplayerCardSubtitle,
    String difficultyTitle,
    String difficultyDescription,
    String lockDifficultyLabel,
    String lockedDifficultyLabel,
    String lockPendingLabel,
    String lockDifficultyTooltip,
    String lockDifficultyDialogTitle,
    String lockDifficultyDialogQuestionFormat,
    String lockDifficultyDialogConfirm,
    String lockDifficultyDialogCancel,
    String difficultyDisabledHardcoreTooltip,
    String difficultyDisabledLockedTooltip,
    String difficultyDisabledOperatorTooltip,
    String defaultGameModeTitle,
    String defaultGameModeTooltip,
    String personalGameModeTitle,
    String personalGameModeTooltip,
    String gameModeDisabledOperatorTooltip,
    String gameModeDisabledHardcoreTooltip,
    String allowCommandsTitle,
    String allowCommandsTooltip,
    String allowCommandsDisabledHardcoreTooltip,
    String allowCommandsDisabledDemoTooltip,
    String gameRulesTitle,
    String gameRulesDescription,
    String gameRulesActionLabel,
    String gameRulesDisabledTooltip,
    String gameRulesDisabledHardcoreTooltip,
    String restrictionsTitle,
    String restrictionsDescription,
    String restrictionsActionLabel,
    String multiplayerScopeTitle,
    String multiplayerScopeDescription,
    String lanPortTitle,
    String lanPortDescription,
    String lanPortPlaceholder,
    String invalidPortError,
    String portUnavailableError,
    String guestCommandsTitle,
    String guestCommandsTooltip,
    String guestCommandsDisabledScopeTooltip,
    String guestCommandsDisabledCommandsTooltip,
    String forceGameModeTitle,
    String forceGameModeOnTooltip,
    String forceGameModeOffTooltip,
    String forceGameModeDisabledScopeTooltip,
    String forceGameModeDisabledHardcoreTooltip,
    String forceGameModeDisabledCommandsTooltip,
    String toggleOn,
    String toggleOff,
    String themeToLightTooltip,
    String themeToDarkTooltip,
    String unsavedChangesStatus,
    String noChangesStatus,
    String hardcoreBadge,
    Map<WorldOptionsState.DifficultyOption, String> difficultyLabels,
    Map<WorldOptionsState.GameModeOption, String> gameModeLabels,
    Map<WorldOptionsState.MultiplayerScopeOption, String> scopeLabels,
    Map<WorldOptionsState.MultiplayerScopeOption, String> scopeTooltips
) {
    public WorldOptionsStrings {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(backLabel, "backLabel");
        Objects.requireNonNull(cancelLabel, "cancelLabel");
        Objects.requireNonNull(applyChangesLabel, "applyChangesLabel");
        difficultyLabels = copyMap(WorldOptionsState.DifficultyOption.class, difficultyLabels);
        gameModeLabels = copyMap(WorldOptionsState.GameModeOption.class, gameModeLabels);
        scopeLabels = copyMap(WorldOptionsState.MultiplayerScopeOption.class, scopeLabels);
        scopeTooltips = copyMap(WorldOptionsState.MultiplayerScopeOption.class, scopeTooltips);
    }

    public String difficultyLabel(WorldOptionsState.DifficultyOption difficulty) {
        return difficultyLabels.getOrDefault(difficulty, difficulty.name());
    }

    public String gameModeLabel(WorldOptionsState.GameModeOption mode) {
        return gameModeLabels.getOrDefault(mode, mode.name());
    }

    public String scopeLabel(WorldOptionsState.MultiplayerScopeOption scope) {
        return scopeLabels.getOrDefault(scope, scope.name());
    }

    public String scopeTooltip(WorldOptionsState.MultiplayerScopeOption scope) {
        return scopeTooltips.getOrDefault(scope, "");
    }

    public String formatLockDifficultyQuestion(WorldOptionsState.DifficultyOption difficulty) {
        String name = difficultyLabel(difficulty);
        if (lockDifficultyDialogQuestionFormat.contains("%s")) {
            return lockDifficultyDialogQuestionFormat.replace("%s", name);
        }
        return lockDifficultyDialogQuestionFormat + " (" + name + ")";
    }

    private static <E extends Enum<E>> Map<E, String> copyMap(Class<E> enumType, Map<E, String> source) {
        EnumMap<E, String> copy = new EnumMap<>(enumType);
        if (source != null) {
            copy.putAll(source);
        }
        return Map.copyOf(copy);
    }

    public static WorldOptionsStrings englishDefaults() {
        EnumMap<WorldOptionsState.DifficultyOption, String> diffLabels =
            new EnumMap<>(WorldOptionsState.DifficultyOption.class);
        diffLabels.put(WorldOptionsState.DifficultyOption.PEACEFUL, "Peaceful");
        diffLabels.put(WorldOptionsState.DifficultyOption.EASY, "Easy");
        diffLabels.put(WorldOptionsState.DifficultyOption.NORMAL, "Normal");
        diffLabels.put(WorldOptionsState.DifficultyOption.HARD, "Hard");

        EnumMap<WorldOptionsState.GameModeOption, String> modeLabels =
            new EnumMap<>(WorldOptionsState.GameModeOption.class);
        modeLabels.put(WorldOptionsState.GameModeOption.SURVIVAL, "Survival");
        modeLabels.put(WorldOptionsState.GameModeOption.CREATIVE, "Creative");
        modeLabels.put(WorldOptionsState.GameModeOption.ADVENTURE, "Adventure");
        modeLabels.put(WorldOptionsState.GameModeOption.SPECTATOR, "Spectator");

        EnumMap<WorldOptionsState.MultiplayerScopeOption, String> scopeLabels =
            new EnumMap<>(WorldOptionsState.MultiplayerScopeOption.class);
        scopeLabels.put(WorldOptionsState.MultiplayerScopeOption.OFF, "Off");
        scopeLabels.put(WorldOptionsState.MultiplayerScopeOption.LAN, "LAN");

        EnumMap<WorldOptionsState.MultiplayerScopeOption, String> scopeTooltips =
            new EnumMap<>(WorldOptionsState.MultiplayerScopeOption.class);
        scopeTooltips.put(WorldOptionsState.MultiplayerScopeOption.OFF, "Multiplayer sharing is disabled");
        scopeTooltips.put(WorldOptionsState.MultiplayerScopeOption.LAN, "Open this world to players on your local network");

        return new WorldOptionsStrings(
            "World Options",
            "Back",
            "Cancel",
            "Apply Changes",
            "General World",
            "Difficulty, game mode, command permissions, and world rules",
            "Multiplayer & LAN Sharing",
            "Share this singleplayer world over your local network",
            "Difficulty",
            "Adjust hostile mob damage, hunger, and world challenge",
            "Lock",
            "Locked",
            "Pending Lock",
            "Permanently lock world difficulty",
            "Lock World Difficulty",
            "Are you sure you want to lock the difficulty of this world? This will set this world to always be %s, and you will never be able to change that again.",
            "Lock Difficulty",
            "Cancel",
            "Difficulty cannot be changed in Hardcore mode",
            "Difficulty is locked for this world",
            "Requires operator permissions to change difficulty",
            "Default Game Mode",
            "Game mode assigned to new players joining this world",
            "Personal Game Mode",
            "Your personal game mode in this world",
            "Requires commands or operator permission to change game mode",
            "Game mode cannot be changed in Hardcore mode",
            "Allow Commands",
            "Enable commands like /gamemode and /tp in this world",
            "Commands cannot be changed in Hardcore mode",
            "Commands are disabled in Demo mode",
            "Game Rules",
            "Inspect and customize live world game rules",
            "Edit Rules",
            "Requires operator permissions to edit game rules",
            "Game rules cannot be changed in Hardcore mode",
            "Restrictions",
            "Review active chat and social restrictions for this world",
            "View",
            "LAN World",
            "Allow other players on your local network to join this world",
            "Port Number",
            "Leave blank to automatically select an open port (1024–65535)",
            "Port Number",
            "Invalid port. Enter a number between 1024 and 65535.",
            "Port unavailable. Enter another number between 1024 and 65535.",
            "Guest Command Access",
            "Allow guests who join your LAN world to run commands",
            "Enable LAN sharing to configure guest command access",
            "Enable Allow Commands to grant guests command access",
            "Force Game Mode",
            "Guests always join in the world's Default Game Mode",
            "Guests keep their previous game mode when rejoining",
            "Enable LAN sharing to configure forced game mode",
            "Force Game Mode is locked on in Hardcore mode",
            "Disable Guest Command Access to force guest game mode",
            "On",
            "Off",
            "Switch to Light theme",
            "Switch to Dark theme",
            "Unsaved changes ready to apply",
            "All world settings are up to date",
            "Hardcore",
            diffLabels,
            modeLabels,
            scopeLabels,
            scopeTooltips
        );
    }
}

package io.github.richasy.rodel.ui.screens.pause;

import java.util.Objects;

/**
 * Localized static UI chrome strings for the In-Game Pause Drawer supplied by the host platform.
 */
public record PauseStrings(
    String gamePausedEyebrow,
    String returnToGameLabel,
    String returnToGameHint,
    String masterVolumeLabel,
    String muteTooltip,
    String unmuteTooltip,
    String mutedReadout,
    String themeToLightTooltip,
    String themeToDarkTooltip,
    String pausedOnlyBadge,
    String draftReportBadge
) {
    public PauseStrings {
        Objects.requireNonNull(gamePausedEyebrow, "gamePausedEyebrow");
        Objects.requireNonNull(returnToGameLabel, "returnToGameLabel");
        Objects.requireNonNull(returnToGameHint, "returnToGameHint");
        Objects.requireNonNull(masterVolumeLabel, "masterVolumeLabel");
        Objects.requireNonNull(muteTooltip, "muteTooltip");
        Objects.requireNonNull(unmuteTooltip, "unmuteTooltip");
        Objects.requireNonNull(mutedReadout, "mutedReadout");
        Objects.requireNonNull(themeToLightTooltip, "themeToLightTooltip");
        Objects.requireNonNull(themeToDarkTooltip, "themeToDarkTooltip");
        Objects.requireNonNull(pausedOnlyBadge, "pausedOnlyBadge");
        Objects.requireNonNull(draftReportBadge, "draftReportBadge");
    }

    public static PauseStrings englishDefaults() {
        return new PauseStrings(
            "GAME PAUSED",
            "Back to Game",
            "ESC",
            "Master Volume",
            "Mute Master Volume",
            "Unmute Master Volume",
            "Muted",
            "Switch to Light theme",
            "Switch to Dark theme",
            "Game Paused",
            "Draft Report"
        );
    }
}

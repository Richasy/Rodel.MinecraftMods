package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Pure-Java presentation model representing one saved singleplayer Minecraft world.
 */
public record WorldEntryModel(
    String levelId,
    String levelName,
    long lastPlayedEpochMs,
    String formattedLastPlayed,
    String versionName,
    String gameModeId,
    String gameModeLabel,
    boolean hardcore,
    boolean commandsAllowed,
    boolean experimental,
    boolean locked,
    boolean disabled,
    boolean compatible,
    boolean requiresUpgrade,
    boolean downgrade,
    String primaryActionLabel,
    boolean primaryActionActive,
    boolean canEdit,
    boolean canRecreate,
    boolean canDelete,
    @Nullable TextureHandle iconHandle,
    String searchKeywords
) {
    public WorldEntryModel {
        levelId = levelId != null ? levelId : "";
        levelName = (levelName != null && !levelName.isBlank()) ? levelName : levelId;
        formattedLastPlayed = formattedLastPlayed != null ? formattedLastPlayed : "";
        versionName = versionName != null ? versionName : "";
        gameModeId = gameModeId != null ? gameModeId : "survival";
        gameModeLabel = gameModeLabel != null ? gameModeLabel : "";
        primaryActionLabel = primaryActionLabel != null ? primaryActionLabel : "";
        searchKeywords = searchKeywords != null ? searchKeywords : "";
    }

    public boolean matchesFilter(WorldFilterMode mode) {
        if (mode == null || mode == WorldFilterMode.ALL) {
            return true;
        }
        return switch (mode) {
            case ALL -> true;
            case SURVIVAL -> !hardcore && "survival".equalsIgnoreCase(gameModeId);
            case CREATIVE -> "creative".equalsIgnoreCase(gameModeId);
            case HARDCORE -> hardcore || "hardcore".equalsIgnoreCase(gameModeId);
        };
    }

    public boolean matchesQuery(String lowerTrimmedQuery) {
        if (lowerTrimmedQuery == null || lowerTrimmedQuery.isEmpty()) {
            return true;
        }
        return levelName.toLowerCase(Locale.ROOT).contains(lowerTrimmedQuery)
            || levelId.toLowerCase(Locale.ROOT).contains(lowerTrimmedQuery)
            || versionName.toLowerCase(Locale.ROOT).contains(lowerTrimmedQuery)
            || gameModeLabel.toLowerCase(Locale.ROOT).contains(lowerTrimmedQuery)
            || gameModeId.toLowerCase(Locale.ROOT).contains(lowerTrimmedQuery)
            || searchKeywords.toLowerCase(Locale.ROOT).contains(lowerTrimmedQuery);
    }

    public boolean hasWarning() {
        return locked || downgrade || requiresUpgrade || !compatible;
    }
}

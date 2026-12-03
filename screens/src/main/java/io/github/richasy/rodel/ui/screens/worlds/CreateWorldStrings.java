package io.github.richasy.rodel.ui.screens.worlds;

/**
 * Localized static UI chrome strings for the Single-Page Create World Workbench.
 */
public record CreateWorldStrings(
    String title,
    String backLabel,
    String folderBadgeFormat,
    String themeToLightTooltip,
    String themeToDarkTooltip,
    String toggleOn,
    String toggleOff,
    String coreCardTitle,
    String coreCardSubtitle,
    String worldNameLabel,
    String worldNamePlaceholder,
    String worldNameErrorEmpty,
    String gameModeLabel,
    String gameModeSurvival,
    String gameModeHardcore,
    String gameModeCreative,
    String gameModeDebug,
    String gameModeSurvivalDesc,
    String gameModeHardcoreDesc,
    String gameModeCreativeDesc,
    String gameModeDebugDesc,
    String difficultyLabel,
    String difficultyDesc,
    String difficultyLockedHardcoreDesc,
    String difficultyPeaceful,
    String difficultyEasy,
    String difficultyNormal,
    String difficultyHard,
    String allowCommandsLabel,
    String allowCommandsDesc,
    String allowCommandsLockedHardcoreDesc,
    String worldGenCardTitle,
    String worldGenCardSubtitle,
    String seedLabel,
    String seedPlaceholder,
    String seedRandomLabel,
    String worldTypeLabel,
    String worldTypeDesc,
    String customizePresetLabel,
    String generateStructuresLabel,
    String generateStructuresDesc,
    String bonusChestLabel,
    String bonusChestDesc,
    String summaryCardTitle,
    String summaryCardSubtitle,
    String summaryNameKey,
    String summaryFolderKey,
    String summaryModeKey,
    String summaryDifficultyKey,
    String summaryCommandsKey,
    String summaryTerrainKey,
    String summarySeedKey,
    String summaryDataPacksKey,
    String summaryDataPacksFormat,
    String advancedCardTitle,
    String gameRulesLabel,
    String gameRulesDesc,
    String dataPacksLabel,
    String dataPacksDesc,
    String experimentsLabel,
    String experimentsDesc,
    String configureButtonLabel,
    String createWorldCta,
    String comboFilterPlaceholder
) {
    public String formatFolderBadge(String targetFolder) {
        return String.format(folderBadgeFormat, targetFolder);
    }

    public String formatDataPackCount(int count) {
        return String.format(summaryDataPacksFormat, count);
    }

    public String gameModeDisplayName(String gameModeId) {
        return switch (gameModeId) {
            case "hardcore" -> gameModeHardcore;
            case "creative" -> gameModeCreative;
            case "debug" -> gameModeDebug;
            default -> gameModeSurvival;
        };
    }

    public String gameModeDescription(String gameModeId) {
        return switch (gameModeId) {
            case "hardcore" -> gameModeHardcoreDesc;
            case "creative" -> gameModeCreativeDesc;
            case "debug" -> gameModeDebugDesc;
            default -> gameModeSurvivalDesc;
        };
    }

    public String difficultyDisplayName(String difficultyId) {
        return switch (difficultyId) {
            case "peaceful" -> difficultyPeaceful;
            case "easy" -> difficultyEasy;
            case "hard" -> difficultyHard;
            default -> difficultyNormal;
        };
    }

    /**
     * Clean English defaults for headless unit tests and SDK previews.
     */
    public static CreateWorldStrings englishDefaults() {
        return new CreateWorldStrings(
            "Create New World",
            "Cancel",
            "saves/%s",
            "Switch to light theme",
            "Switch to dark theme",
            "On",
            "Off",
            "World Identity & Mode",
            "Name your world and configure core gameplay rules",
            "World Name",
            "New World",
            "World name cannot be empty.",
            "Game Mode",
            "Survival",
            "Hardcore",
            "Creative",
            "Debug",
            "Search for resources, crafting, gain levels, health and hunger",
            "Same as Survival Mode, locked at hardest difficulty, and one life only",
            "Unlimited resources, free flying and destroy blocks instantly",
            "Debug world displaying all block states in an inspection grid",
            "Difficulty",
            "Controls hostile mob damage, hunger drain, and survival challenge",
            "Locked to Hard in Hardcore mode",
            "Peaceful",
            "Easy",
            "Normal",
            "Hard",
            "Allow Commands",
            "Enable commands like /gamemode, /tp, and /give",
            "Disabled in Hardcore mode",
            "World Generation",
            "Seed, terrain preset, and natural world features",
            "World Seed",
            "Leave blank for a random seed",
            "Random",
            "World Type",
            "Choose terrain generation preset and customize flat or single-biome worlds",
            "Customize",
            "Generate Structures",
            "Villages, strongholds, temples, and other natural structures",
            "Bonus Chest",
            "Spawn near a starter chest containing basic supplies and tools",
            "World Summary",
            "Live overview before creating your world",
            "World Name",
            "Save Folder",
            "Game Mode",
            "Difficulty",
            "Commands",
            "World Type",
            "Seed",
            "Data Packs",
            "%d active",
            "Advanced Configuration",
            "Game Rules",
            "Customize mob spawning, daylight cycle, keepInventory, and world mechanics",
            "Data Packs",
            "Manage built-in and custom world data packs",
            "Experiments",
            "Preview upcoming Minecraft gameplay features in this world",
            "Configure",
            "Create New World",
            "Filter world types…"
        );
    }
}

package io.github.richasy.rodel.ui.screens.worlds;

import java.util.EnumMap;
import java.util.Map;

/**
 * Localized static UI chrome strings for the Living Game UI Create World Workbench.
 */
public record CreateWorldStrings(
    String title,
    String backLabel,
    String folderBadgeFormat,
    String themeToLightTooltip,
    String themeToDarkTooltip,
    String toggleOn,
    String toggleOff,
    String identitySectionTitle,
    String coreRulesSectionTitle,
    String quickRulesSectionTitle,
    String quickRulesViewAllLabel,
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
    String debugModeNoticeTitle,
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
    String terrainSectionTitle,
    String featuresSectionTitle,
    String seedLabel,
    String seedDesc,
    String seedPlaceholder,
    String seedRandomLabel,
    String seedGenerateTooltip,
    String seedCopyTooltip,
    String seedCopiedTooltip,
    String worldTypeLabel,
    String worldTypeDesc,
    String customizePresetLabel,
    String generateStructuresLabel,
    String generateStructuresDesc,
    String bonusChestLabel,
    String bonusChestDesc,
    String bonusChestLockedHardcoreDesc,
    String rulesAllCategories,
    String rulesFilterPlaceholder,
    String rulesResetAllLabel,
    String rulesResetTooltip,
    String rulesModifiedBadge,
    String rulesDefaultFormat,
    String rulesInvalidInteger,
    String rulesNoResultsTitle,
    String rulesNoResultsDesc,
    String rulesClearFilterLabel,
    String rulesLegacyFallbackLabel,
    String rulesLegacyFallbackDesc,
    String extensionsSectionTitle,
    String dataPacksLabel,
    String dataPacksDesc,
    String dataPacksCountFormat,
    String experimentsLabel,
    String experimentsDesc,
    String configureButtonLabel,
    String createWorldCta,
    String comboFilterPlaceholder,
    Map<CreateWorldSection, String> sectionLabels,
    Map<CreateWorldSection, String> sectionSubtitles
) {
    public CreateWorldStrings {
        sectionLabels = copySectionMap(sectionLabels);
        sectionSubtitles = copySectionMap(sectionSubtitles);
    }

    public String sectionLabel(CreateWorldSection section) {
        return sectionLabels.getOrDefault(section, section.name());
    }

    public String sectionSubtitle(CreateWorldSection section) {
        return sectionSubtitles.getOrDefault(section, "");
    }

    public String formatFolderBadge(String targetFolder) {
        return String.format(folderBadgeFormat, targetFolder);
    }

    public String formatDataPackCount(int count) {
        return String.format(dataPacksCountFormat, count);
    }

    public String formatRuleDefault(String defaultVal) {
        return String.format(rulesDefaultFormat, defaultVal);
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

    private static Map<CreateWorldSection, String> copySectionMap(Map<CreateWorldSection, String> source) {
        EnumMap<CreateWorldSection, String> copy = new EnumMap<>(CreateWorldSection.class);
        if (source != null) {
            copy.putAll(source);
        }
        return Map.copyOf(copy);
    }

    /**
     * Clean English defaults for headless unit tests and SDK previews.
     */
    public static CreateWorldStrings englishDefaults() {
        EnumMap<CreateWorldSection, String> labels = new EnumMap<>(CreateWorldSection.class);
        labels.put(CreateWorldSection.GENERAL, "Basics & Mode");
        labels.put(CreateWorldSection.WORLD, "World Generation");
        labels.put(CreateWorldSection.RULES, "Game Rules");
        labels.put(CreateWorldSection.MORE, "Packs & Experiments");

        EnumMap<CreateWorldSection, String> subtitles = new EnumMap<>(CreateWorldSection.class);
        subtitles.put(CreateWorldSection.GENERAL, "Name your world, choose gameplay rules, and toggle common mechanics");
        subtitles.put(CreateWorldSection.WORLD, "World seed, terrain preset, natural structures, and starter chest");
        subtitles.put(CreateWorldSection.RULES, "Search and customize all vanilla and mod-registered world game rules");
        subtitles.put(CreateWorldSection.MORE, "Manage world data packs and preview upcoming experimental features");

        return new CreateWorldStrings(
            "Create New World",
            "Back",
            "saves/%s",
            "Switch to light theme",
            "Switch to dark theme",
            "On",
            "Off",
            "World Identity",
            "Gameplay Rules",
            "Quick Game Rules",
            "All Game Rules",
            "World Name",
            "New World",
            "World name cannot be empty.",
            "Game Mode",
            "Survival",
            "Hardcore",
            "Creative",
            "Debug",
            "Gather resources, craft, earn levels, and manage health & hunger",
            "Survival locked at Hard difficulty with one life only",
            "Unlimited resources, free flight, and instant block breaking",
            "Debug world displaying all block states in an inspection grid",
            "Debug World Preset Active",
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
            "Terrain & Seed",
            "Natural Features",
            "World Seed",
            "Leave blank to generate a fresh random seed automatically",
            "Leave blank for a random seed",
            "Random Seed",
            "Generate Random Seed",
            "Copy Seed",
            "Copied",
            "World Type",
            "Choose terrain generation preset and customize flat or single-biome worlds",
            "Customize",
            "Generate Structures",
            "Villages, strongholds, temples, and other natural structures",
            "Bonus Chest",
            "Spawn near a starter chest containing basic supplies and tools",
            "Disabled in Hardcore mode",
            "All Categories",
            "Search game rules…",
            "Reset All",
            "Reset to default",
            "Modified",
            "Default: %s",
            "Enter a valid integer.",
            "No Matching Game Rules",
            "Try a different rule name, identifier, or category filter.",
            "Clear Filter",
            "Game Rules",
            "Open Minecraft's classic game rules screen",
            "Extensions & Experiments",
            "Data Packs",
            "Manage built-in and custom world data packs",
            "%d active",
            "Experiments",
            "Preview upcoming Minecraft gameplay features in this world",
            "Configure",
            "Create New World",
            "Filter options…",
            labels,
            subtitles
        );
    }
}

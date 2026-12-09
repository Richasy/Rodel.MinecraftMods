package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Living Game UI Create World Workbench.
 * Intentionally decoupled from layout and widget nodes (enforced by ArchUnit).
 */
public final class CreateWorldState {
    public static final String MODE_SURVIVAL = "survival";
    public static final String MODE_HARDCORE = "hardcore";
    public static final String MODE_CREATIVE = "creative";
    public static final String MODE_DEBUG = "debug";

    public static final String DIFFICULTY_PEACEFUL = "peaceful";
    public static final String DIFFICULTY_EASY = "easy";
    public static final String DIFFICULTY_NORMAL = "normal";
    public static final String DIFFICULTY_HARD = "hard";

    public static final String RULE_CATEGORY_ALL = "all";

    public record WorldTypeOption(String id, String label, boolean hasCustomizer, boolean amplified) {
        public WorldTypeOption {
            id = id != null ? id : "";
            label = label != null ? label : id;
        }
    }

    private final Signal<CreateWorldSection> activeSection = new Signal<>(CreateWorldSection.GENERAL);
    private final Signal<String> ruleCategoryFilter = new Signal<>(RULE_CATEGORY_ALL);
    private final Signal<String> ruleFilterQuery = new Signal<>("");

    private final Signal<String> worldName;
    private final Signal<String> targetFolder;
    private final Signal<String> gameMode;
    private final Signal<String> difficulty;
    private final Signal<Boolean> allowCommands;
    private final Signal<String> seed;
    private final Signal<String> worldTypeId;
    private final Signal<List<WorldTypeOption>> worldTypes;
    private final Signal<Boolean> hasPresetCustomizer;
    private final Signal<Boolean> generateStructures;
    private final Signal<Boolean> bonusChest;
    private final Signal<Boolean> hardcoreLocked;
    private final Signal<Boolean> debugMode;
    private final Signal<Integer> dataPackCount;
    private final Signal<Boolean> experimentsAvailable;
    private final Signal<ThemeMode> themeMode;

    private final List<GameRuleEntryModel> gameRules;
    private final List<ModOptionEntryModel> modOptions;

    private final @Nullable Consumer<String> onWorldNameChanged;
    private final @Nullable Consumer<String> onGameModeChanged;
    private final @Nullable Consumer<String> onDifficultyChanged;
    private final @Nullable Consumer<Boolean> onAllowCommandsChanged;
    private final @Nullable Consumer<String> onSeedChanged;
    private final @Nullable Consumer<String> onWorldTypeChanged;
    private final @Nullable Consumer<Boolean> onGenerateStructuresChanged;
    private final @Nullable Consumer<Boolean> onBonusChestChanged;
    private final @Nullable Runnable onBack;
    private final @Nullable Runnable onToggleTheme;
    private final @Nullable Runnable onCustomizePreset;
    private final @Nullable Runnable onOpenGameRules;
    private final @Nullable Runnable onResetAllGameRules;
    private final @Nullable Runnable onOpenDataPacks;
    private final @Nullable Runnable onOpenExperiments;
    private final @Nullable Runnable onCreateWorld;
    private final CreateWorldStrings strings;

    private boolean commandsExplicitlySet;
    private @Nullable Runnable viewSyncCallback;

    public CreateWorldState(
        String initialWorldName,
        String initialTargetFolder,
        String initialGameMode,
        String initialDifficulty,
        boolean initialAllowCommands,
        String initialSeed,
        String initialWorldTypeId,
        List<WorldTypeOption> initialWorldTypes,
        boolean initialHasPresetCustomizer,
        boolean initialGenerateStructures,
        boolean initialBonusChest,
        boolean initialHardcoreLocked,
        boolean initialDebugMode,
        int initialDataPackCount,
        boolean initialExperimentsAvailable,
        List<GameRuleEntryModel> gameRules,
        List<ModOptionEntryModel> modOptions,
        ThemeMode initialTheme,
        @Nullable Consumer<String> onWorldNameChanged,
        @Nullable Consumer<String> onGameModeChanged,
        @Nullable Consumer<String> onDifficultyChanged,
        @Nullable Consumer<Boolean> onAllowCommandsChanged,
        @Nullable Consumer<String> onSeedChanged,
        @Nullable Consumer<String> onWorldTypeChanged,
        @Nullable Consumer<Boolean> onGenerateStructuresChanged,
        @Nullable Consumer<Boolean> onBonusChestChanged,
        @Nullable Runnable onBack,
        @Nullable Runnable onToggleTheme,
        @Nullable Runnable onCustomizePreset,
        @Nullable Runnable onOpenGameRules,
        @Nullable Runnable onResetAllGameRules,
        @Nullable Runnable onOpenDataPacks,
        @Nullable Runnable onOpenExperiments,
        @Nullable Runnable onCreateWorld,
        CreateWorldStrings strings
    ) {
        this.worldName = new Signal<>(initialWorldName != null ? initialWorldName : "New World");
        this.targetFolder = new Signal<>(initialTargetFolder != null ? initialTargetFolder : "New World");
        this.gameMode = new Signal<>(initialGameMode != null ? initialGameMode : MODE_SURVIVAL);
        this.difficulty = new Signal<>(initialDifficulty != null ? initialDifficulty : DIFFICULTY_NORMAL);
        this.allowCommands = new Signal<>(initialAllowCommands);
        this.seed = new Signal<>(initialSeed != null ? initialSeed : "");
        List<WorldTypeOption> safeTypes = initialWorldTypes != null ? List.copyOf(initialWorldTypes) : List.of();
        this.worldTypes = new Signal<>(safeTypes);
        String resolvedTypeId = initialWorldTypeId != null ? initialWorldTypeId : "";
        if (resolvedTypeId.isEmpty() && !safeTypes.isEmpty()) {
            resolvedTypeId = safeTypes.getFirst().id();
        }
        this.worldTypeId = new Signal<>(resolvedTypeId);
        this.hasPresetCustomizer = new Signal<>(initialHasPresetCustomizer);
        this.generateStructures = new Signal<>(initialGenerateStructures);
        this.bonusChest = new Signal<>(initialBonusChest);
        this.hardcoreLocked = new Signal<>(initialHardcoreLocked || MODE_HARDCORE.equals(this.gameMode.get()));
        this.debugMode = new Signal<>(initialDebugMode);
        this.dataPackCount = new Signal<>(Math.max(0, initialDataPackCount));
        this.experimentsAvailable = new Signal<>(initialExperimentsAvailable);
        this.gameRules = gameRules != null ? List.copyOf(gameRules) : List.of();
        this.modOptions = modOptions != null ? List.copyOf(modOptions) : List.of();
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);

        this.onWorldNameChanged = onWorldNameChanged;
        this.onGameModeChanged = onGameModeChanged;
        this.onDifficultyChanged = onDifficultyChanged;
        this.onAllowCommandsChanged = onAllowCommandsChanged;
        this.onSeedChanged = onSeedChanged;
        this.onWorldTypeChanged = onWorldTypeChanged;
        this.onGenerateStructuresChanged = onGenerateStructuresChanged;
        this.onBonusChestChanged = onBonusChestChanged;
        this.onBack = onBack;
        this.onToggleTheme = onToggleTheme;
        this.onCustomizePreset = onCustomizePreset;
        this.onOpenGameRules = onOpenGameRules;
        this.onResetAllGameRules = onResetAllGameRules;
        this.onOpenDataPacks = onOpenDataPacks;
        this.onOpenExperiments = onOpenExperiments;
        this.onCreateWorld = onCreateWorld;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public Signal<CreateWorldSection> activeSection() {
        return activeSection;
    }

    public Signal<String> ruleCategoryFilter() {
        return ruleCategoryFilter;
    }

    public Signal<String> ruleFilterQuery() {
        return ruleFilterQuery;
    }

    public Signal<String> worldName() {
        return worldName;
    }

    public Signal<String> targetFolder() {
        return targetFolder;
    }

    public Signal<String> gameMode() {
        return gameMode;
    }

    public Signal<String> difficulty() {
        return difficulty;
    }

    public Signal<Boolean> allowCommands() {
        return allowCommands;
    }

    public Signal<String> seed() {
        return seed;
    }

    public Signal<String> worldTypeId() {
        return worldTypeId;
    }

    public Signal<List<WorldTypeOption>> worldTypes() {
        return worldTypes;
    }

    public Signal<Boolean> hasPresetCustomizer() {
        return hasPresetCustomizer;
    }

    public Signal<Boolean> generateStructures() {
        return generateStructures;
    }

    public Signal<Boolean> bonusChest() {
        return bonusChest;
    }

    public Signal<Boolean> hardcoreLocked() {
        return hardcoreLocked;
    }

    public Signal<Boolean> debugMode() {
        return debugMode;
    }

    public Signal<Integer> dataPackCount() {
        return dataPackCount;
    }

    public Signal<Boolean> experimentsAvailable() {
        return experimentsAvailable;
    }

    public List<GameRuleEntryModel> gameRules() {
        return gameRules;
    }

    public List<ModOptionEntryModel> modOptions() {
        return modOptions;
    }

    public List<ModOptionEntryModel> modOptionsForSection(CreateWorldSection section) {
        List<ModOptionEntryModel> result = new ArrayList<>();
        for (ModOptionEntryModel opt : modOptions) {
            if (opt.section() == section) {
                result.add(opt);
            }
        }
        return List.copyOf(result);
    }

    public List<GameRuleEntryModel> featuredGameRules() {
        List<GameRuleEntryModel> featured = new ArrayList<>();
        for (GameRuleEntryModel rule : gameRules) {
            if (rule.featured()) {
                featured.add(rule);
            }
        }
        return List.copyOf(featured);
    }

    public int modifiedGameRuleCount() {
        int count = 0;
        for (GameRuleEntryModel rule : gameRules) {
            if (!rule.isDefault().getAsBoolean()) {
                count++;
            }
        }
        return count;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public CreateWorldStrings strings() {
        return strings;
    }

    public boolean canCreateWorld() {
        return !worldName.get().trim().isEmpty();
    }

    public String effectiveGameMode() {
        return debugMode.get() ? MODE_DEBUG : gameMode.get();
    }

    public String effectiveDifficulty() {
        return hardcoreLocked.get() ? DIFFICULTY_HARD : difficulty.get();
    }

    public boolean effectiveAllowCommands() {
        if (debugMode.get()) {
            return true;
        }
        if (hardcoreLocked.get()) {
            return false;
        }
        return allowCommands.get();
    }

    public boolean effectiveGenerateStructures() {
        return !debugMode.get() && generateStructures.get();
    }

    public boolean effectiveBonusChest() {
        return !debugMode.get() && !hardcoreLocked.get() && bonusChest.get();
    }

    public String selectedWorldTypeLabel() {
        String id = worldTypeId.get();
        for (WorldTypeOption option : worldTypes.get()) {
            if (id.equals(option.id())) {
                return option.label();
            }
        }
        return id;
    }

    public void updateWorldNameFromUser(String nextName) {
        String safe = nextName != null ? nextName : "";
        worldName.set(safe);
        if (onWorldNameChanged != null) {
            onWorldNameChanged.accept(safe);
        } else {
            String trimmed = safe.trim();
            targetFolder.set(trimmed.isEmpty() ? "New World" : trimmed);
        }
        syncView();
    }

    public void updateGameModeFromUser(String nextMode) {
        if (nextMode == null || nextMode.isBlank()) {
            return;
        }
        gameMode.set(nextMode);
        boolean hardcore = MODE_HARDCORE.equals(nextMode);
        hardcoreLocked.set(hardcore);
        if (hardcore) {
            difficulty.set(DIFFICULTY_HARD);
            allowCommands.set(false);
            bonusChest.set(false);
        } else if (!commandsExplicitlySet) {
            allowCommands.set(MODE_CREATIVE.equals(nextMode));
        }
        if (onGameModeChanged != null) {
            onGameModeChanged.accept(nextMode);
        }
        syncView();
    }

    public void updateDifficultyFromUser(String nextDifficulty) {
        if (hardcoreLocked.get() || debugMode.get() || nextDifficulty == null || nextDifficulty.isBlank()) {
            return;
        }
        difficulty.set(nextDifficulty);
        if (onDifficultyChanged != null) {
            onDifficultyChanged.accept(nextDifficulty);
        }
        syncView();
    }

    public void updateAllowCommandsFromUser(boolean allowed) {
        if (hardcoreLocked.get() || debugMode.get()) {
            return;
        }
        commandsExplicitlySet = true;
        allowCommands.set(allowed);
        if (onAllowCommandsChanged != null) {
            onAllowCommandsChanged.accept(allowed);
        }
        syncView();
    }

    public void updateSeedFromUser(String nextSeed) {
        String safe = nextSeed != null ? nextSeed : "";
        seed.set(safe);
        if (onSeedChanged != null) {
            onSeedChanged.accept(safe);
        }
        syncView();
    }

    public void randomizeSeedFromUser() {
        long val = ThreadLocalRandom.current().nextLong();
        if (val == 0L) {
            val = 1L;
        }
        updateSeedFromUser(Long.toString(val));
    }

    public void updateWorldTypeFromUser(String nextTypeId) {
        if (nextTypeId == null || nextTypeId.isBlank()) {
            return;
        }
        worldTypeId.set(nextTypeId);
        boolean customizer = false;
        for (WorldTypeOption option : worldTypes.get()) {
            if (nextTypeId.equals(option.id())) {
                customizer = option.hasCustomizer();
                break;
            }
        }
        hasPresetCustomizer.set(customizer);
        if (onWorldTypeChanged != null) {
            onWorldTypeChanged.accept(nextTypeId);
        }
        syncView();
    }

    public void updateGenerateStructuresFromUser(boolean enabled) {
        if (debugMode.get()) {
            return;
        }
        generateStructures.set(enabled);
        if (onGenerateStructuresChanged != null) {
            onGenerateStructuresChanged.accept(enabled);
        }
        syncView();
    }

    public void updateBonusChestFromUser(boolean enabled) {
        if (debugMode.get() || hardcoreLocked.get()) {
            return;
        }
        bonusChest.set(enabled);
        if (onBonusChestChanged != null) {
            onBonusChestChanged.accept(enabled);
        }
        syncView();
    }

    public void invokeResetAllGameRules() {
        if (onResetAllGameRules != null) {
            onResetAllGameRules.run();
        } else {
            for (GameRuleEntryModel rule : gameRules) {
                rule.onReset().run();
            }
        }
        syncView();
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

    public void invokeCustomizePreset() {
        if (onCustomizePreset != null && hasPresetCustomizer.get()) {
            onCustomizePreset.run();
        }
    }

    public void invokeOpenGameRules() {
        if (onOpenGameRules != null) {
            onOpenGameRules.run();
        }
    }

    public void invokeOpenDataPacks() {
        if (onOpenDataPacks != null) {
            onOpenDataPacks.run();
        }
    }

    public void invokeOpenExperiments() {
        if (onOpenExperiments != null && experimentsAvailable.get()) {
            onOpenExperiments.run();
        }
    }

    public void invokeCreateWorld() {
        if (onCreateWorld != null && canCreateWorld()) {
            onCreateWorld.run();
        }
    }
}

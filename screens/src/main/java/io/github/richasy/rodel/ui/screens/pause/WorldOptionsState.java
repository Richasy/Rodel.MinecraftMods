package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;

/**
 * Pure-Java presentation model for the World Options screen.
 * Mirrors Minecraft 26.3's {@code WorldOptionsScreen} permission, hardcore, demo,
 * LAN port validation (1024–65535), and dirty-state tracking rules without any Minecraft imports.
 */
public final class WorldOptionsState {
    public static final int PORT_MIN = 1024;
    public static final int PORT_MAX = 65535;

    public enum DifficultyOption {
        PEACEFUL,
        EASY,
        NORMAL,
        HARD
    }

    public enum GameModeOption {
        SURVIVAL,
        CREATIVE,
        ADVENTURE,
        SPECTATOR
    }

    public enum MultiplayerScopeOption {
        OFF,
        LAN
    }

    private final @Nullable String worldName;
    private final boolean hasIntegratedServer;
    private final boolean isSingleplayerOwner;
    private final boolean hardcore;
    private final boolean demo;
    private final boolean hasOwnerPermission;
    private final boolean hasRestrictionsAction;

    private boolean hasDifficultyEditPermission;
    private boolean hasGamemasterPermission;

    private DifficultyOption initialDifficulty;
    private DifficultyOption wantedDifficulty;
    private boolean initialDifficultyLocked;
    private boolean wantedDifficultyLocked;

    private GameModeOption initialDefaultGameMode;
    private GameModeOption wantedDefaultGameMode;
    private @Nullable GameModeOption initialPersonalGameMode;
    private @Nullable GameModeOption wantedPersonalGameMode;

    private final boolean initialAllowCommands;
    private boolean wantedAllowCommands;

    private final MultiplayerScopeOption initialMultiplayerScope;
    private MultiplayerScopeOption wantedMultiplayerScope;

    private final int initialPort;
    private int resolvedPort;
    private String portText;
    private boolean portValid = true;
    private @Nullable String portError;

    private final boolean initialGuestCommandAccess;
    private boolean wantedGuestCommandAccess;

    private final boolean initialForceGameMode;
    private boolean wantedForceGameMode;

    private final IntPredicate portAvailabilityChecker;
    private final IntSupplier availablePortSupplier;

    private final Signal<ThemeMode> themeMode;
    private final Runnable onToggleTheme;
    private final Runnable onBack;
    private final Runnable onApply;
    private final Runnable onOpenGameRules;
    private final @Nullable Runnable onOpenRestrictions;
    private final WorldOptionsStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public WorldOptionsState(
        @Nullable String worldName,
        boolean hasIntegratedServer,
        boolean isSingleplayerOwner,
        boolean hardcore,
        boolean demo,
        boolean hasDifficultyEditPermission,
        boolean hasGamemasterPermission,
        boolean hasOwnerPermission,
        DifficultyOption initialDifficulty,
        boolean initialDifficultyLocked,
        GameModeOption initialDefaultGameMode,
        @Nullable GameModeOption initialPersonalGameMode,
        boolean initialAllowCommands,
        MultiplayerScopeOption initialMultiplayerScope,
        int initialPort,
        int suggestedAvailablePort,
        boolean initialGuestCommandAccess,
        boolean initialForceGameMode,
        IntPredicate portAvailabilityChecker,
        IntSupplier availablePortSupplier,
        ThemeMode initialThemeMode,
        Runnable onToggleTheme,
        Runnable onBack,
        Runnable onApply,
        Runnable onOpenGameRules,
        @Nullable Runnable onOpenRestrictions,
        WorldOptionsStrings strings
    ) {
        this.worldName = worldName;
        this.hasIntegratedServer = hasIntegratedServer;
        this.isSingleplayerOwner = isSingleplayerOwner;
        this.hardcore = hardcore;
        this.demo = demo;
        this.hasDifficultyEditPermission = hasDifficultyEditPermission;
        this.hasGamemasterPermission = hasGamemasterPermission;
        this.hasOwnerPermission = hasOwnerPermission;
        this.hasRestrictionsAction = onOpenRestrictions != null;

        this.initialDifficulty = Objects.requireNonNull(initialDifficulty, "initialDifficulty");
        this.wantedDifficulty = this.initialDifficulty;
        this.initialDifficultyLocked = initialDifficultyLocked || hardcore;
        this.wantedDifficultyLocked = this.initialDifficultyLocked;

        this.initialDefaultGameMode = Objects.requireNonNull(initialDefaultGameMode, "initialDefaultGameMode");
        this.wantedDefaultGameMode = this.initialDefaultGameMode;
        this.initialPersonalGameMode = initialPersonalGameMode;
        this.wantedPersonalGameMode = initialPersonalGameMode;

        this.initialAllowCommands = initialAllowCommands;
        this.wantedAllowCommands = initialAllowCommands;

        this.initialMultiplayerScope = Objects.requireNonNull(initialMultiplayerScope, "initialMultiplayerScope");
        this.wantedMultiplayerScope = this.initialMultiplayerScope;

        this.initialPort = initialPort;
        this.resolvedPort = initialMultiplayerScope == MultiplayerScopeOption.LAN
            ? initialPort
            : suggestedAvailablePort;
        this.portText = initialMultiplayerScope == MultiplayerScopeOption.LAN && initialPort > 0
            ? String.valueOf(initialPort)
            : "";

        this.initialGuestCommandAccess = initialGuestCommandAccess;
        this.wantedGuestCommandAccess = initialGuestCommandAccess;
        this.initialForceGameMode = initialForceGameMode;
        this.wantedForceGameMode = initialForceGameMode;

        this.portAvailabilityChecker = portAvailabilityChecker != null ? portAvailabilityChecker : p -> true;
        this.availablePortSupplier = availablePortSupplier != null ? availablePortSupplier : () -> suggestedAvailablePort;
        this.themeMode = new Signal<>(initialThemeMode != null ? initialThemeMode : ThemeMode.DARK);
        this.onToggleTheme = onToggleTheme != null ? onToggleTheme : () -> {};
        this.onBack = onBack != null ? onBack : () -> {};
        this.onApply = onApply != null ? onApply : () -> {};
        this.onOpenGameRules = onOpenGameRules != null ? onOpenGameRules : () -> {};
        this.onOpenRestrictions = onOpenRestrictions;
        this.strings = strings != null ? strings : WorldOptionsStrings.englishDefaults();
    }

    public @Nullable String worldName() {
        return worldName;
    }

    public boolean hasIntegratedServer() {
        return hasIntegratedServer;
    }

    public boolean isSingleplayerOwner() {
        return isSingleplayerOwner;
    }

    public boolean isHardcore() {
        return hardcore;
    }

    public boolean isDemo() {
        return demo;
    }

    public boolean hasRestrictionsAction() {
        return hasRestrictionsAction;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public WorldOptionsStrings strings() {
        return strings;
    }

    // --- Difficulty ---

    public DifficultyOption initialDifficulty() {
        return initialDifficulty;
    }

    public DifficultyOption wantedDifficulty() {
        return wantedDifficulty;
    }

    public boolean initialDifficultyLocked() {
        return initialDifficultyLocked;
    }

    public boolean wantedDifficultyLocked() {
        return wantedDifficultyLocked;
    }

    public boolean canEditDifficulty() {
        return hasDifficultyEditPermission && !initialDifficultyLocked && !hardcore;
    }

    public @Nullable String difficultyDisabledReason() {
        if (!hasDifficultyEditPermission) {
            return strings.difficultyDisabledOperatorTooltip();
        }
        if (initialDifficultyLocked && !hardcore) {
            return strings.difficultyDisabledLockedTooltip();
        }
        if (hardcore) {
            return strings.difficultyDisabledHardcoreTooltip();
        }
        return null;
    }

    public void setWantedDifficulty(DifficultyOption difficulty) {
        if (!canEditDifficulty() || difficulty == null) {
            return;
        }
        this.wantedDifficulty = difficulty;
        syncView();
    }

    public void confirmLockDifficulty() {
        if (!canEditDifficulty()) {
            return;
        }
        this.wantedDifficultyLocked = true;
        syncView();
    }

    public void cancelPendingLockDifficulty() {
        if (initialDifficultyLocked || !wantedDifficultyLocked) {
            return;
        }
        this.wantedDifficultyLocked = false;
        syncView();
    }

    // --- Game Modes & Commands ---

    public GameModeOption initialDefaultGameMode() {
        return initialDefaultGameMode;
    }

    public GameModeOption wantedDefaultGameMode() {
        return wantedDefaultGameMode;
    }

    public @Nullable GameModeOption initialPersonalGameMode() {
        return initialPersonalGameMode;
    }

    public @Nullable GameModeOption wantedPersonalGameMode() {
        return wantedPersonalGameMode;
    }

    public boolean hasPersonalGameMode() {
        return isSingleplayerOwner && initialPersonalGameMode != null;
    }

    public boolean initialAllowCommands() {
        return initialAllowCommands;
    }

    public boolean wantedAllowCommands() {
        return wantedAllowCommands;
    }

    public boolean hasEffectiveGamemaster() {
        return isSingleplayerOwner ? wantedAllowCommands : hasGamemasterPermission;
    }

    public boolean canEditGameModes() {
        return isSingleplayerOwner && !hardcore && hasEffectiveGamemaster();
    }

    public String defaultGameModeDescription() {
        if (hardcore) {
            return strings.gameModeDisabledHardcoreTooltip();
        }
        if (!hasEffectiveGamemaster()) {
            return strings.gameModeDisabledOperatorTooltip();
        }
        return strings.defaultGameModeTooltip();
    }

    public String personalGameModeDescription() {
        if (hardcore) {
            return strings.gameModeDisabledHardcoreTooltip();
        }
        if (!hasEffectiveGamemaster()) {
            return strings.gameModeDisabledOperatorTooltip();
        }
        return strings.personalGameModeTooltip();
    }

    public boolean canEditAllowCommands() {
        if (!isSingleplayerOwner || demo) {
            return false;
        }
        return !hardcore || hasOwnerPermission;
    }

    public String allowCommandsDescription() {
        if (demo) {
            return strings.allowCommandsDisabledDemoTooltip();
        }
        if (hardcore && !hasOwnerPermission) {
            return strings.allowCommandsDisabledHardcoreTooltip();
        }
        return strings.allowCommandsTooltip();
    }

    public boolean canOpenGameRules() {
        return !hardcore && hasEffectiveGamemaster();
    }

    public @Nullable String gameRulesDisabledReason() {
        if (hardcore) {
            return strings.gameRulesDisabledHardcoreTooltip();
        }
        if (!hasEffectiveGamemaster()) {
            return strings.gameRulesDisabledTooltip();
        }
        return null;
    }

    public void setWantedDefaultGameMode(GameModeOption mode) {
        if (!canEditGameModes() || mode == null) {
            return;
        }
        this.wantedDefaultGameMode = mode;
        syncView();
    }

    public void setWantedPersonalGameMode(GameModeOption mode) {
        if (!canEditGameModes() || !hasPersonalGameMode() || mode == null) {
            return;
        }
        this.wantedPersonalGameMode = mode;
        syncView();
    }

    public void setWantedAllowCommands(boolean allow) {
        if (!canEditAllowCommands()) {
            return;
        }
        this.wantedAllowCommands = allow;
        if (!allow) {
            this.wantedDefaultGameMode = initialDefaultGameMode;
            this.wantedPersonalGameMode = initialPersonalGameMode != null ? initialDefaultGameMode : null;
        }
        syncView();
    }

    // --- Multiplayer & LAN ---

    public MultiplayerScopeOption initialMultiplayerScope() {
        return initialMultiplayerScope;
    }

    public MultiplayerScopeOption wantedMultiplayerScope() {
        return wantedMultiplayerScope;
    }

    public boolean isPortRequired() {
        return hasIntegratedServer && wantedMultiplayerScope == MultiplayerScopeOption.LAN;
    }

    public int initialPort() {
        return initialPort;
    }

    public int resolvedPort() {
        return resolvedPort;
    }

    public String portText() {
        return portText;
    }

    public boolean isPortValid() {
        return !isPortRequired() || portValid;
    }

    public @Nullable String portError() {
        return isPortRequired() ? portError : null;
    }

    public String portPlaceholder() {
        if (isPortRequired() && resolvedPort > 0) {
            return String.valueOf(resolvedPort);
        }
        return strings.lanPortPlaceholder();
    }

    public void setWantedMultiplayerScope(MultiplayerScopeOption scope) {
        if (!hasIntegratedServer || scope == null) {
            return;
        }
        this.wantedMultiplayerScope = scope;
        if (scope == MultiplayerScopeOption.LAN) {
            if (initialMultiplayerScope == MultiplayerScopeOption.LAN && initialPort > 0) {
                this.portText = String.valueOf(initialPort);
                this.resolvedPort = initialPort;
            } else if (portText.isBlank()) {
                this.resolvedPort = availablePortSupplier.getAsInt();
            }
            validatePortText(this.portText);
        } else {
            this.portText = "";
            this.portError = null;
            this.portValid = true;
        }
        syncView();
    }

    public void setPortText(String rawText) {
        this.portText = rawText != null ? rawText : "";
        validatePortText(this.portText);
        syncView();
    }

    private void validatePortText(String raw) {
        if (!isPortRequired()) {
            portError = null;
            portValid = true;
            return;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            resolvedPort = availablePortSupplier.getAsInt();
            portError = null;
            portValid = true;
            return;
        }
        int parsed;
        try {
            parsed = Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            resolvedPort = availablePortSupplier.getAsInt();
            portError = strings.invalidPortError();
            portValid = false;
            return;
        }
        if (parsed < PORT_MIN || parsed > PORT_MAX) {
            portError = strings.invalidPortError();
            portValid = false;
            return;
        }
        if (parsed != initialPort && !portAvailabilityChecker.test(parsed)) {
            portError = strings.portUnavailableError();
            portValid = false;
            return;
        }
        resolvedPort = parsed;
        portError = null;
        portValid = true;
    }

    public boolean initialGuestCommandAccess() {
        return initialGuestCommandAccess;
    }

    public boolean canEditGuestCommands() {
        return hasIntegratedServer
            && wantedMultiplayerScope == MultiplayerScopeOption.LAN
            && wantedAllowCommands;
    }

    public boolean effectiveGuestCommands() {
        return canEditGuestCommands() && wantedGuestCommandAccess;
    }

    public String guestCommandsDescription() {
        if (wantedMultiplayerScope != MultiplayerScopeOption.LAN) {
            return strings.guestCommandsDisabledScopeTooltip();
        }
        if (!wantedAllowCommands) {
            return strings.guestCommandsDisabledCommandsTooltip();
        }
        return strings.guestCommandsTooltip();
    }

    public void setWantedGuestCommandAccess(boolean allow) {
        if (!canEditGuestCommands()) {
            return;
        }
        this.wantedGuestCommandAccess = allow;
        syncView();
    }

    public boolean initialForceGameMode() {
        return initialForceGameMode;
    }

    public boolean canEditForceGameMode() {
        return hasIntegratedServer
            && wantedMultiplayerScope == MultiplayerScopeOption.LAN
            && !effectiveGuestCommands()
            && !hardcore;
    }

    public boolean effectiveForceGameMode() {
        if (hardcore || wantedMultiplayerScope != MultiplayerScopeOption.LAN) {
            return true;
        }
        if (effectiveGuestCommands()) {
            return false;
        }
        return wantedForceGameMode;
    }

    public String forceGameModeDescription() {
        if (hardcore) {
            return strings.forceGameModeDisabledHardcoreTooltip();
        }
        if (wantedMultiplayerScope != MultiplayerScopeOption.LAN) {
            return strings.forceGameModeDisabledScopeTooltip();
        }
        if (effectiveGuestCommands()) {
            return strings.forceGameModeDisabledCommandsTooltip();
        }
        return effectiveForceGameMode()
            ? strings.forceGameModeOnTooltip()
            : strings.forceGameModeOffTooltip();
    }

    public void setWantedForceGameMode(boolean force) {
        if (!canEditForceGameMode()) {
            return;
        }
        this.wantedForceGameMode = force;
        syncView();
    }

    // --- Dirty / Apply Tracking ---

    public boolean lanPortChanged() {
        return hasIntegratedServer
            && wantedMultiplayerScope == MultiplayerScopeOption.LAN
            && initialMultiplayerScope == MultiplayerScopeOption.LAN
            && resolvedPort != initialPort;
    }

    public boolean hasSettingsChanges() {
        if (wantedDifficulty != initialDifficulty || wantedDifficultyLocked != initialDifficultyLocked) {
            return true;
        }
        if (isSingleplayerOwner) {
            if (wantedDefaultGameMode != initialDefaultGameMode
                || wantedPersonalGameMode != initialPersonalGameMode
                || wantedAllowCommands != initialAllowCommands
            ) {
                return true;
            }
        }
        if (hasIntegratedServer) {
            if (wantedMultiplayerScope != initialMultiplayerScope) {
                return true;
            }
            if (wantedMultiplayerScope == MultiplayerScopeOption.LAN
                && (effectiveGuestCommands() != initialGuestCommandAccess
                    || effectiveForceGameMode() != initialForceGameMode
                    || lanPortChanged())
            ) {
                return true;
            }
        }
        return false;
    }

    public boolean canApply() {
        return hasSettingsChanges() && isPortValid();
    }

    // --- External Server Reactions ---

    public void onExternalDifficultyUpdated(
        DifficultyOption difficulty,
        boolean locked,
        boolean canEditDifficultyNow
    ) {
        this.initialDifficulty = Objects.requireNonNull(difficulty, "difficulty");
        this.wantedDifficulty = this.initialDifficulty;
        this.initialDifficultyLocked = locked || hardcore;
        this.wantedDifficultyLocked = this.initialDifficultyLocked;
        this.hasDifficultyEditPermission = canEditDifficultyNow;
        syncView();
    }

    public void onExternalGamemasterPermissionChanged(boolean hasPerm, boolean canEditDifficultyNow) {
        this.hasGamemasterPermission = hasPerm;
        this.hasDifficultyEditPermission = canEditDifficultyNow;
        if (!hasPerm && isSingleplayerOwner) {
            this.wantedDefaultGameMode = initialDefaultGameMode;
            this.wantedPersonalGameMode = initialPersonalGameMode != null ? initialDefaultGameMode : null;
        }
        syncView();
    }

    public void onExternalDefaultGameModeUpdated(GameModeOption mode) {
        this.initialDefaultGameMode = Objects.requireNonNull(mode, "mode");
        this.wantedDefaultGameMode = this.initialDefaultGameMode;
        syncView();
    }

    public void onExternalPersonalGameModeUpdated(GameModeOption mode) {
        this.initialPersonalGameMode = Objects.requireNonNull(mode, "mode");
        this.wantedPersonalGameMode = this.initialPersonalGameMode;
        syncView();
    }

    // --- Actions & View Sync ---

    public void invokeBack() {
        onBack.run();
    }

    public void invokeApply() {
        if (canApply()) {
            onApply.run();
        }
    }

    public void invokeOpenGameRules() {
        if (canOpenGameRules()) {
            onOpenGameRules.run();
        }
    }

    public void invokeOpenRestrictions() {
        if (onOpenRestrictions != null) {
            onOpenRestrictions.run();
        }
    }

    public void invokeToggleTheme() {
        onToggleTheme.run();
        syncView();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }
}

package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Reactive presentation model for {@code RealmsSlotOptionsScreen}.
 */
public final class RealmsSlotOptionsState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String worldNameLabel;
    private final String worldNamePlaceholder;
    private final String gameModeLabel;
    private final String difficultyLabel;
    private final String forceGameModeLabel;
    private final String spawnProtectionLabel;
    private final String spawnProtectionOffLabel;
    private final String spawnProtectionBlocksPattern;
    private final String saveLabel;
    private final String cancelLabel;
    private final List<String> gameModeOptions;
    private final List<String> difficultyOptions;
    private final boolean hardcore;

    private final Signal<String> worldName;
    private final Signal<Integer> gameModeIndex;
    private final Signal<Integer> difficultyIndex;
    private final Signal<Boolean> forceGameMode;
    private final Signal<Integer> spawnProtection;

    private @Nullable Runnable onSave;
    private @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncCallback;

    public RealmsSlotOptionsState(
        String eyebrow,
        String title,
        String backTooltip,
        String worldNameLabel,
        String worldNamePlaceholder,
        String gameModeLabel,
        String difficultyLabel,
        String forceGameModeLabel,
        String spawnProtectionLabel,
        String spawnProtectionOffLabel,
        String spawnProtectionBlocksPattern,
        String saveLabel,
        String cancelLabel,
        List<String> gameModeOptions,
        List<String> difficultyOptions,
        boolean hardcore,
        String initialName,
        int initialGameMode,
        int initialDifficulty,
        boolean initialForceGameMode,
        int initialSpawnProtection
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.worldNameLabel = worldNameLabel;
        this.worldNamePlaceholder = worldNamePlaceholder;
        this.gameModeLabel = gameModeLabel;
        this.difficultyLabel = difficultyLabel;
        this.forceGameModeLabel = forceGameModeLabel;
        this.spawnProtectionLabel = spawnProtectionLabel;
        this.spawnProtectionOffLabel = spawnProtectionOffLabel;
        this.spawnProtectionBlocksPattern = spawnProtectionBlocksPattern;
        this.saveLabel = saveLabel;
        this.cancelLabel = cancelLabel;
        this.gameModeOptions = List.copyOf(gameModeOptions);
        this.difficultyOptions = List.copyOf(difficultyOptions);
        this.hardcore = hardcore;
        this.worldName = new Signal<>(initialName != null ? initialName : "");
        this.gameModeIndex = new Signal<>(Math.max(0, Math.min(this.gameModeOptions.size() - 1, initialGameMode)));
        this.difficultyIndex = new Signal<>(Math.max(0, Math.min(this.difficultyOptions.size() - 1, initialDifficulty)));
        this.forceGameMode = new Signal<>(initialForceGameMode);
        this.spawnProtection = new Signal<>(Math.max(0, Math.min(16, initialSpawnProtection)));
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String worldNameLabel() { return worldNameLabel; }
    public String worldNamePlaceholder() { return worldNamePlaceholder; }
    public String gameModeLabel() { return gameModeLabel; }
    public String difficultyLabel() { return difficultyLabel; }
    public String forceGameModeLabel() { return forceGameModeLabel; }
    public String spawnProtectionLabel() { return spawnProtectionLabel; }
    public String spawnProtectionOffLabel() { return spawnProtectionOffLabel; }
    public String spawnProtectionBlocksPattern() { return spawnProtectionBlocksPattern; }
    public String saveLabel() { return saveLabel; }
    public String cancelLabel() { return cancelLabel; }
    public List<String> gameModeOptions() { return gameModeOptions; }
    public List<String> difficultyOptions() { return difficultyOptions; }
    public boolean hardcore() { return hardcore; }

    public Signal<String> worldName() { return worldName; }
    public Signal<Integer> gameModeIndex() { return gameModeIndex; }
    public Signal<Integer> difficultyIndex() { return difficultyIndex; }
    public Signal<Boolean> forceGameMode() { return forceGameMode; }
    public Signal<Integer> spawnProtection() { return spawnProtection; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnSave(@Nullable Runnable cb) { this.onSave = cb; }
    public void setOnCancel(@Nullable Runnable cb) { this.onCancel = cb; }

    public void updateWorldName(String v) { worldName.set(v != null ? v : ""); notifySync(); }
    public void updateGameMode(int idx) { gameModeIndex.set(idx); notifySync(); }
    public void updateDifficulty(int idx) { difficultyIndex.set(idx); notifySync(); }
    public void updateForceGameMode(boolean v) { forceGameMode.set(v); notifySync(); }
    public void updateSpawnProtection(int v) { spawnProtection.set(Math.max(0, Math.min(16, v))); notifySync(); }

    public void save() { if (onSave != null) onSave.run(); }
    public void cancel() { if (onCancel != null) onCancel.run(); }

    private void notifySync() {
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }
}

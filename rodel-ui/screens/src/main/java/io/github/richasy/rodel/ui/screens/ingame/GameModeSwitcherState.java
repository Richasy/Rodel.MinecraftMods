package io.github.richasy.rodel.ui.screens.ingame;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model for the {@code F3+F4} Game Mode Switcher floating overlay.
 */
public final class GameModeSwitcherState {
    public enum ModeId {
        CREATIVE,
        SURVIVAL,
        ADVENTURE,
        SPECTATOR
    }

    public record ModeOption(
        ModeId id,
        String label,
        String shortcutNumber,
        boolean currentPlayerMode
    ) {}

    public record Strings(
        String shortcutBadge,
        String currentBadge,
        String cycleKeyName,
        String cycleHint,
        String releaseHint
    ) {}

    private final List<ModeOption> options;
    private final Strings strings;
    private final Consumer<ModeId> onHoverSelect;
    private final Consumer<ModeId> onCommit;
    private ModeId selectedMode;

    public GameModeSwitcherState(
        List<ModeOption> options,
        ModeId initialSelected,
        Strings strings,
        Consumer<ModeId> onHoverSelect,
        Consumer<ModeId> onCommit
    ) {
        this.options = List.copyOf(options);
        this.selectedMode = initialSelected;
        this.strings = strings;
        this.onHoverSelect = onHoverSelect;
        this.onCommit = onCommit;
    }

    public List<ModeOption> options() {
        return options;
    }

    public Strings strings() {
        return strings;
    }

    public ModeId selectedMode() {
        return selectedMode;
    }

    public void setSelectedMode(ModeId mode) {
        if (mode != null) {
            this.selectedMode = mode;
        }
    }

    public @Nullable ModeOption selectedOption() {
        for (ModeOption opt : options) {
            if (opt.id() == selectedMode) {
                return opt;
            }
        }
        return options.isEmpty() ? null : options.getFirst();
    }

    public void notifyHoverSelect(ModeId mode) {
        this.selectedMode = mode;
        onHoverSelect.accept(mode);
    }

    public void notifyCommit(ModeId mode) {
        this.selectedMode = mode;
        onCommit.accept(mode);
    }
}

package io.github.richasy.rodel.ui.screens.ingame;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Pure-Java presentation model shared by {@code CommandBlockEditScreen} and
 * {@code MinecartCommandBlockEditScreen}.
 */
public final class CommandBlockState {
    public enum BlockMode {
        IMPULSE,
        CHAIN,
        REPEAT
    }

    public record SuggestionItem(
        String text,
        @Nullable String tooltip,
        boolean selected
    ) {}

    public record Strings(
        String eyebrow,
        String title,
        String commandLabel,
        String commandPlaceholder,
        String previousOutputLabel,
        String noOutputPlaceholder,
        String trackOutputLabel,
        String modeLabel,
        String modeImpulse,
        String modeChain,
        String modeRepeat,
        String conditionLabel,
        String unconditionalLabel,
        String conditionalLabel,
        String activationLabel,
        String needsRedstoneLabel,
        String alwaysActiveLabel,
        String doneLabel,
        String cancelLabel
    ) {}

    private final Strings strings;
    private final boolean minecart;
    private final Consumer<String> onCommandChanged;
    private final Consumer<Boolean> onTrackOutputChanged;
    private final Consumer<BlockMode> onModeChanged;
    private final Consumer<Boolean> onConditionalChanged;
    private final Consumer<Boolean> onAlwaysActiveChanged;
    private final IntConsumer onSuggestionClicked;
    private final Runnable onDone;
    private final Runnable onCancel;

    private String command;
    private String previousOutput;
    private boolean trackOutput;
    private BlockMode mode;
    private boolean conditional;
    private boolean alwaysActive;
    private boolean controlsEnabled = true;
    private List<SuggestionItem> suggestions = List.of();
    private List<String> usageLines = List.of();

    public CommandBlockState(
        Strings strings,
        boolean minecart,
        String initialCommand,
        String previousOutput,
        boolean trackOutput,
        BlockMode mode,
        boolean conditional,
        boolean alwaysActive,
        Consumer<String> onCommandChanged,
        Consumer<Boolean> onTrackOutputChanged,
        Consumer<BlockMode> onModeChanged,
        Consumer<Boolean> onConditionalChanged,
        Consumer<Boolean> onAlwaysActiveChanged,
        IntConsumer onSuggestionClicked,
        Runnable onDone,
        Runnable onCancel
    ) {
        this.strings = strings;
        this.minecart = minecart;
        this.command = initialCommand != null ? initialCommand : "";
        this.previousOutput = previousOutput != null ? previousOutput : "";
        this.trackOutput = trackOutput;
        this.mode = mode != null ? mode : BlockMode.IMPULSE;
        this.conditional = conditional;
        this.alwaysActive = alwaysActive;
        this.onCommandChanged = onCommandChanged;
        this.onTrackOutputChanged = onTrackOutputChanged;
        this.onModeChanged = onModeChanged;
        this.onConditionalChanged = onConditionalChanged;
        this.onAlwaysActiveChanged = onAlwaysActiveChanged;
        this.onSuggestionClicked = onSuggestionClicked;
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public Strings strings() {
        return strings;
    }

    public boolean isMinecart() {
        return minecart;
    }

    public String command() {
        return command;
    }

    public void setCommand(String cmd, boolean notify) {
        this.command = cmd != null ? cmd : "";
        if (notify) {
            onCommandChanged.accept(this.command);
        }
    }

    public String previousOutput() {
        return previousOutput;
    }

    public void setPreviousOutput(String output) {
        this.previousOutput = output != null ? output : "";
    }

    public boolean trackOutput() {
        return trackOutput;
    }

    public void setTrackOutput(boolean track, boolean notify) {
        this.trackOutput = track;
        if (notify) {
            onTrackOutputChanged.accept(track);
        }
    }

    public BlockMode mode() {
        return mode;
    }

    public void setMode(BlockMode next, boolean notify) {
        if (next != null) {
            this.mode = next;
            if (notify) {
                onModeChanged.accept(next);
            }
        }
    }

    public boolean conditional() {
        return conditional;
    }

    public void setConditional(boolean cond, boolean notify) {
        this.conditional = cond;
        if (notify) {
            onConditionalChanged.accept(cond);
        }
    }

    public boolean alwaysActive() {
        return alwaysActive;
    }

    public void setAlwaysActive(boolean auto, boolean notify) {
        this.alwaysActive = auto;
        if (notify) {
            onAlwaysActiveChanged.accept(auto);
        }
    }

    public boolean controlsEnabled() {
        return controlsEnabled;
    }

    public void setControlsEnabled(boolean enabled) {
        this.controlsEnabled = enabled;
    }

    public List<SuggestionItem> suggestions() {
        return suggestions;
    }

    public List<String> usageLines() {
        return usageLines;
    }

    public void updateAutocomplete(List<SuggestionItem> nextSuggestions, List<String> nextUsage) {
        this.suggestions = List.copyOf(nextSuggestions);
        this.usageLines = List.copyOf(nextUsage);
    }

    public void clickSuggestion(int visibleIndex) {
        onSuggestionClicked.accept(visibleIndex);
    }

    public void done() {
        onDone.run();
    }

    public void cancel() {
        onCancel.run();
    }
}

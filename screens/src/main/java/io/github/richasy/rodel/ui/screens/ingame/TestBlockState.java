package io.github.richasy.rodel.ui.screens.ingame;

import java.util.List;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model for MC 26.3's {@code TestBlockEditScreen}.
 */
public final class TestBlockState {
    public enum Mode {
        START,
        LOG,
        FAIL,
        ACCEPT
    }

    public record ModeOption(
        Mode mode,
        String label,
        String detailedDescription
    ) {}

    public record Strings(
        String eyebrow,
        String title,
        String modeLabel,
        String messageLabel,
        String messagePlaceholder,
        String doneLabel,
        String cancelLabel
    ) {}

    private final Strings strings;
    private final List<ModeOption> modeOptions;
    private final Consumer<Mode> onModeChanged;
    private final Runnable onDone;
    private final Runnable onCancel;

    private Mode mode;
    private String message;

    public TestBlockState(
        Strings strings,
        List<ModeOption> modeOptions,
        Mode initialMode,
        String initialMessage,
        Consumer<Mode> onModeChanged,
        Runnable onDone,
        Runnable onCancel
    ) {
        this.strings = strings;
        this.modeOptions = List.copyOf(modeOptions);
        this.mode = initialMode != null ? initialMode : Mode.START;
        this.message = initialMessage != null ? initialMessage : "";
        this.onModeChanged = onModeChanged;
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public Strings strings() { return strings; }
    public List<ModeOption> modeOptions() { return modeOptions; }
    public Mode mode() { return mode; }
    public String message() { return message; }
    public void setMessage(String msg) { this.message = msg != null ? msg : ""; }
    public boolean showsMessageField() { return mode != Mode.START; }

    public void setMode(Mode next) {
        if (next != null) {
            this.mode = next;
            onModeChanged.accept(next);
        }
    }

    public String currentModeDescription() {
        for (ModeOption opt : modeOptions) {
            if (opt.mode() == mode) {
                return opt.detailedDescription();
            }
        }
        return "";
    }

    public String currentModeLabel() {
        for (ModeOption opt : modeOptions) {
            if (opt.mode() == mode) {
                return opt.label();
            }
        }
        return mode.name();
    }

    public void done() { onDone.run(); }
    public void cancel() { onCancel.run(); }
}

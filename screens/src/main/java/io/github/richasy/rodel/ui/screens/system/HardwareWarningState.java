package io.github.richasy.rodel.ui.screens.system;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java presentation state for {@link HardwareWarningView}, replacing vanilla
 * {@code UnsupportedGraphicsWarningScreen} with structured prose, detected GPU spec lines,
 * and dynamic button options.
 */
public final class HardwareWarningState {
    public record ActionOption(String id, String label, boolean primary, Runnable onClick) {
        public ActionOption {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
            onClick = onClick != null ? onClick : () -> {};
        }
    }

    private final String eyebrow;
    private final String title;
    private final String message;
    private final List<String> specLines;
    private final List<ActionOption> actions;

    public HardwareWarningState(
        String eyebrow,
        String title,
        String message,
        List<String> specLines,
        List<ActionOption> actions
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.specLines = specLines != null ? List.copyOf(specLines) : List.of();
        this.actions = actions != null ? List.copyOf(actions) : List.of();
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String message() {
        return message;
    }

    public List<String> specLines() {
        return specLines;
    }

    public List<ActionOption> actions() {
        return actions;
    }
}

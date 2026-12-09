package io.github.richasy.rodel.ui.core.input;

import java.util.List;

/**
 * Active IME composition (preedit) snapshot for text-accepting controls.
 */
public record PreeditState(
    String text,
    int caretPosition,
    List<String> blocks,
    int focusedBlock
) {
    public static final PreeditState EMPTY = new PreeditState("", 0, List.of(), -1);

    public PreeditState {
        text = text != null ? text : "";
        blocks = blocks != null ? List.copyOf(blocks) : List.of();
        caretPosition = Math.max(0, Math.min(text.length(), caretPosition));
    }

    public boolean isEmpty() {
        return text.isEmpty();
    }
}

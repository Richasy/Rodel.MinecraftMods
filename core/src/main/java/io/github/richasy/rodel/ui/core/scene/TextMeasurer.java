package io.github.richasy.rodel.ui.core.scene;

/**
 * Abstracts text measurement so layout stays pure Java and headless-testable.
 */
public interface TextMeasurer {
    float measureWidth(String text, FontRole role, float size);

    default float lineHeight(FontRole role, float size) {
        return size * 1.25f;
    }

    /**
     * Deterministic fallback measurer for unit tests.
     */
    TextMeasurer MONOSPACE_TEST = (text, role, size) -> {
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        float width = 0f;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean wide = c >= 0x2E80;
            width += wide ? size : size * 0.56f;
        }
        return width;
    };
}

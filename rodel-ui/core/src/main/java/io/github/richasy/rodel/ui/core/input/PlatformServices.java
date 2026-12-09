package io.github.richasy.rodel.ui.core.input;

import io.github.richasy.rodel.ui.core.scene.Rect;
import org.jspecify.annotations.Nullable;

/**
 * Pure-Java host integration port for OS clipboard, cursor shapes, and native IME activation.
 */
public interface PlatformServices {
    String getClipboard();

    void setClipboard(String text);

    void setCursor(CursorShape shape);

    void updateTextInput(boolean active, @Nullable Rect logicalBounds);

    /**
     * Cancels any active OS-level IME composition string without necessarily deactivating text input.
     * Invoked when switching focus directly between text fields or cancelling/resetting composition locally.
     */
    default void clearTextInputComposition() {}

    PlatformServices NOOP = new PlatformServices() {
        @Override
        public String getClipboard() {
            return "";
        }

        @Override
        public void setClipboard(String text) {}

        @Override
        public void setCursor(CursorShape shape) {}

        @Override
        public void updateTextInput(boolean active, @Nullable Rect logicalBounds) {}
    };
}

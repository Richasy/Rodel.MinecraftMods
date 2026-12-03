package io.github.richasy.rodel.ui.core.input;

/**
 * Tracks whether the user is navigating via pointer or keyboard so focus outlines
 * appear only during keyboard navigation, matching RMCL's focus discipline.
 */
public enum InputMode {
    POINTER,
    KEYBOARD
}
